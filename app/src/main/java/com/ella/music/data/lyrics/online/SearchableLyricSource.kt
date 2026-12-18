package com.ella.music.data.lyrics.online

import com.ella.music.data.lyrics.online.LyricMatchScorer.Candidate



/**
 * 可搜索歌词源的统一聚合接口
 *
 * 各源客户端（网易/QQ/酷狗/LRCLIB）实现 [search]，返回源无关 Candidate 列表；
 * [fetchByCandidate] 按用户选定候选取歌词。
 *
 * 用途：① 自动匹配阶段评分择优（LyricsManager 三级关键词循环）
 *      ② 手动搜索弹层（ManualSearchService 聚合多源 → 用户选定 → 取词）
 */
interface SearchableLyricSource {
    val sourceName: String

    /** 关键词搜索，返回候选列表（≤10 条；源不可用/网络失败返回空列表） */
    suspend fun search(keyword: String): List<Candidate>

    /** 按候选取歌词，返回归一化前的原始 LRC/SPL 文本（null = 失败） */
    suspend fun fetchByCandidate(candidate: Candidate): String?
}

/** 统一聚合的搜索结果（手动搜索弹层数据模型） */
data class AggregatedResult(
    val scored: List<LyricMatchScorer.Scored>,
    val unmatched: List<Candidate>,
)
