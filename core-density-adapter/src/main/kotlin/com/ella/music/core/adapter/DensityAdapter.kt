package com.ella.music.core.adapter

/**
 * 应用根外壳。
 *
 * 职责：
 *   - 调 AdaptAlgorithm.compute() 算新 Density + ResolutionSpec
 *   - 把 newDensity 注入整棵组合树的 LocalDensity
 *   - 把 clampedFontScale 作为系统字号的钳制结果
 *
 * 注意：
 *   - fontScale 钳制是**独立层**——无论适配开关与否都执行
 *   - 关闭适配时 scale = 1.0，但排版推导照常
 */
class DensityAdapter(
    /** 用户界面缩放因子（0.5 ~ 2.0），与分辨率适配叠乘后总量仍被收敛在设备密度区间内 */
    val zoomFactor: Float = 1.0f,
    /** 是否启用密度重算 */
    val adaptEnabled: Boolean = true,
    /** 当前系统 Density（Compose LocalDensity.current.density） */
    val baseDensity: Float = 2f,
    /** 当前系统 fontScale（Compose LocalDensity.current.fontScale） */
    val systemFontScale: Float = 1f,
    /** 安全区遮挡（物理像素），车机挖孔屏 / 厂商常驻状态栏需传入 */
    val safeInsets: SafeInsets = SafeInsets.NONE,
    /** 适配参数（设计基准 / 缩放上下限 / 触控目标尺寸） */
    val config: AdaptConfig = AdaptConfig.DEFAULT,
) {
    /**
     * 对给定物理像素约束执行归一化。
     * 返回 AdapterResult（新 Density + ResolutionSpec）供调用方注入组合树。
     */
    fun adapt(physicalWidthPx: Int, physicalHeightPx: Int): AdapterResult =
        AdaptAlgorithm.compute(
            physicalWidthPx = physicalWidthPx,
            physicalHeightPx = physicalHeightPx,
            baseDensity = baseDensity,
            currentFontScale = systemFontScale,
            zoomFactor = zoomFactor,
            adaptEnabled = adaptEnabled,
            safeInsets = safeInsets,
            config = config,
        )

    /** 仅 fontScale 钳制 */
    fun clampFontScale(scale: Float): Float = scale.coerceIn(config.fontScaleMin, config.fontScaleMax)

    /** dp × zoomFactor */
    fun scaleDp(dp: Float): Float = dp * zoomFactor

    /** dp clamp——缩放后再钳制进硬区间 */
    fun clampScaled(baseDp: Float, minDp: Float, maxDp: Float): Float {
        val scaled = baseDp * zoomFactor
        return scaled.coerceIn(minDp, maxDp)
    }
}
