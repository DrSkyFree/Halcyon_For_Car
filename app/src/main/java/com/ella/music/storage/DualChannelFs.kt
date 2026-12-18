package com.ella.music.storage

import android.content.Context
import android.net.Uri
import android.util.Log

/**
 * 双通道 FS 层：直读优先，SAF 补位。
 *
 * **为什么需要两个通道而不是二选一：**
 * - 直读只能看见当前挂载的外部卷，且需要文件读权限；
 * - SAF 能覆盖任意 provider（第三方网盘、内置存储子目录、用户只授权的 U 盘子目录），但慢；
 * - 用户可能只授权了 U 盘里的某个子目录，此时 SAF 是唯一入口。
 *
 * **重叠问题（必须处理）：** 同一个 U 盘根目录如果既被直扫覆盖、又被用户 SAF 授权，
 * 同一个文件会以两种 URI 出现（`file://` 与 `content://`），
 * 而曲库是按路径去重的，会入库两次。这里用「跨通道去重键」（见 [DedupKeys]）解决：
 * 两条通道解析出的物理身份一致时只保留先到的那条。
 *
 * 顺序上先跑直扫：它更快，而且拿到的 `file://` 对本地播放器更友好；
 * SAF 后跑，重复项被去重键挡掉，只补上直扫看不到的部分。
 */
class DualChannelFs(
    private val direct: DirectFs?,
    private val saf: SafFs?
) {

    /**
     * 遍历两条通道，产出合并去重后的条目。
     *
     * 一路成功即算成功：SAF 授权过期这类局部问题不应该让整张音乐库清空。
     */
    suspend fun scan(onProgress: ((Int) -> Unit)? = null): List<FileEntry> {
        val sources = listOfNotNull(direct, saf)
        if (sources.isEmpty()) return emptyList()
        val seen = HashSet<String>()
        val merged = ArrayList<FileEntry>()
        var succeeded = 0
        var firstFailure: Throwable? = null
        // 两条通道串行执行：并行会同时抢 U 盘的顺序读带宽，
        // 在 FAT32 上反而比串行更慢，而且串行才能让 seen 集合免加锁。
        val scanStart = System.currentTimeMillis()
        var channelRaw = 0
        var channelDuplicates = 0
        sources.forEach { source ->
            val started = System.currentTimeMillis()
            val name = when (source) {
                is DirectFs -> "direct"
                is SafFs -> "saf"
                else -> "unknown"
            }
            val result = runCatching {
                when (source) {
                    is DirectFs -> source.scan()
                    is SafFs -> source.scan(onProgress)
                    else -> emptyList()
                }
            }
            val elapsed = System.currentTimeMillis() - started
            result.onSuccess { items ->
                succeeded++
                var duplicates = 0
                items.forEach { entry ->
                    val aliases = entry.aliases()
                    if (aliases.isEmpty() || aliases.none { seen.contains(it) }) {
                        aliases.forEach { seen.add(it) }
                        merged += entry
                        onProgress?.invoke(merged.size)
                    } else {
                        duplicates++
                    }
                }
                com.ella.music.data.scanner.UsbScanTrace.channel(name, 0, items.size - duplicates, elapsed)
                channelRaw += items.size
                channelDuplicates += duplicates
            }.onFailure { error ->
                Log.w(TAG, "FS channel scan failed", error)
                com.ella.music.data.scanner.UsbScanTrace.channel(name, 0, 0, elapsed, error.message ?: error.javaClass.simpleName)
                if (firstFailure == null) firstFailure = error
            }
        }
        if (succeeded == 0) {
            val failure = firstFailure
            if (failure != null) throw failure
        }
        com.ella.music.data.scanner.UsbScanTrace.merged(
            raw = channelRaw,
            kept = merged.size,
            duplicates = channelDuplicates,
            timeMs = System.currentTimeMillis() - scanStart
        )
        return merged
    }

    /** 条目的跨通道去重别名集合。 */
    private fun FileEntry.aliases(): Set<String> = DedupKeys.aliases(
        volumeIds = volumeIds,
        relativePath = relativePath,
        path = path
    )

    companion object {
        private const val TAG = "DualChannelFs"

        /**
         * 按当前设备条件组装双通道。
         *
         * 没有外部卷时 [DirectFs] 为 null；没有持久授权时 [SafFs] 为 null。
         * 两者都不可用时返回 null，由调用方跳过 FS 层。
         */
        fun create(
            context: Context,
            roots: List<StorageRoot>,
            treeUris: List<Uri>
        ): DualChannelFs? {
            val direct = if (roots.isEmpty()) null else DirectFs(roots)
            val saf = if (treeUris.isEmpty()) null else SafFs(context, treeUris)
            if (direct == null && saf == null) return null
            return DualChannelFs(direct, saf)
        }
    }
}
