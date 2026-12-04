package com.ella.music.storage

/**
 * 扩展名 → MIME 映射，以及「是否无损」「是否视频」的判定。
 *
 * 本文件刻意不引用任何 `android.*` 类型：判定逻辑是纯函数，可以在单元测试里
 * 直接调用（见 app/src/test/java/com/ella/music/storage/AudioMimeTest.kt）。
 *
 * 为什么需要它：U 盘上的文件不经过 MediaStore 索引，直读通道拿不到 provider 给出的
 * MIME，只能按扩展名判定；而车机 ROM 常把 flac / ape 直接报成 octet-stream，
 * 因此这里既提供扩展名白名单，也提供 octet-stream 的二次确认。
 */
object AudioMime {

    /** 无法判定时的兜底 MIME（与 SAF 通道保持一致）。 */
    const val OCTET_STREAM = "application/octet-stream"

    /** 扩展名 → MIME 映射表；未命中一律返回 [OCTET_STREAM]。 */
    private val TABLE: Map<String, String> = mapOf(
        "mp3" to "audio/mpeg",
        "mp2" to "audio/mpeg",
        "mpga" to "audio/mpeg",
        "flac" to "audio/flac",
        "alac" to "audio/mp4",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "opus" to "audio/opus",
        "spx" to "audio/ogg",
        "aac" to "audio/aac",
        "m4a" to "audio/mp4",
        "m4b" to "audio/mp4",
        "m4r" to "audio/mp4",
        "m4p" to "audio/mp4",
        "mp4" to "audio/mp4",
        "wav" to "audio/wav",
        "wave" to "audio/wav",
        "wma" to "audio/x-ms-wma",
        "asf" to "audio/x-ms-wma",
        "aiff" to "audio/aiff",
        "aif" to "audio/aiff",
        "aifc" to "audio/aiff",
        "afc" to "audio/aiff",
        "ape" to "audio/x-ape",
        "dsf" to "audio/x-dsf",
        "dff" to "audio/x-dff",
        "dsdiff" to "audio/x-dff",
        "dts" to "audio/vnd.dts",
        "dtshd" to "audio/vnd.dts.hd",
        "wv" to "audio/x-wavpack",
        "tta" to "audio/x-tta",
        "mpc" to "audio/x-musepack",
        "shn" to "audio/x-shorten",
        "mka" to "audio/x-matroska",
        "amr" to "audio/amr",
        "mid" to "audio/midi",
        "midi" to "audio/midi"
    )

    /** 音频扩展名白名单（[TABLE] 的键集合）。 */
    val audioExtensions: Set<String> = TABLE.keys

    /**
     * 无损格式扩展名白名单。
     *
     * 判定依据是扩展名而不是 MIME：`audio/mp4` 既可能是 AAC（有损）也可能是
     * ALAC（无损），只看 MIME 会误判。
     */
    private val LOSSLESS_EXTENSIONS: Set<String> = setOf(
        "flac", "alac",
        "wav", "wave",
        "aiff", "aif", "aifc", "afc",
        "ape",
        "dsf", "dff", "dsdiff",
        "wv", "tta", "mpc", "shn"
    )

    /** 无损 MIME 白名单（`audio/mp4` 不在其中，因为 ALAC 与 AAC 共用该 MIME）。 */
    private val LOSSLESS_MIME_TYPES: Set<String> = setOf(
        "audio/flac",
        "audio/x-flac",
        "audio/wav",
        "audio/x-wav",
        "audio/aiff",
        "audio/x-aiff",
        "audio/x-ape",
        "audio/x-dsf",
        "audio/x-dff",
        "audio/x-wavpack",
        "audio/x-tta",
        "audio/x-musepack",
        "audio/x-shorten"
    )

    /** 视频扩展名白名单（`mp4` 不在其中：它同时承载 m4a 音频）。 */
    private val VIDEO_EXTENSIONS: Set<String> = setOf(
        "mkv", "webm", "avi", "mov", "flv", "wmv", "mpg", "mpeg",
        "3gp", "3g2", "ts", "m4v", "vob", "ogv", "rmvb", "rm", "mts", "m2ts"
    )

    /** 取文件名的小写扩展名（不含点）。 */
    fun extensionOf(fileName: String): String =
        fileName.substringAfterLast('.', "").lowercase()

    /** 扩展名 → MIME；未命中返回 [OCTET_STREAM]。 */
    fun ofExtension(extension: String): String =
        TABLE[extension.lowercase()] ?: OCTET_STREAM

    /** 文件名 → MIME；未命中返回 [OCTET_STREAM]。 */
    fun of(fileName: String): String = ofExtension(extensionOf(fileName))

    /**
     * 是否为无损音频。
     *
     * @param mimeType provider 或映射表给出的 MIME，可为空
     * @param fileName 文件名，用于区分 `audio/mp4` 下的 AAC 与 ALAC
     */
    fun isLossless(mimeType: String?, fileName: String): Boolean {
        val extension = extensionOf(fileName)
        if (extension in LOSSLESS_EXTENSIONS) return true
        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return normalizedMime in LOSSLESS_MIME_TYPES
    }

    /** 是否为视频文件（按 MIME 前缀或视频扩展名判定）。 */
    fun isVideo(mimeType: String?, fileName: String): Boolean {
        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (normalizedMime.startsWith("video/")) return true
        return extensionOf(fileName) in VIDEO_EXTENSIONS
    }

    /**
     * 是否可以当作音频入库。
     *
     * `application/octet-stream` 走扩展名二次确认：U 盘上的 flac / ape 大量被报成
     * octet-stream，直接按 MIME 过滤会漏掉整张无损专辑。
     */
    fun isAudioCandidate(mimeType: String?, fileName: String): Boolean {
        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (normalizedMime.startsWith("audio/")) return true
        val extension = extensionOf(fileName)
        return normalizedMime == OCTET_STREAM && extension in audioExtensions
    }
}
