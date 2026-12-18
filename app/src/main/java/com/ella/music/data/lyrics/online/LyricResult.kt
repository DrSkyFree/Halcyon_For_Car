package com.ella.music.data.lyrics.online

/** LRC 歌词单行：毫秒时间戳 + 文本 */
data class LyricLine(
    val timestampMs: Long,
    val text: String,
    /** 翻译（来自 tlyric，按时间戳对齐） */
    val translation: String? = null,
    /** 罗马音（来自 romalrc，按时间戳对齐） */
    val romaji: String? = null,
    /** 逐字时间轴片段（SPL 增强行内标签 <mm:ss.xxx>），空列表 = 整行级歌词 */
    val spans: List<LyricSpan> = emptyList(),
) : Comparable<LyricLine> {
    val hasWordSpans: Boolean get() = spans.isNotEmpty()
    override fun compareTo(other: LyricLine) = timestampMs.compareTo(other.timestampMs)
}

/** 逐字（word-level）歌词片段，源自 SPL 行内时间标签或 YRC 逐字 JSON */
data class LyricSpan(
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
) {
    val durationMs: Long get() = endTimeMs - startTimeMs
}

/**
 * 统一歌词结果（对应原反编译 LyricResult.java）
 * @param lines      解析后的行列表；同步歌词按 timestamp 排序，纯文本则是伪同步
 * @param isSynced   true = 带时间戳的同步歌词；false = 纯文本/伪同步
 * @param isFallback true = 兜底占位歌词，永不写入 LRU 缓存
 * @param hasWordTiming true = 至少一行含逐字时间轴（SPL/YRC）
 * @param source 歌词来源标识（netease/qqmusic/kugou/lrclib/local/server/fallback）
 */
data class LyricResult(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val isFallback: Boolean = false,
    val hasWordTiming: Boolean = false,
    val source: String? = null
)
