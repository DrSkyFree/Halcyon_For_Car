package com.ella.music.ui.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchContentFiltersTest {
    @Test
    fun noLyricsFilterDoesNotRequireDynamicCover() {
        val noLyrics = LibrarySearchContentFlags(
            hasLyrics = false,
            hasTtmlLyrics = false,
            hasDynamicCover = false
        )
        assertTrue(noLyrics.matches(LibrarySearchContentFilters(noLyrics = true)))
        assertFalse(
            noLyrics.copy(hasLyrics = true).matches(LibrarySearchContentFilters(noLyrics = true))
        )
    }

    @Test
    fun dynamicCoverIsOnlyRequiredWhenThatFilterIsOn() {
        val song = LibrarySearchContentFlags(
            hasLyrics = false,
            hasTtmlLyrics = false,
            hasDynamicCover = false
        )
        assertTrue(song.matches(LibrarySearchContentFilters(noLyrics = true)))
        assertFalse(song.matches(LibrarySearchContentFilters(dynamicCover = true)))
    }
}