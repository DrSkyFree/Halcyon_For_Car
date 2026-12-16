package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTileMigrationTest {
    @Test fun migrationKeepsVisibleOrderInOneShortcutList() {
        // 0.2.33：首页功能块下线，所有磁贴都在同一排快捷按钮里。
        // 迁移不再按数量把磁贴切成两半，否则后半段（含「我喜欢」）会直接消失。
        val order = "folder,album,artist,recent_playback,playlist,poster_wall"
        val shortcuts = migratedHomeItems(order, "").split(',')
        assertEquals(listOf("album", "artist", "recent_playback", "playlist", "favorites", "folder_tree"), shortcuts)
        assertFalse("folder" in shortcuts)
        // 海报墙已下线，旧存档里的 poster_wall 不会再回到磁贴集合。
        assertFalse("poster_wall" in shortcuts)
    }

    @Test fun hiddenTilesAreDroppedDuringMigration() {
        val order = "folder,album,artist,recent_playback,playlist,poster_wall"
        val shortcuts = migratedHomeItems(order, "album").split(',')
        assertEquals(listOf("artist", "recent_playback", "playlist", "favorites", "folder_tree"), shortcuts)
        assertFalse("album" in shortcuts)
    }

    @Test fun everyDefaultTileSurvivesMigration() {
        val order = SettingsManager.DEFAULT_HOME_LIBRARY_TILE_ORDER
        // 默认磁贴必须一个不少地出现在快捷按钮里，「我喜欢」不再会消失。
        assertEquals(order.split(','), migratedHomeItems(order, "").split(','))
        assertTrue("favorites" in migratedHomeItems(order, "").split(','))
    }

    @Test fun matchingDoesNotAcceptAnotherSingerWithSimilarName() {
        assertTrue(artistImageNameMatches("周杰伦", "周杰伦 (Jay Chou)"))
        assertTrue(artistImageNameMatches("JAY", "jay"))
        assertFalse(artistImageNameMatches("Jay", "Jay Sean"))
        assertFalse(artistImageNameMatches("", ""))
    }
}
