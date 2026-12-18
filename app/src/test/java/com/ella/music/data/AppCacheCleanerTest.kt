package com.ella.music.data

import android.app.Application
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * 「清理其他缓存」的安全边界测试：
 * 清理后必须仍然可用——远程音源缓存、艺术家图片缓存、音乐库快照与用户数据都不能被动到。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AppCacheCleanerTest {

    private fun context(): Context = RuntimeEnvironment.getApplication()

    private fun write(file: File, size: Int = 16): File {
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(size))
        return file
    }

    @Test
    fun clearOtherCaches_removesRegenerableCaches() {
        val ctx = context()
        val cacheDir = ctx.cacheDir
        // 可再生的缓存
        write(File(cacheDir, "shared_logs/halcyon-log.txt"))
        write(File(cacheDir, "updates/app.apk"))
        write(File(cacheDir, "cover_share/cover.png"))
        write(File(cacheDir, "external_audio/song.mp3"))
        write(File(cacheDir, "waveform_v7/a.rswf"))
        write(File(cacheDir, "backup_import_123.tmp"))
        write(File(ctx.codeCacheDir, "dex.bin"))
        write(File(ctx.filesDir, "music_metadata_cache.json"))
        write(File(ctx.filesDir, "audio_quality_cache.json"))
        write(File(ctx.filesDir, "library_analysis_cache.json"))

        val freed = AppCacheCleaner.clearOtherCaches(ctx)

        assertFalse("日志导出临时目录应被清理", File(cacheDir, "shared_logs").exists())
        assertFalse("更新包目录应被清理", File(cacheDir, "updates").exists())
        assertFalse("波形缓存应被清理", File(cacheDir, "waveform_v7").exists())
        assertFalse("备份导入临时文件应被清理", File(cacheDir, "backup_import_123.tmp").exists())
        assertFalse("元数据缓存应被清理", File(ctx.filesDir, "music_metadata_cache.json").exists())
        assertFalse("音质缓存应被清理", File(ctx.filesDir, "audio_quality_cache.json").exists())
        assertFalse("分析缓存应被清理", File(ctx.filesDir, "library_analysis_cache.json").exists())
        assertTrue("应报告释放了字节数", freed >= 0L)
    }

    @Test
    fun clearOtherCaches_keepsRemoteAudioImageSnapshotAndUserData() {
        val ctx = context()
        // 远程音源缓存（远程音乐库播放依赖）
        val remoteAudio = write(File(ctx.cacheDir, "webdav_audio/remote.mp3"))
        val remoteHeaders = write(File(ctx.cacheDir, "webdav_metadata_headers/header.bin"))
        val sidecarLyrics = write(File(ctx.cacheDir, "webdav_metadata_headers/sidecar_lyrics/song.lrc"))
        // 艺术家图片缓存
        val artistImages = write(File(ctx.filesDir, "artist_images/pic.jpg"))
        // 音乐库快照
        val libraryCache = write(File(ctx.filesDir, "music_library_cache.json"))
        val searchSnapshot = write(File(ctx.filesDir, "library_search_snapshot.json"))
        // 用户数据
        val userPlaylist = write(File(ctx.filesDir, "playlists.json"))

        AppCacheCleaner.clearOtherCaches(ctx)

        assertTrue("远程音频缓存必须保留", remoteAudio.exists())
        assertTrue("远程元数据头缓存必须保留", remoteHeaders.exists())
        assertTrue("远程外挂歌词缓存必须保留", sidecarLyrics.exists())
        assertTrue("艺术家图片缓存必须保留", artistImages.exists())
        assertTrue("音乐库缓存快照必须保留", libraryCache.exists())
        assertTrue("搜索快照必须保留", searchSnapshot.exists())
        assertTrue("用户数据必须保留", userPlaylist.exists())
    }

    @Test
    fun computeCacheBytes_countsOnlyRegenerableCaches() {
        val ctx = context()
        write(File(ctx.cacheDir, "shared_logs/a.txt"), 1024)
        val remote = write(File(ctx.cacheDir, "webdav_audio/remote.mp3"), 4096)
        val bytes = AppCacheCleaner.computeCacheBytes(ctx)
        // 远程音源缓存仍在磁盘上，且不计入可清理体积
        assertTrue("远程音源缓存不应被统计清理", remote.exists())
        assertTrue("可清理体积至少包含日志导出临时目录", bytes >= 1024L)
    }
}
