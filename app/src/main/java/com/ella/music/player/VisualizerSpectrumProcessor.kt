package com.ella.music.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One spectrum frame computed from the decoded PCM of the Media3 audio pipeline.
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
)

/**
 * Publishes the newest spectrum frame for the player UI.
 *
 * The frames come from the decoded PCM, that is before the system volume, the mute state
 * and the equalizer output level are applied. The visualizer therefore keeps animating
 * while the car is muted or the music volume sits at zero, and it no longer needs the
 * microphone permission that the platform Visualizer demanded.
 */
internal object VisualizerSpectrumBus {
    @Volatile
    private var frame: VisualizerSpectrumFrame? = null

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
 * The processor is a pass-through: it copies the input to the output untouched and only
 * observes the samples. Because the tap sits in the Media3 pipeline, the spectrum reflects
 * the media itself instead of the post-volume output mix.
 */
@UnstableApi
internal class VisualizerSpectrumAudioProcessor : BaseAudioProcessor() {
    private val fftSize = FFT_SIZE
    private val fft = PcmFft(fftSize)
    private val window = FloatArray(fftSize) { index ->
        (0.5 * (1.0 - cos(2.0 * PI * index / (fftSize - 1)))).toFloat()
    }
    private val ring = FloatArray(fftSize)
    private val frameSamples = FloatArray(fftSize)
    private val magnitudes = FloatArray(fftSize / 2)
    private var aliasCopyBuffer = ByteArray(0)
    private var writeIndex = 0
    private var filled = 0
    private var peakEnvelope = 0f
    private var encoding: Int = C.ENCODING_INVALID
    private var channelCount = 2
    private var sampleRateHz = 44100

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding in SUPPORTED_ENCODINGS) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // BaseAudioProcessor may hand back the very buffer instance it returned before, so the
        // samples are read from a duplicate and the payload is copied out defensively.
        val input = inputBuffer.duplicate()
        val byteCount = input.remaining()
        consumeSpectrum(input)
        val output = replaceOutputBuffer(byteCount)
        if (output === inputBuffer) {
            if (aliasCopyBuffer.size < byteCount) {
                aliasCopyBuffer = ByteArray(byteCount)
            }
            input.get(aliasCopyBuffer, 0, byteCount)
            output.put(aliasCopyBuffer, 0, byteCount)
        } else {
            output.put(input)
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
    }

    override fun onReset() {
        encoding = C.ENCODING_INVALID
        aliasCopyBuffer = ByteArray(0)
        resetSpectrum()
    }

    private fun resetSpectrum() {
        writeIndex = 0
        filled = 0
        peakEnvelope = 0f
        ring.fill(0f)
        VisualizerSpectrumBus.clear()
    }

    private fun consumeSpectrum(buffer: ByteBuffer) {
        val sample = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val channels = channelCount.coerceAtLeast(1)
        when (encoding) {
            C.ENCODING_PCM_16BIT -> while (sample.remaining() >= channels * 2) {
                var mono = 0f
                for (channel in 0 until channels) {
                    mono += sample.short / 32768f
                }
                push(mono / channels)
            }
            C.ENCODING_PCM_FLOAT -> while (sample.remaining() >= channels * 4) {
                var mono = 0f
                for (channel in 0 until channels) {
                    mono += sample.float.coerceIn(-1f, 1f)
                }
                push(mono / channels)
            }
            C.ENCODING_PCM_24BIT -> while (sample.remaining() >= channels * 3) {
                var mono = 0f
                for (channel in 0 until channels) {
                    val raw = (sample.get().toInt() and 0xff) or
                        ((sample.get().toInt() and 0xff) shl 8) or
                        (sample.get().toInt() shl 16)
                    mono += raw / 8_388_608f
                }
                push(mono / channels)
            }
            C.ENCODING_PCM_32BIT -> while (sample.remaining() >= channels * 4) {
                var mono = 0f
                for (channel in 0 until channels) {
                    mono += sample.int.toDouble().toFloat() / 2_147_483_648f
                }
                push(mono / channels)
            }
        }
    }

    private fun push(sample: Float) {
        ring[writeIndex] = sample
        writeIndex = (writeIndex + 1) % fftSize
        if (filled < fftSize) filled++
        if (filled >= fftSize) publishFrame()
    }

    private fun publishFrame() {
        for (index in 0 until fftSize) {
            frameSamples[index] = ring[(writeIndex + index) % fftSize] * window[index]
        }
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
        val bytes = ByteArray(fftSize)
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
            )
        )
    }

    private companion object {
        const val FFT_SIZE = 1024
        /** Peak decay per frame (~0.2 s at 44.1 kHz), so a short drop does not flatten the picture. */
        const val PEAK_DECAY = 0.92f
        /** Below this content peak the bins keep their absolute scale instead of being boosted. */
        const val MIN_PEAK = 0.02f
        val SUPPORTED_ENCODINGS = setOf(
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT,
        )
    }
}
