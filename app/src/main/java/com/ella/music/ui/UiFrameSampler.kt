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
        // 输入 / 跳转的计时要在最前面结算：窗口初始化那一帧也要算进去，
        // 否则「点下去到第一帧」的延迟会被漏掉。
        settlePendingInteractions(frameTimeNanos)
        if (windowStartNanos < 0L) {
            windowStartNanos = frameTimeNanos
            lastFrameNanos = frameTimeNanos
            return
        }
        frames += 1
        val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000f
        if (deltaMs > longestFrameMs) longestFrameMs = deltaMs
        if (deltaMs > JANK_FRAME_MS) jankFrames += 1
        // 长帧逐条留痕：导出时能看到卡顿发生在哪一刻、哪个页面。
        if (deltaMs > LONG_FRAME_MS) {
            synchronized(longFrameEvents) {
                longFrameEvents.addLast(fmt(deltaMs) + "ms @ " + currentScene)
                while (longFrameEvents.size > MAX_INTERACTION_SAMPLES) longFrameEvents.removeFirst()
            }
        }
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

    // ===== 交互响应 / 跳转首帧 / 长帧归因 =====

    /** 记录一次输入的时刻：下一个帧回调会算出「输入 → 出帧」的延迟。 */
    private var pendingInputAtNanos = 0L
    private var pendingInputLabel = ""

    /** 记录一次跳转的时刻：下一个帧回调会算出「跳转 → 首帧」的耗时。 */
    private var pendingNavAtNanos = 0L
    private var pendingNavLabel = ""

    /** 最近的输入响应事件（形如「点击 -> 32ms」）。 */
    private val inputEvents = ArrayDeque<String>()

    /** 最近的输入响应延迟（毫秒），用于算中位与 p90。 */
    private val inputLatenciesMs = ArrayDeque<Long>()

    /** 最近的跳转首帧耗时（形如「打开播放页 -> 118ms」）。 */
    private val navFirstFrames = ArrayDeque<String>()

    /** 最近的长帧事件（>100ms），带页面场景，用来定位卡顿发生在哪一刻。 */
    private val longFrameEvents = ArrayDeque<String>()

    /** 结算挂起的输入 / 跳转计时：把「输入 → 出帧」「跳转 → 首帧」记下来。 */
    private fun settlePendingInteractions(frameTimeNanos: Long) {
        if (pendingInputAtNanos != 0L) {
            val latency = ((frameTimeNanos - pendingInputAtNanos) / 1_000_000L).coerceAtLeast(0L)
            synchronized(inputEvents) {
                inputEvents.addLast(pendingInputLabel + " -> " + latency + "ms")
                while (inputEvents.size > MAX_INTERACTION_SAMPLES) inputEvents.removeFirst()
            }
            synchronized(inputLatenciesMs) {
                inputLatenciesMs.addLast(latency)
                while (inputLatenciesMs.size > MAX_INTERACTION_SAMPLES) inputLatenciesMs.removeFirst()
            }
            pendingInputAtNanos = 0L
        }
        if (pendingNavAtNanos != 0L) {
            val cost = ((frameTimeNanos - pendingNavAtNanos) / 1_000_000L).coerceAtLeast(0L)
            synchronized(navFirstFrames) {
                navFirstFrames.addLast(pendingNavLabel + " -> " + cost + "ms")
                while (navFirstFrames.size > MAX_INTERACTION_SAMPLES) navFirstFrames.removeFirst()
            }
            pendingNavAtNanos = 0L
        }
    }

    /**
     * 记一次输入（按下瞬间）。
     *
     * 这是「响应度 / 跟手」最直接的度量：用户点下去到画面动起来之间隔了多久。
     * 与日志抓取开关无关，始终采集。
     */
    fun noteInput(label: String) {
        // 多个输入挤在���帧之前时取最早的那次：它对应最坏的一次响应。
        if (pendingInputAtNanos == 0L) {
            pendingInputAtNanos = System.nanoTime()
            pendingInputLabel = label
        }
    }

    /** 记一次跳转（页面/浮层切换的瞬间）：下一个帧回调算出首帧耗时。 */
    fun noteNavigation(label: String) {
        pendingNavAtNanos = System.nanoTime()
        pendingNavLabel = label
    }

    /**
     * 交互与跳转响应的诊断文本。
     *
     * 一次回答三个问题：点下去多久有反应、跳转多久出首帧、卡顿发生在哪一刻哪一页。
     */
    fun exportInteractions(): String {
        val events = synchronized(inputEvents) { inputEvents.toList() }
        val latencies = synchronized(inputLatenciesMs) { inputLatenciesMs.toList() }
        val navs = synchronized(navFirstFrames) { navFirstFrames.toList() }
        val longs = synchronized(longFrameEvents) { longFrameEvents.toList() }
        return buildString {
            if (latencies.isEmpty()) {
                appendLine("输入响应延迟：暂无样本")
            } else {
                val sorted = latencies.sorted()
                val p50 = sorted[sorted.size / 2]
                val p90 = sorted[(sorted.size * 9 / 10).coerceAtMost(sorted.size - 1)]
                appendLine(
                    "输入响应延迟（输入→出帧）：样本 " + sorted.size + " 条  中位 " + p50 +
                        "ms  p90 " + p90 + "ms  最大 " + sorted.last() + "ms"
                )
                events.takeLast(12).forEach { appendLine("    " + it) }
            }
            if (navs.isEmpty()) {
                appendLine("跳转首帧耗时：暂无样本")
            } else {
                appendLine("跳转首帧耗时（最近 " + navs.size + " 次）：")
                navs.takeLast(12).forEach { appendLine("    " + it) }
            }
            if (longs.isEmpty()) {
                appendLine("长帧（>100ms）：本次会话没有")
            } else {
                appendLine("长帧（>100ms）最近 " + longs.size + " 次：")
                longs.takeLast(12).forEach { appendLine("    " + it) }
            }
        }.trimEnd()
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
     * 目标核对摘要：把实测值与本轮优化目标逐项对照。
     *
     * 只有「fps=xx jank=xx」这样的原始窗口很难判断优化有没有生效，
     * 这里直接给出逐项结论，并按页面拆开最差窗口，定位到底哪一页慢。
     *
     * 摘要同时给出「全程」与「最近 12 窗」两套口径：
     * 只看最近 12 个窗口会把会话前段最差的那段（点歌 + 连续切歌）直接丢掉，
     * 导出的均值因此长期偏乐观，判断优化是否生效会被带偏。
     */
    fun exportSummary(): String {
        val all = synchronized(recent) { recent.toList() }.filter { it.windowMs > 0L }
        if (all.isEmpty()) return "（尚未采样到界面帧数据，无法核对目标）"
        val recentTail = all.takeLast(RECENT_TAIL_SAMPLES)
        return buildString {
            appendLine(
                "目标: fps>=" + fmt(TARGET_FPS) +
                    " | jank<=" + fmt(TARGET_JANK) + "/5s" +
                    " | cpu<=" + fmt(TARGET_CPU) + "%" +
                    " | heap<=" + fmt(TARGET_HEAP) + "MB" +
                    " | 最长帧<" + fmt(TARGET_LONGEST_FRAME_MS) + "ms"
            )
            appendLine(
                "窗口数=" + all.size + "（" +
                    all.groupBy { it.scene.ifBlank { "未知" } }
                        .entries.joinToString(" / ") { e -> e.key + " " + e.value.size } + "）"
            )
            appendLine()
            appendLine("── 全程口径（本次会话全部 " + all.size + " 个窗口）──")
            appendBlock(all)
            if (recentTail.size < all.size) {
                appendLine()
                appendLine("── 最近 " + recentTail.size + " 窗（仅供与上一轮口径对比）──")
                appendBlock(recentTail)
                appendLine()
                appendLine("注：两套口径差异大 = 会话前段出过明显更差的情况，请以上面「全程口径」为准。")
            }
        }.trimEnd()
    }

    /** 一组窗口的逐项指标与页面拆分。 */
    private fun StringBuilder.appendBlock(samples: List<UiFrameSample>) {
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

        /** 交互类样本保留条数（输入响应 / 跳转首帧 / 长帧各一份）。 */
        const val MAX_INTERACTION_SAMPLES = 40

        /** 超过这个毫秒数的帧算长帧，逐条记录用于归因。 */
        const val LONG_FRAME_MS = 100f

        /**
         * 导出时保留的最近样本数。
         *
         * 12 太少了：会话前段最差的那段（点歌 + 连续切歌）会被直接丢掉，
         * 摘要只反映「最近状态」，看起来永远比实际好。40 个窗口 = 200 秒。
         */
        const val MAX_RECENT_SAMPLES = 40

        /** 摘要里「最近 N 窗」对比口径的窗口数（与上一轮口径保持一致）。 */
        const val RECENT_TAIL_SAMPLES = 12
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
