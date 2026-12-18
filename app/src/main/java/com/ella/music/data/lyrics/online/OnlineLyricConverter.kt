package com.ella.music.data.lyrics.online

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.LyricWord

/** 把在线歌词结果（online 包模型）转换为 APP 播放页使用的歌词行模型。 */
object OnlineLyricConverter {
    fun toAppLines(result: LyricResult): List<LyricLine> = result.lines.map { line ->
        LyricLine(
            timeMs = line.timestampMs,
            text = line.text,
            words = line.spans.map { LyricWord(it.text, it.startTimeMs, it.endTimeMs) },
            translation = line.translation,
            pronunciation = line.romaji,
        )
    }
}
