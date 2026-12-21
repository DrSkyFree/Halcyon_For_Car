package com.ella.music.data

/**
 * 每种可视化样式的最佳观感默认参数。
 *
 * 切换样式时套用对应预设，用户随后仍可手动调整；手动值保留到下次切换样式。
 */
internal data class AudioVisualizerStylePreset(
    val heightPercent: Int,
    val rainbow: Boolean,
    val opacityPercent: Int,
    val blurDp: Int,
)

internal object AudioVisualizerStylePresets {
    private val presets: Map<Int, AudioVisualizerStylePreset> = mapOf(
        SettingsManager.AUDIO_VISUALIZER_STYLE_FLOW to
            AudioVisualizerStylePreset(heightPercent = 150, rainbow = true, opacityPercent = 85, blurDp = 0),
        SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM to
            AudioVisualizerStylePreset(heightPercent = 130, rainbow = true, opacityPercent = 90, blurDp = 0),
        SettingsManager.AUDIO_VISUALIZER_STYLE_PARTICLES to
            AudioVisualizerStylePreset(heightPercent = 120, rainbow = true, opacityPercent = 80, blurDp = 0),
        SettingsManager.AUDIO_VISUALIZER_STYLE_STRINGS to
            AudioVisualizerStylePreset(heightPercent = 140, rainbow = true, opacityPercent = 85, blurDp = 0),
        SettingsManager.AUDIO_VISUALIZER_STYLE_CLASSIC_BARS to
            AudioVisualizerStylePreset(heightPercent = 110, rainbow = false, opacityPercent = 90, blurDp = 0),
        SettingsManager.AUDIO_VISUALIZER_STYLE_WATER_RIPPLE to
            AudioVisualizerStylePreset(heightPercent = 130, rainbow = true, opacityPercent = 85, blurDp = 0),
        SettingsManager.AUDIO_VISUALIZER_STYLE_COVER_OVERLAY to
            AudioVisualizerStylePreset(heightPercent = 100, rainbow = false, opacityPercent = 90, blurDp = 0),
    )

    fun forStyle(style: Int): AudioVisualizerStylePreset =
        presets[SettingsManager.normalizeAudioVisualizerStyle(style)]
            ?: presets.getValue(SettingsManager.AUDIO_VISUALIZER_STYLE_FLOW)
}
