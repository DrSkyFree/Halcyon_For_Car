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
import com.ella.music.ui.UiFrameSampler
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 频谱电平的复用缓冲。
 *
 * 车机只有约 50MB 堆且 GC 极敏感：以前每帧新建一个 List（64 个装箱 Float）并写进
 * Compose 状态，既制造垃圾又触发整段重组。现在每帧写同一块数组，靠帧计数触发重绘。
 */
internal class SpectrumLevelBuffer(val size: Int = 64) {
    val values = FloatArray(size)
    var count: Int = 0

    fun clear() {
        count = 0
        values.fill(0f)
    }
}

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
    // 频谱目标与电平都放在复用缓冲里，避免每帧新建数组。
    val centeredTargets = remember { FloatArray(64) }
    val levelBuffer = remember { SpectrumLevelBuffer() }
    // 频谱帧率提高后，每帧的映射也会变快；这两块缓冲避免每帧分配。
    val coneRawBuffer = remember { FloatArray(CONE_BAND_COUNT) }
    val coverBandBuffer = remember { FloatArray(RAWS_ARTWORK_BAND_COUNT) }
    val motion = remember { ConeVisualizerMotion() }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    // Reused draw objects: building a Brush and a Path per frame fed the GC on the head unit.
    val curveBrush = remember(accent) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0f), accent.copy(alpha = .65f)))
    }
    val curvePath = remember { Path() }
    var frame by remember { mutableIntStateOf(0) }
    val playingState by rememberUpdatedState(isPlaying)
    val styleState by rememberUpdatedState(style)
    // Stop consuming spectrum frames while the player surface is hidden but resident;
    // otherwise the spectrum keeps updating behind the visible screen.
    val surfaceActive = LocalPlayerSurfaceActive.current
    // 频谱按需工作：可视化关闭、暂停或播放页不可见（进后台 / 收起）时，
    // 音频线程不再采样、后台线程不再算 FFT，这个功能在后台完全不占 CPU。
    SideEffect {
        VisualizerSpectrumBus.consumerActive = enabled && surfaceActive
        // 告诊用：只有可视化真的应该出帧时，visFps=0 才是异常。
        // 播放时才算帧；暂停时动画停了，不能报警。
        //
        // 不同样式的刷新频率本来就不一样，所以这里给的是「预期帧率」而不是布尔量：
        // 逐帧驱动的样式（锥形 / 曲线 / 封面叠加）应当接近屏幕刷新率；
        // RawS 频谱样式按设计只跑约 20fps（采集循环 50ms 一帧），
        // 若也按 45 去卡它，每 5 秒都会误报一次。
        com.ella.music.ui.UiPerfMonitor.sampler.visualizerExpectedFps =
            if (!enabled || !surfaceActive || !isPlaying) {
                0f
            } else if (style == SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM) {
                RAWS_SPECTRUM_EXPECTED_FPS
            } else {
                UiFrameSampler.LOW_VIS_FPS
            }
    }
    DisposableEffect(Unit) {
        onDispose {
            VisualizerSpectrumBus.consumerActive = false
            com.ella.music.ui.UiPerfMonitor.sampler.visualizerExpectedFps = 0f
        }
    }

    // The spectrum is computed from the decoded PCM of the Media3 pipeline
    // (VisualizerSpectrumBus), so it follows the media itself instead of the post-volume
    // output mix: the visualizer keeps animating while the device is muted and it needs
    // no microphone permission. One capture loop serves every style, because switching
    // styles must not tear down the audio tap.
    LaunchedEffect(enabled, surfaceActive) {
        levelBuffer.clear()
        centeredTargets.fill(0f)
        if (!enabled || !surfaceActive) return@LaunchedEffect
        var lastCaptureNanos = 0L
        var captureStyle = -1
        var lastFrameStamp = 0L
        var idleSinceNanos = 0L
        while (isActive) {
            val activeStyle = styleState
            if (activeStyle != captureStyle) {
                captureStyle = activeStyle
                levelBuffer.clear()
                lastCaptureNanos = 0L
            }
            val isRawsStyle = activeStyle == SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM
            val spectrumFrame = if (playingState) VisualizerSpectrumBus.latest() else null
            if (spectrumFrame == null || spectrumFrame.timestampNanos == lastFrameStamp) {
                if (playingState) {
                    // The pipeline delivers a frame roughly every 23 ms; a longer gap means
                    // the spectrum is gone (track ended, pipeline restarted) and the
                    // motions have to fall back to rest.
                    val now = System.nanoTime()
                    if (idleSinceNanos == 0L) {
                        idleSinceNanos = now
                    } else if (now - idleSinceNanos > 1_500_000_000L) {
                        idleSinceNanos = now
                        levelBuffer.clear()
                        centered.reset()
                        motion.reset()
                        coverMotion.reset()
                    }
                } else {
                    levelBuffer.clear()
                    lastCaptureNanos = 0L
                    delay(120L)
                    continue
                }
                delay(if (isRawsStyle) 50L else 16L)
                continue
            }
            lastFrameStamp = spectrumFrame.timestampNanos
            idleSinceNanos = 0L
            val buffer = spectrumFrame.fft
            val samplingRateHz = spectrumFrame.samplingRateHz
            val isFlowStyle = activeStyle == SettingsManager.AUDIO_VISUALIZER_STYLE_FLOW
            val isCoverOverlayStyle = activeStyle == SettingsManager.AUDIO_VISUALIZER_STYLE_COVER_OVERLAY
            if (isFlowStyle) {
                centeredSpectrumTargets(buffer, samplingRateHz, centeredTargets)
            } else if (isCoverOverlayStyle) {
                val now = System.nanoTime()
                val seconds = if (lastCaptureNanos == 0L) 1f / 60f
                    else (now - lastCaptureNanos) / 1_000_000_000f
                lastCaptureNanos = now
                rawsArtworkSpectrumTargets(buffer, samplingRateHz, RAWS_ARTWORK_BAND_COUNT, coverBandBuffer)
                coverMotion.submit(coverBandBuffer, seconds)
            } else if (isRawsStyle) {
                mapFftToLogBars(buffer, levelBuffer.values, barCount = 64)
                levelBuffer.count = 64
            } else {
                coneSpectrumTargets(buffer, levelBuffer.values, coneRawBuffer)
                levelBuffer.count = 64
            }
            // 字节已经读进上面各自的缓冲了，这帧可以释放，
            // 生产者下一帧就能复用这个数组（不再每帧新建 1KB）。
            spectrumFrame.release()
            frame++
            if (isRawsStyle) {
                // RawS 频谱样式没有独立的帧循环，它的画面由采集循环驱动，
                // 所以在这里计帧，否则 visFps 一直是 0。
                com.ella.music.ui.UiPerfMonitor.sampler.onVisualizerFrame()
            }
            delay(if (isRawsStyle) 50L else 16L)
        }
    }

    LaunchedEffect(style) {
        levelBuffer.clear()
        centeredTargets.fill(0f)
        centered.reset()
        motion.reset()
        coverMotion.reset()
    }

    LaunchedEffect(coneStyle, surfaceActive, isPlaying, motion, style) {
        if (!coneStyle || !surfaceActive || !isPlaying) { motion.reset(); frame++; return@LaunchedEffect }
        var previous = 0L
        while (isActive) {
            withFrameNanos { now ->
                com.ella.music.ui.UiPerfMonitor.sampler.onVisualizerFrame()
                if (previous != 0L) motion.advance(levelBuffer.values, viewport.width.toFloat(), viewport.height.toFloat(),
                    (now - previous) / 1_000_000_000f, style)
                previous = now
                frame++
            }
        }
    }
    LaunchedEffect(defaultStyle, surfaceActive, isPlaying, centered, style) {
        if (!defaultStyle || !surfaceActive || !isPlaying) { centered.reset(); frame++; return@LaunchedEffect }
        var previous = 0L
        while (isActive) {
            withFrameNanos { now ->
                com.ella.music.ui.UiPerfMonitor.sampler.onVisualizerFrame()
                if (previous != 0L) centered.advance(centeredTargets, (now - previous) / 1_000_000_000f)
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
                // 这个循环也在动画，必须计帧，否则 visFps 一直是 0。
                com.ella.music.ui.UiPerfMonitor.sampler.onVisualizerFrame()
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
            if (style == SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM) {
                @Suppress("UNUSED_VARIABLE") val frameDependency = frame
                drawRawSSpectrum(levelBuffer.values, accent, blurRadius)
            } else {
                @Suppress("UNUSED_VARIABLE") val frameDependency = frame
                drawBetterLyricsSpectrumCurve(centered.levels, curveBrush, curvePath, accent, blurRadius)
            }
        }
    }
}

