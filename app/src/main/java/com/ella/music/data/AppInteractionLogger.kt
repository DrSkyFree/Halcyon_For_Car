package com.ella.music.data

import android.content.Context
import android.view.Choreographer
import android.view.MotionEvent

/**
 * 车机版全链路交互/性能埋点（借鉴 abts_car 的埋点覆盖面）。
 *
 * 通过全局 hook 以极低开销记录：
 * - 界面点击 / 手势（ACTION_DOWN/UP、滑动），带节流避免高频坐标刷屏；
 * - 掉帧（Choreographer 帧间隔 > 阈值），用于诊断车机卡顿。
 * 音频播放/暂停/打断、媒体扫描入库、闪退已有各自埋点（PlaybackService、
 * MusicRepository、EllaApp 的 UncaughtExceptionHandler）。
 *
 * 只有在日志抓取开关开启时才真正写入，避免日常空转。
 */
object AppInteractionLogger {
    private const val TAG_TOUCH = "UiInteraction"
    private const val TAG_FRAME = "Performance"
    private const val TOUCH_THROTTLE_MS = 400L
    private const val FRAME_DROP_THRESHOLD_MS = 50L
    private const val FRAME_REPORT_INTERVAL_MS = 5_000L

    @Volatile private var enabled = false
    private var appContext: Context? = null
    /** 手势起点：用来算一次手势的时长与位移（跟手程度）。 */
    private var gestureDownAt = 0L
    private var gestureDownX = 0f
    private var gestureDownY = 0f
    private var lastTouchLogAt = 0L
    private var lastFrameReportAt = 0L
    private var droppedFrames = 0
    private var frameCallbackRegistered = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!enabled) {
                frameCallbackRegistered = false
                return
            }
            val now = System.currentTimeMillis()
            if (lastFrameReportAt == 0L) lastFrameReportAt = now
            if (now - lastFrameReportAt >= FRAME_REPORT_INTERVAL_MS) {
                if (droppedFrames > 0) {
                    appContext?.let {
                        AppLogStore.warn(it, TAG_FRAME, "近 5 秒检测到 $droppedFrames 帧掉帧（>50ms）")
                    }
                }
                droppedFrames = 0
                lastFrameReportAt = now
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** 由日志抓取开关联动：开启才开始埋点，关闭立即停止。 */
    fun setEnabled(context: Context, on: Boolean) {
        val wasEnabled = enabled
        appContext = context.applicationContext
        enabled = on
        if (on) {
            if (!frameCallbackRegistered) {
                frameCallbackRegistered = true
                lastFrameReportAt = System.currentTimeMillis()
                runCatching { Choreographer.getInstance().postFrameCallback(frameCallback) }
            }
            if (!wasEnabled) AppLogStore.info(context, TAG_TOUCH, "交互/性能埋点已开启")
        } else {
            frameCallbackRegistered = false
            runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
        }
    }

    /** 在 MainActivity.dispatchTouchEvent 调用，记录点击/手势（已节流）。 */
    fun logTouch(event: MotionEvent) {
        val now = System.currentTimeMillis()
        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> "DOWN"
            MotionEvent.ACTION_UP -> "UP"
            MotionEvent.ACTION_MOVE -> "MOVE"
            MotionEvent.ACTION_CANCEL -> "CANCEL"
            else -> "OTHER"
        }
        // 输入时刻交给帧采样器：即使日志抓取没开，也要量出「输入 → 出帧」的延迟。
        if (action == "DOWN") {
            com.ella.music.ui.UiPerfMonitor.sampler.noteInput("点击")
        }
        // 滑动过程中的 MOVE 不落日志：每 400ms 一条 MOVE 只会把实时列表刷满，且无法用于判断。
        // 一次手势的时长与位移已在 UP 时以「手势滑动」摘要记下，信息不丢。
        if (action == "MOVE") return
        // 手势摘要：时长与位移，跟手程度直接看这两个数。
        // 状态跟踪不受坐标节流影响，日志才准。
        var gestureSummary: String? = null
        when (action) {
            "DOWN" -> {
                gestureDownAt = now
                gestureDownX = event.x
                gestureDownY = event.y
            }
            "UP", "CANCEL" -> {
                if (gestureDownAt > 0L) {
                    val dx = event.x - gestureDownX
                    val dy = event.y - gestureDownY
                    val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                    if (distance > 24f) {
                        gestureSummary = "手势滑动 时长 " + (now - gestureDownAt) + "ms 位移 " +
                            distance.toInt() + "px 终点(" + event.x.toInt() + "," + event.y.toInt() + ")"
                    }
                    gestureDownAt = 0L
                }
            }
        }
        if (!enabled) return
        appContext?.let { ctx ->
            gestureSummary?.let { AppLogStore.debug(ctx, TAG_TOUCH, it) }
            if (now - lastTouchLogAt < TOUCH_THROTTLE_MS) return
            lastTouchLogAt = now
            AppLogStore.debug(
                ctx,
                TAG_TOUCH,
                "手势 " + action + " @ (" + event.x.toInt() + "," + event.y.toInt() + ") pointers=" + event.pointerCount
            )
        }
    }

    /** 记录一次明显掉帧（由外部帧监测按需调用；当前由 frameCallback 自行累计）。 */
    fun noteFrameDrop(count: Int = 1) {
        if (enabled) droppedFrames += count
    }
}
