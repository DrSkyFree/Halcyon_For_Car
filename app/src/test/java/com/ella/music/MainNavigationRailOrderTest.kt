package com.ella.music

import com.ella.music.ui.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Test

/** 侧边栏页签顺序：独立搜索项要排在「设置」之前。 */
class MainNavigationRailOrderTest {

    private val home = Screen.Home.route
    private val library = Screen.Library.route
    private val playlists = Screen.Playlists.createRoute(fromDock = true)
    private val settings = Screen.Settings.createRoute(fromDock = true)
    private val search = Screen.LibrarySearch.createRoute()

    @Test fun mergedSearchNeedsNoExtraEntry() {
        assertEquals(-1, railSearchInsertIndex(listOf(home, library, playlists, search, settings), mergeSearch = true))
    }

    @Test fun unmergedSearchGoesBeforeSettings() {
        assertEquals(3, railSearchInsertIndex(listOf(home, library, playlists, settings), mergeSearch = false))
    }

    @Test fun unmergedSearchGoesLastWithoutSettings() {
        assertEquals(3, railSearchInsertIndex(listOf(home, library, playlists), mergeSearch = false))
    }

    @Test fun searchAlreadyInTabsNeedsNoExtraEntry() {
        assertEquals(-1, railSearchInsertIndex(listOf(home, library, search, settings), mergeSearch = false))
    }
}
