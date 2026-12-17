package com.ella.music.ui.player

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.SettingsManager

@Composable
internal fun PlayerLandscapeOverlayHost(
    context: Context,
    expanded: Boolean,
    layoutStyle: Int,
    song: Song?,
    embeddedCover: Bitmap?,
    paletteBitmap: Bitmap?,
    annotation: String,
    isPlaying: Boolean,
    playWhenReady: Boolean,
    currentPosition: Long,
    duration: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    audioInfo: AudioInfo?,
    palette: PlayerPalette,
    lyrics: List<LyricLine>,
    currentLyricIndex: Int,
    showTranslation: Boolean,
    showPronunciation: Boolean,
    fontFamily: FontFamily?,
    translationFontFamily: FontFamily? = fontFamily,
    fontPath: String,
    fontWeight: FontWeight,
    fontScale: Float,
    secondaryFontScale: Float,
    primaryTextSizeSp: Float,
    secondaryTextSizeSp: Float,
    showTotalDuration: Boolean,
    queueExpanded: Boolean,
    playlist: List<Song>,
    selectedQueueIndex: Int = -1,
    audioSessionId: Int,
    visualizerEnabled: Boolean,
    visualizerOpacity: Float,
    coverSwipeEnabled: Boolean,
    beautifulLyricsBackground: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleQueue: () -> Unit,
    onDismissQueue: () -> Unit,
    onLyricLineClick: (LyricLine) -> Unit,
    onLyricLineLongClick: (LyricLine) -> Unit,
    onSeekProgress: (Float) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onPrevious: () -> Unit,
    onSwipePrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onQueueSongClick: (Int) -> Unit,
    onRemoveQueueSong: (Int) -> Unit,
    onMoveQueueSong: (Int, Int) -> Unit,
    onAddQueueToPlaylist: () -> Unit,
    onClearQueue: () -> Unit,
    onArtist: () -> Unit,
    onDismiss: () -> Unit,
    interceptBack: Boolean = true,
    showBackButton: Boolean = true,
    forceLandscape: Boolean = true
) {
    if (!expanded) return

    ForceLandscapePlayerBars(onDismiss = onDismiss, interceptBack = interceptBack, forceLandscape = forceLandscape)
    if (layoutStyle == SettingsManager.PLAYER_LANDSCAPE_STYLE_WIDE) return

    LandscapeCoverPlaybackOverlay(
        song = song,
        embeddedCover = embeddedCover,
        paletteBitmap = paletteBitmap,
        annotation = annotation,
        isPlaying = isPlaying,
        currentPosition = currentPosition,
        duration = duration,
        shuffleEnabled = shuffleEnabled,
        repeatMode = repeatMode,
        audioInfo = audioInfo,
        palette = palette,
        lyrics = lyrics,
        currentLyricIndex = currentLyricIndex,
        showTranslation = showTranslation,
        showPronunciation = showPronunciation,
        fontFamily = fontFamily,
        translationFontFamily = translationFontFamily,
        fontPath = fontPath,
        fontWeight = fontWeight,
        fontScale = fontScale,
        secondaryFontScale = secondaryFontScale,
        primaryTextSizeSp = primaryTextSizeSp,
        secondaryTextSizeSp = secondaryTextSizeSp,
        showTotalDuration = showTotalDuration,
        queueExpanded = queueExpanded,
        playlist = playlist,
        selectedQueueIndex = selectedQueueIndex,
        audioSessionId = audioSessionId,
        visualizerEnabled = visualizerEnabled,
        visualizerOpacity = visualizerOpacity,
        coverSwipeEnabled = coverSwipeEnabled,
        beautifulLyricsBackground = beautifulLyricsBackground,
        hideNeighborCoversInitially = false,
        isFavorite = isFavorite,
        onToggleFavorite = onToggleFavorite,
        onToggleQueue = onToggleQueue,
        onDismissQueue = onDismissQueue,
        onLyricLineClick = onLyricLineClick,
        onLyricLineLongClick = onLyricLineLongClick,
        onSeek = onSeekProgress,
        onCyclePlaybackMode = onCyclePlaybackMode,
        onPrevious = onPrevious,
        onSwipePrevious = onSwipePrevious,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onQueueSongClick = onQueueSongClick,
        onRemoveQueueSong = onRemoveQueueSong,
        onMoveQueueSong = onMoveQueueSong,
        onAddQueueToPlaylist = onAddQueueToPlaylist,
        onClearQueue = onClearQueue,
        onArtist = onArtist,
        onDismiss = onDismiss,
        showBackButton = showBackButton,
        modifier = Modifier.fillMaxSize()
    )
}
