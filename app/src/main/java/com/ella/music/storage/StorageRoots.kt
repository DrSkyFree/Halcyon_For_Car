package com.ella.music.storage

import android.content.Context
import android.os.storage.StorageManager
import android.util.Log
import java.io.File

/**
 * 一个可直读的卷挂载点。
 *
 * @param dir 挂载目录
 * @param volumeId 卷标识（优先 UUID，缺失时退化为挂载点名）
 * @param identifiers 卷的全部已知标识，用于跨通道去重
 * @param description 展示名
 * @param removable 是否可移除（U 盘 / SD 卡）
 * @param primary 是否主卷（内置存储）
 */
data class StorageRoot(
    val dir: File,
    val volumeId: String,
    val identifiers: List<String>,
    val description: String,
    val removable: Boolean,
    val primary: Boolean
) {
    /** 挂载点是否仍然可用（U 盘拔出后目录会消失或不可读）。 */
    val isAvailable: Boolean
        get() = dir.isDirectory && dir.canRead()

    override fun toString(): String = dir.absolutePath
}

/**
 * 枚举「当前可直读的外部卷挂载点」。
 *
 * 两条来源：
 * 1. 系统卷表 [StorageManager.getStorageVolumes]（API 24+）——能拿到 UUID 与展示名；
 * 2. 挂载点名兜底——车机 ROM 命名极不统一（`1A2B-3C4D`、`1234`、`usb0`、`udisk0`、
 *    `disk1`、`sdcard0`），系统卷表拿不全时靠目录名补齐。
 *
 * 兜底目录必须「当前有权限且包含音频文件」才会被纳入，避免把系统目录当成音乐卷。
 */
object StorageRoots {

    private const val TAG = "StorageRoots"

    /** 需要扫描的挂载点父目录。 */
    private val MOUNT_BASES = listOf("/storage", "/mnt/media_rw")

    /** 兜底探测音频文件时的最大深度。 */
    private const val AUDIO_PROBE_DEPTH = 2

    /** 兜底探测音频文件时的最大条目数。 */
    private const val AUDIO_PROBE_LIMIT = 200

    /** 枚举当前可直读的卷。 */
    fun discover(context: Context): List<StorageRoot> {
        val merged = LinkedHashMap<String, StorageRoot>()
        val fromManager = fromStorageManager(context)
        fromManager.forEach { merged.putIfAbsent(it.dir.absolutePath, it) }
        val fromDirs = fromMountDirectories(probeAudio = true)
        fromDirs.forEach { merged.putIfAbsent(it.dir.absolutePath, it) }
        val result = merged.values.filter { it.isAvailable }
        val remotes = result.count { !it.primary && it.removable }
        com.ella.music.data.scanner.UsbScanTrace.roots(
            fromManager.size,
            fromDirs.size,
            remotes,
            result.joinToString(",") { it.dir.absolutePath + (if (it.primary) ":primary" else "") }
        )
        return result
    }

    /**
     * 轮询用的轻量卷枚举。
     *
     * 与 [discover] 的唯一区别：不做「目录里是否含音频文件」的探测。
     * 探测要遍历挂载点两层目录，放进 5 秒一次的轮询里会持续读 U 盘，
     * 既费电，也可能把处于待机状态的盘唤醒。
     *
     * 轮询只用来感知「卷集合与卷根指纹」的变化，真正扫描仍然走 [discover]。
     */
    fun discoverForPolling(context: Context): List<StorageRoot> {
        val merged = LinkedHashMap<String, StorageRoot>()
        fromStorageManager(context).forEach { merged.putIfAbsent(it.dir.absolutePath, it) }
        fromMountDirectories(probeAudio = false).forEach { merged.putIfAbsent(it.dir.absolutePath, it) }
        return merged.values.filter { it.isAvailable }
    }

    /** 系统卷表里的外部卷。 */
    private fun fromStorageManager(context: Context): List<StorageRoot> {
        val storageManager = runCatching {
            context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        }.getOrNull() ?: return emptyList()
        val volumes = runCatching { storageManager.storageVolumes }.getOrNull() ?: return emptyList()
        return volumes.mapNotNull { volume ->
            val info = runCatching { StorageVolumeCompat.describe(context, volume) }.getOrNull()
                ?: return@mapNotNull null
            val mountPath = info.mountPath ?: return@mapNotNull null
            val dir = File(mountPath)
            if (!dir.isDirectory) return@mapNotNull null
            StorageRoot(
                dir = dir,
                volumeId = info.volumeId,
                identifiers = info.identifiers,
                description = info.description,
                removable = info.removable,
                primary = info.primary
            )
        }
    }

    /**
     * 挂载点名兜底。
     *
     * 这里不递归、不做深层探测（除 `/storage` 下常见的软链外），只按目录名匹配候选，
     * 再要求「可读且含音频」才纳入。
     */
    private fun fromMountDirectories(probeAudio: Boolean): List<StorageRoot> {
        val roots = mutableListOf<StorageRoot>()
        MOUNT_BASES.forEach { base ->
            val baseDir = File(base)
            if (!baseDir.isDirectory) return@forEach
            val children = runCatching { baseDir.listFiles() }.getOrNull() ?: return@forEach
            children.forEach { child ->
                if (!child.isDirectory) return@forEach
                if (!StorageMountRules.isCandidateMountName(child.name)) return@forEach
                if (StorageMountRules.isInternalMountPath(child.absolutePath)) return@forEach
                if (!child.canRead()) return@forEach
                if (probeAudio && !containsAudioFiles(child)) return@forEach
                roots += StorageRoot(
                    dir = child,
                    volumeId = child.name,
                    identifiers = listOf(child.name),
                    description = child.name,
                    removable = true,
                    primary = false
                )
            }
        }
        return roots
    }

    /**
     * 浅层探测目录里是否存在音频文件。
     *
     * 只为兜底卷使用：系统卷表认得出的卷不需要这一步。
     */
    private fun containsAudioFiles(dir: File): Boolean {
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(dir to 0)
        var inspected = 0
        while (queue.isNotEmpty()) {
            val (current, depth) = queue.removeFirst()
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            children.forEach { child ->
                if (inspected >= AUDIO_PROBE_LIMIT) return false
                inspected++
                if (child.isDirectory) {
                    if (depth < AUDIO_PROBE_DEPTH && !child.name.startsWith('.')) {
                        queue.add(child to depth + 1)
                    }
                } else if (child.length() > 0L &&
                    AudioMime.extensionOf(child.name) in AudioMime.audioExtensions
                ) {
                    return true
                }
            }
        }
        return false
    }
}
