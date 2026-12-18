package com.ella.music.data.lyrics.online

import org.junit.Assert.*
import org.junit.Test

/** 在线歌词核心能力的离线单测（从 Car-Music/core-lrc-fetcher 技术嫁接）。 */
class OnlineLyricsCoreTest {

    @Test
    fun parser_parsesSyncedLrc() {
        val raw = "[ti:Imagine]\n[ar:John Lennon]\n[00:12.50]Imagine all the people\n[01:03]Living in a dream"
        val r = OnlineLrcParser.parse(raw)
        assertTrue(r.isSynced)
        assertEquals(2, r.lines.size)
        assertEquals(12_500L, r.lines[0].timestampMs)
        assertEquals("Imagine all the people", r.lines[0].text)
        assertEquals(63_000L, r.lines[1].timestampMs)
        // 元数据头 [ti:] [ar:] 被过滤，未进入歌词行
        assertTrue(r.lines.none { it.text.contains("Imagine", true) && it.timestampMs == 0L })
    }

    @Test
    fun parser_parsesWordTimingSpl() {
        val raw = "[00:10.000]<00:10.000>我<00:10.500>爱<00:11.000>你"
        val lines = SplParser.parseSpl(raw)
        assertEquals(1, lines.size)
        assertEquals(3, lines[0].spans.size)
        assertEquals("我", lines[0].spans[0].text)
        assertEquals(10_000L, lines[0].spans[0].startTimeMs)
    }

    @Test
    fun parser_plainTextBecomesFauxSynced() {
        val r = OnlineLrcParser.parse("第一行\n第二行\n第三行")
        assertFalse(r.isSynced)
        assertEquals(3, r.lines.size)
    }

    @Test
    fun resolver_taggedTitleBuildsExactThenFallback() {
        val resolved = LyricQueryResolver.resolve("Imagine", "John Lennon", "Mind Games", 183_000)
        assertTrue(resolved.queries.size >= 2)
        assertEquals("Imagine", resolved.queries[0].title)
        assertEquals("John Lennon", resolved.queries[0].artist)
        // 第二级降级为仅标题
        assertTrue(resolved.queries.any { it.title == "Imagine" && it.artist.isBlank() })
        assertFalse(resolved.parsedFromFile)
    }

    @Test
    fun resolver_untaggedSplitsFileName() {
        val resolved = LyricQueryResolver.resolve("", "", durationMs = 0, fileName = "周杰伦 - 晴天.mp3")
        assertTrue(resolved.parsedFromFile)
        assertTrue(resolved.queries.isNotEmpty())
    }

    @Test
    fun scorer_exactMatchScoresHighest() {
        val exact = LyricMatchScorer.titleScore("Imagine", "Imagine")
        val partial = LyricMatchScorer.titleScore("Imagine", "Imagine Live")
        assertTrue(exact >= partial)
        assertEquals(100.0, exact, 0.0001)
    }

    @Test
    fun scorer_normalizesFullWidthAndTags() {
        assertEquals("imagine", LyricMatchScorer.normalize("ＩＭＡＧＩＮＥ"))
        assertTrue(LyricMatchScorer.extractTags("Imagine (Live)").contains("live"))
    }

    @Test
    fun converter_mapsTimeTranslationPronunciationAndWords() {
        val line = LyricLine(
            timestampMs = 1234, text = "你好",
            translation = "hello", romaji = "nihao",
            spans = listOf(LyricSpan("你", 1234, 1300), LyricSpan("好", 1300, 1400))
        )
        val result = LyricResult(listOf(line), isSynced = true, source = "netease")
        val app = OnlineLyricConverter.toAppLines(result)
        assertEquals(1, app.size)
        assertEquals(1234L, app[0].timeMs)
        assertEquals("hello", app[0].translation)
        assertEquals("nihao", app[0].pronunciation)
        assertEquals(2, app[0].words.size)
    }
}
