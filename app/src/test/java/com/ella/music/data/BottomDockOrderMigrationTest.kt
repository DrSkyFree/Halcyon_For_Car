package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 底栏页签顺序迁移：设置从第 3 位移到搜索之后。
 * 存量设备 DataStore 里保存的是旧默认串，读取时一次性迁移；
 * 用户自定义过的顺序保持不变。
 */
class BottomDockOrderMigrationTest {

    @Test
    fun `legacy default order migrates to the new default order`() {
        assertEquals(
            SettingsManager.DEFAULT_BOTTOM_DOCK_ITEMS,
            SettingsManager.migrateBottomDockItemsOrder(SettingsManager.LEGACY_DEFAULT_BOTTOM_DOCK_ITEMS)
        )
        assertEquals(
            "home,library,playlists,search,settings",
            SettingsManager.migrateBottomDockItemsOrder(SettingsManager.LEGACY_DEFAULT_BOTTOM_DOCK_ITEMS)
        )
    }

    @Test
    fun `custom orders are not rewritten`() {
        val custom = "library,home,settings,search,playlists"
        assertEquals(custom, SettingsManager.migrateBottomDockItemsOrder(custom))
        assertEquals("playlists,search,settings", SettingsManager.migrateBottomDockItemsOrder("playlists,search,settings"))
    }

    @Test
    fun `the new default order is not migrated again`() {
        assertEquals(
            SettingsManager.DEFAULT_BOTTOM_DOCK_ITEMS,
            SettingsManager.migrateBottomDockItemsOrder(SettingsManager.DEFAULT_BOTTOM_DOCK_ITEMS)
        )
    }

    @Test
    fun `a missing stored value falls back to the new default order`() {
        assertEquals(
            SettingsManager.DEFAULT_BOTTOM_DOCK_ITEMS,
            SettingsManager.migrateBottomDockItemsOrder(null)
        )
    }

    @Test
    fun `normalization itself keeps the legacy string untouched`() {
        // 迁移只发生在读取层，normalizeBottomDockItems 不做顺序改写。
        assertEquals(
            "home,library,settings,playlists,search",
            SettingsManager.normalizeBottomDockItems("home,library,settings,playlists,search")
        )
    }
}
