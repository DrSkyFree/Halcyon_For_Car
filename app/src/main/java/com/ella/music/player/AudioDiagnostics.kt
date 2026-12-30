package com.ella.music.player

import java.util.ArrayDeque
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * 音频诊断的汇总口：把「链路 / 解码 / 采样 / 抖动 / 响度 / 输出」六类信息
 * 收成一处，导出诊断包时一节就能看全。
 *
 * 之前这些信息散在各处：链路与解码在播放快照里，响度完全没记，
 * 输出设备只在播放页 UI 上显示（导出包里查不到），抖动只有「低于 200ms 才报警」。
 * 结果是「两首歌音量不一样」「蓝牙声音断断续续」这类问题，
 * 光看诊断包永远定位不到。
 *
 * 车机只有 8 核且堆很小：这里只保留定长环形缓冲与几个标量，
 * 不做每帧分配，也不开后台线程。
 */
internal object AudioDiagnostics {

    /** 缓冲水位样本保留条数（一次巡检采一个）。 */
    private const val MAX_GAP_SAMPLES = 60

    /** 响度 / 增益快照保留条数。 */
    private const val MAX_GAIN_SAMPLES = 40

    private val lock = Any()

    // ===== 缓冲水位（抖动） =====

    private val gapSamplesMs = ArrayDeque<Long>()

    /** 累计欠载次数（缓冲水位低于阈值）。 */
    @Volatile
    private var underrunCount = 0

    /** 采样次数。 */
    @Volatile
    private var gapSampleCount = 0

    /** 峰值水位。 */
    @Volatile
    private var gapMaxMs = 0L

    /** 最低水位。 */
    @Volatile
    private var gapMinMs = Long.MAX_VALUE

    // ===== 响度 / 增益 =====

    private val gainSamples = ArrayDeque<String>()

    /** 最近一次的 ReplayGain 线性增益。 */
    @Volatile
    private var replayGainLinear = 1f

    /** 最近一次的主音量增益（0..1）。 */
    @Volatile
    private var volumeGain = 1f

    /** 输出峰值（0..1），用于判断是否被压爆。 */
    @Volatile
    private var outputPeak = 0f

    /** 输出 RMS（0..1），用于判断平均响度。 */
    @Volatile
    private var outputRms = 0f

    /** 削波计数：输出样本触顶的次数。 */
    @Volatile
    private var clippedSamples = 0L

    /** RMS 累计值与样本数：RMS 取会话内均值而不是最后一次测量。 */
    private var rmsSum = 0f
    private var rmsCount = 0

    /** EQ 主增益（dB）。 */
    @Volatile
    private var eqMasterGainDb = 0f

    /** 压缩器是否开启。 */
    @Volatile
    private var compressorEnabled = false

    // ===== 输出路由 =====

    /** 输出设备名（内置扬声器 / 蓝牙 / USB 等）。 */
    @Volatile
    private var outputDeviceName: String = ""

    /** 输出设备类型。 */
    @Volatile
    private var outputDeviceType: String = ""

    // ===== 采样 =====

    /** 采集一次缓冲水位样本。 */
    fun noteBufferGap(gapMs: Long, underrun: Boolean) {
        synchronized(lock) {
            gapSamplesMs.addLast(gapMs)
            while (gapSamplesMs.size > MAX_GAP_SAMPLES) gapSamplesMs.removeFirst()
        }
        gapSampleCount += 1
        if (gapMs > gapMaxMs) gapMaxMs = gapMs
        if (gapMs < gapMinMs) gapMinMs = gapMs
        if (underrun) underrunCount += 1
    }

    /**
     * 采集一次输出电平。
     *
     * 采样值由音频处理链给出，不在诊断对象里做任何计算，
     * 避免在音频线程上分摊额外开销。
     */
    fun noteOutputLevel(peak: Float, rms: Float, clipped: Long) {
        // 峰值取会话内最大值，RMS 取累计均值。
        // 音频缓冲喂满后管道会空，最后一次测量往往是 0；
        // 直接覆盖会让导出包永远显示「峰值 0.000」，看不出真实电平。
        if (peak > outputPeak) outputPeak = peak
        if (rms > 0f) {
            rmsSum += rms
            rmsCount += 1
            outputRms = rmsSum / rmsCount
        }
        clippedSamples += clipped
    }

    /** 记录一次 ReplayGain / 音量 / EQ 档位快照。 */
    fun noteGain(
        replayGain: Float,
        volumeGain: Float,
        eqMasterGainDb: Float,
        compressorEnabled: Boolean,
        label: String = ""
    ) {
        replayGainLinear = replayGain
        this.volumeGain = volumeGain
        this.eqMasterGainDb = eqMasterGainDb
        this.compressorEnabled = compressorEnabled
        synchronized(lock) {
            gainSamples.addLast(
                "gain " +
                    "rg=" + fmtDb(replayGain) + "dB" +
                    " vol=" + fmt(volumeGain) +
                    " eq=" + fmt(eqMasterGainDb) + "dB" +
                    " comp=" + (if (compressorEnabled) "on" else "off") +
                    (if (label.isNotBlank()) " [" + label + "]" else "")
            )
            while (gainSamples.size > MAX_GAIN_SAMPLES) gainSamples.removeFirst()
        }
    }

