package com.ella.music.data.lyrics.online

import org.json.JSONArray
import org.json.JSONObject

/**
 * QQ 音乐歌词客户端
 *
 * 技术来源：bbplayer apps/mobile/src/lib/api/qqmusic/api.ts
 * 端点：
 *   - 搜索：POST https://u.y.qq.com/cgi-bin/musicu.fcg（DoSearchForQQMusicDesktop）
 *   - 歌词：GET https://i.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?nobase64=1
 * 返回 lrc + tlyric（翻译），无罗马音。HTML 实体需反转义。
 */
class QqMusicClient(
    private val isEnabled: () -> Boolean = { true },
    private val http: LyricHttpTransport = LyricsHttp
) {
    data class Result(val lrc: String, val tlyric: String?)

    suspend fun fetchBestMatch(keyword: String, durationMs: Long): Result? {
        if (!isEnabled()) return null
        return runCatching {
            val songs = search(keyword) ?: return null
            if (songs.isEmpty()) return null
            // 前 5 名内优先取时长差 ≤3 秒的候选，否则取首位
            val targetSec = durationMs / 1000
            val best = songs.take(5).firstOrNull { kotlin.math.abs(it.intervalSec - targetSec) <= 3 } ?: songs.first()
            getLyrics(best.mid)
        }.getOrNull()
    }

    private fun search(keyword: String): List<QqSong>? {
        val body = JSONObject()
            .put("comm", JSONObject().put("ct", "19").put("cv", "1859").put("uin", "0"))
            .put("req", JSONObject()
                .put("method", "DoSearchForQQMusicDesktop")
                .put("module", "music.search.SearchCgiService")
                .put("param", JSONObject()
                    .put("grp", 1)
                    .put("num_per_page", 10)
                    .put("page_num", 1)
                    .put("query", keyword)
                    .put("search_type", 0)))
        val json = http.postJson(
            url = "https://u.y.qq.com/cgi-bin/musicu.fcg",
            body = body,
            headers = mapOf(
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:109.0) Gecko/20100101 Firefox/115.0",
                "Referer" to "https://y.qq.com/"
            )
        ) ?: return null
        return json.optJSONObject("req")?.optJSONObject("data")?.optJSONObject("body")
            ?.optJSONArray("song")
            ?.let { arr -> (0 until arr.length()).mapNotNull { idx ->
                val s = arr.optJSONObject(idx) ?: return@mapNotNull null
                val mid = s.optString("mid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val artist = s.optJSONArray("singer")
                    ?.let { a -> (0 until a.length()).joinToString("/") { i -> a.optJSONObject(i)?.optString("name") ?: "" } }
                    ?: ""
                val album = s.optJSONObject("album")?.optString("name") ?: ""
                QqSong(
                    mid = mid,
                    title = s.optString("name"),
                    artist = artist,
                    album = album,
                    intervalSec = s.optLong("interval", 0L),
                )
            } }
    }

    /** QQ 搜索结果完整信息（聚合搜索用） */
    data class QqSong(val mid: String, val title: String, val artist: String, val album: String, val intervalSec: Long)

    private fun getLyrics(songmid: String): Result? {
        val url = "https://i.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=$songmid&g_tk=5381&format=json&inCharset=utf8&outCharset=utf-8&nobase64=1"
        val json = http.getJson(url, headers = mapOf("Referer" to "https://y.qq.com/")) ?: return null
        val lrc = json.optString("lyric").takeIf { it.isNotBlank() }?.let { decodeHtmlEntities(it) } ?: return null
        val trans = json.optString("trans").takeIf { it.isNotBlank() }?.let { decodeHtmlEntities(it) }
        return Result(lrc, trans)
    }

    /** 反转义 HTML 实体（QQ 歌词接口返回 &quot; 等实体） */
    private fun decodeHtmlEntities(text: String): String = text
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")

    // ========= SearchableLyricSource 聚合搜索（手动搜索/评分择优用）=========

    private val searchAdapter = object : SearchableLyricSource {
        override val sourceName = "qqmusic"

        override suspend fun search(keyword: String): List<LyricMatchScorer.Candidate> {
            val songs = this@QqMusicClient.search(keyword) ?: return emptyList()
            return songs.map { s ->
                LyricMatchScorer.Candidate(
                    source = sourceName,
                    songId = s.mid,
                    title = s.title,
                    artist = s.artist,
                    album = s.album,
                    durationMs = s.intervalSec * 1000,
                )
            }
        }

        override suspend fun fetchByCandidate(candidate: LyricMatchScorer.Candidate): String? =
            getLyrics(candidate.songId)?.lrc
    }

    /** 在线总开关配套：源自身开关状态，供编排器逐源门控 */
    fun isOnlineEnabled(): Boolean = isEnabled()

    /** 按外部评分选出的候选取完整歌词（含翻译），供“按源顺序、命中即停”链路使用 */
    fun fetchRichByCandidate(candidate: LyricMatchScorer.Candidate): Result? =
        if (!isEnabled()) null else runCatching { getLyrics(candidate.songId) }.getOrNull()

    fun asSearchable(): SearchableLyricSource = searchAdapter
}
