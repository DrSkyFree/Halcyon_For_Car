package com.ella.music.ui.player

import com.ella.music.player.SpectrumPublishGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.2.57 的可视化改动：流光曲线提速、镜像频谱提帧率、发布节奏闸门。
 */
class PlayerVisualizerSpectrumTest {
    @Test fun flowCurveRisesFastEnoughToFeelResponsive() {
        // 上升曲线必须在一帧级别追上音乐：63% 以内到达，否则切歌后明显慢半拍。
        val motion = CenteredSpectrumMotion(64)
        val targets = FloatArray(64) { 1f }
        var frames = 0
        while (motion.levels[0] < 0.63f && frames < 60) {
            motion.advance(targets, 1f / 60f)
            frames++
        }
        assertTrue("frames=$frames", frames <= 4)
    }

    @Test fun flowCurveResetClearsTheShape() {
        // 切歌时清零：上一首的形状不能拖尾。
        val motion = CenteredSpectrumMotion(64)
        motion.advance(FloatArray(64) { 1f }, 1f / 60f)
        assertTrue(motion.levels.any { it > 0f })
        motion.reset()
        assertTrue(motion.levels.all { it == 0f })
    }

    @Test fun mirrorSpectrumSmoothingIsFrameRateIndependent() {
        // 镜像频谱从 15fps 提到约 50fps：平滑必须按秒换算，
        // 否则帧率一变观感就变（一次 40ms 应等于两次 20ms）。
        val fft = ByteArray(512) { 60 }
        val single = FloatArray(64)
        mapFftToLogBars(fft, single, barCount = 64, seconds = 0.04f)
        val twice = FloatArray(64)
        mapFftToLogBars(fft, twice, barCount = 64, seconds = 0.02f)
        mapFftToLogBars(fft, twice, barCount = 64, seconds = 0.02f)
        for (index in 0 until 64) {
            assertEquals(single[index], twice[index], 1e-4f)
        }
    }

    @Test fun mirrorSpectrumStaysBounded() {
        val out = FloatArray(64)
        mapFftToLogBars(ByteArray(512) { 127 }, out, barCount = 64, seconds = 0.02f)
        assertTrue(out.all { it.isFinite() && it in 0f..1f })
    }

    @Test fun publishGateKeepsTheFrameRateBelowTheConsumerRate() {
        // 发布必须比消费端取帧慢，否则被跳过的帧不归还字节池，1KB 数组会每帧新建。
        val now = 1_000_000_000L
        assertEquals(0L, SpectrumPublishGate.millisUntilAllowed(0L, now))
        assertEquals(20L, SpectrumPublishGate.millisUntilAllowed(now, now))
        assertEquals(10L, SpectrumPublishGate.millisUntilAllowed(now - 10_000_000L, now))
        assertEquals(0L, SpectrumPublishGate.millisUntilAllowed(now - 25_000_000L, now))
    }
}
