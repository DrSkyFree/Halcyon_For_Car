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
     * 车机横屏预设的默认上下边距百分比（7%）。
     *
     * 仅作为新安装 / 恢复默认时的初始档位，不再作为强制下限：
     * 上下边距与左右一样是用户可调的 0%–30%，选 0% 即真实生效 0%。
     * 想自动避开状态栏 / Dock 时，由设置页的「系统栏检测」给出推荐档位。
     */
    const val CAR_PRESET_VERTICAL_MARGIN_PERCENT = 7

    /**
     * 系统栏检测得到的推荐边距百分比。
     *
     * 向上取整：留白像素必须不小于检测到的栏高，例如 1080p 屏上 70px 的状态栏
     * 对应 6.48% → 取 7%。检测不到（<=0）时返回 0，表示没有推荐值。
     */
    fun recommendedMarginPercent(barPx: Int, screenHeightPx: Int): Int {
        if (barPx <= 0 || screenHeightPx <= 0) return 0
        val percent = kotlin.math.ceil(barPx * 100.0 / screenHeightPx).toInt()
        return percent.coerceIn(0, DisplaySettingsStore.MAX_MARGIN_PERCENT)
    }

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
        // 上下与左右一致：留白就是用户设定的百分比，不再叠加或抬高到 7% 下限。
        val widthRatio = (100 - settings.marginLeftPercent - settings.marginRightPercent).coerceIn(20, 100) / 100f
        val heightRatio = (100 - settings.marginTopPercent - settings.marginBottomPercent).coerceIn(20, 100) / 100f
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
