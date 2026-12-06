package com.ella.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 弹层内容区的最大高度。
 *
 * 车机屏幕可能只有 360dp 高（例如 1920x720 @2x），写死 560dp / 360dp 会让弹层标题
 * 被裁出屏幕、上半部分点不到。这里按屏高比例取上限，同时保留桌面端的 560dp 上限。
 */
@Composable
internal fun sheetContentMaxHeight(fraction: Float = 0.72f, max: Dp = 560.dp): Dp {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    if (screenHeightDp <= 0) return max
    val proportional = (screenHeightDp * fraction).dp
    return if (proportional < max) proportional else max
}