    /** 记录输出路由变化。 */
    fun noteOutputRoute(deviceName: String, deviceType: String) {
        outputDeviceName = deviceName
        outputDeviceType = deviceType
    }

    /** 清空统计（换歌或停止播放时调用）。 */
    fun reset() {
        synchronized(lock) {
            gapSamplesMs.clear()
            gainSamples.clear()
        }
        underrunCount = 0
        gapSampleCount = 0
        gapMaxMs = 0L
        gapMinMs = Long.MAX_VALUE
        outputPeak = 0f
        outputRms = 0f
        clippedSamples = 0L
        rmsSum = 0f
        rmsCount = 0
    }

    /**
     * 音频诊断一节的文本。
     *
     * 一节里回答六个问题：链路是什么、解码成什么、采样是多少、
     * 抖不抖、响度对不对、声音从哪出去。
     */
    fun exportText(): String = buildString {
        val info = PlaybackAudioOutputState.info.value
        appendLine("── 输出路由 ──")
        appendLine(
            "  后端=" + info.outputBackend +
                "  设备=" + outputDeviceName.ifBlank { "(未知)" } +
                "  类型=" + outputDeviceType.ifBlank { "(未知)" }
        )
        appendLine(
            "  源=" + info.sourceMimeType.ifBlank { "?" } +
                " " + info.sourceSampleRate + "Hz/" + info.sourceChannelCount + "ch" +
                "  输出=" + info.outputSampleRate + "Hz/" + info.outputChannelCount + "ch" +
                (if (info.isResampling) "  (重采样中)" else "")
        )
        appendLine()
        appendLine("── 响度与增益 ──")
        appendLine(
            "  ReplayGain=" + fmtDb(replayGainLinear) + "dB" +
                "  音量=" + fmt(volumeGain) +
                "  EQ主增益=" + fmt(eqMasterGainDb) + "dB" +
                "  压缩器=" + (if (compressorEnabled) "on" else "off")
        )
        appendLine(
            "  输出峰值=" + fmt(outputPeak) +
                "  RMS=" + fmt(outputRms) +
                "  削波样本=" + clippedSamples
        )
        val gains = synchronized(lock) { gainSamples.toList() }
        if (gains.isNotEmpty()) {
            appendLine("  增益快照最近 " + gains.size + " 条：")
            gains.takeLast(8).forEach { appendLine("    " + it) }
        }
        appendLine()
        appendLine("── 缓冲水位与抖动 ──")
        val gaps = synchronized(lock) { gapSamplesMs.toList() }
        if (gaps.isEmpty()) {
            appendLine("  （本次会话没有水位样本）")
        } else {
            val sorted = gaps.sorted()
            val p50 = sorted[sorted.size / 2]
            val p90 = sorted[(sorted.size * 9 / 10).coerceAtMost(sorted.size - 1)]
            appendLine(
                "  样本 " + gaps.size + " 条" +
                    "  中位 " + p50 + "ms" +
                    "  p90 " + p90 + "ms" +
                    "  最低 " + sorted.first() + "ms" +
                    "  最高 " + sorted.last() + "ms"
            )
            appendLine(
                "  欠载次数=" + underrunCount +
                    "（低于 " + AudioPipelineHealth.MIN_BUFFER_GAP_MS + "ms）" +
                    "  采样次数=" + gapSampleCount
            )
        }
    }.trimEnd()

    /** 当前生效的 ReplayGain 线性增益（供其它模块读取）。 */
    fun replayGainLinear(): Float = replayGainLinear

    /**
     * 统计一段 PCM 的峰值 / RMS / 削波数。
     *
     * 只在诊断采样时调用（低频），不在音频线程上常驻计算。
     */
    fun notePcmLevel(samples: FloatArray, frames: Int) {
        if (frames <= 0) return
        var peak = 0f
        var sumSquares = 0.0
        var clipped = 0L
        val limit = frames.coerceAtMost(samples.size)
        for (i in 0 until limit) {
            val v = samples[i]
            val abs = if (v < 0f) -v else v
            if (abs > peak) peak = abs
            if (abs >= 0.999f) clipped++
            sumSquares += (v.toDouble() * v.toDouble())
        }
        val rms = kotlin.math.sqrt(sumSquares / limit).toFloat()
        noteOutputLevel(peak.coerceIn(0f, 1f), rms.coerceIn(0f, 1f), clipped)
    }

    /** 线性增益转 dB（用于人眼判断差多少）。 */
    private fun fmtDb(linear: Float): String {
        if (linear <= 0.000001f || !linear.isFinite()) return "-inf"
        val db = 20.0 * log10(linear.toDouble())
        return String.format(java.util.Locale.US, "%.1f", db)
    }

    private fun fmt(value: Float): String =
        String.format(java.util.Locale.US, "%.3f", value)
}
