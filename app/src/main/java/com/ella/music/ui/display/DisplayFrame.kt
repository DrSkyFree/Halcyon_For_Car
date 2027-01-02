package com.ella.music.ui.display

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
 * @param statusBarInsetPx 检测到的状态栏高度（像素）。全屏且未开启「全屏覆盖状态栏」时按此预留顶部。
 * @param dockInsetPx 检测到的底部 Dock / 导航栏高度（像素）。全屏且未开启「全屏覆盖 Dock」时按此预留底部。
 * @param screenWidthDp 屏幕可用宽度（dp），用于换算左右边距百分比。
 * @param screenHeightDp 屏幕可用高度（dp），用于换算上下边距百分比。
 * @param content 组件树内容
 */
@Composable
fun ProvideDisplaySettings(
    settings: DisplaySettings,
    statusBarInsetPx: Int = 0,
    dockInsetPx: Int = 0,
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
        // 两侧各按检测到的实际高度预留（状态栏 / Dock 分开测量，不再互借）。
        val reservedTop = if (settings.fullscreen && !settings.overrideStatusBar) {
            with(LocalDensity.current) { statusBarInsetPx.toDp() }
        } else {
            0.dp
        }
        val reservedBottom = if (settings.fullscreen && !settings.overrideNavigationBar) {
            with(LocalDensity.current) { dockInsetPx.toDp() }
        } else {
            0.dp
        }
        val padding = if (settings.fullscreen) {
            PaddingValues(top = reservedTop, bottom = reservedBottom)
        } else {
            // 未开启强制全屏：上下左右一致，留白就是用户设定的百分比（0%–30%）。
            PaddingValues(
                start = (screenWidthDp * settings.marginLeftPercent / 100f).coerceAtLeast(0.dp),
                top = (screenHeightDp * settings.marginTopPercent / 100f).coerceAtLeast(0.dp),
                end = (screenWidthDp * settings.marginRightPercent / 100f).coerceAtLeast(0.dp),
                bottom = (screenHeightDp * settings.marginBottomPercent / 100f).coerceAtLeast(0.dp)
            )
        }
        // 留白自检：把真正生效的四边留白记下来。
        // 歌词被底部 Dock 裁切这类问题，画面上看得出，日志里却查不到——
        // 有了这条快照，导出诊断包就能直接看出「下边只留了 0px」。
        val density = LocalDensity.current
        val topPx = with(density) { padding.calculateTopPadding().toPx().toInt() }
        val bottomPx = with(density) { padding.calculateBottomPadding().toPx().toInt() }
        val leftPx = with(density) { padding.calculateStartPadding(LocalLayoutDirection.current).toPx().toInt() }
        val rightPx = with(density) { padding.calculateEndPadding(LocalLayoutDirection.current).toPx().toInt() }
        // 只在留白或设置真正变化时记一条：SideEffect 会在每次重组都拼字符串入队，
        // 车机堆只有约 50MB，这里的记录不能跟着重组频率走。
        LaunchedEffect(
            settings.fullscreen,
            settings.marginTopPercent,
            settings.marginBottomPercent,
            settings.marginLeftPercent,
            settings.marginRightPercent,
            topPx,
            bottomPx,
            leftPx,
            rightPx,
            settings.overrideStatusBar,
            settings.overrideNavigationBar
        ) {
            DisplayInsetDiagnostics.record(
                fullscreen = settings.fullscreen,
                topPx = topPx,
                bottomPx = bottomPx,
                leftPx = leftPx,
                rightPx = rightPx,
                insetTopPx = statusBarInsetPx,
                insetBottomPx = dockInsetPx,
                userTopPercent = settings.marginTopPercent,
                userBottomPercent = settings.marginBottomPercent,
                overrideStatusBar = settings.overrideStatusBar,
                overrideNavigationBar = settings.overrideNavigationBar,
                reservedTopPx = with(density) { reservedTop.toPx().toInt() },
                reservedBottomPx = with(density) { reservedBottom.toPx().toInt() }
            )
        }

        androidx.compose.foundation.layout.Box(
            Modifier.padding(padding)
        ) {
            content()
        }
    }
}



