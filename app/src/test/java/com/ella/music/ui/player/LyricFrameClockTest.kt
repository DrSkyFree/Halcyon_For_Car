package com.ella.music.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 歌词帧时钟的节流行为。
 *
 * 车机实测：播放页稳定在 28~39fps、每帧 25~40ms，而 CPU 只有 54%、堆稳定 49MB。
 * 瓶颈不是资源不够，是**每帧一次跨进程 Binder 调用**（MediaController.currentPosition）。
 * 这里锁住「真实位置按固定间隔采样、帧间本地插值」这个约束。
 */
class LyricFrameClockTest {

    @Test
    fun liveSampleInterval_isLongEnoughToCutBinderCalls() {
        // 每帧一次 -> 每秒 60 次 Binder；100ms 一次 -> 每秒 10 次。
        assertEquals(100L, LIVE_SAMPLE_INTERVAL_MS)
        assertTrue(
            "采样间隔必须显著大于一帧（16.7ms），否则等于没节流，实际=$LIVE_SAMPLE_INTERVAL_MS",
            LIVE_SAMPLE_INTERVAL_MS >= 50L
        )
    }

    @Test
    fun localInterpolation_advancesWithElapsedTime() {
        // 插值分支：没有权威实时位置时，位置按帧间隔稳步推进。
        val start = 1_000L
        val after50ms = lyricFramePositionMs(
            livePositionMs = null,
            displayMs = start,
            sampledMs = start,
            frameDeltaMs = 50L,
            playing = true
        )
        assertTrue("插值应随时间推进，实际: $start -> $after50ms", after50ms > start)
    }

    @Test
    fun livePosition_isAcceptedWithoutJumpWhenCloseToSample() {
        // 真实位置与粗采样接近时，按权威值走，不应被误判成跳转。
        val value = lyricFramePositionMs(
            livePositionMs = 5_000L,
            displayMs = 4_900L,
            sampledMs = 5_000L,
            frameDeltaMs = 16L,
            playing = true
        )
        assertEquals(5_000L, value)
    }

    @Test
    fun farLivePosition_isTreatedAsSeek() {
        // 真实位置离粗采样很远 = 用户真的跳转了，应立即采纳。
        val value = lyricFramePositionMs(
            livePositionMs = 120_000L,
            displayMs = 1_000L,
            sampledMs = 1_000L,
            frameDeltaMs = 16L,
            playing = true
        )
        assertEquals(120_000L, value)
    }
}
