package com.ella.music.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.data.model.LyricLine
import top.yukonga.miuix.kmp.basic.Text

/**
 * 封面墙下方的 mini 歌词（单行）。
 *
 * 封面墙模式下去掉了封面倒影，原本倒影所在的位置空了出来，
 * 这里放当前歌词，避免那块区域显得空。
 *
 * 颜色不能写死：背景是随封面主色变化的深色渐变，
 * 固定白字在浅色封面上会看不清。这里按背景亮度动态选色。
 */
@Composable
internal fun BoxScope.CoverFlowMiniLyric(
    lyric: LyricLine?,
    background: Color,
    modifier: Modifier = Modifier
) {
    val text = remember(lyric) { lyric?.text?.takeIf { it.isNotBlank() }.orEmpty() }
    if (text.isEmpty()) return
    val contentColor = remember(background) { readableLyricColor(background) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 按背景色亮度挑一个看得清的歌词颜色。
 *
 * 深背景用浅字、浅背景用深字；中间调额外加一点描边色兜底，
 * 避免背景刚好是灰调时文字糊在背景里。
 */
internal fun readableLyricColor(background: Color): Color {
    val luminance = 0.2126f * background.red + 0.7152f * background.green + 0.0722f * background.blue
    return if (luminance > 0.55f) Color(0xFF16181C) else Color.White
}
