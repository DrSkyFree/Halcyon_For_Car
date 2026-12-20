package com.ella.music.core.adapter

import kotlin.math.floor

/**
 * 适配结果快照。
 *
 * 相对 Car-Music 原模块的 `TvLayoutSpec`，这里只保留 Halcyon 真正消费的字段：
 * 电视端专属的排版参数（顶栏高度、列间距、左栏卡宽、网格列数等）在车机版没有消费方，
 * 按"不留残留"的原则不予移植；承载算法语义所需的画布尺寸、密度系数、
 * 分级与安全区数值全部保留。
 */
data class ResolutionSpec(
    // —— 物理像素 ——
    val physicalWidthPx: Int,
    val physicalHeightPx: Int,

    // —— 原始逻辑画布（baseDensity 计算，无 densityScale）——
    val rawWidthDp: Float,
    val rawHeightDp: Float,

    // —— 有效逻辑画布（densityScale 应用后，已扣安全区，所有布局用这个）——
    val windowWidthDp: Float,
    val windowHeightDp: Float,

    // —— 归一化参数 ——
    /** 密度重算系数（0.6 ~ 1.7，随档位与配置变化） */
    val densityScale: Float,
    /** 总缩放系数 = densityScale × 用户界面缩放，并被收敛在设备允许的密度区间内 */
    val totalScale: Float = densityScale,
    /** 用户界面缩放真正生效的比例（叠乘超限时小于请求值） */
    val effectiveZoom: Float = 1f,
    /** 用户界面缩放（0.5 ~ 2.0） */
    val uiScaleFactor: Float,

    // —— 排版结果（最终画布下推导）——
    /** 主内容区宽度（dp） */
    val stageWidthDp: Float = 0f,
    /** 主内容区高度（dp） */
    val bodyHeightDp: Float = 0f,

    // —— 分级 ——
    val widthClass: WidthClass,
    val heightClass: HeightClass,

    // —— 屏幕画像 ——
    /** 物理分辨率档位（720P / 1080P / 2.8K …） */
    val displayTier: DisplayTier = DisplayTier.TIER_UNKNOWN,
    /** 是否按竖屏基准推导（true = 竖屏单列布局） */
    val isPortrait: Boolean = false,
    /** 物理宽高比 */
    val aspectRatio: Float = 0f,

    // —— 安全区（刘海 / 挖孔 / 系统栏），已从有效画布扣除，此处保留原始值供宿主复用 ——
    val safeInsetLeftDp: Float = 0f,
    val safeInsetTopDp: Float = 0f,
    val safeInsetRightDp: Float = 0f,
    val safeInsetBottomDp: Float = 0f,

    // —— 车机触控目标推荐尺寸（dp）——
    val recommendedTouchTargetDp: Float = 48f,

    // —— 物理诊断（guard 模式写入；纯 dp 路径为 0 / NONE）——
    /** 屏幕物理像素密度下限（最大屏假设下的 PPI） */
    val physicalPpiMin: Float = 0f,
    /** 屏幕物理像素密度上限（最小屏假设下的 PPI） */
    val physicalPpiMax: Float = 0f,
    /** 16sp 正文物理字高下限（mm） */
    val textPhysicalHeightMmMin: Float = 0f,
    /** 16sp 正文物理字高上限（mm） */
    val textPhysicalHeightMmMax: Float = 0f,
    /** 48dp 触控目标物理尺寸下限（mm） */
    val touchTargetPhysicalMmMin: Float = 0f,
    /** 48dp 触控目标物理尺寸上限（mm） */
    val touchTargetPhysicalMmMax: Float = 0f,
    /** 密度来源背离比（应用 density ÷ 系统 density）；1.0 = 同源 */
    val densityDivergence: Float = 1f,
    /** 安全带收敛原因 */
    val clampReason: CarScaleClampReason = CarScaleClampReason.NONE,
    /** 是否启用了物理安全带 */
    val physicalGuardActive: Boolean = false,
) {
    companion object {
        /** 1080p@2x 基准 */
        val DEFAULT = ResolutionSpec(
            physicalWidthPx = 1920, physicalHeightPx = 1080,
            rawWidthDp = 960f, rawHeightDp = 540f,
            windowWidthDp = 960f, windowHeightDp = 540f,
            densityScale = 1.0f, uiScaleFactor = 1.0f,
            widthClass = WidthClass.MEDIUM, heightClass = HeightClass.STANDARD,
            displayTier = DisplayTier.TIER_1080P,
            isPortrait = false,
            aspectRatio = 1920f / 1080f,
        )
    }

    /** 设置页摘要（格式：1920×1080px × 等效 960×540dp (100%)） */
    fun summary(): String {
        val scalePct = (totalScale * 100).toInt()
        return "${physicalWidthPx}×${physicalHeightPx}px × 等效 ${windowWidthDp.toInt()}×${windowHeightDp.toInt()}dp (${scalePct}%)"
    }

    /** 设置页摘要（带档位，如 "1080P 横屏 16:9 · 1920×1080px × 等效 960×540dp (100%)"） */
    fun summaryWithTier(): String {
        val profile = DisplayProfile.detect(physicalWidthPx, physicalHeightPx)
        val dir = if (isPortrait) "竖屏" else "横屏"
        return "${profile.tier.label} $dir · ${summary()}"
    }

    /**
     * 卡片网格列数。
     * cell = max(max(uiScale, 0.75) × itemW, 86)
     * return clamp(floor((可用宽 + gap) / (cell + gap)), min, max)
     */
    fun computeGridColumns(itemW: Float, gap: Float, min: Int, max: Int): Int {
        val cell = maxOf(maxOf(uiScaleFactor, 0.75f) * itemW, 86f)
        val available = windowWidthDp
        val raw = floor((available + gap).toDouble() / (cell + gap).toDouble()).toInt()
        return raw.coerceIn(min, max)
    }
}
