package com.ella.music.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One spectrum frame computed from the decoded PCM.
 *
 * [fft] keeps the byte layout of [android.media.audiofx.Visualizer.getFft]: interleaved
 * signed (real, imaginary) byte pairs, one pair per bin, scaled so that a full-scale sine
 * reaches 127. Every visualizer style therefore keeps its tuned band mapping.
 */
internal class VisualizerSpectrumFrame(
    val fft: ByteArray,
    val samplingRateHz: Int,
    val peak: Float,
    val timestampNanos: Long,
    private val onReleased: ((ByteArray) -> Unit)? = null
) {
    private val released = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * 释放这帧的字节数组。
     *
     * 消费方把字节读进自己的缓冲后就可以调用它，
     * 然后生产者并不会再动这个数组。重复调用是安全的。
     */
    fun release() {
        if (released.compareAndSet(false, true)) {
            onReleased?.invoke(fft)
        }
    }
}

/**
 * Publishes the newest spectrum frame for the player UI.
 *
 * The frames come from the decoded PCM, that is before the system volume, the mute state
 * and the equalizer output level are applied. The visualizer therefore keeps animating
 * while the car is muted or the music volume sits at zero, and it no longer needs the
 * microphone permission that the platform Visualizer demanded.
 */
/**
 * 频谱发布节奏闸门。
 *
 * 消费端按 16ms 取帧，发布必须比取帧慢：被跳过的帧不会归还字节池，
 * 1KB 数组就会退化成每帧新建。窗长变短（1024→512 点）后由这里统一控速。
 */
internal object SpectrumPublishGate {
    /** 发布间隔（约 50 帧/秒）。 */
    const val INTERVAL_MS = 20L

    /** 距上次发布还要等多少毫秒：0 表示可以立刻发布。 */
    fun millisUntilAllowed(lastPublishNanos: Long, nowNanos: Long): Long {
        if (lastPublishNanos == 0L) return 0L
        val elapsedMs = (nowNanos - lastPublishNanos) / 1_000_000L
        return (INTERVAL_MS - elapsedMs).coerceAtLeast(0L)
    }
}

internal object VisualizerSpectrumBus {
    @Volatile
    private var frame: VisualizerSpectrumFrame? = null

    /**
     * 是否有界面正在使用频谱。可视化关闭或播放页不可见时置 false，音频线程就完全不必
     * 采样、后台线程也不必算 FFT，车机切到其它应用时不会跟这个功能抢 CPU。
     */
    @Volatile
    var consumerActive: Boolean = false

    fun publish(frame: VisualizerSpectrumFrame) {
        this.frame = frame
    }

    fun latest(): VisualizerSpectrumFrame? = frame

    fun clear() {
        frame = null
    }
}

/**
 * In-place radix-2 Cooley-Tukey FFT. The size must be a power of two.
 *
 * The magnitudes are normalized so that a full-scale sine wave produces 1.0 in its bin,
 * which lets the visualizer use one scale on every device instead of the platform
 * Visualizer's device-dependent normalization.
 */
internal class PcmFft(private val size: Int) {
    private val cosTable = FloatArray(size / 2)
    private val sinTable = FloatArray(size / 2)
    private val reversed = IntArray(size)
    private val real = FloatArray(size)
    private val imaginary = FloatArray(size)

    init {
        require(size > 1 && size and (size - 1) == 0) { "FFT size must be a power of two" }
        for (i in 0 until size / 2) {
            val angle = -2.0 * PI * i / size
            cosTable[i] = cos(angle).toFloat()
            sinTable[i] = sin(angle).toFloat()
        }
        var bits = 0
        while (1 shl bits < size) bits++
        for (i in 0 until size) {
            var value = i
            var reversedValue = 0
            for (bit in 0 until bits) {
                reversedValue = (reversedValue shl 1) or (value and 1)
                value = value shr 1
            }
            reversed[i] = reversedValue
        }
    }

