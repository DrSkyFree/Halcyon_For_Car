package com.ella.music.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.ui.components.EllaMiuixBottomSheet
import com.ella.music.ui.components.LibraryFilterChip
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 车机曲库筛选面板：红心 + 歌手 + 专辑，顶栏重置与完成。 */
@Composable
internal fun LibraryFilterSheet(
    show: Boolean,
    selection: HomeRatingFilterSelection,
    artistOptions: List<String>,
    albumOptions: List<String>,
    onSelectionChange: (HomeRatingFilterSelection) -> Unit,
    onDismiss: () -> Unit,
) {
    EllaMiuixBottomSheet(
        show = show,
        title = stringResource(R.string.library_filter_title),
        startAction = {
            IconButton(onClick = { onSelectionChange(selection.clear()) }) {
                Text(text = stringResource(R.string.common_reset), color = MiuixTheme.colorScheme.onSurface, fontSize = 14.sp)
            }
        },
        endAction = {
            IconButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.common_done), color = MiuixTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth()) {
            // 红心开关
            LibraryFilterChip(active = selection.favoriteOnly, onClick = { onSelectionChange(selection.toggleFavoriteFilter()) })
            if (artistOptions.isNotEmpty()) {
                SectionLabel(stringResource(R.string.category_artist))
                FilterOptionList(artistOptions, selection.artists) { onSelectionChange(selection.toggleArtist(it)) }
            }
            if (albumOptions.isNotEmpty()) {
                SectionLabel(stringResource(R.string.category_album))
                FilterOptionList(albumOptions, selection.albums) { onSelectionChange(selection.toggleAlbum(it)) }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

@Composable
private fun FilterOptionList(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
        items(options) { value ->
            val isSelected = value in selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(value) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = value, fontSize = 15.sp, color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface)
                if (isSelected) Text(text = "✓", color = MiuixTheme.colorScheme.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
