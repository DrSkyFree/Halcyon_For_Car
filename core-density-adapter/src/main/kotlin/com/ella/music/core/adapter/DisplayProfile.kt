package com.ella.music.core.adapter

/**
 * 车机分辨率档位。
 *
 * 以**物理像素短边**判定，与系统上报的 density 无关——
 * 车机 ROM 上报的 density 极不统一（1.0 / 1.5 / 2.0 / 2.75 都见过），
 * 用物理像素判定档位才稳。
 *
 * 覆盖范围：720P ~ 2.8K（2560×1600 / 2880×1800），额外兜底 4K 与老车机 480P。
 */
enum class DisplayTier(val label: String) {
    /** ≤ 800×480 老车机 */
    TIER_480P("480P"),

    /** 1280×720 */
    TIER_720P("720P"),

    /** 1920×1080 */
    TIER_1080P("1080P"),

    /** 2560×1440 */
    TIER_1440P("1440P"),

    /** 2560×1600 高密级（俗称 2.5K~2.8K） */
    TIER_2_8K("2.8K 级"),

    /** 2880×1800 及以上（3K 级） */
    TIER_3K("3K 级"),

    /** 3840×2160 */
    TIER_4K("4K"),

    /** 非预期尺寸 */
    TIER_UNKNOWN("未知"),
}

/**
 * 屏幕画像：档位 + 方向 + 宽高比。
 *
 * 由 [DisplayProfile.detect] 从物理像素推出，供布局决策与设置页摘要使用。
 */
data class DisplayProfile(
    val tier: DisplayTier,
    /** 物理宽 > 物理高 */
    val isPortrait: Boolean,
    /** 宽高比 ≥ 2.0（贯穿式 / 超宽车机，如 1920×720 双联屏） */
    val isUltrawide: Boolean,
    /** 物理宽高比 */
    val aspectRatio: Float,
    val physicalWidthPx: Int,
    val physicalHeightPx: Int,
) {
    /** 人类可读摘要，如 "1080P 横屏 16:9" */
    fun label(): String {
        val dir = if (isPortrait) "竖屏" else "横屏"
        val wide = if (isUltrawide) " 超宽" else ""
        val ratio = if (aspectRatio > 0f) " " + formatRatio(aspectRatio) else ""
        return "${tier.label}$wide$dir$ratio"
    }

    private fun formatRatio(ratio: Float): String {
        // 常见 16:9 / 9:16 / 4:3 / 3:4 / 16:10 / 21:9 直接给整数比
        val candidates = listOf(
            16f to 9f, 9f to 16f, 4f to 3f, 3f to 4f, 16f to 10f, 10f to 16f,
            21f to 9f, 9f to 21f, 16f to 6f, 2f to 1f, 1f to 2f,
        )
        for ((w, h) in candidates) {
            if (kotlin.math.abs(ratio - w / h) < 0.02f) return "${w.toInt()}:${h.toInt()}"
        }
        return String.format("%.2f:1", ratio)
    }

    companion object {
        /** 从物理像素判定屏幕画像 */
        fun detect(physicalWidthPx: Int, physicalHeightPx: Int): DisplayProfile {
            val w = physicalWidthPx.coerceAtLeast(1)
            val h = physicalHeightPx.coerceAtLeast(1)
            val shortSide = minOf(w, h)
            val aspect = w.toFloat() / h.toFloat()
            val tier = when {
                shortSide <= 480 -> DisplayTier.TIER_480P
                shortSide <= 720 -> DisplayTier.TIER_720P
                shortSide <= 1080 -> DisplayTier.TIER_1080P
                shortSide <= 1440 -> DisplayTier.TIER_1440P
                shortSide <= 1600 -> DisplayTier.TIER_2_8K
                shortSide <= 1800 -> DisplayTier.TIER_3K
                shortSide <= 2160 -> DisplayTier.TIER_4K
                else -> DisplayTier.TIER_UNKNOWN
            }
            return DisplayProfile(
                tier = tier,
                isPortrait = h > w,
                isUltrawide = aspect >= 2.0f,
                aspectRatio = aspect,
                physicalWidthPx = w,
                physicalHeightPx = h,
            )
        }
    }
}
