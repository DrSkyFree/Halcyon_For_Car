package com.ella.music.data.parser

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.LyricWord
import kotlin.math.abs

/**
 * 车机版裁剪说明（D-03）：原实现位于 data/netease/NeteaseLyrics.kt，与网易云账号耦合。
 * 这里只保留其中与账号无关的「歌词文本解析」能力：
 * YRC（逐字歌词）解析与译文/音译合并，保证车机版仍能解析逐字歌词与合并多语歌词。
 */

/** YRC 逐字歌词解析：行时间戳为绝对毫秒，逐字时间戳同样是绝对毫秒。 */
internal fun parseYrcLyrics(raw: String): List<LyricLine> {
    val linePattern = Regex("""^\[(\d+),(\d+)](.*)$""")
    val wordPattern = Regex("""\((\d+),(\d+),\d+\)""")
    // NetEase YRC marks every word with a three-field tuple `(start,duration,0)`.
    // QQ QRC uses two fields `(start,duration)` and Kuwo KRC uses `<start,duration,0>`
    // angle brackets, yet all three share the same `[start,duration]` line header.
    // Without this content-level check the YRC reader swallows QRC / KRC input and the
    // dedicated parsers in EllaLyricsParser never get a chance to run.
    if (!wordPattern.containsMatchIn(raw)) return emptyList()
    return raw.lineSequence().mapNotNull { line ->
        val header = linePattern.matchEntire(line.trim()) ?: return@mapNotNull null
        val start = header.groupValues[1].toLongOrNull() ?: return@mapNotNull null
        val duration = header.groupValues[2].toLongOrNull() ?: return@mapNotNull null
        val content = header.groupValues[3]
        val markers = wordPattern.findAll(content).toList()
        if (markers.isEmpty()) {
            val plainText = content.cleanLyricText()
            if (plainText.isIgnorableLyricText()) return@mapNotNull null
            return@mapNotNull LyricLine(
                timeMs = start,
                text = plainText,
                words = emptyList(),
                hasExplicitWordTiming = false,
                endMs = (start + duration).takeIf { duration > 0L }
            )
        }
        val words = markers.mapIndexedNotNull { index, marker ->
            val time = marker.groupValues[1].toLongOrNull() ?: return@mapIndexedNotNull null
            val length = marker.groupValues[2].toLongOrNull() ?: return@mapIndexedNotNull null
            val text = content.substring(marker.range.last + 1, markers.getOrNull(index + 1)?.range?.first ?: content.length)
            text.takeIf { it.isNotEmpty() }?.let { LyricWord(it, time, time + length) }
        }
        if (words.isEmpty()) return@mapNotNull null
        val joinedText = words.joinToString("") { it.text }
        val hasWordTiming = words.size > 1 || !joinedText.hasMultipleSingableUnits()
        LyricLine(
            timeMs = start,
            text = joinedText,
            words = if (hasWordTiming) words else emptyList(),
            hasExplicitWordTiming = hasWordTiming,
            endMs = maxOf(start + duration, words.last().endMs)
        )
    }.sortedBy { it.timeMs }.toList().stripWholeLineOnlyWordTiming()
}

/** 把译文/音译行按时间戳合并进主歌词行（车机版本地歌词与在线取词都走这里）。 */
internal fun mergeLyricCompanions(
    lines: List<LyricLine>, translation: String, pronunciation: String
): List<LyricLine> {
    fun parse(raw: String) = if (raw.isBlank()) emptyList() else EllaLyricsParser.parse(raw).lyrics
    val translations = parse(translation)
    val pronunciations = parse(pronunciation)
    fun match(entries: List<LyricLine>, line: LyricLine): LyricLine? =
        entries.firstOrNull { it.timeMs == line.timeMs } ?: entries.minByOrNull { abs(it.timeMs - line.timeMs) }
            ?.takeIf { abs(it.timeMs - line.timeMs) <= 500L }
    return lines.map { line ->
        val roman = match(pronunciations, line)
        line.copy(
            translation = match(translations, line)?.text?.takeIf(String::isNotBlank) ?: line.translation,
            pronunciation = roman?.text?.takeIf(String::isNotBlank) ?: line.pronunciation,
            pronunciationWords = roman?.words?.takeIf { it.isNotEmpty() } ?: line.pronunciationWords
        )
    }
}
