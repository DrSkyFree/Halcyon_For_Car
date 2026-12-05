package com.ella.music.viewmodel

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import org.junit.Test

class OpeningLyricMetadataTest {
    private val song = Song(
        id = 1L,
        title = "Song",
        artist = "Artist",
        album = "Album",
        albumId = 2L,
        duration = 180_000L,
        path = "/Music/Folder/song.flac",
        fileName = "song.flac",
        genre = "Rock",
        year = "2026",
        composer = "Composer",
        arranger = "Arranger",
        lyricist = "Lyricist"
    )

    @Test
    fun insertsOneTimedOpeningLineBeforeTheFirstRealLyric() {
        val lyrics = listOf(LyricLine(timeMs = 8_000L, text = "First"))
        val result = lyrics.withOpeningMetadataLine(song, "<艺术家> - <歌曲名>")

        assertEquals("Artist - Song", result.first().text)
        assertEquals(0L, result.first().timeMs)
        assertEquals(8_000L, result.first().endMs)
        // 上游 #727：开头行按空格拆成多个词块，整体覆盖第一句之前的空白区间。
        val openingWords = result.first().words
        assertEquals(8_000L, openingWords.last().endMs)
        assertEquals(0L, openingWords.first().startMs)
        assertTrue(openingWords.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
        assertEquals(result.first().text, openingWords.joinToString("") { it.text })
        assertEquals(true, result.first().isOpeningMetadata)
        assertEquals(lyrics.first(), result[1])
    }

    @Test
    fun doesNotInsertWhenLyricsAlreadyStartAtZero() {
        val lyrics = listOf(LyricLine(timeMs = 0L, text = "First"))
        assertSame(lyrics, lyrics.withOpeningMetadataLine(song, "<歌曲名>"))
    }

    @Test
    fun emptyLyricsStayEmptyUnlessFallbackIsEnabled() {
        assertSame(emptyList<LyricLine>(), emptyList<LyricLine>().withOpeningMetadataLine(song, "<歌曲名>"))
        val fallback = emptyList<LyricLine>().withOpeningMetadataLine(
            song,
            "<艺术家> - <歌曲名>",
            fallbackWhenEmpty = true
        )
        assertEquals(1, fallback.size)
        assertEquals("Artist - Song", fallback.first().text)
        assertEquals(0L, fallback.first().timeMs)
        assertEquals(180_000L, fallback.first().endMs)
        assertEquals(true, fallback.first().isOpeningMetadata)
    }

    @Test
    fun supportsEveryDocumentedMetadataToken() {
        assertEquals(
            "Song Artist Album Rock 2026 Folder Composer Lyricist Arranger",
            renderOpeningLyricTemplate(
                "<歌曲名> <艺术家> <专辑> <流派> <年份> <文件夹> <作曲家> <作词家> <编曲家>",
                song
            )
        )
    }
}
