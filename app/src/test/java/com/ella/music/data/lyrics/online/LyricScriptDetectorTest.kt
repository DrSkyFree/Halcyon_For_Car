package com.ella.music.data.lyrics.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 歌词繁简判定与「简体优先」排序的单测。
 *
 * 车机只发简体中文，而歌词站同一首歌常常同时挂简繁两版，
 * 自动取词必须先判繁简，否则整屏繁体。
 */
class LyricScriptDetectorTest {

    @Test
    fun simplifiedText_isNotTraditional() {
        assertFalse(
            LyricScriptDetector.isTraditionalText("时间飞逝，梦想不会变成现实")
        )
        assertFalse(
            LyricScriptDetector.isTraditionalText("我曾经跨过山和大海，也穿过人山人海")
        )
    }

    @Test
    fun traditionalText_isTraditional() {
        assertTrue(
            LyricScriptDetector.isTraditionalText("時間飛逝，夢想不會變成現實")
        )
    }

    @Test
    fun singleTraditionalChar_doesNotTrigger() {
        // 偶尔夹一个繁体字不算整段繁体。
        assertFalse(LyricScriptDetector.isTraditionalText("我爱這里的一切"))
    }

    @Test
    fun emptyText_isNotTraditional() {
        assertFalse(LyricScriptDetector.isTraditionalText(""))
    }

    @Test
    fun lyricsResult_usesBodyTextOnly() {
        val traditionalBody = LyricResult(
            lines = listOf(
                LyricLine(0L, "時間飛逝"),
                LyricLine(1000L, "夢想不會變成現實")
            ),
            isSynced = true
        )
        assertTrue(LyricScriptDetector.isTraditionalLyrics(traditionalBody))

        val simplifiedBody = LyricResult(
            lines = listOf(
                LyricLine(0L, "时间飞逝"),
                LyricLine(1000L, "梦想不会变成现实")
            ),
            isSynced = true
        )
        assertFalse(LyricScriptDetector.isTraditionalLyrics(simplifiedBody))
    }

    @Test
    fun lyricsResult_translationOnlyTraditional_staysSimplified() {
        // 翻译行是繁体不代表正文是繁体。
        val result = LyricResult(
            lines = listOf(
                LyricLine(0L, "时间飞逝", translation = "時間飛逝")
            ),
            isSynced = true
        )
        assertFalse(LyricScriptDetector.isTraditionalLyrics(result))
    }

    @Test
    fun rank_prefersSimplifiedTitleWithinTieBand() {
        val query = LyricMatchScorer.Query("爱在西元前", "周杰伦", durationMs = 0)
        val traditional = LyricMatchScorer.Candidate(
            source = "netease",
            songId = "traditional",
            title = "愛在西元前",
            artist = "周杰伦",
            durationMs = 0
        )
        val simplified = LyricMatchScorer.Candidate(
            source = "netease",
            songId = "simplified",
            title = "爱在西元前",
            artist = "周杰倫",
            durationMs = 0
        )
        val ranked = LyricMatchScorer.rank(query, listOf(traditional, simplified))
        assertEquals("simplified", ranked.first().candidate.songId)
    }

    @Test
    fun rank_keepsTraditionalCandidate_whenQueryIsTraditional() {
        // 本地文件本身就是繁体歌名时不做干预：繁体候选仍按原分数排在前面。
        val query = LyricMatchScorer.Query("愛在西元前", "周杰倫", durationMs = 0)
        val traditional = LyricMatchScorer.Candidate(
            source = "netease",
            songId = "traditional",
            title = "愛在西元前",
            artist = "周杰倫",
            durationMs = 0
        )
        val simplified = LyricMatchScorer.Candidate(
            source = "netease",
            songId = "simplified",
            title = "爱在西元前",
            artist = "周杰伦",
            durationMs = 0
        )
        val ranked = LyricMatchScorer.rank(query, listOf(traditional, simplified))
        assertEquals("traditional", ranked.first().candidate.songId)
    }
}
