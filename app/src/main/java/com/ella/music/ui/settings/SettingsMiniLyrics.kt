package com.ella.music.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.SettingsManager
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.ella.music.ui.components.EllaSpinnerPreference

@Composable
internal fun SettingsMiniLyricsControls(highlightKey: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val miniPlayerLyricSecondary by settingsManager.miniPlayerLyricSecondary.collectAsStateSeeded(initial = SettingsManager.LYRIC_SECONDARY_TRANSLATION)
    val miniPlayerCoverRotation by settingsManager.miniPlayerCoverRotation.collectAsStateSeeded(initial = true)
    val miniPlayerRightButton by settingsManager.miniPlayerRightButton.collectAsStateSeeded(initial = 0)
    val miniPlayerLyricsEnabled by settingsManager.miniPlayerLyricsEnabled.collectAsStateSeeded(initial = true)
    val onlineLyricsEnabled by settingsManager.onlineLyricsEnabled.collectAsStateSeeded(initial = SettingsManager.DEFAULT_ONLINE_LYRICS_ENABLED)
    val miniPlayerSwipeToOpenPlayer by settingsManager.miniPlayerSwipeToOpenPlayer.collectAsStateSeeded(initial = true)

    val statusLyricSecondaryLabels = listOf(
        stringResource(R.string.settings_status_secondary_off),
        stringResource(R.string.settings_status_secondary_translation),
        stringResource(R.string.settings_status_secondary_pronunciation)
    )
    val statusLyricSecondaryEntries = remember(statusLyricSecondaryLabels) {
        statusLyricSecondaryLabels.map { DropdownItem(title = it) }
    }

    SettingsFocusAnchor(active = highlightKey == "mini_lyrics") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_mini_player_lyrics) {
        SwitchPreference(
            title = stringResource(R.string.settings_mini_player_lyrics),
            summary = stringResource(R.string.settings_mini_player_lyrics_summary),
            checked = miniPlayerLyricsEnabled,
            onCheckedChange = { enabled ->
                scope.launch { settingsManager.setMiniPlayerLyricsEnabled(enabled) }
            }
        )
        } // search-anchor:end

    }

    if (miniPlayerLyricsEnabled /* search-reveal */ || SettingsSearchFocus.reveals(R.string.settings_mini_player_secondary)) {
        SettingsFocusAnchor(active = highlightKey == "mini_player_secondary") {
            // search-anchor:start
            SettingsSearchAnchor(R.string.settings_mini_player_secondary) {
            EllaSpinnerPreference(
                title = stringResource(R.string.settings_mini_player_secondary),
                summary = stringResource(R.string.settings_mini_player_secondary_summary),
                items = statusLyricSecondaryEntries,
                selectedIndex = miniPlayerLyricSecondary.coerceIn(0, 2),
                onSelectedIndexChange = { index ->
                    scope.launch { settingsManager.setMiniPlayerLyricSecondary(index) }
                }
            )
            } // search-anchor:end

        }
    }

    SettingsFocusAnchor(active = highlightKey == "mini_player_cover_rotation") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_mini_player_cover_rotation) {
        SwitchPreference(
            title = stringResource(R.string.settings_mini_player_cover_rotation),
            summary = stringResource(R.string.settings_mini_player_cover_rotation_summary),
            checked = miniPlayerCoverRotation,
            onCheckedChange = { enabled ->
                scope.launch { settingsManager.setMiniPlayerCoverRotation(enabled) }
            }
        )
        } // search-anchor:end

    }

    SettingsFocusAnchor(active = highlightKey == "mini_player_swipe_to_open_player") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_mini_player_swipe_to_open_player) {
        SwitchPreference(
            title = stringResource(R.string.settings_mini_player_swipe_to_open_player),
            summary = stringResource(R.string.settings_mini_player_swipe_to_open_player_summary),
            checked = miniPlayerSwipeToOpenPlayer,
            onCheckedChange = { enabled ->
                scope.launch { settingsManager.setMiniPlayerSwipeToOpenPlayer(enabled) }
            }
        )
        } // search-anchor:end

    }

    val miniPlayerRightButtonLabels = listOf(
        stringResource(R.string.settings_mini_player_right_next),
        stringResource(R.string.settings_mini_player_right_queue)
    )
    SettingsFocusAnchor(active = highlightKey == "mini_player_right_button") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_mini_player_right_button) {
        EllaSpinnerPreference(
            title = stringResource(R.string.settings_mini_player_right_button),
            summary = stringResource(R.string.settings_mini_player_right_button_summary),
            items = miniPlayerRightButtonLabels.map { DropdownItem(title = it) },
            selectedIndex = miniPlayerRightButton.coerceIn(0, 1),
            onSelectedIndexChange = { index ->
                scope.launch { settingsManager.setMiniPlayerRightButton(index) }
            }
        )
        } // search-anchor:end

    }

    // 「在线获取歌词」总开关：关闭时本地未命中即返回无歌词（默认关闭）。
    // 本地来源链（内嵌TTML→内嵌普通→外挂TTML→外挂普通 + SAF兜底）固定为默认，不再单列排序项。
    SettingsFocusAnchor(active = highlightKey == "online_lyrics") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_online_lyrics_enabled) {
        SwitchPreference(
            title = stringResource(R.string.settings_online_lyrics_enabled),
            summary = stringResource(R.string.settings_online_lyrics_enabled_summary),
            checked = onlineLyricsEnabled,
            onCheckedChange = { enabled ->
                scope.launch { settingsManager.setOnlineLyricsEnabled(enabled) }
            }
        )
        } // search-anchor:end
    }
}
