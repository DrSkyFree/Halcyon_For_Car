package com.ella.music.storage

import android.content.Context
import android.os.storage.StorageVolume
import java.io.File
import java.util.UUID

/**
 * `android.os.storage.StorageVolume` 的版本兼容封装。
 *
 * Android 9（API 28）上：
 * - `getStorageVolumes()` 可用（API 24+），能拿到外置卷；
 * - `getDirectory()` 是 API 30 才有的公开方法，取不到挂载路径；
 * - `getUuid()` 是 API 30 才公开的，API 28 上只能反射；
 * - `getPath()` 在 API 30 之后被隐藏，只能反射调用。
 *
 * 因此这里统一用反射兜底拿 uuid / 挂载路径，失败时返回 null（宁可这个卷不出现，
 * 也不用猜出来的路径去扫盘）。
 */
object StorageVolumeCompat {

    /** 单个卷的对外描述。 */
    data class Info(
        /** 卷标识：优先 uuid，缺失时退化为挂载点名。 */
        val volumeId: String,
        /** 卷的全部已知标识（uuid + 挂载点名），用于跨通道去重。 */
        val identifiers: List<String>,
        /** 挂载绝对路径，未知时为 null。 */
        val mountPath: String?,
        /** 展示名。 */
        val description: String,
        /** 是否可移除（U 盘 / SD 卡）。 */
        val removable: Boolean,
        /** 是否主卷（内置存储）。 */
        val primary: Boolean
    )

    /** 读取卷描述信息。 */
    fun describe(context: Context, volume: StorageVolume): Info {
        val mountPath = mountPathOf(volume)
        val uuid = uuidOf(volume)
        val mountName = mountPath?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        val identifiers = listOfNotNull(uuid, mountName)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val volumeId = uuid?.takeIf { it.isNotBlank() } ?: mountName.orEmpty()
        return Info(
            volumeId = volumeId,
            identifiers = identifiers,
            mountPath = mountPath,
            description = runCatching { volume.getDescription(context) }.getOrNull().orEmpty(),
            removable = runCatching { volume.isRemovable }.getOrDefault(false),
            primary = runCatching { volume.isPrimary }.getOrDefault(false)
        )
    }

    /**
     * 取卷的挂载绝对路径。
     *
     * API 30+ 用公开的 `getDirectory()`；更早的系统反射 `getPath()` / `getPathFile()`。
     */
    fun mountPathOf(volume: StorageVolume): String? {
        runCatching {
            val directory = StorageVolume::class.java.getMethod("getDirectory").invoke(volume) as? File
            if (directory != null) return directory.absolutePath
        }
        invokeString(volume, "getPath")?.let { return it }
        invokeFile(volume, "getPathFile")?.let { return it.absolutePath }
        return null
    }

    /**
     * 取卷的 UUID 字符串。
     *
     * API 30+ 有公开的 `getUuid()` / `getStorageUuid()`；API 28 上只能反射同名隐藏方法。
     */
    fun uuidOf(volume: StorageVolume): String? {
        runCatching {
            val uuid = StorageVolume::class.java.getMethod("getUuid").invoke(volume) as? String
            if (!uuid.isNullOrBlank()) return uuid
        }
        runCatching {
            val uuid = StorageVolume::class.java.getMethod("getStorageUuid").invoke(volume) as? UUID
            if (uuid != null) return uuid.toString()
        }
        return invokeString(volume, "getUuid")
    }

    /** 反射调用返回 String 的无参方法。 */
    private fun invokeString(volume: StorageVolume, methodName: String): String? =
        runCatching {
            StorageVolume::class.java.getMethod(methodName).invoke(volume) as? String
        }.getOrNull()?.takeIf { it.isNotBlank() }

    /** 反射调用返回 File 的无参方法。 */
    private fun invokeFile(volume: StorageVolume, methodName: String): File? =
        runCatching {
            StorageVolume::class.java.getMethod(methodName).invoke(volume) as? File
        }.getOrNull()
}
