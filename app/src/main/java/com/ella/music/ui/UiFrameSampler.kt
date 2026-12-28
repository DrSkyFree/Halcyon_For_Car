package com.ella.music.ui

import android.view.Choreographer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.ella.music.data.AppLogStore
import com.ella.music.player.PlaybackDiagnostics
import java.io.File

/** 一次采样窗口内的界面帧统计。 */
internal data class UiFrameSample(
    val windowMs: Long,
    val frames: Int,
    val jankFrames: Int,
    val longestFrameMs: Float,
    val heapUsedMb: Float,
    val visualizerFps: Float,
    val cpuPercent: Float,
    /** 采样时所处的界面场景（主界面 / 播放页），用于定位是哪一页慢。 */
    val scene: String = ""
) {
    val fps: Float
        get() = if (windowMs <= 0L) 0f else frames * 1000f / windowMs
}

/**
 * 全局采样器：根界面的帧探针与可视化各自往这里写，导出诊断信息时一起呈现。
 */
internal object UiPerfMonitor {
    val sampler = UiFrameSampler()
}

/**
 * 主线程帧率采样器。
 *
 * 车机只有 8 核且 APP 堆很小，滑动掉帧与主线程长任务是「卡顿 / 不跟手」的主要来源。
 * 这里按 5 秒窗口统计帧数、掉帧数、最长帧与堆占用；只有越阈值时才记 WARNING，不刷屏。
 */
internal class UiFrameSampler {
    private var frames = 0
    private var jankFrames = 0
    private var longestFrameMs = 0f
    private var lastFrameNanos = 0L
    private var windowStartNanos = -1L
    private var visualizerFrames = 0

    /** Choreographer 帧回调：每渲染一帧记一次。 */
    fun onFrame(frameTimeNanos: Long) {
        if (windowStartNanos < 0L) {
            windowStartNanos = frameTimeNanos
            lastFrameNanos = frameTimeNanos
            return
        }
        frames += 1
        val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000f
        if (deltaMs > longestFrameMs) longestFrameMs = deltaMs
        if (deltaMs > JANK_FRAME_MS) jankFrames += 1
        lastFrameNanos = frameTimeNanos
    }

    /** 可视化自己的渲染帧数，单独统计以便区分「可视化慢」与「界面慢」。 */
    /**
     * 当前界面场景标签。
     *
     * 车机没有 ADB，诊断包是唯一证据：把每个 5 秒窗口打上场景标签，
     * 导出时才能直接看出「主界面慢」还是「播放页慢」。
     */
    @Volatile
    var currentScene: String = "主界面"

    fun onVisualizerFrame() {
        visualizerFrames += 1
    }

    /**
     * 当前预期的可视化帧率；0 表示「不期待有可视化帧」。
     *
     * 没有这个标志时，visFps 为 0 只是因为可视化没开（或页面不可见），
     * 不能当成异常告警，否则会满屏打印。
     *
     * 用「预期帧率」而不是布尔量，是因为不同样式的刷新频率本来就不一样：
     * 逐帧驱动的样式应当接近屏幕刷新率，而 RawS 频谱样式按设计只跑约 20fps。
     */
    @Volatile
    var visualizerExpectedFps: Float = 0f

    private val recent = ArrayDeque<UiFrameSample>()

    /** 取走并重置当前窗口的统计。 */
    fun takeSample(): UiFrameSample {
        val now = System.nanoTime()
        val windowMs = if (windowStartNanos < 0L) 0L else (now - windowStartNanos) / 1_000_000L
        val runtime = Runtime.getRuntime()
        val heapUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / 1024f / 1024f
        val sample = UiFrameSample(
            windowMs = windowMs,
            frames = frames,
            jankFrames = jankFrames,
            longestFrameMs = longestFrameMs,
            heapUsedMb = heapUsedMb,
            visualizerFps = if (windowMs <= 0L) 0f else visualizerFrames * 1000f / windowMs,
            cpuPercent = readProcessCpuPercent(),
            scene = currentScene
        )
        frames = 0
        jankFrames = 0
        longestFrameMs = 0f
        lastFrameNanos = 0L
        windowStartNanos = -1L
        visualizerFrames = 0
        synchronized(recent) {
            recent.addLast(sample)
            while (recent.size > MAX_RECENT_SAMPLES) recent.removeFirst()
        }
        return sample
    }

    /** 最近的帧统计文本，供诊断信息导出。 */
    fun exportText(): String {
        val samples = synchronized(recent) { recent.toList() }
        if (samples.isEmpty()) return "（尚未采样到界面帧数据）"
        return samples.joinToString("\n") { sample ->
            "fps=" + fmt(sample.fps) +
                " jank=" + sample.jankFrames +
                " longest=" + fmt(sample.longestFrameMs) + "ms" +
                " visFps=" + fmt(sample.visualizerFps) +
                " heap=" + fmt(sample.heapUsedMb) + "MB" +
                " cpu=" + fmt(sample.cpuPercent) + "%" +
                " scene=" + sample.scene
        }
    }

