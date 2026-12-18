package com.ella.music.data.lyrics.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.ConnectException
import javax.net.ssl.SSLException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * LRCLIB 客户端（对应原反编译 W1/H0.java:432-704，fetchFromLrclib）
 *
 * 关键设计：
 *   - 合规 prefs 门控：lm_compliance_prefs.lrclib_open_lyrics_enabled（默认 true，关闭直接返回 null）
 *   - 专用 OkHttpClient：connect 4s / read 5s / call 8s / 禁重试
 *   - 多候选查询严格串行，命中即断
 *   - api/get 单对象：syncedLyrics 绝对优先，plainLyrics 暂存候选
 *   - api/search 数组：加权打分，同步歌词与纯文本分别维护最佳候选
 *   - 网络异常即中止剩余候选，非网络异常（JSON 解析）吞掉继续下一条
 *   - 返回 null 表示"无歌词 / 查不到 / 开关关闭 / 网络不可达"
 */
open class LrclibClient(
    val isEnabled: () -> Boolean = { true },
    private val appName: String = "LMPlayer",
    private val appVersion: String = "2.1.1",
    /**
     * 服务根地址（默认官方站点）。
     * 暴露该参数是为了让集成测试能指向「TLS 握手必定失败」的本地端点，
     * 以确定性验证网络异常降级与跳过逻辑。
     */
    private val baseUrl: String = "https://lrclib.net",
    /**
     * 网络异常回调。
     *
     * fetch() 内部会吞掉网络异常并返回 null（与「查不到歌词」无法区分），
     * 该回调用于让调用方（尤其是集成测试）感知「本次失败源于网络不可达」，
     * 从而把网络层问题与环境判定分开，而不是误判为功能缺陷。
     */
    private val onNetworkError: (Throwable) -> Unit = {}
) {

    /**
     * 网络异常判定：TLS 握手失败 / 证书问题 / 连接超时 / DNS 失败 / 连接被复位 等
     *
     * 覆盖 okhttp 在真实网络中最常见的失败形态：
     *   - `SSLHandshakeException` / `SSLPeerUnverifiedException`（TLS 握手与证书校验失败）
     *   - `SocketException: Connection reset`（握手期被中间设备复位）
     *   - `SocketTimeoutException` / `UnknownHostException` / `ConnectException`
     *
     * 置于 companion 以便单元测试直接断言分类结果。
     */
    companion object {
        private const val TAG = "LrclibClient"
        private const val CACHE_TIMEOUT_MS = 8_000L

        /** 是否属于网络层异常（而非业务/解析异常） */
        fun isNetworkError(t: Throwable): Boolean = when (t) {
            is SocketTimeoutException, is UnknownHostException,
            is ConnectException, is SSLException -> true
            // 握手期被 RST 复位等 IO 异常（如 Connection reset）
            is java.net.SocketException -> true
            is java.io.IOException -> true
            else -> false
        }
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    /** 查询结果：可能 null（完全不可达/开关关），也可能只有 plainLyrics（网络异常时返回已拿到的候选） */
    open suspend fun fetch(
        title: String,
        artist: String,
        durationMs: Long
    ): String? = withContext(Dispatchers.IO) {
        if (!isEnabled()) return@withContext null

        val cleanTitle = TitleCleaner.clean(title)
        val cleanArtist = ArtistCleaner.clean(artist)
        if (cleanTitle.isBlank()) return@withContext null

        val urls = buildCandidateUrls(cleanTitle, cleanArtist, durationMs)
        if (urls.isEmpty()) return@withContext null

        val plainFallback = mutableListOf<String>() // 用于 api/search 中同步歌词全挂时的暂存

        for (url in urls) {
            val result = tryFetch(url, cleanArtist)
            when (result) {
                is FetchResult.SyncedHit -> return@withContext result.text // 同步歌词绝对优先，直接返回
                is FetchResult.PlainHit -> plainFallback += result.text
                is FetchResult.PlainArrayHit -> plainFallback += result.text
                is FetchResult.NetworkError -> {
                    // 网络异常：中止剩余候选，返回已拿到的 plain（可能为空）
                    return@withContext plainFallback.firstOrNull()
                }
                FetchResult.Empty -> { /* 下一条 */ }
            }
        }
        plainFallback.firstOrNull() // 全走完，返回最佳纯文本候选
    }

    private fun buildCandidateUrls(title: String, artist: String, durationMs: Long): List<String> {
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val encodedArtist = URLEncoder.encode(artist, "UTF-8")
        val durationSec = if (durationMs > 0) (durationMs / 1000).toInt() else 0

        val urls = mutableListOf<String>()
        if (artist.isNotBlank()) {
            // 顺序 1：精确 get（带 duration 时 LRCLIB 会 fuzzy 匹配未收录但时长接近的结果）
            val durParam = if (durationSec > 0) "&duration=$durationSec" else ""
            urls += "$baseUrl/api/get?track_name=$encodedTitle&artist_name=$encodedArtist$durParam"
            // 顺序 2：双参数 search
            urls += "$baseUrl/api/search?track_name=$encodedTitle&artist_name=$encodedArtist"
        }
        // 顺序 3：兜底全文 search（歌手为空/清洗后为空时只走这一条）
        urls += "$baseUrl/api/search?q=$encodedTitle"
        return urls
    }

    private sealed class FetchResult {
        data class SyncedHit(val text: String) : FetchResult()
        data class PlainHit(val text: String) : FetchResult()      // api/get 返回的单对象纯文本
        data class PlainArrayHit(val text: String) : FetchResult() // api/search 数组内纯文本最佳
        object NetworkError : FetchResult()
        object Empty : FetchResult()
    }

    private fun tryFetch(url: String, cleanArtist: String): FetchResult {
        val request = Request.Builder().url(url)
            .header("User-Agent", "$appName/$appVersion (Android)")
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (e: Exception) {
            if (e.isNetworkError()) {
                onNetworkError(e)
                return FetchResult.NetworkError
            }
            return FetchResult.Empty
        }
        response.use { resp ->
            if (!resp.isSuccessful) return FetchResult.Empty
            val body = resp.body?.string()?.trim() ?: return FetchResult.Empty
            if (body.isEmpty()) return FetchResult.Empty

            return try {
                if (body.startsWith("{")) parseSingleObject(body)
                else if (body.startsWith("[")) parseSearchArray(body, cleanArtist)
                else FetchResult.Empty
            } catch (e: Exception) {
                FetchResult.Empty
            }
        }
    }

    private fun parseSingleObject(json: String): FetchResult {
        val obj = JSONObject(json)
        val synced = obj.stringOrEmpty("syncedLyrics")
        if (synced.isNotBlank()) return FetchResult.SyncedHit(synced)
        val plain = obj.stringOrEmpty("plainLyrics")
        if (plain.isNotBlank()) return FetchResult.PlainHit(plain)
        return FetchResult.Empty
    }

    /**
     * api/search 数组：最多取前 12 条（原代码 Math.min(len, 12)）
     * 对每条做加权打分，同步歌词与纯文本分别维护一个最佳候选
     * 同步歌词：只要分数更高就替换（初始 MIN_VALUE，0 分也占位）
     * 纯文本：分数必须 > 0 才采纳
     */
    private fun parseSearchArray(json: String, cleanArtist: String): FetchResult {
        val arr = JSONArray(json)
        val limit = minOf(arr.length(), 12)

        var bestSyncedText: String? = null
        var bestSyncedScore = Int.MIN_VALUE
        var bestPlainText: String? = null
        var bestPlainScore = Int.MIN_VALUE

        for (i in 0 until limit) {
            val item = arr.optJSONObject(i) ?: continue
            val optDuration = item.optDouble("duration", 0.0).toInt()
            val itemArtist = item.stringOrEmpty("artistName")
            val itemTrack = item.stringOrEmpty("trackName")

            // 打分因子（对应 W1/H0.java:559-589）
            var score = 0
            score += when {
                optDuration <= 0 -> 0
                Math.abs(optDuration) <= 3 -> 40
                Math.abs(optDuration) <= 10 -> 20
                Math.abs(optDuration) <= 20 -> 5
                else -> -30
            }
            if (cleanArtist.isNotBlank() && itemArtist.startsWith(cleanArtist, ignoreCase = true)) score += 25
            if (cleanArtist.isNotBlank() && itemTrack.equals(cleanArtist, ignoreCase = true)) score += 15

            val synced = item.stringOrEmpty("syncedLyrics")
            val plain = item.stringOrEmpty("plainLyrics")

            // 同步歌词分支：分数更高就替换
            if (synced.isNotBlank() && score > bestSyncedScore) {
                bestSyncedText = synced
                bestSyncedScore = score
            }
            // 纯文本分支：必须分数 > 0 才采纳
            if (plain.isNotBlank() && score > 0 && score > bestPlainScore) {
                bestPlainText = plain
                bestPlainScore = score
            }
        }

        return when {
            bestSyncedText != null -> FetchResult.SyncedHit(bestSyncedText!!)
            bestPlainText != null -> FetchResult.PlainArrayHit(bestPlainText!!)
            else -> FetchResult.Empty
        }
    }

    private fun JSONObject.stringOrEmpty(key: String): String {
        if (isNull(key)) return ""
        val v = optString(key, "")?.trim() ?: return ""
        return if (v.equals("null", ignoreCase = true)) "" else v
    }

    private fun Exception.isNetworkError(): Boolean = LrclibClient.isNetworkError(this)
}
