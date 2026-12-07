package com.ella.music.ui.settings

import android.app.Application
import androidx.datastore.preferences.core.edit
import com.ella.music.data.dataStore
import com.ella.music.data.SettingsManager
import com.ella.music.data.ActionMenuLayout
import com.ella.music.data.ActionMenuIds

import com.ella.music.ui.folder.FolderDisplaySettings
import com.ella.music.ui.folder.FolderDisplayStore
import com.ella.music.ui.about.UpdateChannelPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Before
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SettingsBackupRoundTripTest {
    @Before @After
    fun clearSettingsSingletonBetweenApplications() {
        SettingsManager::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        FolderDisplayStore.state = null
    }
    @Test @Config(qualifiers = "sw800dp-w1280dp-h800dp-land")
    fun tabletDefaultsAndExplicitShortcutChoicesDeduplicateFeatureBlocks() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        context.dataStore.edit { it.clear() }
        val settings = SettingsManager.getInstance(context)
        val defaultShortcuts = settings.homeShortcutItems.first().split(',')
        // 默认磁贴已随「文件夹 / 文件夹歌单 / 内置分类」下线而收敛为 6 项。
        assertEquals(SettingsManager.DEFAULT_HOME_LIBRARY_TILE_ORDER.split(',').size, defaultShortcuts.size)
        org.junit.Assert.assertTrue(defaultShortcuts.intersect(settings.homeFeatureItems.first().split(',').toSet()).isEmpty())
        settings.setHomeShortcutItems("artist,genre,year")
        settings.setHomeFeatureItems("artist,album,genre,year,composer")
        assertEquals("album,composer", settings.homeFeatureItems.first())
        val backup = settings.exportSettingsJson()
        settings.setHomeShortcutItems("album")
        settings.restoreSettingsJson(backup)
        assertEquals("artist,genre,year", settings.homeShortcutItems.first())
        assertEquals("album,composer", settings.homeFeatureItems.first())
        settings.setHomeShortcutItems("artist")
        assertEquals("album,genre,year,composer", settings.homeFeatureItems.first())
    }

    @Test fun customCategoryRenameDeleteAndLibraryOnlyRestoreMaintainHomeEntries() = runBlocking {
        val settings = SettingsManager.getInstance(RuntimeEnvironment.getApplication())
        val category = com.ella.music.data.CustomMetadataCategory("编曲家", "ARRANGER")
        settings.setCustomMetadataCategories(listOf(category))
        settings.setHomeFeatureItems("genre,${category.type},year")
        settings.setCustomMetadataCategories(listOf(category.copy(name = "Arrangers")))
        assertEquals("genre,${category.type},year", settings.homeFeatureItems.first())
        val backup = settings.exportSettingsJson().filterBackupSettings(setOf(BackupType.LibraryAndScan))
        assertEquals(BackupType.LibraryAndScan, "custom_metadata_categories".backupType())
        settings.setCustomMetadataCategories(emptyList())
        assertEquals("genre,year", settings.homeFeatureItems.first())
        settings.restoreSettingsJson(backup)
        assertEquals(listOf(category.copy(name = "Arrangers")), settings.customMetadataCategories.first())
        assertEquals("genre,year,${category.type}", settings.homeFeatureItems.first())
    }

    @Test fun legacySearchCategoriesDropRemovedFolderScopesAfterRestore() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val settings = SettingsManager.getInstance(context)
        context.dataStore.edit { prefs ->
            prefs[SettingsManager.KEY_SEARCH_ALL_CATEGORY_TYPES] = "genre,year"
            prefs.remove(SettingsManager.KEY_SEARCH_ALL_CATEGORY_TYPES_VERSION)
        }
        // 「文件夹」与「文件夹歌单」已下线，旧值不再被补回。
        assertEquals(setOf("genre", "year"), settings.searchAllCategoryTypes.first())
        settings.setSearchAllCategoryTypeEnabled("genre", false)
        assertEquals(setOf("year"), settings.searchAllCategoryTypes.first())
        val backup = settings.exportSettingsJson()
        settings.setSearchAllCategoryTypeEnabled("genre", true)
        settings.restoreSettingsJson(backup)
        assertEquals(setOf("year"), settings.searchAllCategoryTypes.first())
        settings.restoreSettingsJson(org.json.JSONObject().put("search_all_category_types", "folder,genre"))
        assertEquals(setOf("genre"), settings.searchAllCategoryTypes.first())
    }
    @Test fun newExportStackAndWebDavPreferencesSurviveSettingsRoundTrip() = runBlocking {
        val settings = SettingsManager.getInstance(RuntimeEnvironment.getApplication())
        settings.setArtistImageSaveLocation("content://artist-directory")
        settings.setPosterWallStacked(true)
        settings.setPosterWallSource("library")
        val posters = (0 until 15).map { index ->
            com.ella.music.ui.poster.PosterWallItem(
                com.ella.music.data.model.Song(index.toLong(), "Song $index", "Artist", "Album", 0, 1000, "/$index", "$index"), index, "$index")
        }
        var layout = com.ella.music.ui.poster.PosterStackLayout.resolve(posters, "")
        for (key in (3..9).map(Int::toString)) layout = layout.move(key, "0")!!
        assertEquals(10, layout.members("0").size)
        assertEquals(null, layout.move("10", "0"))
        // A full group still accepts ordering changes, including insertion at the bottom.
        layout = layout.move("0", layout.members("0").last())!!
        assertEquals("0", layout.members("0").last())
        val bottom = layout.members("0").first()
        layout = layout.move("0", bottom, before = true)!!
        assertEquals(listOf("0", bottom), layout.members("0").take(2))
        layout = layout.move("2", "0")!!
        assertEquals(listOf("0", "2", bottom), layout.members("0").take(3))
        assertEquals(null, layout.move("2", "0"))
        assertEquals(15, layout.groups.flatten().distinct().size)
        assertEquals(null, layout.move("10", "0", before = true))
        settings.setPosterWallStackLayout("local:library", layout.encode())
        settings.setSpectrumViewerId("ask_each_time")
        settings.setWebDavBackupUrl("https://dav.example.com/backup")
        settings.setWebDavBackupPath("/music")
        settings.setWebDavBackupCredentials("listener", "secret")
        val backup = settings.exportSettingsJson()
        settings.setArtistImageSaveLocation("default")
        settings.setPosterWallStacked(false)
        settings.setPosterWallSource("queue")
        settings.setPosterWallStackLayout("local:library", "[]")
        settings.setSpectrumViewerId("aspect_pro")
        settings.setWebDavBackupUrl("")
        settings.setWebDavBackupPath("")
        settings.setWebDavBackupCredentials("", "")
        settings.restoreSettingsJson(backup)
        assertEquals("content://artist-directory", settings.artistImageSaveLocation.first())
        assertEquals(true, settings.posterWallStacked.first())
        assertEquals("library", settings.posterWallSource.first())
        val restored = org.json.JSONObject(settings.posterWallStackLayouts.first())
        val grouped = com.ella.music.ui.poster.PosterStackLayout.resolve(posters.reversed(), restored.getJSONArray("local:library").toString())
        assertEquals(layout, grouped)
        assertEquals(posters.map { it.stackKey }.toSet(), grouped.groups.flatten().toSet())
        assertEquals("ask_each_time", settings.spectrumViewerId.first())
        assertEquals("https://dav.example.com/backup", settings.webDavBackupUrl.first())
        assertEquals("/music", settings.webDavBackupPath.first())
        assertEquals("listener", settings.webDavBackupUsername.first())
        // WebDAV 备份凭据沿用上游行为随设置备份一起导出（换机后可直接恢复），这里锁定该行为。
        assertEquals("secret", backup.getString("webdav_backup_password"))
        assertEquals("secret", settings.webDavBackupPassword.first())
        val onlineBackup = backup.filterBackupSettings(setOf(BackupType.OnlineSources))
        assertEquals("https://dav.example.com/backup", onlineBackup.getString("webdav_backup_url"))
        assertEquals(false, backup.filterBackupSettings(setOf(BackupType.Personalization)).has("webdav_backup_url"))
    }
    @Test fun incompatibleValuesDoNotEraseCompatiblePreferences() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val settings = SettingsManager.getInstance(context)
        settings.setPlayerMiniLyricScale(137)
        settings.setPlayerActionMenuLayout("song_info,poster_wall;speed")
        settings.restoreSettingsJson(org.json.JSONObject()
            .put("player_mini_lyric_scale", "invalid")
            .put("player_action_menu_layout", org.json.JSONArray())
            .put("player_mini_lyric_primary_size", 28))
        assertEquals(137, settings.playerMiniLyricScale.first())
        assertEquals("song_info,poster_wall;speed", settings.playerActionMenuLayout.first())
        assertEquals(28, settings.playerMiniLyricPrimarySize.first())
    }
    @Test fun jsonRestoresActionOrderAndAllMiniLyricValues() = roundTrip(false)
    @Test fun zipRestoresActionOrderAndAllMiniLyricValues() = roundTrip(true)

    private fun roundTrip(zip: Boolean) = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val settings = SettingsManager.getInstance(context)
        val layout = ActionMenuLayout(ActionMenuIds.playerActionMenuDefaults.reversed(), setOf(ActionMenuIds.SPEED)).serialize()
        settings.setPlayerActionMenuLayout(layout)
        settings.setPlayerMiniLyricScale(137)
        settings.setPlayerMiniLyricPrimarySize(28)
        settings.setPlayerMiniLyricSecondarySize(21)
        settings.setPlayerMiniLyricLineSpacing(24)
        settings.setPlayerMiniLyricTextAlign(2)
        settings.setReplayGainPreampDb(2.35f)
        settings.setAppleMusicLyricsWordLift(false)
        settings.setArtistImageRegion("zh")
        FolderDisplayStore.update(context, FolderDisplaySettings(85, 35))
        UpdateChannelPreferences.setIncludesPrereleases(context, true)
        context.getSharedPreferences("playback_widget", 0).edit().putBoolean("safe_layout", true).apply()
        val customCategories = listOf(com.ella.music.data.CustomMetadataCategory("编曲家", "ARRANGER"),
            com.ella.music.data.CustomMetadataCategory("情绪", "MOOD"))
        settings.setCustomMetadataCategories(customCategories)
        val customOrder = "${customCategories[1].type},genre,${customCategories[0].type}"
        settings.setHomeFeatureItems(customOrder)
        settings.setPinned("category:${customCategories[0].type}", "Artist A", true)
        val types = setOf(BackupType.Personalization, BackupType.OnlineSources, BackupType.LibraryAndScan)
        val file = if (zip) buildApplicationBackupZipFile(context, types) else {
            File.createTempFile("settings-backup-", ".json", context.cacheDir).apply {
                writeText(buildApplicationBackupJson(context, types).toString(), Charsets.UTF_8)
            }
        }
        try {
            settings.setCustomMetadataCategories(emptyList())
            settings.setHomeFeatureItems("genre")
            settings.setPinned("category:${customCategories[0].type}", "Artist A", false)
            settings.setPlayerActionMenuLayout("")
            settings.setPlayerMiniLyricScale(100)
            settings.setPlayerMiniLyricPrimarySize(19)
            settings.setPlayerMiniLyricSecondarySize(14)
            settings.setPlayerMiniLyricLineSpacing(7)
            settings.setPlayerMiniLyricTextAlign(0)
            settings.setReplayGainPreampDb(0f)
            settings.setArtistImageRegion("en")
            FolderDisplayStore.update(context, FolderDisplaySettings())
            UpdateChannelPreferences.setIncludesPrereleases(context, false)
            context.getSharedPreferences("playback_widget", 0).edit().putBoolean("safe_layout", false).apply()
            val backup = readApplicationBackupFile(context, file)
            restoreApplicationBackup(context, backup, types)
            assertEquals(customCategories, settings.customMetadataCategories.first())
            assertEquals(customOrder, settings.homeFeatureItems.first())
            assertEquals(listOf("Artist A"), settings.pinnedKeysFlow("category:${customCategories[0].type}").first())
            assertEquals(layout, settings.playerActionMenuLayout.first())
            assertEquals(137, settings.playerMiniLyricScale.first())
            assertEquals(28, settings.playerMiniLyricPrimarySize.first())
            assertEquals(21, settings.playerMiniLyricSecondarySize.first())
            assertEquals(24, settings.playerMiniLyricLineSpacing.first())
            assertEquals(2, settings.playerMiniLyricTextAlign.first())
            assertEquals(2.35f, settings.replayGainPreampDb.first(), 0.001f)
            assertEquals(false, settings.appleMusicLyricsWordLift.first())
            assertEquals("zh", settings.artistImageRegion.first())
            assertEquals(FolderDisplaySettings(85, 35), FolderDisplayStore.get(context).value)
            assertEquals(true, UpdateChannelPreferences.includesPrereleases(context))
            assertEquals(true, context.getSharedPreferences("playback_widget", 0).getBoolean("safe_layout", false))
        } finally { file.delete() }
    }
}
