package com.ella.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.ella.music.ui.theme.ellaCanvasToken
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 页面背景与卡片配色。
 *
 * 车机版裁剪：全局自定义壁纸已下线，页面背景固定为主题画布色，
 * 卡片配色也不再需要「壁纸感知」分支，直接用主题表面色。
 */
internal val LocalSharedAppBackgroundVisible = compositionLocalOf { false }

@Composable
fun ellaPageCanvasColor(): Color = ellaCanvasToken()

@Composable
fun ellaPageBackground(): Color = ellaPageCanvasColor()

@Composable
fun wallpaperAwareCardColor(defaultAlpha: Float = 0.42f): Color = MiuixTheme.colorScheme.surface

@Composable
fun wallpaperAwareCardColors(defaultAlpha: Float = 0.42f) =
    CardDefaults.defaultColors(color = wallpaperAwareCardColor(defaultAlpha))
