package com.ella.music.ui.player

import com.ella.music.data.SettingsManager
import org.junit.Assert.assertEquals
import org.junit.Test

/** 可视化区域的高度布局：两种样式共用同一套换算。 */
class AudioVisualizerLayoutTest {
    @Test fun heightFractionFollowsTheUserPercentage() {
        assertEquals(0.25f, audioVisualizerHeightFraction(SettingsManager.DEFAULT_AUDIO_VISUALIZER_HEIGHT), 1e-6f)
        assertEquals(0.25f, audioVisualizerHeightFraction(null), 1e-6f)
        assertEquals(0.125f, audioVisualizerHeightFraction(50), 1e-6f)
        assertEquals(0.5f, audioVisualizerHeightFraction(200), 1e-6f)
        assertEquals(0.125f, audioVisualizerHeightFraction(10), 1e-6f)
        assertEquals(0.5f, audioVisualizerHeightFraction(900), 1e-6f)
    }

    @Test fun sliderStopsAndSnapping() {
        assertEquals(14, AUDIO_VISUALIZER_HEIGHT_SLIDER_STEPS)
        assertEquals(70, snapAudioVisualizerHeight(69))
        assertEquals(120, snapAudioVisualizerHeight(124))
        assertEquals(50, snapAudioVisualizerHeight(0))
        assertEquals(200, snapAudioVisualizerHeight(260))
    }
}
