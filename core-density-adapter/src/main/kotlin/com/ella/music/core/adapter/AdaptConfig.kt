package com.ella.music.core.adapter

/**
 * 分辨率智能适配的可配置参数。
 *
 * 数值与 Car-Music 的 `core-density-adapter` 模块保持一致，差异点全部收敛到本文件，
 * 宿主（车机版 Halcyon）可以按车机型号覆写对应字段。
 *
 * 车机适配要点：
 *  1. 横屏 / 竖屏各有一套设计基准画布（车机中控竖屏极常见：比亚迪 / 理想 / 蔚来均为竖屏）
 *  2. 安全区（刘海 / 挖孔 / 系统栏）从可用画布里扣除，避免内容被遮挡
 *  3. 缩放上下限按物理档位收敛，防止极端 DPI 把界面缩成"蚂蚁"
 */
data class AdaptConfig(
    /** 横屏设计基准宽（dp） */
    val landscapeDesignWidthDp: Float = 960f,
    /** 横屏设计基准高（dp） */
    val landscapeDesignHeightDp: Float = 540f,
    /** 竖屏设计基准宽（dp） */
    val portraitDesignWidthDp: Float = 540f,
    /** 竖屏设计基准高（dp） */
    val portraitDesignHeightDp: Float = 960f,

    /** 密度重算系数下限（低于此值元素会被整体放大到超出设计稿） */
    val scaleMin: Float = 0.64f,
    /** 密度重算系数上限（高于此值元素相对屏幕会过小） */
    val scaleMax: Float = 1.48f,

    /** 系统字体缩放下限（独立层，与适配开关无关） */
    val fontScaleMin: Float = 0.85f,
    /** 系统字体缩放上限 */
    val fontScaleMax: Float = 1.1f,

    /** 是否按屏幕方向自动切换横 / 竖屏设计基准（关闭则恒用横屏基准） */
    val autoPortrait: Boolean = true,
    /** 是否把安全区（刘海 / 挖孔 / 系统栏）计入可用画布 */
    val respectSafeArea: Boolean = true,

    /** 可用画布最小宽（dp） */
    val minContentWidthDp: Float = 320f,
    /** 可用画布最小高（dp） */
    val minContentHeightDp: Float = 240f,

    /** 车机触控目标推荐尺寸（dp），供宿主设置 IconButton 尺寸 */
    val recommendedTouchTargetDp: Float = 48f,
) {
    companion object {
        /** 默认配置 */
        val DEFAULT = AdaptConfig()

        /**
         * 车机横屏预设（2560×1440 / 1920×1080 中控）。
         * 允许更大的密度下调幅度，2K 屏上元素不至于相对过小。
         */
        val CAR_LANDSCAPE = AdaptConfig(scaleMin = 0.6f, scaleMax = 1.6f)

        /**
         * 车机竖屏预设（比亚迪 / 理想 / 蔚来式中控）。
         * 竖屏设计基准收窄到 540×960dp，避免按横屏基准推导时高度被拉伸。
         */
        val CAR_PORTRAIT = AdaptConfig(
            scaleMin = 0.6f,
            scaleMax = 1.6f,
            autoPortrait = true,
        )

        /**
         * 2.8K 级高密度屏预设（2560×1600 / 2880×1800）。
         * 提高 scaleMax，使高 DPI 下仍能保持设计稿比例。
         */
        val CAR_HIGH_DENSITY = AdaptConfig(scaleMin = 0.6f, scaleMax = 1.8f)
    }
}

/**
 * 安全区内边距（物理像素）。
 *
 * Android 9.0（API 28）起提供 `DisplayCutout` / `WindowInsets.getDisplayCutout()`，
 * 车机上的挖孔屏、曲面屏、厂商常驻状态栏都需要在这里体现，
 * 否则内容会被压到刘海 / 系统栏下面。
 */
data class SafeInsets(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
) {
    val horizontalPx: Int get() = left + right
    val verticalPx: Int get() = top + bottom
    val isEmpty: Boolean get() = horizontalPx == 0 && verticalPx == 0

    companion object {
        val NONE = SafeInsets()
    }
}
