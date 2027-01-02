@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.ella.music.ui.player

import androidx.compose.foundation.gestures.detectTapGestures

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.jvm.JvmSerializableLambda
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.ui.components.ArtworkUsage
import com.ella.music.ui.components.CoverPreviewDialog
import com.ella.music.ui.components.DefaultAlbumCover
import com.ella.music.ui.components.PlayerQueueListIcon
import com.ella.music.ui.components.SafeCoverImage
import com.ella.music.ui.components.rememberSongArtworkState
import com.ella.music.data.ActionMenuIds
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.SettingsManager
import com.ella.music.data.repository.MusicRepository
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.AbRepeatState
import com.ella.music.viewmodel.PlayerViewModel
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text


/**
 * 播放页歌词面板是否可用。
 *
 * 「本地歌词搜索」或「在线歌词搜索」任一开启，歌词按钮就可点、歌词面板可开；
 * 两者都关闭时按钮置灰，右侧固定为队列面板（设置 → 歌词）。
 */
internal fun lyricsPanelAvailable(localLyricSearchEnabled: Boolean, onlineLyricsEnabled: Boolean): Boolean =
    localLyricSearchEnabled || onlineLyricsEnabled

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun CoverPlayerPage(
    context: Context,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    song: Song?,
    embeddedCover: Bitmap?,
    paletteBitmap: Bitmap?,
    annotation: String,
    immersiveAlbumCover: Boolean,
    coverContentColor: Boolean,
    isPlaying: Boolean,
    currentPosition: Long,
    duration: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    abRepeatState: AbRepeatState,
    audioInfo: AudioInfo?,
    palette: PlayerPalette,
    lyrics: List<LyricLine>,
    lyricsLoading: Boolean,
    currentLyricIndex: Int,
    miniLyricLine: LyricLine?,
    showTranslation: Boolean,
    showPronunciation: Boolean,
    lyricPageKeepScreenOn: Boolean,
    appleMusicWordLiftEnabled: Boolean,
    lyricFormatAvailability: MusicRepository.LyricFormatAvailability,
    preferTtmlLyrics: Boolean?,
    lyricSourceMode: Int,
    lyricLayoutProfile: PlayerLyricLayoutProfile,
    fontFamily: FontFamily?,
    translationFontFamily: FontFamily? = fontFamily,
    fontPath: String,
    fontWeight: FontWeight,
    fontScale: Float,
    secondaryFontScale: Float,
    primaryTextSizeSp: Float,
    secondaryTextSizeSp: Float,
    lyricPerspectiveEffect: Boolean,
    lyricPerspectiveYAngle: Int,
    lyricTextAlign: Int,
    playerTapSeekEnabled: Boolean,
    playerShowTotalDuration: Boolean,
    coverSwipeEnabled: Boolean,
    playerTitlePosition: Int,
    playerPageStyle: Int,
    defaultAppleMusicShowLyrics: Boolean = false,
    showPlayerKeepScreenOnAction: Boolean,
    playerKeepScreenOn: Boolean,
    menuExpanded: Boolean,
    queueExpanded: Boolean,
    playlist: List<Song>,
    librarySongs: List<Song> = emptyList(),
    currentQueueIndexHint: Int = -1,
    favoriteSongKeys: Set<String> = emptySet(),
    loadSongRating: (Song) -> Int = { 0 },
    sleepTimerEndRealtimeMs: Long?,
    stopAfterCurrentEnabled: Boolean,
    sleepTimerCustomMinutes: Int,
    sleepTimerStopAfterCurrent: Boolean,
    playbackSpeed: Float,
    playbackPitch: Float,
    isFavorite: Boolean,
    audioSessionId: Int,
    visualizerEnabled: Boolean,
    visualizerOpacity: Float,
    visualizerOpacityPercent: Int,
    lyricOffsetMs: Long,
    metadataEditorId: String,
    lyricTimingEditorId: String,
    onVisualizerEnabled: (Boolean) -> Unit,
    onVisualizerOpacityChange: (Int) -> Unit,
    onPlayerKeepScreenOnChange: (Boolean) -> Unit,
    onToggleMenu: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismissMenu: () -> Unit,
    /** 车机：最小化播放页（收起播放页回到主界面，播放继续）。 */
    onMinimizePlayer: (() -> Unit)? = null,
    onToggleQueue: () -> Unit,
    onDismissQueue: () -> Unit,
    onShowLyrics: () -> Unit,
    onLyricLineClick: (LyricLine) -> Unit,
    onLyricLineLongClick: (LyricLine) -> Unit,
    /** #727: opening blank-lyric scrubs preview through the seek bar and commit on release. */
    onOpeningLyricPreview: ((Long?) -> Unit)? = null,
    onOpeningLyricCommit: ((Long) -> Unit)? = null,
    onTogglePronunciation: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleLyricKeepScreenOn: () -> Unit,
    onToggleLyricPerspectiveEffect: () -> Unit,
    onLyricPerspectiveYAngle: (Int) -> Unit,
    onLyricSourceMode: (Int) -> Unit,
    onLyricFormatPreference: (Boolean) -> Unit,
    onLyricFontScale: (Float) -> Unit,
    onLyricSecondaryFontScale: (Float) -> Unit,
    onLyricPrimaryTextSize: (Float) -> Unit,
    onLyricSecondaryTextSize: (Float) -> Unit,
    onSeek: (Float) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onAbRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onSwipePrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onQueueSongClick: (Int) -> Unit,
    onRemoveQueueSong: (Int) -> Unit,
    onMoveQueueSong: (Int, Int) -> Unit,
    onAddQueueToPlaylist: () -> Unit,
    onClearQueue: () -> Unit,
    onAlbum: () -> Unit,
    onArtist: () -> Unit,
    onNavigateToAlbumId: (Long) -> Unit,
    onNavigateToArtistName: (String) -> Unit,
    onDownload: () -> Unit,
    onLandscape: () -> Unit,
    onLyricTheater: () -> Unit,
    onSongInfo: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShareSong: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onSetRating: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onDeleteSong: () -> Unit,
    onEditMetadata: () -> Unit,
    onLyricTiming: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenMetadataEditor: () -> Unit,
    onStopAfterCurrent: (Boolean) -> Unit,
    onTimer: (Int) -> Unit,
    onCustomTimerMinutes: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onSpeed: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onLyricOffset: (Long) -> Unit,
    actionMenuInitialPage: PlayerActionSheetPage,
    drawBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    val playWhenReady by playerViewModel.playWhenReady.collectAsState()
    val previousSong by playerViewModel.previousSong.collectAsState()
    val nextSong by playerViewModel.nextSong.collectAsState()
    val sleepTimerSongKeys by playerViewModel.sleepTimerStopAfterSongKeys.collectAsState()
    val isActuallyPaused = !isPlaying && !playWhenReady
    // The transport glyph must reflect the player's actual transport state. playWhenReady only
    // describes the request/intent to play and remains true while buffering or after a stale
    // controller snapshot, which can make the icon disagree with the sound.
    val visualIsPlaying = isPlaying
    // While the new track's model is still resolving, keep serving the previous track's
    // resolved model so cover surfaces never drop to the default placeholder mid-switch.
    var lastResolvedCoverModel by remember { mutableStateOf<Any?>(null) }
    val staticCoverPreviewModel by produceState<Any?>(
        initialValue = resolveCoverPreviewModel(song, null) ?: lastResolvedCoverModel,
        song?.let {
            listOf(it.playlistIdentityKey(), it.dateModified, it.fileSize, it.coverUrl).joinToString("|")
        }
    ) {
        value = withContext(Dispatchers.IO) {
            preferredCoverPreviewModel(
                originalModel = song?.let(playerViewModel::getOriginalCoverModel),
                decodedFallback = resolveCoverPreviewModel(song, null)
            )
        }
    }
    LaunchedEffect(staticCoverPreviewModel) {
        if (staticCoverPreviewModel != null) lastResolvedCoverModel = staticCoverPreviewModel
    }
    // A decoded player bitmap is only a display fallback. Preview and the cover surface must
    // keep the original file/embedded bytes, otherwise Coil's ORIGINAL request still shows the
    // downsampled thumbnail (#609).
    val resolvedStaticCoverPreviewModel = preferredCoverPreviewModel(
        originalModel = staticCoverPreviewModel,
        decodedFallback = embeddedCover
    )
    // Keep one painter alive above the Apple Music cover/lyrics switch. The two layouts use the
    // same artwork at different bounds; recreating AsyncImage inside AnimatedContent briefly
    // cleared the painter and produced a visible flash on tablets.
    val stableArtworkRequest = remember(context, resolvedStaticCoverPreviewModel) {
        ImageRequest.Builder(context)
            .data(resolvedStaticCoverPreviewModel)
            .size(2048)
            .build()
    }
    val rawArtworkPainter = rememberAsyncImagePainter(model = stableArtworkRequest)
    // Sticky painter: keeps drawing the previous track's decoded artwork while the next
    // request is in flight, so switching songs never flashes the empty/default frame.
    val stableArtworkPainter = remember { RetainedArtworkPainter() }
    val artworkPainterState by rawArtworkPainter.state.collectAsState()
    if (artworkPainterState is AsyncImagePainter.State.Success) {
        stableArtworkPainter.inner = artworkPainterState.painter
    } else if (stableArtworkRequest.data == null) {
        stableArtworkPainter.inner = null
    }
    // Keep an opened preview as a snapshot.  Changing tracks must update the player behind the
    // dialog, not dismiss or replace the artwork the user is currently inspecting.
    var previewCover by remember { mutableStateOf<PlayerCoverPreview?>(null) }
    // 车机版裁剪：长按封面查看原图的功能整体下线，设置项同步移除。
    val coverLongPressPreviewEnabled = false
    // #781 当前行歌词位置: every cover-page lyric surface anchors the current row at the
    // shared user position (ten-thousandths of its viewport height).
    val lyricFocusPosition by playerViewModel.settingsManager.playerLyricFocusPosition
        .collectAsState(
            initial = LocalAppleMusicLyricsViewPreferences.current?.focusPosition
                ?: SettingsManager.DEFAULT_PLAYER_LYRIC_FOCUS_POSITION
        )
    val lyricFocusRatio = lyricFocusPosition / 10_000f
    val immersiveLyricSwipeEnabled by playerViewModel.settingsManager.playerImmersiveLyricSwipe
        .collectAsState(initial = false)
    val appleMusicImmersiveSquareCover by playerViewModel.settingsManager.appleMusicPlayerImmersiveCover
        .collectAsState(initial = false)
    val centerTitle by playerViewModel.settingsManager.playerCenterTitle.collectAsState(initial = false)
    val appleMusicUseAppleFavorite by playerViewModel.settingsManager.appleMusicUseAppleFavorite
        .collectAsState(initial = true)
    val systemBarsReserveSpace by playerViewModel.settingsManager.systemBarsReserveSpace
        .collectAsState(initial = SettingsManager.DEFAULT_SYSTEM_BARS_RESERVE_SPACE)
    val playerSystemBarsMode by playerViewModel.settingsManager.playerSystemBarsMode
        .collectAsState(initial = SettingsManager.DEFAULT_PLAYER_SYSTEM_BARS_MODE)
    val globalSystemBarsMode by playerViewModel.settingsManager.systemBarsMode
        .collectAsState(initial = SettingsManager.SYSTEM_BARS_MODE_SHOW_BOTH)
    val effectivePlayerSystemBarsMode = SettingsManager.playerSystemBarsEffectiveMode(
        playerMode = playerSystemBarsMode,
        globalMode = globalSystemBarsMode
    )
    val shouldReserveStatusBar = systemBarsReserveSpace || effectivePlayerSystemBarsMode !in setOf(
        SettingsManager.SYSTEM_BARS_MODE_HIDE_STATUS,
        SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
    )
    val shouldReserveNavigationBar = systemBarsReserveSpace || effectivePlayerSystemBarsMode !in setOf(
        SettingsManager.SYSTEM_BARS_MODE_HIDE_NAVIGATION,
        SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
    )
    val bluetoothDeviceName = rememberBluetoothOutputName()
    val queueLocked by playerViewModel.queueLocked.collectAsState()
    val rawNonImmersiveShortcuts by playerViewModel.settingsManager.nonImmersivePlayerShortcutItems
        .collectAsState(initial = SettingsManager.DEFAULT_NON_IMMERSIVE_PLAYER_SHORTCUT_ITEMS)
    val nonImmersiveShortcutIds = remember(rawNonImmersiveShortcuts) {
        if (rawNonImmersiveShortcuts.isBlank()) {
            emptyList()
        } else {
            rawNonImmersiveShortcuts.split(',')
                .filter { it.isNotBlank() && it in ActionMenuIds.playerShortcutCatalog }
                .distinct()
                .take(SettingsManager.MAX_NON_IMMERSIVE_PLAYER_SHORTCUT_ITEMS)
        }
    }
    val visibleNonImmersiveShortcutIds = remember(nonImmersiveShortcutIds, song) {
        nonImmersiveShortcutIds.filter { id ->
            ActionMenuIds.isAvailableFor(id, song)
        }
    }
    var localActionMenuPage by remember { mutableStateOf<PlayerActionSheetPage?>(null) }
    val executePlayerAction: (String) -> Unit = { actionId ->
        when (actionId) {
            ActionMenuIds.SPEED -> localActionMenuPage = PlayerActionSheetPage.Speed
            ActionMenuIds.EQUALIZER -> onOpenEqualizer()
            ActionMenuIds.TIMER -> localActionMenuPage = PlayerActionSheetPage.Timer
            ActionMenuIds.ADD_TO_PLAYLIST -> onAddToPlaylist()
            ActionMenuIds.PLAY_NEXT -> onPlayNext()
            ActionMenuIds.ADD_TO_QUEUE -> onAddToQueue()
            ActionMenuIds.SHARE -> onShareSong()
            ActionMenuIds.INFO -> onSongInfo()
            ActionMenuIds.AUDIO_OUTPUT -> localActionMenuPage = PlayerActionSheetPage.AudioOutput
            ActionMenuIds.CASTING -> openPlatformOutputSwitcher(context)
            ActionMenuIds.AB_REPEAT -> onAbRepeat()
            ActionMenuIds.LANDSCAPE -> onLandscape()
            ActionMenuIds.LYRIC_THEATER -> onLyricTheater()
            ActionMenuIds.LYRICS_DISPLAY -> localActionMenuPage = PlayerActionSheetPage.LyricDisplay
            ActionMenuIds.MINI_LYRICS_STYLE -> localActionMenuPage = PlayerActionSheetPage.MiniLyricStyle
            ActionMenuIds.VISUALIZER -> localActionMenuPage = PlayerActionSheetPage.Visualizer
            ActionMenuIds.LYRIC_TIMING -> onLyricTiming()
            ActionMenuIds.LYRIC_OFFSET -> localActionMenuPage = PlayerActionSheetPage.LyricOffset
            ActionMenuIds.KEEP_SCREEN_ON -> if (showPlayerKeepScreenOnAction) onPlayerKeepScreenOnChange(!playerKeepScreenOn)
            ActionMenuIds.DOWNLOAD -> onDownload()
            ActionMenuIds.DELETE -> onDeleteSong()
        }
    }
    val skipCoverSwipeModifier = rememberCoverSwipeModifier(
        swipeEnabled = coverSwipeEnabled,
        onSwipePrevious = onSwipePrevious,
        onSwipeNext = onNext,
        hintColor = palette.onBackground,
        previousSongTitle = previousSong?.title,
        nextSongTitle = nextSong?.title
    )
    val coverSwipeModifier = skipCoverSwipeModifier
    val defaultAppleMusicLyrics = defaultAppleMusicShowLyrics &&
        com.ella.music.data.SettingsManager.normalizePlayerPageStyle(playerPageStyle) ==
        com.ella.music.data.SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC
    // 车机：播放页右侧只有「队列面板」与「歌词面板」两种形态，二选一。
    // 进入播放页默认展开队列面板；手动收起队列时自动切到歌词面板，不再保留第三种空白形态。
    val rightPaneState = LocalPlayerRightPane.current
    // 「本地歌词搜索」或「在线歌词搜索」任一开启，歌词面板即可用；
    // 两者都关闭时：右侧强制队列面板，歌词按钮置灰不可点（设置 → 歌词）。
    val localLyricSearchEnabled by playerViewModel.settingsManager.localLyricSearchEnabled.collectAsState(
        initial = com.ella.music.data.SettingsManager.DEFAULT_LOCAL_LYRIC_SEARCH_ENABLED
    )
    val onlineLyricsEnabled by playerViewModel.settingsManager.onlineLyricsEnabled.collectAsState(
        initial = com.ella.music.data.SettingsManager.DEFAULT_ONLINE_LYRICS_ENABLED
    )
    val lyricsAvailable = lyricsPanelAvailable(localLyricSearchEnabled, onlineLyricsEnabled)
    LaunchedEffect(lyricsAvailable) {
        if (!lyricsAvailable && rightPaneState.value == PlayerRightPane.Lyrics) {
            rightPaneState.value = PlayerRightPane.Queue
        }
    }
    val appleMusicShowQueue = rightPaneState.value == PlayerRightPane.Queue
    val appleMusicShowLyrics = !appleMusicShowQueue && lyricsAvailable
    // Start hidden while lyrics are on 鈥?show chrome on enter, auto-hide after 3s; bottom third reveals it.
    var appleMusicChromeVisible by remember(defaultAppleMusicLyrics) {
        mutableStateOf(true)
    }
    var appleMusicChromeGeneration by remember { mutableIntStateOf(0) }
    fun revealAppleMusicChrome() {
        appleMusicChromeVisible = true
        appleMusicChromeGeneration++
    }
    LaunchedEffect(appleMusicShowLyrics) {
        if (appleMusicShowLyrics) {
            // Entering lyrics: keep transport visible, then auto-hide after delay.
            appleMusicChromeVisible = true
            appleMusicChromeGeneration++
        } else {
            appleMusicChromeVisible = true
            appleMusicChromeGeneration++
        }
    }
    LaunchedEffect(appleMusicShowLyrics, appleMusicChromeVisible, appleMusicChromeGeneration) {
        if (!appleMusicShowLyrics || !appleMusicChromeVisible) return@LaunchedEffect
        delay(3_000)
        appleMusicChromeVisible = false
    }
    val isAppleMusicLayout = com.ella.music.data.SettingsManager.normalizePlayerPageStyle(playerPageStyle) ==
        com.ella.music.data.SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC
    BackHandler(enabled = isAppleMusicLayout && lyricsAvailable) {
        // 车机：返回手势在「队列面板 / 歌词面板」两种形态之间切换，不退出播放页。
        val showQueue = !appleMusicShowQueue
        rightPaneState.value = if (showQueue) PlayerRightPane.Queue else PlayerRightPane.Lyrics
        PlayerQueuePanelState.dismissedByUser = !showQueue
        revealAppleMusicChrome()
    }

    // Keep this large captured closure out of invokedynamic lowering: its debug
    // DEX fails Android 16 verification when the cover page is first opened.
    CompositionLocalProvider(
        com.ella.music.ui.components.LocalRetainCoverArtwork provides true
    ) {
    BoxWithConstraints(modifier = modifier, content = @JvmSerializableLambda {
        // The shared player background may be a bright wallpaper or cover.  Its extracted
        // foreground color is not a reliable contrast signal, so use the root safety color
        // consistently for every page component that receives a palette directly.
        val pagePalette = palette.copy(onBackground = LocalPlayerContentColor.current)
        val selectedPlayerPageStyle =
            com.ella.music.data.SettingsManager.normalizePlayerPageStyle(playerPageStyle)
        @Composable
        fun StyledPlayerArtwork(
            cornerRadius: androidx.compose.ui.unit.Dp,
            modifier: Modifier = Modifier,
            contentScale: ContentScale = ContentScale.Fit,
            showOverlayBadges: Boolean = true,
            swipeModifier: Modifier = coverSwipeModifier
        ) {
            val coverShape = RoundedCornerShape(cornerRadius)
            Box(
                modifier = Modifier
                    .playerMorphArtwork()
                    .then(modifier)
                    .graphicsLayer {
                        shape = coverShape
                        clip = true
                    }
                    .clip(coverShape)
                    .then(
                        when {
                            coverLongPressPreviewEnabled && resolvedStaticCoverPreviewModel != null -> {
                                Modifier.combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        previewCover = PlayerCoverPreview(
                                            model = resolvedStaticCoverPreviewModel,
                                            title = song?.coverPreviewDisplayTitle().orEmpty(),
                                            saveName = song?.coverPreviewSaveName().orEmpty()
                                        )
                                    }
                                )
                            }
                            else -> Modifier
                        }
                    )
                    .then(swipeModifier),
                contentAlignment = Alignment.Center
            ) {
                AlbumArtView(
                    song = song,
                    embeddedCover = embeddedCover,
                    coverModel = resolvedStaticCoverPreviewModel,
                    artworkPainter = stableArtworkPainter,
                    cornerRadius = cornerRadius,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
                            }
        }

        @Composable
        fun AppleMusicFooterActions(height: androidx.compose.ui.unit.Dp = 56.dp) {
            val audioOutputState = rememberAudioOutputDeviceState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    PlayerTransportIconButton(onClick = {
                        if (selectedPlayerPageStyle == com.ella.music.data.SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC) {
                            // 车机：队列按钮在「队列面板 / 歌词面板」之间切换；
                            // 收起队列即自动切到歌词面板，右侧不会留空。
                            // 歌词搜索关闭时歌词面板停用：右侧固定队列，此按钮不切换。
                            val showQueue = if (lyricsAvailable) !appleMusicShowQueue else true
                            rightPaneState.value = if (showQueue) PlayerRightPane.Queue else PlayerRightPane.Lyrics
                            // 手动收起后本次会话不再自动展开；重新展开即恢复默认开启。
                            PlayerQueuePanelState.dismissedByUser = !showQueue
                            revealAppleMusicChrome()
                        } else {
                            onToggleQueue()
                        }
                    }) {
                        AppleQueueIcon(
                            color = pagePalette.onBackground.copy(alpha = if (appleMusicShowQueue) 1f else 0.90f),
                            active = appleMusicShowQueue,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    PlayerQueueSheet(
                        show = queueExpanded,
                        playlist = playlist,
                        currentSongKey = song?.playlistIdentityKey(),
                        currentQueueIndexHint = currentQueueIndexHint,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        queueLocked = queueLocked,
                        favoriteSongKeys = favoriteSongKeys,
                        onCyclePlaybackMode = onCyclePlaybackMode,
                        onToggleQueueLock = playerViewModel::toggleQueueLock,
                        onDismiss = onDismissQueue,
                        onSongClick = onQueueSongClick,
                        onRemoveSong = onRemoveQueueSong,
                        onMoveSong = onMoveQueueSong,
                        onRandomizeQueue = playerViewModel::randomizePlaylistOrder,
                        onAddQueueToPlaylist = onAddQueueToPlaylist,
                        onClearQueue = onClearQueue
                    )
                }
                // Apple Music 播放页中间按钮改为心形收藏：空心=未收藏，实心=已收藏。
                // 原音频输出/投屏功能裁减；收藏写入 favorites 歌单，首页「喜欢」同步。
                val songIsFavorite = song?.playlistIdentityKey()?.let { it in favoriteSongKeys } == true
                Box(contentAlignment = Alignment.Center) {
                    PlayerTransportIconButton(onClick = {
                        revealAppleMusicChrome()
                        onToggleFavorite()
                    }) {
                        Icon(
                            painter = painterResource(
                                if (songIsFavorite) R.drawable.ic_notification_favorite_filled
                                else R.drawable.ic_notification_favorite
                            ),
                            contentDescription = stringResource(if (songIsFavorite) R.string.common_unfavorite else R.string.common_favorite),
                            tint = if (songIsFavorite) Color(0xFFFF4D6D) else pagePalette.onBackground.copy(alpha = 0.90f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                PlayerTransportIconButton(onClick = {
                    when {
                        // 「本地歌词搜索」关闭时按钮置灰、点击无效果（设置 → 歌词）。
                        !lyricsAvailable -> Unit
                        selectedPlayerPageStyle == com.ella.music.data.SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC -> {
                            // 车机：歌词按钮在「歌词面板 / 队列面板」之间切换。
                            val showQueue = appleMusicShowQueue
                            rightPaneState.value = if (showQueue) PlayerRightPane.Lyrics else PlayerRightPane.Queue
                            PlayerQueuePanelState.dismissedByUser = showQueue
                            revealAppleMusicChrome()
                        }
                        else -> onShowLyrics()
                    }
                }) {
                    AppleLyricsIcon(
                        color = pagePalette.onBackground.copy(alpha = if (!lyricsAvailable) 0.28f else if (appleMusicShowLyrics) 1f else 0.72f),
                        active = appleMusicShowLyrics,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // 车机基线（安卓9 / 14寸 / 1080P 横屏）：宽屏 Apple Music 为唯一播放页形态，其余分支已裁剪。
        run {
            Box(modifier = Modifier.fillMaxSize()) {
                if (drawBackground) {
                    LandscapeCoverModeBackground(
                        palette = pagePalette,
                        embeddedCover = embeddedCover,
                        paletteBitmap = paletteBitmap,
                        currentPosition = currentPosition,
                        duration = duration,
                        isPlaying = isPlaying,
                                                modifier = Modifier.fillMaxSize()
                    )
                }
                @Composable
                fun AppleMusicWideNowPlayingColumn(
                    modifier: Modifier,
                    extraTopPadding: androidx.compose.ui.unit.Dp = 12.dp,
                    showCover: Boolean = true,
                    applySystemInsets: Boolean = true
                ) {
                    // 实际可见性：播放页收起 / 被遮挡时停止跑马灯与歌词帧时钟，
                    // 不能再用写死的 true，否则常驻期间后台每帧都在渲染活动歌词行。
                    val surfaceActive = LocalPlayerSurfaceActive.current
                    Column(
                        modifier = modifier
                            .then(
                                if (applySystemInsets) {
                                    Modifier
                                        .windowInsetsPadding(WindowInsets.statusBars)
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(
                                start = if (showCover) 20.dp else 8.dp,
                                end = 20.dp,
                                top = extraTopPadding,
                                bottom = 12.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (showCover) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                val coverSize = minOf(maxWidth * 0.86f, maxHeight)
                                StyledPlayerArtwork(
                                    cornerRadius = 18.dp,
                                    modifier = Modifier.size(coverSize)
                                )
                            }
                            // 行距收紧：把封面下方的固定占位让出来给方形封面，
                            // 间距仍留得住，不会挤在一起。
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (centerTitle) Spacer(Modifier.width(42.dp))
                            PlayerSongMetaText(
                                song = song,
                                annotation = annotation,
                                textAlign = if (centerTitle) TextAlign.Center else TextAlign.Start,
                                titleFontSize = 20.sp,
                                artistFontSize = 14.sp,
                                artistAlpha = 0.64f,
                                showArtistWithAnnotation = true,
                                contentColor = pagePalette.onBackground,
                                fontFamily = fontFamily,
                                 onArtistClick = onArtist,
                                 onTitleLongClick = onSongInfo,
                                titleMarqueeEnabled = surfaceActive,
                                artistMarqueeEnabled = surfaceActive,
                                modifier = Modifier
                                    .weight(1f)
                                    .widthIn(min = 0.dp)
                            )
                                PlayerHeaderAction(
                                kind = PlayerHeaderActionKind.More,
                                useAppleIcons = appleMusicUseAppleFavorite,
                                onClick = onToggleMenu
                            )
                        }
                        if (!showCover) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        PlayerProgressBlock(
                            currentPosition = currentPosition,
                            duration = duration,
                            song = song,
                            audioInfo = audioInfo,
                            bluetoothDeviceName = bluetoothDeviceName,
                            playbackModeLabel = if (false) "MV" else null,
                            isAppleMusic = true,
                            palette = pagePalette,
                            allowTapSeek = playerTapSeekEnabled,
                            showTotalDuration = playerShowTotalDuration,
                            onSeek = onSeek,
                            fontFamily = fontFamily,
                            onInfoLongPress = null
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LandscapeTransportControls(
                            isPlaying = visualIsPlaying,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            palette = pagePalette,
                            onCyclePlaybackMode = onCyclePlaybackMode,
                            onPrevious = onPrevious,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            controlHeight = 78.dp,
                            sideIconSize = 36.dp,
                            playButtonSize = 68.dp,
                            playIconSize = 42.dp,
                            useAppleMusicIcons = true
                        )
                        if (!showCover) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        // 底部按钮行同样收一点，图标本身只有 30~38dp，视觉上不挤。
                        AppleMusicFooterActions(height = 66.dp)
                    }
                }
                // 车机：右侧只有「队列面板 / 歌词面板」两种形态，用 AnimatedContent 平滑切换。
                AnimatedContent(
                    targetState = appleMusicShowQueue,
                    transitionSpec = {
                        // 淡入淡出 + 轻微位移与缩放：右侧面板像「一个换另一个」而不是两块硬切。
                        val enterDuration = 280
                        val exitDuration = 170
                        (fadeIn(tween(enterDuration)) +
                            slideInHorizontally(tween(enterDuration)) { it / 14 } +
                            scaleIn(tween(enterDuration), initialScale = 0.97f))
                            .togetherWith(
                                fadeOut(tween(exitDuration)) +
                                    slideOutHorizontally(tween(exitDuration)) { -it / 18 } +
                                    scaleOut(tween(exitDuration), targetScale = 1.03f)
                            )
                    },
                    label = "appleMusicRightPane"
                ) { showQueue ->
                    if (showQueue) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppleMusicWideNowPlayingColumn(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(0.40f),
                            extraTopPadding = 20.dp
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.60f)
                                .fillMaxHeight()
                                .padding(start = 20.dp)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            AppleMusicQueueSessionPage(
                                song = song,
                                embeddedCover = embeddedCover,
                                playlist = playlist,
                                currentQueueIndexHint = currentQueueIndexHint,
                                shuffleEnabled = shuffleEnabled,
                                repeatMode = repeatMode,
                                isFavorite = isFavorite,
                                pagePalette = pagePalette,
                                fontFamily = fontFamily,
                                compactWindow = false,
                                useAppleIcons = appleMusicUseAppleFavorite,
                                artworkPainter = stableArtworkPainter,
                                annotation = annotation,
                                onArtist = onArtist,
                                onToggleFavorite = onToggleFavorite,
                                onSongInfo = onToggleMenu,
                                onClearQueue = onClearQueue,
                                onToggleRepeat = { playerViewModel.toggleRepeat() },
                                onToggleShuffle = { playerViewModel.toggleShuffle() },
                                onSongClick = onQueueSongClick,
                                onMoveSong = onMoveQueueSong,
                                onRemoveSong = onRemoveQueueSong,
                                onDismissQueue = {
                                    // 关闭队列即自动切到歌词面板，本次会话不再自动展开队列。
                                    // 歌词搜索关闭时右侧固定队列：不切走，保持队列可见。
                                    rightPaneState.value = if (lyricsAvailable) PlayerRightPane.Lyrics else PlayerRightPane.Queue
                                    PlayerQueuePanelState.dismissedByUser = lyricsAvailable
                                    revealAppleMusicChrome()
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppleMusicWideNowPlayingColumn(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(0.40f),
                            extraTopPadding = 20.dp
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.60f)
                                .fillMaxHeight()
                                .padding(start = 20.dp)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            AppleMusicLyricsView(
                                lyrics = lyrics,
                                currentIndex = currentLyricIndex,
                                currentPositionMs = currentPosition,
                                isPlaying = isPlaying,
                                isPaused = isActuallyPaused,
                                pageVisible = LocalPlayerSurfaceActive.current,
                                showTranslation = showTranslation,
                                showPronunciation = showPronunciation,
                                fontFamily = fontFamily,
                                translationFontFamily = translationFontFamily,
                                fontWeight = fontWeight,
                                fontScale = fontScale,
                                secondaryFontScale = secondaryFontScale,
                                primaryTextSizeSp = primaryTextSizeSp,
                                secondaryTextSizeSp = secondaryTextSizeSp,
                                lyricTextAlign = lyricTextAlign,
                                perspectiveEffectEnabled = lyricPerspectiveEffect,
                                perspectiveYAngle = lyricPerspectiveYAngle,
                                contentColor = pagePalette.onBackground,
                                wordLiftEnabled = appleMusicWordLiftEnabled,
                                onLineClick = { line ->
                                    onLyricLineClick(line)
                                },
                                onLineDoubleClick = { /* lyrics surface: do not reveal chrome */ },
                                onLineLongClick = onLyricLineLongClick,
                                onOpeningLyricPreview = onOpeningLyricPreview,
                                onOpeningLyricCommit = onOpeningLyricCommit,
                                topContentPadding = 8.dp,
                                // 底部再多留一段：车机 Dock 是固定层，歌词最后一行不能压在它上面。
                                bottomContentPadding = 72.dp + 28.dp,
                                lineSpacing = 18.dp,
                                focusOffsetRatio = lyricFocusRatio,
                                modifier = Modifier.fillMaxSize()
                            )
                            // Bottom ~1/4: tap reveals chrome while hidden (upper area stays lyrics-only).
                            if (appleMusicShowLyrics && !appleMusicChromeVisible) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .fillMaxHeight(1f / 4f)
                                        .pointerInput(Unit) {
                                            detectTapGestures {
                                                revealAppleMusicChrome()
                                            }
                                        }
                                )
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = PlayerMotion.lyricsCornerActionsVisible(appleMusicChromeVisible),
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 4.dp, bottom = 12.dp)
                            ) {
                                LyricsCornerActions(
                                    showTranslation = showTranslation,
                                    onToggleTranslation = {
                                        revealAppleMusicChrome()
                                        onToggleTranslation()
                                    },
                                    contentColor = pagePalette.onBackground,
                                    packedEnd = true
                                )
                            }
                        }
                    }
                    }
                }
                onMinimizePlayer?.let { onClick ->
                    PlayerMinimizeButton(
                        onClick = onClick,
                        palette = pagePalette,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(start = 18.dp, top = 10.dp)
                    )
                }
            }
        }
        PlayerCoverActionSheet(
            showHeaderFavorite = centerTitle,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            useAppleIcons = playerPageStyle == SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC && appleMusicUseAppleFavorite,
            show = menuExpanded || localActionMenuPage != null,
            song = song,
            embeddedCover = embeddedCover,
            showLyricsDisplayEntry = true,
            playbackSpeed = playbackSpeed,
            playbackPitch = playbackPitch,
            visualizerEnabled = visualizerEnabled,
            visualizerAvailable = true,
            visualizerOpacity = visualizerOpacityPercent,
            lyricOffsetMs = lyricOffsetMs,
            showPronunciation = showPronunciation,
            showTranslation = showTranslation,
            lyricPageKeepScreenOn = lyricPageKeepScreenOn,
            lyricFormatAvailability = lyricFormatAvailability,
            preferTtmlLyrics = preferTtmlLyrics,
            lyricSourceMode = lyricSourceMode,
            lyricLayoutProfile = lyricLayoutProfile,
            lyricFontScale = fontScale,
            lyricSecondaryFontScale = secondaryFontScale,
            lyricPrimaryTextSizeSp = primaryTextSizeSp,
            lyricSecondaryTextSizeSp = secondaryTextSizeSp,
            lyricPerspectiveEffect = lyricPerspectiveEffect,
            lyricPerspectiveYAngle = lyricPerspectiveYAngle,
            metadataEditorId = metadataEditorId,
            lyricTimingEditorId = lyricTimingEditorId,
            showPlayerKeepScreenOnAction = showPlayerKeepScreenOnAction,
            playerKeepScreenOn = playerKeepScreenOn,
            sleepTimerEndRealtimeMs = sleepTimerEndRealtimeMs,
            stopAfterCurrentEnabled = stopAfterCurrentEnabled,
            sleepTimerCustomMinutes = sleepTimerCustomMinutes,
            sleepTimerStopAfterCurrent = sleepTimerStopAfterCurrent,
            sleepTimerSongKeys = sleepTimerSongKeys,
            queueSongs = playlist,
            currentQueueIndex = currentQueueIndexHint,
            onCyclePlaybackMode = onCyclePlaybackMode,
            abRepeatState = abRepeatState,
            onAbRepeat = onAbRepeat,
            onDismiss = {
                localActionMenuPage = null
                onDismissMenu()
            },
            onAlbum = onAlbum,
            onArtist = onArtist,
            onDownload = onDownload,
            onLandscape = onLandscape,
            onLyricTheater = onLyricTheater,
            onSongInfo = onSongInfo,
            onAddToPlaylist = onAddToPlaylist,
            onAddToQueue = onAddToQueue,
            onPlayNext = onPlayNext,
            onShareSong = onShareSong,
            onSetRating = onSetRating,
            onOpenEqualizer = onOpenEqualizer,
            onDeleteSong = onDeleteSong,
            onEditMetadata = onEditMetadata,
            onLyricTiming = onLyricTiming,
            onStopAfterCurrent = onStopAfterCurrent,
            onTimer = onTimer,
            onCustomTimerMinutes = onCustomTimerMinutes,
            onCancelTimer = onCancelTimer,
            onToggleSleepSong = { key -> playerViewModel.toggleSleepTimerStopAfterSong(key) },
            onSpeed = onSpeed,
            onPitch = onPitch,
            onLyricOffset = onLyricOffset,
            onTogglePronunciation = onTogglePronunciation,
            onToggleTranslation = onToggleTranslation,
            onToggleLyricKeepScreenOn = onToggleLyricKeepScreenOn,
            onToggleLyricPerspectiveEffect = onToggleLyricPerspectiveEffect,
            onLyricPerspectiveYAngle = onLyricPerspectiveYAngle,
            onLyricSourceMode = onLyricSourceMode,
            onLyricFormatPreference = onLyricFormatPreference,
            onLyricFontScale = onLyricFontScale,
            onLyricSecondaryFontScale = onLyricSecondaryFontScale,
            onLyricPrimaryTextSize = onLyricPrimaryTextSize,
            onLyricSecondaryTextSize = onLyricSecondaryTextSize,
            onVisualizerEnabled = onVisualizerEnabled,
            onVisualizerOpacityChange = onVisualizerOpacityChange,
            onPlayerKeepScreenOnChange = onPlayerKeepScreenOnChange,
            onPreviewCover = {
                (resolvedStaticCoverPreviewModel ?: resolveCoverPreviewModel(song, embeddedCover))?.let { model ->
                    previewCover = PlayerCoverPreview(
                        model = model,
                        title = song?.coverPreviewDisplayTitle().orEmpty(),
                        saveName = song?.coverPreviewSaveName().orEmpty()
                    )
                }
            },
            initialPage = localActionMenuPage ?: actionMenuInitialPage
        )
        previewCover?.let { cover ->
            CoverPreviewDialog(
                model = cover.model,
                title = cover.title,
                saveName = cover.saveName,
                onDismiss = { previewCover = null }
            )
        }
    })
    }
}

internal fun shouldInterceptAppleMusicLyricsBack(
    showLyrics: Boolean,
    playerPageStyle: Int,
    preserveLyricsOnBack: Boolean
): Boolean = showLyrics &&
    !preserveLyricsOnBack &&
    com.ella.music.data.SettingsManager.normalizePlayerPageStyle(playerPageStyle) ==
    com.ella.music.data.SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC

private data class PlayerCoverPreview(
    val model: Any,
    val title: String,
    val saveName: String
)

private fun Song.coverPreviewDisplayTitle(): String =
    listOf(title.ifBlank { fileName }, artist.takeIf(String::isNotBlank))
        .filterNotNull()
        .joinToString(" - ")

private fun Song.coverPreviewSaveName(): String =
    listOf(artist.takeIf(String::isNotBlank), title.ifBlank { fileName })
        .filterNotNull()
        .joinToString(" - ")

/**
 * 车机播放页左上角的「最小化」按钮。
 *
 * 播放页背景可能与封面同色，单纯用前景色画图标会糊进背景里；
 * 这里用一层半透明的反色圆底托住深色图标，保证任何封面色下都能看清，
 * 同时按钮尺寸按车机触摸命中区放大。
 */
@Composable
private fun PlayerMinimizeButton(
    onClick: () -> Unit,
    palette: PlayerPalette,
    modifier: Modifier = Modifier
) {
    val darkSurface = palette.isLight
    // 浅色播放页用深色圆底 + 浅色图标；深色播放页用浅色圆底 + 深色图标。
    val plate = if (darkSurface) Color(0xE60E1420) else Color(0xE6FFFFFF)
    val glyph = if (darkSurface) Color(0xFFF2F5FA) else Color(0xFF1A2233)
    Box(
        modifier = modifier
            // 触摸命中区保持 48dp，车机照样好按；可见的圆底收到 36dp。
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(plate),
            contentAlignment = Alignment.Center,
        ) {
            // 自绘的加粗向下箭头：圆头描边比玻璃图标更粗，深色播放页上也一眼看清。
            val description = stringResource(R.string.player_minimize)
            Canvas(
                modifier = Modifier
                    .size(22.dp)
                    .semantics { contentDescription = description }
            ) {
                val strokeWidth = 3.2.dp.toPx()
                val halfWidth = size.width * 0.36f
                val halfHeight = size.height * 0.22f
                val centerX = size.width / 2f
                val centerY = size.height / 2f - halfHeight * 0.2f
                val arrow = Path().apply {
                    moveTo(centerX - halfWidth, centerY - halfHeight)
                    lineTo(centerX, centerY + halfHeight)
                    lineTo(centerX + halfWidth, centerY - halfHeight)
                }
                drawPath(
                    path = arrow,
                    color = glyph,
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    )
                )
            }
        }
    }
}


@Composable
private fun rememberCoverSwipeModifier(
    swipeEnabled: Boolean,
    onSwipePrevious: () -> Unit,
    onSwipeNext: () -> Unit,
    hintColor: Color,
    previousSongTitle: String? = null,
    nextSongTitle: String? = null,
    dismissEnabled: Boolean = true
): Modifier {
    val dismissHandle = LocalPlayerCoverDismiss.current.takeIf { dismissEnabled }
    return Modifier.playerCoverGestures(
        swipeEnabled = swipeEnabled,
        onSwipePrevious = onSwipePrevious,
        onSwipeNext = onSwipeNext,
        dismissHandle = dismissHandle,
        hintColor = hintColor,
        previousSongTitle = previousSongTitle,
        nextSongTitle = nextSongTitle
    )
}

/**
 * Forwards to the most recently successful [AsyncImagePainter] frame. Track switches build a
 * fresh request painter that starts empty; drawing this wrapper instead keeps the previous
 * track's artwork visible until the replacement decodes.
 */
@Stable
private class RetainedArtworkPainter : Painter() {
    var inner by mutableStateOf<Painter?>(null)

    override val intrinsicSize: androidx.compose.ui.geometry.Size
        get() = inner?.intrinsicSize ?: androidx.compose.ui.geometry.Size.Unspecified

    override fun DrawScope.onDraw() {
        inner?.let { painter -> with(painter) { draw(size) } }
    }
}

