package com.ella.music.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.TagEditorOptionIds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * All DataStore-backed settings the player screen needs, collected through a single combined
 * flow instead of ~17 independent [collectAsState] subscriptions.
 *
 * PlayerScreen reads every one of these at the top of the same composable, so any single
 * setting change already recomposes the whole body — bundling them does not widen the
 * recomposition scope, it only collapses the burst of collectors (and their initial
 * emissions) that used to spin up each time the player surface entered composition.
 */
internal data class PlayerScreenSettings(
    val playerTapSeekEnabled: Boolean = true,
    val playerShowTotalDuration: Boolean = SettingsManager.DEFAULT_PLAYER_SHOW_TOTAL_DURATION,
    val lyricSourceMode: Int = SettingsManager.LYRIC_SOURCE_AUTO,
    val audioVisualizerEnabled: Boolean = false,
    val audioVisualizerOpacity: Int = 50,
    val dynamicCoverEnabled: Boolean = false,
    val dynamicCoverCustomFolders: List<String> = emptyList(),
    val immersiveAlbumCover: Boolean = false,
    val coverContentColor: Boolean = false,
    val beautifulLyricsBackground: Boolean = false,
    val showSongAnnotation: Boolean = true,
    val coverSwipeEnabled: Boolean = true,
    val playerTitlePosition: Int = SettingsManager.PLAYER_TITLE_POSITION_BELOW_COVER,
    val playerPageStyle: Int = SettingsManager.DEFAULT_PLAYER_PAGE_STYLE,
    val playerLandscapeStyle: Int = SettingsManager.DEFAULT_PLAYER_LANDSCAPE_STYLE,
    val playerKeepScreenOn: Boolean = false,
    val metadataEditorId: String = TagEditorOptionIds.ASK_EACH_TIME,
    val lyricTimingEditorId: String = TagEditorOptionIds.ASK_EACH_TIME,
    val sleepTimerCustomMinutes: Int = 45,
    val sleepTimerStopAfterCurrent: Boolean = false,
    val lyricPageKeepScreenOn: Boolean = false,
    val appleMusicLyricsWordLift: Boolean = true,
    val lyricPerspectiveEffect: Boolean = false,
    val lyricPerspectiveYAngle: Int = 25,
    val playerLyricTextAlign: Int = SettingsManager.PLAYER_LYRIC_ALIGN_LEFT
)

private data class PlayerSettingsGroupA(
    val playerTapSeekEnabled: Boolean,
    val playerShowTotalDuration: Boolean,
    val lyricSourceMode: Int,
    val audioVisualizerEnabled: Boolean,
    val audioVisualizerOpacity: Int,
    val dynamicCoverEnabled: Boolean,
    val dynamicCoverCustomFolders: List<String>,
)

private data class PlayerSettingsDynamicCover(
    val dynamicCoverEnabled: Boolean,
    val dynamicCoverCustomFolders: List<String>
)

private data class PlayerSettingsVisualizer(
    val enabled: Boolean,
    val opacity: Int
)

private data class PlayerSettingsGroupBFlagsPart1(
    val beautifulLyricsBackground: Boolean,
    val showSongAnnotation: Boolean,
    val coverSwipeEnabled: Boolean
)

private data class PlayerSettingsGroupBFlags(
    val beautifulLyricsBackground: Boolean,
    val showSongAnnotation: Boolean,
    val coverSwipeEnabled: Boolean,
    val playerTitlePosition: Int,
    val playerPageStyle: Int,
    val playerLandscapeStyle: Int,
    val playerKeepScreenOn: Boolean
)

private data class PlayerSettingsGroupB(
    val immersiveAlbumCover: Boolean,
    val coverContentColor: Boolean,
    val beautifulLyricsBackground: Boolean,
    val showSongAnnotation: Boolean,
    val coverSwipeEnabled: Boolean,
    val playerTitlePosition: Int,
    val playerPageStyle: Int,
    val playerLandscapeStyle: Int,
    val playerKeepScreenOn: Boolean
)

private data class PlayerSettingsGroupC(
    val metadataEditorId: String,
    val lyricTimingEditorId: String,
    val sleepTimerCustomMinutes: Int,
    val sleepTimerStopAfterCurrent: Boolean
)

private data class PlayerSettingsGroupD(
    val lyricPageKeepScreenOn: Boolean,
    val appleMusicLyricsWordLift: Boolean,
    val lyricPerspectiveEffect: Boolean,
    val lyricPerspectiveYAngle: Int,
    val playerLyricTextAlign: Int
)

