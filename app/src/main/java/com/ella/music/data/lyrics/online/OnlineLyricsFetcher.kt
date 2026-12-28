package com.ella.music.data.lyrics.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * 一轮候选取词的结果：简体优先，繁体兜底。
 *
 * 歌词站同一首歌常常同时挂着简繁两个版本，自动取词必须先看繁简，
 * 否则整屏繁体还得靠用户手动换。
 */
private class CandidatePick(
    /** 简体歌词：拿到了就直接用，后面的候选不必再取。 */
    val simplified: LyricResult?,
    /** 繁体歌词：没有简体时的兜底。 */
    val traditional: LyricResult?
)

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
    /** AMLL 静态 TTML 兜底源（零风控）；默认关闭，宿主可注入启用。 */
    private val amllSource: AmllTtmlSource? = null,
    /** 可选：阶段事件回调，供宿主记录日志或单测断言；生产为 null。 */
    private val onEvent: ((LyricFetchEvent) -> Unit)? = null,
) {
    private val neteaseSearchable = neteaseClient.asSearchable()
    private val qqSearchable = qqMusicClient.asSearchable()
    private val kugouSearchable = kugouClient.asSearchable()
    private val amllSearchable = amllSource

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
        emit?.invoke(
            LyricFetchEvent(
                "query", "-", 0, resolved.queries.size,
                "fromFile=" + resolved.parsedFromFile
            )
        )

        // LRCLIB 无鉴权、最稳定，作为主力与三大源**并发竞赛**，先命中先用。
        // 三大源需要签名/可能随时失效，只作补充（逐字歌词、翻译、罗马音）。
        val lrclibDeferred = async {
            if (!lrclibClient.isEnabled()) return@async null
            val started = System.nanoTime()
            val raw = LyricFetchSupport.nullOnSuspendErrorExceptCancellation { lrclibClient.fetch(title, artist, durationMs) }
            emit?.invoke(LyricFetchEvent("lrclib", "lrclib", elapsedMs(started), 0, "chars=" + (raw?.length ?: 0)))
            raw?.let {
                val parsed = OnlineLrcParser.parse(it)
                if (parsed.lines.isNotEmpty()) parsed.copy(source = "lrclib") else null
            }
        }

        // 查询分层：第 1 级（最精确）优先命中；只有它完全搜不到时，剩余级别才**并发**降级，
        // 避免多级串行把等待时间累加（原先 4 级串行可达 18s）。
        val primaryQuery = resolved.queries.firstOrNull()
        val fallbackQueries = resolved.queries.drop(1)

        suspend fun searchLevel(query: LyricMatchScorer.Query): List<LyricMatchScorer.Candidate> {
            val keywords = query.searchKeywords()
            if (keywords.isEmpty()) return emptyList()

            return coroutineScope {
                val netease = async {
                    if (!neteaseClient.isOnlineEnabled()) return@async emptyList()
                    searchWithKeywords(neteaseSearchable, "netease", keywords, emit)
                }
                val qq = async {
                    if (!qqMusicClient.isOnlineEnabled()) return@async emptyList()
                    searchWithKeywords(qqSearchable, "qqmusic", keywords, emit)
                }
                val kugou = async {
                    if (!kugouClient.isOnlineEnabled()) return@async emptyList()
                    searchWithKeywords(kugouSearchable, "kugou", keywords, emit)
                }
                val amll = async {
                    val src = amllSource ?: return@async emptyList()
                    searchWithKeywords(amllSearchable!!, "amll", keywords, emit)
                }
                netease.await() + qq.await() + kugou.await() + amll.await()
            }
        }

        suspend fun tryCandidates(
            query: LyricMatchScorer.Query,
            candidates: List<LyricMatchScorer.Candidate>
        ): CandidatePick {
            val keywords = query.searchKeywords()
            val rankStarted = System.nanoTime()
            val ranked = LyricMatchScorer.rank(query, candidates)
            emit?.invoke(LyricFetchEvent("rank", "-", elapsedMs(rankStarted), ranked.size, keywords.first()))
            var traditionalFallback: LyricResult? = null
            var traditionalProbes = 0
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
                    "amll" -> amllSource?.fetchByCandidate(scored.candidate)?.let {
                        val parsed = OnlineLrcParser.parse(it)
                        if (parsed.lines.isNotEmpty()) parsed.copy(source = "amll") else null
                    }
                    else -> null
                }
                val hasLyrics = result != null && result.lines.isNotEmpty()
                // 只有拿到正文才判断繁简：翻译行是繁体不代表正文是繁体。
                val traditional = hasLyrics && LyricScriptDetector.isTraditionalLyrics(result!!)
                emit?.invoke(
                    LyricFetchEvent(
                        "fetch",
                        scored.candidate.source,
                        elapsedMs(started),
                        result?.lines?.size ?: 0,
                        "score=" + scored.score.toInt() +
                            if (hasLyrics) (if (traditional) " script=繁" else " script=简") else ""
                    )
                )
                if (!hasLyrics) continue
                if (!traditional) {
                    // 简体歌词：直接采用，后面的候选不必再取词。
                    return CandidatePick(simplified = result, traditional = traditionalFallback)
                }
                // 繁体：先留着当兜底，继续往后找简体的。
                if (traditionalFallback == null) traditionalFallback = result
                traditionalProbes++
                if (traditionalProbes >= MAX_TRADITIONAL_PROBES) break
            }
            return CandidatePick(simplified = null, traditional = traditionalFallback)
        }

        // 繁体兜底：三大源与 LRCLIB 都只有繁体时，至少还能显示歌词。
        var traditionalFallback: LyricResult? = null

        // ① 最精确的一级：命中即返回。
        if (primaryQuery != null) {
            val candidates = searchLevel(primaryQuery)
            if (candidates.isNotEmpty()) {
                val pick = tryCandidates(primaryQuery, candidates)
                pick.simplified?.let { return@withContext it }
                pick.traditional?.let { traditionalFallback = it }
            }
            // LRCLIB 与三大源并发竞赛：若已命中且是简体，直接采用（它不依赖候选评分）。
            val lrclibEarly = lrclibDeferred.await()
            if (lrclibEarly != null) {
                if (!LyricScriptDetector.isTraditionalLyrics(lrclibEarly)) return@withContext lrclibEarly
                if (traditionalFallback == null) traditionalFallback = lrclibEarly
            }
        }

        // ② 剩余级别并发降级：总耗时取最慢的一级，而不是逐级累加。
        if (fallbackQueries.isNotEmpty()) {
            val levelResults = coroutineScope {
                fallbackQueries.map { query -> async { query to searchLevel(query) } }.map { it.await() }
            }
            for ((query, candidates) in levelResults) {
                if (candidates.isEmpty()) continue
                val pick = tryCandidates(query, candidates)
                pick.simplified?.let { return@withContext it }
                pick.traditional?.let { if (traditionalFallback == null) traditionalFallback = it }
            }
        }

        // 三大源都没命中时使用 LRCLIB 兜底结果；LRCLIB 是繁体则用之前留存的繁体兜底。
        val lrclib = lrclibDeferred.await()
        if (lrclib != null && !LyricScriptDetector.isTraditionalLyrics(lrclib)) return@withContext lrclib
        traditionalFallback ?: lrclib
    }

    /**
     * 在单个源上按关键词优先级搜索：首个返回候选的关键词即停止。
     */
    private suspend fun searchWithKeywords(
        source: SearchableLyricSource,
        sourceName: String,
        keywords: List<String>,
        emit: ((LyricFetchEvent) -> Unit)?
    ): List<LyricMatchScorer.Candidate> {
        for (keyword in keywords) {
            val started = System.nanoTime()
            val hit = LyricFetchSupport.nullOnSuspendErrorExceptCancellation { source.search(keyword) }
                ?: emptyList()
            emit?.invoke(LyricFetchEvent("search", sourceName, elapsedMs(started), hit.size, keyword))
            if (hit.isNotEmpty()) return hit
        }
        return emptyList()
    }

    /**
     * 最多往后探测几个繁体候选。
     *
     * 每个探测都是一次网络取词，探测太多会拖慢歌词出现的速度；
     * 4 个足够覆盖「同一首歌的简繁两版 + 其它版本」这种常见排列。
     */
    private companion object {
        const val MAX_TRADITIONAL_PROBES = 4
    }

    /** 毫秒耗时（纯 Kotlin，避免引入 Android 依赖）。 */
    private fun elapsedMs(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000
}
