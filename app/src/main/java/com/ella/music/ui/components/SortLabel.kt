package com.ella.music.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.ui.display.touchTargetSize
import com.ella.music.ui.home.HomeDailyShuffleIcon
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Search
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Shared "N 首歌曲 · 排序方式" list header used above sorted library lists. */
@Composable
internal fun SortSummaryHeader(
    text: String,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        leadingContent?.invoke(this)
        Text(
            text = text,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
        )
        trailingContent?.invoke(this)
    }
}

@Composable
internal fun ShuffleAllSummaryButton(
    visible: Boolean,
    onClick: () -> Unit
) {
    if (!visible) return
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(touchTargetSize(40.dp))
    ) {
        Icon(
            imageVector = HomeDailyShuffleIcon,
            contentDescription = stringResource(R.string.shuffle),
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.size(touchTargetSize(24.dp, 28.dp))
        )
    }
}

/**
 * 车机用的「筛选」按钮：带文字、命中区不小于 48dp。
 *
 * 12–16 寸屏远距离观看时，纯图标的小按钮很难点中，也不易辨认，
 * 因此列表头一律用图标 + 文字的形式给出筛选入口。
 */
@Composable
internal fun LibraryFilterChip(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    searchIcon: Boolean = false
) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(
                if (active) MiuixTheme.colorScheme.primary.copy(alpha = 0.18f)
                else MiuixTheme.colorScheme.surfaceContainer
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (searchIcon) {
            Icon(
                imageVector = MiuixIcons.Basic.Search,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Icon(
                painter = painterResource(
                    if (active) R.drawable.ic_notification_favorite_filled
                    else R.drawable.ic_notification_favorite
                ),
                contentDescription = null,
                tint = if (active) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label ?: (if (active) stringResource(R.string.library_filter_active) else stringResource(R.string.library_filter_title)),
            fontSize = 15.sp,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            color = if (active) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun sortLabel(@StringRes fieldRes: Int, descending: Boolean): String =
    if (fieldRes == R.string.common_sort_random) {
        stringResource(fieldRes)
    } else {
        sortLabel(
            field = stringResource(fieldRes),
            descending = descending
        )
    }

@Composable
internal fun sortLabel(field: String, descending: Boolean): String {
    val randomLabel = stringResource(R.string.common_sort_random)
    if (field == randomLabel) return randomLabel
    return "${field.withoutEmbeddedSortDirection()} · ${stringResource(if (descending) R.string.common_sort_descending else R.string.common_sort_ascending)}"
}

/** Legacy sort strings included their direction, which made summaries say e.g. "ascending · ascending". */
private fun String.withoutEmbeddedSortDirection(): String =
    replace(Regex("\\s*(正序|倒序|升序|降序|ascending|descending|absteigend|aufsteigend|croissante|décroissante|昇順|降順|오름차순|내림차순|по возрастанию|по убыванию)\\s*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*[（(]\\s*(逆順|反向|升冪|降冪)\\s*[）)]\\s*"), "")
        .replace(Regex("\\s+"), " ")
        .trim()