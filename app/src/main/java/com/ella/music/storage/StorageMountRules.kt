package com.ella.music.storage

/**
 * 挂载点识别与卷指纹计算的纯规则。
 *
 * 车机 ROM 的挂载点命名极不统一：常见有 `1A2B-3C4D`（UUID 形态）、`1234`（短标识）、
 * `usb0`、`udisk0`、`disk1`、`sdcard0`。因此除了系统卷表之外，还必须有一层
 * 「按目录名兜底」的识别规则。
 *
 * 本文件不引用 `android.*`，规则可以直接在单元测试里验证。
 */
object StorageMountRules {

    /** 挂载点目录名候选正则。 */
    val MOUNT_CANDIDATE_PATTERN: Regex = Regex(
        """^(?:[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}|[0-9A-Fa-f]{8}|[0-9A-Fa-f]{4}|sdcard\d*|usb\d+|udisk\d*|disk\d+)$"""
    )

    /** 内置存储挂载点，必须排除，否则会与主卷重复扫描。 */
    const val INTERNAL_MOUNT_PREFIX = "/storage/emulated"

    /** 内置存储的 self 软链目录。 */
    const val INTERNAL_SELF_MOUNT = "/storage/self"

    /**
     * 判断一个目录名是否可能是外置卷挂载点。
     *
     * @param name `/storage` 下的子目录名
     */
    fun isCandidateMountName(name: String): Boolean =
        MOUNT_CANDIDATE_PATTERN.matches(name.trim())

    /** 判断路径是否属于内置存储挂载点（需要排除）。 */
    fun isInternalMountPath(path: String): Boolean {
        val normalized = path.trim().replace('\\', '/').trimEnd('/')
        return normalized.startsWith(INTERNAL_MOUNT_PREFIX) ||
            normalized.startsWith(INTERNAL_SELF_MOUNT) ||
            normalized == "/storage/container"
    }

    /**
     * 计算卷指纹。
     *
     * 只取根目录一层的修改时间与直接子项数：递归求指纹本身就要遍历整卷，
     * 等于每轮轮询都全量扫描，得不偿失。乘 31 是为了让「子项数变了但 mtime 没变」
     * 也能落进不同的指纹。
     */
    fun volumeFingerprint(lastModified: Long, childCount: Int): Long =
        lastModified * 31L + childCount.toLong()

    /** 合并多个卷的指纹。 */
    fun combineFingerprints(fingerprints: List<Long>): Long =
        fingerprints.fold(0L) { acc, value -> acc * 31L + value }

    /**
     * 两份卷指纹快照的差异。
     *
     * @param mounted 新出现的卷挂载点（U 盘插入）
     * @param ejected 消失的卷挂载点（U 盘拔出）
     * @param changed 仍然存在但指纹变化的卷挂载点（盘内文件有变动）
     */
    data class VolumeFingerprintDiff(
        val mounted: List<String>,
        val ejected: List<String>,
        val changed: List<String>
    )

    /**
     * 比较两轮卷指纹快照。
     *
     * 纯函数：不碰文件系统，方便直接做单元测试。
     */
    fun diffVolumeFingerprints(
        previous: Map<String, Long>,
        current: Map<String, Long>
    ): VolumeFingerprintDiff {
        val mounted = (current.keys - previous.keys).sorted()
        val ejected = (previous.keys - current.keys).sorted()
        val changed = current.keys
            .filter { previous.containsKey(it) && previous[it] != current[it] }
            .sorted()
        return VolumeFingerprintDiff(
            mounted = mounted,
            ejected = ejected,
            changed = changed
        )
    }
}
