package com.ella.music.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeShortcutColumnsTest {
    @Test
    fun portraitUsesFourShortcuts() {
        assertEquals(4, homeShortcutColumnCount(isLandscape = false, shortcutCount = 6))
        assertEquals(4, homeShortcutColumnCount(isLandscape = false, shortcutCount = 12))
    }

    @Test
    fun landscapeSplitsShortcutsIntoTwoRows() {
        assertEquals(3, homeShortcutColumnCount(isLandscape = true, shortcutCount = 6))
        assertEquals(4, homeShortcutColumnCount(isLandscape = true, shortcutCount = 7))
        assertEquals(1, homeShortcutColumnCount(isLandscape = true, shortcutCount = 1))
        assertEquals(1, homeShortcutColumnCount(isLandscape = true, shortcutCount = 0))
    }
}