/**
 * RawS 频谱样式的预期帧率。
 *
 * 这个样式没有独立的帧循环，画面由采集循环驱动（50ms 一帧）。
 */
private const val RAWS_SPECTRUM_EXPECTED_FPS = 15f

/** RawS Music-inspired mirrored FFT columns, adapted to Halcyon's Media3 visualizer stream. */
private fun DrawScope.drawRawSSpectrum(levels: FloatArray, accent: Color, blurDp: Int = 0) {
    if (levels.size < 2 || size.width <= 0f || size.height <= 0f) return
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

/**
 * One continuous Catmull-Rom envelope, with the bottom-anchored gradient of BetterLyrics.
 *
 * 峰值自适应：波形顶端留出余量，超出画布的部分不会再被裁成平头。
 */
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
    // 峰值自适应：把最高峰压到画布内（留余量给描边与柔化），避免被裁成平头。
    val fit = spectrumPeakFit(levels, PEAK_FIT_LIMIT)
    fun point(index: Int): Offset {
        val i = index.coerceIn(0, levels.lastIndex)
        return Offset(i * spacing, size.height - height * levels[i] * fit)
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

/** 频谱曲线允许占用的最高比例，其余余量留给描边与柔化，避免顶端被裁切。 */
private const val PEAK_FIT_LIMIT = 0.96f

/**
 * 峰值自适应系数：把整条频谱按峰值缩放，保证最高点落在画布内且留有余量。
 * 纯函数，便于单测。
 */
internal fun spectrumPeakFit(levels: FloatArray, limit: Float = 0.96f): Float {
    var peak = 0f
    for (level in levels) {
        if (level > peak) peak = level
    }
    if (peak <= 0f) return 1f
    return if (peak > limit) limit / peak else 1f
}

/**
 * 把频谱映射成对数分箱的柱子电平，直接写进 [out]（不再每帧新建 List）。
 */
private fun mapFftToLogBars(
    fft: ByteArray,
    out: FloatArray,
    barCount: Int
) {
    val binCount = fft.size / 2
    if (binCount <= 2) {
        for (index in out.indices) out[index] = 0.06f
        return
    }

    for (index in 0 until barCount) {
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
        val old = out[index]
        out[index] = if (shaped > old) {
            old * 0.42f + shaped * 0.58f
        } else {
            old * 0.84f + shaped * 0.16f
        }
    }
}
