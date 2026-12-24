package com.ella.music.ui.player

import com.ella.music.data.model.Song
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueSnapshotKeyTest {
    private fun song(path: String, source: String? = null) = Song(
        id = path.hashCode().toLong(),
        title = path,
        artist = "artist",
        album = "album",
        albumId = 1L,
        duration = 1_000L,
        path = path,
        fileName = path,
        playbackSourceKey = source
    )

    @Test
    fun queueKeyIncludesOrderAndOccurrenceSource() {
        val first = song("/music/a.flac", "folder:a")
        val second = song("/music/b.flac", "folder:b")

        assertNotEquals(queueSnapshotKey(listOf(first, second)), queueSnapshotKey(listOf(second, first)))
        assertNotEquals(queueSnapshotKey(listOf(first)), queueSnapshotKey(listOf(first.copy(playbackSourceKey = "album:a"))))
        assertEquals(queueSnapshotKey(listOf(first, second)), queueSnapshotKey(listOf(first, second)))
    }

    @Test
    fun queueKeyFollowsIdentityAndFileRevision() {
        val base = song("/music/a.flac")

        assertNotEquals(queueSnapshotKey(listOf(base)), queueSnapshotKey(listOf(base.copy(title = "other"))))
        assertNotEquals(queueSnapshotKey(listOf(base)), queueSnapshotKey(listOf(base.copy(path = "/music/other.flac"))))
        assertNotEquals(
            queueSnapshotKey(listOf(base)),
            queueSnapshotKey(listOf(base.copy(fileSize = 999L)))
        )
    }

    @Test
    fun queueKeyIsStableAcrossEqualCopies() {
        // 同样的内容换一份列表实例，快照键必须一致（remember 才不会误判队列变了）。
        val first = song("/music/a.flac", "folder:a")
        val second = song("/music/b.flac", "folder:b")
        val copy = listOf(first.copy(), second.copy())
        assertEquals(queueSnapshotKey(listOf(first, second)), queueSnapshotKey(copy))
    }
}
