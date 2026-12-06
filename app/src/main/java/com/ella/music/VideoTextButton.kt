package com.ella.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

/** Text button used on top of video surfaces (kept for the lyric theater page). */
@Composable
internal fun VideoTextButton(text: String, onClick: () -> Unit, selected: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text,
        color = ComposeColor.White,
        fontSize = 13.sp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) ComposeColor(0xFF4D7CFE) else ComposeColor.Black.copy(alpha = 0.42f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    )
}