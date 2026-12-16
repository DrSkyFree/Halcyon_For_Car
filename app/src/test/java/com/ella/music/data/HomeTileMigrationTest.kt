package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTileMigrationTest {
    @Test fun migrationKeepsVisibleOrderAndSeparatesGroups() {
        // 「文件夹」磁贴已下线，迁移时不在有效磁贴集合里的 id 会被丢弃。
        val order = "folder,album,artist,recent_playback,playlist,poster_wall"
        val shortcuts = migratedHomeItems(order, "", true).split(',')
        val features = migratedHomeItems(order, "", false).split(',')
        assertEquals(listOf("album", "artist", "recent_playback", "playlist"), shortcuts)
        assertEquals(listOf("favorites", "folder_tree"), features)
        assertTrue(shortcuts.intersect(features.toSet()).isEmpty())
        assertFalse("folder" in shortcuts)
        // 海报墙已下线，旧存档里的 poster_wall 不会再回到磁贴集合。
        assertFalse("poster_wall" in shortcuts)
        assertFalse("poster_wall" in features)
    }

    @Test fun hiddenTilesAreDroppedDuringMigration() {
        val order = "folder,album,artist,recent_playback,playlist,poster_wall"
        val shortcuts = migratedHomeItems(order, "album", true).split(',')
        val features = migratedHomeItems(order, "album", false).split(',')
        assertEquals(listOf("artist", "recent_playback", "playlist", "favorites"), shortcuts)
        assertFalse("album" in shortcuts)
        assertFalse("album" in features)
    }

    @Test fun tabletsDefaultToEightShortcutsWhilePhonesKeepFour() {
        val order = SettingsManager.DEFAULT_HOME_LIBRARY_TILE_ORDER
        assertEquals(4, defaultHomeShortcutCount(599))
        assertEquals(8, defaultHomeShortcutCount(600))
        val shortcuts = migratedHomeItems(order, "", true, defaultHomeShortcutCount(800)).split(',')
        val features = migratedHomeItems(order, "", false, defaultHomeShortcutCount(800)).split(',')
        assertEquals(order.split(',').take(8), shortcuts)
        assertTrue(shortcuts.intersect(features.toSet()).isEmpty())
        assertEquals(4, migratedHomeItems(order, "", true).split(',').size)
    }

    @Test fun matchingDoesNotAcceptAnotherSingerWithSimilarName() {
        assertTrue(artistImageNameMatches("周杰伦", "周杰伦 (Jay Chou)"))
        assertTrue(artistImageNameMatches("JAY", "jay"))
        assertFalse(artistImageNameMatches("Jay", "Jay Sean"))
        assertFalse(artistImageNameMatches("", ""))
    }
}
