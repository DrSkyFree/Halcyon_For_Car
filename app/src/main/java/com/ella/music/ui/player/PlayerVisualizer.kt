package com.ella.music.ui.player

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.ella.music.data.SettingsManager
import com.ella.music.player.VisualizerSpectrumBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

@Composable
internal fun AudioVisualizer(
    enabled: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    opacity: Float = 1f,
    accent: Color,
    /** False where the portrait cover is covered by another surface (e.g. landscape overlay). */
    coverOverlayAllowed: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val rainbow by settingsManager.audioVisualizerRainbow.collectAsState(initial = false)
    val blurRadius by settingsManager.audioVisualizerBlur.collectAsState(initial = 0)
    val selectedStyle by settingsManager.audioVisualizerStyle.collectAsState(
        initial = SettingsManager.DEFAULT_AUDIO_VISUALIZER_STYLE
    )
    val style = selectedStyle
    val heightPercent by settingsManager.audioVisualizerHeight.collectAsState(
        initial = SettingsManager.DEFAULT_AUDIO_VISUALIZER_HEIGHT
    )
    val coneStyle = style in setOf(SettingsManager.AUDIO_VISUALIZER_STYLE_PARTICLES,
        SettingsManager.AUDIO_VISUALIZER_STYLE_STRINGS, SettingsManager.AUDIO_VISUALIZER_STYLE_CLASSIC_BARS,
        SettingsManager.AUDIO_VISUALIZER_STYLE_WATER_RIPPLE)
    val coverStyle = style == SettingsManager.AUDIO_VISUALIZER_STYLE_COVER_OVERLAY
    val defaultStyle = !coneStyle && !coverStyle && style != SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM
    val fallbackCoverHost = remember { PlayerCoverVisualizerHost() }
    val coverHost = LocalPlayerCoverVisualizerHost.current ?: fallbackCoverHost
    val coverMotion = coverHost.motion
    val coverSlotsActive = coverStyle && coverOverlayAllowed
    SideEffect {
        coverHost.rainbow = rainbow
        coverHost.active = coverSlotsActive
        coverHost.playing = isPlaying
        coverHost.opacity = opacity
        coverHost.blurRadiusDp = blurRadius
    }
    DisposableEffect(coverHost) {
        onDispose { coverHost.active = false }
    }
    val centered = remember { CenteredSpectrumMotion() }
    var centeredTargets by remember { mutableStateOf(FloatArray(64)) }
    val motion = remember { ConeVisualizerMotion() }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    // Reused draw objects: building a Brush and a Path per frame fed the GC on the head unit.
    val curveBrush = remember(accent) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0f), accent.copy(alpha = .65f)))
    }
    val curvePath = remember { Path() }
    var frame by remember { mutableIntStateOf(0) }
    var levels by remember { mutableStateOf<List<Float>>(emptyList()) }
    val playingState by rememberUpdatedState(isPlaying)
    val styleState by rememberUpdatedState(style)
    // Stop consuming spectrum frames while the player surface is hidden but resident;
    // otherwise the spectrum keeps updating behind the visible screen.
    val surfaceActive = LocalPlayerSurfaceActive.current
    // 频谱按需工作：可视化关闭、暂停或播放页不可见（进后台 / 收起）时，
    // 音频线程不再采样、后台线程不再算 FFT，这个功能在后台完全不占 CPU。
    SideEffect {
        VisualizerSpectrumBus.consumerActive = enabled && surfaceActive
    }
    DisposableEffect(Unit) {
        onDispose { VisualizerSpectrumBus.consumerActive = false }
    }

    // The spectrum is computed from the decoded PCM of the Media3 pipeline
    // (VisualizerSpectrumBus), so it follows the media itself instead of the post-volume
    // output mix: the visualizer keeps animating while the device is muted and it needs
    // no microphone permission. One capture loop serves every style, because switching
    // styles must not tear down the audio tap.
    LaunchedEffect(enabled, surfaceActive) {
        levels = emptyList()
        centeredTargets = FloatArray(64)
        if (!enabled || !surfaceActive) return@LaunchedEffect
        var smoothedLevels = emptyList<Float>()
        var lastCaptureNanos = 0L
        var captureStyle = -1
        var lastFrameStamp = 0L
        var idleSinceNanos = 0L
        while (isActive) {
            val activeStyle = styleState
            if (activeStyle != captureStyle) {
                captureStyle = activeStyle
                smoothedLevels = emptyList()
                lastCaptureNanos = 0L
            }
            val isRawsStyle = activeStyle == SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM
            val frame = if (playingState) VisualizerSpectrumBus.latest() else null
            if (frame == null || frame.timestampNanos == lastFrameStamp) {
                if (playingState) {
                    // The pipeline delivers a frame roughly every 23 ms; a longer gap means
                    // the spectrum is gone (track ended, pipeline restarted) and the
                    // motions have to fall back to rest.
                    val now = System.nanoTime()
                    if (idleSinceNanos == 0L) {
                        idleSinceNanos = now
                    } else if (now - idleSinceNanos > 1_500_000_000L) {
                        idleSinceNanos = now
                        smoothedLevels = emptyList()
                        levels = emptyList()
                        centered.reset()
                        motion.reset()
                        coverMotion.reset()
                    }
                } else {
                    smoothedLevels = emptyList()
                    levels = emptyList()
                    lastCaptureNanos = 0L
                    delay(120L)
                    continue
                }
                delay(if (isRawsStyle) 50L else 16L)
                continue
            }
            lastFrameStamp = frame.timestampNanos
            idleSinceNanos = 0L
            val buffer = frame.fft
            val samplingRateHz = frame.samplingRateHz
            val isFlowStyle = activeStyle == SettingsManager.AUDIO_VISUALIZER_STYLE_FLOW
            val isCoverOverlayStyle = activeStyle == SettingsManager.AUDIO_VISUALIZER_STYLE_COVER_OVERLAY
            if (isFlowStyle) {
                centeredTargets = centeredSpectrumTargets(buffer, samplingRateHz)
            } else if (isCoverOverlayStyle) {
                val now = System.nanoTime()
                val seconds = if (lastCaptureNanos == 0L) 1f / 60f
                    else (now - lastCaptureNanos) / 1_000_000_000f
                lastCaptureNanos = now
                coverMotion.submit(rawsArtworkSpectrumTargets(buffer, samplingRateHz), seconds)
            } else if (isRawsStyle) {
                smoothedLevels = mapFftToLogBars(buffer, smoothedLevels, barCount = 64)
                levels = smoothedLevels
            } else {
                smoothedLevels = coneSpectrumTargets(buffer)
                levels = smoothedLevels
            }
            delay(if (isRawsStyle) 50L else 16L)
        }
    }

    LaunchedEffect(style) {
        levels = emptyList()
        centeredTargets = FloatArray(64)
        centered.reset()
        motion.reset()
        coverMotion.reset()
    }

    val latestLevels by rememberUpdatedState(levels)
    val silentLevels = remember { List(64) { 0f } }
    LaunchedEffect(coneStyle, surfaceActive, isPlaying, motion, style) {
        if (!coneStyle || !surfaceActive || !isPlaying) { motion.reset(); frame++; return@LaunchedEffect }
        var previous = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (previous != 0L) motion.advance(latestLevels, viewport.width.toFloat(), viewport.height.toFloat(),
                    (now - previous) / 1_000_000_000f, style)
                previous = now
                frame++
            }
        }
    }
    val currentCenteredTargets by rememberUpdatedState(centeredTargets)
    LaunchedEffect(defaultStyle, surfaceActive, isPlaying, centered, style) {
        if (!defaultStyle || !surfaceActive || !isPlaying) { centered.reset(); frame++; return@LaunchedEffect }
        var previous = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (previous != 0L) centered.advance(currentCenteredTargets, (now - previous) / 1_000_000_000f)
                previous = now
                frame++
            }
        }
    }
    // RawS display clock: after a pause the columns release to rest, then the loop stops.
    LaunchedEffect(coverStyle, surfaceActive, isPlaying, coverMotion) {
        if (!coverStyle || !surfaceActive) return@LaunchedEffect
        var previous = 0L
        while (isActive && (isPlaying || coverMotion.hasVisibleEnergy())) {
            withFrameNanos { now ->
                if (previous != 0L) coverMotion.advance((now - previous) / 1_000_000_000f, isPlaying)
                previous = now
                coverHost.frame++
            }
        }
        coverHost.frame++
    }
    // A visible cover slot draws the cover style inside the artwork instead of here.
    if (coverSlotsActive && coverHost.visibleCovers > 0) return
    // Every style shares the flow curve's default height (25% of the player surface), scaled
    // by the user's visualizer-height percentage. Styles draw relative to this box.
    val visualizerModifier = modifier.fillMaxWidth().fillMaxHeight(audioVisualizerHeightFraction(heightPercent))
    // 安卓 9 上 Modifier.blur 是空操作，模糊改为在绘制里自绘柔化（见 SoftBlur）。
    Canvas(modifier = visualizerModifier.rainbowVisualizer(rainbow)
        .onSizeChanged { viewport = it }.graphicsLayer {
        alpha = (if (isPlaying) 1f else 0.42f) * opacity.coerceIn(0f, 1f)
    }) {
        if (coneStyle) {
            @Suppress("UNUSED_VARIABLE") val frameDependency = frame
            motion.draw(this, style, accent, blurRadius)
        } else if (coverStyle) {
            @Suppress("UNUSED_VARIABLE") val frameDependency = coverHost.frame
            drawRawSArtworkSpectrum(coverMotion.levels, isPlaying, blurDp = blurRadius)
        } else {
            val displayLevels = if (levels.size == 64) levels else silentLevels
            if (style == SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM) drawRawSSpectrum(displayLevels, accent, blurRadius)
            else {
                @Suppress("UNUSED_VARIABLE") val frameDependency = frame
                drawBetterLyricsSpectrumCurve(centered.levels, curveBrush, curvePath, accent, blurRadius)
            }
        }
    }
}

