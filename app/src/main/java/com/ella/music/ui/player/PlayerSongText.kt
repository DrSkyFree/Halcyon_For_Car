package com.ella.music.ui.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.model.Song
import com.ella.music.ui.components.ExplicitSongTitle
import kotlinx.coroutines.isActive

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun PlayerSongMetaText(
    song: Song?,
    annotation: String,
    titleFontSize: TextUnit,
    artistFontSize: TextUnit,
    artistAlpha: Float,
    modifier: Modifier = Modifier,
    fallbackTitle: String? = null,
    showArtistWithAnnotation: Boolean = false,
    artistOverride: String? = null,
    artistIconRes: Int? = null,
    contentColor: Color = Color.White,
    textAlign: TextAlign = TextAlign.Start,
    fontFamily: FontFamily? = null,
    titleMarqueeEnabled: Boolean = true,
    artistMarqueeEnabled: Boolean = true,
    onArtistClick: (() -> Unit)? = null,
    onAlbumClick: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    onTitleLongClick: (() -> Unit)? = null
) {
    val artist = song?.artist.orEmpty()
    val displayArtist = artistOverride?.takeIf { it.isNotBlank() } ?: artist
    val artistClickEnabled = artistOverride.isNullOrBlank() && artist.isNotBlank()
    val gestures = LocalPlayerQuickGestures.current
    val artistLongPress = gestures.artistLongPress
    val resolvedTitleClick = (onTitleClick ?: gestures.titleClick)?.takeIf { song != null }
    val titleGestureModifier = if (onTitleLongClick != null || resolvedTitleClick != null) {
        Modifier.combinedClickable(
            onClick = { resolvedTitleClick?.invoke() },
            onLongClick = onTitleLongClick
        )
    } else {
        Modifier
    }
    Column(modifier = modifier) {
        PlayerSongTitleText(
            text = song?.title?.takeIf { it.isNotBlank() }
                ?: fallbackTitle?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.player_not_playing),
            fontSize = titleFontSize,
            fontWeight = FontWeight.ExtraBold,
            color = contentColor.copy(alpha = 0.96f),
            textAlign = textAlign,
            fontFamily = fontFamily,
            marqueeEnabled = titleMarqueeEnabled && gestures.titleMarquee,
            modifier = Modifier
                .fillMaxWidth()
                .then(titleGestureModifier)
        )
        if (annotation.isNotBlank()) {
            PlayerMarqueeText(
                text = annotation,
                fontSize = (artistFontSize.value * 0.82f).sp,
                fontWeight = FontWeight.Bold,
                color = contentColor.copy(alpha = (artistAlpha + 0.16f).coerceAtMost(0.82f)),
                textAlign = textAlign,
                fontFamily = fontFamily,
                enabled = artistMarqueeEnabled && gestures.subtitleMarquee,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (displayArtist.isNotBlank() && (annotation.isBlank() || showArtistWithAnnotation)) {
            val artistModifier = Modifier
                .fillMaxWidth()
                .then(
                    if ((artistClickEnabled && onArtistClick != null) || artistLongPress != null) {
                        Modifier.combinedClickable(
                            onClick = { if (artistClickEnabled) onArtistClick?.invoke() },
                            onLongClick = artistLongPress
                        )
                    } else {
                        Modifier
                    }
                )
            if (artistIconRes != null) {
                Row(
                    modifier = artistModifier,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(artistIconRes),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(contentColor.copy(alpha = artistAlpha)),
                        modifier = Modifier.size(artistFontSize.value.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    PlayerMarqueeText(
                        text = displayArtist,
                        fontSize = artistFontSize,
                        fontWeight = FontWeight.Bold,
                        color = contentColor.copy(alpha = artistAlpha),
                        textAlign = textAlign,
                        fontFamily = fontFamily,
                        enabled = artistMarqueeEnabled && gestures.subtitleMarquee,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                PlayerMarqueeText(
                    text = displayArtist,
                    fontSize = artistFontSize,
                    fontWeight = FontWeight.Bold,
                    color = contentColor.copy(alpha = artistAlpha),
                    textAlign = textAlign,
                    fontFamily = fontFamily,
                    enabled = artistMarqueeEnabled && gestures.subtitleMarquee,
                    modifier = artistModifier
                )
            }
        }
    }
}

@Composable
internal fun PlayerSongTitleText(
    text: String,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    color: Color,
    textAlign: TextAlign = TextAlign.Start,
    fontFamily: FontFamily? = null,
    marqueeEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (marqueeEnabled) {
        ExplicitSongTitle(
            title = text,
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            fontFamily = fontFamily,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            textAlign = textAlign,
            modifier = modifier,
            titleModifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
            matchBadgeToTitleSize = true
        )
    } else {
        BasicText(
            text = text,
            style = TextStyle(
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = fontFamily,
                color = color,
                textAlign = textAlign
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun PlayerMarqueeText(
    text: String,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    color: Color,
    textAlign: TextAlign = TextAlign.Start,
    fontFamily: FontFamily? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!enabled) {
        BasicText(
            text = text,
            style = TextStyle(
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = fontFamily,
                color = color,
                textAlign = textAlign
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.fillMaxWidth()
        )
        return
    }
    // AnnotatedString 每次重组都新建的话，下面的 remember(text) 键每帧都在变，
    // 跑马灯的计时会被反复重置——先把实例固定住。
    val annotated = remember(text) { AnnotatedString(text) }
    LyriconStyleMarqueeText(
        text = annotated,
        style = TextStyle(
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            color = color
        ),
        enabled = true,
        textAlign = textAlign,
        modifier = modifier
    )
}

/**
 * 跑马灯的排版结果缓存。
 *
 * 滚动位移是绘制期的事：只挪 graphicsLayer 的 translationX，
 * 不再把「当前时间」读进 Layout 的测量 lambda。
 * 之前每帧都会重新排版两遍文字（Paragraph / TextLayoutResult 全新分配），
 * 车机小堆上这就是每秒上万个临时对象，GC 直接被喂爆。
 */
private class MarqueeLayout {
    var textWidthPx = 0f
    var containerWidthPx = 0f
    var overflowPx = 0f
    var spacingPx = 0f
    var enabled = false

    val shouldScroll: Boolean get() = enabled && overflowPx > 0f

    fun scrollOffsetPx(
        elapsedMs: Float,
        speedPxPerMs: Float,
        initialDelayMs: Long,
        loopDelayMs: Long
    ): Float {
        if (!shouldScroll) return 0f
        return -lyriconMarqueeOffsetPx(
            elapsedMs = elapsedMs,
            textWidthPx = textWidthPx,
            spacingPx = spacingPx,
            speedPxPerMs = speedPxPerMs,
            initialDelayMs = initialDelayMs,
            loopDelayMs = loopDelayMs
        )
    }

    fun alignOffsetPx(textAlign: TextAlign): Float {
        if (shouldScroll) return 0f
        return when (textAlign) {
            TextAlign.Center -> ((containerWidthPx - textWidthPx) / 2f).coerceAtLeast(0f)
            TextAlign.End, TextAlign.Right -> (containerWidthPx - textWidthPx).coerceAtLeast(0f)
            else -> 0f
        }
    }
}

@Composable
internal fun LyriconStyleMarqueeText(
    text: AnnotatedString,
    style: TextStyle,
    enabled: Boolean,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
    ghostSpacing: androidx.compose.ui.unit.Dp = 70.dp,
    speedDpPerSecond: Float = 40f,
    initialDelayMs: Long = 300L,
    loopDelayMs: Long = 700L
) {
    val density = LocalDensity.current
    val spacingPx = with(density) { ghostSpacing.toPx() }
    val speedPxPerMs = with(density) { speedDpPerSecond.dp.toPx() } / 1000f
    var elapsedMs by remember(text, enabled) { mutableFloatStateOf(0f) }
    // 排版结果（文字宽度、溢出量）缓存下来：测量阶段写普通字段，不触发任何失效。
    val metrics = remember(text, enabled) { MarqueeLayout() }

    LaunchedEffect(text, enabled) {
        elapsedMs = 0f
        if (!enabled) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    elapsedMs += (frameNanos - lastFrameNanos) / 1_000_000f
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    Layout(
        content = {
            BasicText(
                text = text,
                style = style.copy(textAlign = textAlign),
                maxLines = 1,
                overflow = TextOverflow.Visible,
                // 位移只改绘制变换：测量结果保持不变，文字不必逐帧重排。
                modifier = Modifier.graphicsLayer {
                    translationX = metrics.scrollOffsetPx(
                        elapsedMs = elapsedMs,
                        speedPxPerMs = speedPxPerMs,
                        initialDelayMs = initialDelayMs,
                        loopDelayMs = loopDelayMs
                    ) + metrics.alignOffsetPx(textAlign)
                }
            )
            BasicText(
                text = text,
                style = style.copy(textAlign = textAlign),
                maxLines = 1,
                overflow = TextOverflow.Visible,
                modifier = Modifier.graphicsLayer {
                    translationX = metrics.scrollOffsetPx(
                        elapsedMs = elapsedMs,
                        speedPxPerMs = speedPxPerMs,
                        initialDelayMs = initialDelayMs,
                        loopDelayMs = loopDelayMs
                    )
                }
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
    ) { measurables, constraints ->
        val textConstraints = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        val primary = measurables[0].measure(textConstraints)
        val ghost = measurables[1].measure(textConstraints)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else primary.width
        val height = primary.height
        metrics.textWidthPx = primary.width.toFloat()
        metrics.containerWidthPx = width.toFloat()
        metrics.overflowPx = (primary.width - width).coerceAtLeast(0).toFloat()
        metrics.spacingPx = spacingPx
        metrics.enabled = enabled

        layout(width, height) {
            primary.placeRelative(0, 0)
            if (metrics.shouldScroll) {
                ghost.placeRelative((primary.width + spacingPx).toInt(), 0)
            }
        }
    }
}

internal fun lyriconMarqueeOffsetPx(
    elapsedMs: Float,
    textWidthPx: Float,
    spacingPx: Float,
    speedPxPerMs: Float,
    initialDelayMs: Long,
    loopDelayMs: Long
): Float {
    val activeMs = (elapsedMs - initialDelayMs).coerceAtLeast(0f)
    if (activeMs <= 0f) return 0f
    val unit = textWidthPx + spacingPx
    val travelMs = unit / speedPxPerMs.coerceAtLeast(0.001f)
    val cycleMs = travelMs + loopDelayMs
    val cycleTime = activeMs % cycleMs
    if (cycleTime >= travelMs) return 0f
    return (cycleTime * speedPxPerMs).coerceIn(0f, unit)
}