    /**
     * 目标核对摘要：把最近窗口的实测值与本轮优化目标逐项对照。
     *
     * 只有「fps=xx jank=xx」这样的原始窗口很难判断优化有没有生效，
     * 这里直接给出逐项结论，并按页面拆开最差窗口，定位到底哪一页慢。
     */
    fun exportSummary(): String {
        val samples = synchronized(recent) { recent.toList() }.filter { it.windowMs > 0L }
        if (samples.isEmpty()) return "（尚未采样到界面帧数据，无法核对目标）"
        val byScene = samples.groupBy { it.scene.ifBlank { "未知" } }
        val fpsAvg = samples.map { it.fps }.average().toFloat()
        val fpsMin = samples.minOf { it.fps }
        val jankAvg = samples.map { it.jankFrames.toFloat() }.average().toFloat()
        val jankMax = samples.maxOf { it.jankFrames }
        val cpuAvg = samples.map { it.cpuPercent }.average().toFloat()
        val cpuMax = samples.maxOf { it.cpuPercent }
        val heapAvg = samples.map { it.heapUsedMb }.average().toFloat()
        val heapMax = samples.maxOf { it.heapUsedMb }
        val longestMax = samples.maxOf { it.longestFrameMs }
        return buildString {
            appendLine(
                "目标: fps>=" + fmt(TARGET_FPS) +
                    " | jank<=" + fmt(TARGET_JANK) + "/5s" +
                    " | cpu<=" + fmt(TARGET_CPU) + "%" +
                    " | heap<=" + fmt(TARGET_HEAP) + "MB" +
                    " | 最长帧<" + fmt(TARGET_LONGEST_FRAME_MS) + "ms"
            )
            appendLine(
                "窗口数=" + samples.size + "（" +
                    byScene.entries.joinToString(" / ") { e -> e.key + " " + e.value.size } + "）"
            )
            appendLine("fps    均值 " + fmt(fpsAvg) + "  最低 " + fmt(fpsMin) + "  -> " + verdict(fpsMin >= TARGET_FPS))
            appendLine("jank   均值 " + fmt(jankAvg) + "  最高 " + fmt(jankMax.toFloat()) + "  -> " + verdict(jankMax <= TARGET_JANK))
            appendLine("cpu    均值 " + fmt(cpuAvg) + "%  峰值 " + fmt(cpuMax) + "%  -> " + verdict(cpuMax <= TARGET_CPU))
            appendLine("heap   均值 " + fmt(heapAvg) + "MB 峰值 " + fmt(heapMax) + "MB  -> " + verdict(heapMax <= TARGET_HEAP))
            appendLine("最长帧 " + fmt(longestMax) + "ms  -> " + verdict(longestMax < TARGET_LONGEST_FRAME_MS))
            for ((scene, list) in byScene) {
                appendLine(
                    "  [" + scene + "] fps 最低 " + fmt(list.minOf { it.fps }) +
                        " / jank 最高 " + fmt(list.maxOf { it.jankFrames }.toFloat()) +
                        " / cpu 峰值 " + fmt(list.maxOf { it.cpuPercent }) + "%" +
                        " / 最长帧 " + fmt(list.maxOf { it.longestFrameMs }) + "ms" +
                        " / 堆峰值 " + fmt(list.maxOf { it.heapUsedMb }) + "MB"
                )
            }
        }.trimEnd()
    }

    private fun verdict(ok: Boolean): String = if (ok) "达标" else "未达标"


    private fun fmt(value: Float): String =
        String.format(java.util.Locale.US, "%.1f", value)

    companion object {
        /** 超过 16.7ms 的两倍即视为掉帧。 */
        const val JANK_FRAME_MS = 25f
        /** 本轮性能优化的核对目标（导出诊断包时逐项对照）。 */
        const val TARGET_FPS = 45f
        const val TARGET_JANK = 20f
        const val TARGET_CPU = 120f
        const val TARGET_HEAP = 60f
        const val TARGET_LONGEST_FRAME_MS = 600f

        /** 帧率低于这个值才值得提醒。 */
        const val LOW_FPS = 40f

        /** 堆占用超过这个值提醒（车机堆很小）。 */
        const val HIGH_HEAP_MB = 40f

        /**
         * 可视化帧率低于这个值就提醒。
         *
         * 可视化是主视觉，它的帧率低于界面帧率时画面会明显滞后；
         * 车机实测 visFps±30 → 可视化比界面慢半拍。
         */
        const val LOW_VIS_FPS = 45f

        /** 导出时保留的最近样本数。 */
        const val MAX_RECENT_SAMPLES = 12
    }
}

