package com.ella.music.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.2.75 诊断口径改动的单测。
 *
 * 车机没有 ADB，诊断包是唯一证据。这一轮修的是「导出的数字会骗人」：
 * 摘要只看最近 12 个窗口，会把会话前段最差的那段直接丢掉。
 */
class DiagnosticFullWindowTest {

    private fun gcLine(time: String, freedMb: Int, totalMs: String, freed: Int = 317388): String =
        "12-28 " + time + " 14146 14157 I .ella.music.ca: Background concurrent copying GC " +
            "freed " + freed + "(" + freedMb + "MB) AllocSpace objects, 0(0B) LOS objects, " +
            "9% free, 58MB/64MB, paused 232us total " + totalMs + "ms"

    @Test
    fun gcSummary_marksVisibilityWindowSoEarlyGapsAreNotMisread() {
        val logcat = listOf(
            gcLine("07:46:18.281", 6, "200.258"),
            gcLine("07:46:20.657", 6, "203.268"),
            gcLine("07:46:23.070", 7, "267.108")
        ).joinToString("\n")
        val text = AppLogStore.summarizeGcLines(logcat)

        // GC 记录只来自 logcat 缓冲，必须说清楚可见窗口有多长，
        // 否则「早期没有 GC 行」会被误读成「早期没有 GC」。
        assertTrue("应给出 GC 可见窗口，实际: " + text, text.contains("GC 可见窗口="))
        assertTrue("应说明 logcat 缓冲已滚动，实际: " + text, text.contains("logcat 缓冲已滚动"))
    }

    @Test
    fun gcSummary_reportsPausedAndFreedObjects() {
        val logcat = listOf(
            gcLine("07:46:18.281", 6, "200.258", 317388),
            gcLine("07:46:20.657", 6, "203.268", 331390),
            gcLine("07:46:23.070", 7, "267.108", 416831)
        ).joinToString("\n")
        val text = AppLogStore.summarizeGcLines(logcat)

        // paused 极短说明 GC 不冻结主线程，代价在 CPU；这是判断优化方向的关键。
        assertTrue("应给出 GC 暂停时长，实际: " + text, text.contains("GC 暂停(paused)"))
        assertTrue("应给出释放对象数，实际: " + text, text.contains("GC 释放对象数="))
        assertTrue("应给出对象/秒，实际: " + text, text.contains("对象/秒"))
    }

    @Test
    fun gcSummary_marksEchoedRecordsSoCountsAreNotDoubleRead() {
        val logcat = listOf(
            gcLine("07:46:18.281", 6, "200.258"),
            gcLine("07:46:20.657", 6, "203.268"),
            gcLine("07:46:23.070", 7, "267.108")
        ).joinToString("\n")
        val text = AppLogStore.summarizeGcLines(logcat)

        // 原始记录会被回显一遍，必须提示计数以上面的次数为准。
        assertTrue("应提示原始记录与 logcat 段重复，实际: " + text, text.contains("计数请以上面的 GC 次数为准"))
    }

    @Test
    fun frameSummary_isNeverEmptyAndReportsWindowCount() {
        val summary = com.ella.music.ui.UiPerfMonitor.sampler.exportSummary()
        assertTrue("摘要不应为空", summary.isNotBlank())
        // 有采样时必须报窗口数；没采样时给的是「无法核对目标」。
        assertTrue(
            "应给出窗口数或说明未采样，实际: " + summary,
            summary.contains("窗口数=") || summary.contains("尚未采样到界面帧数据")
        )
    }
}
