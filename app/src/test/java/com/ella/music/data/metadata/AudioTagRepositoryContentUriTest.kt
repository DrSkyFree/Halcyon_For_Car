package com.ella.music.data.metadata

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * SAF 通道（U 盘授权目录）的路径是 content:// URI。
 *
 * 这些路径过去在标签读取入口被整体短路（File(content://…) 永远不存在），
 * 导致 U 盘里的歌曲读不到歌手 / 专辑，曲库所有归类维度都是 0。
 */
@RunWith(RobolectricTestRunner::class)
// SDK 35 与仓库其它 Robolectric 测试保持一致：默认 SDK 未缓存，会去网络拉取失败。
@Config(sdk = [35], application = android.app.Application::class)
class AudioTagRepositoryContentUriTest {

    private class RecordingReader : AudioTagReader {
        val requested = mutableListOf<String>()

        override suspend fun readTags(path: String): AudioTagInfo? {
            requested += path
            return AudioTagInfo(title = "歌名", artist = "歌手", album = "专辑")
        }

        override suspend fun readEmbeddedCover(path: String): AudioCoverInfo? = null

        override suspend fun readEmbeddedLyrics(path: String): String? = null
    }

    @Test
    fun contentUriPathIsActuallyRead() = runBlocking {
        val reader = RecordingReader()
        val repository = AudioTagRepository(reader)
        val uri = "content://com.android.externalstorage.documents/document/primary%3AMusic%2Fa.mp3"

        val tags = repository.readTags(uri)

        assertNotNull("content:// 路径必须真正去读标签", tags)
        assertEquals("歌手", tags?.artist)
        assertEquals("专辑", tags?.album)
        assertEquals(listOf(uri), reader.requested)
    }

    @Test
    fun contentUriCacheKeyChangesWithContentStamp() = runBlocking {
        val reader = RecordingReader()
        val repository = AudioTagRepository(reader)
        val uri = "content://com.android.externalstorage.documents/document/primary%3AMusic%2Fa.mp3"

        repository.readTags(uri, contentStamp = "100:200")
        repository.readTags(uri, contentStamp = "100:200")
        assertEquals("同一个指纹应当命中缓存", 1, reader.requested.size)

        repository.readTags(uri, contentStamp = "100:300")
        assertEquals("文件指纹变化后必须重新读取", 2, reader.requested.size)
    }

    @Test
    fun httpSourceIsStillSkipped() = runBlocking {
        val reader = RecordingReader()
        val repository = AudioTagRepository(reader)

        assertNull(repository.readTags("https://example.com/a.mp3"))
        assertTrue(reader.requested.isEmpty())
    }
}
