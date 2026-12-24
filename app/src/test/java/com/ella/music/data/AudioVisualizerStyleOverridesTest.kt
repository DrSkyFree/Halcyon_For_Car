package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 每种可视化样式各自记住手动参数：首次套预设，之后沿用自己的定制值。 */
class AudioVisualizerStyleOverridesTest {
    @Test fun packAndUnpackRoundTrip() {
        val params = AudioVisualizerStyleParams(
            heightPercent = 175,
            rainbow = false,
            opacityPercent = 62,
            blurDp = 13
        )
        val restored = AudioVisualizerStyleOverrides.unpack(
            AudioVisualizerStyleOverrides.pack(params)
        )
        assertEquals(175, restored.heightPercent)
        assertEquals(false, restored.rainbow)
        assertEquals(62, restored.opacityPercent)
        assertEquals(13, restored.blurDp)
    }

    @Test fun firstVisitUsesPresetAndLaterVisitKeepsCustomValues() {
        val style = SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM
        val preset = AudioVisualizerStylePresets.forStyle(style)
        val first = AudioVisualizerStyleOverrides.paramsFor(style, storedRecord = null)
        assertEquals(preset.heightPercent, first.heightPercent)
        assertEquals(preset.rainbow, first.rainbow)
        assertEquals(preset.opacityPercent, first.opacityPercent)
        assertEquals(preset.blurDp, first.blurDp)

        val custom = AudioVisualizerStyleParams(
            heightPercent = 80,
            rainbow = true,
            opacityPercent = 40,
            blurDp = 7
        )
        val stored = AudioVisualizerStyleOverrides.pack(custom)
        val again = AudioVisualizerStyleOverrides.paramsFor(style, storedRecord = stored)
        assertEquals(80, again.heightPercent)
        assertEquals(true, again.rainbow)
        assertEquals(40, again.opacityPercent)
        assertEquals(7, again.blurDp)
    }

    @Test fun everyRemainingStyleHasItsOwnPreset() {
        val styles = listOf(
            SettingsManager.AUDIO_VISUALIZER_STYLE_FLOW,
            SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM
        )
        styles.forEach { style ->
            val preset = AudioVisualizerStylePresets.forStyle(style)
            assertTrue("style $style", preset.heightPercent in 50..200)
            assertTrue("style $style", preset.opacityPercent in 20..100)
            assertTrue("style $style", preset.blurDp in 0..40)
        }
        assertTrue(AudioVisualizerStylePresets.forStyle(SettingsManager.AUDIO_VISUALIZER_STYLE_FLOW).rainbow)
        assertTrue(AudioVisualizerStylePresets.forStyle(SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM).rainbow)
    }

    @Test fun removedStylesFallBackToTheFlowPreset() {
        // 被裁掉的五种样式不再有专属预设，一律沿用流光曲线的最佳观感参数。
        val flow = AudioVisualizerStylePresets.forStyle(SettingsManager.AUDIO_VISUALIZER_STYLE_FLOW)
        listOf(2, 3, 4, 5, 6).forEach { removed ->
            val preset = AudioVisualizerStylePresets.forStyle(removed)
            assertEquals(flow.heightPercent, preset.heightPercent)
            assertEquals(flow.rainbow, preset.rainbow)
            assertEquals(flow.opacityPercent, preset.opacityPercent)
            assertEquals(flow.blurDp, preset.blurDp)
        }
    }
}
