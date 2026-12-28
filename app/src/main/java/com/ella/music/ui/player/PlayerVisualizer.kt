package com.ella.music.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.ella.music.data.SettingsManager
import com.ella.music.player.VisualizerSpectrumBus
import com.ella.music.ui.UiFrameSampler
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/** 镜像频谱的柱子数量。 */
internal const val RAWS_BAR_COUNT = 64

/** 流光曲线的频段数量（中心对称：低频在中间，两侧是高频）。 */
internal const val CENTERED_BAND_COUNT = 64

/**
 * 频谱电平的复用缓冲。
 *
 * 镜像频谱的柱子电平写在这里，不再每帧新建数组（以前每帧 new 一个 List，
 * 既制造垃圾又触发整段重组）。
 */
internal class SpectrumLevelBuffer(val size: Int = RAWS_BAR_COUNT) {
    val values = FloatArray(size)
    var count: Int = 0

    fun clear() {
        count = 0
        values.fill(0f)
    }
}

/**
 * 播放页底部的音乐可视化。
 *
 * 0.2.57 起只剩两种样式：
 * - 流光曲线：一条连续包络，动画跑在 vsync 上（每帧一帧，画面与界面同步）；
 * - 镜像频谱：RawS 风格的对称柱，画面由采集帧驱动（频谱到一帧就重绘一帧）。
 *
 * 两者共用同一条采集循环：Media3 解码出来的 PCM 经 1024→512 点 FFT 后由
 * VisualizerSpectrumBus 发布，这里按 16ms 的节拍取帧。取帧节奏必须与发布节奏
 * 匹配（发布比取帧慢），否则被跳过的帧不会归还字节池，1KB 数组会退化成每帧新建。
 */
