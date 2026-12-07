package com.ella.music.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 底部浮条（迷你播放器 / 底栏）的实测高度，由 EllaAppScreen 测量后下发。
 *
 * 车机可以隐藏系统导航栏，此时 navigationBars inset 为 0，只靠写死的留白避让底栏；
 * 改成跟随底栏实测高度后，页面底部既不会被底栏压住，也不会白白浪费竖屏空间。
 */
val LocalBottomBarHeight = staticCompositionLocalOf { 0.dp }

/**
 * 页面底部应当预留的高度：底栏浮条实测高度（不足时用 [minimum] 兜底）+ 系统导航栏 inset。
 */
@Composable
fun ellaBottomContentPadding(minimum: Dp = 72.dp): Dp {
    val dock = LocalBottomBarHeight.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return (if (dock > minimum) dock else minimum) + navInset
}
