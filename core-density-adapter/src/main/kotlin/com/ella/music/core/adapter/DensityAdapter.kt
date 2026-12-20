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
    /** 当前应用侧 Density（Compose LocalDensity.current.density） */
    val baseDensity: Float = 2f,
    /** 当前系统 fontScale（Compose LocalDensity.current.fontScale） */
    val systemFontScale: Float = 1f,
    /** 安全区遮挡（物理像素），车机挖孔屏 / 厂商常驻状态栏需传入 */
    val safeInsets: SafeInsets = SafeInsets.NONE,
    /** 适配参数（设计基准 / 缩放上下限 / 触控目标尺寸 / 物理安全带） */
    val config: AdaptConfig = AdaptConfig.DEFAULT,
    /**
     * 系统侧 density（px/dp）——仅用于密度来源背离诊断。
     * 宿主可用 Resources.getSystem().displayMetrics.density 取得；取不到时传 null。
     */
    val systemDensity: Float? = null,
    /** 宿主已知真实屏幕对角线范围（英寸），可把物理安全带区间收窄 */
    val diagonalInches: DiagonalRange? = null,
    /**
     * 用户界面缩放倍率（guard 模式下参与物理安全带收敛）。
     * 注意：guard 模式的密度收敛只认 userScale，不认 zoomFactor；
     * 宿主应与 zoomFactor 传同一个设置值，否则界面缩放在 guard 路径不生效。
     */
    val userScale: Float = 1f,
    /** 用户字号倍率（guard 模式参与字号带收敛） */
    val userFontScale: Float = 1f,
    /** 四边百分比边距（guard 模式参与可用画布折算） */
    val edgeInsets: EdgeInsetsPercent = EdgeInsetsPercent.ZERO,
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
            systemDensity = systemDensity,
            diagonalInches = diagonalInches,
            userScale = userScale,
            userFontScale = userFontScale,
            edgeInsets = edgeInsets,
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
