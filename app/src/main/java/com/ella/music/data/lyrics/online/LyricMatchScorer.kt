package com.ella.music.data.lyrics.online

import kotlin.math.abs
import kotlin.math.max

/**
 * 歌词候选评分器
 *
 * 技术来源：LDDC（https://github.com/chenmozhijin/LDDC）core/algorithm.py
 * （calculateTitleScore / calculateArtistScore / auto_fetch 总权重公式，GPL-3.0），
 * Kotlin 简化移植：去掉 difflib 依赖，改用最长公共子序列相似度（0~1）。
 *
 * 总分（0~100）：
 *   - 有歌手有专辑：max(title*0.5 + artist*0.5, title*0.5 + artist*0.35 + album*0.15)
 *   - 有歌手无专辑：title*0.5 + artist*0.5
 *   - 仅专辑：max(title*0.7 + album*0.3, title*0.8)
 *   - title < 30 再扣 35（歌名都不像则整体否决）
 *   - 时长差 > 4s 硬过滤（LDDC auto_fetch 规则）
 *   - minScore 55 入选；并列时取「最高分 - 15」内优先逐字 > 行级
 */
object LyricMatchScorer {

    /** 搜索候选（源无关的统一聚合模型） */
    data class Candidate(
        val source: String,
        /** 源内唯一 id，用于选定后取歌词 */
        val songId: String,
        val title: String,
        val artist: String,
        val album: String = "",
        val durationMs: Long = 0,
        val hasWordTiming: Boolean = false,
        val hasTranslation: Boolean = false,
    )

    /** 候选 + 评分结果 */
    data class Scored(
        val candidate: Candidate,
        val score: Double,
        val titleScore: Double,
        val artistScore: Double,
        val durationDiffMs: Long,
    )

    // ========= 文本相似度（最长公共子序列，替代 difflib.SequenceMatcher.ratio）=========

    fun similarity(a: String, b: String): Double {
        val x = normalize(a)
        val y = normalize(b)
        if (x.isEmpty() || y.isEmpty()) return if (x == y) 1.0 else 0.0
        if (x == y) return 1.0
        // 相似度取「最长公共子串匹配块」口径（接近 difflib.SequenceMatcher.ratio）：
        // 只计「连续且顺序一致」的公共片段，重复出现的片段不重复计入。
        // 相比 LCS，它对「主体相同、前后多出修饰词」这类候选宽容得多，
        // 而 LCS 会因长度差把本该命中的变体版直接压到阈值以下。
        var prev = IntArray(y.length + 1)
        var curr = IntArray(y.length + 1)
        for (i in 1..x.length) {
            for (j in 1..y.length) {
                curr[j] = if (x[i - 1] == y[j - 1]) prev[j - 1] + 1 else 0
            }
            val tmp = prev; prev = curr; curr = tmp
            curr.fill(0)
        }
        val lcs = prev[y.length]
        val lcsRatio = 2.0 * lcs / (x.length + y.length)
        // 字符集合重合度（Jaccard）：对同义词/繁简/错别字更宽容，作为兜底补充。
        val setOverlap = overlapRatio(x, y)
        return max(lcsRatio, setOverlap)
    }

    /** 字符集合 Jaccard 重合度（忽略顺序与重复）。 */
    private fun overlapRatio(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val setA = a.toSet()
        val setB = b.toSet()
        val common = setA.count { it in setB }
        if (common == 0) return 0.0
        return common.toDouble() / (setA.size + setB.size - common)
    }

