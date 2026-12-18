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

@Composable
internal fun MiniPlayerAnimatedText(
    textState: MiniPlayerTextState,
    transitionDirection: Int,
    lyricProgress: Float,
    lyricPositionMs: Long,
    lyricTiming: MiniPlayerLyricTiming?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    primaryFontSize: Int = 14,
    primaryFontWeight: FontWeight = FontWeight.Medium,
    secondaryFontSize: Int = 12
) {
    // PlayerViewModel deliberately samples the controller at a modest cadence.  Keep the
    // high-frequency interpolation local to this tiny canvas instead of invalidating the
    // whole main screen for every animation frame.
    val smoothedPositionMs = rememberSmoothedMiniPlayerLyricPosition(
        sampledPositionMs = lyricPositionMs,
        isPlaying = isPlaying,
        timing = lyricTiming
    )
    Column(modifier = modifier) {
        AnimatedContent(
            targetState = textState,
            transitionSpec = { miniPlayerTextTransition(transitionDirection) },
            label = "MiniPlayerPrimaryText",
            modifier = Modifier.fillMaxWidth()
        ) { state ->
            MiniPlayerTextRow(
                text = state.primary,
                explicit = state.primaryIsExplicit,
                fontSize = primaryFontSize,
                fontWeight = primaryFontWeight,
                color = if (state.showingLyric) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                enabled = state.showingLyric,
                highlightWithProgress = state.showingLyric,
                fallbackProgress = lyricProgress,
                smoothedPositionMs = smoothedPositionMs,
                lyricTiming = lyricTiming,
                wordTiming = if (state.showingLyric) lyricTiming?.words.orEmpty() else emptyList<LyricWord>(),
                alignEnd = state.showingLyric && miniPlayerAlignEnd(lyricTiming?.agent)
            )
        }
        if (textState.scrollSecondary) {
            AnimatedContent(
                targetState = textState,
                transitionSpec = { miniPlayerTextTransition(transitionDirection) },
                label = "MiniPlayerSecondaryLyric",
                modifier = Modifier.fillMaxWidth()
            ) { state ->
                MiniPlayerTextRow(
                    text = state.secondary,
                    explicit = state.secondaryIsExplicit,
                    fontSize = secondaryFontSize,
                    fontWeight = FontWeight.Normal,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    enabled = true,
                    highlightWithProgress = state.highlightSecondaryWithProgress ||
                        (state.showingLyric && !lyricTiming?.backgroundText.isNullOrBlank()),
                    fallbackProgress = lyricProgress,
                    smoothedPositionMs = smoothedPositionMs,
                    lyricTiming = lyricTiming,
                    wordTiming = if (state.showingLyric && !lyricTiming?.backgroundText.isNullOrBlank())
                        lyricTiming.backgroundWords else emptyList(),
                    alignEnd = state.showingLyric && miniPlayerAlignEnd(lyricTiming?.agent)
                )
            }
        } else {
            // With original-only lyrics this row is stable song metadata. Keep it anchored while
            // the primary lyric line transitions instead of sliding the whole two-line column.
            MiniPlayerTextRow(
                text = textState.secondary,
                explicit = textState.secondaryIsExplicit,
                fontSize = secondaryFontSize,
                fontWeight = FontWeight.Normal,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                enabled = false,
                highlightWithProgress = false,
                fallbackProgress = lyricProgress,
                smoothedPositionMs = smoothedPositionMs,
                lyricTiming = lyricTiming,
                wordTiming = emptyList<LyricWord>(),
                alignEnd = textState.showingLyric && miniPlayerAlignEnd(lyricTiming?.agent)
            )
        }
    }
}

