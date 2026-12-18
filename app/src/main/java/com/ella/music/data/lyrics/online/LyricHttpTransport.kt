package com.ella.music.data.lyrics.online

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 歌词源 HTTP 传输抽象
 *
 * 抽出接口的目的：让三大源客户端（网易/QQ/酷狗）可注入 mock 传输，
 * 从而在无网络环境下对「响应解析」逻辑做单元测试。
 */
interface LyricHttpTransport {
    fun postForm(url: String, body: String, headers: Map<String, String>): JSONObject?
    fun postRaw(url: String, body: String, headers: Map<String, String>): String?
    fun postJson(url: String, body: JSONObject, headers: Map<String, String>): JSONObject?
    fun getJson(url: String, headers: Map<String, String>): JSONObject?
    /** 原始文本 GET（JSONL / TTML 等静态资源）；默认实现返回 null，宿主按需覆盖。 */
    fun getRaw(url: String, headers: Map<String, String>): String? = null
}

/**
 * 默认传输实现：共享 OkHttpClient（保守超时 + 禁重试，与 LrclibClient 的 OkHttp 配置对齐）
 */
object LyricsHttp : LyricHttpTransport {


    val shared by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private val formType = "application/x-www-form-urlencoded".toMediaType()

    override fun postForm(url: String, body: String, headers: Map<String, String>): JSONObject? = runCatching { 
        val req = Request.Builder().url(url)
            .post(body.toRequestBody(formType))
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            JSONObject(resp.body?.string() ?: return@runCatching null)
        }
    }.getOrNull()

    /** 返回原始文本（eapi 加密响应是密文 hex） */
    override fun postRaw(url: String, body: String, headers: Map<String, String>): String? = runCatching { 
        val req = Request.Builder().url(url)
            .post(body.toRequestBody(formType))
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string()
        }
    }.getOrNull()

    override fun postJson(url: String, body: JSONObject, headers: Map<String, String>): JSONObject? = runCatching { 
        val req = Request.Builder().url(url)
            .post(body.toString().toRequestBody(formType))
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            JSONObject(resp.body?.string() ?: return@runCatching null)
        }
    }.getOrNull()

    override fun getJson(url: String, headers: Map<String, String>): JSONObject? = runCatching { 
        val req = Request.Builder().url(url)
            .get()
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            JSONObject(resp.body?.string() ?: return@runCatching null)
        }
    }.getOrNull()

    /** 原始文本 GET：供 AMLL 静态索引（JSONL）与 TTML 文件读取。 */
    override fun getRaw(url: String, headers: Map<String, String>): String? = runCatching {
        val req = Request.Builder().url(url)
            .get()
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string()
        }
    }.getOrNull()
}
