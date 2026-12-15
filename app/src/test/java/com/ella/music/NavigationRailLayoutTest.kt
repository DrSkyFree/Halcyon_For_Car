package com.ella.music

import com.ella.music.data.BottomBarStyle
import org.junit.Assert.*
import org.junit.Test

/** 纯横屏车机：导航形态只由窗口方向决定。 */
class NavigationRailLayoutTest {
    @Test fun landscapeWindowsUseTheRail() {
        listOf(BottomBarStyle.Floating, BottomBarStyle.LiquidGlass, BottomBarStyle.FloatingPill).forEach {
            assertTrue(useNavigationRail(it, 1280f, 800f, true))
            assertTrue(useNavigationRail(it, 1920f, 720f, false))
        }
    }

    @Test fun portraitOrUnmeasuredWindowsKeepBottomNavigation() {
        assertFalse(useNavigationRail(BottomBarStyle.LiquidGlass, 800f, 1280f, true))
        assertFalse(useNavigationRail(BottomBarStyle.FloatingPill, 412f, 915f, false))
        assertFalse(useNavigationRail(BottomBarStyle.FloatingPill, 0f, 0f, false))
    }
}
