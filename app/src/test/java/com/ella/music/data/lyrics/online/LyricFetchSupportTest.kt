package com.ella.music.data.lyrics.online

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/**
 * 歌词取词失败语义与匹配策略单测。
 *
 * 覆盖本批从 core-lrc-fetcher 嫁接 + 线上诊断修复的四类问题：
 * 取消异常透传、空结果不锁死、时长软惩罚分层、标题尾部歌手名清洗。
 */
class LyricFetchSupportTest {

    // ---------- 取消安全 ----------

    @Test
    fun ignoreErrors_swallowsBusinessException() {
        val result = LyricFetchSupport.nullOnErrorExceptCancellation {
            throw IllegalStateException("network down")
        }
        assertNull(result)
    }

    @Test(expected = CancellationException::class)
    fun ignoreErrors_rethrowsCancellation() {
        LyricFetchSupport.nullOnErrorExceptCancellation {
            throw CancellationException("切歌取消")
        }
    }

    @Test
    fun ignoreErrorsSuspend_swallowsBusinessException() = runBlocking {
        val result = LyricFetchSupport.nullOnSuspendErrorExceptCancellation {
            throw RuntimeException("parse error")
        }
        assertNull(result)
    }

    @Test
    fun ignoreErrorsSuspend_rethrowsCancellation() = runBlocking {
        var caught = false
        try {
            LyricFetchSupport.nullOnSuspendErrorExceptCancellation {
                throw CancellationException("切歌取消")
            }
        } catch (e: CancellationException) {
            caught = true
        }
        assertTrue("取消异常必须原样透传", caught)
    }

    // ---------- 时长分层软惩罚 ----------

    @Test
    fun durationPenalty_noInfoOrSmallDiff_isZero() {
        assertEquals(0.0, LyricFetchSupport.durationPenalty(0, 180_000)!!, 0.0)
        assertEquals(0.0, LyricFetchSupport.durationPenalty(180_000, 181_000)!!, 0.0)
        assertEquals(0.0, LyricFetchSupport.durationPenalty(180_000, 184_000)!!, 0.0)
    }

    @Test
    fun durationPenalty_softRange_isLinear() {
        val at4s = LyricFetchSupport.durationPenalty(180_000, 184_000)!!
        val at30s = LyricFetchSupport.durationPenalty(180_000, 210_000)!!
        assertEquals(0.0, at4s, 0.0)
        assertEquals(LyricFetchSupport.MAX_PENALTY, at30s, 0.01)
        val mid = LyricFetchSupport.durationPenalty(180_000, 197_000)!!
        assertTrue("软惩罚应单调递增", mid > at4s && mid < at30s)
    }

    @Test
    fun durationPenalty_extremeDiff_isHardReject() {
        assertNull(LyricFetchSupport.durationPenalty(180_000, 180_000 + 60_001L))
    }

    // ---------- 标题尾部歌手名清洗 ----------

    @Test
    fun stripArtistSuffix_removesTrailingArtist() {
        assertEquals("可不可以", LyricMatchScorer.stripArtistSuffix("可不可以-张紫豪", "张紫豪"))
        assertEquals("Imagine", LyricMatchScorer.stripArtistSuffix("Imagine - John Lennon", "John Lennon"))
    }

    @Test
    fun stripArtistSuffix_keepsTitleWhenNoSuffix() {
        assertEquals("Imagine", LyricMatchScorer.stripArtistSuffix("Imagine", "John Lennon"))
        assertEquals("可不可以", LyricMatchScorer.stripArtistSuffix("可不可以", ""))
    }

    @Test
    fun score_titleWithArtistSuffix_isNotPolluted() {
        val q = LyricMatchScorer.Query("可不可以-张紫豪", "", durationMs = 240_000)
        val c = LyricMatchScorer.Candidate(
            source = "test", songId = "1", title = "可不可以", artist = "张紫豪", durationMs = 240_000
        )
        val scored = LyricMatchScorer.compute(q, c)
        assertNotNull(scored)
        assertEquals("清洗后主体应满分", 100.0, scored!!.titleScore, 0.01)
    }

    // ---------- AMLL 静态索引解析 ----------

    @Test
    fun amllParseIndex_parsesJsonlAndSkipsInvalid() {
        val jsonl = """
            {"metadata":[["musicName",["Imagine"]],["artists",["John Lennon"]],["album",["Imagine"]]],"rawLyricFile":"abc123.ttml"}
            not-a-json
            {"metadata":[["musicName",["向阳花"]],["artists",["汪峰"]]],"rawLyricFile":"def456"}
        """.trimIndent()
        val source = AmllTtmlSource(isEnabled = { true })
        val entries = source.parseIndex(jsonl)
        assertEquals(2, entries.size)
        assertEquals("abc123.ttml", entries[0].id)
        assertEquals("Imagine", entries[0].titles.first())
        assertEquals("John Lennon", entries[0].artists.first())
        assertEquals("def456", entries[1].id)
    }

    @Test
    fun amllParseIndex_disabledReturnsEmpty() {
        val source = AmllTtmlSource(isEnabled = { false })
        assertTrue(source.loadIndex().isEmpty())
    }
}
