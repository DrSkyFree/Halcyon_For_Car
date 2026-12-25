package com.ella.music.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 导出的诊断包要能在没有 ADB 的车机上直接说明「GC 风暴是否还在」：
 * 这一段就是从应用进程的 logcat 里数 GC 的次数与耗时。
 */
class AppLogStoreGcSummaryTest {
    @Test fun summarizesGcCountAndDurations() {
        val logcat = """
            12-24 13:35:37.509 I .ella.music.ca: Background concurrent copying GC freed 327126(9MB) AllocSpace objects, 9% free, 60MB/66MB, paused 1.110ms total 248.178ms
            12-24 13:35:38.472 I .ella.music.ca: Background concurrent copying GC freed 323304(7MB) AllocSpace objects, 8% free, 60MB/66MB, paused 560us total 260.935ms
            12-24 13:35:39.159 I .ella.music.ca: NativeAlloc concurrent copying GC freed 192178(13MB) AllocSpace objects, 7% free, 76MB/82MB, paused 120us total 255.770ms
        """.trimIndent()

        val summary = AppLogStore.summarizeGcLines(logcat)
        assertTrue(summary, summary.contains("GC 次数=3"))
        assertTrue(summary, summary.contains("最长=260.9ms"))
        assertTrue(summary, summary.contains("单次≥100ms 的回收=3 次"))
    }

    @Test fun reportsWhenThereIsNoGcRecord() {
        val summary = AppLogStore.summarizeGcLines("nothing here")
        assertTrue(summary, summary.contains("没有 GC 记录"))
    }
}
