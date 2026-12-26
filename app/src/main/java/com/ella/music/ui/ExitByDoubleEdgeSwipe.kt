package com.ella.music.ui

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.ella.music.player.PlaybackService
import com.ella.music.ui.player.findActivity
import kotlin.math.abs

/**
 * 右边缘双滑退出。
 *
 * 横屏车机上，用户从屏幕最右侧向内连续滑动两次即完全退出应用：
 * 退到后台仍会占着解码器、频谱采集与日志采集这些资源，车机内存吃紧时是实打实的负担。
 *
 * 手势参数参考车机常见的双次交互（双击 / 双滑）定档：
 * - 触发区：屏幕最右侧一条窄边（默认 56dp）。窄边是为了不跟右侧内容面板的按钮抢触摸；
 * - 一次有效滑动：从边缘起手、向左位移超过 120dp，或甩动速度超过 600dp/s；
 * - 两次的间隔：第一次滑完到第二次起手不超过 700ms。车机上一次滑动本身要 200~400ms，
 *   双击类手势的窗口是 300~400ms，滑动比点击慢，所以放宽到 700ms：既能自然连滑两次触发，
 *   又不会把两次无关操作误判成退出；
 * - 优先级：在 [PointerEventPass.Initial] 阶段取事件，先于页面内的滚动/翻页拿到手势；
 *   一旦越过滑动 slop 就吃掉后续移动事件，保证这是全局最高优先级的操作。
 *   起手那一帧不消费，避免边缘区域的轻点被吞掉。
 */
internal fun Modifier.exitByDoubleEdgeSwipe(
    enabled: Boolean = true,
    edgeWidthPx: Float,
    minSwipeDistancePx: Float,
    minFlingVelocityPx: Float,
    doubleSwipeWindowMs: Long = 700L,
    onFirstSwipe: () -> Unit,
    onExitRequested: () -> Unit,
): Modifier = if (!enabled) this else pointerInput(
    edgeWidthPx,
    minSwipeDistancePx,
    minFlingVelocityPx,
    doubleSwipeWindowMs
) {
    // armedUntil：第二次滑动必须在这一时刻之前起手，才算连续两次。
    var armedUntil = 0L
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val widthPx = size.width.toFloat()
        // 只有从右边缘起手才接管，其余触摸原样交给页面。
        if (down.position.x < widthPx - edgeWidthPx) return@awaitEachGesture
        val swipeStartedAt = SystemClock.uptimeMillis()
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var leftward = 0f
        var grabbed = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (event.changes.count { it.pressed } > 1) break
            tracker.addPosition(change.uptimeMillis, change.position)
            val delta = change.position.x - down.position.x
            if (delta < 0f) leftward = maxOf(leftward, -delta)
            if (leftward > viewConfiguration.touchSlop) grabbed = true
            // 越过 slop 之后由本手势独占：吃掉后续移动，页面不再滚动/翻页。
            if (grabbed) change.consume()
            if (!change.pressed) break
        }
        if (!grabbed) return@awaitEachGesture
        val velocity = tracker.calculateVelocity().x
        val valid = leftward >= minSwipeDistancePx || (velocity < 0f && -velocity >= minFlingVelocityPx)
        if (!valid) return@awaitEachGesture
        val now = SystemClock.uptimeMillis()
        if (armedUntil > swipeStartedAt) {
            armedUntil = 0L
            onExitRequested()
        } else {
            armedUntil = now + doubleSwipeWindowMs
            onFirstSwipe()
        }
    }
}

/**
 * 完全退出应用：停掉播放服务、结束 Activity、最后结束进程。
 *
 * 车机系统不会像手机那样回收后台进程，退出后解码器、频谱采集线程与 logcat 子进程都会留着，
 * 所以这里显式把服务停掉并结束进程，保证"退出"是真的不占资源。
 */
internal fun exitAppCompletely(context: Context) {
    runCatching { context.stopService(Intent(context, PlaybackService::class.java)) }
    val activity = runCatching { context.findActivity() }.getOrNull()
    runCatching { activity?.finishAffinity() }
    // 延后一点再结束进程，让 Activity 的退出动画走完，同时把常驻线程与子进程一并回收。
    Handler(Looper.getMainLooper()).postDelayed({
        runCatching { Process.killProcess(Process.myPid()) }
    }, 400L)
}
