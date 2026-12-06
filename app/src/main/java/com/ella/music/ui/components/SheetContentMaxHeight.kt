package com.ella.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
    // 应用自身会按「屏幕缩放」设置覆写密度，必须按生效后的密度换算可用高度，
    // 否则车机短屏上会算出一屏放不下的高度。
    val metrics = LocalContext.current.resources.displayMetrics
    val screenHeightDp = with(LocalDensity.current) { metrics.heightPixels.toDp() }
    if (screenHeightDp <= 0.dp) return max
    val proportional = screenHeightDp * fraction
    return if (proportional < max) proportional else max
}