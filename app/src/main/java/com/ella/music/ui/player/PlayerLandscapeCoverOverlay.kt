@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.ella.music.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.SettingsManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Mic
import com.ella.music.ui.components.GlassChevronBackwardIcon

/**
 * CoverFlow 模式下 mini 歌词槽的固定高度。
 *
 * 封面墙用 weight(1f) 撑满剩余空间，歌词槽若只有最小高度就会被顶到屏幕最下沿、
 * 贴着边缘看不见。给固定高度后封面墙相应变矮，封面整体上移，歌词也落在屏内。
 */
internal val COVER_FLOW_LYRIC_SLOT_HEIGHT = 56.dp

@Composable
internal fun LandscapeCoverPlaybackOverlay(
    song: Song?,
    embeddedCover: Bitmap?,
    paletteBitmap: Bitmap?,
    annotation: String,
    isPlaying: Boolean,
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
    hideNeighborCoversInitially: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleQueue: () -> Unit,
    onDismissQueue: () -> Unit,
    onLyricLineClick: (LyricLine) -> Unit,
    onLyricLineLongClick: (LyricLine) -> Unit,
    onSeek: (Float) -> Unit,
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
    showBackButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val reserveHiddenSystemBars by settingsManager.systemBarsReserveSpace.collectAsState(
        initial = SettingsManager.DEFAULT_SYSTEM_BARS_RESERVE_SPACE
    )
    val lyricPosition = currentPosition

    val songKey = remember(song) { song?.playlistIdentityKey() }
    val swipeThresholdPx = with(LocalDensity.current) { 92.dp.toPx() }
    val swipeScope = rememberCoroutineScope()
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragSettleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val latestPrevious by rememberUpdatedState(onSwipePrevious)
    val latestNext by rememberUpdatedState(onNext)
    fun settleCoverDrag() {
        dragSettleJob?.cancel()
        dragSettleJob = swipeScope.launch {
            animate(dragOffset, 0f, animationSpec = tween(durationMillis = 200)) { value, _ -> dragOffset = value }
        }
    }
    var coverControlsVisible by remember(songKey) { mutableStateOf(false) }
    var coverControlsInteraction by remember(songKey) { mutableStateOf(0) }
    // Entering through the cover's MV rotation starts in the focused, Spotify-like layout.
    var hideNeighborCovers by remember(songKey, hideNeighborCoversInitially) {
        mutableStateOf(hideNeighborCoversInitially)
    }
    // 有歌词时启用封面墙下方的 mini 歌词槽：封面墙去掉了倒影，
    // 原本倒影的位置空出来放歌词，底部就不必再铺一整块歌词。
    val coverFlowLyricSlot = !hideNeighborCovers && lyrics.isNotEmpty()
    LaunchedEffect(coverControlsVisible, coverControlsInteraction) {
        if (coverControlsVisible) {
            delay(2_000L)
            coverControlsVisible = false
        }
    }
    suspend fun PointerInputScope.detectCoverSwipeToSkip() {
        detectHorizontalDragGestures(
            onDragStart = { dragSettleJob?.cancel() },
            onDragCancel = { settleCoverDrag() },
            onDragEnd = {
                val travel = dragOffset
                settleCoverDrag()
                when {
                    travel > swipeThresholdPx -> latestPrevious()
                    travel < -swipeThresholdPx -> latestNext()
                }
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                dragOffset += dragAmount
            }
        )
    }

    Box(
        modifier = modifier
            .background(palette.middle)
            // The landscape overlay is drawn after the portrait player and owns the whole
            // window. When the user chooses to use hidden-bar pixels, consume the stable insets
            // here so the inner controls cannot recreate a black/white strip around the cover.
            .then(
                if (!reserveHiddenSystemBars) {
                    Modifier
                        .consumeWindowInsets(WindowInsets.statusBarsIgnoringVisibility)
                        .consumeWindowInsets(WindowInsets.navigationBarsIgnoringVisibility)
                } else {
                    Modifier
                }
            )
            .then(
                if (coverSwipeEnabled && hideNeighborCovers) {
                    Modifier.pointerInput(coverSwipeEnabled, hideNeighborCovers) {
                        detectCoverSwipeToSkip()
                    }
                } else {
                    Modifier
                }
            )
    ) {
        LandscapeCoverModeBackground(
            palette = palette,
            embeddedCover = embeddedCover,
            paletteBitmap = paletteBitmap,
            currentPosition = currentPosition,
            duration = duration,
            isPlaying = isPlaying,
            // The MV landscape style keeps this focused layout even when no local MV exists.
            // In that case the background falls back to the palette gradient instead of becoming
            // a static flat colour.
            videoDimAlpha = 0.24f,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                // 底部留更多余量：mini 歌词要稳稳落在屏内，不能贴着屏幕边缘。
                .padding(top = 20.dp, bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!hideNeighborCovers) {
                Text(
                    text = song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name),
                    color = LocalPlayerContentColor.current.copy(alpha = 0.96f),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 96.dp)
                )
                Text(
                    text = song?.artist?.takeIf { it.isNotBlank() } ?: stringResource(R.string.player_unknown_artist),
                    color = LocalPlayerContentColor.current.copy(alpha = 0.52f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 96.dp, vertical = 2.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = if (hideNeighborCovers) 0.dp else 18.dp)
                    // 封面墙模式：底部让出 mini 歌词的位置。
                    // 封面在剩下的区域里居中，因此整体上移；歌词也落在屏内而不是贴着下沿。
                    .padding(bottom = if (coverFlowLyricSlot) 40.dp else 0.dp)
                    // Follow the finger (damped) so swiping the cover wall feels direct; the
                    // offset springs back to 0 on release while the song change re-centers.
                    .graphicsLayer { if (hideNeighborCovers) translationX = dragOffset * 0.5f }
,
                contentAlignment = Alignment.Center
            ) {
                when {
                    // Fullscreen from the portrait MV page used to replace the picture with
                    // the side lyric pane. Keep the resolved video full-bleed; the mic button
                    // still turns KTV lyrics on over that video.
                    hideNeighborCovers -> Unit
                    else -> {
                        LandscapeCoverStack(
                            currentSong = song,
                            embeddedCover = embeddedCover,
                            isPlaying = isPlaying,
                            playlist = playlist,
                            selectedQueueIndex = selectedQueueIndex,
                            onSelectSong = onQueueSongClick,
                            swipeEnabled = coverSwipeEnabled,
                            onCenterCoverClick = {
                                coverControlsVisible = true
                                coverControlsInteraction++
                            },
                            // 封面墙模式不画封面倒影，倒影那块位置改放 mini 歌词。
                            hideReflection = true,
                            centerOverlay = if (coverControlsVisible) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(74.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.34f))
                                                .playerNoIndicationClick {
                                                    coverControlsVisible = true
                                                    coverControlsInteraction++
                                                    onPlayPause()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CenteredPlayPauseGlyph(
                                                isPlaying = isPlaying,
                                                tint = LocalPlayerContentColor.current.copy(alpha = 0.96f),
                                                modifier = Modifier.size(42.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            if (!hideNeighborCovers) {
                Spacer(modifier = Modifier.height(8.dp))
            }
            // 封面墙模式下，mini 歌词落在封面正下方（原倒影所在的位置）：
            // 倒影已移除，这里正好把空出来的地方填上，不额外占用纵向空间。
            if (coverFlowLyricSlot) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 固定高度而不是最小高度：封面墙用 weight(1f) 撑满剩余空间，
                        // 歌词槽若只有最小高度，就会被顶到屏幕最下沿、贴着边缘看不见。
                        // 给它确定的高度，封面墙相应变矮、封面整体上移，歌词也上移。
                        .height(COVER_FLOW_LYRIC_SLOT_HEIGHT)
                        .padding(horizontal = 34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CoverFlowMiniLyric(
                        lyric = lyrics.getOrNull(currentLyricIndex),
                        background = palette.bottom,
                    )
                }
            }
            // 封面墙模式下 mini 歌词已经占了封面下方的位置，底部不再重复铺一份歌词。
            if (!hideNeighborCovers && lyrics.isNotEmpty() && !coverFlowLyricSlot) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .padding(horizontal = 34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CoverFlowLyricPreview(lyrics, currentLyricIndex, lyricPosition, isPlaying,
                        0L, showTranslation, fontFamily, translationFontFamily,
                        onSeek = { position -> onSeek((position.toFloat() / duration.coerceAtLeast(1)).coerceIn(0f, 1f)) })
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
        if (hideNeighborCovers) {
            CompactLandscapeNowPlaying(
                song = song,
                embeddedCover = embeddedCover,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 26.dp, bottom = 22.dp)
            )
        }
        if (showBackButton) {
            Box(
                modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 26.dp, start = 28.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GlassChevronBackwardIcon,
                    contentDescription = stringResource(R.string.common_back),
                    tint = LocalPlayerContentColor.current.copy(alpha = 0.92f),
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactLandscapeNowPlaying(
    song: Song?,
    embeddedCover: Bitmap?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .playerMorphArtwork()
                .clip(RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            val current = song
            if (current != null) {
                LandscapeStackCoverImage(
                    song = current,
                    embeddedCover = embeddedCover,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(
            modifier = Modifier
                .width(184.dp)
                .padding(start = 10.dp, end = 8.dp)
        ) {
            Text(
                text = song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name),
                color = LocalPlayerContentColor.current.copy(alpha = 0.96f),
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
            Text(
                text = song?.artist?.takeIf { it.isNotBlank() } ?: stringResource(R.string.player_unknown_artist),
                color = LocalPlayerContentColor.current.copy(alpha = 0.62f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