@Composable
internal fun AudioVisualizer(
    enabled: Boolean,
    isPlaying: Boolean,
    /** 当前曲目 id：切歌时立刻清零重画，不让上一首的形状拖尾。 */
    trackKey: Long = 0L,
    opacity: Float = 1f,
    accent: Color,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val context = LocalContext.current
    val density = LocalDensity.current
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
    val rawsStyle = style == SettingsManager.AUDIO_VISUALIZER_STYLE_RAWS_SPECTRUM

    // 频谱目标与电平都放在复用缓冲里，避免每帧新建数组。
    val centeredTargets = remember { FloatArray(CENTERED_BAND_COUNT) }
    val centered = remember { CenteredSpectrumMotion() }
    val levelBuffer = remember { SpectrumLevelBuffer() }
    // Reused draw objects: building a Brush and a Path per frame fed the GC on the head unit.
    val curveBrush = remember(accent) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0f), accent.copy(alpha = .65f)))
    }
    val curvePath = remember { Path() }
    // 柔化描边的描边对象常驻：安卓 9 没有 RenderEffect，柔化靠多层叠加，
    // 每帧新建 Stroke 会在车机小堆上持续制造垃圾。
    val haloStrokes = remember(blurRadius, density) { softHaloStrokes(3f, blurRadius, density) }
    var frame by remember { mutableIntStateOf(0) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    // 镜像频谱的柱体渐变随视口与主色变化：提到这里常驻，避免每帧新建 Brush。
    val rawsBarBrush = remember(accent, viewport) {
        if (viewport == IntSize.Zero) {
            null
        } else {
            val axisY = viewport.height * 0.55f
            val maximumHalfHeight = viewport.height * 0.43f
            Brush.verticalGradient(
                0f to accent.copy(alpha = 0.62f),
                0.5f to Color.White.copy(alpha = 0.86f),
                1f to accent.copy(alpha = 0.62f),
                startY = axisY - maximumHalfHeight,
                endY = axisY + maximumHalfHeight
            )
        }
    }
    val playingState by rememberUpdatedState(isPlaying)
    val rawsStyleState by rememberUpdatedState(rawsStyle)
    val trackKeyState by rememberUpdatedState(trackKey)
    // Stop consuming spectrum frames while the player surface is hidden but resident;
    // otherwise the spectrum keeps updating behind the visible screen.
    val surfaceActive = LocalPlayerSurfaceActive.current
    // 频谱按需工作：可视化关闭、暂停或播放页不可见（进后台 / 收起）时，
    // 音频线程不再采样、后台线程不再算 FFT，这个功能在后台完全不占 CPU。
    SideEffect {
        VisualizerSpectrumBus.consumerActive = enabled && surfaceActive
        // 告诊用：只有可视化真的应该出帧时，visFps=0 才是异常。
        // 两种样式都由采集帧或 vsync 帧驱动，预期帧率统一按界面帧率算。
        com.ella.music.ui.UiPerfMonitor.sampler.visualizerExpectedFps =
            if (!enabled || !surfaceActive || !isPlaying) {
                0f
            } else if (rawsStyle) {
                UiFrameSampler.LOW_VIS_FPS
            } else {
                // 中心频谱按 30fps 推进，预期帧率同步改成 30，避免诊断误报「可视化拖后腿」。
                30f
            }
    }
    DisposableEffect(Unit) {
        onDispose {
            VisualizerSpectrumBus.consumerActive = false
            com.ella.music.ui.UiPerfMonitor.sampler.visualizerExpectedFps = 0f
        }
    }

    // 采集循环：按固定节拍取频谱帧。两种样式共用，只有目标映射不同。
    LaunchedEffect(enabled, surfaceActive) {
        levelBuffer.clear()
        centeredTargets.fill(0f)
        if (!enabled || !surfaceActive) return@LaunchedEffect
        var lastCaptureNanos = 0L
        var lastFrameStamp = 0L
        var idleSinceNanos = 0L
        var lastTrackKey = trackKeyState
        while (isActive) {
            val spectrumFrame = if (playingState) VisualizerSpectrumBus.latest() else null
            if (spectrumFrame == null || spectrumFrame.timestampNanos == lastFrameStamp) {
                if (playingState) {
                    // The pipeline delivers a frame roughly every 20 ms; a longer gap means
                    // the spectrum is gone (track ended, pipeline restarted) and the
                    // motions have to fall back to rest.
                    val now = System.nanoTime()
                    if (idleSinceNanos == 0L) {
                        idleSinceNanos = now
                    } else if (now - idleSinceNanos > 1_500_000_000L) {
                        idleSinceNanos = now
                        levelBuffer.clear()
                        centered.reset()
                    }
                } else {
                    levelBuffer.clear()
                    lastCaptureNanos = 0L
                    delay(120L)
                    continue
                }
                delay(CAPTURE_INTERVAL_MS)
                continue
            }
            lastFrameStamp = spectrumFrame.timestampNanos
            idleSinceNanos = 0L
            val buffer = spectrumFrame.fft
            val samplingRateHz = spectrumFrame.samplingRateHz
            val now = System.nanoTime()
            val seconds = if (lastCaptureNanos == 0L) {
                1f / 60f
            } else {
                ((now - lastCaptureNanos) / 1_000_000_000f).coerceIn(0.001f, 0.2f)
            }
            lastCaptureNanos = now
            // 切歌：立刻清零，下一帧就是新歌的形状，不让上一首拖尾。
            if (trackKeyState != lastTrackKey) {
                lastTrackKey = trackKeyState
                levelBuffer.clear()
                centeredTargets.fill(0f)
                centered.reset()
            }
            if (rawsStyleState) {
                mapFftToLogBars(buffer, levelBuffer.values, barCount = RAWS_BAR_COUNT, seconds = seconds)
                levelBuffer.count = RAWS_BAR_COUNT
            } else {
                centeredSpectrumTargets(buffer, samplingRateHz, centeredTargets)
            }
            // 字节已经读进上面各自的缓冲了，这帧可以释放，
            // 生产者下一帧就能复用这个数组（不再每帧新建 1KB）。
            spectrumFrame.release()
            if (rawsStyleState) {
                // 镜像频谱的画面由采集帧驱动：数据到一帧就重绘一帧。
                com.ella.music.ui.UiPerfMonitor.sampler.onVisualizerFrame()
                frame++
            }
            delay(CAPTURE_INTERVAL_MS)
        }
    }

    LaunchedEffect(style, surfaceActive, isPlaying, centered) {
        if (!rawsStyle && surfaceActive && isPlaying) {
            var lastAdvanceNanos = 0L
            while (isActive) {
                withFrameNanos { now ->
                    // 频谱按 30fps 推进：数据源本身就是 20ms 一帧，
                    // 逐 vsync 推进只是白烧车机 CPU，视觉上看不出差别。
                    if (lastAdvanceNanos == 0L) {
                        lastAdvanceNanos = now
                    } else if (now - lastAdvanceNanos >= 33_000_000L) {
                        centered.advance(centeredTargets, (now - lastAdvanceNanos) / 1_000_000_000f)
                        lastAdvanceNanos = now
                        com.ella.music.ui.UiPerfMonitor.sampler.onVisualizerFrame()
                        frame++
                    }
                }
            }
        } else {
            centered.reset()
        }
    }

    LaunchedEffect(style) {
        levelBuffer.clear()
        centeredTargets.fill(0f)
        centered.reset()
    }

    // Every style shares the flow curve's default height (25% of the player surface), scaled
    // by the user's visualizer-height percentage. Styles draw relative to this box.
    val visualizerModifier = modifier.fillMaxWidth().fillMaxHeight(audioVisualizerHeightFraction(heightPercent))
    Canvas(modifier = visualizerModifier.rainbowVisualizer(rainbow)
        .onSizeChanged { viewport = it }.graphicsLayer {
        alpha = (if (isPlaying) 1f else 0.42f) * opacity.coerceIn(0f, 1f)
    }
    ) {
        if (rawsStyle) {
            @Suppress("UNUSED_VARIABLE") val frameDependency = frame
            val barBrush = rawsBarBrush ?: return@Canvas
            drawRawSSpectrum(levelBuffer.values, barBrush, accent, blurRadius)
        } else {
            @Suppress("UNUSED_VARIABLE") val frameDependency = frame
            drawBetterLyricsSpectrumCurve(centered.levels, curveBrush, curvePath, accent, haloStrokes)
        }
    }
}

