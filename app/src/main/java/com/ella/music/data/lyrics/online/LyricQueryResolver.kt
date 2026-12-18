package com.ella.music.data.lyrics.online

/**
 * 歌词查询解析器：本地音频 → 多级搜索关键词
 *
 * 技术来源（借鉴）：
 *   - LDDC core/auto_fetch.py：artist-title → title → filename 三级关键词降级
 *   - Music Assistant local-files 规则：仅用 " - " 分割文件名，首段 artist 其余 title；
 *     无分隔符整串作 title（https://beta.music-assistant.io/music-providers/local-files/）
 *   - MusicBrainz Picard "Tags from Filenames"：可配 pattern 提取（本实现取其常用启发式）
 *
 * 三级策略（getSearchQueries 返回顺序即搜索优先级）：
 *   ① 有标签：Query(title+artist) 精确匹配 → ② Query(仅 title) 降级
 *   ③ 无标签：文件名拆分（轨号剥除 → " - " 分段 → 括注剥除存 tag）→ 模糊匹配
 */
object LyricQueryResolver {

    /** 解析后的查询：文件名来源时 parsedFromFile=true，title 可能为括注剥离后的主体 */
    data class Resolved(
        val queries: List<LyricMatchScorer.Query>,
        val parsedFromFile: Boolean,
        /** 文件名括注中提取的版式信息（Live/MV 等），供评分 tag 对齐 */
        val filenameTags: Set<String> = emptySet(),
    )

    private val TRACK_NO_PREFIX_RE = Regex("""^\s*\d{1,3}\s*[-._)\s]+\s*""")
    private val PAREN_RE = Regex("""[（(]([^（）()]*)[）)]|\[([^\[\]]*)]""")
    private val EXT_RE = Regex("""\.(mp3|flac|ape|wav|m4a|ogg|aac|wma|opus|dsf|dff)$""", RegexOption.IGNORE_CASE)

    /**
     * 主入口：title/artist 为音频标签（可空），fileName 为文件名（无扩展名）
     */
    fun resolve(title: String, artist: String, album: String = "", durationMs: Long = 0, fileName: String = ""): Resolved {
        val t = title.trim()
        val a = artist.trim()

        // ①② 有标签：精确（title+artist）→ 反序（artist+title）→ 降级（仅 title）→ 仅 artist
        // 每个查询带多组搜索关键词，覆盖各平台对「歌名 歌手」/「歌手 - 歌名」的不同解析偏好。
        if (t.isNotBlank()) {
            val queries = buildList {
                if (a.isNotBlank()) {
                    add(
                        LyricMatchScorer.Query(
                            t, a, album, durationMs,
                            keywords = listOf("$t $a", "$a $t", "$a - $t")
                        )
                    )
                    add(
                        LyricMatchScorer.Query(
                            a, t, album, durationMs,
                            keywords = listOf("$a $t", "$a - $t")
                        )
                    )
                }
                add(LyricMatchScorer.Query(t, "", album, durationMs, keywords = listOf(t)))
                if (a.isNotBlank()) {
                    add(LyricMatchScorer.Query(a, "", album, durationMs, keywords = listOf(a)))
                }
            }
            return Resolved(queries, parsedFromFile = false)
        }

        // ③ 无标签：文件名拆分
        val stem = EXT_RE.replace(fileName.trim(), "")
        if (stem.isBlank()) return Resolved(emptyList(), parsedFromFile = true)

        val noTrack = TRACK_NO_PREFIX_RE.replace(stem, "").trim()
        // 括注剥离：收集 tag（Live/Remix 等）
        val tags = mutableSetOf<String>()
        val noParen = PAREN_RE.replace(noTrack) { m ->
            val inner = m.groupValues[1].ifBlank { m.groupValues[2] }
            if (inner.isNotBlank()) {
                LyricMatchScorer.extractTags(inner).forEach { tags += it }
                "" // 有版式 tag 的括注剥除；其他括注（如 "Live"）也剥除避免污染
            } else ""
        }.trim()

        // " - " 分段（Music Assistant 规则）：首段 artist，其余合并 title；
        // 兼容 "title - artist" 顺序无法判别时两种都给
        val segments = noParen.split(" - ", "–", "—").map { it.trim() }.filter { it.isNotEmpty() }
        val queries = when {
            segments.size >= 2 -> {
                val first = segments.first()
                val rest = segments.drop(1).joinToString(" - ")
                listOf(
                    // 顺序 A：artist - title
                    LyricMatchScorer.Query(rest, first, "", durationMs),
                    // 顺序 B：title - artist（无法判别，两种都搜，靠评分择优）
                    LyricMatchScorer.Query(first, rest, "", durationMs),
                )
            }
            else -> listOf(LyricMatchScorer.Query(noParen.ifBlank { noTrack }, "", "", durationMs))
        }
        return Resolved(queries.filter { it.title.isNotBlank() }, parsedFromFile = true, filenameTags = tags)
    }
}
