package com.ella.music.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File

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
}