    /**
     * Transforms [samples] (already windowed) and writes the normalized magnitude of every
     * bin into [out]. Only the first `size / 2` bins are meaningful for a real signal.
     */
    fun magnitudes(samples: FloatArray, out: FloatArray) {
        for (i in 0 until size) {
            val target = reversed[i]
            real[target] = samples[i]
            imaginary[target] = 0f
        }
        var width = 2
        while (width <= size) {
            val half = width / 2
            val step = size / width
            var base = 0
            while (base < size) {
                var k = 0
                for (j in base until base + half) {
                    val upper = j + half
                    val tre = real[upper] * cosTable[k] - imaginary[upper] * sinTable[k]
                    val tim = real[upper] * sinTable[k] + imaginary[upper] * cosTable[k]
                    real[upper] = real[j] - tre
                    imaginary[upper] = imaginary[j] - tim
                    real[j] += tre
                    imaginary[j] += tim
                    k += step
                }
                base += width
            }
            width *= 2
        }
        // A Hann window halves the coherent gain, so a full-scale sine peaks at size / 4.
        val scale = 4f / size
        val binCount = minOf(out.size, size / 2)
        for (bin in 0 until binCount) {
            val re = real[bin]
            val im = imaginary[bin]
            out[bin] = sqrt(re * re + im * im) * scale
        }
    }
}

/**
 * Taps the decoded PCM on the primary audio pipeline and publishes its spectrum.
 *
 * The audio thread only writes mono samples into a pre-allocated ring buffer: it never
 * allocates and never runs the FFT. The transform runs on a dedicated worker thread, so
 * a GC pause triggered by the UI can no longer stall the audio output.
 */
@UnstableApi
internal class VisualizerSpectrumAudioProcessor : BaseAudioProcessor() {
    private val fftSize = FFT_SIZE

