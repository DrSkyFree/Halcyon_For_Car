package com.ella.music.ui.player

import com.ella.music.data.SettingsManager

/**
 * 可视化区域的高度布局：所有样式共用同一块底部区域，只是高度按用户百分比缩放。
 * 0.2.57 起只剩流光曲线与镜像频谱两种样式，布局参数与样式无关，单独成文件。
 */

/** The default visualizer height: the flow curve's 25% of the player surface. */
internal const val AUDIO_VISUALIZER_BASE_HEIGHT_FRACTION = 0.25f

/**
 * Fraction of the player surface height used by the bottom visualizer overlay for a
 * user percentage (50–200%) of the default flow-curve height.
 */
internal fun audioVisualizerHeightFraction(percent: Int?): Float =
    AUDIO_VISUALIZER_BASE_HEIGHT_FRACTION *
        SettingsManager.normalizeAudioVisualizerHeight(percent) / 100f

/** Visualizer-height slider increment, in percent. */
internal const val AUDIO_VISUALIZER_HEIGHT_STEP = 10

/** Intermediate Miuix slider stops for 50..200% in 10% increments. */
internal val AUDIO_VISUALIZER_HEIGHT_SLIDER_STEPS: Int =
    ((SettingsManager.MAX_AUDIO_VISUALIZER_HEIGHT - SettingsManager.MIN_AUDIO_VISUALIZER_HEIGHT) /
        AUDIO_VISUALIZER_HEIGHT_STEP - 1).coerceAtLeast(0)

/** Snap a (possibly float-truncated) slider value to the 10% grid inside the allowed range. */
internal fun snapAudioVisualizerHeight(value: Int): Int =
    SettingsManager.normalizeAudioVisualizerHeight(
        ((value + AUDIO_VISUALIZER_HEIGHT_STEP / 2) / AUDIO_VISUALIZER_HEIGHT_STEP) * AUDIO_VISUALIZER_HEIGHT_STEP
    )