/** RawS Music-inspired mirrored FFT columns, adapted to Halcyon's Media3 visualizer stream. */
private fun DrawScope.drawRawSSpectrum(levels: List<Float>, accent: Color, blurDp: Int = 0) {
    if (levels.isEmpty() || size.width <= 0f || size.height <= 0f) return
    val slotWidth = size.width / levels.size
    val barWidth = (slotWidth * 0.38f).coerceAtLeast(0.75f * density)
    val axisY = size.height * 0.55f
    val maximumHalfHeight = size.height * 0.43f
    val minimumHalfHeight = 1.1f * density
    val radius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

    // One brush for all bars: building it per bar allocated 64 brushes per frame.
    val barBrush = Brush.verticalGradient(
        0f to accent.copy(alpha = 0.62f),
        0.5f to Color.White.copy(alpha = 0.86f),
        1f to accent.copy(alpha = 0.62f),
        startY = axisY - maximumHalfHeight,
        endY = axisY + maximumHalfHeight
    )
    levels.forEachIndexed { index, rawLevel ->
        val shaped = sqrt(rawLevel.coerceIn(0f, 1f))
        val halfHeight = minimumHalfHeight + maximumHalfHeight * shaped
        val x = (index + 0.5f) * slotWidth
        drawRoundRect(
            color = accent.copy(alpha = 0.12f),
            topLeft = Offset(x - barWidth * 0.7f, axisY - halfHeight - density),
            size = Size(barWidth * 1.4f, halfHeight * 2f + density * 2f),
            cornerRadius = radius
        )
        if (blurDp > 0) {
            softRoundRect(
                color = accent.copy(alpha = 0.18f),
                topLeft = Offset(x - barWidth * 0.5f, axisY - halfHeight),
                size = Size(barWidth, halfHeight * 2f),
                cornerRadius = radius,
                blurDp = blurDp
            )
        }
        drawRoundRect(
            brush = barBrush,
            topLeft = Offset(x - barWidth * 0.5f, axisY - halfHeight),
            size = Size(barWidth, halfHeight * 2f),
            cornerRadius = radius
        )
    }
}

