package com.ella.music.data.lyrics.online

/**
 * LRCLIB 专用曲名清洗（对应原反编译 W1/H0.java:959-985，cleanTitle）
 *
 * 设计意图：本地文件/自建服务器返回的曲名常带序号、扩展名、(Live)/(DJ版)、音质水印等修饰，
 * LRCLIB 收录的是发行版标准曲名，不清洗几乎必然 404。
 *
 * 五步处理：
 *   ① 剥扩展名（.mp3 / .flac / .wav / .m4a / .aac / .ogg / .dsd / .dsf / .ape / .alac / .opus / .wma）
 *   ② 剥文件名前导序号（"01." / "1 -" / "3_" / "12、" 等）
 *   ③ "歌手 - 曲名" 形态：若首个 " - " 后半段非空，取后半段
 *   ④ 剥括号修饰词（中英括号全包）：(Live/Remaster/Remix/Edit/Album Version/Explicit/Hi-Res/24bit/96kHz/flac/wav/mp3/无损/精选/纯音乐/伴奏/Instrumental/Version/Official)
 *   ⑤ 剥尾分隔符并 trim
 *   全空则回退原始输入，保证总有查询串
 */
object TitleCleaner {

    private val EXT_RE = Regex("""\.(mp3|flac|wav|m4a|aac|ogg|dsd|dsf|ape|alac|opus|wma)$""", RegexOption.IGNORE_CASE)
    private val LEADING_NUMBER_RE = Regex("""^\d{1,3}[\.\-\s_、]+\s*""")
    private val PAREN_MOD_RE = Regex(
        """\s*[\(\[\{【（].*?(Live|Remaster|Remix|Edit|Album Version|Explicit|Hi-Res|24bit|96kHz|flac|wav|mp3|无损|精选|纯音乐|伴奏|Instrumental|Version|Official).*?[\)\]\}】）]""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_SEPARATORS = charArrayOf(' ', '-', '_', '.', '\u2014', '\u00B7', ':', '\uFF1A')

    fun clean(raw: String): String {
        var s = raw.trim()
        // ① 扩展名
        s = EXT_RE.replace(s, "")
        // ② 前导序号
        s = LEADING_NUMBER_RE.replace(s, "")
        // ③ 歌手 - 曲名 形态
        if (s.contains(" - ")) {
            val parts = s.split(" - ", limit = 2)
            if (parts.size >= 2 && parts[1].isNotBlank()) {
                s = parts[1].trim()
            }
        }
        // ④ 括号修饰词
        s = PAREN_MOD_RE.replace(s, "")
        // ⑤ 剥尾分隔符 + trim
        s = s.trimEnd(*TRAILING_SEPARATORS).trim()
        return s.ifBlank { raw.trim() }
    }
}