/** 读取本进程在一段时间内的 CPU 占用（百分比，依赖 /proc）。 */
internal fun readProcessCpuPercent(): Float {
    val self = readProcStat("/proc/self/stat") ?: return 0f
    val total = readProcStat("/proc/stat") ?: return 0f
    val selfTicks = self.processTicks
    val totalTicks = total.totalTicks
    if (selfTicks <= 0L || totalTicks <= 0L) return 0f
    val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    val used = (selfTicks - lastSelfTicks).coerceAtLeast(0L)
    val totalDelta = (totalTicks - lastTotalTicks).coerceAtLeast(1L)
    lastSelfTicks = selfTicks
    lastTotalTicks = totalTicks
    return (used * 100f / totalDelta * cores).coerceIn(0f, 400f)
}

private var lastSelfTicks = 0L
private var lastTotalTicks = 0L

private class ProcStat(val processTicks: Long, val totalTicks: Long)

private fun readProcStat(path: String): ProcStat? {
    val text = runCatching { File(path).readText() }.getOrNull() ?: return null
    if (path == "/proc/stat") {
        // 第一行是整机汇总：cpu user nice system idle ...（只取这一行，别把每核的行也算进去）
        val firstLine = text.lineSequence().firstOrNull { it.startsWith("cpu ") } ?: return null
        val ticks = firstLine.trim().split(" ".toRegex()).drop(1).sumOf { it.toLongOrNull() ?: 0L }
        return ProcStat(0L, ticks)
    }
    val open = text.indexOf('(')
    val close = text.lastIndexOf(')')
    if (open < 0 || close <= open) return null
    val after = text.substring(close + 1).trim().split(Regex("\\s+"))
    // /proc/self/stat: utime(11) stime(12) 在 comm 之后；/proc/stat: cpu 汇总在第一行。
    val processTicks = if (path == "/proc/self/stat") {
        val utime = after.getOrNull(11)?.toLongOrNull() ?: 0L
        val stime = after.getOrNull(12)?.toLongOrNull() ?: 0L
        utime + stime
    } else {
        after.drop(1).sumOf { it.toLongOrNull() ?: 0L }
    }
    return ProcStat(processTicks, if (path == "/proc/self/stat") 0L else processTicks)
}

/**
 * 在根界面挂上帧采样：覆盖所有滑动与动画，5 秒一个窗口。
 *
 * 只有明显异常时才写日志，避免高频日志把车机的小堆冲垮。
 */
@Composable
internal fun UiFrameStatsProbe(context: android.content.Context) {
    val sampler = UiPerfMonitor.sampler
    DisposableEffect(sampler) {
        val choreographer = Choreographer.getInstance()
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                sampler.onFrame(frameTimeNanos)
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        val ticker = Thread {
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(SAMPLE_INTERVAL_MS)
                } catch (interrupted: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return@Thread
                }
                val sample = sampler.takeSample()
                if (sample.windowMs <= 0L) continue
                val expectedVisFps = sampler.visualizerExpectedFps
                val visualizerLagging = expectedVisFps > 0f &&
                    sample.visualizerFps < expectedVisFps
                if (sample.fps < UiFrameSampler.LOW_FPS ||
                    sample.heapUsedMb > UiFrameSampler.HIGH_HEAP_MB ||
                    sample.longestFrameMs > UiFrameSampler.JANK_FRAME_MS * 4f ||
                    visualizerLagging
                ) {
                    AppLogStore.warn(
                        context,
                        "UiPerf",
                        "fps=" + String.format(java.util.Locale.US, "%.1f", sample.fps) +
                            " jank=" + sample.jankFrames +
                            " longest=" + String.format(java.util.Locale.US, "%.0f", sample.longestFrameMs) + "ms" +
                            " visFps=" + String.format(java.util.Locale.US, "%.1f", sample.visualizerFps) +
                            " heap=" + String.format(java.util.Locale.US, "%.1f", sample.heapUsedMb) + "MB" +
                            " cpu=" + String.format(java.util.Locale.US, "%.1f", sample.cpuPercent) + "%"
                    )
                    PlaybackDiagnostics.record(
                        "UiPerf fps=" + sample.fps + " jank=" + sample.jankFrames +
                            " heap=" + sample.heapUsedMb + "MB"
                    )
                }
            }
        }
        ticker.isDaemon = true
        ticker.start()
        onDispose {
            ticker.interrupt()
            choreographer.removeFrameCallback(callback)
        }
    }
}

private const val SAMPLE_INTERVAL_MS = 5_000L
