package com.ella.music.data.lyrics.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 在线取词的阶段事件（纯 Kotlin 数据，不依赖 Android，便于宿主记录日志与单测断言）。
 *
 * stage: search=按关键词搜索候选 / rank=评分择优 / fetch=按候选取词 / lrclib=公益库兜底
 * elapsedMs: 该阶段的实际耗时，用于定位卡顿环节
 */
data class LyricFetchEvent(
    val stage: String,
    val source: String,
    val elapsedMs: Long,
    val candidates: Int = 0,
    val detail: String = ""
)

/**
 * 在线歌词编排器（从 Car-Music/core-lrc-fetcher 技术嫁接）。
 *
 * 路线（严格命中即停，不短路）：
 *   网易 → QQ → 酷狗 → LRCLIB；每个源内部用 LyricQueryResolver 生成多级关键词，
 *   LyricMatchScorer（LDDC 评分）择优，选中候选后直接取词（不重复搜索，修复评分被丢弃缺陷）。
 * 供 MusicLyricsManager 在「本地未命中 + 在线总开关打开」时调用。
 */
class OnlineLyricsFetcher(
    private val lrclibClient: LrclibClient,
    private val neteaseClient: NeteaseClient = NeteaseClient(),
    private val qqMusicClient: QqMusicClient = QqMusicClient(),
    private val kugouClient: KugouClient = KugouClient(),
    /** 可选：阶段事件回调，供宿主记录日志或单测断言；生产为 null。 */
    private val onEvent: ((LyricFetchEvent) -> Unit)? = null,
) {
    private val neteaseSearchable = neteaseClient.asSearchable()
    private val qqSearchable = qqMusicClient.asSearchable()
    private val kugouSearchable = kugouClient.asSearchable()

    suspend fun fetch(
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        fileName: String? = null,
        eventSink: ((LyricFetchEvent) -> Unit)? = null,
    ): LyricResult? = withContext(Dispatchers.IO) {
        val emit = eventSink ?: onEvent
        val resolved = LyricQueryResolver.resolve(
            title = title, artist = artist, album = album,
            durationMs = durationMs, fileName = fileName ?: "",
        )
        for (query in resolved.queries) {
            val keyword = buildList {
                if (query.title.isNotBlank()) add(query.title)
                if (query.artist.isNotBlank()) add(query.artist)
            }.joinToString(" ")
            if (keyword.isBlank()) continue

            val candidates = buildList {
                if (neteaseClient.isOnlineEnabled()) {
                    val started = System.nanoTime()
                    val hit = runCatching { neteaseSearchable.search(keyword) }.getOrDefault(emptyList())
                    emit?.invoke(LyricFetchEvent("search", "netease", elapsedMs(started), hit.size, keyword))
                    addAll(hit)
                }
                if (qqMusicClient.isOnlineEnabled()) {
                    val started = System.nanoTime()
                    val hit = runCatching { qqSearchable.search(keyword) }.getOrDefault(emptyList())
                    emit?.invoke(LyricFetchEvent("search", "qqmusic", elapsedMs(started), hit.size, keyword))
                    addAll(hit)
                }
                if (kugouClient.isOnlineEnabled()) {
                    val started = System.nanoTime()
                    val hit = runCatching { kugouSearchable.search(keyword) }.getOrDefault(emptyList())
                    emit?.invoke(LyricFetchEvent("search", "kugou", elapsedMs(started), hit.size, keyword))
                    addAll(hit)
                }
            }
            val rankStarted = System.nanoTime()
            val ranked = LyricMatchScorer.rank(query, candidates)
            emit?.invoke(LyricFetchEvent("rank", "-", elapsedMs(rankStarted), ranked.size, keyword))
            for (scored in ranked) {
                val started = System.nanoTime()
                val result = when (scored.candidate.source) {
                    "netease" -> neteaseClient.fetchRichByCandidate(scored.candidate)?.let {
                        SplParser.parseAndMerge(it.lrc, it.tlyric, it.romalrc).copy(source = "netease")
                    }
                    "qqmusic" -> qqMusicClient.fetchRichByCandidate(scored.candidate)?.let {
                        SplParser.parseAndMerge(it.lrc, it.tlyric, null).copy(source = "qqmusic")
                    }
                    "kugou" -> kugouClient.fetchRichByCandidate(scored.candidate)?.let {
                        SplParser.parseAndMerge(it, null, null).copy(source = "kugou")
                    }
                    else -> null
                }
                emit?.invoke(
                    LyricFetchEvent(
                        "fetch",
                        scored.candidate.source,
                        elapsedMs(started),
                        result?.lines?.size ?: 0,
                        "score=" + scored.score.toInt()
                    )
                )
                if (result != null && result.lines.isNotEmpty()) return@withContext result
            }
        }
        // LRCLIB 公益库兜底（api/get → synced 优先）
        if (lrclibClient.isEnabled()) {
            val started = System.nanoTime()
            val raw = runCatching { lrclibClient.fetch(title, artist, durationMs) }.getOrNull()
            emit?.invoke(LyricFetchEvent("lrclib", "lrclib", elapsedMs(started), 0, "chars=" + (raw?.length ?: 0)))
            raw?.let {
                val parsed = OnlineLrcParser.parse(it)
                if (parsed.lines.isNotEmpty()) return@withContext parsed.copy(source = "lrclib")
            }
        }
        null
    }
    /** 毫秒耗时（纯 Kotlin，避免引入 Android 依赖）。 */
    private fun elapsedMs(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000
}
