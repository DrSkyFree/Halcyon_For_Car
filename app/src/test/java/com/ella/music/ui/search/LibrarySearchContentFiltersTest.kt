package com.ella.music.ui.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchContentFiltersTest {
    @Test
    fun noLyricsFilterMatchesOnlySongsWithoutLyrics() {
        val noLyrics = LibrarySearchContentFlags(
            hasLyrics = false,
            hasTtmlLyrics = false
        )
        assertTrue(noLyrics.matches(LibrarySearchContentFilters(noLyrics = true)))
        assertFalse(
            noLyrics.copy(hasLyrics = true).matches(LibrarySearchContentFilters(noLyrics = true))
        )
    }

    @Test
    fun ttmlLyricsFilterMatchesOnlySongsWithTtmlLyrics() {
        val song = LibrarySearchContentFlags(
            hasLyrics = true,
            hasTtmlLyrics = true
        )
        assertTrue(song.matches(LibrarySearchContentFilters(ttmlLyrics = true)))
        assertFalse(
            song.copy(hasTtmlLyrics = false).matches(LibrarySearchContentFilters(ttmlLyrics = true))
        )
    }
}
