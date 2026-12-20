package com.ella.music.core.adapter

import kotlin.math.sqrt

/**
 * 车机屏幕物理画像：从物理像素 + 密度反推 PPI 区间、dp 画布、密度来源背离。
 *
 * 纯 dp 算法（[AdaptAlgorithm] 的 960×540dp 基准）只看逻辑像素数量，
 * 完全不看屏幕物理尺寸。这在真实车机上会同时踩到两个坑：
 *
 * 1. 同分辨率不同尺寸观感不同：12.3" 1920×1080 正文字高 4.54mm，
 *    15.6" 同分辨率 5.76mm（偏大 27%）——dp 画布相同，物理尺寸差等于屏幕对角线之比；
 * 2. 密度来源不同结果不同：系统 density 1.16 与应用 density 1.83 代入同一算法，
 *    画布差 16%。
 *
 * 密度来源背离（真实车机实测，见 [RealCarAnchor]）：应用 density 1.83
 * （画布 1047×589dp）、系统 density 1.16（画布 1652×929dp），背离比 ≈ 1.58。
 * 宿主必须使用应用侧 density（Compose LocalDensity.current.density 即为此值），
 * 误用系统 density 会静默改变画布尺寸。
 */
data class CarScreenProfile(
    /** 物理像素宽 */
    val physicalWidthPx: Int,
    /** 物理像素高 */
    val physicalHeightPx: Int,
    /** 应用侧 density（px/dp）——Compose LocalDensity.current.density 的值 */
    val baseDensity: Float,
    /** 系统侧 density（px/dp），仅用于诊断密度来源背离；宿主拿不到时传 null */
    val systemDensity: Float? = null,
    /** 宿主已知真实屏幕对角线范围（英寸）时覆盖像素量估算 */
    val diagonalInches: DiagonalRange? = null,
) {
    val widthPx: Int = physicalWidthPx.coerceAtLeast(1)
    val heightPx: Int = physicalHeightPx.coerceAtLeast(1)

    /** 对角线像素数 */
    val diagonalPx: Float = sqrt(widthPx.toDouble() * widthPx + heightPx.toDouble() * heightPx).toFloat()

    /** 对角线英寸范围（宿主已知时用宿主值，否则按像素量估算） */
    val diagonalRange: DiagonalRange = diagonalInches
        ?: estimateDiagonalInchesRange(widthPx, heightPx)

    /** 最小英寸（最小屏）→ 对应最高 PPI */
    val diagonalInchesMin: Float = diagonalRange.minInches
    /** 最大英寸（最大屏）→ 对应最低 PPI */
    val diagonalInchesMax: Float = diagonalRange.maxInches

    /** 最高 PPI（最小屏假设） */
    val ppiMax: Float = diagonalPx / diagonalInchesMin.coerceAtLeast(0.5f)
    /** 最低 PPI（最大屏假设） */
    val ppiMin: Float = diagonalPx / diagonalInchesMax.coerceAtLeast(0.5f)

    /** 应用侧 dp 画布宽（px ÷ 应用 density） */
    val appCanvasWidthDp: Float = widthPx / baseDensity.coerceAtLeast(0.5f)
    /** 应用侧 dp 画布高 */
    val appCanvasHeightDp: Float = heightPx / baseDensity.coerceAtLeast(0.5f)

    /** 系统侧 dp 画布宽（仅诊断用） */
    val systemCanvasWidthDp: Float? = systemDensity
        ?.takeIf { it > 0f }
        ?.let { widthPx / it.coerceAtLeast(0.5f) }

    /**
     * 密度来源背离比 = 应用 density ÷ 系统 density。
     * 真实车机实测 1.83 / 1.16 ≈ 1.58：系统 UI 与应用不在同一 dp 基准上。
     */
    val densityDivergence: Float? = systemDensity
        ?.takeIf { it > 0f }
        ?.let { baseDensity.coerceAtLeast(0.5f) / it.coerceAtLeast(0.5f) }

    /**
     * 某 dp 尺寸在给定 density 下的物理毫米区间。
     *
     * @return Pair(最小屏上的毫米, 最大屏上的毫米) —— 前者更小、后者更大
     */
    fun physicalMm(dp: Float, density: Float): Pair<Float, Float> {
        val onSmallScreen = dp * density / ppiMax * MM_PER_INCH
        val onLargeScreen = dp * density / ppiMin * MM_PER_INCH
        return onSmallScreen to onLargeScreen
    }

    companion object {
        const val MM_PER_INCH: Float = 25.4f

        /**
         * 按像素总量（百万像素）估计屏幕对角线英寸范围。
         *
         * 车机 ROM 的 xdpi/ydpi 上报极不统一（同一台车机系统与应用能差 58%），
         * 不能依赖；像素总量与屏幕尺寸强相关：
         * 1080P 级（≈2.07MP）常见 12~16 寸，3K 级（≈5.18MP）常见 14~16.5 寸。
         */
        fun estimateDiagonalInchesRange(physicalWidthPx: Int, physicalHeightPx: Int): DiagonalRange {
            val w = physicalWidthPx.coerceAtLeast(1)
            val h = physicalHeightPx.coerceAtLeast(1)
            val megapixels = w.toLong() * h.toLong() / 1_000_000f
            return when {
                megapixels <= 0.45f -> DiagonalRange(7f, 10f)
                megapixels <= 1.05f -> DiagonalRange(8f, 12f)
                megapixels <= 2.2f -> DiagonalRange(12f, 16f)
                megapixels <= 3.8f -> DiagonalRange(13f, 16.5f)
                megapixels <= 4.3f -> DiagonalRange(13.5f, 16.5f)
                megapixels <= 5.4f -> DiagonalRange(14f, 16.5f)
                megapixels <= 8.3f -> DiagonalRange(15f, 18f)
                else -> DiagonalRange(16f, 24f)
            }
        }
    }
}

