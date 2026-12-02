package com.ella.music.ui.display

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 当前生效的显示配置，向整棵组件树提供。
 *
 * 通过 CompositionLocal 下发，避免把缩放参数在每个页面之间层层传递。
 */
val LocalDisplaySettings = staticCompositionLocalOf { DisplaySettings() }

/**
 * 当前设备形态的基准尺寸参数。
 *
 * 页面直接读取它取用顶栏高度、控件尺寸等，避免各页面重复写死数值。
 */
val LocalDeviceProfileMetrics = staticCompositionLocalOf { DeviceProfileTable.PHONE }

/**
 * 把显示配置套用到整棵组件树。
 *
 * 实现要点（与 abts_car 的 Flutter 实现等价）：
 * - 界面缩放通过 [LocalDensity] 的 density 放大，不使用 graphicsLayer.scale，
 *   这样文字与矢量图标都会重新按新密度栅格化，不会出现模糊；
 * - 字号缩放通过 fontScale 叠加在系统 fontScale 之上；
 * - 四边边距用百分比换算为 dp，并在全屏开启时整体跳过。
 *
 * @param settings 当前显示设置
 * @param statusBarInsetPx 状态栏实际高度（像素）。车机 ROM 常把状态栏做成固定层，
 *        WindowInsets 未必上报，此时由 Activity 直接读 rootWindowInsets 得到该值。
 * @param screenWidthDp 屏幕可用宽度（dp），用于换算左右边距百分比。
 * @param screenHeightDp 屏幕可用高度（dp），用于换算上下边距百分比。
 * @param content 组件树内容
 */
@Composable
fun ProvideDisplaySettings(
    settings: DisplaySettings,
    statusBarInsetPx: Int = 0,
    screenWidthDp: Dp,
    screenHeightDp: Dp,
    content: @Composable () -> Unit
) {
    val base = LocalDensity.current
    val metrics = DeviceProfileTable.of(settings.deviceProfile)

    // 界面缩放：density 放大；字号缩放：fontScale 叠加系统值。
    val scaledDensity = Density(
        density = base.density * settings.scale,
        fontScale = base.fontScale * settings.textScale
    )

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalDisplaySettings provides settings,
        LocalDeviceProfileMetrics provides metrics
    ) {
        val padding = if (settings.fullscreen) {
            PaddingValues(0.dp)
        } else {
            PaddingValues(
                start = (screenWidthDp * settings.marginLeftPercent / 100f).coerceAtLeast(0.dp),
                top = (screenHeightDp * settings.marginTopPercent / 100f).coerceAtLeast(0.dp),
                end = (screenWidthDp * settings.marginRightPercent / 100f).coerceAtLeast(0.dp),
                bottom = (screenHeightDp * settings.marginBottomPercent / 100f).coerceAtLeast(0.dp)
            )
        }
        androidx.compose.foundation.layout.Box(
            Modifier.padding(padding)
        ) {
            content()
        }
    }
}

/**
 * 读取当前形态参数，无副作用。
 */
@Composable
@ReadOnlyComposable
fun currentDeviceMetrics(): DeviceProfileMetrics = LocalDeviceProfileMetrics.current

/**
 * 按封面系数缩放封面尺寸，并保证结果落在合理区间内。
 *
 * @param baseDp 基准封面尺寸（dp）
 * @param coverScale 封面系数
 */
@Composable
@ReadOnlyComposable
fun scaledCoverSize(baseDp: Dp, coverScale: Float): Dp {
    val value = baseDp.value * coverScale
    return value.coerceIn(MIN_COVER_DP, MAX_COVER_DP).dp
}

/** 封面缩放后的最小尺寸，避免用户把封面缩到不可见。 */
private const val MIN_COVER_DP = 120f

/** 封面缩放后的最大尺寸，避免超出屏幕。 */
private const val MAX_COVER_DP = 960f
