package com.ella.music.player

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 音频诊断一节的单测。
 *
 * 诊断包要在没有 ADB 的车机上直接回答六个问题：
 * 链路是什么、解码成什么、采样是多少、抖不抖、响度对不对、声音从哪出去。
 */
class AudioDiagnosticsTest {

    @Test
    fun exportText_coversAllSixAspects() {
        AudioDiagnostics.reset()
        AudioDiagnostics.noteBufferGap(1500L, underrun = false)
        AudioDiagnostics.noteBufferGap(1800L, underrun = false)
        AudioDiagnostics.noteBufferGap(120L, underrun = true)
        AudioDiagnostics.noteGain(replayGain = 0.5f, volumeGain = 0.8f, eqMasterGainDb = 3f, compressorEnabled = true, label = "test")
        AudioDiagnostics.noteOutputRoute("车机蓝牙(蓝牙)", "AudioTrack")

        val text = AudioDiagnostics.exportText()
        assertTrue("应含输出路由节，实际: " + text, text.contains("── 输出路由 ──"))
        assertTrue("应含响度与增益节，实际: " + text, text.contains("── 响度与增益 ──"))
        assertTrue("应含缓冲水位与抖动节，实际: " + text, text.contains("── 缓冲水位与抖动 ──"))
        assertTrue("应显示输出设备，实际: " + text, text.contains("车机蓝牙"))
        assertTrue("应显示 ReplayGain 实际增益，实际: " + text, text.contains("ReplayGain="))
        assertTrue("应显示 EQ 主增益，实际: " + text, text.contains("EQ主增益="))
        assertTrue("应显示压缩器状态，实际: " + text, text.contains("压缩器=on"))
    }

    @Test
    fun bufferGapStatistics_areReported() {
        AudioDiagnostics.reset()
        AudioDiagnostics.noteBufferGap(1000L, underrun = false)
        AudioDiagnostics.noteBufferGap(2000L, underrun = false)
        AudioDiagnostics.noteBufferGap(3000L, underrun = false)
        AudioDiagnostics.noteBufferGap(50L, underrun = true)
        AudioDiagnostics.noteBufferGap(60L, underrun = true)

        val text = AudioDiagnostics.exportText()
        assertTrue("应给出中位水位，实际: " + text, text.contains("中位"))
        assertTrue("应给出 p90 水位，实际: " + text, text.contains("p90"))
        assertTrue("应给出欠载次数，实际: " + text, text.contains("欠载次数=2"))
        assertTrue("应给出最低水位，实际: " + text, text.contains("最低 50ms"))
    }

    @Test
    fun outputLevel_peakRmsAndClippingAreRecorded() {
        AudioDiagnostics.reset()
        AudioDiagnostics.noteOutputLevel(peak = 0.98f, rms = 0.42f, clipped = 7L)

        val text = AudioDiagnostics.exportText()
        assertTrue("应显示输出峰值，实际: " + text, text.contains("输出峰值=0.980"))
        assertTrue("应显示 RMS，实际: " + text, text.contains("RMS=0.420"))
        assertTrue("应显示削波样本数，实际: " + text, text.contains("削波样本=7"))
    }

    @Test
    fun emptyState_stillProducesUsableText() {
        AudioDiagnostics.reset()
        val text = AudioDiagnostics.exportText()
        assertTrue("无样本时也要有可读内容", text.isNotBlank())
        assertTrue("应说明没有水位样本，实际: " + text, text.contains("没有水位样本"))
    }

    @Test
    fun reset_clearsCountersAndSamples() {
        AudioDiagnostics.noteBufferGap(10L, underrun = true)
        AudioDiagnostics.reset()
        val text = AudioDiagnostics.exportText()
        assertTrue("重置后不应再有欠载记录，实际: " + text, !text.contains("欠载次数=1"))
        assertTrue("重置后水位样本应清空，实际: " + text, text.contains("没有水位样本"))
    }
}