/**
 * 屏幕对角线英寸区间。宿主已知真实尺寸时传入，可把物理安全带区间收窄。
 */
data class DiagonalRange(
    val minInches: Float,
    val maxInches: Float,
) {
    init {
        require(minInches > 0f && maxInches >= minInches) {
            "invalid diagonal range: [$minInches, $maxInches]"
        }
    }

    companion object {
        /** 精确已知尺寸（区间收窄到 ±0.1 寸） */
        fun exact(inches: Float): DiagonalRange = DiagonalRange(
            minInches = (inches - 0.1f).coerceAtLeast(0.5f),
            maxInches = inches + 0.1f,
        )
    }
}

/**
 * 真实车机锚点（2026-12-19 实测标定，物理安全带常量的校准依据与回归黄金样本）。
 *
 * 数据来源：真实车机中控「关于本机 → 显示」页实测截图。
 */
object RealCarAnchor {
    /** 实测物理分辨率 */
    const val PHYSICAL_WIDTH_PX: Int = 1920
    const val PHYSICAL_HEIGHT_PX: Int = 1080

    /** 应用侧像素密度（1.83 px/dp，densityDpi 293） */
    const val APP_DENSITY: Float = 1.83125f

    /** 系统侧像素密度（1.16 px/dp，densityDpi 186） */
    const val SYSTEM_DENSITY: Float = 1.1625f

    /** ROM 上报的应用 DP 分辨率 */
    const val APP_WIDTH_DP: Float = 1047f
    const val APP_HEIGHT_DP: Float = 589f

    /** ROM 上报的系统 DP 分辨率 */
    const val SYSTEM_WIDTH_DP: Float = 1652f
    const val SYSTEM_HEIGHT_DP: Float = 929f

    /** 字体缩放（系统字号层 1×，不参与缩放） */
    const val FONT_SCALE: Float = 1f

    fun profile(): CarScreenProfile = CarScreenProfile(
        physicalWidthPx = PHYSICAL_WIDTH_PX,
        physicalHeightPx = PHYSICAL_HEIGHT_PX,
        baseDensity = APP_DENSITY,
        systemDensity = SYSTEM_DENSITY,
    )
}
