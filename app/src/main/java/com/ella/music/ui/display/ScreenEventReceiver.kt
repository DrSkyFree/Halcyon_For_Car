package com.ella.music.ui.display

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log

/**
 * 熄屏播放门闩。
 *
 * 车机熄火时不完全杀掉播放服务进程，只销毁 Activity，
 * 因此熄屏事件必须静态注册才能可靠收到（动态注册会漏收）。
 *
 * 门闩状态写在 SharedPreferences 里：收到熄屏后置位，
 * 下次启动时如果门闩仍在，说明上次是熄屏退出，不允许自动续播。
 */
object ScreenOffLatch {

    private const val TAG = "ScreenOffLatch"
    private const val PREFS = "ella_car_screen_events"
    private const val KEY_SCREEN_OFF = "screen_off_latched"

    /** 读取门闩状态。 */
    fun isLatched(context: Context): Boolean = runCatching {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SCREEN_OFF, false)
    }.getOrDefault(false)

    /** 置位门闩。 */
    fun latch(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SCREEN_OFF, true)
                .apply()
        }.onFailure { Log.w(TAG, "Unable to latch screen-off state", it) }
    }

    /** 清除门闩（用户主动播放后解除）。 */
    fun clear(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_SCREEN_OFF)
                .apply()
        }.onFailure { Log.w(TAG, "Unable to clear screen-off latch", it) }
    }
}

/**
 * 熄屏播放门闩接收器。
 *
 * 静态注册 SCREEN_OFF / BOOT_COMPLETED：
 * 车机熄火后自动续播是车机用户投诉重灾区，收到熄屏即暂停播放并禁止自动续播。
 */
class ScreenEventReceiver : android.content.BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SCREEN_OFF -> {
                Log.i(TAG, "Screen off: pausing playback and latching resume")
                ScreenOffLatch.latch(context)
                runCatching {
                    com.ella.music.player.PlaybackService.pausePlayback()
                }.onFailure { Log.w(TAG, "Unable to pause playback on screen off", it) }
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                Log.i(TAG, "Boot completed: re-arming the screen-off latch")
                ScreenOffLatch.latch(context)
            }
        }
    }

    companion object {
        private const val TAG = "ScreenEventReceiver"

        /**
         * 静态注册所需的 IntentFilter。
         */
        fun intentFilter(): IntentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_BOOT_COMPLETED)
        }
    }
}
