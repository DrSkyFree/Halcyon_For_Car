package com.ella.music.ui.display

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
val LocalDeviceProfileMetrics = staticCompositionLocalOf { DeviceProfileTable.CAR_LANDSCAPE }

/**
 * 把显示配置套用到整棵组件树。
 *
 * 实现要点（与 abts_car 的 Flutter 实现等价）：
 * - 界面缩放通过 [LocalDensity] 的 density 放大，不使用 graphicsLayer.scale，
 *   这样文字与矢量图标都会重新按新密度栅格化，不会出现模糊；
 * - 字号缩放通过 fontScale 叠加在系统 fontScale 之上；
 * - 四边边距用百分比换算为 dp，并在全屏开启时整体跳过；
 *   全屏时默认预留状态栏 / Dock 占位，可用「全屏覆盖」开关取消预留。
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
    val metrics = DeviceProfileTable.of(settings.deviceProfile)

    // 车机版把界面缩放与字号缩放收敛到「设置 → 外观 → 主题与显示」，
    // 由 EllaTheme 统一施加一次；这里不再二次缩放密度，
    // 否则两处实现会互相叠乘，缩放结果无法预期。
    CompositionLocalProvider(
        LocalDisplaySettings provides settings,
        LocalDeviceProfileMetrics provides metrics
    ) {
        // 全屏默认预留系统栏占位（避让状态栏 / Dock）；
        // 设置页「全屏覆盖状态栏 / 全屏覆盖 Dock」开启后内容才延伸覆盖。
        // Dock/导航栏高度 ROM 不上报，暂以状态栏高度近似预留底部占位。
        val reservedTop = if (settings.fullscreen && !settings.overrideStatusBar) {
            with(LocalDensity.current) { statusBarInsetPx.toDp() }
        } else {
            0.dp
        }
        val reservedBottom = if (settings.fullscreen && !settings.overrideNavigationBar) {
            with(LocalDensity.current) { statusBarInsetPx.toDp() }
        } else {
            0.dp
        }
        val padding = if (settings.fullscreen) {
            PaddingValues(top = reservedTop, bottom = reservedBottom)
        } else {
            // 未开启强制全屏：上边自动避让状态栏、下边自动避让 Dock（各 7%）。
            // 用户设定的边距可以更大，但不能小于自动避让下限。
            val autoAvoid = DisplayCompatibility.CAR_AUTO_AVOID_PERCENT
            val topPercent = DisplayCompatibility.effectiveMarginPercent(
                settings.marginTopPercent, autoAvoid
            )
            val bottomPercent = DisplayCompatibility.effectiveMarginPercent(
                settings.marginBottomPercent, autoAvoid
            )
            PaddingValues(
                start = (screenWidthDp * settings.marginLeftPercent / 100f).coerceAtLeast(0.dp),
                top = (screenHeightDp * topPercent / 100f).coerceAtLeast(0.dp),
                end = (screenWidthDp * settings.marginRightPercent / 100f).coerceAtLeast(0.dp),
                bottom = (screenHeightDp * bottomPercent / 100f).coerceAtLeast(0.dp)
            )
        }
        androidx.compose.foundation.layout.Box(
            Modifier.padding(padding)
        ) {
            content()
        }
    }
}



