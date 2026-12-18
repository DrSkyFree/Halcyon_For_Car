package com.ella.music.data

import android.content.Context
import java.io.File

/**
 * 车机版「清理其他缓存」的实现。
 *
 * 范围：APP 产生的临时文件、依赖资源缓存与库缓存（可再生成的派生数据）。
 * 明确**不**清理（清理后会影响基本功能或用户数据）：
 *  - 远程音源缓存 webdav_audio / webdav_metadata_headers（含外挂歌词缓存）：
 *    远程音乐库的歌曲播放依赖这些本地副本，删除后需重新下载整段音频。
 *  - 艺术家图片缓存（由「清除艺术家图片缓存」单独处理）。
 *  - 曲库快照 / 搜索快照（由「清除乐库快照缓存」单独处理）。
 *  - 用户数据：歌单、听歌统计、歌词外挂文件、闪退崩溃日志。
 */
object AppCacheCleaner {

    /** cacheDir 下可直接删除的子目录/文件名前缀。 */
    private val CACHE_DIR_NAMES = listOf(
        "shared_logs",      // 日志导出临时文件
        "updates",          // 更新包下载
        "cover_share",      // 封面分享导出
        "external_audio",   // 外部 SAF 音频副本（可按需重建）
        "waveform_v7",      // 波形缓存（当前版本）
        "waveform_v6"       // 波形缓存（旧版本残留）
    )

    /** cacheDir 下可删除的临时文件名前缀。 */
    private val CACHE_FILE_PREFIXES = listOf(
        "backup_import_",   // 备份导入临时文件
        "artist-dl-"        // 艺术家图片下载临时文件
    )

    /** filesDir 下可删除的派生缓存文件（可再生成，不含用户数据）。 */
    private val FILES_DIR_CACHE_FILES = listOf(
        "music_metadata_cache.json", // 扫描元数据缓存
        "audio_quality_cache.json",  // 音质统计缓存
        "library_analysis_cache.json" // 曲库分析缓存
    )

    /** 统计可清理的占用（字节）。 */
    fun computeCacheBytes(context: Context): Long = with(collector(context)) { totalBytes() }

    /**
     * 执行清理，返回释放的字节数。
     * 不触碰远程音源缓存、图片缓存、曲库快照与用户数据。
     */
    fun clearOtherCaches(context: Context): Long {
        val app = context.applicationContext
        var freed = 0L

        // 1) cacheDir 下的临时目录与临时文件
        val cacheDir = app.cacheDir
        CACHE_DIR_NAMES.forEach { name ->
            freed += deleteRecursively(File(cacheDir, name))
        }
        cacheDir.listFiles()?.forEach { file ->
            if (file.isFile && CACHE_FILE_PREFIXES.any { file.name.startsWith(it) }) {
                freed += deleteRecursively(file)
            }
        }

        // 2) 系统缓存目录（编译缓存 / 外部缓存），均可安全重建
        freed += deleteContents(app.codeCacheDir)
        freed += deleteContents(app.externalCacheDir)

        // 3) filesDir 下的派生缓存文件
        FILES_DIR_CACHE_FILES.forEach { name ->
            freed += deleteRecursively(File(app.filesDir, name))
        }

        return freed
    }

    private fun collector(context: Context): CacheCollector = CacheCollector(context.applicationContext)

    private fun deleteRecursively(file: File): Long {
        if (!file.exists()) return 0L
        val size = if (file.isDirectory) file.sizeOfTree() else file.length()
        val deleted = file.deleteRecursively()
        return if (deleted) size else 0L
    }

    /** 清空目录内容但保留目录本身。 */
    private fun deleteContents(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += deleteRecursively(child)
        }
        return freed
    }

    private fun File.sizeOfTree(): Long = listFiles()?.sumOf { child ->
        if (child.isDirectory) child.sizeOfTree() else child.length()
    } ?: 0L

    /** 只读的占用统计。 */
    private class CacheCollector(private val context: Context) {
        fun totalBytes(): Long {
            var total = 0L
            val cacheDir = context.cacheDir
            CACHE_DIR_NAMES.forEach { total += File(cacheDir, it).sizeOfTree() }
            cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && CACHE_FILE_PREFIXES.any { file.name.startsWith(it) }) {
                    total += file.length()
                }
            }
            total += contentSize(context.codeCacheDir)
            total += contentSize(context.externalCacheDir)
            FILES_DIR_CACHE_FILES.forEach { total += File(context.filesDir, it).sizeOfTree() }
            return total
        }

        private fun contentSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return dir.listFiles()?.sumOf { child ->
                if (child.isDirectory) child.sizeOfTree() else child.length()
            } ?: 0L
        }

        private fun File.sizeOfTree(): Long = listFiles()?.sumOf { child ->
            if (child.isDirectory) child.sizeOfTree() else child.length()
        } ?: 0L
    }
}
