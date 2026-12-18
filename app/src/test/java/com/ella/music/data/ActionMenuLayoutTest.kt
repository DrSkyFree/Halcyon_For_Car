package com.ella.music.data

import com.ella.music.data.model.Song
import com.ella.music.data.model.isNeteaseStream
import com.ella.music.ui.components.parseSongDateTime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionMenuLayoutTest {
    private val defaults = listOf("a", "b", "c")
    @Test
    fun `saved order and hidden actions stay independent`() {
        val layout = ActionMenuLayout.parse("c,a,b;b", defaults)
        assertEquals(listOf("c", "a", "b"), layout.order)
        assertEquals(listOf("c", "a"), layout.visibleIds(defaults))
    }

    @Test
    fun `new actions are appended without reviving hidden actions`() {
        val layout = ActionMenuLayout.parse("b,a;a", defaults)
        assertEquals(listOf("b", "a", "c"), layout.order)
        assertTrue("a" in layout.hidden)
        assertFalse("c" in layout.hidden)
    }

    @Test
    fun `layout serialization round trips`() {
        val original = ActionMenuLayout(listOf("c", "a", "b"), setOf("a", "c"))
        assertEquals(original, ActionMenuLayout.parse(original.serialize(), defaults))
    }

    @Test
    fun songInfoAndQueueLayoutsKeepHiddenFields() {
        // 车机版裁剪：歌曲信息只保留 7 项，已下线字段不再属于可见集合。
        val info = ActionMenuLayout.parse(
            "${ActionMenuIds.SONG_INFO_TITLE},${ActionMenuIds.SONG_INFO_ARTIST};${ActionMenuIds.SONG_INFO_PATH}",
            ActionMenuIds.songInfoDefaults
        )
        assertEquals(ActionMenuIds.SONG_INFO_TITLE, info.order.first())
        assertTrue(ActionMenuIds.SONG_INFO_TITLE in info.visibleIds(ActionMenuIds.songInfoDefaults))
        assertFalse(ActionMenuIds.SONG_INFO_PATH in info.visibleIds(ActionMenuIds.songInfoDefaults))

        val queue = ActionMenuLayout.parse(
            "${ActionMenuIds.QUEUE_CLEAR},${ActionMenuIds.QUEUE_LOCK};${ActionMenuIds.QUEUE_SHUFFLE}",
            ActionMenuIds.queueToolbarDefaults
        )
        assertEquals(ActionMenuIds.QUEUE_CLEAR, queue.order.first())
        assertTrue(ActionMenuIds.QUEUE_SHUFFLE in queue.hidden)
    }

    @Test
    fun songInfoKeepsOnlyTheSevenCarItems() {
        // 车机版裁剪：歌曲、艺术家、专辑、格式、比特率、大小、文件名。
        assertEquals(
            listOf(
                ActionMenuIds.SONG_INFO_TITLE,
                ActionMenuIds.SONG_INFO_ARTIST,
                ActionMenuIds.SONG_INFO_ALBUM,
                ActionMenuIds.SONG_INFO_FORMAT,
                ActionMenuIds.SONG_INFO_BITRATE,
                ActionMenuIds.SONG_INFO_SIZE,
                ActionMenuIds.SONG_INFO_FILE_NAME
            ),
            ActionMenuIds.songInfoDefaults
        )
        listOf(
            ActionMenuIds.SONG_INFO_ALBUM_ARTIST, ActionMenuIds.SONG_INFO_GENRE,
            ActionMenuIds.SONG_INFO_YEAR, ActionMenuIds.SONG_INFO_COMPOSER,
            ActionMenuIds.SONG_INFO_ARRANGER, ActionMenuIds.SONG_INFO_LYRICIST,
            ActionMenuIds.SONG_INFO_PRODUCER, ActionMenuIds.SONG_INFO_COPYRIGHT,
            ActionMenuIds.SONG_INFO_LANGUAGE, ActionMenuIds.SONG_INFO_CUSTOM,
            ActionMenuIds.SONG_INFO_COMMENT, ActionMenuIds.SONG_INFO_NETEASE,
            ActionMenuIds.SONG_INFO_DURATION, ActionMenuIds.SONG_INFO_PLAY_COUNT,
            ActionMenuIds.SONG_INFO_LISTENED, ActionMenuIds.SONG_INFO_LAST_PLAYED,
            ActionMenuIds.SONG_INFO_MODIFIED, ActionMenuIds.SONG_INFO_ADDED,
            ActionMenuIds.SONG_INFO_PATH, ActionMenuIds.SONG_INFO_DIRECTORY,
            ActionMenuIds.SONG_INFO_MEDIA_INFO
        ).forEach { id ->
            assertFalse(id, id in ActionMenuIds.songInfoDefaults)
        }
    }

    @Test
    fun listMenuDropsPlayNextAndPlayerMenuKeepsTenItems() {
        // 车机版裁剪：列表操作菜单去掉「下一首播放」；
        // 播放页/队列的「更多操作」只保留 10 项。
        assertFalse(ActionMenuIds.PLAY_NEXT in ActionMenuIds.listDefaults)
        val kept = setOf(
            ActionMenuIds.EQUALIZER, ActionMenuIds.ADD_TO_PLAYLIST,
            ActionMenuIds.ADD_TO_QUEUE, ActionMenuIds.INFO,
            ActionMenuIds.AUDIO_OUTPUT, ActionMenuIds.LYRICS_DISPLAY,
            ActionMenuIds.MINI_LYRICS_STYLE, ActionMenuIds.VISUALIZER,
            ActionMenuIds.LYRIC_OFFSET, ActionMenuIds.DELETE
        )
        assertEquals(kept, ActionMenuIds.playerActionMenuDefaults.toSet())
        kept.forEach { id ->
            assertTrue(id, id in ActionMenuIds.playerShortcutCatalog)
        }
        listOf(
            ActionMenuIds.SPEED, ActionMenuIds.TIMER, ActionMenuIds.SHARE,
            ActionMenuIds.CASTING, ActionMenuIds.AB_REPEAT, ActionMenuIds.LYRIC_TIMING,
            ActionMenuIds.LANDSCAPE, ActionMenuIds.KEEP_SCREEN_ON,
            ActionMenuIds.DOWNLOAD, ActionMenuIds.LYRIC_THEATER,
            ActionMenuIds.PLAY_NEXT
        ).forEach { id ->
            assertFalse(id, id in ActionMenuIds.playerActionMenuDefaults)
        }
    }

    @Test
    fun songInfoCreditsAreDroppedFromOlderSavedLayouts() {
        // 车机版裁剪：制作人/版权/语言/自定义字段等条目已下线，
        // 旧备份里残留的这些 id 不会再出现在可见集合中。
        val dropped = setOf(
            ActionMenuIds.SONG_INFO_PRODUCER,
            ActionMenuIds.SONG_INFO_COPYRIGHT,
            ActionMenuIds.SONG_INFO_LANGUAGE,
            ActionMenuIds.SONG_INFO_CUSTOM
        )
        val saved = ActionMenuIds.songInfoDefaults
        val layout = ActionMenuLayout.parse(saved.joinToString(",") + ";", ActionMenuIds.songInfoDefaults)
        val visible = layout.visibleIds(ActionMenuIds.songInfoDefaults)
        assertFalse(dropped.any { it in visible })
        assertEquals(ActionMenuIds.songInfoDefaults.size, visible.size)
    }

    @Test
    fun songModifiedTimeParsesTheDisplayedFormat() {
        val parsed = parseSongDateTime("2026-08-26 06:30:15")
        assertTrue(parsed != null && parsed > 0L)
        assertEquals(null, parseSongDateTime("not-a-date"))
    }

    @Test
    fun `mini lyrics style action is inserted beside lyrics display for an existing saved layout`() {
        val playerDefaults = listOf(
            ActionMenuIds.ADD_TO_QUEUE,
            ActionMenuIds.LYRICS_DISPLAY,
            ActionMenuIds.MINI_LYRICS_STYLE,
            ActionMenuIds.VISUALIZER
        )
        val layout = ActionMenuLayout.parse(
            "${ActionMenuIds.ADD_TO_QUEUE},${ActionMenuIds.LYRICS_DISPLAY},${ActionMenuIds.VISUALIZER};",
            playerDefaults
        )

        assertEquals(
            listOf(
                ActionMenuIds.ADD_TO_QUEUE,
                ActionMenuIds.LYRICS_DISPLAY,
                ActionMenuIds.MINI_LYRICS_STYLE,
                ActionMenuIds.VISUALIZER
            ),
            layout.order
        )
    }

    @Test
    fun `local file only actions are hidden for netease streams only`() {
        val stream = song(path = "halcyon-netease://song/123", onlineSource = "netease")
        val downloaded = song(path = "/storage/emulated/0/Music/Halcyon/a.flac", onlineSource = "netease")
        val downloadedContent = song(path = "content://media/external/audio/media/9", onlineSource = "netease")
        val local = song(path = "/storage/emulated/0/Music/a.flac")

        assertTrue(stream.isNeteaseStream())
        assertFalse(downloaded.isNeteaseStream())
        assertFalse(downloadedContent.isNeteaseStream())
        assertFalse(local.isNeteaseStream())

        // 车机版裁剪：标签编辑与评分已整体下线，只剩打轴需要本地文件。
        val gated = listOf(
            ActionMenuIds.LYRIC_TIMING
        )
        gated.forEach { id ->
            assertFalse(id, ActionMenuIds.isAvailableFor(id, stream))
            assertTrue(id, ActionMenuIds.isAvailableFor(id, downloaded))
            assertTrue(id, ActionMenuIds.isAvailableFor(id, local))
            assertTrue(id, ActionMenuIds.isAvailableFor(id, null))
        }
        listOf(ActionMenuIds.SHARE, ActionMenuIds.DOWNLOAD, ActionMenuIds.INFO).forEach { id ->
            assertTrue(id, ActionMenuIds.isAvailableFor(id, stream))
        }
    }

    private fun song(path: String, onlineSource: String = "") = Song(
        id = 1L, title = "t", artist = "a", album = "al", albumId = 1L, duration = 1000L,
        path = path, fileName = "t", onlineSource = onlineSource
    )

    @Test
    fun listDefaultsIncludesRemoveFromRecentPlayback() {
        // #653 rewrite: single/clear recent actions collapsed into remove_from_recent_playback.
        assertTrue(ActionMenuIds.REMOVE_FROM_RECENT_PLAYBACK in ActionMenuIds.listDefaults)
        assertTrue(ActionMenuIds.DELETE_SINGLE_RECENT_PLAYBACK !in ActionMenuIds.listDefaults)
        assertTrue(ActionMenuIds.CLEAR_RECENT_PLAYBACK !in ActionMenuIds.listDefaults)
    }
}