/** 采集节拍：与频谱发布节奏（约 50 帧/秒）匹配，取帧比发布快才不会漏帧。 */
private const val CAPTURE_INTERVAL_MS = 16L

/** RawS Music-inspired mirrored FFT columns, adapted to Halcyon's Media3 visualizer stream. */
private fun DrawScope.drawRawSSpectrum(
    levels: FloatArray,
    barBrush: Brush,
    accent: Color,
    blurDp: Int = 0
) {
    if (levels.size < 2 || size.width <= 0f || size.height <= 0f) return
    val slotWidth = size.width / levels.size
    val barWidth = (slotWidth * 0.38f).coerceAtLeast(0.75f * density)
    val axisY = size.height * 0.55f
    val maximumHalfHeight = size.height * 0.43f
    val minimumHalfHeight = 1.1f * density
    val radius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

    // One brush for all bars (built once per viewport, not per frame):
    // building it per frame allocated a gradient every frame.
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
    haloStrokes: Array<Stroke>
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
    softStrokeHalo(curve, curveColor, haloStrokes)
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
 *
 * 起落常数按秒换算，与帧率无关：镜像频谱从 15fps 提到约 50fps 后，
 * 观感仍然是「快起慢落」，不会因为取帧变快而变得生硬。
 */
internal fun mapFftToLogBars(
    fft: ByteArray,
    out: FloatArray,
    barCount: Int,
    seconds: Float
) {
    val binCount = fft.size / 2
    if (binCount <= 2) {
        for (index in out.indices) out[index] = 0.06f
        return
    }
    // 快起慢落：上升约 60ms 到 63%，回落约 160ms 到 63%。
    val rise = 1f - exp(-seconds * 35f)
    val fall = 1f - exp(-seconds * 6f)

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
            old + (shaped - old) * rise
        } else {
            old + (shaped - old) * fall
        }
    }
}
