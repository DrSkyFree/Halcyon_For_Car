package com.ella.music.data.lyrics.online

import org.json.JSONObject

/**
 * 网易云音乐歌词客户端
 *
 * 技术来源：bbplayer apps/mobile/src/lib/api/netease/api.ts + request.ts
 * 端点：
 *   - 搜索：POST https://music.163.com/weapi/api/cloudsearch/pc（weapi 加密）
 *   - 歌词：POST https://interface3.music.163.com/eapi/api/song/lyric/v1（eapi 加密，iOS cookie 伪装）
 * 返回字段：lrc/tlyric/romalrc（行级）+ yrc/ytlrc/yromalrc（逐字），统一归一化为 SPL 后交给 SplParser。
 */
class NeteaseClient(
    private val isEnabled: () -> Boolean = { true },
    private val http: LyricHttpTransport = LyricsHttp
) {

    data class Result(
        val lrc: String,
        val tlyric: String?,
        val romalrc: String?
    )

    suspend fun fetchBestMatch(keyword: String, durationMs: Long): Result? {
        if (!isEnabled()) return null
        return runCatching {
            val songs = searchSong(keyword) ?: return null
            val best = songs.firstOrNull() ?: return null
            getLyrics(best.id)
        }.getOrNull()
    }

    /** 网易云搜索结果完整信息（cloudsearch songs[] 自带，无需二次请求） */
    data class NeteaseSong(
        val id: Long,
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
    )

    private fun searchSong(keyword: String): List<NeteaseSong>? {
        val payload = JSONObject().put("s", keyword).put("type", 1).put("limit", 10).put("offset", 0)
        val (params, encSecKey) = NeteaseCrypto.weapi(payload)
        val body = "params=${NeteaseCrypto.formEncode(params)}&encSecKey=${NeteaseCrypto.formEncode(encSecKey)}"
        val json = http.postForm(
            url = "https://music.163.com/weapi/api/cloudsearch/pc",
            body = body,
            headers = mapOf(
                "User-Agent" to "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
                "Referer" to "https://music.163.com"
            )
        ) ?: return null
        return json.getJSONObject("result")?.optJSONArray("songs")
            ?.let { arr -> (0 until arr.length()).mapNotNull { idx ->
                val s = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = s.optLong("id", -1L).takeIf { it > 0 } ?: return@mapNotNull null
                NeteaseSong(
                    id = id,
                    title = s.optString("name"),
                    artist = s.optJSONArray("artists")
                        ?.let { a -> (0 until a.length()).joinToString("/") { i -> a.optJSONObject(i)?.optString("name") ?: "" } }
                        ?: "",
                    album = s.optJSONObject("album")?.optString("name") ?: "",
                    durationMs = s.optLong("duration", 0L),
                )
            } }
    }

    private fun getLyrics(songId: Long): Result? {
        val payload = JSONObject()
            .put("id", songId)
            .put("lv", -1).put("tv", -1).put("rv", -1).put("kv", -1).put("yv", -1)
            .put("os", "ios").put("ver", 1)
        val header = JSONObject()
            .put("osver", "16.3")
            .put("deviceId", "265B59C3-C5DE-4876-8A33-FD52CD5C2960")
            .put("os", "ios")
            .put("appver", "8.7.01")
        val eapiPayload = JSONObject(payload.toString())
            .put("header", header)
            .put("e_r", true)
        val uri = "/api/song/lyric/v1"
        val params = NeteaseCrypto.eapi(uri, eapiPayload)
        val body = "params=${NeteaseCrypto.formEncode(params)}"
        val cookie = "os=ios; appver=8.7.01; osver=16.3; deviceId=265B59C3-C5DE-4876-8A33-FD52CD5C2960"
        val raw = http.postRaw(
            url = "https://interface3.music.163.com/eapi$uri",
            body = body,
            headers = mapOf(
                "User-Agent" to "NeteaseMusic 9.0.90/5038 (iPhone; iOS 16.2; zh_CN)",
                "Content-Type" to "application/x-www-form-urlencoded",
                "Referer" to "https://music.163.com",
                "Cookie" to cookie
            )
        ) ?: return null
        val json = runCatching { JSONObject(NeteaseCrypto.eapiResDecrypt(raw) ?: return null) }.getOrNull() ?: return null
        return parseLyricResponse(json)
    }

    /** 解析 lyric/v1 响应：逐字 yrc 优先，否则行级 lrc；翻译/罗马音同步归一化 */
    fun parseLyricResponse(json: JSONObject): Result {
        val hasYrc = json.optJSONObject("yrc")?.optString("lyric").isNullOrBlank() == false
        val lrcRaw = if (hasYrc) json.getJSONObject("yrc").getString("lyric") else json.optJSONObject("lrc")?.optString("lyric") ?: ""
        val tRaw = if (hasYrc) json.optJSONObject("ytlrc")?.optString("lyric") else json.optJSONObject("tlyric")?.optString("lyric")
        val romaRaw = if (hasYrc) json.optJSONObject("yromalrc")?.optString("lyric") else json.optJSONObject("romalrc")?.optString("lyric")

        // 统一归一化为 SPL（YRC → SPL；普通 LRC 透传）
        val lrc = if (hasYrc) YrcConverter.parseYrc(lrcRaw) else lrcRaw
        val tlyric = tRaw?.let { if (hasYrc) YrcConverter.parseYrc(it) else it }?.takeIf { it.isNotBlank() }
        val romalrc = romaRaw?.let { if (hasYrc) YrcConverter.parseYrc(it) else it }?.takeIf { it.isNotBlank() }
        return Result(lrc, tlyric, romalrc)
    }

    // ========= SearchableLyricSource 聚合搜索（手动搜索/评分择优用）=========

    private val searchAdapter = object : SearchableLyricSource {
        override val sourceName = "netease"

        override suspend fun search(keyword: String): List<LyricMatchScorer.Candidate> {
            val songs = searchSong(keyword) ?: return emptyList()
            return songs.map { s ->
                LyricMatchScorer.Candidate(
                    source = sourceName,
                    songId = s.id.toString(),
                    title = s.title,
                    artist = s.artist,
                    album = s.album,
                    durationMs = s.durationMs,
                )
            }
        }

        override suspend fun fetchByCandidate(candidate: LyricMatchScorer.Candidate): String? =
            getLyrics(candidate.songId.toLong())?.lrc
    }

    /** 在线总开关配套：源自身开关状态，供编排器逐源门控 */
    fun isOnlineEnabled(): Boolean = isEnabled()

    /** 按外部评分选出的候选取完整歌词（含翻译/罗马音），供“按源顺序、命中即停”链路使用 */
    fun fetchRichByCandidate(candidate: LyricMatchScorer.Candidate): Result? =
        if (!isEnabled()) null else runCatching { getLyrics(candidate.songId.toLong()) }.getOrNull()

    fun asSearchable(): SearchableLyricSource = searchAdapter
}
