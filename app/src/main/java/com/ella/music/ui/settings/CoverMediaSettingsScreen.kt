@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.ella.music.ui.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.verticalScroll
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.data.lastfm.DEFAULT_LAST_FM_WIKI_REGION
import com.ella.music.data.lastfm.LAST_FM_WIKI_REGIONS
import com.ella.music.data.lastfm.normalizeLastFmWikiRegion
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.ReorderableSelectionItem
import com.ella.music.ui.components.ReorderableSelectionSheet
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.ella.music.ui.components.GlassChevronBackwardIcon
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.ella.music.ui.components.EllaSpinnerPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.ella.music.ui.components.ellaBottomContentPadding

@Composable
fun CoverMediaSettingsScreen(
    onBack: () -> Unit,
    highlightKey: String? = null
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val pageBackground = com.ella.music.ui.components.ellaPageBackground()
    val settingsBackdrop = rememberLayerBackdrop()
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val systemBarsMode by settingsManager.systemBarsMode.collectAsState(
        initial = SettingsManager.SYSTEM_BARS_MODE_SHOW_BOTH
    )
    val systemBarsReserveSpace by settingsManager.systemBarsReserveSpace.collectAsState(
        initial = SettingsManager.DEFAULT_SYSTEM_BARS_RESERVE_SPACE
    )
    val shouldReserveStatus = systemBarsReserveSpace || systemBarsMode !in setOf(
        SettingsManager.SYSTEM_BARS_MODE_HIDE_STATUS,
        SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
    )
    val statusBarHeight = if (shouldReserveStatus) {
        WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }
    val topBarHeight = 56.dp + statusBarHeight

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(settingsBackdrop)
                .verticalScroll(rememberSettingsScrollState("settings_cover_media"))
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(topBarHeight + 8.dp))
            SettingsArtistCoverSection(highlightKey = highlightKey)
            SettingsArtistImageSection(highlightKey = highlightKey)

            Spacer(modifier = Modifier.height(ellaBottomContentPadding()))
        }

        EllaSmallTopAppBar(
            backdrop = settingsBackdrop,
            title = stringResource(R.string.settings_cover_media),
            color = pageBackground,
            defaultWindowInsetsPadding = shouldReserveStatus,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = GlassChevronBackwardIcon,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
internal fun SettingsArtistImageSection(highlightKey: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val downloadMode by settingsManager.artistImageDownload.collectCachedAsState(
        "artistImageDownload",
        SettingsManager.DEFAULT_ARTIST_IMAGE_DOWNLOAD
    )
    val sourceOrderPreference by settingsManager.artistImageSourceOrder.collectCachedAsState(
        "artistImageSourceOrder",
        SettingsManager.DEFAULT_ARTIST_IMAGE_SOURCES
    )
    val imageRegion by settingsManager.artistImageRegion.collectCachedAsState(
        "artistImageRegion",
        DEFAULT_LAST_FM_WIKI_REGION
    )
    val downloadOptions = listOf(
        SettingsManager.ARTIST_IMAGE_DOWNLOAD_ALWAYS to stringResource(R.string.settings_artist_image_download_always),
        SettingsManager.ARTIST_IMAGE_DOWNLOAD_WIFI to stringResource(R.string.settings_artist_image_download_wifi),
        SettingsManager.ARTIST_IMAGE_DOWNLOAD_NEVER to stringResource(R.string.settings_artist_image_download_never)
    )
    val selectedDownloadMode = downloadOptions.indexOfFirst { it.first == SettingsManager.normalizeArtistImageDownload(downloadMode) }
        .coerceAtLeast(0)
    val selectedImageRegion = com.ella.music.data.lastfm.normalizeArtistImageLastFmRegion(imageRegion)
    val selectedImageRegionIndex = com.ella.music.data.lastfm.ARTIST_IMAGE_LASTFM_REGIONS.indexOfFirst { it.code == selectedImageRegion }
        .takeIf { it >= 0 } ?: 0
    val sourceOptions = listOf(
        SettingsManager.ARTIST_IMAGE_SOURCE_LASTFM to stringResource(R.string.settings_artist_image_source_lastfm),
        SettingsManager.ARTIST_IMAGE_SOURCE_NETEASE to stringResource(R.string.settings_artist_image_source_netease),
        SettingsManager.ARTIST_IMAGE_SOURCE_KUGOU to stringResource(R.string.artist_image_source_kugou),
        SettingsManager.ARTIST_IMAGE_SOURCE_QQ to stringResource(R.string.artist_image_source_qq),
        SettingsManager.ARTIST_IMAGE_SOURCE_KUWO to stringResource(R.string.artist_image_source_kuwo)
    )
    val sourceIds = remember(sourceOptions) { sourceOptions.map { it.first } }
    val sourceLabels = remember(sourceOptions) { sourceOptions.toMap() }
    val enabledSourceIds = sourceOrderPreference.filter { it in sourceIds }.distinct()
    val disabledSourceIds = sourceIds.filterNot { it in enabledSourceIds }
    var showArtistSourceSheet by remember { mutableStateOf(false) }

    fun saveSourceOrder(next: List<String>) {
        scope.launch { settingsManager.setArtistImageSourceOrder(next) }
    }

    val artistSourceSelectionItems = remember(enabledSourceIds, disabledSourceIds, sourceLabels) {
        enabledSourceIds.map { id ->
            ReorderableSelectionItem(
                id = id,
                title = sourceLabels[id] ?: id,
                enabled = true
            )
        } + disabledSourceIds.map { id ->
            ReorderableSelectionItem(
                id = id,
                title = sourceLabels[id] ?: id,
                enabled = false
            )
        }
    }
    val defaultArtistSourceItems = remember(sourceLabels) {
        SettingsManager.DEFAULT_ARTIST_IMAGE_SOURCES.mapNotNull { id ->
            sourceLabels[id]?.let { label ->
                ReorderableSelectionItem(
                    id = id,
                    title = label,
                    enabled = true
                )
            }
        }
    }

    SmallTitle(text = stringResource(R.string.settings_artist_image_download))
    SettingsCardGroup(
        highlight = highlightKey == "cover_media"
    ) {
        Column {
            SettingsFocusAnchor(active = highlightKey == "artist_image_download") {
                // search-anchor:start
                SettingsSearchAnchor(R.string.settings_artist_image_download) {
                EllaSpinnerPreference(
                    title = stringResource(R.string.settings_artist_image_download),
                    summary = stringResource(R.string.settings_artist_image_download_summary),
                    items = downloadOptions.map { DropdownItem(title = it.second) },
                    selectedIndex = selectedDownloadMode,
                    onSelectedIndexChange = { index ->
                        downloadOptions.getOrNull(index)?.first?.let { mode ->
                            scope.launch { settingsManager.setArtistImageDownload(mode) }
                        }
                    }
                )
                } // search-anchor:end

            }
            SettingsFocusAnchor(active = highlightKey == "artist_image_region") {
                // search-anchor:start
                SettingsSearchAnchor(R.string.settings_artist_image_region) {
                EllaSpinnerPreference(
                    title = stringResource(R.string.settings_artist_image_region),
                    summary = stringResource(R.string.settings_artist_image_region_summary),
                    items = com.ella.music.data.lastfm.ARTIST_IMAGE_LASTFM_REGIONS.map {
                        DropdownItem(title = stringResource(it.countryNameRes))
                    },
                    selectedIndex = selectedImageRegionIndex,
                    onSelectedIndexChange = { index ->
                        com.ella.music.data.lastfm.ARTIST_IMAGE_LASTFM_REGIONS.getOrNull(index)?.let { region ->
                            scope.launch { settingsManager.setArtistImageRegion(region.code) }
                        }
                    }
                )
                } // search-anchor:end

            }
            val artistSourceSummary = remember(enabledSourceIds, sourceLabels) {
                enabledSourceIds.mapNotNull { sourceLabels[it] }.joinToString(" · ")
            }
            SettingsFocusAnchor(active = highlightKey == "artist_image_sources") {
                // search-anchor:start
                SettingsSearchAnchor(R.string.settings_artist_image_sources) {
                ArrowPreference(
                    title = stringResource(R.string.settings_artist_image_sources),
                    summary = artistSourceSummary.ifBlank { stringResource(R.string.settings_artist_image_sources_summary) },
                    onClick = { showArtistSourceSheet = true }
                )
                } // search-anchor:end

            }
        }
    }
    ReorderableSelectionSheet(
        show = showArtistSourceSheet,
        title = stringResource(R.string.settings_artist_image_sources),
        subtitle = stringResource(R.string.settings_artist_image_sources_summary),
        items = artistSourceSelectionItems,
        defaultItems = defaultArtistSourceItems,
        onDismissRequest = { showArtistSourceSheet = false },
        onSave = { updated ->
            saveSourceOrder(updated.filter { it.enabled }.map { it.id })
            showArtistSourceSheet = false
        },
        onReset = {
            saveSourceOrder(SettingsManager.DEFAULT_ARTIST_IMAGE_SOURCES)
            showArtistSourceSheet = false
        }
    )
}

@Composable
internal fun SettingsArtistCoverSection(highlightKey: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }







}
