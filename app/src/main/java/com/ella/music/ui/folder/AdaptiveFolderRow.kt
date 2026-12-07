package com.ella.music.ui.folder

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.ui.components.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Refresh

@Composable internal fun <T> AdaptiveFolderRow(items: List<T>, columns: Int, itemKey: (T) -> Any, content: @Composable (T) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = if (columns > 1) 12.dp else 0.dp, vertical = 4.dp)) {
        val cellWidth = (maxWidth - 8.dp * (columns - 1).coerceAtLeast(0)) / columns.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            items.forEach { item ->
                key(itemKey(item)) { Box(Modifier.width(cellWidth)) { content(item) } }
            }
        }
    }
}

@Composable internal fun FolderHierarchyTile(folder: FolderTreeEntry, onClick: () -> Unit, onLongClick: () -> Unit, isPinned: Boolean = false) {
    val scale = rememberFolderDisplaySettings().sizePercent / 100f
    Card(modifier = frostedCardModifier(Modifier.fillMaxWidth()).combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick),
        cornerRadius = 16.dp, insideMargin = PaddingValues(10.dp),
        colors = CardDefaults.defaultColors(color = frostedCardColor())) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val edge = minOf(maxWidth, (80 * scale).dp)
                FolderHierarchyCover(folder, Modifier.size(edge).clip(RoundedCornerShape(12.dp)))
            }
            Spacer(Modifier.height(8.dp))
            TextWithEndPin(folder.name, pinned = isPinned, fontSize = (16 * scale).sp, lineHeight = (20 * scale).sp,
                fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface,
                maxLines = 2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.song_count, folder.songCount), fontSize = (12 * scale).sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
    }
}
