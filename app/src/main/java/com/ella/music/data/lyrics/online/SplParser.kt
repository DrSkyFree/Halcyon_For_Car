package com.ella.music.data.lyrics.online


/**
 * SPL (Salt Player Lyrics) 格式解析器
 *
 * 技术来源：bbplayer（https://github.com/bbplayer-app/bbplayer）packages/splash
 * SPL 规范在标准 LRC 基础上扩展：
 *   - 行内逐字时间标签 `<mm:ss.xxx>`：`[00:10.000]Hello<00:11.200>World<00:12.000>`
 *     （标签在词前 = 该词开始时间；行尾独立标签 = 行结束时间）
 *   - 同一时间戳重复行 = 该行翻译/罗马音（合并时按匹配度 ≥20% 判定）
 *   - 时间戳毫秒支持 1~6 位数字
 *
 * 主入口 [parseSpl] 产出带逐字 spans 的 LyricResult；
 * [parseAndMerge] 在此之上按时间戳对齐合并翻译与罗马音。
 */
object SplParser {

    private val META_RE = Regex("""^\[([a-zA-Z]+):(.*)\]$""")
    private val LEADING_TIME_RE = Regex("""^(\[(-?\d{1,3}):(-?\d{1,2})\.(\d{1,6})\])+""")
    private val SINGLE_TIME_RE = Regex("""\[(-?\d{1,3}):(-?\d{1,2})\.(\d{1,6})\]""")
    private val SPAN_SPLIT_RE = Regex("""([<\[]\d{1,3}:\d{1,2}\.\d{1,6}[>\]])""")
    private val TIME_NUM_RE = Regex("""(-?\d{1,3}):(-?\d{1,2})\.(\d{1,6})""")

    /** 解析 [mm:ss.xxx] / [mm:ss.xx] / [h:mm:ss.xxxxxx] 时间标签为毫秒（带/不带括号均可） */
    fun parseTimeTag(tag: String): Long {
        val m = TIME_NUM_RE.find(tag) ?: return 0L
        val h = m.groupValues[1].let { it.toLong().let { v -> if (v >= 100) v / 100 else 0 } }
        val min = m.groupValues[1].toLong().let { v -> if (v >= 100) v % 100 else v }
        val sec = m.groupValues[2].toLong()
        val fracStr = m.groupValues[3]
        val frac = when (fracStr.length) {
            0 -> 0L
            1 -> fracStr.toLong() * 100
            2 -> fracStr.toLong() * 10
            3 -> fracStr.toLong()
            else -> fracStr.take(3).toLong()
        }
        return h * 3_600_000 + min * 60_000 + sec * 1000 + frac
    }

    /** SPL 格式化：毫秒 → mm:ss.SSS */
    fun formatSplTime(ms: Long): String {
        val m = if (ms < 0) 0L else ms
        val totalSec = m / 1000
        val mm = (totalSec / 60).toString().padStart(2, '0')
        val ss = (totalSec % 60).toString().padStart(2, '0')
        val sss = (m % 1000).toString().padStart(3, '0')
        return "$mm:$ss.$sss"
    }

    /** SPL/LRC 文本 → 行列表（含逐字 spans） */
    fun parseSpl(content: String): List<LyricLine> {
        val rawLinesMap = LinkedHashMap<Long, MutableList<RawLine>>()
        var lastTimestamps: List<Long>? = null

        val lines = content.split(Regex("\r?\n"))
        for ((index, originalLine) in lines.withIndex()) {
            val line = originalLine.trim()
            if (line.isEmpty()) continue
            if (META_RE.matches(line)) continue

            val leading = LEADING_TIME_RE.find(line)
            if (leading == null) {
                // 无时间戳行：关联到上一行的时间戳（多轨共用）
                val ts = lastTimestamps
                if (ts != null) {
                    for (t in ts) rawLinesMap.getOrPut(t) { mutableListOf() }
                    ts.forEach { t -> rawLinesMap[t]?.add(RawLine(index + 1, line)) }
                }
                continue
            }

            val contentPart = line.substring(leading.value.length)
            val extracted = SINGLE_TIME_RE.findAll(leading.value).map { parseTimeTag(it.value) }
                .sorted()
                .toList()
            if (extracted.isEmpty()) continue
            lastTimestamps = extracted
            for (t in extracted) {
                rawLinesMap.getOrPut(t) { mutableListOf() }.add(RawLine(index + 1, contentPart))
            }
        }

        val sortedTimes = rawLinesMap.keys.sorted()
        val result = mutableListOf<LyricLine>()

        for ((i, startTime) in sortedTimes.withIndex()) {
            val candidates = rawLinesMap[startTime] ?: continue
            val main = candidates.first()
            // 同时间戳的后续行视为翻译/罗马音候选（合并阶段按匹配度筛选）
            val translationRaw = candidates.getOrNull(1)?.content

            val (line, explicitEnd) = parseSpans(main.content, startTime)
            val endTime = explicitEnd
                ?: (sortedTimes.getOrNull(i + 1) ?: (startTime + 10_000L))

            val fixed = line.copy(
                spans = line.spans.map { s ->
                    if (s.endTimeMs <= s.startTimeMs) s.copy(endTimeMs = endTime) else s
                }
            )
            result += if (translationRaw != null && translationRaw.isNotBlank()) {
                fixed.copy(translation = translationRaw)
            } else {
                fixed
            }
        }
        return result
    }

