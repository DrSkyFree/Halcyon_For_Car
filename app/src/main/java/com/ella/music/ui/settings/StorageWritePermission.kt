package com.ella.music.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.AllFilesAccess
import com.ella.music.data.PublicDownloadWriter
import com.ella.music.ui.components.EllaMiuixDialog
import com.ella.music.ui.components.EllaMiuixDialogActions

/**
 * 公共 Download 写入权限的闸门。
 *
 * 导出应用数据、导出日志都要落到公共 Download：
 * - Android 9（车机）需要 WRITE_EXTERNAL_STORAGE 运行时权限；
 * - Android 10+ 走 MediaStore，不需要权限。
 *
 * 这里统一做「先检查、缺权限就弹窗引导授权」，避免导出时静默失败。
 */
@Composable
internal fun rememberDownloadWritePermissionRequest(
    onGranted: () -> Unit,
    onDenied: () -> Unit
): () -> Unit {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onGranted() else onDenied()
    }
    return {
        when {
            PublicDownloadWriter.hasWritePermission(context) -> onGranted()
            PublicDownloadWriter.needsLegacyWritePermission() ->
                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            else -> {
                // Android 11+：跳系统「所有文件访问」页，用户返回后自行再次操作。
                val intent = AllFilesAccess.settingsIntents(context)
                    .firstOrNull { it.resolveActivity(context.packageManager) != null }
                if (intent == null) {
                    onDenied()
                } else {
                    runCatching { context.startActivity(intent) }
                        .onSuccess { onDenied() }
                        .onFailure { onDenied() }
                }
            }
        }
    }
}

/** 缺少存储写入权限时的提示弹窗。 */
@Composable
internal fun StorageWritePermissionDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onRequest: () -> Unit,
    title: String = stringResource(R.string.storage_permission_title),
    summary: String = stringResource(R.string.storage_permission_message),
    confirmText: String = stringResource(R.string.storage_permission_grant)
) {
    EllaMiuixDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss
    ) {
        EllaMiuixDialogActions(
            cancelText = stringResource(R.string.common_cancel),
            confirmText = confirmText,
            onCancel = onDismiss,
            onConfirm = onRequest
        )
    }
}
