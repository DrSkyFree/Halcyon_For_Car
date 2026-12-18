package com.ella.music.data.lyrics.online

import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 网易云音乐加密工具（weapi / eapi）
 *
 * 技术来源：bbplayer apps/mobile/src/lib/api/netease/crypto.ts
 * （上游 https://github.com/nooblong/NeteaseCloudMusicApiBackup/）
 * TS 版依赖 crypto-js + node-forge，Kotlin 版改用 JDK javax.crypto 原生实现，零额外依赖。
 *
 * weapi：随机 16 字节 secretKey，AES-CBC 双重加密（presetKey → secretKey），RSA 加密 secretKey
 * eapi：`nobody{url}use{text}md5forencrypt` 拼接后 AES-ECB(eapiKey) 加密
 */
object NeteaseCrypto {

    private const val IV = "0102030405060708"
    private const val PRESET_KEY = "0CoJUm6Qyw8W8jud"
    private const val EAPI_KEY = "e82ckenh8dichen8"
    private const val BASE62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private const val PUBLIC_KEY =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDgtQn2JZ34ZC28NWYpAUd98iZ37BUrX/aKzmFbt7clFSs6sXqHauqKWqdtLkF2KexO40H1YTX8z2lSgBBOAxLsvaklV8k4cBFK9snQXE9/DDaFt6Rr7iVZMldczhC0JNgTz+SHXT6CBHuX3e9SdB1Ua44oncaTWz7OBGLbCiK45wIDAQAB"

    private val random = SecureRandom()

    private fun aesEncryptCbc(text: String, key: String): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"), IvParameterSpec(IV.toByteArray(Charsets.UTF_8)))
        return java.util.Base64.getEncoder().encodeToString(cipher.doFinal(text.toByteArray(Charsets.UTF_8)))
    }

    private fun aesEncryptEcbHex(text: String, key: String): String {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"))
        return cipher.doFinal(text.toByteArray(Charsets.UTF_8)).toHex().uppercase()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun randomSecretKey(): String {
        val sb = StringBuilder(16)
        repeat(16) { sb.append(BASE62[random.nextInt(62)]) }
        return sb.toString()
    }

    /** weapi 加密：返回 params + encSecKey 表单字段 */
    fun weapi(data: JSONObject): Pair<String, String> {
        val secretKey = randomSecretKey()
        val text = data.toString()
        val params = aesEncryptCbc(aesEncryptCbc(text, PRESET_KEY), secretKey)
        val encSecKey = rsaEncryptNoPadding(secretKey.reversed(), PUBLIC_KEY)
        return params to encSecKey
    }

    /**
     * RSA 无填充加密（node-forge encrypt(str,'NONE') 等价实现）
     * RSA Raw 加密 = 数据当大整数做 ^e mod n，左侧零填充到模长
     */
    private fun rsaEncryptNoPadding(text: String, publicKeyB64: String): String {
        val modulusEnd = parsePublicKey(publicKeyB64)
        val n = modulusEnd.first
        val e = modulusEnd.second
        val data = text.toByteArray(Charsets.UTF_8)
        // 左侧补零到 128 字节（1024-bit 模长）
        val padded = ByteArray(128)
        data.copyInto(padded, 128 - data.size)
        val m = java.math.BigInteger(1, padded)
        val c = m.modPow(e, n)
        val hex = c.toString(16).padStart(256, '0')
        return hex
    }

    /** 解析 DER SPKI 公钥的 n 与 e（手工解析，避免引 BouncyCastle） */
    private fun parsePublicKey(b64: String): Pair<java.math.BigInteger, java.math.BigInteger> {
        val der = java.util.Base64.getDecoder().decode(b64)
        var i = 0
        // tag 与 length 分开读取（readLen 内已跳 tag，调用处再跳会错位）
        fun readTag(): Int = der[i++].toInt() and 0xFF
        fun readLen(): Int {
            var len = der[i++].toInt() and 0xFF
            if (len and 0x80 != 0) {
                val nBytes = len and 0x7F
                len = 0
                repeat(nBytes) { len = (len shl 8) or (der[i++].toInt() and 0xFF) }
            }
            return len
        }
        // SEQUENCE（外层）
        readTag(); readLen()
        // SEQUENCE（AlgorithmIdentifier）— 整体跳过
        readTag(); val algLen = readLen(); i += algLen
        // BIT STRING — 跳过 unused-bits 字节
        readTag(); readLen(); i += 1
        // 内层 SEQUENCE
        readTag(); readLen()
        // INTEGER n
        readTag()
        val nLen = readLen()
        val n = java.math.BigInteger(1, der.copyOfRange(i, i + nLen)); i += nLen
        // INTEGER e
        readTag()
        val eLen = readLen()
        val e = java.math.BigInteger(1, der.copyOfRange(i, i + eLen))
        return n to e
    }

    /** eapi 加密：返回 params 表单字段（hex 大写） */
    fun eapi(url: String, data: JSONObject): String {
        val text = data.toString()
        val message = "nobody${url}use${text}md5forencrypt"
        val digest = MessageDigest.getInstance("MD5").digest(message.toByteArray(Charsets.UTF_8)).toHex()
        val payload = "$url-36cd479b6b5-$text-36cd479b6b5-$digest"
        return aesEncryptEcbHex(payload, EAPI_KEY)
    }

    /** eapi 响应解密（hex → AES-ECB 解密 → JSON 字符串） */
    fun eapiResDecrypt(hex: String): String? = runCatching {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(EAPI_KEY.toByteArray(Charsets.UTF_8), "AES"))
        val bytes = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        String(cipher.doFinal(bytes), Charsets.UTF_8)
    }.getOrNull()

    /** 表单 URL 编码 */
    fun formEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
