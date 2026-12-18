package com.ella.music.data.lyrics.online

import org.json.JSONArray
import org.json.JSONObject

/**
 * 酷狗音乐歌词客户端
 *
 * 技术来源：bbplayer apps/mobile/src/lib/api/kugou/api.ts
 * 端点（均为公开 GET，无需签名）：
 *   1. 搜索：https://songsearch.kugou.com/song/search/v2?keyword=...&pagesize=10
 *   2. 候选：https://krcs.kugou.com/search?keyword=<hash>&duration=<ms>&man=yes
 *   3. 下载：https://krcs.kugou.com/download?keyword=<hash>&<qrc参数>&fmt=lrc&alpha=0
 * 流程：按文件 hash 拉候选列表 → 取 candidates[0] → 用 id/accesskey 下载 LRC。
 * 返回纯 LRC（content 字段），无逐字、无翻译/罗马音。
 */
class KugouClient(
    private val isEnabled: () -> Boolean = { true },
    private val http: LyricHttpTransport = LyricsHttp
) {

    suspend fun fetchBestMatch(keyword: String, durationMs: Long): String? {
        if (!isEnabled()) return null
        return runCatching {
            val songs = search(keyword) ?: return null
            if (songs.isEmpty()) return null
            val targetSec = durationMs / 1000
            // 前 5 名内优先取时长差 ≤3 秒的候选，否则取首位
            val best = songs.take(5).firstOrNull { kotlin.math.abs(it.durationMs / 1000 - targetSec) <= 3 } ?: songs.first()
            downloadLyrics(best.hash)
        }.getOrNull()
    }

    private fun search(keyword: String): List<KugouSong>? {
        // 端点说明：原 songsearch.kugou.com/song/search/v2 已下线（返回 404），
        // 改用 msearch.kugou.com/api/v3/search/song（与本项目歌手图片搜索同域，已验证可用）。
        val json = http.getJson(
            "https://msearch.kugou.com/api/v3/search/song?keyword=${NeteaseCrypto.formEncode(keyword)}&page=1&pagesize=10",
            headers = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
        ) ?: return null
        return json.optJSONObject("data")?.optJSONArray("lists")
            ?.let { arr -> (0 until arr.length()).mapNotNull { idx ->
                val s = arr.optJSONObject(idx) ?: return@mapNotNull null
                val hash = s.optString("FileHash").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                KugouSong(
                    hash = hash,
                    title = s.optString("SongName").ifBlank { s.optString("FileName") },
                    artist = s.optString("SingerName"),
                    album = s.optString("AlbumName"),
                    durationMs = s.optLong("Duration", 0L) * 1000,
                )
            } }
    }

    /** 酷狗搜索结果完整信息（聚合搜索用） */
    data class KugouSong(val hash: String, val title: String, val artist: String, val album: String, val durationMs: Long) {
        /** krcs 候选/下载用 keyword（Candidate.songId 直接存 hash） */
        val keyword: String get() = hash
    }

    private fun downloadLyrics(fileHash: String): String? {
        // ① 按候选匹配（时长容差）
        val candidates = http.getJson(
            "https://krcs.kugou.com/search?keyword=$fileHash&duration=&man=yes",
            headers = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
        )
        val candidate = candidates?.optStringList("candidates")?.firstOrNull()
            ?.let { JSONObject(it) }

        val id: String
        val accessKey: String
        if (candidate != null && candidate.optString("id").isNotBlank()) {
            id = candidate.getString("id")
            accessKey = candidate.optString("accesskey")
        } else {
            // ② 兜底：直接按 hash 下载
            id = fileHash
            accessKey = ""
        }

        val downloadUrl = buildString {
            append("https://krcs.kugou.com/download?keyword=$fileHash")
            append("&id=$id&accesskey=${NeteaseCrypto.formEncode(accessKey)}")
            append("&fmt=lrc&alpha=0&appid=1005")
        }
        val json = http.getJson(downloadUrl, headers = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"))
            ?: return null
        val content = json.optString("content").takeIf { it.isNotBlank() } ?: return null
        // content 为 base64 编码的 LRC
        return runCatching {
            String(java.util.Base64.getDecoder().decode(content), Charsets.UTF_8)
        }.getOrNull() ?: content
    }

    private fun JSONObject.optStringList(key: String): List<String>? {
        val arr = optJSONArray(key) ?: return null
        return (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
    }

    // ========= SearchableLyricSource 聚合搜索（手动搜索/评分择优用）=========

    private val searchAdapter = object : SearchableLyricSource {
        override val sourceName = "kugou"

        override suspend fun search(keyword: String): List<LyricMatchScorer.Candidate> {
            val songs = this@KugouClient.search(keyword) ?: return emptyList()
            return songs.map { s ->
                LyricMatchScorer.Candidate(
                    source = sourceName,
                    songId = s.hash,
                    title = s.title,
                    artist = s.artist,
                    album = s.album,
                    durationMs = s.durationMs,
                )
            }
        }

        override suspend fun fetchByCandidate(candidate: LyricMatchScorer.Candidate): String? =
            downloadLyrics(candidate.songId)
    }

    /** 在线总开关配套：源自身开关状态，供编排器逐源门控 */
    fun isOnlineEnabled(): Boolean = isEnabled()

    /** 按外部评分选出的候选取歌词，供“按源顺序、命中即停”链路使用 */
    fun fetchRichByCandidate(candidate: LyricMatchScorer.Candidate): String? =
        if (!isEnabled()) null else runCatching { downloadLyrics(candidate.songId) }.getOrNull()

    fun asSearchable(): SearchableLyricSource = searchAdapter
}