@Composable
internal fun rememberPlayerScreenSettings(settingsManager: SettingsManager): PlayerScreenSettings {
    val flow: Flow<PlayerScreenSettings> = remember(settingsManager) {
        val visualizer = combine(
            settingsManager.audioVisualizerEnabled,
            settingsManager.audioVisualizerOpacity
        ) { enabled, opacity ->
            PlayerSettingsVisualizer(enabled, opacity)
        }
        val dynamicCoverSettings = combine(
            settingsManager.dynamicCoverEnabled,
            settingsManager.dynamicCoverCustomFolders
        ) { enabled, customFolders ->
            PlayerSettingsDynamicCover(enabled, customFolders)
        }
        val groupA = combine(
            settingsManager.playerTapSeekEnabled,
            settingsManager.playerShowTotalDuration,
            settingsManager.lyricSourceMode,
            visualizer,
            dynamicCoverSettings
        ) { tapSeek, showTotal, lyricSource, visualizerState, dynamicCover ->
            PlayerSettingsGroupA(
                playerTapSeekEnabled = tapSeek,
                playerShowTotalDuration = showTotal,
                lyricSourceMode = lyricSource,
                audioVisualizerEnabled = visualizerState.enabled,
                audioVisualizerOpacity = visualizerState.opacity,
                dynamicCoverEnabled = dynamicCover.dynamicCoverEnabled,
                dynamicCoverCustomFolders = dynamicCover.dynamicCoverCustomFolders
            )
        }
        val groupBFlagsPart1 = combine(
            settingsManager.playerBeautifulLyricsBackground,
            settingsManager.playerShowSongAnnotation,
            settingsManager.playerCoverSwipeEnabled
        ) { beautifulLyrics, showAnnotation, coverSwipe ->
            PlayerSettingsGroupBFlagsPart1(
                beautifulLyrics,
                showAnnotation,
                coverSwipe
            )
        }
        val groupBFlags = combine(
            groupBFlagsPart1,
            settingsManager.playerTitlePosition,
            settingsManager.playerPageStyle,
            settingsManager.playerLandscapeStyle,
            settingsManager.playerKeepScreenOn
        ) { part1, titlePosition, pageStyle, landscapeStyle, keepScreenOn ->
            PlayerSettingsGroupBFlags(
                beautifulLyricsBackground = part1.beautifulLyricsBackground,
                showSongAnnotation = part1.showSongAnnotation,
                coverSwipeEnabled = part1.coverSwipeEnabled,
                playerTitlePosition = titlePosition,
                playerPageStyle = pageStyle,
                playerLandscapeStyle = landscapeStyle,
                playerKeepScreenOn = keepScreenOn
            )
        }
        val groupB = combine(
            settingsManager.playerImmersiveCover,
            settingsManager.playerCoverContentColor,
            groupBFlags
        ) { immersive, coverContentColor, flags ->
            PlayerSettingsGroupB(
                immersiveAlbumCover = immersive,
                coverContentColor = coverContentColor,
                beautifulLyricsBackground = flags.beautifulLyricsBackground,
                showSongAnnotation = flags.showSongAnnotation,
                coverSwipeEnabled = flags.coverSwipeEnabled,
                playerTitlePosition = flags.playerTitlePosition,
                playerPageStyle = flags.playerPageStyle,
                playerLandscapeStyle = flags.playerLandscapeStyle,
                playerKeepScreenOn = flags.playerKeepScreenOn,
            )
        }
        val groupC = combine(
            settingsManager.metadataEditorId,
            settingsManager.lyricTimingEditorId,
            settingsManager.sleepTimerCustomMinutes,
            settingsManager.sleepTimerStopAfterCurrent
        ) { metadataId, timingId, customMinutes, stopAfterCurrent ->
            PlayerSettingsGroupC(metadataId, timingId, customMinutes, stopAfterCurrent)
        }
        val groupD = combine(
            settingsManager.lyricPageKeepScreenOn,
            settingsManager.appleMusicLyricsWordLift,
            settingsManager.lyricPerspectiveEffect,
            settingsManager.lyricPerspectiveYAngle,
            settingsManager.playerLyricTextAlign
        ) { keepScreenOn, wordLiftEnabled, perspective, perspectiveYAngle, lyricTextAlign ->
            PlayerSettingsGroupD(
                lyricPageKeepScreenOn = keepScreenOn,
                appleMusicLyricsWordLift = wordLiftEnabled,
                lyricPerspectiveEffect = perspective,
                lyricPerspectiveYAngle = perspectiveYAngle,
                playerLyricTextAlign = lyricTextAlign
            )
        }
        combine(groupA, groupB, groupC, groupD) { a, b, c, d ->
            PlayerScreenSettings(
                playerTapSeekEnabled = a.playerTapSeekEnabled,
                playerShowTotalDuration = a.playerShowTotalDuration,
                lyricSourceMode = a.lyricSourceMode,
                audioVisualizerEnabled = a.audioVisualizerEnabled,
                audioVisualizerOpacity = a.audioVisualizerOpacity,
                dynamicCoverEnabled = a.dynamicCoverEnabled,
                dynamicCoverCustomFolders = a.dynamicCoverCustomFolders,
                immersiveAlbumCover = b.immersiveAlbumCover,
                coverContentColor = b.coverContentColor,
                beautifulLyricsBackground = b.beautifulLyricsBackground,
                showSongAnnotation = b.showSongAnnotation,
                coverSwipeEnabled = b.coverSwipeEnabled,
                playerTitlePosition = b.playerTitlePosition,
                playerPageStyle = b.playerPageStyle,
                playerLandscapeStyle = b.playerLandscapeStyle,
                playerKeepScreenOn = b.playerKeepScreenOn,
                metadataEditorId = c.metadataEditorId,
                lyricTimingEditorId = c.lyricTimingEditorId,
                sleepTimerCustomMinutes = c.sleepTimerCustomMinutes,
                sleepTimerStopAfterCurrent = c.sleepTimerStopAfterCurrent,
                lyricPageKeepScreenOn = d.lyricPageKeepScreenOn,
                appleMusicLyricsWordLift = d.appleMusicLyricsWordLift,
                lyricPerspectiveEffect = d.lyricPerspectiveEffect,
                lyricPerspectiveYAngle = d.lyricPerspectiveYAngle,
                playerLyricTextAlign = d.playerLyricTextAlign
            )
        }
    }
    val settings by flow.collectAsState(initial = PlayerScreenSettings())
    return settings
}
