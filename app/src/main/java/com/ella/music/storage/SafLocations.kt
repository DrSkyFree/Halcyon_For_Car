package com.ella.music.storage

import android.content.Context
import android.content.UriPermission
import android.net.Uri
import java.util.Locale

/**
 * SAF 持久授权的有效性校验。
 *
 * `takePersistableUriPermission` 正常返回并不代表授权真的拿到了：部分车机 ROM 上的
 * DocumentsProvider 会静默 no-op（既不抛异常，也不写进授权列表）。因此判断一个目录
 * 是否「仍然可用」的唯一可靠依据，是回查
 * [android.content.ContentResolver.getPersistedUriPermissions]。
 *
 * 用户在系统设置里撤销授权、或换 U 盘导致卷 UUID 变化后，这里就会判定为失效，
 * 应用据此提示重新选择目录，而不是继续把目录当成「已添加」却扫不到歌。
 */
internal object SafLocations {

    /** 该 URI 是否仍持有持久读授权。 */
    fun isAuthorized(context: Context, uri: Uri): Boolean =
        findPersisted(context, uri) != null

    /** 从已持久授权列表里找出匹配项。 */
    fun findPersisted(context: Context, uri: Uri): UriPermission? {
        val target = uri.toString()
        return context.contentResolver.persistedUriPermissions.firstOrNull { permission ->
            permission.isReadPermission && SafUriMatcher.matches(permission.uri.toString(), target)
        }
    }

    /** 过滤掉已失效（被撤销）的授权 URI。 */
    fun filterAuthorized(context: Context, uris: List<Uri>): List<Uri> =
        uris.filter { isAuthorized(context, it) }

    /**
     * 同 [filterAuthorized]，但输入输出都是 URI 字符串。
     *
     * DataStore 里存的就是字符串，读取侧过滤走这条路径，省掉一次 Uri 往返。
     */
    fun filterAuthorizedStrings(context: Context, uris: List<String>): List<String> {
        if (uris.isEmpty()) return emptyList()
        val parsed = uris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
        if (parsed.isEmpty()) return emptyList()
        val authorized = filterAuthorized(context, parsed).map { it.toString() }.toSet()
        return uris.filter { it in authorized }
    }
}

/**
 * SAF URI 的纯字符串运算：授权匹配、documentId 解析、目录去重键。
 *
 * 不引用 `android.*`，便于单元测试。
 */
internal object SafUriMatcher {

    private const val TREE_SEGMENT = "/tree/"
    private const val DOCUMENT_SEGMENT = "/document/"

    /**
     * 已授予的 URI 是否覆盖目标 URI。
     *
     * - 完全一致：最常见的情况，用户选中的目录就是授权对象。
     * - 目标落在已授予的 tree 目录之下：部分 provider 只授予上一级目录。
     *
     * 其余情况一律视为未授权：不做模糊包含匹配，避免把同名前缀的目录误判成已授权。
     */
    fun matches(granted: String, target: String): Boolean {
        if (granted == target) return true
        if (!isTreeUri(granted)) return false
        return target.startsWith(granted + "/")
    }

    /** 是否是一棵被授予的目录树（tree 且不是其下的单个 document）。 */
    fun isTreeUri(uri: String): Boolean =
        uri.contains(TREE_SEGMENT) && !uri.contains(DOCUMENT_SEGMENT)

    /**
     * 目录去重键：documentId 里的「卷内相对路径」。
     *
     * 换 U 盘后卷 UUID 会变，但同一个目录的卷内路径不变，所以去重键不能带卷标识，
     * 否则重新授权后列表里会同时留下新旧两条同一目录的记录。
     */
    fun folderKey(uri: String): String? {
        val documentId = documentIdOf(uri) ?: return null
        val path = documentId.substringAfter(':', documentId).trim('/')
        if (path.isEmpty()) return null
        return path.lowercase(Locale.ROOT)
    }

    /** 解析 URI 里的 documentId（tree / document 两种形态都支持）。 */
    fun documentIdOf(uri: String): String? {
        val treeIndex = uri.indexOf(TREE_SEGMENT)
        if (treeIndex < 0) return null
        var rest = uri.substring(treeIndex + TREE_SEGMENT.length)
        val documentIndex = rest.indexOf(DOCUMENT_SEGMENT)
        if (documentIndex >= 0) rest = rest.substring(0, documentIndex)
        rest = rest.substringBefore('?').substringBefore('#')
        if (rest.isEmpty()) return null
        return percentDecode(rest)
    }

    /**
     * 按目录去重：同一个目录只保留最后一条授权。
     *
     * 重新授权时新 URI 排在最后，因此旧的那条（授权对象可能不同）会被这条替换掉。
     */
    fun dedupeByFolder(uris: List<String>): List<String> {
        val result = ArrayList<String>(uris.size)
        val seen = HashSet<String>()
        for (index in uris.indices.reversed()) {
            val uri = uris[index]
            val key = folderKey(uri)
            // 解析不出目录的 URI（例如非 SAF 的 content URI）不做目录去重，只靠字符串去重。
            if (key == null || seen.add(key)) result.add(uri)
        }
        return result.reversed()
    }

    /** 纯 Kotlin 的百分号解码（不依赖 android.net.Uri，便于单元测试）。 */
    fun percentDecode(value: String): String {
        if ('%' !in value) return value
        val out = java.io.ByteArrayOutputStream(value.length)
        var index = 0
        while (index < value.length) {
            val current = value[index]
            if (current == '%' && index + 2 < value.length) {
                val code = value.substring(index + 1, index + 3).toIntOrNull(16)
                if (code != null) {
                    out.write(code)
                    index += 3
                    continue
                }
            }
            out.write(current.toString().toByteArray(Charsets.UTF_8))
            index++
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