/** One continuous Catmull-Rom envelope, with the bottom-anchored gradient of BetterLyrics. */
private fun DrawScope.drawBetterLyricsSpectrumCurve(
    levels: FloatArray,
    curveBrush: Brush,
    curvePath: Path,
    curveColor: Color,
    blurDp: Int
) {
    if (levels.size < 2 || size.width <= 0f || size.height <= 0f) return
    val spacing = size.width / levels.lastIndex
    // The canvas is already the visualizer box (25% of the player surface at 100% height),
    // so the envelope uses its full height and scales with the visualizer-height setting.
    val height = size.height
    fun point(index: Int): Offset {
        val i = index.coerceIn(0, levels.lastIndex)
        return Offset(i * spacing, size.height - height * levels[i])
    }
    // The path is reused across frames: allocating a new one every frame fed the GC.
    curvePath.reset()
    val curve = curvePath.apply {
        val first = point(0)
        moveTo(first.x, first.y)
        for (index in 0 until levels.lastIndex) {
            val before = point(index - 1)
            val start = point(index)
            val end = point(index + 1)
            val after = point(index + 2)
            val c1 = start + (end - before) / 6f
            val c2 = end - (after - start) / 6f
            cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
        }
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    softStrokeHalo(curve, curveColor, width = 3f, blurDp = blurDp)
    drawPath(curve, curveBrush)
}

private fun mapFftToLogBars(
    fft: ByteArray,
    previous: List<Float>,
    barCount: Int
): List<Float> {
    val binCount = fft.size / 2
    if (binCount <= 2) return List(barCount) { 0.06f }

    return List(barCount) { index ->
        val startRatio = index.toFloat() / barCount
        val endRatio = (index + 1f) / barCount
        val startBin = (1f + (binCount - 2) * startRatio * startRatio)
            .toInt()
            .coerceIn(1, binCount - 1)
        val endBin = (1f + (binCount - 2) * endRatio * endRatio)
            .toInt()
            .coerceIn(startBin, binCount - 1)

        var peak = 0f
        for (bin in startBin..endBin) {
            val real = fft[bin * 2].toFloat()
            val imag = fft[bin * 2 + 1].toFloat()
            peak = max(peak, sqrt(real * real + imag * imag))
        }

        val db = 20f * (ln(peak.coerceAtLeast(1f)) / ln(10f))
        val normalized = ((db - 16f) / 36f).coerceIn(0f, 1f)
        val shaped = 0.06f + sqrt(normalized) * 0.94f
        val old = previous.getOrNull(index) ?: 0.06f
        if (shaped > old) {
            old * 0.42f + shaped * 0.58f
        } else {
            old * 0.84f + shaped * 0.16f
        }
    }
}