    /** 解析行内逐字标签，返回主行 + 显式行结束时间 */
    private fun parseSpans(rawContent: String, lineStartTime: Long): Pair<LyricLine, Long?> {
        // 手工切分：时间标签与文本交替（Regex.split 不保留捕获组分隔符）
        val parts = mutableListOf<String>()
        var lastIdx = 0
        for (m in SPAN_SPLIT_RE.findAll(rawContent)) {
            if (m.range.first > lastIdx) parts += rawContent.substring(lastIdx, m.range.first)
            parts += m.value
            lastIdx = m.range.last + 1
        }
        if (lastIdx < rawContent.length) parts += rawContent.substring(lastIdx)

        val spans = mutableListOf<LyricSpan>()
        var currentTime = lineStartTime
        var explicitEnd: Long? = null
        val fullText = StringBuilder()
        var hasInlineTag = false

        var i = 0
        while (i < parts.size) {
            val part = parts[i]
            val isTimeTag = SPAN_SPLIT_RE.matches(part)
            if (!isTimeTag) {
                if (part.isNotEmpty()) {
                    spans += LyricSpan(part, currentTime, 0L)
                    fullText.append(part)
                }
            } else {
                hasInlineTag = true
                val time = parseTimeTag(part)
                if (time >= currentTime) {
                    // 关闭上一个小节
                    val last = spans.lastOrNull()
                    if (last != null && last.endTimeMs <= last.startTimeMs) {
                        spans[spans.size - 1] = last.copy(endTimeMs = time)
                    }
                    currentTime = time
                    // 仅行尾独立标签（后面没有更多文本）才视为行结束时间
                    if (i == parts.size - 1) explicitEnd = time
                }
                // 时间倒退标签忽略
            }
            i++
        }
        // 末尾是文本（无结束标签）→ 行无显式结束
        if (parts.isNotEmpty() && !SPAN_SPLIT_RE.matches(parts.last())) {
            explicitEnd = null
        }
        // 无行内标签 → 非逐字行，spans 置空（避免 hasWordTiming 误判）
        if (!hasInlineTag) {
            return LyricLine(lineStartTime, fullText.toString(), spans = emptyList()) to explicitEnd
        }
        return LyricLine(lineStartTime, fullText.toString(), spans = spans) to explicitEnd
    }

    /** 次要歌词（翻译/罗马音）与主歌词时间轴匹配度 ≥20% 才合并 */
    private fun isMatch(mainLines: List<LyricLine>, secondaryLines: List<LyricLine>): Boolean {
        if (secondaryLines.isEmpty()) return false
        val mainTimestamps = mainLines.map { it.timestampMs }.toSet()
        val matched = secondaryLines.count { it.timestampMs in mainTimestamps }
        return matched.toDouble() / secondaryLines.size >= 0.2
    }

    /**
     * 解析并合并主歌词、翻译、罗马音（对应 bbplayer parseAndMergeLyrics）
     * @param lrc     主歌词（SPL/LRC/YRC 已归一化文本）
     * @param tlyric  翻译歌词原文
     * @param romalrc 罗马音歌词原文
     */
    fun parseAndMerge(lrc: String, tlyric: String?, romalrc: String?): LyricResult {
        val mainLines = runCatching { parseSpl(lrc) }.getOrElse { emptyList() }
        if (mainLines.isEmpty()) return LyricResult(emptyList(), isSynced = false)

        fun mapSecondary(raw: String?): Map<Long, String>? {
            if (raw.isNullOrBlank()) return null
            val parsed = runCatching { parseSpl(raw) }.getOrNull() ?: return null
            if (!isMatch(mainLines, parsed)) return null
            return parsed.associate { it.timestampMs to it.text }
        }

        val translationMap = mapSecondary(tlyric)
        val romajiMap = mapSecondary(romalrc)

        val merged = mainLines.map { line ->
            line.copy(
                translation = translationMap?.get(line.timestampMs),
                romaji = romajiMap?.get(line.timestampMs)
            )
        }
        val hasWord = merged.any { it.hasWordSpans }
        return LyricResult(merged, isSynced = true, hasWordTiming = hasWord)
    }

    private data class RawLine(val lineNumber: Int, val content: String)
}
