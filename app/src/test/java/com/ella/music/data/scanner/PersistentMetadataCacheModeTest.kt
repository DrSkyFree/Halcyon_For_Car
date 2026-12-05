package com.ella.music.data.scanner

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ella.music.data.FileNameParseMode
import com.ella.music.data.model.Song
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 解析顺序变更以后，持久化缓存里的歌手 / 歌名是按旧顺序推导出来的，
 * 必须整批作废重新归类，否则扫描会直接命中旧结果，分类看不出变化。
 */
@RunWith(RobolectricTestRunner::class)
// SDK 35 与仓库其它 Robolectric 测试保持一致：默认 SDK 未缓存，会去网络拉取失败。
@Config(sdk = [35], application = android.app.Application::class)
class PersistentMetadataCacheModeTest {

    private val song = Song(
        id = 1L,
        title = "漂洋过海来看你",
        artist = "周华健",
        album = "CarTest",
        albumId = 1L,
        duration = 180_000L,
        path = "/storage/emulated/0/Music/CarTest/周华健 - 漂洋过海来看你.mp3",
        fileName = "周华健 - 漂洋过海来看你.mp3",
        fileSize = 1024L,
        dateModified = 1000L
    )

    @Test
    fun cacheIsDroppedWhenParseModeChanges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.filesDir, "music_metadata_cache.json")
        val record = PersistentMetadataCache.CachedMetadata.from(song).toJson()
        file.writeText(
            "{\"version\":1,\"fileNameParseMode\":\"ARTIST_FIRST\",\"items\":[" + record.toString() + "]}"
        )

        val sameMode = PersistentMetadataCache.load(context, FileNameParseMode.ARTIST_FIRST)
        assertEquals("同一解析顺序的缓存必须继续命中", 1, sameMode.size())
        assertTrue("同一解析顺序不该作废缓存", !sameMode.invalidatedByModeChange)

        val otherMode = PersistentMetadataCache.load(context, FileNameParseMode.TITLE_FIRST)
        assertEquals("解析顺序变更后旧缓存必须整批作废", 0, otherMode.size())
        assertNull(otherMode.get(song))
        assertTrue("作废标记必须让扫描强制重新归类", otherMode.invalidatedByModeChange)
    }
}
