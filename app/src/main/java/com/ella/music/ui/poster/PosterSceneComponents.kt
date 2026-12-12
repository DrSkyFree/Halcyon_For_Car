package com.ella.music.ui.poster

import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.ImmersiveSystemBarsEffect
import com.ella.music.ui.player.LocalPlayerContentColor
import com.ella.music.ui.player.PlayerPalette
import com.ella.music.ui.player.PlayerProgressBlock
import com.ella.music.ui.player.findActivity
import com.ella.music.viewmodel.PlayerViewModel
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 播放器「歌词剧场」场景的外观组件（图标、播放控件、进度条与沉浸窗口）。 */
val PosterLyricTheaterIcon: ImageVector by lazy {
    ImageVector.Builder("PosterLyricTheater", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 3f); lineTo(13f, 3f); lineTo(13f, 13f); lineTo(3f, 13f); close()
            moveTo(15f, 3f); lineTo(21f, 3f); lineTo(21f, 9f); lineTo(15f, 9f); close()
            moveTo(15f, 11f); lineTo(21f, 11f); lineTo(21f, 21f); lineTo(15f, 21f); close()
            moveTo(3f, 15f); lineTo(13f, 15f); lineTo(13f, 21f); lineTo(3f, 21f); close()
        }
    }.build()
}

@Composable
internal fun PosterIconButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(modifier.size(44.dp).clip(CircleShape).onFocusChanged { focused = it.isFocused }
        .border(if (focused) 2.dp else 0.dp, if (focused) MiuixTheme.colorScheme.primary else Color.Transparent, CircleShape)
        .then(if (enabled) Modifier.clickable(onClickLabel = label, onClick = onClick) else Modifier), contentAlignment = Alignment.Center) { content() }
}

internal val LocalPosterTransportFocus = staticCompositionLocalOf<FocusRequester?> { null }

@Composable
internal fun PosterPlayControls(playing: Boolean, onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit,
    showSkipButtons: Boolean = true) {
    if (showSkipButtons) PosterIconButton(stringResource(R.string.common_previous), onPrevious) {
        Icon(painterResource(R.drawable.ic_skip_previous), stringResource(R.string.common_previous), tint = Color.White, modifier = Modifier.size(19.dp))
    }
    val focus = LocalPosterTransportFocus.current
    PosterIconButton(stringResource(if (playing) R.string.common_pause else R.string.common_play), onToggle,
        Modifier.background(Color.White, CircleShape).then(if (focus != null) Modifier.focusRequester(focus) else Modifier)) {
        Icon(painterResource(if (playing) R.drawable.ic_player_pause else R.drawable.ic_player_play), stringResource(if (playing) R.string.common_pause else R.string.common_play), tint = Color(0xFF10131B), modifier = Modifier.size(22.dp))
    }
    if (showSkipButtons) PosterIconButton(stringResource(R.string.common_next), onNext) {
        Icon(painterResource(R.drawable.ic_skip_next), stringResource(R.string.common_next), tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

/** 只负责绑定播放进度状态，渲染与手势仍由播放器侧组件承担。 */
@Composable
internal fun PosterPlayerProgress(playerViewModel: PlayerViewModel, compact: Boolean) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsManager.getInstance(context) }
    val song by playerViewModel.currentSong.collectAsState()
    val position by playerViewModel.currentPosition.collectAsState()
    val duration by playerViewModel.duration.collectAsState()
    val allowTapSeek by settings.playerTapSeekEnabled.collectAsState(initial = true)
    val showTotalDuration by settings.playerShowTotalDuration.collectAsState(
        initial = SettingsManager.DEFAULT_PLAYER_SHOW_TOTAL_DURATION
    )
    CompositionLocalProvider(LocalPlayerContentColor provides Color.White) {
        Box(Modifier.padding(bottom = 12.dp)) {
            PlayerProgressBlock(
                currentPosition = position,
                duration = duration,
                song = song,
                audioInfo = null,
                bluetoothDeviceName = null,
                palette = PlayerPalette.Default.copy(accent = Color.White),
                allowTapSeek = allowTapSeek,
                showTotalDuration = showTotalDuration,
                waveformHeight = if (compact) 36.dp else 72.dp,
                showInfo = false,
                progressStyleOverride = SettingsManager.PLAYER_PROGRESS_STYLE_GLOW,
                onSeek = { playerViewModel.seekToProgress(it, playerViewModel.duration.value) }
            )
        }
    }
}

/** 沉浸式界面退出时恢复调用方的横竖屏与系统栏状态。 */
@Composable
internal fun PosterImmersiveWindow(landscape: Boolean) {
    ImmersiveSystemBarsEffect(keepScreenOn = true)
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity, landscape) {
        val oldOrientation = activity.requestedOrientation
        if (landscape) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity.requestedOrientation = oldOrientation
        }
    }
}
