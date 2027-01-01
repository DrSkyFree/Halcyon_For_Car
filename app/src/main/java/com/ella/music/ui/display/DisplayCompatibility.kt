package com.ella.music.ui.display

/**
 * 「使用设备 / 屏幕缩放与边距调整 / 分辨率适配」三项的兼容性收敛。
 *
 * 三项都会改变界面密度，各自为政时互相叠乘就会出现「界面异常偏大（内容溢出、字号过大）」
 * 或「异常偏小（大片留白、字太小）」。这里把它们收敛成一套可验证的规则：
 *
 * 1. **总密度倍率有界**：最终密度 = 系统密度 × clamp(适配系数 × 界面缩放, 预设下限, 预设上限)。
 *    叠乘后不允许跑出设备允许的密度区间，超出部分自动回落，并记录真正生效的比例。
 * 2. **边距参与基准推导**：分辨率适配按「扣掉用户边距后的可用画布」推导密度，
 *    边距不会把内容挤成一团（内容相对变大、反而溢出）。
 * 3. **布局按最终画布推导**：缩放后画布变窄，排版参数在最终密度下重新计算，
 *    界面不会沿用旧画布的列宽与栏位。
 * 4. **形态决定基准预设**：用户没有显式选择适配预设时，形态自动决定基准
 *    （车机横屏 → 车机横屏预设，车机竖屏 → 车机竖屏预设）。
 * 5. **字号不与界面缩放叠乘过头**：字号 = 系统字号 × 字号设置，并按总文本倍率上限回落。
 */
object DisplayCompatibility {

    /**
     * 车机固定层的自动避让百分比（上下各 7%）。
     *
     * 车机 ROM 把状态栏与底部 Dock 做成固定层，WindowInsets 在这台机器上不可靠：
     * 未开启强制全屏时，应用必须自动给上边状态栏与下面 Dock 各留 7%，
     * 否则播放页的歌词会被底部 Dock 裁掉半行（实测 1920x990 的车机屏）。
     */
    const val CAR_AUTO_AVOID_PERCENT = 7

    /**
     * 有效边距百分比：用户设定值与自动避让下限取大者。
     *
     * 用户可以把边距调得更大（留更多空白），但不能调到比自动避让更小，
     * 否则内容会被固定层盖住。
     */
    fun effectiveMarginPercent(userPercent: Int, autoAvoidPercent: Int): Int =
        if (autoAvoidPercent <= 0) userPercent else maxOf(userPercent, autoAvoidPercent)

    /**
     * 文本总倍率上限（字号 × 界面缩放）。
     *
     * 取值等于「字体大小」滑杆的最大值 175%：单独设置字号时不会被削减，
     * 只有在界面缩放同时生效时才会按比例回落，避免两者叠乘把字撑爆。
     */
    const val TEXT_SCALE_CAP = 1.75f

    /**
     * 形态 → 适配预设。
     *
     * 用户显式选择过预设（不是「默认」）时以用户选择为准；
     * 否则由设备形态决定基准画布与缩放区间。
     */
    fun resolvePreset(
        userPreset: ResolutionAdaptPreset,
        profile: DeviceProfile,
    ): ResolutionAdaptPreset = when {
        userPreset != ResolutionAdaptPreset.DEFAULT -> userPreset
        // 0.2.48：车机横屏默认走真实车机预设（物理安全带）。
        // 旧备份里已裁剪的「车机竖屏」持久化值 2 由 fromOrdinal 还原为 CAR_REAL，无需特判。
        else -> when (profile) {
            DeviceProfile.CAR_LANDSCAPE -> ResolutionAdaptPreset.CAR_REAL
        }
    }

    /** 扣掉用户边距后的可用画布（物理像素）。 */
    fun usablePixels(
        settings: DisplaySettings,
        screenWidthPx: Int,
        screenHeightPx: Int,
    ): ContentPixels {
        if (settings.fullscreen) {
            return ContentPixels(screenWidthPx.coerceAtLeast(1), screenHeightPx.coerceAtLeast(1))
        }
        // 未开启强制全屏时上下各自动避让 7%：可用画布必须按实际生效的边距算，
        // 否则分辨率适配推导出的密度与真实留白对不上（内容会溢出或过小）。
        val autoAvoid = CAR_AUTO_AVOID_PERCENT
        val topPercent = effectiveMarginPercent(settings.marginTopPercent, autoAvoid)
        val bottomPercent = effectiveMarginPercent(settings.marginBottomPercent, autoAvoid)
        val widthRatio = (100 - settings.marginLeftPercent - settings.marginRightPercent).coerceIn(20, 100) / 100f
        val heightRatio = (100 - topPercent - bottomPercent).coerceIn(20, 100) / 100f
        return ContentPixels(
            widthPx = (screenWidthPx * widthRatio).toInt().coerceAtLeast(1),
            heightPx = (screenHeightPx * heightRatio).toInt().coerceAtLeast(1)
        )
    }

    /**
     * 字号倍率。
     *
     * @param systemFontScale 系统字号（已按适配开关决定是否钳制）
     * @param fontPercent 「字体大小」设置（75 ~ 175）
     * @param effectiveZoom 界面缩放真正生效的比例
     */
    fun resolveFontScale(
        systemFontScale: Float,
        fontPercent: Int,
        effectiveZoom: Float,
    ): Float {
        val requested = systemFontScale * (fontPercent / 100f)
        val zoom = effectiveZoom.coerceIn(0.5f, 2f)
        val cap = TEXT_SCALE_CAP / zoom
        return requested.coerceIn(0.5f, cap)
    }
}

/** 扣边距后的可用画布（物理像素）。 */
data class ContentPixels(val widthPx: Int, val heightPx: Int)
