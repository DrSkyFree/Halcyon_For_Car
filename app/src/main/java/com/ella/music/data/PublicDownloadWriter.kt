package com.ella.music.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * 公共 Download 目录写入器。
 *
 * - Android 10（API 29）起走 MediaStore 的 Download 集合：作用域存储下不需要任何存储权限；
 * - Android 9 及以下（车机就是 API 28）写公共目录必须持有 WRITE_EXTERNAL_STORAGE 运行时权限。
 *
 * 导出应用数据、日志导出都走这里，保证两条出口落在一个公共目录里。
 */
object PublicDownloadWriter {
    /** 是否还需要旧的写外部存储权限（API 29 起用 MediaStore，不再需要）。 */
    fun needsLegacyWritePermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    /** 当前是否具备向公共 Download 写入的能力。 */
    fun hasWritePermission(context: Context): Boolean {
        if (!needsLegacyWritePermission()) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * 把内容写到公共 Download 目录。
     *
     * @return 展示给用户的保存位置；失败返回 null。
     */
    fun write(context: Context, fileName: String, mime: String, bytes: ByteArray): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return null
            return runCatching {
                resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("openOutputStream returned null")
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
                Environment.DIRECTORY_DOWNLOADS + "/" + fileName
            }.getOrElse {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        }
        val dir = runCatching {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }.getOrNull() ?: return null
        return runCatching {
            if (!dir.exists() && !dir.mkdirs()) error("mkdirs failed")
            val file = File(dir, fileName)
            file.writeBytes(bytes)
            file.absolutePath
        }.getOrNull()
    }

    /**
     * 打开一个可增量追加的公共 Download 文件会话（日志实时落盘用）。
     *
     * - Android 9：直接持有 `FileOutputStream(append = true)`，每次追加只写增量；
     * - Android 10+：创建一条 MediaStore 记录，每次追加整份重写（作用域存储不支持稳定的追加模式），
     *   因此调用方应降低刷新频率并控制单个文件大小。
     *
     * 返回 null 表示公共目录当前不可写（权限被撤销、磁盘只读等）。
     */
    fun openAppendSession(context: Context, fileName: String, mime: String): DownloadAppendSession? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return null
            val buffer = ByteArrayOutputStream()
            var published = false
            return DownloadAppendSession(
                location = Environment.DIRECTORY_DOWNLOADS + "/" + fileName,
                append = { bytes ->
                    runCatching {
                        buffer.write(bytes)
                        resolver.openOutputStream(uri, "w")?.use { it.write(buffer.toByteArray()) }
                            ?: error("openOutputStream returned null")
                        if (!published) {
                            resolver.update(
                                uri,
                                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                                null,
                                null
                            )
                            published = true
                        }
                        true
                    }.getOrDefault(false)
                },
                close = {
                    // 从头到尾一次都没写成功时，删除这条不可见的半成品记录。
                    runCatching { if (!published) resolver.delete(uri, null, null) }
                }
            )
        }
        val dir = runCatching {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }.getOrNull() ?: return null
        val file = File(dir, fileName)
        var openError: Throwable? = null
        val out = runCatching {
            if (!dir.exists() && !dir.mkdirs()) error("mkdirs failed")
            FileOutputStream(file, true)
        }.onFailure { openError = it }.getOrNull() ?: run {
            android.util.Log.w("PublicDownloadWriter", "open append failed: ${file.absolutePath}", openError)
            return null
        }
        return DownloadAppendSession(
            location = file.absolutePath,
            append = { bytes ->
                runCatching {
                    out.write(bytes)
                    out.flush()
                    true
                }.onFailure {
                    android.util.Log.w("PublicDownloadWriter", "append failed: ${file.absolutePath}", it)
                }.getOrDefault(false)
            },
            close = { runCatching { out.close() } }
        )
    }
}

/** 一次可追加写入的公共 Download 文件会话。 */
class DownloadAppendSession internal constructor(
    /** 展示给用户的保存位置（Download 下的路径或文件名）。 */
    val location: String,
    private val append: (ByteArray) -> Boolean,
    private val close: () -> Unit
) {
    /** 追加一段内容；返回 false 表示这次写入失败（调用方应计数并继续，不应崩溃）。 */
    fun append(bytes: ByteArray): Boolean = append.invoke(bytes)

    fun close() = close.invoke()
}
