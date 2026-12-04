package com.ella.music.storage

/** 文件条目的来源通道。 */
enum class FsSource {
    /** 直读通道：java.io.File 直接遍历挂载点。 */
    DIRECT,

    /** SAF 通道：Storage Access Framework 的 tree uri。 */
    SAF
}

/**
 * 双通道 FS 层的统一文件模型。
 *
 * 直读通道与 SAF 通道指向同一个物理文件，但 URI 形态不同（`file://` 与 `content://`），
 * 因此这里同时保存三样东西：
 * - [path]：入库用的路径。直读通道是绝对路径，SAF 通道是 `content://` URI；
 * - [uri]：可用于打开文件的 URI（`file://` 或 `content://`）；
 * - [volumeIds] + [relativePath]：卷内身份，用于跨通道去重。
 *
 * 本文件不引用 `android.*`，便于单元测试直接调用。
 */
data class FileEntry(
    val path: String,
    val uri: String,
    val absolutePath: String?,
    val volumeIds: List<String>,
    val relativePath: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val source: FsSource
)

/**
 * 规范化路径键：小写 + 正斜杠分隔。
 *
 * Android 上路径大小写不敏感，统一小写后 `/Music/a.FLAC` 与 `/music/a.flac` 视为同一个文件。
 */
fun normalizedPathKey(path: String): String =
    path.trim().replace('\\', '/').lowercase()

/**
 * 由绝对路径推导「卷标识 + 卷内相对路径」。
 *
 * 识别的挂载前缀：
 * - `/storage/emulated/0/...` → 卷 `primary`（内置存储）；
 * - `/storage/<卷名>/...`、`/mnt/media_rw/<卷名>/...` → 卷 `<卷名>`（U 盘 / SD 卡）。
 *
 * @return 卷标识与卷内相对路径；路径不属于任何已知挂载点时返回 null
 */
fun volumeIdAndRelativeFromAbsolutePath(path: String): Pair<String, String>? {
    val normalized = path.trim().replace('\\', '/')
    if (normalized.isEmpty()) return null
    val segments = normalized.split('/').filter { it.isNotEmpty() }
    if (segments.isEmpty()) return null
    val primaryIndex = segments.indexOf("emulated")
    if (primaryIndex >= 0 && segments.getOrNull(primaryIndex + 1) == "0") {
        return "primary" to segments.drop(primaryIndex + 2).joinToString("/")
    }
    val selfIndex = segments.indexOf("self")
    if (selfIndex >= 0 && segments.getOrNull(selfIndex + 1) == "primary") {
        return "primary" to segments.drop(selfIndex + 2).joinToString("/")
    }
    val anchor = segments.indexOfFirst { it == "storage" || it == "media_rw" }
    if (anchor >= 0) {
        val volume = segments.getOrNull(anchor + 1)?.takeIf { it.isNotEmpty() } ?: return null
        return volume to segments.drop(anchor + 2).joinToString("/")
    }
    return null
}
