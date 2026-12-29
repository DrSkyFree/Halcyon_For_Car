package com.ella.music.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 交互响应埋点的单测：输入 → 出帧延迟、跳转首帧耗时、长帧归因。
 *
 * 这三项是「响应度 / 跳转流畅 / 稳定性」的直接证据，
 * 车机没有 ADB 时全靠诊断包里的这几行。
 */
class InteractionDiagnosticsTest {

    @Test
    fun inputLatency_isRecordedOnNextFrame() {
        val sampler = UiFrameSampler()
        sampler.noteInput("点击")
        // 帧时间戳必须晚于记录时刻：这里用远大于 0 的纳秒差模拟 40ms。
        sampler.onFrame(1_000_000L)
        sampler.onFrame(41_000_000L)
        val text = sampler.exportInteractions()
        assertTrue("应记录输入响应延迟，实际: " + text, text.contains("输入响应延迟"))
        assertTrue("应记录点击事件，实际: " + text, text.contains("点击 -> "))
    }

    @Test
    fun navigationFirstFrame_isRecorded() {
        val sampler = UiFrameSampler()
        sampler.noteNavigation("打开播放页")
        sampler.onFrame(1_000_000L)
        sampler.onFrame(31_000_000L)
        val text = sampler.exportInteractions()
        assertTrue("应记录跳转首帧耗时，实际: " + text, text.contains("打开播放页 -> "))
    }

    @Test
    fun longFrame_isAttributedToScene() {
        val sampler = UiFrameSampler()
        sampler.currentScene = "播放页"
        sampler.onFrame(1_000_000L)
        // 180ms 的长帧
        sampler.onFrame(181_000_000L)
        val text = sampler.exportInteractions()
        assertTrue("应记录长帧归因，实际: " + text, text.contains("长帧"))
        assertTrue("长帧应带上页面场景，实际: " + text, text.contains("播放页"))
    }

    @Test
    fun exportIsNeverEmpty() {
        val text = UiFrameSampler().exportInteractions()
        assertTrue("摘要不应为空", text.isNotBlank())
    }
}
