package com.ella.music.data.scanner

import com.ella.music.storage.DedupKeys
import com.ella.music.storage.FileEntry
import com.ella.music.storage.FsSource

/**
 * FS 通道条目：条目本体 + 跨通道去重别名键。
 *
 * 别名键在入队时就算好，因为后面合并时需要拿它和 MediaStore 条目的别名键比对。
 */
data class FsAudioEntry(
    val item: MediaStoreAudioItem,
    val aliasKeys: Set<String>
)

/**
 * 把 FS 层条目适配成扫描层现有的 [MediaStoreAudioItem] 结构。
 *
 * FS 通道拿不到标签（标签在 Stage2 补齐），因此标题先取文件名，艺术家 / 专辑留空，
 * 由现有的兜底逻辑填「Unknown Artist / Unknown Album」。
 *
 * id 用路径哈希取负数：与 [toFallbackAudioItem] 保持一致，
 * 负 id 表示「非 MediaStore 行」，下游据此走文件路径而不是 MediaStore URI。
 */
fun FileEntry.toFsAudioEntry(): FsAudioEntry {
    val name = displayName.ifBlank { path.substringAfterLast('/') }
    val title = name.substringBeforeLast('.', name).ifBlank { name }
    val stableId = -kotlin.math.abs(path.hashCode().toLong()).coerceAtLeast(1L)
    val modified = modifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis()
    val item = MediaStoreAudioItem(
        id = stableId,
        title = title,
        artist = "",
        album = "",
        albumId = 0L,
        duration = 0L,
        path = path,
        fileName = name,
        fileSize = sizeBytes.coerceAtLeast(0L),
        mimeType = mimeType,
        dateAdded = modified,
        dateModified = modified,
        trackNumber = 0,
        discNumber = 0,
        source = if (source == FsSource.SAF) {
            MediaStoreAudioItemSource.FS_SAF
        } else {
            MediaStoreAudioItemSource.FS_DIRECT
        }
    )
    return FsAudioEntry(item, DedupKeys.aliases(volumeIds, relativePath, path))
}

/** MediaStore 与 FS 通道合并后的统计。 */
data class FsMergeStats(
    /** 参与合并的 MediaStore 条目数。 */
    val mediaStoreItemCount: Int,
    /** 真正入库的 FS 通道条目数。 */
    val fsItemCount: Int,
    /** 被判定为重复而丢弃的 FS 通道条目数。 */
    val fsDuplicateCount: Int,
    /** 合并后的总条目数。 */
    val mergedItemCount: Int
)

/**
 * 把 MediaStore 结果与 FS 通道结果合并去重。
 *
 * 去重不只看路径：同一个文件在 MediaStore 里是绝对路径、在 SAF 里是 content:// URI，
 * 只有「卷 id + 卷内相对路径」才能把两边认成同一个文件（见 [DedupKeys]）。
 *
 * MediaStore 优先：它自带标签；FS 通道只提供文件名与大小。
 */
fun mergeMediaStoreWithFsEntries(
    mediaStoreItems: List<MediaStoreAudioItem>,
    fsEntries: List<FsAudioEntry>
): Pair<List<MediaStoreAudioItem>, FsMergeStats> {
    val merged = ArrayList<MediaStoreAudioItem>(mediaStoreItems.size + fsEntries.size)
    val seenPaths = HashSet<String>()
    val seenAliases = HashSet<String>()
    mediaStoreItems.forEach { item ->
        val key = item.path.normalizedAudioPathKey()
        if (key.isBlank() || !seenPaths.add(key)) return@forEach
        merged += item
        seenAliases += DedupKeys.aliasesForPath(item.path)
    }
    var fsAdded = 0
    var fsDuplicate = 0
    fsEntries.forEach { entry ->
        val key = entry.item.path.normalizedAudioPathKey()
        if (key.isBlank()) return@forEach
        val aliases = entry.aliasKeys
        val duplicated = seenPaths.contains(key) ||
            (aliases.isNotEmpty() && aliases.any { seenAliases.contains(it) })
        if (duplicated) {
            fsDuplicate++
            return@forEach
        }
        seenPaths += key
        seenAliases += aliases
        merged += entry.item
        fsAdded++
    }
    return merged to FsMergeStats(
        mediaStoreItemCount = mediaStoreItems.size,
        fsItemCount = fsAdded,
        fsDuplicateCount = fsDuplicate,
        mergedItemCount = merged.size
    )
}
