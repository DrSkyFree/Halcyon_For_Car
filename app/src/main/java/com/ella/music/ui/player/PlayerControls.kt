package com.ella.music.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import com.ella.music.ui.components.PlayerQueueListIcon
import com.ella.music.ui.components.EllaMiuixBottomSheet
import com.ella.music.ui.display.CarTouchTargets
import com.ella.music.ui.display.LocalDisplaySettings
import com.ella.music.ui.display.touchTargetSize
import kotlinx.coroutines.launch
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Info

@Composable
internal fun LandscapeTransportControls(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    palette: PlayerPalette,
    onCyclePlaybackMode: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    controlHeight: androidx.compose.ui.unit.Dp = 58.dp,
    sideIconSize: androidx.compose.ui.unit.Dp = 30.dp,
    playButtonSize: androidx.compose.ui.unit.Dp = 54.dp,
    playIconSize: androidx.compose.ui.unit.Dp = 34.dp,
    useAppleMusicIcons: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(controlHeight),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerTransportIconButton(onClick = onPrevious) {
            if (useAppleMusicIcons) {
                AppleSkipPreviousIcon(
                    color = palette.onBackground.copy(alpha = 0.92f),
                    modifier = Modifier.size(sideIconSize)
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_skip_previous),
                    contentDescription = stringResource(R.string.common_previous),
                    tint = palette.onBackground.copy(alpha = 0.92f),
                    modifier = Modifier.size(sideIconSize)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(playButtonSize)
                .clip(CircleShape)
                .playerNoIndicationClick(onPlayPause),
            contentAlignment = Alignment.Center
        ) {
            if (useAppleMusicIcons) {
                ApplePlayPauseIcon(
                    isPlaying = isPlaying,
                    color = palette.onBackground.copy(alpha = 0.96f),
                    modifier = Modifier.size(playIconSize)
                )
            } else {
                CenteredPlayPauseGlyph(
                    isPlaying = isPlaying,
                    tint = palette.onBackground.copy(alpha = 0.96f),
                    modifier = Modifier.size(playIconSize)
                )
            }
        }
        PlayerTransportIconButton(onClick = onNext) {
            if (useAppleMusicIcons) {
                AppleSkipNextIcon(
                    color = palette.onBackground.copy(alpha = 0.92f),
                    modifier = Modifier.size(sideIconSize)
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_skip_next),
                    contentDescription = stringResource(R.string.common_next),
                    tint = palette.onBackground.copy(alpha = 0.92f),
                    modifier = Modifier.size(sideIconSize)
                )
            }
        }
    }
}

