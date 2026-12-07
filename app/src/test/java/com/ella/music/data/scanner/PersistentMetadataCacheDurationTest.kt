package com.ella.music.data.scanner

import com.ella.music.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * U 盘歌曲的时长与持久化缓存。
 *
 * 时长只能从标签里读出来；不写进缓存的话，U 盘歌曲每轮扫描都会被判定为
 * 「需要补全」，于是整盘标签被反复重读。
 */
class PersistentMetadataCacheDurationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun song(duration: Long) = Song(
        id = 1L,
        title = "Test Title",
        artist = "Test Artist",
        album = "Test Album",
        albumId = 2L,
        duration = duration,
        path = "/storage/music/test.flac",
        fileName = "test.flac",
        fileSize = 10_000L,
        mimeType = "audio/flac",
        dateAdded = 1000L,
        dateModified = 2000L
    )

    @Test fun durationSurvivesCacheRoundTrip() {
        val file = File(tempFolder.root, "duration_cache.json")
        val cache = PersistentMetadataCache(file, ConcurrentHashMap())
        val enriched = song(180_000L)

        cache.put(enriched)
        assertEquals(180_000L, cache.cachedDuration(enriched))

        val json = PersistentMetadataCache.CachedMetadata.from(enriched).toJson()
        assertEquals(180_000L, json.optLong("duration", 0L))

        val decoded = PersistentMetadataCache.CachedMetadata.fromJson(json)
        assertEquals(180_000L, decoded?.duration)
    }

    @Test fun missingDurationIsReportedAsAbsent() {
        val file = File(tempFolder.root, "duration_cache_missing.json")
        val cache = PersistentMetadataCache(file, ConcurrentHashMap())
        val noDuration = song(0L)
        cache.put(noDuration)
        assertNull(cache.cachedDuration(noDuration))
    }

    @Test fun cachedDurationAvoidsRepeatedEnrichment() {
        val noDuration = song(0L)

        with(TwoStageScanCoordinator) {
            // 缓存里已经有时长：不需要再刷新，避免每轮扫描全量重读 U 盘标签。
            assertFalse(noDuration.needsMetadataPlaceholderRefresh(cachedDurationMs = 180_000L))
            // 缓存里也没有时长：仍然需要补全。
            assertTrue(noDuration.needsMetadataPlaceholderRefresh(cachedDurationMs = null))
            assertTrue(noDuration.needsMetadataPlaceholderRefresh(cachedDurationMs = 0L))
            // 本身有时长的歌曲永远不需要为了时长再刷新。
            assertFalse(song(180_000L).needsMetadataPlaceholderRefresh(cachedDurationMs = null))
        }
    }
}