/** 车机 mini 播放器歌词切换：仅淡入淡出，不做任何位移/滚动。 */
private fun AnimatedContentTransitionScope<*>.miniPlayerLyricFadeTransition(): ContentTransform {
    val enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing))
    val exit = fadeOut(animationSpec = tween(180, easing = FastOutLinearInEasing))
    return enter togetherWith exit using SizeTransform(clip = false)
}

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
internal fun MiniPlayerTextRow(
    text: String,
    explicit: Boolean,
    fontSize: Int,
    fontWeight: FontWeight,
    color: Color,
    enabled: Boolean,
    highlightWithProgress: Boolean,
    fallbackProgress: Float,
    smoothedPositionMs: State<Long>,
    lyricTiming: MiniPlayerLyricTiming?,
    wordTiming: List<LyricWord>,
    alignEnd: Boolean = false,
    glowAlpha: Float = 0f,
    centerAlign: Boolean = false,
    /** true = 占满视口宽度，由 Canvas 根据实际字宽自行跑马灯（车机单句歌词用）。 */
    marqueeFullWidth: Boolean = false
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val fontFamily = MiuixTheme.textStyles.main.fontFamily
        val textStyle = remember(fontSize, fontWeight, fontFamily) {
            TextStyle(
                fontSize = fontSize.sp,
                fontWeight = fontWeight,
                fontFamily = fontFamily
            )
        }
        val measuredTextWidth = remember(text, textStyle, textMeasurer, density) {
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(text),
                    style = textStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp()
            }
        }
        // Avoid reserving the whole row for a short title: the advisory badge belongs right
        // beside its title, while an overflowing title still receives all remaining marquee room.
        val badgeReservation = if (explicit) 20.dp else 0.dp
        val textWidth = measuredTextWidth.coerceAtLeast(1.dp)
            .coerceAtMost((maxWidth - badgeReservation).coerceAtLeast(1.dp))
        Row(
            modifier = (if (marqueeFullWidth) Modifier.fillMaxWidth() else Modifier.width(textWidth + badgeReservation))
                .align(
                    if (centerAlign) Alignment.Center
                    else if (alignEnd) Alignment.CenterEnd
                    else Alignment.CenterStart
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoScrollingMiniText(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                color = color,
                enabled = enabled,
                highlightWithProgress = highlightWithProgress,
                fallbackProgress = fallbackProgress,
                smoothedPositionMs = smoothedPositionMs,
                lyricTiming = lyricTiming,
                wordTiming = wordTiming,
                glowAlpha = glowAlpha,
                modifier = if (marqueeFullWidth) Modifier.weight(1f) else Modifier.width(textWidth)
            )
            if (explicit) {
                Spacer(modifier = Modifier.width(2.dp))
                ExplicitBadge(contentColor = color, height = 12.dp)
            }
        }
    }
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
    modifier: Modifier = Modifier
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
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val elapsedMs = (frameNanos - lastFrameNanos) / 1_000_000f
                    coverRotation = (coverRotation + elapsedMs * 360f / 20_000f) % 360f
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
        CircularProgressRing(
            progress = progress,
            color = MiuixTheme.colorScheme.primary,
            trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            modifier = Modifier.size(ringSize)
        )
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

