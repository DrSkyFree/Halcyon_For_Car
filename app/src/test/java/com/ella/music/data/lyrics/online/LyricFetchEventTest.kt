package com.ella.music.data.lyrics.online

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/**
 * 歌词链路分段耗时埋点的单测：保证每个环节都会上报阶段事件，
 * 这样线上才能直接看出卡在搜索、取词还是解析。
 */
class LyricFetchEventTest {

    @Test
    fun eachSourceReportsSearchAndFetchEvents() = runBlocking {
        val events = mutableListOf<LyricFetchEvent>()
        val lrclib = object : LrclibClient(isEnabled = { true }) {
            override suspend fun fetch(title: String, artist: String, durationMs: Long): String? =
                "[00:01.00]Imagine all the people"
        }
        val fetcher = OnlineLyricsFetcher(
            lrclibClient = lrclib,
            neteaseClient = NeteaseClient(isEnabled = { false }),
            qqMusicClient = QqMusicClient(isEnabled = { false }),
            kugouClient = KugouClient(isEnabled = { false })
        )
        val result = fetcher.fetch(
            title = "Imagine",
            artist = "John Lennon",
            album = "Imagine",
            durationMs = 183_000L,
            fileName = "Imagine.mp3",
            eventSink = { events.add(it) }
        )
        assertNotNull(result)
        // 评分阶段一定有事件
        assertTrue("应有 rank 阶段事件，实际: $events", events.any { it.stage == "rank" })
        // 三大源关闭时不应有 search 事件
        assertFalse(events.any { it.stage == "search" })
        // LRCLIB 兜底一定有事件，且带耗时
        val lrclibEvent = events.firstOrNull { it.stage == "lrclib" }
        assertNotNull("应有 lrclib 兜底事件，实际: $events", lrclibEvent)
        assertEquals("lrclib", lrclibEvent!!.source)
        assertTrue("耗时应为非负", lrclibEvent.elapsedMs >= 0L)
    }

    @Test
    fun eventSinkOverridesConstructorCallback() = runBlocking {
        val constructorEvents = mutableListOf<String>()
        val callEvents = mutableListOf<String>()
        val lrclib = object : LrclibClient(isEnabled = { true }) {
            override suspend fun fetch(title: String, artist: String, durationMs: Long): String? =
                "[00:01.00]x"
        }
        val fetcher = OnlineLyricsFetcher(
            lrclibClient = lrclib,
            neteaseClient = NeteaseClient(isEnabled = { false }),
            qqMusicClient = QqMusicClient(isEnabled = { false }),
            kugouClient = KugouClient(isEnabled = { false }),
            onEvent = { constructorEvents.add(it.stage) }
        )
        fetcher.fetch(
            title = "Imagine",
            artist = "John Lennon",
            album = "",
            durationMs = 183_000L,
            eventSink = { callEvents.add(it.stage) }
        )
        assertFalse("调用级回调应覆盖构造级回调", constructorEvents.isNotEmpty())
        assertTrue("调用级回调应收到事件，实际: $callEvents", callEvents.isNotEmpty())
    }
}