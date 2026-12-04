package com.ella.music.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

object AllFilesAccess {
    fun isGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * 权限页跳转候选（按优先级排列）。
     *
     * 车机 ROM 常不实现「带 package 的 action」，必须逐级降级，否则一点就崩：
     * 1. 本应用的「所有文件访问」页（Android 11+）；
     * 2. 系统「所有文件访问」列表页（Android 11+）；
     * 3. 本应用详情页（Android 9 / 10，或前两级都没实现时）。
     *
     * 调用方依次尝试，直到某个 Intent 能被成功启动。
     */
    fun settingsIntents(context: Context): List<Intent> {
        val candidates = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            candidates += Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            candidates += Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        }
        candidates += Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
        return candidates
    }

    /** 首选的权限页跳转 Intent（保留原有调用方）。 */
    fun settingsIntent(context: Context): Intent = settingsIntents(context).first()
}
