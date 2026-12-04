package com.ella.music.storage

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/**
 * 直读通道：用 `java.io.File` 直接遍历卷挂载点。
 *
 * 这是 Android 9 上发现 U 盘音乐的唯一可靠路径——API 28 的 MediaStore 没有多卷支持，
 * U 盘根本不会被索引。
 *
 * 与 SAF 通道相比：列目录不跨进程、元数据一次拿全，但**没有变更通知**，只能靠
 * [com.ella.music.data.scanner.UsbMountWatcher] 的指纹轮询发现变化。
 *
 * 遍历策略：
 * - 目录级并发（固定并发度，避免 U 盘随机读被打乱）；
 * - 跳过隐藏文件与 0 字节文件（U 盘上大量存在取消拷贝留下的空壳）；
 * - 单个目录读失败只跳过该目录，不中断整盘扫描；
 * - 限制最大深度与最大条目数，防止异常目录把扫描拖死。
 */
class DirectFs(
    private val roots: List<StorageRoot>,
    private val maxDepth: Int = DEFAULT_MAX_DEPTH,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val parallelism: Int = DEFAULT_PARALLELISM
) {

    /** 一个待遍历的目录任务。 */
    private data class DirectoryTask(
        val root: StorageRoot,
        val dir: File,
        val relativePath: String,
        val depth: Int
    )

    /**
     * 遍历所有卷，产出去重前的文件条目。
     *
     * @return 直读通道发现的音频文件条目
     */
    suspend fun scan(): List<FileEntry> = withContext(Dispatchers.IO) {
        // 主卷由 MediaStore 覆盖，直读只负责外置可移除卷（U 盘 / SD 卡）；
        // 否则同一批内置歌曲会被两条通道各收一遍。
        val usableRoots = roots.filter { it.isAvailable && !it.primary }
        if (usableRoots.isEmpty()) return@withContext emptyList()
        val entries = Collections.synchronizedList(ArrayList<FileEntry>())
        val emitted = AtomicInteger(0)
        val visitedDirs = Collections.synchronizedSet(HashSet<String>())
        val queue = Channel<DirectoryTask>(Channel.UNLIMITED)
        coroutineScope {
            val workers = (1..parallelism.coerceAtLeast(1)).map {
                launch(Dispatchers.IO) {
                    for (task in queue) {
                        if (emitted.get() >= maxEntries) continue
                        listDirectory(task, entries, emitted, visitedDirs, queue)
                    }
                }
            }
            usableRoots.forEach { root ->
                queue.send(DirectoryTask(root, root.dir, "", 0))
            }
            queue.close()
            workers.forEach { it.join() }
        }
        entries.toList()
    }

    /** 列出一个目录，把子目录入队、把音频文件落库。 */
    private fun listDirectory(
        task: DirectoryTask,
        entries: MutableList<FileEntry>,
        emitted: AtomicInteger,
        visitedDirs: MutableSet<String>,
        queue: Channel<DirectoryTask>
    ) {
        // 单目录读失败（权限位异常、FAT 表损坏）只跳过这个目录，
        // 不让整盘扫描失败——车机上这张盘可能有一半是坏目录。
        val children = runCatching { task.dir.listFiles() }.getOrNull() ?: return
        children.forEach { child ->
            if (emitted.get() >= maxEntries) return
            val name = child.name
            // 隐藏文件与隐藏目录（车载 U 盘上多为系统垃圾）一律跳过。
            if (name.startsWith('.')) return@forEach
            val childRelative = if (task.relativePath.isEmpty()) name else "${task.relativePath}/$name"
            if (child.isDirectory) {
                if (task.depth >= maxDepth) return@forEach
                val canonical = runCatching { child.canonicalPath }.getOrNull() ?: return@forEach
                // 软链回环（/storage/self/primary 之类）会导致无限递归，这里按真实路径去重。
                if (!visitedDirs.add(canonical)) return@forEach
                queue.trySend(
                    DirectoryTask(task.root, child, childRelative, task.depth + 1)
                )
                return@forEach
            }
            val extension = AudioMime.extensionOf(name)
            if (extension !in AudioMime.audioExtensions) return@forEach
            val size = runCatching { child.length() }.getOrDefault(0L)
            // 0 字节文件一律跳过：进流水线只会白白占用一次标签解析。
            if (size <= 0L) return@forEach
            if (emitted.get() >= maxEntries) return@forEach
            emitted.incrementAndGet()
            entries += FileEntry(
                path = child.absolutePath,
                uri = Uri.fromFile(child).toString(),
                absolutePath = child.absolutePath,
                volumeIds = task.root.identifiers.ifEmpty { listOf(task.root.volumeId) },
                relativePath = childRelative,
                displayName = name,
                mimeType = AudioMime.of(name),
                sizeBytes = size,
                modifiedMs = runCatching { child.lastModified() }.getOrDefault(0L),
                source = FsSource.DIRECT
            )
        }
    }

    companion object {
        /** 最大遍历深度。 */
        const val DEFAULT_MAX_DEPTH = 12

        /** 单次扫描的最大条目数。 */
        const val DEFAULT_MAX_ENTRIES = 200_000

        /** 目录级并发度。 */
        const val DEFAULT_PARALLELISM = 8
    }
}
