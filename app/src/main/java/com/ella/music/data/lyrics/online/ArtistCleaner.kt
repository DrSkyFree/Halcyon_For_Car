package com.ella.music.data.lyrics.online

/**
 * 歌手名清洗（对应原反编译 W1/H0.java 的 cleanArtist，语义还原）
 *
 * 清洗比曲名宽松：
 *   - 去掉 "Various Artists / 群星 / 未知艺术家 / Unknown Artist" → 返回空串，调用方据此走兜底全文检索
 *   - 剥括号修饰词（同曲名规则）
 *   - trim
 */
object ArtistCleaner {

    private val GENERIC_PLACEHOLDERS = setOf(
        "various artists", "群星", "未知艺术家", "unknown artist",
        "unknown", "未知"
    )

    private val PAREN_MOD_RE = Regex(
        """\s*[\(\[\{【（].*?(Live|Remaster|Remix|Edit|Album Version|Explicit|Hi-Res|24bit|96kHz|无损|精选|纯音乐|伴奏|Instrumental|Version|Official).*?[\)\]\}】）]""",
        RegexOption.IGNORE_CASE
    )

    fun clean(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.lowercase() in GENERIC_PLACEHOLDERS) return ""
        return PAREN_MOD_RE.replace(trimmed, "").trim()
    }
}
