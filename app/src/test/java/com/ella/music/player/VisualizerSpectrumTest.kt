package com.ella.music.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The visualizer spectrum is computed from the decoded PCM instead of the platform
 * Visualizer, so the frames must follow the media itself and stay independent of the
 * device volume.
 */
@OptIn(UnstableApi::class)
class VisualizerSpectrumTest {
    private val sampleRate = 44100
    private val fftSize = 1024

    private fun windowedSine(frequency: Double, amplitude: Float = 1f): FloatArray {
        val window = FloatArray(fftSize) { index ->
            (0.5 * (1.0 - kotlin.math.cos(2.0 * PI * index / (fftSize - 1)))).toFloat()
        }
        return FloatArray(fftSize) { index ->
            (sin(2.0 * PI * frequency * index / sampleRate) * amplitude).toFloat() * window[index]
        }
    }

    @Before
    fun enableSpectrumConsumer() {
        // The processor only samples while a screen consumes the spectrum.
        VisualizerSpectrumBus.consumerActive = true
    }

    @After
    fun releaseSpectrumConsumer() {
        VisualizerSpectrumBus.consumerActive = false
    }

    /** The transform runs on a worker thread, so the frame arrives a moment later. */
    private fun awaitFrame(timeoutMs: Long = 3000L): VisualizerSpectrumFrame? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val frame = VisualizerSpectrumBus.latest()
            if (frame != null) return frame
            Thread.sleep(20L)
        }
        return null
    }

    @Test fun fullScaleSinePeaksAtItsOwnBin() {
        val fft = PcmFft(fftSize)
        val magnitudes = FloatArray(fftSize / 2)
        fft.magnitudes(windowedSine(1000.0), magnitudes)
        val expectedBin = (1000.0 * fftSize / sampleRate).toInt()
        var peakBin = 0
        for (bin in magnitudes.indices) {
            if (magnitudes[bin] > magnitudes[peakBin]) peakBin = bin
        }
        assertTrue("peak bin $peakBin, expected $expectedBin", abs(peakBin - expectedBin) <= 1)
        assertTrue("normalized peak ${magnitudes[peakBin]}", magnitudes[peakBin] > 0.9f)
    }

    @Test fun silenceProducesNoEnergy() {
        val fft = PcmFft(fftSize)
        val magnitudes = FloatArray(fftSize / 2)
        fft.magnitudes(FloatArray(fftSize), magnitudes)
        assertTrue(magnitudes.all { it == 0f })
    }

    @Test fun processorPublishesSpectrumFromDecodedPcm() {
        VisualizerSpectrumBus.clear()
        val processor = VisualizerSpectrumAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT))
        processor.flush()

        // 0.2.57 起 FFT 窗长为 512 点，分箱与期望都要跟着窗长走。
        val windowSize = processor.fftWindowSize
        val sampleCount = windowSize * 4
        val buffer = ByteBuffer.allocate(sampleCount * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (index in 0 until sampleCount) {
            val value = (sin(2.0 * PI * 1000.0 * index / sampleRate) * 0.8 * 32767.0).toInt().toShort()
            buffer.putShort(value)
            buffer.putShort(value)
        }
        buffer.flip()
        processor.queueInput(buffer)

        val frame = awaitFrame()
        assertNotNull("no spectrum frame was published", frame)
        assertEquals(sampleRate, frame!!.samplingRateHz)
        assertTrue("peak ${frame.peak}", frame.peak > 0.5f)
        // The published bytes keep the platform Visualizer layout: one (real, imaginary)
        // pair per bin, with the magnitude of the strongest bin reaching 127.
        val expectedBin = (1000.0 * windowSize / sampleRate).toInt()
        var strongestBin = 0
        var strongestValue = 0
        for (bin in 0 until windowSize / 2) {
            val value = abs(frame.fft[bin * 2].toInt())
            if (value > strongestValue) {
                strongestValue = value
                strongestBin = bin
            }
        }
        assertTrue("bin $strongestBin, expected $expectedBin", abs(strongestBin - expectedBin) <= 1)
        assertTrue("strongest $strongestValue", strongestValue > 90)
    }

    @Test fun spectrumWorkerWaitsOnlyUntilTheNextWindowIsReady() {
        val processor = VisualizerSpectrumAudioProcessor()
        // 512 samples at 44.1 kHz is about 11.6 ms. The old fixed 60 ms wait capped the
        // spectrum at ~16 fps, which is what made the picture look half a beat behind.
        val full = processor.millisUntilWindowReady(available = 0, rateHz = 44_100)
        assertTrue("full window wait was $full ms", full in 10L..14L)
        // Half a window already there -> about half the wait.
        val half = processor.millisUntilWindowReady(available = 256, rateHz = 44_100)
        assertTrue("half window wait was $half ms", half in 5L..8L)
        // 48 kHz is slightly faster.
        val at48k = processor.millisUntilWindowReady(available = 0, rateHz = 48_000)
        assertTrue("48k wait was $at48k ms", at48k in 9L..13L)
    }

    @Test fun spectrumWorkerWaitIsBounded() {
        val processor = VisualizerSpectrumAudioProcessor()
        // A stalled or absurd sample rate must not turn into a very long sleep.
        val wait = processor.millisUntilWindowReady(available = 0, rateHz = 1)
        assertTrue("wait was  ms", wait in 1L..60L)
    }

    @Test fun mutedPlaybackStillProducesASpectrum() {
        // A muted device only changes the output mix, never the decoded PCM, so the
        // published spectrum stays identical.
        VisualizerSpectrumBus.clear()
        val processor = VisualizerSpectrumAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        val buffer = ByteBuffer.allocate(fftSize * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (index in 0 until fftSize) {
            val value = (sin(2.0 * PI * 440.0 * index / sampleRate) * 0.5 * 32767.0).toInt().toShort()
            buffer.putShort(value)
            buffer.putShort(value)
        }
        buffer.flip()
        processor.queueInput(buffer)
        val frame = awaitFrame()
        assertNotNull(frame)
        assertTrue(frame!!.peak > 0.3f)
    }
}
