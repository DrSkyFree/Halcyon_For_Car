package com.ella.music.data.lyrics.online

import org.json.JSONObject

/**
 * 网易云 YRC 逐字歌词归一化器 → SPL 格式
 *
 * 技术来源：bbplayer packages/splash/src/converter/netease.ts（parseYrc）
 * YRC 行格式：
 *   - JSON 行：`{"t":10240,"c":[{"tx":"Word1"},{"tx":"Word2"}]}`（手机端逐字）
 *   - 标准行：`[start,duration](start,dur,0)word1(start,dur,0)word2...`
 *   - 普通 LRC 行原样保留（[mm:ss:xx] 冒号毫秒归一为 [mm:ss.xx]）
 *
 * 输出为 SPL：`[mm:ss.SSS]word1<mm:ss.SSS>word2<mm:ss.SSS>`
 */
object YrcConverter {

    private val STD_LRC_LINE_RE = Regex("""^(?:\[\d{1,2}:\d{1,2}(?:[.:]\d{1,3})?\])+""")
    private val META_LINE_RE = Regex("""^\[[a-zA-Z]+:""")
    private val YRC_LINE_RE = Regex("""^\[(\d+),(\d+)\](.*)""")
    private val WORD_RE = Regex("""\((\d+),(\d+),(\d+)\)([^(]*)""")

    fun parseYrc(yrcContent: String): String {
        val out = StringBuilder()
        for (rawLine in yrcContent.split("\n")) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            // ① JSON 行（t + c[].tx）
            if (line.startsWith("{") && line.endsWith("}")) {
                runCatching {
                    val json = JSONObject(line)
                    val text = json.optJSONArray("c")
                        ?.let { arr -> (0 until arr.length()).joinToString("") { arr.getJSONObject(it).optString("tx") } }
                        ?: return@runCatching
                    val t = json.optLong("t", 0L)
                    out.appendLine("[${SplParser.formatSplTime(t)}]$text")
                }
                continue
            }

            // ② 标准 LRC 行 / 元数据行：冒号毫秒归一为点号
            if (STD_LRC_LINE_RE.containsMatchIn(line) || META_LINE_RE.containsMatchIn(line)) {
                out.appendLine(line.replace(Regex("""\[(\d{1,2}):(\d{1,2}):(\d{1,3})\]"""), "[$1:$2.$3]"))
                continue
            }

            // ③ YRC 行：[startMs,durationMs](wordStart,wordDur,0)word...
            val m = YRC_LINE_RE.find(line) ?: continue
            val lineStart = m.groupValues[1].toLong()
            val content = m.groupValues[3]

            val words = StringBuilder()
            var lastWordEnd = lineStart
            for (w in WORD_RE.findAll(content)) {
                val wordStart = w.groupValues[1].toLong()
                val wordDur = w.groupValues[2].toLong()
                val wordEnd = wordStart + wordDur
                val text = w.groupValues[4]

                when {
                    wordStart > lastWordEnd -> {
                        // 词间有间隔：显式结束上一个词，再开新词
                        words.append("<${SplParser.formatSplTime(lastWordEnd)}>")
                        words.append("<${SplParser.formatSplTime(wordStart)}>$text")
                    }
                    words.isEmpty() -> words.append(text) // 首词起始即行起始
                    else -> words.append("<${SplParser.formatSplTime(wordStart)}>$text")
                }
                lastWordEnd = wordEnd
            }

            out.appendLine("[${SplParser.formatSplTime(lineStart)}]$words<${SplParser.formatSplTime(lastWordEnd)}>")
        }
        return out.toString().trimEnd('\n')
    }
}
