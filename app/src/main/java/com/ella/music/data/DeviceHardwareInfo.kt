package com.ella.music.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.ella.music.ui.display.CarSystemUi
import com.ella.music.ui.display.DisplayCompatibility
import com.ella.music.ui.display.DisplaySettingsStore
import kotlinx.coroutines.flow.first

/**
 * 车机硬件与屏幕配置快照（日志诊断用）。
 *
 * 需求（0.2.86）：日志开关打开后采集一次车机硬件配置信息，
 * 同时把系统栏 / Dock 检测参数一并落进日志，
 * 便于后期分析「真全屏」在各车机 ROM 上的可靠实现方案。
 */
internal object DeviceHardwareInfo {

    /**
     * 采集硬件、屏幕、内存与系统栏参数快照。
     *
     * 多行文本，通过 [AppLogStore.info] 落盘；每段都用 runCatching 隔离，
     * 个别字段在 ROM 上取不到时不影响其余字段。
     */
    suspend fun snapshot(context: Context): String = buildString {
        appendLine(
            "manufacturer=${Build.MANUFACTURER} model=${Build.MODEL} " +
                "device=${Build.DEVICE} product=${Build.PRODUCT}"
        )
        appendLine(
            "android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT} " +
                "board=${Build.BOARD} hardware=${Build.HARDWARE}"
        )
        appendLine("fingerprint=${Build.FINGERPRINT}")
        runCatching {
            val dm = context.resources.displayMetrics
            appendLine(
                "screen=${dm.widthPixels}x${dm.heightPixels}px " +
                    "density=${dm.density} (${dm.densityDpi}dpi)"
            )
        }
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                val mem = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mem)
                appendLine(
                    "memoryTotal=${mem.totalMem / (1024L * 1024L)}MB " +
                        "memoryAvail=${mem.availMem / (1024L * 1024L)}MB"
                )
            }
        }
        runCatching {
            val bars = CarSystemUi.detectSystemBars(context)
            val heightPx = context.resources.displayMetrics.heightPixels
            val top = DisplayCompatibility.recommendedMarginPercent(bars.statusBarPx, heightPx)
            val bottom = DisplayCompatibility.recommendedMarginPercent(bars.dockPx, heightPx)
            appendLine(
                "systemBars statusBar=${bars.statusBarPx}px dock=${bars.dockPx}px " +
                    "recommendedMarginTop=${top}% bottom=${bottom}%"
            )
        }
        runCatching {
            val fullscreen = DisplaySettingsStore(context).settings.first().fullscreen
            appendLine("forcedFullscreen=$fullscreen")
        }
    }.trimEnd()
}
