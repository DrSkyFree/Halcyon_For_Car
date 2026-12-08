package com.ella.music.ui.home

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.ui.components.DefaultAlbumCover
import com.ella.music.ui.components.SafeCoverImage
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 车机横屏：左侧歌曲列表栏的最大宽度，与设计稿的 660 px 对齐。 */
internal val CarLandscapeLibraryListWidth = 660.dp

/**
 * 车机横屏「曲库主界面」右栏的正在播放面板。
 *
 * 左栏是歌曲列表，右栏是大封面 + 歌词预览 + 播放控制，
 * 对应设计稿 1920×1080 横屏双栏布局。
 */
@Composable
internal fun CarLandscapeNowPlayingPanel(
    song: Song?,
    isPlaying: Boolean,
    albumArtUri: Uri?,
    lyrics: List<LyricLine>,
    currentLyricIndex: Int,
    onPlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val onSurfaceVariant = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val currentLine = lyrics.getOrNull(currentLyricIndex)
    val nextLine = lyrics.getOrNull(currentLyricIndex + 1)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        // 车机横屏：右栏按「媒体播放信息 → 播放封面」排列，封面落在最右侧；
        // 播放控制放在信息一侧，紧邻主驾一侧，盲操作与驾驶安全都更友好。
        val coverSize = minOf(maxWidth * 0.32f, maxHeight * 0.68f).coerceAtLeast(160.dp)
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = song?.title.orEmpty(),
                    fontSize = 20.sp,
                    color = onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = song?.artist.orEmpty(),
                    fontSize = 14.sp,
                    color = onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(18.dp))
                if (currentLine != null) {
                    Text(
                        text = currentLine.text,
                        fontSize = 19.sp,
                        color = primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (nextLine != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = nextLine.text,
                            fontSize = 14.sp,
                            color = onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.player_no_lyrics),
                        fontSize = 14.sp,
                        color = onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
                // 车机触控：三个播放按钮整体放大，避免驾驶中误触。
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_skip_previous),
                            contentDescription = stringResource(R.string.common_previous),
                            tint = onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(24.dp))
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier.size(80.dp)
                    ) {
                        Icon(
                            painter = painterResource(
                            id = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play_legacy
                        ),
                        contentDescription = stringResource(
                            if (isPlaying) R.string.common_pause else R.string.common_play
                        ),
                        tint = primary,
                        modifier = Modifier.size(44.dp)
                    )
                    }
                    Spacer(modifier = Modifier.width(24.dp))
                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_skip_next),
                            contentDescription = stringResource(R.string.common_next),
                            tint = onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(28.dp))
            // 封面放在最右侧。
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                if (albumArtUri == null) {
                    DefaultAlbumCover(modifier = Modifier.fillMaxSize())
                } else {
                    SafeCoverImage(
                        model = albumArtUri,
                        contentDescription = song?.title,
                        modifier = Modifier.fillMaxSize(),
                        artworkIdentity = song?.id?.toString()
                    )
                }
            }
        }
    }
}
