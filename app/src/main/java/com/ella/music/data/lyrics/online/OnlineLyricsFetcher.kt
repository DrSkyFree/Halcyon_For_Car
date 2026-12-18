package com.ella.music.data.lyrics.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    /** 可选：搜索调用计数，供集成测试断言命中即停/零请求；生产为 null。 */
    private val onSourceSearch: ((String) -> Unit)? = null,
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
    ): LyricResult? = withContext(Dispatchers.IO) {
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
                if (neteaseClient.isOnlineEnabled())
                    addAll(runCatching { onSourceSearch?.invoke("netease"); neteaseSearchable.search(keyword) }.getOrDefault(emptyList()))
                if (qqMusicClient.isOnlineEnabled())
                    addAll(runCatching { onSourceSearch?.invoke("qqmusic"); qqSearchable.search(keyword) }.getOrDefault(emptyList()))
                if (kugouClient.isOnlineEnabled())
                    addAll(runCatching { onSourceSearch?.invoke("kugou"); kugouSearchable.search(keyword) }.getOrDefault(emptyList()))
            }
            for (scored in LyricMatchScorer.rank(query, candidates)) {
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
                if (result != null && result.lines.isNotEmpty()) return@withContext result
            }
        }
        // LRCLIB 公益库兜底（api/get → synced 优先）
        if (lrclibClient.isEnabled()) {
            runCatching { onSourceSearch?.invoke("lrclib"); lrclibClient.fetch(title, artist, durationMs) }.getOrNull()?.let { raw ->
                val parsed = OnlineLrcParser.parse(raw)
                if (parsed.lines.isNotEmpty()) return@withContext parsed.copy(source = "lrclib")
            }
        }
        null
    }
}
