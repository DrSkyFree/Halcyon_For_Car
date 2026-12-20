package com.ella.music.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import top.yukonga.miuix.kmp.basic.Card
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.CustomMetadataCategory
import com.ella.music.data.SettingsManager
import com.ella.music.data.customCategoryIsAlbum
import com.ella.music.data.customCategoryUsesSeparators
import com.ella.music.data.normalizeCustomCategories
import com.ella.music.data.recentEditOrder
import com.ella.music.ui.components.SettingsEditSheet
import com.ella.music.ui.components.sheetContentMaxHeight
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.ella.music.ui.components.sheetContentMaxHeight

internal fun albumMergeFieldLabel(field: String): Int = when (field) {
    CustomMetadataCategory.MERGE_ALBUM_ARTIST -> R.string.custom_category_merge_album_artist
    CustomMetadataCategory.MERGE_ARTIST -> R.string.category_artist
    CustomMetadataCategory.MERGE_COMPOSER -> R.string.category_composer
    CustomMetadataCategory.MERGE_DATE -> R.string.custom_category_merge_date
    else -> R.string.custom_category_merge_album
}
