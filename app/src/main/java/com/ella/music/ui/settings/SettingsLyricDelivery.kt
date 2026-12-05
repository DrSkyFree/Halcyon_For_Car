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
import com.ella.music.ui.components.EllaSpinnerPreference
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem

// 车机版裁剪：歌词的外部投递能力全部下线——SuperLyric、Lyric Getter、词幕（Lyricon）、
// FLYme 状态栏歌词与抬头通知、ColorOS 锁屏歌词、实时活动通知歌词、媒体通知歌词都不再提供。
// 这里只保留媒体通知栏上的按钮组合（播放模式 / 收藏），让车机端仍能直接控制播放。
@Composable
internal fun SettingsLyricOutputControls() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }

    val mediaNotificationButtonIds by settingsManager.mediaNotificationButtonIds.collectAsState(
        initial = SettingsManager.DEFAULT_MEDIA_NOTIFICATION_BUTTON_IDS
    )
    // 车机版裁剪（D-06）：桌面悬浮歌词下线，通知按钮只剩「播放模式 / 收藏」组合。
    val mediaNotificationButtonPairs = remember {
        listOf(
            listOf(
                SettingsManager.MEDIA_NOTIFICATION_BUTTON_PLAYBACK_MODE,
                SettingsManager.MEDIA_NOTIFICATION_BUTTON_FAVORITE
            )
        )
    }
    val mediaNotificationButtonLabels = listOf(
        stringResource(R.string.settings_media_notification_buttons_playback_favorite)
    )
    val mediaNotificationButtonEntries = remember(mediaNotificationButtonLabels) {
        mediaNotificationButtonLabels.map { DropdownItem(title = it) }
    }
    val selectedMediaNotificationButtonPair = mediaNotificationButtonPairs
        .indexOfFirst { it.toSet() == mediaNotificationButtonIds.toSet() }
        .takeIf { it >= 0 }
        ?: 0
    SettingsSearchAnchor(R.string.settings_media_notification_buttons) {
    // search-anchor:start
    SettingsSearchAnchor(R.string.settings_media_notification_buttons) {
    EllaSpinnerPreference(
        title = stringResource(R.string.settings_media_notification_buttons),
        summary = stringResource(R.string.settings_media_notification_buttons_summary),
        items = mediaNotificationButtonEntries,
        selectedIndex = selectedMediaNotificationButtonPair,
        onSelectedIndexChange = { index ->
            mediaNotificationButtonPairs.getOrNull(index)?.let { selected ->
                scope.launch { settingsManager.setMediaNotificationButtonIds(selected) }
            }
        }
    )
    } // search-anchor:end
    }
}
