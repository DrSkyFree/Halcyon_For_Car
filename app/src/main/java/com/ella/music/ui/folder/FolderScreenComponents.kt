package com.ella.music.ui.folder

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.webdav.WebDavItem
import com.ella.music.ui.components.EllaSearchBar
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight
import com.ella.music.ui.components.GlassChevronBackwardIcon
import androidx.compose.foundation.layout.PaddingValues
import com.ella.music.ui.components.LocalSettingsCardFrosting
import com.ella.music.ui.components.frostedCardColor
import com.ella.music.ui.components.frostedCardModifier
import top.yukonga.miuix.kmp.icon.extended.Refresh
import com.ella.music.ui.components.TextWithEndPin
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun FolderListRow(
    folder: FolderTreeEntry,
    sortMode: FolderListSortMode,
    isPinned: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val display = rememberFolderDisplaySettings()
    val scale = display.sizePercent / 100f

    val context = LocalContext.current
    val frosting = LocalSettingsCardFrosting.current
    val cardModifier = frostedCardModifier(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        cornerRadius = 16.dp,
        frosting = frosting
    )
    val cardColor = frostedCardColor(frosting = frosting, defaultAlpha = 0.42f)
    Card(
        modifier = cardModifier,
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = cardColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(interactionSource = null, indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 16.dp, vertical = (14 * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FolderHierarchyCover(folder, Modifier.size((42 * scale).dp))
            Column(modifier = Modifier.weight(1f)) {
                TextWithEndPin(
                    text = folder.name,
                    pinned = isPinned,
                    fontSize = (17 * scale).sp,
                    lineHeight = (22 * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${folder.summaryFor(context, sortMode)} · ${folder.path}",
                    fontSize = (13 * scale).sp,
                    lineHeight = (17 * scale).sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = MiuixIcons.Basic.ArrowRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}


@Composable
internal fun LibraryAnalysisEntryCard(onClick: () -> Unit) {
    val frosting = LocalSettingsCardFrosting.current
    val cardModifier = frostedCardModifier(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        cornerRadius = 16.dp,
        frosting = frosting
    )
    val cardColor = frostedCardColor(frosting = frosting, defaultAlpha = 0.42f)
    Card(
        modifier = cardModifier,
        cornerRadius = 16.dp,
        colors = CardDefaults.defaultColors(color = cardColor),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.analytics_library_analysis),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.folder_library_analysis_summary),
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            Icon(
                imageVector = MiuixIcons.Basic.ArrowRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun FolderActionSheet(
    title: String,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onAssociate: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onAddShortcut: () -> Unit,
    onBlock: () -> Unit
) {
    com.ella.music.ui.components.LibraryEntityActionSheet(
        show = true,
        title = title,
        onDismissRequest = onDismiss,
        actions = listOf(
            com.ella.music.ui.components.LibraryEntityActions.pin(isPinned = isPinned, onClick = onTogglePin),
            com.ella.music.ui.components.LibraryEntityActions.share(onClick = onShare),
            com.ella.music.ui.components.LibraryEntityActions.associate(onClick = onAssociate),
            com.ella.music.ui.components.LibraryEntityActions.addToPlaylist(onClick = onAddToPlaylist),
            com.ella.music.ui.components.LibraryEntityActions.addToQueue(onClick = onAddToQueue),
            com.ella.music.ui.components.LibraryEntityActions.playNext(onClick = onPlayNext),
            com.ella.music.ui.components.LibraryEntityActions.desktopShortcut(onClick = onAddShortcut),
            com.ella.music.ui.components.LibraryEntityActions.block(onClick = onBlock)
        )
    )
}

// 车机版裁剪（D-02）：原定义在已删除的 FolderWebDavComponents.kt 中，扫描目录列表解析为通用工具函数。
internal fun String.toFolderSettingList(): List<String> =
    split('；', ';')
        .map { it.trim() }
        .filter { it.isNotBlank() }
