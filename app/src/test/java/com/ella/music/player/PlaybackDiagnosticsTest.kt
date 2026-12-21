package com.ella.music.player

import com.ella.music.ui.UiFrameSampler
import com.ella.music.ui.player.spectrumPeakFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 排因日志与可视化峰值自适应的行为约束。 */
class PlaybackDiagnosticsTest {
    @Test fun snapshotLineCarriesTheStateNeededForRootCause() {
        val line = PlaybackDiagnostics.snapshotLine(
            event = "track",
            sessionId = 3,
            trackId = 7,
            title = "Imagine",
            decoder = "audio/mp4a-latm",
            sampleRate = 44100,
            channelCount = 2,
            audioSessionId = 12,
            positionMs = 1000L,
            bufferedMs = 4500L,
            playbackState = "READY",
            error = null,
            offload = false,
            chain = "AudioTrack"
        )
        assertTrue(line.contains("[s3/t7]"))
        assertTrue(line.contains("track"))
        assertTrue(line.contains("Imagine"))
        assertTrue(line.contains("audio/mp4a-latm"))
        assertTrue(line.contains("44100Hz/2ch"))
        assertTrue(line.contains("audioSession=12"))
        assertTrue(line.contains("gap=3500ms"))
        assertTrue(line.contains("state=READY"))
        assertFalse(line.contains("error="))
    }

    @Test fun snapshotLineKeepsTheErrorCode() {
        val line = PlaybackDiagnostics.snapshotLine(
            event = "error",
            sessionId = 1,
            trackId = 1,
            title = "x",
            decoder = null,
            sampleRate = 0,
            channelCount = 0,
            audioSessionId = 0,
            positionMs = 0L,
            bufferedMs = 0L,
            playbackState = "IDLE",
            error = "ERROR_CODE_DECODING_FAILED",
            offload = false,
            chain = ""
        )
        assertTrue(line.contains("error=ERROR_CODE_DECODING_FAILED"))
    }

    @Test fun underrunIsDetectedOnlyWhilePlayingAndReady() {
        assertTrue(AudioPipelineHealth.isUnderrun(true, "READY", 50L))
        assertFalse(AudioPipelineHealth.isUnderrun(false, "READY", 50L))
        assertFalse(AudioPipelineHealth.isUnderrun(true, "BUFFERING", 50L))
        assertFalse(AudioPipelineHealth.isUnderrun(true, "READY", 3000L))
        assertEquals("underrun", AudioPipelineHealth.describe(-10L))
        assertEquals("low", AudioPipelineHealth.describe(100L))
        assertEquals("ok", AudioPipelineHealth.describe(900L))
        assertEquals("healthy", AudioPipelineHealth.describe(9000L))
    }

    @Test fun peakFitKeepsTheTallestPointInsideTheBox() {
        val flat = FloatArray(64) { 0.5f }
        assertEquals(1f, spectrumPeakFit(flat), 0.0001f)
        val overshoot = FloatArray(64) { 0.5f }
        overshoot[10] = 1.4f
        val fit = spectrumPeakFit(overshoot)
        assertTrue("fit=" + fit, fit < 1f)
        assertTrue("peak after fit", overshoot[10] * fit <= 0.96f + 0.0001f)
    }

    @Test fun frameSamplerCountsJankAndKeepsSamples() {
        val sampler = UiFrameSampler()
        sampler.onFrame(1_000_000L)
        // 16ms frames are fine, a 120ms frame is a jank.
        sampler.onFrame(16_000_000L)
        sampler.onFrame(32_000_000L)
        sampler.onFrame(152_000_000L)
        val sample = sampler.takeSample()
        assertEquals(3, sample.frames)
        assertEquals(1, sample.jankFrames)
        assertTrue(sample.longestFrameMs >= 100f)
        assertTrue(sampler.exportText().contains("fps="))
    }
}
