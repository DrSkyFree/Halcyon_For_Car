package com.ella.music.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.zIndex
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.ellaPageBackground
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.ella.music.ui.components.GlassChevronBackwardIcon
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsMaintenanceScreen(
    onBack: () -> Unit,
    mainViewModel: MainViewModel
) {
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    var confirmClearOtherCaches by remember { mutableStateOf(false) }
    // 「其他缓存」占用在进入页面时统计一次，清理后刷新。
    var otherCacheBytes by remember { mutableStateOf(mainViewModel.otherCacheBytes()) }
    val otherCacheSummary = remember(otherCacheBytes) {
        if (otherCacheBytes <= 0L) {
            context.getString(R.string.settings_clear_other_caches_summary_empty)
        } else {
            context.getString(
                R.string.settings_clear_other_caches_summary,
                formatCacheSize(otherCacheBytes)
            )
        }
    }

    val settingsBackdrop = rememberLayerBackdrop()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ellaPageBackground())
    ) {
        EllaSmallTopAppBar(
            enableProgressiveBlur = true,
            backdrop = settingsBackdrop,
            modifier = Modifier.zIndex(1f),
            title = stringResource(R.string.settings_maintenance),
            color = ellaPageBackground(),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = GlassChevronBackwardIcon,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(settingsBackdrop)
                .verticalScroll(rememberSettingsScrollState("settings_maintenance"))
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(56.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()))
            Spacer(modifier = Modifier.height(8.dp))
            SettingsCardGroup {
                Column {
                    // search-anchor:start
                    SettingsSearchAnchor(R.string.settings_clear_artist_image_cache) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_clear_artist_image_cache),
                        summary = stringResource(R.string.settings_clear_artist_image_cache_summary),
                        onClick = {
                            scope.launch {
                                mainViewModel.clearDownloadedArtistImageCache()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_clear_artist_image_cache_done),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    } // search-anchor:end

                    // search-anchor:start
                    SettingsSearchAnchor(R.string.settings_clear_cover_cache) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_clear_cover_cache),
                        summary = stringResource(R.string.settings_clear_cover_cache_summary),
                        onClick = {
                            scope.launch {
                                mainViewModel.clearCoverCache()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_clear_cover_cache_done),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    } // search-anchor:end

                    // search-anchor:start
                    SettingsSearchAnchor(R.string.settings_clear_lyrics_cache) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_clear_lyrics_cache),
                        summary = stringResource(R.string.settings_clear_lyrics_cache_summary),
                        onClick = {
                            scope.launch {
                                mainViewModel.clearLyricsCache()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_clear_lyrics_cache_done),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    } // search-anchor:end

                    // search-anchor:start
                    SettingsSearchAnchor(R.string.settings_clear_tag_cache) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_clear_tag_cache),
                        summary = stringResource(R.string.settings_clear_tag_cache_summary),
                        onClick = {
                            scope.launch {
                                mainViewModel.clearTagInfoCache()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.settings_clear_tag_cache_done),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    } // search-anchor:end

                    // search-anchor:start
                    SettingsSearchAnchor(R.string.settings_clear_other_caches) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_clear_other_caches),
                        summary = otherCacheSummary,
                        onClick = { confirmClearOtherCaches = true }
                    )
                    } // search-anchor:end

                    // search-anchor:start
                    SettingsSearchAnchor(R.string.settings_clear_library_snapshot_cache) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_clear_library_snapshot_cache),
                        summary = stringResource(R.string.settings_clear_library_snapshot_cache_summary),
                        onClick = {
                            mainViewModel.clearLibrarySnapshotCache()
                            Toast.makeText(
                                context,
                                context.getString(R.string.settings_clear_library_snapshot_cache_done),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                    } // search-anchor:end

                    // search-anchor:start
                    SettingsSearchAnchor(R.string.settings_restore_defaults) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_restore_defaults),
                        summary = stringResource(R.string.settings_restore_defaults_summary),
                        onClick = { confirmReset = true }
                    )
                    } // search-anchor:end

                }
            }
            Spacer(modifier = Modifier.height(120.dp))
        }
    }

    ConfirmDangerDialog(
        show = confirmClearOtherCaches,
        title = stringResource(R.string.settings_clear_other_caches),
        message = stringResource(R.string.settings_clear_other_caches_confirm),
        onDismiss = { confirmClearOtherCaches = false },
        onConfirm = {
            confirmClearOtherCaches = false
            scope.launch {
                val freed = mainViewModel.clearOtherCaches()
                otherCacheBytes = mainViewModel.otherCacheBytes()
                Toast.makeText(
                    context,
                    context.getString(R.string.settings_clear_other_caches_done, formatCacheSize(freed)),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    )

    ConfirmDangerDialog(
        show = confirmReset,
        title = stringResource(R.string.settings_restore_defaults),
        message = stringResource(R.string.settings_restore_defaults_confirm),
        onDismiss = { confirmReset = false },
        onConfirm = {
            confirmReset = false
            scope.launch {
                settingsManager.resetToDefaults()
                otherCacheBytes = mainViewModel.otherCacheBytes()
                Toast.makeText(
                    context,
                    context.getString(R.string.settings_restore_defaults_done),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    )
}

/** 把字节数格式化为易读体积（如 12.3 MB）。 */
private fun formatCacheSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (unitIndex == 0) {
        bytes.toString() + " " + units[unitIndex]
    } else {
        String.format(java.util.Locale.US, "%.1f %s", value, units[unitIndex])
    }
}
