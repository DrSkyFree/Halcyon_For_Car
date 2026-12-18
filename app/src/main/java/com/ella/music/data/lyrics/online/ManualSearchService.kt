package com.ella.music.data.lyrics.online

import com.ella.music.data.lyrics.online.LyricMatchScorer.Candidate


import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 手动搜索服务：聚合多源搜索 → 评分排序 → 用户选定取词
 *
 * 技术来源（借鉴）：
 *   - LDDC GUI 流程：本地匹配失败 → 弹搜索框（预填解析结果）→ 结果表（歌名/歌手/时长/来源）
 *     → 用户选定 → 预览/保存（https://github.com/chenmozhijin/LDDC）
 *   - 163MusicLyrics：精确查（关键词）与模糊查双入口，失败项逐条进手动队列
 *
 * 车机 UX 链路（LyricsManager 全链失败显示「暂无歌词 + 手动搜索」入口后）：
 *   ① searchAll(title, artist, durationMs)：预填标签信息聚合搜索，返回按分排序候选
 *   ② 用户在弹层可修改歌名/歌手重新 searchAll
 *   ③ 用户选定 Candidate → fetchLyrics(candidate) → LyricResult 呈现
 */
class ManualSearchService(
    private val sources: List<SearchableLyricSource>,
    private val minScore: Double = LyricMatchScorer.MIN_SCORE,
) {

    private val http get() = LyricsHttp.shared

    /**
     * 聚合搜索：所有源并行查询同一关键词，汇总候选统一评分排序。
     * 单源失败/为空不影响其他源。
     */
    suspend fun searchAll(keyword: String, title: String, artist: String, durationMs: Long = 0): AggregatedResult =
        withContext(Dispatchers.IO) {
            val candidates = sources.flatMap { source ->
                runCatching { source.search(keyword) }.getOrDefault(emptyList())
            }
            rankCandidates(candidates, title, artist, durationMs)
        }

    /** 用户选定候选取歌词（返回原始 LRC 文本，调用方用 SplParser.parseAndMerge 归一化） */
    suspend fun fetchLyrics(candidate: Candidate): String? {
        val source = sources.firstOrNull { it.sourceName == candidate.source } ?: return null
        return runCatching { source.fetchByCandidate(candidate) }.getOrNull()
    }

    /**
     * 对候选统一评分排序：
     *   - score ≥ minScore 进入 scored（高置信度，UI 顶部展示）
     *   - 未达标的保留在 unmatched（低置信度，仍展示给用户选择，不丢弃）
     *   - 时长差 >4s 的候选两个桶都不进（视为不同曲目）
     */
    private fun rankCandidates(
        candidates: List<Candidate>,
        title: String,
        artist: String,
        durationMs: Long
    ): AggregatedResult {
        val query = LyricMatchScorer.Query(title, artist, durationMs = durationMs)
        val computed = candidates.mapNotNull { cand -> LyricMatchScorer.compute(query, cand) }
        val scored = computed.filter { it.score >= minScore }.sortedByDescending { it.score }
        val unmatched = computed.filter { it.score < minScore }
            .sortedByDescending { it.score }
            .map { it.candidate }
        return AggregatedResult(scored, unmatched)
    }
}
