package com.ella.music.data.lyrics.online

import com.ella.music.data.lyrics.online.LyricMatchScorer.Candidate
import com.ella.music.data.parser.parseTtml
import org.json.JSONObject

/**
 * AMLL TTML DB 兜底源（无需密钥 / 无需登录 / 纯静态资源）。
 *
 * 来自 amll-dev/amll-ttml-db 的公开 GitHub raw 索引（JSONL）与 TTML 文件：
 *   - 索引：metadata/raw-lyrics-index.jsonl（每行 metadata 键值对）
 *   - 歌词：raw-lyrics/<id>.ttml
 * 优势：静态 CDN、零风控、无签名；适合在三大平台接口不可达（TLS 被 RST）时兜底。
 * 解析失败返回空，绝不抛异常。
 */
class AmllTtmlSource(
    private val isEnabled: () -> Boolean = { true },
    private val http: LyricHttpTransport = LyricsHttp,
) : SearchableLyricSource {

    companion object {
        const val DEFAULT_INDEX_URL = "https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/metadata/raw-lyrics-index.jsonl"
        const val RAW_BASE = "https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/raw-lyrics"
    }

    data class Entry(val id: String, val titles: List<String>, val artists: List<String>, val albums: List<String>)

    override val sourceName: String = "amll"

    @Volatile private var cachedIndex: List<Entry>? = null

    /** 索引缓存（进程内一次加载）；需要 getRaw 能力，普通传输返回空。 */
    fun loadIndex(force: Boolean = false): List<Entry> {
        if (!isEnabled()) return emptyList()
        cachedIndex?.takeIf { !force }?.let { return it }
        val text = http.getRaw(DEFAULT_INDEX_URL, mapOf("Accept" to "text/plain")) ?: return emptyList()
        val entries = parseIndex(text)
        cachedIndex = entries
        return entries
    }

    override suspend fun search(keyword: String): List<Candidate> {
        val kw = LyricMatchScorer.normalize(keyword)
        if (kw.isBlank()) return emptyList()
        return loadIndex().filter { e ->
            e.titles.any { LyricMatchScorer.normalize(it).contains(kw) } ||
                e.artists.any { LyricMatchScorer.normalize(it).contains(kw) }
        }.take(20).map { e ->
            Candidate(
                source = sourceName,
                songId = e.id,
                title = e.titles.firstOrNull().orEmpty(),
                artist = e.artists.joinToString("/"),
                album = e.albums.firstOrNull().orEmpty(),
                hasWordTiming = true,
            )
        }
    }

    override suspend fun fetchByCandidate(candidate: Candidate): String? {
        if (!isEnabled()) return null
        val id = candidate.songId
        val url: String = if (id.endsWith(".ttml", ignoreCase = true)) "$RAW_BASE/$id" else "$RAW_BASE/$id.ttml"
        val ttml = http.getRaw(url, mapOf("Accept" to "application/ttml+xml")) ?: return null
        // 用主工程 TTML 解析器解析，再序列化成带时间轴的 LRC 文本，交由 OnlineLrcParser 统一解析。
        val result = parseTtml(ttml) ?: return null
        if (result.lyrics.isEmpty()) return null
        return buildString {
            result.lyrics.forEach { line ->
                append('[').append(SplParser.formatSplTime(line.timeMs)).append(']').append(line.text)
                if (!line.translation.isNullOrBlank()) {
                    append('\n').append('[').append(SplParser.formatSplTime(line.timeMs)).append(']').append(line.translation)
                }
                append('\n')
            }
        }
    }

    /** 解析 JSONL 索引行；非法行跳过。 */
    fun parseIndex(text: String): List<Entry> {
        val out = mutableListOf<Entry>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val entry = runCatching {
                val root = JSONObject(line)
                val meta = root.optJSONArray("metadata") ?: return@runCatching null
                val map = mutableMapOf<String, List<String>>()
                for (i in 0 until meta.length()) {
                    val pair = meta.optJSONArray(i) ?: continue
                    if (pair.length() < 2) continue
                    val values = pair.optJSONArray(1) ?: continue
                    map[pair.optString(0)] = (0 until values.length()).map { values.optString(it) }
                }
                val file: String = root.optString("rawLyricFile").ifBlank { root.optString("id") }
                val names = map["musicName"].orEmpty()
                if (file.isNotBlank() && names.isNotEmpty()) {
                    Entry(file, names, map["artists"].orEmpty(), map["album"].orEmpty())
                } else null
            }.getOrNull()
            if (entry != null) out += entry
        }
        return out
    }

    fun clearCache() { cachedIndex = null }
}