@Composable
private fun AutoScrollingMiniText(
    text: String,
    fontSize: Int,
    fontWeight: FontWeight,
    color: Color,
    enabled: Boolean,
    highlightWithProgress: Boolean,
    fallbackProgress: Float,
    smoothedPositionMs: State<Long>,
    lyricTiming: MiniPlayerLyricTiming?,
    wordTiming: List<LyricWord>,
    glowAlpha: Float = 0f,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val highlightedColor = MiuixTheme.colorScheme.onSurface
    var autoScrollElapsedMs by remember(text, enabled) { mutableFloatStateOf(0f) }

    LaunchedEffect(text, enabled) {
        autoScrollElapsedMs = 0f
        if (!enabled) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    autoScrollElapsedMs += (frameNanos - lastFrameNanos) / 1_000_000f
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    val fontFamily = MiuixTheme.textStyles.main.fontFamily
    val textStyle = remember(fontSize, fontWeight, fontFamily) {
        TextStyle(
            fontSize = fontSize.sp,
            fontWeight = fontWeight,
            fontFamily = fontFamily
        )
    }
    val textLayout = remember(text, textStyle, textMeasurer) {
        textMeasurer.measure(
            text = AnnotatedString(text),
            style = textStyle,
            maxLines = 1,
            softWrap = false
        )
    }
    val canvasHeight = with(density) { textLayout.size.height.toDp() }
    val horizontalPaddingPx = with(density) { 2.dp.toPx() }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(canvasHeight)
            .clipToBounds()
    ) {
        val viewportPx = size.width.toInt().coerceAtLeast(1)
        val textWidth = textLayout.size.width.toFloat()
        val smoothPositionMs = smoothedPositionMs.value
        val timingProgress = lyricTiming?.progressAt(smoothPositionMs)
        // Only real per-word timing drives the karaoke sweep; a line-level lyric stays plain
        // instead of faking a word-by-word highlight out of the whole-line duration.
        val hasWordTiming = wordTiming.isNotEmpty() && lyricTiming != null
        val safeProgress = if (highlightWithProgress && hasWordTiming) {
            miniPlayerWordProgress(
                text = text,
                textLayout = textLayout,
                words = wordTiming,
                positionMs = smoothPositionMs,
                fallback = timingProgress
            )
        } else {
            timingProgress ?: fallbackProgress
        }.coerceIn(0f, 1f)
        val overflowPx = (textWidth - size.width).coerceAtLeast(0f)
        val scrollProgress = if (enabled && overflowPx > 0f) {
            if (hasWordTiming) {
                miniMarqueeProgress(
                    progress = safeProgress,
                    overflowPx = overflowPx,
                    viewportPx = viewportPx,
                    autoScrollElapsedMs = autoScrollElapsedMs
                )
            } else {
                // Line-level lyrics scroll like a plain marquee: bounce back and forth over
                // the overflow instead of tracking the (unseen) whole-line progress.
                miniPingPongMarqueeProgress(
                    autoScrollElapsedMs = autoScrollElapsedMs,
                    overflowPx = overflowPx,
                    viewportPx = viewportPx
                )
            }
        } else {
            0f
        }
        val offsetPx = overflowPx * scrollProgress
        val highlightRight = (textWidth * safeProgress - offsetPx + horizontalPaddingPx)
            .coerceIn(0f, size.width)
        val topLeft = Offset(-offsetPx, 0f)

        // 当前歌词行的柔和光晕：先画一层模糊色，再画清晰文字。
        if (glowAlpha > 0f) {
            drawText(
                textLayoutResult = textLayout,
                color = color.copy(alpha = glowAlpha),
                topLeft = topLeft,
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = color.copy(alpha = glowAlpha),
                    blurRadius = 12f
                )
            )
        }
        drawText(
            textLayoutResult = textLayout,
            color = color,
            topLeft = topLeft
        )
        if (hasWordTiming && enabled && highlightWithProgress && highlightRight > 0f) {
            // Draw a solid sung section, then blend it into the dim copy.  The previous
            // rectangular clip made every word boundary snap hard in the mini player.
            // Once the last word is complete, do not leave the trailing feather visible:
            // its transparent edge would otherwise keep the final glyphs permanently dim.
            val featherWidth = if (safeProgress >= 0.995f) 0f else {
                with(density) { 18.dp.toPx() }.coerceAtMost(highlightRight)
            }
            val solidHighlightRight = (highlightRight - featherWidth).coerceAtLeast(0f)
            clipRect(
                left = 0f,
                top = 0f,
                right = solidHighlightRight,
                bottom = size.height
            ) {
                drawText(
                    textLayoutResult = textLayout,
                    color = highlightedColor,
                    topLeft = topLeft
                )
            }
            if (featherWidth > 0f) {
                clipRect(
                    left = solidHighlightRight,
                    top = 0f,
                    right = highlightRight,
                    bottom = size.height
                ) {
                    drawText(
                        textLayoutResult = textLayout,
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to highlightedColor,
                                1f to Color.Transparent
                            ),
                            startX = solidHighlightRight,
                            endX = highlightRight
                        ),
                        topLeft = topLeft
                    )
                }
            }
        }
    }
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