    /** FFT 窗长（样本数）：测试与诊断用它对齐频谱分箱。 */
    internal val fftWindowSize: Int get() = fftSize
    private val fft = PcmFft(fftSize)
    private val window = FloatArray(fftSize) { index ->
        (0.5 * (1.0 - cos(2.0 * PI * index / (fftSize - 1)))).toFloat()
    }
    private val frameSamples = FloatArray(fftSize)
    private val magnitudes = FloatArray(fftSize / 2)
    // Ring buffer shared with the audio thread. Only the write cursor is written there.
    private val ring = FloatArray(RING_SIZE)
    @Volatile
    private var writeCursor = 0
    @Volatile
    private var sampleRateHz = 44100
    @Volatile
    private var channelCount = 2
    @Volatile
    private var encoding: Int = C.ENCODING_INVALID
    @Volatile
    private var workerRunning = false
    private var workerThread: Thread? = null
    private val workerLock = Object()

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding in SUPPORTED_ENCODINGS) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Audio thread: read samples with absolute gets (no buffer copies) and push them
        // into the ring. Nothing here allocates, so the audio thread stays allocation free.
        val position = inputBuffer.position()
        val limit = inputBuffer.limit()
        val channels = channelCount.coerceAtLeast(1)
        // 没有界面在看频谱时（可视化关闭或播放页不可见）连采样都不做，只做透传。
        val sampling = VisualizerSpectrumBus.consumerActive
        if (sampling) when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = channels * 2
                var index = position
                while (index + frameBytes <= limit) {
                    var mono = 0f
                    for (channel in 0 until channels) {
                        val offset = index + channel * 2
                        val low = inputBuffer.get(offset).toInt() and 0xff
                        val high = inputBuffer.get(offset + 1).toInt()
                        mono += ((high shl 8) or low) / 32768f
                    }
                    pushMono(mono / channels)
                    index += frameBytes
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = channels * 4
                var index = position
                while (index + frameBytes <= limit) {
                    var mono = 0f
                    for (channel in 0 until channels) {
                        val offset = index + channel * 4
                        val bits = (inputBuffer.get(offset).toInt() and 0xff) or
                            ((inputBuffer.get(offset + 1).toInt() and 0xff) shl 8) or
                            ((inputBuffer.get(offset + 2).toInt() and 0xff) shl 16) or
                            ((inputBuffer.get(offset + 3).toInt() and 0xff) shl 24)
                        mono += Float.fromBits(bits).coerceIn(-1f, 1f)
                    }
                    pushMono(mono / channels)
                    index += frameBytes
                }
            }
            C.ENCODING_PCM_24BIT -> {
                val frameBytes = channels * 3
                var index = position
                while (index + frameBytes <= limit) {
                    var mono = 0f
                    for (channel in 0 until channels) {
                        val offset = index + channel * 3
                        val raw = (inputBuffer.get(offset).toInt() and 0xff) or
                            ((inputBuffer.get(offset + 1).toInt() and 0xff) shl 8) or
                            ((inputBuffer.get(offset + 2).toInt() and 0xff) shl 16)
                        mono += raw / 8_388_608f
                    }
                    pushMono(mono / channels)
                    index += frameBytes
                }
            }
            C.ENCODING_PCM_32BIT -> {
                val frameBytes = channels * 4
                var index = position
                while (index + frameBytes <= limit) {
                    var mono = 0f
                    for (channel in 0 until channels) {
                        val offset = index + channel * 4
                        val bits = (inputBuffer.get(offset).toInt() and 0xff) or
                            ((inputBuffer.get(offset + 1).toInt() and 0xff) shl 8) or
                            ((inputBuffer.get(offset + 2).toInt() and 0xff) shl 16) or
                            ((inputBuffer.get(offset + 3).toInt() and 0xff) shl 24)
                        mono += bits.toDouble().toFloat() / 2_147_483_648f
                    }
                    pushMono(mono / channels)
                    index += frameBytes
                }
            }
        }
        // Pass the payload through untouched.
        val byteCount = inputBuffer.remaining()
        val output = replaceOutputBuffer(byteCount)
        if (output === inputBuffer) {
            if (aliasCopyBuffer.size < byteCount) {
                aliasCopyBuffer = ByteArray(byteCount)
            }
            inputBuffer.get(aliasCopyBuffer, 0, byteCount)
            output.put(aliasCopyBuffer, 0, byteCount)
        } else {
            output.put(inputBuffer)
        }
        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onFlush() {
        encoding = inputAudioFormat.encoding
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        sampleRateHz = inputAudioFormat.sampleRate
        resetSpectrum()
        startWorker()
    }

    override fun onReset() {
        encoding = C.ENCODING_INVALID
        aliasCopyBuffer = ByteArray(0)
        stopWorker()
        resetSpectrum()
    }

    private var aliasCopyBuffer = ByteArray(0)

    private fun resetSpectrum() {
        writeCursor = 0
        peakEnvelope = 0f
        lastPublishNanos = 0L
        ring.fill(0f)
        VisualizerSpectrumBus.clear()
    }

    /** Audio thread: one store into the ring, no allocation, no locks. */
    private fun pushMono(sample: Float) {
        val cursor = writeCursor
        ring[cursor] = sample
        writeCursor = if (cursor + 1 == RING_SIZE) 0 else cursor + 1
    }

    private fun startWorker() {
        if (workerRunning) return
        workerRunning = true
        val thread = Thread({ runSpectrumWorker() }, "visualizer-spectrum")
        thread.isDaemon = true
        thread.priority = Thread.NORM_PRIORITY - 1
        workerThread = thread
        thread.start()
    }

    private fun stopWorker() {
        workerRunning = false
        synchronized(workerLock) { workerLock.notifyAll() }
        workerThread = null
    }

    private fun runSpectrumWorker() {
        var consumed = 0
        var lastCursor = -1
        while (workerRunning) {
            val cursor = writeCursor
            // 没有界面在看频谱就不算 FFT：把已写入的样本丢掉，线程长睡。
            if (!VisualizerSpectrumBus.consumerActive) {
                consumed = cursor
                synchronized(workerLock) {
                    if (workerRunning) {
                        try {
                            workerLock.wait(IDLE_WAIT_MS)
                        } catch (interrupted: InterruptedException) {
                            Thread.currentThread().interrupt()
                            break
                        }
                    }
                }
                continue
            }
            val available = (cursor - consumed + RING_SIZE) % RING_SIZE
            // 发布节奏独立于窗长：512 点一窗只要约 11ms，若按窗长发布，消费端
            // （16ms 一取）会漏帧；漏掉的帧不会归还字节池，1KB 数组就退化成每帧新建。
            val publishRemainMs = millisUntilPublishAllowed()
            if (available < fftSize || publishRemainMs > 0) {
                synchronized(workerLock) {
                    if (workerRunning) {
                        try {
                            // 关键：等「刚好够一窗」的时间，而不是固定 60ms。
                            // 固定 60ms 会把频谱帧率锁在 16fps 左右（窗口本身只要 ~11ms），
                            // 画面看起来就总是慢半拍。
                            // 音频没有再进来（暂停、转曲）时不要频繁唤醒：长久睡。
                            val waitMs = if (cursor == lastCursor) {
                                IDLE_WAIT_MS
                            } else {
                                maxOf(millisUntilWindowReady(available), publishRemainMs).coerceAtLeast(1L)
                            }
                            workerLock.wait(waitMs)
                        } catch (interrupted: InterruptedException) {
                            Thread.currentThread().interrupt()
                            break
                        }
                    }
                }
                continue
            }
            lastCursor = cursor
            // Take the newest window. The writer is at least one window ahead, so the copy
            // is stable; a lapping writer would only mix a few boundary samples.
            val start = (cursor - fftSize + RING_SIZE) % RING_SIZE
            for (index in 0 until fftSize) {
                val ringIndex = start + index
                frameSamples[index] = ring[if (ringIndex >= RING_SIZE) ringIndex - RING_SIZE else ringIndex] *
                    window[index]
            }
            consumed = cursor
            lastPublishNanos = System.nanoTime()
            publishFrame()
        }
    }

    /**
     * 还要多少毫秒才能攒够一窗 FFT 样本。
     *
     * 44.1kHz 下一窗 512 点约 11ms；按采样率算出真实等待时间，
     * 频谱帧率就能对上采样率，而不是被一个固定的长等待压住。
     */
    internal fun millisUntilWindowReady(available: Int, rateHz: Int = sampleRateHz): Long {
        val missing = (fftSize - available).coerceAtLeast(1)
        val rate = if (rateHz > 0) rateHz else DEFAULT_SAMPLE_RATE_HZ
        val millis = missing * 1000L / rate
        return millis.coerceIn(1L, MAX_WAIT_MS)
    }

    private var peakEnvelope = 0f

    /** 上一次发布的时刻；发布节奏与窗长解耦，避免消费端漏帧。 */
    private var lastPublishNanos = 0L

    /** 距上次发布还要等多少毫秒：0 表示可以立刻发布。 */
    private fun millisUntilPublishAllowed(nowNanos: Long = System.nanoTime()): Long =
        SpectrumPublishGate.millisUntilAllowed(lastPublishNanos, nowNanos)

    private fun publishFrame() {
        fft.magnitudes(frameSamples, magnitudes)
        var peak = 0f
        for (bin in magnitudes) {
            if (bin > peak) peak = bin
        }
        // The bins are normalized against the running content peak, the same idea as the
        // platform Visualizer's SCALING_MODE_NORMALIZED: the picture follows the music
        // instead of the absolute level, so it is identical at any device volume.
        peakEnvelope = max(peak, peakEnvelope * PEAK_DECAY)
        val scale = 127f / max(peakEnvelope, MIN_PEAK)
        // 复用已释放的字节数组：频率提高后每帧新建一个 1KB 数组会持续制造垃圾。
        val bytes = bufferPool.poll() ?: ByteArray(fftSize)
        for (bin in 0 until fftSize / 2) {
            val scaled = (magnitudes[bin] * scale).roundToInt().coerceIn(-128, 127)
            bytes[bin * 2] = scaled.toByte()
            bytes[bin * 2 + 1] = 0
        }
        VisualizerSpectrumBus.publish(
            VisualizerSpectrumFrame(
                fft = bytes,
                samplingRateHz = sampleRateHz,
                peak = peak.coerceIn(0f, 1f),
                timestampNanos = System.nanoTime(),
                onReleased = { buffer -> bufferPool.offer(buffer) }
            )
        )
    }

    /**
     * 已释放的字节数组。
     *
     * 消费方读完一帧就会释放它，生产者下一帧再取用，
     * 因此不会出现“读的时候被覆盖”的情况。
     */
    private val bufferPool = java.util.concurrent.ConcurrentLinkedQueue<ByteArray>()

    private companion object {
        /**
         * FFT 窗长。512 点比 1024 点少一半延迟（一窗约 11ms），64 段频谱映射的
         * 频率分辨率仍然够用；发布节奏由 PUBLISH_INTERVAL_MS 单独控制，
         * 窗变短不会让发布变快到消费端接不住。
         */
        const val FFT_SIZE = 512
        /** Eight windows of headroom so the worker always finds a complete frame. */
        const val RING_SIZE = FFT_SIZE * 8
        /** Peak decay per frame (~0.2 s at 44.1 kHz), so a short drop does not flatten the picture. */
        const val PEAK_DECAY = 0.92f
        /** Below this content peak the bins keep their absolute scale instead of being boosted. */
        const val MIN_PEAK = 0.02f
        /** Longest sleep while no screen consumes the spectrum. */
        const val IDLE_WAIT_MS = 60L
        /** Upper bound for the "wait until the next window is ready" sleep. */
        const val MAX_WAIT_MS = 60L

        /** Fallback sample rate before the pipeline reports the real one. */
        const val DEFAULT_SAMPLE_RATE_HZ = 44_100
        val SUPPORTED_ENCODINGS = setOf(
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT,
        )
    }
}
