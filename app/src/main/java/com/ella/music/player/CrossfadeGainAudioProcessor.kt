package com.ella.music.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Transition/ReplayGain volume processor on the primary audio pipeline.
 * (原 crossfade 双解码器协调器已随实验性功能裁剪；此处理器保留给 ReplayGain 与转场增益。)
 */
@OptIn(UnstableApi::class)
internal class CrossfadeGainAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var replayGain: Float = 1f
        set(value) { field = if (value.isFinite()) value.coerceIn(0.000001f, 1000f) else 1f }
    @Volatile
    private var currentGain = 1f

    var gain: Float
        get() = currentGain
        set(value) {
            currentGain = value.coerceIn(0f, 1f)
        }

    private var encoding: Int = C.ENCODING_INVALID

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding in SUPPORTED_ENCODINGS) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val input = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val output = replaceOutputBuffer(input.remaining()).order(ByteOrder.LITTLE_ENDIAN)
        val appliedGain = currentGain * replayGain
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> while (input.remaining() >= 4) {
                output.putFloat((input.float * appliedGain).coerceIn(-1f, 1f))
            }
            C.ENCODING_PCM_16BIT -> while (input.remaining() >= 2) {
                output.putShort((input.short.toInt() * appliedGain).toInt().coerceIn(-32_768, 32_767).toShort())
            }
            C.ENCODING_PCM_24BIT -> while (input.remaining() >= 3) {
                val raw = (input.get().toInt() and 0xff) or
                    ((input.get().toInt() and 0xff) shl 8) or
                    (input.get().toInt() shl 16)
                val scaled = (raw * appliedGain).toInt().coerceIn(-8_388_608, 8_388_607)
                output.put((scaled and 0xff).toByte())
                output.put(((scaled ushr 8) and 0xff).toByte())
                output.put(((scaled ushr 16) and 0xff).toByte())
            }
            C.ENCODING_PCM_32BIT -> while (input.remaining() >= 4) {
                val scaled = (input.int.toDouble() * appliedGain.toDouble())
                    .coerceIn(Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble())
                output.putInt(scaled.toInt())
            }
            C.ENCODING_PCM_8BIT -> while (input.hasRemaining()) {
                val centered = (input.get().toInt() and 0xff) - 128
                output.put((centered * appliedGain + 128f).toInt().coerceIn(0, 255).toByte())
            }
            else -> output.put(input)
        }
        while (input.hasRemaining()) output.put(input.get())
        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }

    override fun onFlush() {
        encoding = inputAudioFormat.encoding
    }

    override fun onReset() {
        // AudioSink.reset() is also called while preparing/replacing media. The coordinator owns
        // the envelope, so resetting it here could unexpectedly unmute the preloaded player.
        encoding = C.ENCODING_INVALID
    }

    private companion object {
        val SUPPORTED_ENCODINGS = setOf(
            C.ENCODING_PCM_8BIT,
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT
        )
    }
}

@UnstableApi
internal class WaveformLevelAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var level: Float = 0f
        private set

    private var encoding: Int = C.ENCODING_INVALID
    private var aliasCopyBuffer = ByteArray(0)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // BaseAudioProcessor is allowed to hand a processor back the same ByteBuffer instance
        // that it returned previously. ByteBuffer.put(ByteBuffer) rejects that exact alias with
        // "The source buffer is this buffer". It is especially easy to hit while an E-AC-3
        // decoder is being prepared or flushed, which used to surface as a playback error and
        // made the crossfade coordinator repeatedly restart the current song.
        val input = inputBuffer.duplicate()
        val byteCount = input.remaining()
        // 峰值本就要测（给可视化用），顺手把 RMS 与削波数一起算出来，
        // 不新增处理器、不复制缓冲区：音频线程上只多累加几个数。
        val measured = measureLevel(input, encoding)
        level = level * 0.68f + measured.peak * 0.32f
        AudioDiagnostics.noteOutputLevel(measured.peak, measured.rms, measured.clipped)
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
        level = 0f
    }

    override fun onReset() {
        level = 0f
        encoding = C.ENCODING_INVALID
        aliasCopyBuffer = ByteArray(0)
    }

    /**
     * 一段 PCM 的峰值 / RMS / 削波样本数。
     *
     * 诊断用：判断「声音被压爆（削波）」还是「整体偏小（RMS 低）」。
     * 只在已有峰值扫描里顺带累加，不额外遍历缓冲区。
     */
    private data class LevelMeasurement(val peak: Float, val rms: Float, val clipped: Long)

    private fun measureLevel(buffer: ByteBuffer, encoding: Int): LevelMeasurement {
        val sample = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        var peak = 0f
        var sumSquares = 0.0
        var count = 0
        var clipped = 0L
        fun take(value: Float) {
            val a = abs(value)
            if (a > peak) peak = a
            if (a >= 0.999f) clipped++
            sumSquares += value.toDouble() * value.toDouble()
            count++
        }
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> while (sample.remaining() >= 4) {
                take(sample.float.coerceIn(-1f, 1f))
            }
            C.ENCODING_PCM_16BIT -> while (sample.remaining() >= 2) {
                take(sample.short.toInt() / 32768f)
            }
            C.ENCODING_PCM_24BIT -> while (sample.remaining() >= 3) {
                val raw = (sample.get().toInt() and 0xff) or
                    ((sample.get().toInt() and 0xff) shl 8) or
                    (sample.get().toInt() shl 16)
                take(raw / 8_388_608f)
            }
            C.ENCODING_PCM_32BIT -> while (sample.remaining() >= 4) {
                take(sample.int.toLong().toFloat() / 2_147_483_648f)
            }
        }
        val rms = if (count > 0) kotlin.math.sqrt(sumSquares / count).toFloat() else 0f
        return LevelMeasurement(peak.coerceIn(0f, 1f), rms.coerceIn(0f, 1f), clipped)
    }
}
