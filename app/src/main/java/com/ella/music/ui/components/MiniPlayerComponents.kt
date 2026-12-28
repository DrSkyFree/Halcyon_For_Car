package com.ella.music.ui.components

import com.ella.music.ui.player.miniMorphAnchor

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.model.LyricWord
import com.ella.music.data.model.Song
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 车机 mini 播放器歌词切换：仅淡入淡出，不做任何位移/滚动。 */
private fun AnimatedContentTransitionScope<*>.miniPlayerTextTransition(direction: Int): ContentTransform {
    val outOffset = { width: Int -> -direction * width / 3 }
    val inOffset = { width: Int -> direction * width / 3 }
    val enter = slideInHorizontally(
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        initialOffsetX = inOffset
    ) + fadeIn(
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        initialAlpha = 0.15f
    )
    val exit = slideOutHorizontally(
        animationSpec = tween(300, easing = FastOutLinearInEasing),
        targetOffsetX = outOffset
    ) + fadeOut(
        animationSpec = tween(300, easing = FastOutLinearInEasing),
        targetAlpha = 0f
    )
    return enter togetherWith exit using SizeTransform(clip = false)
}

@Composable
internal fun MiniPlayerSquareCover(
    coverState: MiniPlayerCoverState,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape = RoundedCornerShape(6.dp)
) {
    val coverModel = coverState.model
    Box(
        modifier = modifier
            .size(size)
            .miniMorphAnchor(artwork = true, radius = 6.dp)
            .clip(shape)
            .background(MiuixTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (coverModel != null) {
            SafeCoverImage(
                model = coverModel,
                contentDescription = null,
                modifier = Modifier
                    .size(size)
                    .clip(shape),
                contentScale = ContentScale.Crop,
                sizePx = 128,
                showDefaultPlaceholder = false
            )
        } else if (coverState.showDefaultCover) {
            DefaultAlbumCover(modifier = Modifier.size(size))
        }
    }
}

@Composable
internal fun MiniPlayerCoverProgress(
    coverState: MiniPlayerCoverState,
    isPlaying: Boolean,
    progress: Float,
    coverRotationEnabled: Boolean,
    coverSize: Dp,
    ringSize: Dp,
    modifier: Modifier = Modifier,
    /**
     * 是否绘制内置进度环。
     *
     * 车机拟物版封面由外层的玻璃唱片窗（MiniCoverDisc）统一绘制进度，
     * 这里必须关闭，否则会出现两道进度环。
     */
    drawProgressRing: Boolean = true
) {
    val coverModel = coverState.model
    var coverRotation by remember(coverModel) { mutableFloatStateOf(0f) }

    LaunchedEffect(coverModel, isPlaying, coverRotationEnabled) {
        if (!coverRotationEnabled) {
            coverRotation = 0f
            return@LaunchedEffect
        }
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNanos = 0L
        var lastUpdateNanos = 0L
        var pendingMs = 0f
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    pendingMs += (frameNanos - lastFrameNanos) / 1_000_000f
                    // 唱片一圈 20 秒，30fps 已经足够顺滑；
                    // 逐 vsync 刷新只会把车机 CPU 吃满。
                    if (lastUpdateNanos == 0L || frameNanos - lastUpdateNanos >= 33_000_000L) {
                        coverRotation = (coverRotation + pendingMs * 360f / 20_000f) % 360f
                        pendingMs = 0f
                        lastUpdateNanos = frameNanos
                    }
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(coverSize)
                .miniMorphAnchor(artwork = true, circular = true)
                .graphicsLayer { rotationZ = coverRotation }
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            if (coverModel != null) {
                SafeCoverImage(
                    model = coverModel,
                    contentDescription = null,
                    modifier = Modifier
                        .size(coverSize)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    sizePx = 128,
                    showDefaultPlaceholder = false
                )
            } else if (coverState.showDefaultCover) {
                DefaultAlbumCover(modifier = Modifier.size(coverSize))
            }
        }
        if (drawProgressRing) {
            CircularProgressRing(
                progress = progress,
                color = MiuixTheme.colorScheme.primary,
                trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                modifier = Modifier.size(ringSize)
            )
        }
    }
}

