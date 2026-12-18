package com.ella.music.data.lyrics.online

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** 在线歌词编排器单测：逐源门控、命中即停、LRCLIB 兜底。 */
class OnlineLyricsFetcherTest {

    /** 三大源全部关闭的编排器（模拟「在线总开关关闭」时调用方不会进入，这里验证源级门控）。 */
    private fun allSourcesOff(probe: MutableList<String>): OnlineLyricsFetcher {
        val lrclib = object : LrclibClient(isEnabled = { false }) {}
        return OnlineLyricsFetcher(
            lrclibClient = lrclib,
            neteaseClient = NeteaseClient(isEnabled = { false }),
            qqMusicClient = QqMusicClient(isEnabled = { false }),
            kugouClient = KugouClient(isEnabled = { false }),
            onEvent = { probe.add(it.stage + ":" + it.source) }
        )
    }

    @Test
    fun allSourcesDisabled_makesNoSearchAndReturnsNull() = runBlocking {
        val probe = mutableListOf<String>()
        val fetcher = allSourcesOff(probe)
        val result = fetcher.fetch("Imagine", "John Lennon", "Mind Games", 183_000)
        assertNull(result)
        // 任一联网源的搜索/取词都不应被触发（rank 阶段仍会走，但不触网）
        assertFalse("不应发起任何在线搜索，实际: $probe", probe.any { it.startsWith("search:") || it.startsWith("fetch:") })
        assertFalse("不应触达 LRCLIB 兜底", probe.any { it.startsWith("lrclib:") })
    }

    @Test
    fun lrclibFallback_hitsAndStops() = runBlocking {
        val probe = mutableListOf<String>()
        val lrclib = object : LrclibClient(isEnabled = { true }) {
            override suspend fun fetch(title: String, artist: String, durationMs: Long): String? {
                probe.add("lrclib")
                return "[00:01.00]Imagine all the people"
            }
        }
        val fetcher = OnlineLyricsFetcher(
            lrclibClient = lrclib,
            neteaseClient = NeteaseClient(isEnabled = { false }),
            qqMusicClient = QqMusicClient(isEnabled = { false }),
            kugouClient = KugouClient(isEnabled = { false }),
            onEvent = { probe.add(it.stage + ":" + it.source) }
        )
        val result = fetcher.fetch("Imagine", "John Lennon", "", 183_000)
        assertNotNull(result)
        assertEquals("lrclib", result!!.source)
        assertTrue(result.lines.isNotEmpty())
        // 三大源关闭，只有 LRCLIB 被调用（阶段事件已上报 lrclib 兜底）
        assertTrue("应有 LRCLIB 兜底事件，实际: $probe", probe.any { it.startsWith("lrclib") })
        assertFalse("三大源不应触发搜索", probe.any { it.startsWith("search:") })
    }

    @Test
    fun lrclibDisabled_evenFallbackReturnsNull() = runBlocking {
        val probe = mutableListOf<String>()
        val lrclib = object : LrclibClient(isEnabled = { false }) {
            override suspend fun fetch(title: String, artist: String, durationMs: Long): String? {
                probe.add("lrclib-should-not-run")
                return "[00:00.00]x"
            }
        }
        val fetcher = OnlineLyricsFetcher(
            lrclibClient = lrclib,
            neteaseClient = NeteaseClient(isEnabled = { false }),
            qqMusicClient = QqMusicClient(isEnabled = { false }),
            kugouClient = KugouClient(isEnabled = { false }),
            onEvent = { probe.add(it.stage + ":" + it.source) }
        )
        // 三大源默认真实实现会尝试网络；断言 LRCLIB 兜底在开关关闭时绝对不触发即可
        val result = fetcher.fetch("zzz-unlikely-title-xyz", "no-artist", "", 0)
        assertFalse("LRCLIB 开关关闭时不得调用", probe.contains("lrclib-should-not-run"))
        assertFalse("LRCLIB 开关关闭时不得上报兜底事件", probe.any { it.startsWith("lrclib") })
        assertNull(result)
    }
}
