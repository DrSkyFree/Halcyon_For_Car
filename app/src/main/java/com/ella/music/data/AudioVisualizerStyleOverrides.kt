package com.ella.music.data

/**
 * 每种可视化样式各自的参数记录（高度 / 彩虹 / 透明度 / 模糊）。
 *
 * 首次切到某个样式时套用该样式的最佳观感预设；用户随后手动调整的值会记到该样式名下，
 * 来回切换样式时各自的定制值互不覆盖。
 */
internal data class AudioVisualizerStyleParams(
    val heightPercent: Int,
    val rainbow: Boolean,
    val opacityPercent: Int,
    val blurDp: Int,
)

internal object AudioVisualizerStyleOverrides {
    private const val HEIGHT_BITS = 8
    private const val RAINBOW_BIT = 1 shl HEIGHT_BITS
    private const val OPACITY_SHIFT = HEIGHT_BITS + 1
    private const val BLUR_SHIFT = OPACITY_SHIFT + 7

    fun pack(params: AudioVisualizerStyleParams): Int {
        val height = params.heightPercent.coerceIn(0, 255)
        val opacity = params.opacityPercent.coerceIn(0, 127)
        val blur = params.blurDp.coerceIn(0, 63)
        var packed = height
        if (params.rainbow) packed = packed or RAINBOW_BIT
        packed = packed or (opacity shl OPACITY_SHIFT)
        packed = packed or (blur shl BLUR_SHIFT)
        return packed
    }

    /**
     * 切到某个样式时该用哪套参数：有记录就用它自己的定制值，没有记录才用最佳观感预设。
     */
    fun paramsFor(style: Int, storedRecord: Int?): AudioVisualizerStyleParams =
        storedRecord?.let { unpack(it) } ?: AudioVisualizerStylePresets.forStyle(style)

    fun unpack(packed: Int): AudioVisualizerStyleParams {
        val height = packed and 0xFF
        val rainbow = (packed and RAINBOW_BIT) != 0
        val opacity = (packed shr OPACITY_SHIFT) and 0x7F
        val blur = (packed shr BLUR_SHIFT) and 0x3F
        return AudioVisualizerStyleParams(
            heightPercent = height,
            rainbow = rainbow,
            opacityPercent = opacity,
            blurDp = blur
        )
    }
}