@Composable
internal fun PlayerProgressBlock(
    currentPosition: Long,
    duration: Long,
    song: Song?,
    audioInfo: AudioInfo?,
    bluetoothDeviceName: String?,
    playbackModeLabel: String? = null,
    isAppleMusic: Boolean = false,
    palette: PlayerPalette,
    allowTapSeek: Boolean,
    showTotalDuration: Boolean,
    onSeek: (Float) -> Unit,
    fontFamily: FontFamily? = null,
    onInfoLongPress: (() -> Unit)? = null,
    waveformHeight: Dp = 72.dp,
    showInfo: Boolean = true,
    progressStyleOverride: Int? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val savedInfoMode by settingsManager.playerProgressInfoIndex.collectAsState(initial = 0)
    val savedProgressStyle by settingsManager.playerProgressStyle.collectAsState(
        initial = SettingsManager.DEFAULT_PLAYER_PROGRESS_STYLE
    )
    val progressStyle = progressStyleOverride ?: savedProgressStyle
    val progressInfoPriority by settingsManager.playerProgressInfoPriority.collectAsState(
        initial = SettingsManager.DEFAULT_PLAYER_PROGRESS_INFO_PRIORITY
    )
    val longPressCyclesInfo by settingsManager.playerProgressLongPressCycle.collectAsState(initial = false)
    val separateGainChip by settingsManager.playerProgressInfoSeparated.collectAsState(initial = false)
    val qualityChipOutline by settingsManager.playerQualityChipOutline.collectAsState(
        initial = SettingsManager.DEFAULT_PLAYER_QUALITY_CHIP_OUTLINE
    )
    var infoMode by remember { mutableIntStateOf(0) }
    var showAudioOutputSheet by remember { mutableStateOf(false) }
    // 车机版裁剪（D-03）：在线流音质选择（网易云 / Lx / MusicFree）下线，只保留本地音质摘要。
    // #727: an externally provided preview state (lyric-row scrubs) overrides the local one so
    // every seek bar previews the same drag position.
    var previewProgress by (LocalPlayerSeekPreviewOverride.current
        ?: remember { mutableStateOf<Float?>(null) })
    val qualitySummary = remember(audioInfo) { audioInfo?.let(::audioQualitySummary) }
    val qualityLabel = qualitySummary?.let { summary ->
        when (summary.compactLabel) {
            "Lossless" -> stringResource(R.string.player_quality_lossless)
            "Hi-Res" -> stringResource(R.string.player_quality_hi_res)
            "MQ" -> stringResource(R.string.player_quality_master)
            else -> summary.playerCompactText()
        }
    }
    val replayGainLabel = audioInfo?.replayGainDb?.let { gain ->
        stringResource(
            R.string.player_replay_gain_badge,
            String.format(Locale.US, "%+.2f dB", gain)
        )
    }
    val infoLabels = remember(
        qualityLabel,
        qualitySummary,
        bluetoothDeviceName,
        playbackModeLabel,
        replayGainLabel,
        progressInfoPriority,
        separateGainChip,
        isAppleMusic
    ) {
        val enabledIds = SettingsManager.normalizePlayerProgressInfoPriority(progressInfoPriority)
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
        buildList {
            playbackModeLabel?.takeIf { it.isNotBlank() }
                ?.let { add(PlayerProgressInfoItem(it, PlayerProgressInfoKind.PlaybackMode)) }
                ?: run {
                enabledIds.forEach { id ->
                    when (id) {
                        SettingsManager.PLAYER_PROGRESS_INFO_QUALITY -> qualityLabel?.let {
                            add(PlayerProgressInfoItem(it, PlayerProgressInfoKind.Quality))
                        }
                        SettingsManager.PLAYER_PROGRESS_INFO_AUDIO -> qualitySummary?.detailLabel
                            ?.takeIf { text -> text.isNotBlank() }
                            ?.let { add(PlayerProgressInfoItem(it, PlayerProgressInfoKind.AudioInfo)) }
                        SettingsManager.PLAYER_PROGRESS_INFO_OUTPUT ->
                            if (!isAppleMusic) {
                                bluetoothDeviceName?.takeIf { it.isNotBlank() }?.let {
                                    add(PlayerProgressInfoItem(it, PlayerProgressInfoKind.OutputDevice))
                                }
                            }
                    }
                }
                if (separateGainChip) replayGainLabel?.takeIf { it.isNotBlank() }?.let {
                    add(PlayerProgressInfoItem(it, PlayerProgressInfoKind.ReplayGain))
                }
            }
        }.distinctBy { it.text }
    }
    androidx.compose.runtime.LaunchedEffect(savedInfoMode, infoLabels.size) {
        infoMode = if (infoLabels.isEmpty()) 0 else savedInfoMode % infoLabels.size
    }
    fun cycleInfo() {
        if (infoLabels.size > 1) {
            val nextMode = (infoMode + 1) % infoLabels.size
            infoMode = nextMode
            scope.launch { settingsManager.setPlayerProgressInfoIndex(nextMode) }
        }
    }
    fun handleExistingLongPress(infoItem: PlayerProgressInfoItem?) {
        when (infoItem?.kind) {
            // Only the quality tier (无损 / 杜比全景声 ...) opens the tier picker for streaming sources;
            // codec details (FLAC / 44.1 kHz ...) and ReplayGain always open the song's audio info.
            PlayerProgressInfoKind.Quality -> showAudioOutputSheet = true
            PlayerProgressInfoKind.AudioInfo,
            PlayerProgressInfoKind.ReplayGain -> showAudioOutputSheet = true
            PlayerProgressInfoKind.OutputDevice -> openPlatformOutputSwitcher(context)
            else -> Unit
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        val progressValue = if (duration > 0) currentPosition.toFloat() / duration.toFloat() else 0f
        if (progressStyle == SettingsManager.PLAYER_PROGRESS_STYLE_GLOW) {
            GlowSeekBar(
                value = progressValue,
                onSeek = onSeek,
                accent = palette.accent,
                allowTapSeek = allowTapSeek,
                onPreviewProgressChange = { previewProgress = it },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            PlayerWaveformSeekBar(
                value = progressValue,
                song = song,
                duration = duration,
                style = progressStyle,
                onSeek = onSeek,
                accent = palette.accent,
                allowTapSeek = allowTapSeek,
                onPreviewProgressChange = { previewProgress = it },
                // Reserve a taller viewport for the waveform bars. PlayerWaveformSeekBar keeps
                // its compact fallback height for other callers, while the main player gets the
                // larger timeline requested by the portrait/landscape references.
                modifier = Modifier
                    .fillMaxWidth()
                    .requiredHeight(waveformHeight)
            )
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatTime(currentPosition),
                    fontSize = 14.sp,
                    fontFamily = fontFamily,
                    // Do not replace the current time: the adjacent label is the seek preview.
                    color = palette.onBackground.copy(alpha = if (previewProgress == null) 0.72f else 0.48f)
                )
                previewProgress?.let { progress ->
                    Text(
                        text = formatTime((duration * progress).toLong()),
                        fontSize = 14.sp,
                        fontFamily = fontFamily,
                        color = palette.onBackground.copy(alpha = 0.82f),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            if (showInfo) Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val infoItem = infoLabels.getOrNull(infoMode % infoLabels.size.coerceAtLeast(1))
                val chipText = listOfNotNull(
                    infoItem?.text,
                    replayGainLabel.takeIf {
                        !separateGainChip && infoItem?.kind == PlayerProgressInfoKind.AudioInfo
                    }
                ).joinToString(" / ")
                if (chipText.isNotBlank()) {
                    PlayerQualityInfoChip(
                        text = chipText,
                        showWaveform = infoItem?.kind == PlayerProgressInfoKind.Quality &&
                            qualitySummary?.showWaveform == true,
                        showDolbyLogo = infoItem?.kind == PlayerProgressInfoKind.Quality &&
                            qualitySummary?.showDolbyLogo == true,
                        showOutline = qualityChipOutline,
                        isAppleMusic = isAppleMusic,
                        palette = palette,
                        fontFamily = fontFamily,
                        onTap = {
                            if (!longPressCyclesInfo) cycleInfo()
                        },
                        onLongPress = {
                            if (onInfoLongPress != null) {
                                onInfoLongPress()
                            } else if (longPressCyclesInfo) {
                                cycleInfo()
                            } else {
                                handleExistingLongPress(infoItem)
                            }
                        }
                    )
                }
                // 音质详情不能只藏在「长按芯片」里 ——
                // 驾驶中长按既慢又容易误触，必须有一个看得见、点得中的按钮。
                IconButton(
                    onClick = { showAudioOutputSheet = true },
                    modifier = Modifier.size(CarTouchTargets.Minimum)
                ) {
                    Icon(
                        imageVector = MiuixIcons.Regular.Info,
                        contentDescription = stringResource(R.string.player_audio_details),
                        tint = palette.onBackground.copy(alpha = 0.82f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = if (showTotalDuration || previewProgress != null) {
                    formatTime(duration.coerceAtLeast(0L))
                } else {
                    "-${formatTime((duration - currentPosition).coerceAtLeast(0L))}"
                },
                fontSize = 14.sp,
                fontFamily = fontFamily,
                color = palette.onBackground.copy(alpha = 0.72f),
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
    EllaMiuixBottomSheet(
        show = showAudioOutputSheet,
        title = stringResource(R.string.player_audio_output_info),
        enableNestedScroll = false,
        onDismissRequest = { showAudioOutputSheet = false }
    ) {
        AudioOutputInfoSheetContent(
            onBack = { showAudioOutputSheet = false },
            song = song,
            audioInfo = audioInfo,
            showHeader = false
        )
    }
}

private data class PlayerProgressInfoItem(
    val text: String,
    val kind: PlayerProgressInfoKind
)

private enum class PlayerProgressInfoKind {
    Quality,
    AudioInfo,
    ReplayGain,
    OutputDevice,
    PlaybackMode
}

@Composable
private fun PlayerQualityInfoChip(
    text: String,
    showWaveform: Boolean,
    showDolbyLogo: Boolean = false,
    showOutline: Boolean = false,
    isAppleMusic: Boolean = false,
    palette: PlayerPalette,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    fontFamily: FontFamily? = null
) {
    val shape = if (isAppleMusic) RoundedCornerShape(5.dp) else RoundedCornerShape(12.dp)
    val outline = if (showOutline) {
        Modifier
            .clip(shape)
            .background(palette.onBackground.copy(alpha = if (isAppleMusic) 0.12f else 0.10f))
    } else {
        Modifier
    }
    // Stable key: the callbacks change on every recomposition, and using them as the
    // pointerInput key cancelled the gesture while the chip was animating.
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    Row(
        modifier = Modifier
            .then(outline)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onLongPress = { currentOnLongPress() }
                )
            }
            .padding(
                horizontal = if (isAppleMusic) 7.dp else 10.dp,
                // 胶囊原本只有 ~20dp 高，驾驶中根本点不中；
                // 这里把纵向内边距放大到 10dp，命中区域约 32dp。
                vertical = 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showDolbyLogo) {
            Icon(
                painter = painterResource(R.drawable.ic_dolby_atmos),
                contentDescription = text,
                tint = palette.onBackground.copy(alpha = 0.82f),
                modifier = Modifier
                    .height(12.dp)
                    .aspectRatio(83f / 15f)
            )
        } else {
            if (showWaveform) {
                Icon(
                    painter = painterResource(R.drawable.ic_audio_lossless),
                    contentDescription = null,
                    tint = palette.onBackground.copy(alpha = 0.78f),
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                fontSize = 12.sp,
                fontFamily = fontFamily,
                color = palette.onBackground.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
internal fun PlayerTransportControls(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    palette: PlayerPalette,
    queueExpanded: Boolean,
    playlist: List<Song>,
    currentSongKey: String?,
    currentQueueIndexHint: Int = -1,
    queueLocked: Boolean,
    favoriteSongKeys: Set<String> = emptySet(),
    loadSongRating: (Song) -> Int = { 0 },
    ratingRevision: Int = 0,
    onCyclePlaybackMode: () -> Unit,
    onToggleQueueLock: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleQueue: () -> Unit,
    onDismissQueue: () -> Unit,
    onQueueSongClick: (Int) -> Unit,
    onRemoveQueueSong: (Int) -> Unit,
    onMoveQueueSong: (Int, Int) -> Unit,
    onRandomizeQueue: () -> Unit,
    onAddQueueToPlaylist: () -> Unit,
    onClearQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val showOutlines by settingsManager.transportButtonOutlines.collectAsState(
        initial = SettingsManager.DEFAULT_TRANSPORT_BUTTON_OUTLINES
    )
    val gestures = LocalPlayerQuickGestures.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerTransportIconButton(onClick = onCyclePlaybackMode, onLongClick = gestures.playbackMode) {
            PlaybackModeIcon(
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                color = palette.onBackground.copy(alpha = 0.92f)
            )
        }
        PlayerTransportIconButton(onClick = onPrevious, onLongClick = gestures.previous) {
            Icon(
                painter = painterResource(id = R.drawable.ic_skip_previous),
                contentDescription = stringResource(R.string.common_previous),
                tint = palette.onBackground.copy(alpha = 0.92f),
                // 车机形态：切歌图标原本只有 30dp，驾驶中识别与点按都吃力。
                modifier = Modifier.size(touchTargetSize(30.dp, 36.dp))
            )
        }
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .then(if (showOutlines) Modifier.background(palette.onBackground.copy(alpha = 0.18f)) else Modifier)
                .playerNoIndicationClick(onPlayPause, gestures.playPause),
            contentAlignment = Alignment.Center
        ) {
            CenteredPlayPauseGlyph(
                isPlaying = isPlaying,
                tint = palette.onBackground.copy(alpha = 0.96f),
                modifier = Modifier.size(touchTargetSize(if (isPlaying) 34.dp else 36.dp, 42.dp))
            )
        }
        PlayerTransportIconButton(onClick = onNext) {
            Icon(
                painter = painterResource(id = R.drawable.ic_skip_next),
                contentDescription = stringResource(R.string.common_next),
                tint = palette.onBackground.copy(alpha = 0.92f),
                modifier = Modifier.size(touchTargetSize(30.dp, 36.dp))
            )
        }
        Box(contentAlignment = Alignment.Center) {
            PlayerTransportIconButton(onClick = onToggleQueue) {
                PlayerQueueListIcon(
                    color = palette.onBackground.copy(alpha = 0.92f),
                    modifier = Modifier.size(touchTargetSize(34.dp, 38.dp))
                )
            }
            PlayerQueueSheet(
                show = queueExpanded,
                playlist = playlist,
                currentSongKey = currentSongKey,
                currentQueueIndexHint = currentQueueIndexHint,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                queueLocked = queueLocked,
                favoriteSongKeys = favoriteSongKeys,
                loadSongRating = loadSongRating,
                ratingRevision = ratingRevision,
                onCyclePlaybackMode = onCyclePlaybackMode,
                onToggleQueueLock = onToggleQueueLock,
                onDismiss = onDismissQueue,
                onSongClick = onQueueSongClick,
                onRemoveSong = onRemoveQueueSong,
                onMoveSong = onMoveQueueSong,
                onRandomizeQueue = onRandomizeQueue,
                onAddQueueToPlaylist = onAddQueueToPlaylist,
                onClearQueue = onClearQueue
            )
        }
    }
}
