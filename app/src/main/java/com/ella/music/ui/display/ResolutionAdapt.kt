package com.ella.music.ui.display

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import com.ella.music.core.adapter.AdaptConfig
import com.ella.music.core.adapter.AdapterResult
import com.ella.music.core.adapter.DensityAdapter
import com.ella.music.core.adapter.EdgeInsetsPercent
import com.ella.music.core.adapter.ResolutionSpec
import com.ella.music.core.adapter.SafeInsets
import com.ella.music.core.adapter.android.CarSafeInsetsProvider

/**
 * 分辨率智能适配的车机预设。
 *
 * 与 [AdaptConfig] 里的四套预设一一对应，顺序即持久化值，禁止重排。
 */
enum class ResolutionAdaptPreset(val config: AdaptConfig) {
    /** 默认：960×540dp 设计画布，缩放区间 0.64 ~ 1.48 */
    DEFAULT(AdaptConfig.DEFAULT),

    /** 车机横屏：允许更大的密度下调幅度，2K 屏上元素不至于相对过小 */
    CAR_LANDSCAPE(AdaptConfig.CAR_LANDSCAPE),

    /**
     * 真实车机（物理安全带）：按 1080P~3K / 12~16 寸实测标定，
     * 画布带 + 物理尺寸带（触控 11mm / 正文 4mm 硬下限）收敛总倍率，
     * 画布与排版 spec 与最终生效密度同源重算。
     */
    CAR_REAL(AdaptConfig.CAR_REAL),

    /** 高密度屏：2.8K / 3K 车机放宽缩放上限 */
    CAR_HIGH_DENSITY(AdaptConfig.CAR_HIGH_DENSITY);

    companion object {
        val DEFAULT_VALUE = DEFAULT.ordinal

        /** 从持久化值还原，未知值一律归一化为默认预设。 */
        fun fromOrdinal(value: Int): ResolutionAdaptPreset =
            entries.getOrElse(value) { DEFAULT }
    }
}

/**
 * 当前生效的分辨率画像。
 *
 * 由 [com.ella.music.ui.theme.EllaTheme] 下发。关闭智能适配时画像依然下发
 * （此时 densityScale = 1.0），设置页据此展示"这台车机现在是什么屏"，与开关状态无关。
 */
val LocalResolutionSpec = compositionLocalOf { ResolutionSpec.DEFAULT }

/**
 * 读取当前分辨率画像，无副作用。
 */
@Composable
@ReadOnlyComposable
fun currentResolutionSpec(): ResolutionSpec = LocalResolutionSpec.current

/**
 * 按窗口物理像素与系统密度计算适配结果。
 *
 * 物理像素由调用方从窗口尺寸直接取得（[android.util.DisplayMetrics]），
 * 与模块里 BoxWithConstraints 拿到的是同一个量（窗口像素）。
 */
internal fun computeResolutionAdapt(
    physicalWidthPx: Int,
    physicalHeightPx: Int,
    systemDensity: Float,
    systemFontScale: Float,
    zoomFactor: Float,
    adaptEnabled: Boolean,
    safeInsets: SafeInsets,
    preset: ResolutionAdaptPreset,
    userScale: Float = zoomFactor,
    userFontScale: Float = 1f,
    edgeInsets: EdgeInsetsPercent = EdgeInsetsPercent.ZERO,
): AdapterResult {
    return DensityAdapter(
        zoomFactor = zoomFactor,
        adaptEnabled = adaptEnabled,
        baseDensity = systemDensity,
        systemFontScale = systemFontScale,
        safeInsets = safeInsets,
        config = preset.config,
        userScale = userScale,
        userFontScale = userFontScale,
        edgeInsets = edgeInsets,
    ).adapt(
        physicalWidthPx.coerceAtLeast(1),
        physicalHeightPx.coerceAtLeast(1)
    )
}

/**
 * 采集窗口安全区（刘海 / 挖孔）。
 *
 * 只取硬件挖孔，不含系统栏：Halcyon 自己已经用系统栏设置处理了状态栏与导航栏占位，
 * 适配层再扣一次就是双重扣除。
 */
internal fun collectSafeInsets(view: View): SafeInsets =
    CarSafeInsetsProvider.collectCutout(view)
