package com.ella.music.data.lyrics.online

import com.ella.music.data.SimplifiedChineseConverter

/**
 * 歌词繁简判定。
 *
 * 车机只发简体中文，但各大歌词站同一首歌常常同时挂着简繁两个版本，
 * 自动取词若不挑，很容易整屏繁体。
 *
 * 判定依据是内置的繁→简对照表：文本里出现「繁体专属字」
 * （在对照表里作为繁体出现、且繁简字形不同的字）才算繁体。
 *
 * 门槛：繁体字至少 2 个，且占汉字数的 2% 以上——
 * 歌名里偶尔夹一两个繁体字不算，通篇繁体才算。
 */
internal object LyricScriptDetector {

    /** 繁体字占比门槛（百分比）。 */
    private const val TRADITIONAL_RATIO_PERCENT = 2

    /** 最少繁体字数：低于这个数视为个别用字，不判繁体。 */
    private const val MIN_TRADITIONAL_CHARS = 2

    /**
     * 文本里是否出现繁体字（哪怕只有一个）。
     *
     * 与 [isTraditionalText] 的区别：那个用于整段歌词判定（要求占比），
     * 这个用于歌名/标题这类短文本的排序信号——短标题里一个字就能说明版本。
     */
    fun containsTraditionalChar(text: String): Boolean =
        SimplifiedChineseConverter.traditionalCharCount(text) > 0

    /** 一段文本是不是繁体。 */
    fun isTraditionalText(text: String): Boolean {
        if (text.isEmpty()) return false
        val traditional = SimplifiedChineseConverter.traditionalCharCount(text)
        if (traditional < MIN_TRADITIONAL_CHARS) return false
        val cjk = SimplifiedChineseConverter.cjkCharCount(text)
        if (cjk <= 0) return false
        return traditional * 100 >= cjk * TRADITIONAL_RATIO_PERCENT
    }

    /**
     * 一份歌词是不是繁体。
     *
     * 只看正文行，不看翻译与罗马音：翻译行是繁体并不代表正文是繁体。
     */
    fun isTraditionalLyrics(result: LyricResult): Boolean {
        var traditional = 0
        var cjk = 0
        for (line in result.lines) {
            traditional += SimplifiedChineseConverter.traditionalCharCount(line.text)
            cjk += SimplifiedChineseConverter.cjkCharCount(line.text)
        }
        if (traditional < MIN_TRADITIONAL_CHARS) return false
        if (cjk <= 0) return false
        return traditional * 100 >= cjk * TRADITIONAL_RATIO_PERCENT
    }
}
