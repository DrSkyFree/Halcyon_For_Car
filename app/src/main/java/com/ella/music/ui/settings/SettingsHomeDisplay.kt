package com.ella.music.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.ReorderableSelectionItem
import com.ella.music.ui.components.ReorderableSelectionSheet
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.ella.music.ui.components.EllaSpinnerPreference
import java.util.Locale

internal data class HomePreferenceItem(
    val id: String,
    val title: String,
    val summary: String
)

@Composable
internal fun HomeDisplaySettingsPage(
    sectionItems: List<HomePreferenceItem>,
    sectionOrder: String,
    recentSectionMode: Int,
    hiddenSections: String,
    tileItems: List<HomePreferenceItem>,
    highlightKey: String? = null,
    onHiddenSectionsChange: (String) -> Unit,
    onSectionOrderChange: (String) -> Unit,
    onRecentSectionModeChange: (Int) -> Unit,
) {
    val orderedSections = remember(sectionItems, sectionOrder) {
        sectionItems.orderedByCsv(sectionOrder, SettingsManager.DEFAULT_HOME_SECTION_ORDER)
    }
    val hiddenSectionIds = remember(hiddenSections) { hiddenSections.csvIdSet() }

    var showSectionSheet by remember { mutableStateOf(false) }

    SmallTitle(text = stringResource(R.string.settings_home_sections_title))
    SettingsCardGroup(highlight = highlightKey == "home_sections") {
        val enabledSectionTitles = orderedSections.filter { it.id !in hiddenSectionIds }.map { it.title }
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_home_sections_custom_title) {
        ArrowPreference(
            title = stringResource(R.string.settings_home_sections_custom_title),
            summary = if (enabledSectionTitles.isNotEmpty()) {
                enabledSectionTitles.joinToString(" / ")
            } else {
                stringResource(R.string.custom_sort_or_hide_summary)
            },
            onClick = { showSectionSheet = true }
        )
        } // search-anchor:end

    }
    SettingsCardGroup(highlight = highlightKey == "home_recent_section_mode") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_home_recent_content) {
        EllaSpinnerPreference(
            title = stringResource(R.string.settings_home_recent_content),
            summary = stringResource(R.string.settings_home_recent_content_summary),
            items = listOf(
                DropdownItem(stringResource(R.string.home_recent_played)),
                DropdownItem(stringResource(R.string.home_recent_added))
            ),
            selectedIndex = recentSectionMode.coerceIn(
                SettingsManager.HOME_RECENT_SECTION_MODE_PLAYED,
                SettingsManager.HOME_RECENT_SECTION_MODE_ADDED
            ),
            onSelectedIndexChange = onRecentSectionModeChange
        )
        } // search-anchor:end

    }
    val styleContext = androidx.compose.ui.platform.LocalContext.current
    val styleSettings = remember(styleContext) { SettingsManager.getInstance(styleContext) }
    // 车机版裁剪：自定义分类入口整体下线，首页磁贴不再注入自定义分类项。
    HomeTileEditors(tileItems, highlightKey)


    val sectionSelectionItems = remember(orderedSections, hiddenSectionIds) {
        orderedSections.map {
            ReorderableSelectionItem(
                id = it.id,
                title = it.title,
                summary = it.summary,
                enabled = it.id !in hiddenSectionIds
            )
        }
    }
    val defaultSectionItems = remember(sectionItems) {
        sectionItems.orderedByCsv(SettingsManager.DEFAULT_HOME_SECTION_ORDER, SettingsManager.DEFAULT_HOME_SECTION_ORDER).map {
            ReorderableSelectionItem(
                id = it.id,
                title = it.title,
                summary = it.summary,
                enabled = true
            )
        }
    }
    ReorderableSelectionSheet(
        show = showSectionSheet,
        title = stringResource(R.string.settings_home_sections_custom_title),
        items = sectionSelectionItems,
        defaultItems = defaultSectionItems,
        onDismissRequest = { showSectionSheet = false },
        onSave = { updated ->
            val newOrder = updated.joinToString(",") { it.id }
            val newHidden = updated.filterNot { it.enabled }.map { it.id }.toSet().toCsv()
            onSectionOrderChange(newOrder)
            onHiddenSectionsChange(newHidden)
        }
    )


}

private fun List<HomePreferenceItem>.orderedByCsv(order: String, defaultOrder: String): List<HomePreferenceItem> {
    val byId = associateBy { it.id }
    val orderIds = order.csvIds(defaultOrder)
    return (orderIds.mapNotNull { byId[it] } + filterNot { it.id in orderIds }).distinctBy { it.id }
}

private fun String.csvIdSet(): Set<String> =
    split(',', '，', ';', '；')
        .map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotBlank() }
        .toSet()

private fun String.csvIds(defaultValue: String): List<String> {
    val ids = csvIdSet().toList()
    val defaults = defaultValue.csvIdSet().toList()
    return (ids + defaults).distinct()
}

private fun Set<String>.toCsv(): String = sorted().joinToString(",")

/**
 * 首页磁贴编辑：只保留「快捷按钮」一组。
 *
 * 0.2.33 起首页功能块整体下线，所有磁贴都在同一排快捷按钮里展示，
 * 因此设置里也不再有第二组可编辑列表。
 */
@Composable
private fun HomeTileEditors(items: List<HomePreferenceItem>, highlightKey: String?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings = remember(context) { SettingsManager.getInstance(context) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val shortcuts by settings.homeShortcutItems.collectAsStateSeeded(
        initial = SettingsManager.DEFAULT_HOME_LIBRARY_TILE_ORDER
    )
    val ids = shortcuts.split(',').filter { it.isNotBlank() }
    val defaults = SettingsManager.DEFAULT_HOME_LIBRARY_TILE_ORDER.split(',')
    val ordered = (ids.mapNotNull { id -> items.find { it.id == id } } + items.filter { it.id !in ids })
    var show by remember { mutableStateOf(false) }
    val title = stringResource(R.string.settings_home_shortcuts)
    SettingsCardGroup(highlight = highlightKey == "home_shortcuts" || highlightKey == "home_library_tiles") {
        ArrowPreference(title = title,
            summary = ordered.filter { it.id in ids }.joinToString(" / ") { it.title }.ifBlank { stringResource(R.string.custom_sort_or_hide_summary) },
            onClick = { show = true })
    }
    ReorderableSelectionSheet(
        show = show, title = title,
        items = ordered.map { ReorderableSelectionItem(it.id, it.title, it.summary, it.id in ids) },
        defaultItems = (defaults.mapNotNull { id -> items.find { it.id == id } } + items.filter { it.id !in defaults })
            .map { ReorderableSelectionItem(it.id, it.title, it.summary, it.id in defaults) },
        onDismissRequest = { show = false },
        onSave = { updated ->
            scope.launch {
                val value = updated.filter { it.enabled }.joinToString(",") { it.id }
                settings.setHomeShortcutItems(value)
            }
        }
    )
}
