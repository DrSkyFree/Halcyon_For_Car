package com.ella.music.data.scanner

import android.app.Application
import com.ella.music.data.AppLogStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * U 盘挂载扫描链路埋点测试。
 *
 * 关键保障：链路各节点必须写入 AppLogStore 的主动内存缓冲（而非只进 logcat），
 * 这样车机 ROM 读不到 logcat 时，导出的诊断报告仍能还原完整链路时序。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UsbScanTraceTest {

    @Before
    fun setUp() {
        AppLogStore.install(RuntimeEnvironment.getApplication())
        AppLogStore.clear(RuntimeEnvironment.getApplication())
    }

    private fun liveSnapshot() = run {
        // 实时快照在有订阅者时按 250ms 节流，测试里主动刷新一次再读。
        AppLogStore.refreshLive()
        AppLogStore.liveEntries.value
    }

    private fun exportedText(): String =
        liveSnapshot().joinToString("\n") { it.message }

    @Test
    fun everyPipelineStageLandsInActiveBuffer() {
        UsbScanTrace.trigger("usbVolumeEvent", "debounced=1500ms")
        UsbScanTrace.mount("Mounted", "/storage/1A2B-3C4D", "broadcast:MEDIA_MOUNTED")
        UsbScanTrace.roots(1, 2, 1, "/storage/1A2B-3C4D")
        UsbScanTrace.channel("direct", 1, 120, 340)
        UsbScanTrace.channel("saf", 1, 30, 812, error = "provider gone")
        UsbScanTrace.merged(raw = 150, kept = 130, duplicates = 20, timeMs = 1200)
        UsbScanTrace.enumerate(500, 40, 130, 20, 640, 1500)
        UsbScanTrace.stage1(found = 640, cacheHits = 300, timeMs = 120L)
        UsbScanTrace.stage2(total = 340, enriched = 338, cacheHits = 300, failed = 2, timeMs = 4200L)
        UsbScanTrace.library("quick", 640, 7L)
        UsbScanTrace.complete(640, 300, 338, 4320L, preserved = false)

        val text = exportedText()
        val expectedStages = listOf(
            "trigger", "mount", "roots", "channel", "merged", "enumerate",
            "stage1", "stage2", "library", "complete"
        )
        expectedStages.forEach { stage ->
            assertTrue("缺少阶段埋点: $stage，实际内容:\n$text", text.contains(stage))
        }
        // 单条关键字段必须可解析，保证全链路分析能拿到数值
        assertTrue(text.contains("source=usbVolumeEvent"))
        assertTrue(text.contains("event=Mounted"))
        assertTrue(text.contains("path=/storage/1A2B-3C4D"))
        assertTrue(text.contains("name=direct"))
        assertTrue(text.contains("timeMs=340"))
        assertTrue(text.contains("error=provider gone"))
        assertTrue(text.contains("failed=2"))
        assertTrue(text.contains("preservedPrevious=false"))
    }

    @Test
    fun failureTraceIsWarningLevelSoItSurvivesHighFrequencyLogs() {
        UsbScanTrace.failed("enumerate", "SecurityException")
        val warning = liveSnapshot().first { it.message.startsWith("failed") }
        assertEquals("WARNING", warning.level)
        assertTrue(warning.message.contains("phase=enumerate"))
        assertTrue(warning.message.contains("reason=SecurityException"))
    }

    @Test
    fun enrichedDetailIsOmittedWhenBlank() {
        UsbScanTrace.trigger("pullToRefresh")
        val msg = liveSnapshot().first { it.message.startsWith("trigger") }.message
        assertEquals("trigger source=pullToRefresh", msg)
        assertTrue(!msg.contains("detail="))
    }
}
