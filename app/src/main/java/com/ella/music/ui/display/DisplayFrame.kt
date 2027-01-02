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

/** 根容器当前实际施加的底部留白（像素）。底部悬浮条据此补足与系统 Dock 的差额，避免二次避让把迷你播放器顶得过高。 */
val LocalAppliedBottomInsetPx = staticCompositionLocalOf { 0 }

/** 边距百分比换算所参照的屏高（像素，未缩放密度）。设置页推荐值必须用它，才能与边距实际生效值同尺。 */
val LocalDisplayMarginHeightPx = staticCompositionLocalOf { 0 }

/**
 * 把显示配置套用到整棵组件树。
 *
 * 实现要点（与 abts_car 的 Flutter 实现等价）：
 * - 界面缩放通过 [LocalDensity] 的 density 放大，不使用 graphicsLayer.scale，
 *   这样文字与矢量图标都会重新按新密度栅格化，不会出现模糊；
 * - 字号缩放通过 fontScale 叠加在系统 fontScale 之上；
 * - 四边边距用百分比换算为 dp，并在全屏开启时整体跳过：
 *   强制全屏即为真全屏（内容铺满整屏，系统栏由 CarSystemUi 隐藏，车机 Dock 被覆盖）；
 *   非全屏时按用户设定的百分比留白避让（首次安装会按检测到的系统栏自动预设）。
 *
 * @param settings 当前显示设置
 * @param statusBarInsetPx 检测到的状态栏高度（像素），用于留白诊断。
 * @param dockInsetPx 检测到的底部 Dock / 导航栏高度（像素），用于留白诊断。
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
        // 真全屏：四边不留白，系统栏 / Dock 由窗口层隐藏并覆盖；
        // 非全屏：留白就是用户设定的百分比（0%–30%）。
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
        // 留白自检：把真正生效的四边留白记下来。
        // 歌词被底部 Dock 裁切这类问题，画面上看得出，日志里却查不到——
        // 有了这条快照，导出诊断包就能直接看出「下边只留了 0px」。
        val density = LocalDensity.current
        val marginBaseHeightPx = with(density) { screenHeightDp.toPx().toInt() }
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
            rightPx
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
                userBottomPercent = settings.marginBottomPercent
            )
        }

        // 真全屏功能运行日志：留白随全屏开关 / 用户边距变化记录一条，
        // 与 DisplayInsetDiagnostics 快照互补，导出诊断包后可复现每一步显示效果。
        val logContext = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(
            settings.fullscreen,
            topPx,
            bottomPx,
            leftPx,
            rightPx
        ) {
            com.ella.music.data.AppLogStore.info(
                logContext,
                "DisplayFrame",
                if (settings.fullscreen) {
                    "真全屏运行：top=${topPx}px bottom=${bottomPx}px（真全屏应为 0）"
                } else {
                    "边距避让：top=${topPx}px bottom=${bottomPx}px " +
                        "left=${leftPx}px right=${rightPx}px " +
                        "(insetTop=$statusBarInsetPx insetBottom=$dockInsetPx)"
                }
            )
        }

        CompositionLocalProvider(
            LocalAppliedBottomInsetPx provides bottomPx,
            LocalDisplayMarginHeightPx provides marginBaseHeightPx
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.padding(padding)
            ) {
                content()
            }
        }
    }
}