@Composable
private fun CircularProgressRing(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.graphicsLayer { rotationZ = -90f }) {
        val strokeWidth = 2.dp.toPx()
        val inset = strokeWidth / 2f
        val arcSize = size.copy(width = size.width - strokeWidth, height = size.height - strokeWidth)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
internal fun rememberMiniPlayerCoverModel(
    song: Song,
    albumArtUri: Uri?,
    loadCoverArt: ((Song) -> Bitmap?)?
): MiniPlayerCoverState {
    val coverState = rememberSongArtworkState(
        song = song,
        albumArtUri = albumArtUri,
        loadCoverArt = loadCoverArt,
        usage = ArtworkUsage.MiniPlayer
    )
    return MiniPlayerCoverState(
        model = coverState.model,
        showDefaultCover = coverState.showDefaultCover
    )
}

internal data class MiniPlayerCoverState(
    val model: Any?,
    val showDefaultCover: Boolean
)

internal fun rememberMiniPlayerTextState(
    song: Song,
    lyricText: String?,
    lyricTranslation: String?
): MiniPlayerTextState {
    val songTitle = song.title.toSongTitlePresentation()
    val hasTranslation = !lyricTranslation.isNullOrBlank()
    return MiniPlayerTextState(
        songId = song.id,
        primary = lyricText ?: songTitle.text,
        secondary = when {
            lyricText != null && hasTranslation -> lyricTranslation.orEmpty()
            lyricText != null -> "${songTitle.text} - ${song.artist}"
            else -> song.artist
        },
        showingLyric = lyricText != null,
        scrollSecondary = lyricText != null && hasTranslation,
        highlightSecondaryWithProgress = false,
        primaryIsExplicit = lyricText == null && songTitle.isExplicit,
        secondaryIsExplicit = lyricText != null && !hasTranslation && songTitle.isExplicit
    )
}

/** Timing data for a displayed mini-player lyric line. */
data class MiniPlayerLyricTiming(
    val lineStartMs: Long,
    val lineEndMs: Long,
    val words: List<LyricWord>,
    val agent: String? = null,
    val backgroundWords: List<LyricWord> = emptyList(),
    val backgroundText: String? = null
) {
    fun progressAt(positionMs: Long): Float {
        val effectiveEnd = maxOf(lineEndMs, words.maxOfOrNull { it.endMs } ?: lineEndMs)
        return ((positionMs - lineStartMs).toFloat() /
            (effectiveEnd - lineStartMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    }
}

/**
 * Match TTML/ELRC words to the exact text rendered by the mini player. Some sources differ only
 * in whitespace, punctuation, Unicode apostrophes, or a cleaned display string. Preserve the
 * timed word path in all of those cases instead of falling back to a whole-line sweep.
 */
internal fun miniPlayerWordCharacterRanges(text: String, words: List<LyricWord>): List<IntRange> {
    if (text.isEmpty() || words.isEmpty()) return emptyList()

    var cursor = 0
    return words.mapIndexed { index, word ->
        val match = word.text.takeIf { it.isNotEmpty() }
            ?.let { text.indexOf(it, startIndex = cursor) }
            ?.takeIf { it >= 0 }
            ?.let { start -> MiniPlayerWordMatch(start, start + word.text.length) }
            ?: findNormalizedWordMatch(text, word.text, cursor)
        val remainingWords = (words.size - index).coerceAtLeast(1)
        val start = (match?.start ?: cursor).coerceIn(0, text.length)
        val endExclusive = if (match != null) {
            match.endExclusive.coerceIn(start, text.length)
        } else {
            // A malformed word token must not demote the entire line to linear highlighting.
            // Split the remaining displayed characters in source order as a stable fallback.
            (start + ((text.length - start).toFloat() / remainingWords).toInt().coerceAtLeast(1))
                .coerceAtMost(text.length)
        }
        cursor = endExclusive
        start until endExclusive
    }
}

private data class MiniPlayerWordMatch(val start: Int, val endExclusive: Int)

private fun findNormalizedWordMatch(text: String, word: String, cursor: Int): MiniPlayerWordMatch? {
    val normalizedWord = word.normalizedMiniLyricToken()
    if (normalizedWord.isEmpty()) return null

    val compactText = StringBuilder()
    val originalIndexes = mutableListOf<Int>()
    for (index in cursor.coerceAtLeast(0) until text.length) {
        val character = text[index]
        if (character.isLetterOrDigit()) {
            compactText.append(character.lowercaseChar())
            originalIndexes += index
        }
    }
    val compactStart = compactText.indexOf(normalizedWord)
    if (compactStart < 0) return null
    val compactEnd = compactStart + normalizedWord.length
    return MiniPlayerWordMatch(
        start = originalIndexes[compactStart],
        endExclusive = originalIndexes[compactEnd - 1] + 1
    )
}

private fun String.normalizedMiniLyricToken(): String = buildString {
    this@normalizedMiniLyricToken.forEach { character ->
        if (character.isLetterOrDigit()) append(character.lowercaseChar())
    }
}

internal data class MiniPlayerTextState(
    val songId: Long,
    val primary: String,
    val secondary: String,
    val showingLyric: Boolean,
    val scrollSecondary: Boolean,
    val highlightSecondaryWithProgress: Boolean,
    val primaryIsExplicit: Boolean,
    val secondaryIsExplicit: Boolean
)

/**
 * 车机形态歌名块的固定文本：歌名 + 歌手，不随歌词切换变化。
 */
@Composable
internal fun rememberMiniPlayerSongInfoTextState(song: Song): MiniPlayerTextState {
    val songTitle = song.title.toSongTitlePresentation()
    return remember(song.id, songTitle.text, song.artist) {
        MiniPlayerTextState(
            songId = song.id,
            primary = songTitle.text,
            secondary = song.artist,
            showingLyric = false,
            scrollSecondary = false,
            highlightSecondaryWithProgress = false,
            primaryIsExplicit = songTitle.isExplicit,
            secondaryIsExplicit = false
        )
    }
}

@Composable
internal fun PlayerQueueListIcon(
    color: Color,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(R.drawable.ic_playlist),
        contentDescription = contentDescription,
        tint = color,
        modifier = modifier
    )
}