    /** 全角→半角 + lower（对应 LDDC unified_symbol） */
    fun normalize(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                in '\uFF01'..'\uFF5E' -> append(c - 0xFEE0)
                '\u3000' -> append(' ')
                else -> append(c)
            }
        }
    }.trim().lowercase()

    // ========= 版式 tag 提取（Live/Remaster/Remix/伴奏 等）=========

    private val TAG_RE = Regex(
        """(live|remaster|remix|deluxe|acoustic|cover|instrumental|inst|伴奏|纯音乐|_demo|demo|version|ver\.?|edit|extended|radio|tv\s?size|movie|off\s?vocal|卡拉ok)""",
        RegexOption.IGNORE_CASE
    )

    fun extractTags(s: String): Set<String> = TAG_RE.findAll(normalize(s)).map { it.value }.toSet()

    /**
     * 曲名分（0~100，对应 LDDC calculateTitleScore 简化版）
     * 主体相似度 × (1 - kp) + tag 全对上奖励
     */
    fun titleScore(queryTitle: String, candidateTitle: String): Double {
        val qt = normalize(queryTitle)
        val ct = normalize(candidateTitle)
        if (qt.isEmpty() || ct.isEmpty()) return 0.0
        if (qt == ct) return 100.0

        val qTags = extractTags(qt)
        val cTags = extractTags(ct)
        // 去掉 tag 后的主体（含残留的括号/空白）
        val qBody = qt.replace(TAG_RE, "").replace(Regex("""[\s()（）\[\]【】-]+"""), " ").trim()
        val cBody = ct.replace(TAG_RE, "").replace(Regex("""[\s()（）\[\]【】-]+"""), " ").trim()

        val sim = if (qBody.isEmpty() && cBody.isEmpty()) 1.0 else similarity(qBody, cBody)
        var score = sim * 100

        // tag 对齐：query 的 tag 在候选全对上 → 主体分打满 + 奖励；
        // 缺失按比例惩罚（0.7 + 0.3*rate），缺失越多分越低
        if (qTags.isNotEmpty()) {
            val matched = qTags.count { t -> cTags.any { it == t || similarity(it, t) > 0.8 } }.toDouble()
            val rate = matched / qTags.size
            score = score * (0.7 + 0.3 * rate)
            if (rate == 1.0) score += 10.0
        }
        return score.coerceIn(0.0, 100.0)
    }

    /**
     * 歌手分（0~100，对应 LDDC calculateArtistScore）
     * 多歌手（/、&、feat.）逐个取最大相似度；候选完全一致 100
     */
    fun artistScore(queryArtist: String, candidateArtist: String): Double {
        val qa = normalize(queryArtist)
        val ca = normalize(candidateArtist)
        if (qa.isEmpty()) return 0.0
        if (qa == ca) return 100.0

        val qNames = splitArtists(qa)
        val cNames = splitArtists(ca)
        if (qNames.size > 1 || cNames.size > 1) {
            // 多歌手：query 每个名字在候选列表中取最大相似度后求均值
            val sims = qNames.map { q -> cNames.maxOf { similarity(q, it) } }
            return sims.average() * 100
        }
        return similarity(qa, ca) * 100
    }

    private val ARTIST_SEP_RE = Regex("""[/、&,]|feat\.|ft\.|与|和""", RegexOption.IGNORE_CASE)

    private fun splitArtists(s: String): List<String> =
        ARTIST_SEP_RE.split(s).map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(s) }

    /**
     * 剥除 title 尾部的歌手名（「可不可以-张紫豪」→「可不可以」）。
     *
     * 场景：部分本地文件把歌手写进歌名字段，导致 query.title 自带歌手名，
     * 与平台候选的纯歌名做主体相似度时被污染、分数被压低。
     * 用候选 artist 作为锚点剥除，避免误伤真正的歌名后缀。
     */
    internal fun stripArtistSuffix(title: String, artist: String): String {
        val t = title.trim()
        if (artist.isBlank()) return t
        val a = normalize(artist)
        if (a.isBlank()) return t
        val separators = listOf("-", "_", "—", "–", " ", "·")
        for (sep in separators) {
            val marker = sep + artist.trim()
            if (t.endsWith(marker, ignoreCase = true)) {
                // 剥除后可能残留分隔符（"Imagine - John Lennon" → "Imagine -"），一并去掉。
                val stripped = t.dropLast(marker.length)
                    .trim()
                    .trimEnd('-', '_', '—', '–', '·', ' ')
                    .trim()
                if (stripped.isNotBlank()) return stripped
            }
        }
        return t
    }

    // ========= 总分 =========

    const val MIN_SCORE = 55.0
    /** 并列带：最高分 - 15 分以内的候选视为并列（LDDC 规则）。 */
    private const val TIE_BAND = 15.0
    /** 时长差硬上限：超过此值直接淘汰（车机本地标签时长常不准确，故放宽）。 */
    const val MAX_DURATION_DIFF_MS = 12_000L
    /** 时长差软惩罚起点：超过此值开始扣分，避免错选不同版本（Live/Remix）。 */
    const val DURATION_PENALTY_START_MS = 4_000L
    /** 每超出 1 秒扣的分。 */
    private const val DURATION_PENALTY_PER_SECOND = 1.2

    /**
     * 综合评分（含阈值判定）
     * 返回 null = 时长差硬过滤淘汰 或 分数低于 minScore
     */
    fun score(query: Query, candidate: Candidate, minScore: Double = MIN_SCORE): Scored? {
        val computed = compute(query, candidate) ?: return null
        if (computed.score < minScore) return null
        return computed
    }

    /**
     * 综合评分（仅时长硬过滤，不做阈值淘汰）。
     * 手动搜索场景使用：低分候选仍需展示给用户，只是标记为低置信度。
     */
    fun compute(query: Query, candidate: Candidate): Scored? {
        // 「可不可以-张紫豪」式标题：歌手名被写进 title，先剥除候选歌手名再算曲名分。
        val effectiveTitle = stripArtistSuffix(query.title, candidate.artist)
        val t = titleScore(effectiveTitle, candidate.title)
        val a = if (query.artist.isBlank()) 0.0 else artistScore(query.artist, candidate.artist)
        val al = if (query.album.isBlank() || candidate.album.isBlank()) 0.0
        else similarity(query.album, candidate.album) * 100

        val diff = if (query.durationMs > 0 && candidate.durationMs > 0)
            abs(query.durationMs - candidate.durationMs) else -1L
        // 时长分层：4s 内不扣分、30s 内线性软惩罚、>60s 才硬淘汰（见 LyricFetchSupport）。
        val durationPenalty = LyricFetchSupport.durationPenalty(query.durationMs, candidate.durationMs)
            ?: return null

        val total = when {
            a > 0 && al > 0 -> max(t * 0.5 + a * 0.5, t * 0.5 + a * 0.35 + al * 0.15)
            a > 0 -> t * 0.5 + a * 0.5
            al > 0 -> max(t * 0.7 + al * 0.3, t * 0.8)
            else -> t * 0.8 // 无歌手无专辑：纯歌名匹配（对应降级搜索）
        }
        val adjusted = (if (t < 30) total - 35 else total) - durationPenalty
        return Scored(candidate, adjusted.coerceIn(0.0, 100.0), t, a, if (diff < 0) -1 else diff)
    }

    /** 查询输入（本地音频解析出的标签信息） */
    data class Query(
        val title: String,
        val artist: String = "",
        val album: String = "",
        val durationMs: Long = 0,
        /**
         * 该查询在各大源上的搜索关键词组合（按优先级）。
         *
         * 不同平台对关键词的解析差异很大：「歌名 歌手」「歌手 歌名」「歌手 - 歌名」
         * 以及纯歌名的召回差别显著，因此同一查询准备多种组合逐个尝试，
         * 首个返回候选的组合即停止（对应 LDDC 的多策略搜索）。
         */
        val keywords: List<String> = emptyList(),
    ) {
        /** 实际用于搜索的关键词序列。 */
        fun searchKeywords(): List<String> {
            val explicit = keywords.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (explicit.isNotEmpty()) return explicit
            return buildList {
                if (title.isNotBlank() && artist.isNotBlank()) add("$title $artist")
                if (title.isNotBlank()) add(title)
            }
        }
    }

    /**
     * 对候选列表评分排序：分数降序；同分（差 ≤15，LDDC 并列带）内
     * 逐字 > 翻译 > 行级
     */
    fun rank(query: Query, candidates: List<Candidate>): List<Scored> {
        val scored = candidates.mapNotNull { score(query, it) }
        if (scored.isEmpty()) return emptyList()
        val top = scored.maxOf { it.score }
        // 并列带（LDDC 规则：最高分 - 15 内视为并列）：带内按「简体 > 逐字 > 翻译 > 分数」排，
        // 带外仍按纯分数排。繁简只影响带内排序，不参与 minScore 判定，不误杀候选。
        val band = scored.filter { it.score >= top - TIE_BAND }
        val rest = scored.filter { it.score < top - TIE_BAND }
        val sortedBand = band.sortedWith(
            compareByDescending<Scored> { scriptPreferred(query, it.candidate) }
                .thenByDescending { if (it.candidate.hasWordTiming) 1 else 0 }
                .thenByDescending { if (it.candidate.hasTranslation) 1 else 0 }
                .thenByDescending { it.score }
        )
        return sortedBand + rest.sortedByDescending { it.score }
    }

    /**
     * 候选是否应当优先取用（简体优先）。
     *
     * 歌词站同一首歌常常同时挂简繁两个版本：简体标题那条的歌词通常也是简体，
     * 繁体标题多半配繁体歌词。本地歌名是简体时简体候选优先；
     * 本地文件本身就是繁体歌名时不做任何干预。
     */
    private fun scriptPreferred(query: Query, candidate: Candidate): Int {
        // 查询本身就是繁体：不干预排序，免得把正确候选排到后面。
        if (LyricScriptDetector.containsTraditionalChar(query.title)) return 0
        return if (LyricScriptDetector.containsTraditionalChar(candidate.title)) 0 else 1
    }
}
