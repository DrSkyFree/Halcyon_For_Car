package com.ella.music.viewmodel

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.primaryEndMs

internal const val LEADING_ZERO_LYRIC_SUPPRESSION_MS = 750L

internal data class LyricIndexResult(
    val index: Int,
    val suppressedLeadingZero: Boolean
)

/**
 * 可见歌词行的下标（其余是占位符 / 纯时间戳行，不参与显示）。
 *
 * 播放期间每 100 ms 都要定位当前行。旧实现每次都反向扫描整张歌词表，
 * 并且对每行的每个字段跑一次「是否只是时间戳」的正则匹配，逐词歌词还要再跑一遍，
 * 一秒下来是数千次正则调用加同频的临时对象分配。
 * 歌词表只在换歌 / 改偏移时变化，因此把可见行下标预计算出来，
 * 定位时只做二分查找，热路径上不再跑正则。
 */
internal fun visibleLyricIndices(lyrics: List<LyricLine>): IntArray {
    if (lyrics.isEmpty()) return IntArray(0)
    val indices = IntArray(lyrics.size)
    var count = 0
    for (i in lyrics.indices) {
        if (lyrics[i].hasVisibleLyricText()) {
            indices[count++] = i
        }
    }
    return if (count == indices.size) indices else indices.copyOf(count)
}

internal fun currentLyricIndexAt(
    positionMs: Long,
    lyrics: List<LyricLine>,
    suppressLeadingZero: Boolean
): LyricIndexResult =
    currentLyricIndexAt(positionMs, lyrics, visibleLyricIndices(lyrics), suppressLeadingZero)

/**
 * 用预计算好的可见行下标定位当前歌词行。
 *
 * 语义与旧的全表反扫完全一致：
 * - 先找最后一个「窗口覆盖当前位置」的可见行；
 * - 找不到（行间空隙、纯占位行、越过短歌词末尾）时停在最近开始的可见行，
 *   而不是回到 -1，否则迷你歌词会先闪回第一行再跳回去。
 */
internal fun currentLyricIndexAt(
    positionMs: Long,
    lyrics: List<LyricLine>,
    visibleIndices: IntArray,
    suppressLeadingZero: Boolean
): LyricIndexResult {
    if (lyrics.isEmpty() || visibleIndices.isEmpty()) {
        return LyricIndexResult(index = -1, suppressedLeadingZero = false)
    }

    // 二分定位最后一个 timeMs <= positionMs 的可见行。
    var low = 0
    var high = visibleIndices.size - 1
    var slot = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (lyrics[visibleIndices[mid]].timeMs <= positionMs) {
            slot = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }

    var index = -1
    if (slot >= 0) {
        // 从候选行往前找窗口真正覆盖当前位置的行：正常情况一次命中，
        // 只有行重叠或空隙才会多走几步（与旧实现同语义）。
        var probe = slot
        while (probe >= 0) {
            val lineIndex = visibleIndices[probe]
            val line = lyrics[lineIndex]
            val endMs = line.primaryEndMs(nextLine = lyrics.getOrNull(lineIndex + 1))
            if (positionMs >= line.timeMs && positionMs < endMs) {
                index = lineIndex
                break
            }
            probe--
        }
        if (index == -1) {
            // 行间空隙：停在最近开始的可见行。
            index = visibleIndices[slot]
        }
    }

    val shouldSuppressLeadingZero = suppressLeadingZero &&
        lyrics.getOrNull(index)?.timeMs == 0L &&
        positionMs in 0L until LEADING_ZERO_LYRIC_SUPPRESSION_MS

    return LyricIndexResult(
        index = if (shouldSuppressLeadingZero) -1 else index,
        suppressedLeadingZero = shouldSuppressLeadingZero
    )
}

private fun LyricLine.hasVisibleLyricText(): Boolean {
    val textFields = listOf(text, translation, pronunciation, backgroundText, backgroundTranslation)
    if (textFields.any { value -> value.hasDisplayableLyricText() }) return true
    return words.any { it.text.hasDisplayableLyricText() } ||
        pronunciationWords.any { it.text.hasDisplayableLyricText() } ||
        backgroundWords.any { it.text.hasDisplayableLyricText() }
}

private fun String?.hasDisplayableLyricText(): Boolean {
    if (isNullOrBlank()) return false
    return !trim().isTimestampOnlyLyricText()
}

private fun String.isTimestampOnlyLyricText(): Boolean =
    replace(',', '.').let { text ->
        timestampOnlyLyricTextRegex.matches(text)
    }

private val timestampOnlyLyricTextRegex = Regex(
    """^\s*(?:\[\d{1,2}:\d{2}(?:[.:]\d{1,3})?]|\[\d{1,2}:\d{2}]|<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>)(?:\s*(?:\[\d{1,2}:\d{2}(?:[.:]\d{1,3})?]|\[\d{1,2}:\d{2}]|<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>))*\s*$"""
)
