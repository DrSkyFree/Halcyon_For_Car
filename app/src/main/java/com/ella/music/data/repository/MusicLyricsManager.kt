package com.ella.music.data.repository

import android.content.Context
import android.util.Log
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.metadata.AudioTagRepository
import com.ella.music.data.parser.EllaLyricsParser
import com.ella.music.data.parser.LrcParser
import com.ella.music.data.parser.mergeLyricCompanions
import com.ella.music.data.AppLogStore
import com.ella.music.data.lyrics.online.LrclibClient
import com.ella.music.data.lyrics.online.AmllTtmlSource
import com.ella.music.data.lyrics.online.OnlineLyricsFetcher
import com.ella.music.data.lyrics.online.OnlineLyricConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException

internal class MusicLyricsManager(
    private val context: Context,
    private val settingsManager: SettingsManager,
    private val audioTagRepository: AudioTagRepository,
    private val httpClient: OkHttpClient,
    private val remoteAudioCacheDir: File,
    private val remoteMetadataHeaderCacheDir: File,
    /** 在线歌词编排器；默认三大源 + LRCLIB，测试可注入 mock。 */
    private val onlineFetcher: OnlineLyricsFetcher = OnlineLyricsFetcher(
        lrclibClient = LrclibClient { true },
        amllSource = AmllTtmlSource(isEnabled = { true })
    )
) {
    private val lyricsCache = ConcurrentHashMap<String, List<LyricLine>>()
    private val lyricFormatAvailabilityCache = ConcurrentHashMap<String, MusicRepository.LyricFormatAvailability>()
    /** 在线取词请求代次：切歌/重载后旧请求的结果不得写入当前曲目缓存。 */
    private val lyricRequestSeq = AtomicLong(0)
    /**
     * 空结果短 TTL 缓存：避免切歌扫过某首歌时反复触发在线请求，
     * 但不再像旧实现那样永久锁死（日志里 cache HIT lines=0 再也不重试）。
     */
    private val emptyCacheUntil = ConcurrentHashMap<String, Long>()
    companion object {
        /** 空结果缓存有效期：3 秒内不重复请求，超时后允许重试。 */
        private const val EMPTY_CACHE_TTL_MS = 3_000L
    }
    private val remoteSidecarLyricsDir = File(remoteMetadataHeaderCacheDir, "sidecar_lyrics")

    suspend fun getLyrics(
        song: Song,
        sourceMode: Int = SettingsManager.LYRIC_SOURCE_AUTO
    ): List<LyricLine> = withContext(Dispatchers.IO) {
        val requestStarted = System.nanoTime()
        val safeMode = sourceMode.coerceIn(SettingsManager.LYRIC_SOURCE_AUTO, SettingsManager.LYRIC_SOURCE_EMBEDDED)
        // 本地来源顺序固定为默认链（不再暴露可拖拽的“歌词来源优先级”设置项）
        val sourcePriority = SettingsManager.DEFAULT_LYRIC_SOURCE_PRIORITY
        val onlineEnabled = settingsManager.onlineLyricsEnabled.first()
        val ignoreHeaderTags = settingsManager.ignoreLyricHeaderTags.first()
        val cacheKey = "${song.metadataCacheKey()}:lyrics:$safeMode:$sourcePriority:$ignoreHeaderTags:${song.onlineLyrics.hashCode()}:${song.onlineLyricTranslation.hashCode()}:${song.onlineLyricPronunciation.hashCode()}:$onlineEnabled"
        lyricsCache[cacheKey]?.let { cached ->
            // 非空缓存始终有效；空缓存仅在其短 TTL 内有效，超时后允许重试
            // （修复旧实现「空结果写长期缓存、cache HIT lines=0 从此不再在线请求」的死锁）。
            val emptyStillValid = cached.isEmpty() &&
                (emptyCacheUntil[cacheKey] ?: 0L) > System.currentTimeMillis()
            if (cached.isNotEmpty() || emptyStillValid) {
                AppLogStore.info(
                    context,
                    "LyricTrace",
                    "cache HIT (" + lyricElapsedMs(requestStarted) + "ms) lines=" + cached.size +
                        (if (cached.isEmpty()) " emptyTtl=true" else "")
                )
                return@withContext cached
            }
            lyricsCache.remove(cacheKey)
            emptyCacheUntil.remove(cacheKey)
        }

        val pathStarted = System.nanoTime()
        val effectivePath = song.effectiveLocalPathForMetadataBlocking(settingsManager, httpClient, remoteAudioCacheDir, remoteMetadataHeaderCacheDir)
        val pathMs = lyricElapsedMs(pathStarted)
        if (pathMs > 200) {
            // 远程歌曲解析本地路径可能触发整段音频下载，是歌词卡顿的高发点。
            AppLogStore.warn(
                context,
                "LyricTrace",
                "path resolve slow: " + pathMs + "ms (remote=" + song.isFileLibraryRemoteSong() + ")"
            )
        }
        val orderedSources = orderedLyricSourceIds(sourcePriority, safeMode)
        // 逐来源明细聚合成一行：整库歌词搜索时以前每首打 4-5 行（实测 2421 行占导出日志 92%），
        // 现在每首请求最多一行，各来源的命中与耗时仍保留在同一行里。
        val attempts = StringBuilder()
        for (sourceId in orderedSources) {
            val sourceStarted = System.nanoTime()
            val loaded = loadLyricsBySourceId(song, effectivePath, sourceId, ignoreHeaderTags)
            attempts.append(' ').append(sourceId)
                .append(if (loaded != null) "=HIT(" else "=miss(")
                .append(lyricElapsedMs(sourceStarted)).append("ms)")
            loaded?.let { lyrics ->
                lyricsCache[cacheKey] = lyrics
                AppLogStore.info(
                    context,
                    "LyricTrace",
                    "done local HIT" + attempts + " total=" + lyricElapsedMs(requestStarted) + "ms lines=" + lyrics.size
                )
                return@withContext lyrics
            }
        }
        AppLogStore.info(
            context,
            "LyricTrace",
            "done local MISS" + attempts + " total=" + lyricElapsedMs(requestStarted) + "ms"
        )

        // The server/online lyric is a last-resort source, not a short-circuit: remote songs
        // used to return the Subsonic default plain text before embedded TTML (read through
        // the cached metadata header) or sidecar files were ever consulted (#remote-ttml).
        // 在线获取：本地（含本地混存）未命中后才执行。
        // 「在线获取歌词」总开关关闭 → 立即停止，返回“无歌词”（空列表），零网络请求。
        // 打开 → 依次从 网易/QQ/酷狗/LRCLIB 获取，命中即停（匹配沿用 core 评分择优）。
        if (safeMode == SettingsManager.LYRIC_SOURCE_AUTO && onlineEnabled) {
            val mySeq = lyricRequestSeq.incrementAndGet()
            AppLogStore.info(
                context,
                "LyricOnline",
                "Online fetch start: seq=$mySeq title=${song.title} artist=${song.artist} duration=${song.duration}"
            )
            // 取消安全：CancellationException 原样透传（切歌取消不再被误标为 no source hit），
            // 业务异常才返回 null；取消单独埋点，不记 MISS、不写空缓存。
            val online = try {
                onlineFetcher.fetch(
                    title = song.title, artist = song.artist, album = song.album,
                    durationMs = song.duration, fileName = song.fileName.ifBlank { null },
                    eventSink = { event ->
                        AppLogStore.info(
                            context,
                            "LyricTrace",
                            "online seq=$mySeq " + event.stage + " " + event.source + " " + event.elapsedMs + "ms cands=" + event.candidates + " " + event.detail
                        )
                    }
                )
            } catch (e: CancellationException) {
                AppLogStore.info(
                    context,
                    "LyricTrace",
                    "cancel seq=$mySeq stage=online song=" + song.title
                )
                throw e
            } catch (t: Throwable) {
                AppLogStore.warn(
                    context,
                    "LyricTrace",
                    "failed seq=$mySeq stage=online reason=" + (t.message ?: t.javaClass.simpleName)
                )
                null
            }
            if (online != null && online.lines.isNotEmpty()) {
                val appLines = OnlineLyricConverter.toAppLines(online)
                // 代次校验：只有当前请求的结果才允许写入缓存，避免旧请求覆盖新曲目。
                if (lyricRequestSeq.get() == mySeq) {
                    lyricsCache[cacheKey] = appLines
                    emptyCacheUntil.remove(cacheKey)
                    AppLogStore.info(
                        context,
                        "LyricTrace",
                        "done online HIT total=" + lyricElapsedMs(requestStarted) + "ms source=" + online.source +
                            " lines=" + appLines.size + " synced=" + online.isSynced +
                            " wordTiming=" + online.hasWordTiming
                    )
                } else {
                    AppLogStore.info(
                        context,
                        "LyricTrace",
                        "done online STALE seq=$mySeq cur=" + lyricRequestSeq.get() + " (结果丢弃)"
                    )
                }
                return@withContext appLines
            }
            AppLogStore.warn(
                context,
                "LyricTrace",
                "done online MISS total=" + lyricElapsedMs(requestStarted) + "ms (no source hit)"
            )
        }

        if (!song.isFileLibraryRemoteSong() || song.hasWebDavMetadataCache()) {
            // 空结果改为短 TTL 缓存：3 秒后允许重试，不再永久锁死。
            lyricsCache[cacheKey] = emptyList()
            emptyCacheUntil[cacheKey] = System.currentTimeMillis() + EMPTY_CACHE_TTL_MS
        }
        emptyList()
    }

    suspend fun reloadLyrics(song: Song, sourceMode: Int): List<LyricLine> = withContext(Dispatchers.IO) {
        val safeMode = sourceMode.coerceIn(SettingsManager.LYRIC_SOURCE_AUTO, SettingsManager.LYRIC_SOURCE_EMBEDDED)
        val metadataPrefix = "${song.metadataCachePrefix()}:"
        lyricsCache.removeKeysMatching { it.startsWith(metadataPrefix) }
        lyricFormatAvailabilityCache.removeKeysMatching { it.startsWith(metadataPrefix) }
        emptyCacheUntil.entries.removeIf { it.key.startsWith(metadataPrefix) }
        lyricRequestSeq.incrementAndGet()
        getLyrics(song, safeMode)
    }

    suspend fun getLyricFormatAvailability(song: Song): MusicRepository.LyricFormatAvailability = withContext(Dispatchers.IO) {
        val cacheKey = "${song.metadataCacheKey()}:availability"
        lyricFormatAvailabilityCache[cacheKey]?.let { cached ->
            // Do not retain a temporary "no lyrics" result for a WebDAV song while its
            // cancellable metadata header is still being hydrated.
            if (cached.hasAnyFormat() || !song.isFileLibraryRemoteSong() || song.hasWebDavMetadataCache()) {
                return@withContext cached
            }
            lyricFormatAvailabilityCache.remove(cacheKey)
        }
        val effectivePath = song.effectiveLocalPathForMetadataBlocking(settingsManager, httpClient, remoteAudioCacheDir, remoteMetadataHeaderCacheDir)
        val ignoreHeaderTags = settingsManager.ignoreLyricHeaderTags.first()
        val ttml = loadExternalLyricsByFormat(song, effectivePath, preferTtml = true)
            ?: loadEmbeddedLyricsByFormat(song, effectivePath, preferTtml = true, ignoreHeaderTags = ignoreHeaderTags)
        val plain = loadExternalLyricsByFormat(song, effectivePath, preferTtml = false)
            ?: loadEmbeddedLyricsByFormat(song, effectivePath, preferTtml = false, ignoreHeaderTags = ignoreHeaderTags)
        MusicRepository.LyricFormatAvailability(hasTtml = !ttml.isNullOrEmpty(), hasPlain = !plain.isNullOrEmpty())
            .also { availability ->
                if (!song.isFileLibraryRemoteSong() || availability.hasAnyFormat() || song.hasWebDavMetadataCache()) {
                    lyricFormatAvailabilityCache[cacheKey] = availability
                }
            }
    }

    suspend fun reloadLyricsByFormat(song: Song, preferTtml: Boolean): List<LyricLine> = withContext(Dispatchers.IO) {
        val sourcePriority = settingsManager.lyricSourcePriority.first()
        val ignoreHeaderTags = settingsManager.ignoreLyricHeaderTags.first()
        val cacheKey = "${song.metadataCacheKey()}:format:$preferTtml:$sourcePriority:$ignoreHeaderTags"
        lyricsCache.remove(cacheKey)
        lyricFormatAvailabilityCache.removeKeysMatching { it.startsWith("${song.metadataCachePrefix()}:") }
        val effectivePath = song.effectiveLocalPathForMetadataBlocking(settingsManager, httpClient, remoteAudioCacheDir, remoteMetadataHeaderCacheDir)
        var lyrics: List<LyricLine>? = null
        for (sourceId in orderedLyricSourceIds(sourcePriority, SettingsManager.LYRIC_SOURCE_AUTO).filter { id ->
                if (preferTtml) {
                    id == SettingsManager.LYRIC_SOURCE_EMBEDDED_TTML || id == SettingsManager.LYRIC_SOURCE_EXTERNAL_TTML
                } else {
                    id == SettingsManager.LYRIC_SOURCE_EMBEDDED_PLAIN || id == SettingsManager.LYRIC_SOURCE_EXTERNAL_PLAIN
                }
            }) {
            if (lyrics == null) {
                lyrics = loadLyricsBySourceId(song, effectivePath, sourceId, ignoreHeaderTags)
            }
        }
        val resolvedLyrics = lyrics ?: emptyList()
        if (!song.isFileLibraryRemoteSong() || resolvedLyrics.isNotEmpty() || song.hasWebDavMetadataCache()) {
            lyricsCache[cacheKey] = resolvedLyrics
        }
        resolvedLyrics
    }

    /** 毫秒耗时（纯 Kotlin，便于在任意运行环境计时）。 */
    private fun lyricElapsedMs(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000

    fun clearCache() {
        lyricsCache.clear()
        lyricFormatAvailabilityCache.clear()
        emptyCacheUntil.clear()
        lyricRequestSeq.incrementAndGet()
    }

    fun clearMetadataCache(song: Song) {
        val metadataPrefix = "${song.metadataCachePrefix()}:"
        lyricsCache.removeKeysMatching { it.startsWith(metadataPrefix) || it.startsWith("${song.id}:") }
        lyricFormatAvailabilityCache.removeKeysMatching { it.startsWith(metadataPrefix) || it.startsWith("${song.id}:") }
        emptyCacheUntil.entries.removeIf { it.key.startsWith(metadataPrefix) || it.key.startsWith("${song.id}:") }
        lyricRequestSeq.incrementAndGet()
    }

    private fun orderedLyricSourceIds(priority: String, sourceMode: Int): List<String> {
        val ordered = SettingsManager.normalizeLyricSourcePriority(priority)
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return when (sourceMode) {
            SettingsManager.LYRIC_SOURCE_EXTERNAL -> ordered.filter {
                it == SettingsManager.LYRIC_SOURCE_EXTERNAL_TTML || it == SettingsManager.LYRIC_SOURCE_EXTERNAL_PLAIN
            }
            SettingsManager.LYRIC_SOURCE_EMBEDDED -> ordered.filter {
                it == SettingsManager.LYRIC_SOURCE_EMBEDDED_TTML || it == SettingsManager.LYRIC_SOURCE_EMBEDDED_PLAIN
            }
            else -> ordered
        }
    }

    private suspend fun loadLyricsBySourceId(
        song: Song, effectivePath: String, sourceId: String, ignoreHeaderTags: Boolean
    ): List<LyricLine>? {
        return when (sourceId) {
            SettingsManager.LYRIC_SOURCE_EMBEDDED_TTML ->
                loadEmbeddedLyricsByFormat(song, effectivePath, preferTtml = true, ignoreHeaderTags = ignoreHeaderTags)
            SettingsManager.LYRIC_SOURCE_EMBEDDED_PLAIN ->
                loadEmbeddedLyricsByFormat(song, effectivePath, preferTtml = false, ignoreHeaderTags = ignoreHeaderTags)
            SettingsManager.LYRIC_SOURCE_EXTERNAL_TTML ->
                loadExternalLyricsByFormat(song, effectivePath, preferTtml = true, ignoreHeaderTags = ignoreHeaderTags)
            SettingsManager.LYRIC_SOURCE_EXTERNAL_PLAIN ->
                loadExternalLyricsByFormat(song, effectivePath, preferTtml = false, ignoreHeaderTags = ignoreHeaderTags)
            else -> null
        }
    }

    private suspend fun loadExternalLyricsByFormat(song: Song, effectivePath: String, preferTtml: Boolean, ignoreHeaderTags: Boolean = false): List<LyricLine>? {
        val content = findExternalLyricContentByFormat(effectivePath, preferTtml)
            // Same-basename sidecars reachable only through SAF (USB trees, or picker-granted
            // folders whose SAF-created files are hidden from raw paths without all-files access).
            ?: com.ella.music.data.lyrics.LyricsSidecarStorage.readViaDocuments(context, effectivePath, preferTtml)
            ?: return null
        val parsed = LrcParser.parse(content, ignoreHeaderTags)
        val lyrics = parsed.lyrics.takeIf { it.isNotEmpty() } ?: return null
        return lyrics.takeIf { lines -> lines.any { it.isTtml } == preferTtml }
    }


    private fun loadEmbeddedLyricsByFormat(
        song: Song, effectivePath: String, preferTtml: Boolean, ignoreHeaderTags: Boolean
    ): List<LyricLine>? {
        val embedded = audioTagRepository.readTagsBlocking(effectivePath, song.contentTagCacheStamp())
            ?.embeddedLyricsContent(preferTtml = preferTtml) ?: return null
        val parsed = parseEmbeddedLyrics(song, embedded, ignoreHeaderTags) ?: return null
        return parsed.takeIf { lines -> lines.any { it.isTtml } == preferTtml }
    }

    private fun parseEmbeddedLyrics(song: Song, embedded: String, ignoreHeaderTags: Boolean): List<LyricLine>? {
        val parsed = LrcParser.parse(embedded, ignoreHeaderTags)
        if (parsed.lyrics.isNotEmpty()) {
            return parsed.lyrics
        }
        val result = mutableListOf<LyricLine>()
        var timeOffset = 0L
        embedded.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isNotEmpty() && (!ignoreHeaderTags || !EllaLyricsParser.isIgnorableRawLyricLine(trimmed))) {
                result.add(LyricLine(timeMs = timeOffset, text = trimmed, words = emptyList()))
                timeOffset += 3000L
            }
        }
        return result.takeIf { it.isNotEmpty() }
    }


    private suspend fun fetchOnlineLyrics(song: Song, ignoreHeaderTags: Boolean): List<LyricLine>? {
        // 车机版裁剪（D-03/D-04）：在线取词（网易云 / Lx / 酷我 / JS 取词插件）全部下线，
        // 只保留歌曲标签里自带的 onlineLyrics 文本及其译文/音译合并。
        song.onlineLyrics.takeIf(String::isNotBlank)?.let { raw ->
            parseRemoteLyrics(raw, ignoreHeaderTags)?.let {
                return mergeLyricCompanions(it, song.onlineLyricTranslation, song.onlineLyricPronunciation)
            }
        }
        return null
    }

    private fun parseRemoteLyrics(raw: String, ignoreHeaderTags: Boolean): List<LyricLine>? {
        val timed = LrcParser.parse(raw, ignoreHeaderTags).lyrics
        if (timed.isNotEmpty()) return timed
        return raw.lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .filterNot { ignoreHeaderTags && EllaLyricsParser.isIgnorableRawLyricLine(it) }
            .mapIndexed { index, text -> LyricLine(timeMs = index * 3000L, text = text, words = emptyList()) }
            .toList()
            .takeIf(List<LyricLine>::isNotEmpty)
    }

    // 车机版裁剪（D-02）：远程曲库下线后不再有远程元数据缓存
    private fun Song.hasWebDavMetadataCache(): Boolean = false

    private fun MusicRepository.LyricFormatAvailability.hasAnyFormat(): Boolean = hasTtml || hasPlain
}