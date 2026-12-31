package com.ella.music.ui.player

import android.graphics.Bitmap
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.ui.AspectRatioFrameLayout
import com.ella.music.data.SettingsManager
import com.ella.music.data.repository.CoverUsage
import com.ella.music.data.repository.MusicRepository
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.ui.components.ArtworkUsage
import com.ella.music.ui.components.DefaultAlbumCover
import com.ella.music.ui.components.SafeCoverImage
import com.ella.music.ui.components.rememberSongArtworkState
import kotlin.math.abs

@Composable
internal fun LandscapeCoverModeBackground(
    palette: PlayerPalette,
    embeddedCover: Bitmap? = null,
    paletteBitmap: Bitmap? = null,
    currentPosition: Long,
    duration: Long,
    isPlaying: Boolean,
    videoDimAlpha: Float = 0.24f,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(palette.middle)) {
        // 流光背景裁剪后，横屏播放页用调色板渐变兜底。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.top, palette.middle, palette.bottom)
                    )
                )
        )
    }
}

/** One pager position drives dragging, settling and every card transform. */
@Composable
internal fun LandscapeCoverStack(
    currentSong: Song?,
    embeddedCover: Bitmap?,
    isPlaying: Boolean,
    playlist: List<Song>,
    selectedQueueIndex: Int = -1,
    onSelectSong: (Int) -> Unit,
    swipeEnabled: Boolean,
    coverWidthFraction: Float = 0.30f,
    onCenterCoverClick: (() -> Unit)? = null,
    centerOverlay: (@Composable BoxScope.() -> Unit)? = null,
    /** 封面墙模式下不画封面倒影：倒影会与两侧侧翻的封面打架，也多一次位图解码。 */
    hideReflection: Boolean = false,
    modifier: Modifier = Modifier
) {
    val songs = remember(playlist, currentSong) { playlist.ifEmpty { listOfNotNull(currentSong) } }
    if (songs.isEmpty()) return
    val songKey = currentSong?.playlistIdentityKey()
    val selectedIndex = remember(songs, songKey, selectedQueueIndex) {
        resolveCoverFlowQueueIndex(songs, songKey, selectedQueueIndex)
    }
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val coverFlowTilt by settingsManager.playerCoverFlowTilt.collectAsState(
        initial = SettingsManager.DEFAULT_PLAYER_COVERFLOW_TILT
    )
    val coverFlowDepth by settingsManager.playerCoverFlowDepth.collectAsState(
        initial = SettingsManager.DEFAULT_PLAYER_COVERFLOW_DEPTH
    )
    val coverFlowElastic by settingsManager.playerCoverFlowElastic.collectAsState(initial = true)
    val coverFlowVisibleGate by settingsManager.playerCoverFlowVisibleGate.collectAsState(initial = true)
    val pager = rememberPagerState(initialPage = selectedIndex) { songs.size }
    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestSelect by rememberUpdatedState(onSelectSong)
    val dragging by pager.interactionSource.collectIsDraggedAsState()
    val latestDragging by rememberUpdatedState(dragging)
    val sync = remember(pager, songs) { CoverFlowPlaybackSync() }
    var reconcileRevision by remember { mutableIntStateOf(0) }
    LaunchedEffect(pager, sync) {
        coroutineScope {
            var animation: Job? = null
            var acknowledgementTimeout: Job? = null
            snapshotFlow {
                CoverFlowSyncSnapshot(latestSelected, pager.settledPage,
                    pager.isScrollInProgress, latestDragging, reconcileRevision)
            }.collect { state ->
                when (val command = sync.update(state)) {
                    CoverFlowSyncCommand.None -> Unit
                    CoverFlowSyncCommand.CancelAnimation -> animation?.cancel()
                    is CoverFlowSyncCommand.Select -> {
                        animation?.cancel()
                        latestSelect(command.page)
                        acknowledgementTimeout?.cancel()
                        val serial = sync.requestSerial
                        acknowledgementTimeout = launch {
                            delay(1_500L)
                            if (sync.expirePending(serial)) reconcileRevision++
                        }
                    }
                    is CoverFlowSyncCommand.Scroll -> {
                        animation?.cancel()
                        animation = launch {
                            pager.animateScrollToPage(
                                command.page,
                                animationSpec = if (coverFlowElastic) {
                                    spring(
                                        dampingRatio = CoverFlowGeometry.FLING_DAMPING,
                                        stiffness = CoverFlowGeometry.FLING_STIFFNESS
                                    )
                                } else {
                                    tween(durationMillis = 200)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val coverSize = minOf(maxHeight * 0.84f, maxWidth * coverWidthFraction).coerceAtLeast(118.dp)
        val step = minOf(coverSize * 0.74f, 126.dp)
        HorizontalPager(
            state = pager, modifier = Modifier.fillMaxSize(),
            pageSize = PageSize.Fixed(step),
            contentPadding = PaddingValues(horizontal = ((maxWidth - step) / 2f).coerceAtLeast(0.dp)),
            beyondViewportPageCount = 2, userScrollEnabled = swipeEnabled && songs.size > 1,
            key = { page -> "${songs[page].playlistIdentityKey()}:$page" },
            flingBehavior = PagerDefaults.flingBehavior(
                pager,
                // 弹性 fling 替掉固定 tween(200ms)：
                // 固定时长在快速滑动时速度突变，观感是「一截一截」的；
                // 弹簧按当前速度续接，手感连贯。
                snapAnimationSpec = if (coverFlowElastic) {
                    spring(
                        dampingRatio = CoverFlowGeometry.FLING_DAMPING,
                        stiffness = CoverFlowGeometry.FLING_STIFFNESS
                    )
                } else {
                    tween(durationMillis = 200)
                }
            )
        ) { page ->
            val itemSong = songs[page]
            val isCenter = page == pager.currentPage
            val isCurrent = itemSong.playlistIdentityKey() == songKey
            // 几何统一交给纯函数算：每帧零分配，且 zIndex 按整数档位量化。
            val position = (page - pager.currentPage).toFloat() - pager.currentPageOffsetFraction
            val density = LocalDensity.current
            // 每帧复用同一个姿态对象：车机小堆，每帧新建对象会推高 GC。
            val pose = remember { CoverFlowPose() }
            CoverFlowGeometry.pose(
                position = position,
                maxTiltDegrees = coverFlowTilt.toFloat(),
                depthScale = coverFlowDepth / 100f,
                cameraDistance = 18f * density.density,
                coverSizePx = with(density) { coverSize.toPx() },
                out = pose
            )
            // 可见性门控：太远的封面完全不参与绘制，也不进布局。
            if (coverFlowVisibleGate && !pose.visible) return@HorizontalPager
            val coverModifier = Modifier.requiredSize(coverSize)
                .zIndex(pose.zIndex)
                .graphicsLayer {
                    val distance = abs(position)
                    translationY = 8.dp.toPx() * distance
                    // 中心前凸：相机距离由 pose 给出（中心更近 = 透视更强 = 视觉上顶出）。
                    // 中心前凸：中心项额外放大，视觉上顶出到观众一侧。
                    scaleX = pose.scale
                    scaleY = pose.scale
                    alpha = pose.alpha
                    rotationY = pose.tiltDegrees
                    cameraDistance = pose.cameraDistance
                }
            Box(modifier = if (isCenter && onCenterCoverClick != null)
                coverModifier.playerNoIndicationClick(onCenterCoverClick) else coverModifier,
                contentAlignment = Alignment.Center) {
                // 封面墙模式不画倒影：倒影是平面页的元素，在立体书架里会
                // 和两侧侧翻的封面打架，而且要额外再加载一张封面位图。
                if (!hideReflection) {
                    LandscapeCoverReflection(itemSong, embeddedCover.takeIf { isCurrent },
                        cornerRadius = 14.dp, alpha = 0.28f)
                }
                Box(Modifier.matchParentSize().playerMorphArtwork(enabled = isCenter).clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    LandscapeStackCoverImage(itemSong, embeddedCover.takeIf { isCurrent }, Modifier.fillMaxSize())
                    if (!isCenter) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.20f)))
                    if (isCenter && isCurrent && centerOverlay != null) centerOverlay()
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.LandscapeCoverReflection(
    song: Song,
    embeddedCover: Bitmap?,
    cornerRadius: androidx.compose.ui.unit.Dp,
    alpha: Float
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .align(Alignment.BottomCenter)
            .graphicsLayer {
                scaleY = -0.34f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                this.alpha = alpha
            }
            .clip(RoundedCornerShape(cornerRadius))
    ) {
        LandscapeStackCoverImage(
            song = song,
            embeddedCover = embeddedCover,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black,
                        0.52f to Color.Black.copy(alpha = 0.36f),
                        1f to Color.Transparent
                    )
                )
        )
    }
}

@Composable
internal fun LandscapeStackCoverImage(
    song: Song,
    embeddedCover: Bitmap?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember(context) { MusicRepository.getInstance(context) }
    val albumArtUri = remember(song.albumId) {
        repository.getAlbumArtUri(song.albumId)
    }
    val artworkState = rememberSongArtworkState(
        song = song,
        albumArtUri = albumArtUri,
        loadCoverArt = { target ->
            repository.getCoverArtBitmap(target, 512, CoverUsage.Player)
        },
        usage = ArtworkUsage.MiniPlayer,
        showDefaultWhenMissing = false
    )
    // 封面墙自己那份封面优先：它按歌曲缓存，换歌时不会先空一帧再出现；
    // 播放器的 embeddedCover 只在封面墙那份还没解出来时兜底。
    val coverModel = artworkState.model ?: embeddedCover
    if (coverModel != null) {
        SafeCoverImage(
            model = coverModel,
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Fit,
            sizePx = 512,
            loadOriginal = true,
            showDefaultPlaceholder = false
        )
    } else {
        DefaultAlbumCover(modifier = modifier)
    }
}