@Composable
private fun rememberSmoothedMiniPlayerLyricPosition(
    sampledPositionMs: Long,
    isPlaying: Boolean,
    timing: MiniPlayerLyricTiming?
): State<Long> {
    return com.ella.music.ui.player.rememberLyricFramePosition(
        sampledPositionMs, isPlaying, active = timing != null)

}

/**
 * Converts word timing to the same horizontal extent that the mini player draws.  This avoids
 * treating a short word and a long word as equal-width chunks, which was the visible source of
 * the old step-like karaoke sweep.
 */
private fun miniPlayerWordProgress(
    text: String,
    textLayout: TextLayoutResult,
    words: List<LyricWord>,
    positionMs: Long,
    fallback: Float?
): Float {
    if (text.isBlank() || words.isEmpty()) return fallback ?: 0f
    val lastWordEndMs = words.maxOfOrNull { it.endMs } ?: return fallback ?: 0f
    if (positionMs >= lastWordEndMs) return 1f

    var highlightedRight = 0f
    val wordRanges = miniPlayerWordCharacterRanges(text, words)
    words.zip(wordRanges).forEach { (word, range) ->
        val start = range.first
        val endExclusive = range.last + 1
        if (endExclusive <= start) return@forEach

        val wordLeft = textLayout.getBoundingBox(start).left
        val wordRight = textLayout.getBoundingBox(endExclusive - 1).right
        when {
            positionMs >= word.endMs -> highlightedRight = maxOf(highlightedRight, wordRight)
            positionMs > word.startMs -> {
                val fraction = ((positionMs - word.startMs).toFloat() /
                    (word.endMs - word.startMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                highlightedRight = maxOf(
                    highlightedRight,
                    wordLeft + (wordRight - wordLeft) * fraction
                )
            }
        }
    }

    return (highlightedRight / textLayout.size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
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

private fun miniMarqueeProgress(
    progress: Float,
    overflowPx: Float,
    viewportPx: Int,
    autoScrollElapsedMs: Float
): Float {
    val overflowRatio = overflowPx / viewportPx.coerceAtLeast(1).toFloat()
    val startAt = 0.04f
    val endAt = when {
        overflowRatio >= 1.1f -> 0.76f
        overflowRatio >= 0.55f -> 0.82f
        else -> 0.9f
    }
    val lyricDrivenProgress = ((progress - startAt) / (endAt - startAt)).coerceIn(0f, 1f)
    val autoDelayMs = 420f
    val autoScrollSpeedPxPerSecond = (viewportPx * 0.12f).coerceIn(22f, 42f)
    val autoDrivenProgress = (
        ((autoScrollElapsedMs - autoDelayMs).coerceAtLeast(0f) / 1000f) *
            autoScrollSpeedPxPerSecond /
            overflowPx.coerceAtLeast(1f)
        ).coerceIn(0f, 1f)
    return maxOf(lyricDrivenProgress, autoDrivenProgress)
}

/**
 * Time-driven back-and-forth marquee for lyrics without per-word timing: hold at the start,
 * scroll to the end, hold, then scroll back. The offset is continuous and never jumps.
 */
private fun miniPingPongMarqueeProgress(
    autoScrollElapsedMs: Float,
    overflowPx: Float,
    viewportPx: Int
): Float {
    val speedPxPerSecond = (viewportPx * 0.12f).coerceIn(22f, 42f)
    val travelMs = overflowPx / speedPxPerSecond * 1000f
    if (travelMs <= 0f) return 0f
    val holdMs = 800f
    val period = (travelMs + holdMs) * 2f
    val t = autoScrollElapsedMs % period
    return when {
        t < holdMs -> 0f
        t < holdMs + travelMs -> (t - holdMs) / travelMs
        t < holdMs * 2f + travelMs -> 1f
        else -> 1f - (t - holdMs * 2f - travelMs) / travelMs
    }.coerceIn(0f, 1f)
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

/**
 * 车机形态歌词块的文本：当前歌词行（带进度高亮）+ 下一句歌词（次要行）。
 * 无歌词时回退为歌手信息，与歌名块保持一致的观感。
 */
@Composable
internal fun rememberMiniPlayerLyricTextState(
    song: Song,
    lyricText: String?,
    lyricNextText: String?,
    lyricPrevText: String? = null
): MiniPlayerTextState {
    val songTitle = song.title.toSongTitlePresentation()
    val hasLyric = !lyricText.isNullOrBlank()
    return remember(song.id, songTitle.text, song.artist, lyricText, lyricNextText, lyricPrevText) {
        MiniPlayerTextState(
            songId = song.id,
            // 车机横屏：无歌词时右侧歌词区整块留白，不再用歌名/歌手填充。
            primary = if (hasLyric) lyricText.orEmpty() else "",
            secondary = if (hasLyric) lyricNextText.orEmpty() else "",
            showingLyric = hasLyric,
            scrollSecondary = hasLyric,
            highlightSecondaryWithProgress = false,
            primaryIsExplicit = false,
            secondaryIsExplicit = false
        )
    }
}

/**
 * 车机 mini 播放器右侧歌词单句：字体偏大，最多两行自适应；
 * 超出两行仍放不下则省略号截断（保证始终显示得下，不左右滚动）。
 * 已唱部分用主题色、未唱部分用常规色，随进度平滑着色。
 */
/**
 * 车机 mini 播放器右侧歌词：彩虹渐变 + 淡淡光晕。
 *
 * 日间用较深的彩虹色保证浅底可读，夜间用更亮的彩虹色并加强光晕，
 * 兼顾两种模式下的对比度；两行自适应，超出省略号截断。
 */
@Composable
private fun MiniPlayerCarLyricText(
    text: String,
    progress: Float,
    showingLyric: Boolean
) {
    val isDark = MiuixTheme.colorScheme.background.simpleLuminance() <= 0.5f
    val fontFamily = MiuixTheme.textStyles.main.fontFamily
    val safeProgress = progress.coerceIn(0f, 1f)
    // 彩虹渐变：粉 -> 橙 -> 黄 -> 绿 -> 青 -> 蓝 -> 紫。
    // 日间降低饱和与亮度，夜间提亮，保证两种模式下都可读。
    val rainbow = if (isDark) {
        listOf(
            Color(0xFFFF7BAC), Color(0xFFFF9E6B), Color(0xFFFFD85E), Color(0xFF7BE495),
            Color(0xFF5ED6E0), Color(0xFF6FA8FF), Color(0xFFB98CFF)
        )
    } else {
        listOf(
            Color(0xFFD81B60), Color(0xFFE05A16), Color(0xFFB8860B), Color(0xFF1B7F3B),
            Color(0xFF00707A), Color(0xFF1E4FBF), Color(0xFF7A2FBE)
        )
    }
    val brush = Brush.linearGradient(colors = rainbow)
    val glowColor = rainbow[if (safeProgress >= 0.999f) 0 else 3]
    // 光晕用 TextStyle.shadow（绘制在文字本身周围），
    // 不用 graphicsLayer 的 shadowElevation——后者会画出整块矩形阴影。
    val style = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = fontFamily,
        textAlign = TextAlign.Center,
        brush = brush,
        shadow = Shadow(
            color = glowColor.copy(alpha = if (isDark) 0.75f else 0.35f),
            blurRadius = if (isDark) 14f else 7f
        )
    )
    BasicText(
        text = text,
        style = style,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        softWrap = true,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * 车机形态的 mini 播放器文本双区布局：左半区固定显示歌名/歌手（左对齐），
 * 以内容区宽度 1/2 的中线为界，中线右侧显示歌词两行（右对齐 + 滚动）。
 * 使用自定义 Layout 精确取内容区宽的一半作为分界，避免 weight 近似偏差。
 * 歌词未加载或无歌词时，右侧回退为「歌名 - 歌手 / 歌手」占位。
 */
@Composable
internal fun MiniPlayerCarDualText(
    songInfoState: MiniPlayerTextState,
    lyricState: MiniPlayerTextState,
    previousLyric: String? = null,
    transitionDirection: Int,
    lyricProgress: Float,
    lyricPositionMs: Long,
    lyricTiming: MiniPlayerLyricTiming?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val smoothedPositionMs = rememberSmoothedMiniPlayerLyricPosition(
        sampledPositionMs = lyricPositionMs,
        isPlaying = isPlaying,
        timing = lyricTiming
    )
    Layout(
        content = {
            // 左半区：歌名/歌手两行，左对齐，不随歌词切换。
            Column {
                MiniPlayerTextRow(
                    text = songInfoState.primary,
                    explicit = songInfoState.primaryIsExplicit,
                    fontSize = 17,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    enabled = false,
                    highlightWithProgress = false,
                    fallbackProgress = 0f,
                    smoothedPositionMs = rememberSmoothedMiniPlayerLyricPosition(
                        sampledPositionMs = 0L,
                        isPlaying = false,
                        timing = null
                    ),
                    lyricTiming = null,
                    wordTiming = emptyList<LyricWord>()
                )
                MiniPlayerTextRow(
                    text = songInfoState.secondary,
                    explicit = false,
                    fontSize = 14,
                    fontWeight = FontWeight.Normal,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    enabled = false,
                    highlightWithProgress = false,
                    fallbackProgress = 0f,
                    smoothedPositionMs = rememberSmoothedMiniPlayerLyricPosition(
                        sampledPositionMs = 0L,
                        isPlaying = false,
                        timing = null
                    ),
                    lyricTiming = null,
                    wordTiming = emptyList<LyricWord>()
                )
            }
            // 右半区：只显示当前一句歌词，静态居中、不随歌词切换上下滚动。
            // 切换仅做淡入淡出（无位移），逐字高亮保留。右缘留出呼吸空间，
            // 车机横屏下文字贴边会让远距离阅读非常吃力。
            AnimatedContent(
                targetState = lyricState,
                transitionSpec = { miniPlayerLyricFadeTransition() },
                label = "MiniPlayerCarLyric"
            ) { state ->
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(end = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MiniPlayerCarLyricText(
                        text = state.primary,
                        progress = lyricProgress,
                        showingLyric = state.showingLyric,
                    )
                }
            }
        },
        modifier = modifier
    ) { measurables, constraints ->
        // 车机：歌词区整体向右侧移动——分界从中线左移到 46%，
        // 歌词区获得更多宽度容纳长歌词，视觉重心更靠右。
        val midX = (constraints.maxWidth * 0.46f).toInt()
        // 左块：从分界左侧起，占满左半区。
        val leftPlaceable = measurables[0].measure(
            Constraints(maxWidth = midX, minHeight = 0, maxHeight = constraints.maxHeight)
        )
        // 右块：从分界起，占满右半区（歌词区）。
        val rightPlaceable = measurables[1].measure(
            Constraints(
                maxWidth = constraints.maxWidth - midX,
                minHeight = 0,
                maxHeight = constraints.maxHeight
            )
        )
        val height = maxOf(leftPlaceable.height, rightPlaceable.height)
            .coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(constraints.maxWidth, height) {
            leftPlaceable.placeRelative(0, (height - leftPlaceable.height) / 2)
            rightPlaceable.placeRelative(midX, (height - rightPlaceable.height) / 2)
        }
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
