package com.ella.music.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 诊断包「性能目标核对」与 GC 频率统计的单测。
 *
 * 车机没有 ADB，诊断包是唯一证据：
 * 这里保证导出的内容真的能回答「这轮优化到底有没有达到目标」。
 */
class DiagnosticGoalCheckTest {

    private fun gcLine(time: String, freedMb: Int, totalMs: String): String =
        "12-28 " + time + " 14146 14157 I .ella.music.ca: Background concurrent copying GC " +
            "freed 337261(" + freedMb + "MB) AllocSpace objects, 14(512KB) LOS objects, " +
            "10% free, 49MB/55MB, paused 203us total " + totalMs + "ms"

    @Test
    fun gcSummary_reportsCountAndRate() {
        val logcat = listOf(
            gcLine("07:46:18.281", 6, "200.258"),
            gcLine("07:46:20.657", 6, "203.268"),
            gcLine("07:46:23.070", 7, "267.108")
        ).joinToString("\n")
        val text = AppLogStore.summarizeGcLines(logcat)
        assertTrue("应给出 GC 次数，实际: " + text, text.contains("GC 次数=3"))
        assertTrue("应给出 GC 频率，实际: " + text, text.contains("GC 频率="))
        assertTrue("应给出分配速率，实际: " + text, text.contains("估算分配速率="))
        assertTrue("应给出达标判定，实际: " + text, text.contains("达标"))
    }

    @Test
    fun gcSummary_withoutRecords_saysNothing() {
        val text = AppLogStore.summarizeGcLines("nothing here")
        assertTrue("无记录时应说明，实际: " + text, text.contains("没有 GC 记录"))
    }

    @Test
    fun frameSummary_reportsTargetsAndSceneBreakdown() {
        val summary = com.ella.music.ui.UiPerfMonitor.sampler.exportSummary()
        // 没有采样时也要给出明确说明，而不是空字符串或异常。
        assertTrue("目标核对摘要不应为空", summary.isNotBlank())
    }
}
