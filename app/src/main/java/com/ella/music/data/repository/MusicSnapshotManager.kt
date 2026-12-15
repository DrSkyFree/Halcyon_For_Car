package com.ella.music.data.repository

import android.util.Log
import com.ella.music.data.model.Song
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

/**
 * 曲库搜索文本快照。
 *
 * 车机版已移除评级：这里只保留「搜索文本」一份缓存，避免首屏搜索时逐首读标签。
 */
internal class MusicSnapshotManager(
    private val librarySearchSnapshotFile: File,
    private val searchTextBuilder: (Song) -> String
) {
    private val searchTextCache = ConcurrentHashMap<String, String>()
    @Volatile private var searchSnapshotLoaded = false
    @Volatile private var searchSnapshotDirty = false

    fun getSongSearchText(song: Song): String {
        ensureSearchSnapshotLoaded()
        val key = song.searchSnapshotKey()
        searchTextCache[key]?.let { return it }
        val text = buildSongSearchText(song)
        searchTextCache[key] = text
        searchSnapshotDirty = true
        return text
    }

    fun preloadSearchSnapshot(songs: List<Song>, refreshExisting: Boolean = false) {
        ensureSearchSnapshotLoaded()
        songs.forEach { song ->
            val key = song.searchSnapshotKey()
            if (refreshExisting || !searchTextCache.containsKey(key)) {
                val text = buildSongSearchText(song)
                if (searchTextCache[key] != text) {
                    searchTextCache[key] = text
                    searchSnapshotDirty = true
                }
            }
        }
        saveSearchSnapshot()
    }

    suspend fun songMatchesSearchSnapshot(song: Song, query: String): Boolean {
        val text = getSongSearchText(song)
        return text.contains(query, ignoreCase = true)
    }

    suspend fun filterSongsBySearchSnapshot(songs: List<Song>, query: String): List<Song> {
        if (query.isBlank()) return songs
        return songs.filter { songMatchesSearchSnapshot(it, query) }
    }

    fun clearCache() {
        searchTextCache.clear()
        searchSnapshotLoaded = false
        searchSnapshotDirty = false
    }

    fun clearLibraryCache() {
        searchTextCache.clear()
        searchSnapshotLoaded = true
        searchSnapshotDirty = false
        if (librarySearchSnapshotFile.exists()) librarySearchSnapshotFile.delete()
    }

    fun clearMetadataCache(song: Song) {
        ensureSearchSnapshotLoaded()
        searchTextCache.keys.removeAll { it == song.searchSnapshotKey() }
        searchSnapshotDirty = true
        saveSearchSnapshot()
    }

    fun saveAll() {
        saveSearchSnapshot()
    }

    private fun buildSongSearchText(song: Song): String = searchTextBuilder(song)

    private fun ensureSearchSnapshotLoaded() {
        if (searchSnapshotLoaded) return
        synchronized(searchTextCache) {
            if (searchSnapshotLoaded) return
            if (librarySearchSnapshotFile.exists()) {
                runCatching {
                    val root = JSONObject(librarySearchSnapshotFile.readText())
                    root.keys().forEach { key ->
                        val value = root.optString(key)
                        val parts = key.split('|')
                        val stableKey = if (parts.size >= 2) "${parts[0]}|${parts[1]}" else key
                        searchTextCache[stableKey] = value
                    }
                }.onFailure {
                    logSnapshotWarning("Failed to load library search snapshot", it)
                    searchTextCache.clear()
                }
            }
            searchSnapshotLoaded = true
        }
    }

    private fun saveSearchSnapshot() {
        if (!searchSnapshotDirty) return
        runCatching {
            val root = JSONObject()
            searchTextCache.forEach { (key, value) -> root.put(key, value) }
            librarySearchSnapshotFile.writeText(root.toString())
            searchSnapshotDirty = false
        }.onFailure {
            logSnapshotWarning("Failed to save library search snapshot", it)
        }
    }

    private fun logSnapshotWarning(message: String, error: Throwable) {
        runCatching { Log.w("MusicRepo", message, error) }
    }
}
