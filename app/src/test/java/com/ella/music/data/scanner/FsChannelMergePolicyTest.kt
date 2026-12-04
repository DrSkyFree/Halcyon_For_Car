package com.ella.music.data.scanner

import com.ella.music.storage.FileEntry
import com.ella.music.storage.FsSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MediaStore 与 FS 通道合并去重策略测试。
 *
 * 场景：Android 9 上 MediaStore 看不到 U 盘，同一个文件又可能同时被直读与 SAF 扫到，
 * 合并时必须按「卷 id + 卷内相对路径」认成同一个文件。
 */
class FsChannelMergePolicyTest {

    @Test
    fun mediaStoreItemWinsOverFsEntryForSameFile() {
        val mediaStore = listOf(item(path = "/storage/1A2B-3C4D/Music/a.flac"))
        val fs = listOf(
            entry(
                path = "/storage/1A2B-3C4D/Music/a.flac",
                volumeIds = listOf("1A2B-3C4D"),
                relativePath = "Music/a.flac"
            )
        )

        val (merged, stats) = mergeMediaStoreWithFsEntries(mediaStore, fs)

        assertEquals(1, merged.size)
        assertEquals(0, stats.fsItemCount)
        assertEquals(1, stats.fsDuplicateCount)
        assertEquals("/storage/1A2B-3C4D/Music/a.flac", merged.first().path)
    }

    @Test
    fun safEntryIsDedupedAgainstMediaStoreByVolumeAlias() {
        val mediaStore = listOf(item(path = "/storage/1A2B-3C4D/Music/a.flac"))
        val fs = listOf(
            entry(
                path = "content://com.android.externalstorage.documents/document/1A2B-3C4D%3AMusic%2Fa.flac",
                volumeIds = listOf("1A2B-3C4D"),
                relativePath = "Music/a.flac"
            )
        )

        val (merged, stats) = mergeMediaStoreWithFsEntries(mediaStore, fs)

        assertEquals(1, merged.size)
        assertEquals(1, stats.fsDuplicateCount)
    }

    @Test
    fun newUsbSongIsAddedToLibrary() {
        val mediaStore = listOf(item(path = "/storage/emulated/0/Music/a.mp3"))
        val fs = listOf(
            entry(
                path = "/storage/1A2B-3C4D/Music/b.flac",
                volumeIds = listOf("1A2B-3C4D"),
                relativePath = "Music/b.flac"
            )
        )

        val (merged, stats) = mergeMediaStoreWithFsEntries(mediaStore, fs)

        assertEquals(2, merged.size)
        assertEquals(1, stats.fsItemCount)
        assertEquals(0, stats.fsDuplicateCount)
        assertEquals(2, stats.mergedItemCount)
    }

    @Test
    fun duplicatedFsEntriesAreCollapsed() {
        val fs = listOf(
            entry(
                path = "/storage/1A2B-3C4D/Music/a.flac",
                volumeIds = listOf("1A2B-3C4D"),
                relativePath = "Music/a.flac"
            ),
            entry(
                path = "content://com.android.externalstorage.documents/document/1A2B-3C4D%3AMusic%2Fa.flac",
                volumeIds = listOf("1A2B-3C4D"),
                relativePath = "Music/a.flac"
            )
        )

        val (merged, stats) = mergeMediaStoreWithFsEntries(emptyList(), fs)

        assertEquals(1, merged.size)
        assertEquals(1, stats.fsItemCount)
        assertEquals(1, stats.fsDuplicateCount)
    }

    @Test
    fun fsEntryKeepsExternalChannelSource() {
        val direct = entry(
            path = "/storage/1A2B-3C4D/Music/a.flac",
            volumeIds = listOf("1A2B-3C4D"),
            relativePath = "Music/a.flac"
        )
        val saf = entry(
            path = "content://com.android.externalstorage.documents/document/1A2B-3C4D%3AMusic%2Fa.flac",
            volumeIds = listOf("1A2B-3C4D"),
            relativePath = "Music/a.flac",
            source = FsSource.SAF
        )

        assertEquals(MediaStoreAudioItemSource.FS_DIRECT, direct.item.source)
        assertEquals(MediaStoreAudioItemSource.FS_SAF, saf.item.source)
        assertTrue(direct.item.source.isExternalFsChannel)
        assertTrue(saf.item.source.isExternalFsChannel)
    }

    private fun entry(
        path: String,
        volumeIds: List<String>,
        relativePath: String,
        source: FsSource = FsSource.DIRECT
    ): FsAudioEntry = FileEntry(
        path = path,
        uri = path,
        absolutePath = path.takeIf { it.startsWith("/") },
        volumeIds = volumeIds,
        relativePath = relativePath,
        displayName = relativePath.substringAfterLast('/'),
        mimeType = "audio/flac",
        sizeBytes = 1024L,
        modifiedMs = 1_000L,
        source = source
    ).toFsAudioEntry()

    private fun item(path: String): MediaStoreAudioItem = MediaStoreAudioItem(
        id = path.hashCode().toLong(),
        title = path.substringAfterLast('/').substringBeforeLast('.'),
        artist = "Artist",
        album = "Album",
        albumId = 1L,
        duration = 180_000L,
        path = path,
        fileName = path.substringAfterLast('/'),
        fileSize = 200L,
        mimeType = "audio/flac",
        dateAdded = 1_000L,
        dateModified = 1_000L,
        trackNumber = 0,
        discNumber = 0
    )
}
