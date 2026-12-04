package com.ella.music.storage

/**
 * 跨通道去重键计算。
 *
 * 同一个物理文件在三条通道里形态各异：
 * - MediaStore 通道：`/storage/<卷>/Music/a.flac`；
 * - 直读通道：`/storage/<挂载点>/Music/a.flac`；
 * - SAF 通道：`content://…/document/<卷>:<相对路径>`。
 *
 * 因此每条记录会算出**一组别名键**，只要两条记录共享任意一个别名键，就判定为同一个文件。
 * 这样「U 盘同一首歌被直读与 SAF 各扫到一次」以及「MediaStore 与直读同时收录同一首」
 * 都不会重复入库。
 *
 * 本文件不引用 `android.*`，便于单元测试。
 */
object DedupKeys {

    /** 绝对路径别名。 */
    const val ABSOLUTE_PREFIX = "abs:"

    /** 卷 + 卷内相对路径别名。 */
    const val VOLUME_PREFIX = "vol:"

    /** URI 别名（SAF 通道）。 */
    const val URI_PREFIX = "uri:"

    /**
     * 计算一条记录的全部别名键。
     *
     * @param volumeIds 卷标识集合。挂载点名与 UUID 可能不同，两者都给出可提高匹配率。
     * @param relativePath 卷内相对路径
     * @param path 入库路径：绝对路径或 `content://` URI
     */
    fun aliases(volumeIds: List<String>, relativePath: String, path: String): Set<String> {
        val result = LinkedHashSet<String>()
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return result
        if (trimmed.startsWith("/")) {
            result += ABSOLUTE_PREFIX + normalizedPathKey(trimmed)
        } else if (trimmed.startsWith("content://", ignoreCase = true)) {
            result += URI_PREFIX + trimmed.lowercase()
        }
        val relative = relativePath.trim().trim('/').replace('\\', '/').lowercase()
        if (relative.isNotEmpty()) {
            volumeIds.filter { it.isNotBlank() }
                .forEach { token -> result += VOLUME_PREFIX + token.trim().lowercase() + ":" + relative }
            return result
        }
        // 没有显式卷内相对路径时（例如 MediaStore 条目），从绝对路径反推。
        if (trimmed.startsWith("/")) {
            volumeIdAndRelativeFromAbsolutePath(trimmed)?.let { (volume, inferredRelative) ->
                if (inferredRelative.isNotEmpty()) {
                    result += VOLUME_PREFIX + volume.lowercase() + ":" + inferredRelative.lowercase()
                }
            }
        }
        return result
    }

    /** 便捷重载：只给路径（MediaStore 条目）。 */
    fun aliasesForPath(path: String): Set<String> =
        aliases(emptyList(), "", path)
}
