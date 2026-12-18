package com.ella.music.data.lyrics.online


/**
 * LRC 文本解析器（对应原反编译 W1/B0.java）
 *
 * 核心要点：
 *   - 时间戳正则 `\[(\d{1,3}):(\d{2})(?:[.:,](\d{1,4}))?\]`
 *     支持 `[mm:ss] / [mm:ss.cc] / [mm:ss.ccc]` ；毫秒按 1/2/3/4 位分别 ×100/×10/×1/÷10 归一
 *   - 剥增强行内时间戳 `<mm:ss.xx>` 与 `<start,duration>`
 *   - 无有效时间戳 → 伪同步 4000ms/行，过滤元数据头 `[ti:] [ar:] [al:] [by:] [offset:] [length:] [re:] [ve:]`
 *   - 入口清洗：去 BOM、把字面量 `\n` 换真换行、统一 `\r\n`
 */
object OnlineLrcParser {

    private val TIMESTAMP_RE = Regex("""\[(\d{1,3}):(\d{2})(?:[.:,](\d{1,4}))?\]""")
    private val INLINE_ENHANCED_RE = Regex("""<\d{1,3}:\d{2}(?:\.\d{1,4})?>|<\d+,\d+>""")
    private val META_HEADERS = setOf("ti", "ar", "al", "by", "offset", "length", "re", "ve")
    private val BOM = '\uFEFF'

    /** 入口：原始 LRC 文本 → LyricResult */
    fun parse(raw: String): LyricResult {
        // 入口清洗
        val cleaned = raw
            .trimStart(BOM)
            .replace("\\n", "\n")
            .replace("\r\n", "\n")
            .trim()

        if (cleaned.isEmpty()) return LyricResult(emptyList(), isSynced = false)

        val lines = mutableListOf<LyricLine>()
        var hasTimestamp = false
        val nonMetaLines = mutableListOf<String>()

        for (rawLine in cleaned.lines()) {
            val stripped = INLINE_ENHANCED_RE.replace(rawLine, "").trim()
            if (stripped.isEmpty()) continue

            // 元数据头过滤
            val headMatch = Regex("""^\[(\w+):.*\]$""").matchEntire(stripped)
            if (headMatch != null && headMatch.groupValues[1].lowercase() in META_HEADERS) continue

            val tsIter = TIMESTAMP_RE.findAll(rawLine).iterator()
            val textPart = TIMESTAMP_RE.replace(stripped, "").trim()
            if (textPart.isEmpty() && !tsIter.hasNext()) continue

            if (tsIter.hasNext()) {
                hasTimestamp = true
                // 同一行可能有多个时间戳（LRC 允许多轨时间戳共用同一句歌词）
                for (m in tsIter) {
                    val ts = m.value
                    val mm = m.groupValues[1].toLong()
                    val ss = m.groupValues[2].toLong()
                    val frac = m.groupValues[3]
                    val msFrac = when (frac?.length ?: 0) {
                        1 -> (frac.toLong() * 100L)
                        2 -> (frac.toLong() * 10L)
                        3 -> frac.toLong()
                        4 -> frac.toLong() / 10L
                        else -> 0L
                    }
                    val totalMs = mm * 60_000L + ss * 1000L + msFrac
                    lines += LyricLine(totalMs, textPart)                }
            } else {
                nonMetaLines += textPart
            }
        }

        return if (hasTimestamp) {
            lines.sort()
            LyricResult(lines, isSynced = true, hasWordTiming = false, source = null)
        } else {
            // 伪同步，4000ms 间隔
            val pseudo = nonMetaLines.mapIndexed { idx, text ->
                LyricLine(idx * 4000L, text)
            }
            LyricResult(pseudo, isSynced = false, hasWordTiming = false, source = null)
        }
    }
    /** 把 LyricResult 反序列化回 [mm:ss.cc]text 格式（供外部接口返回纯文本歌词用） */
    fun serialize(result: LyricResult): String {
        val sb = StringBuilder()
        for (line in result.lines) {
            if (result.isSynced) {
                val totalSec = line.timestampMs / 1000L
                val mm = (totalSec / 60).toInt()
                val ss = (totalSec % 60).toInt()
                val ms = (line.timestampMs % 1000L).toInt()
                val cs = ms / 10  // 厘秒
                sb.appendLine("[${mm.toString().padStart(2, '0')}:${ss.toString().padStart(2, '0')}.${cs.toString().padStart(2, '0')}]${line.text}")
            } else {
                sb.appendLine(line.text)
            }
        }
        return sb.toString()
    }
}
