package com.ella.music.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

object AppIconManager {

    // Launcher aliases are declared in the source namespace even when a build is repackaged.
    // Do not derive this through Class.packageName: it compiles to Class.getPackageName(), which
    // only exists on Android 12+ and crashes Android 10/11 during Application startup.
    private const val LAUNCHER_ALIAS_PACKAGE = "com.ella.music"

    fun notificationIconRes(): Int = com.ella.music.R.drawable.ic_flyme_ticker

    fun updateTaskIcon(context: Context) {
        var current = context
        while (current is android.content.ContextWrapper && current !is android.app.Activity) {
            val next = current.baseContext
            if (next === current) return
            current = next
        }
        val activity = current as? android.app.Activity ?: return
        runCatching {
            val label = context.getString(com.ella.music.R.string.app_name)
            // 任务缩略图统一交给系统主题解析：不注入自绘位图，避免绕过厂商的图标主题管线。
            @Suppress("DEPRECATION")
            activity.setTaskDescription(android.app.ActivityManager.TaskDescription(label))
        }.onFailure { Log.w(TAG, "Cannot update task icon", it) }
    }

    /** 图标变体机制已拆除：历史值（anime/loli/traditional/black_hair）一律归一为 default。 */
    fun normalize(style: String?): String = SettingsManager.APP_ICON_STYLE_DEFAULT

    internal fun needsAliasStateChange(
        componentState: Int,
        manifestEnabled: Boolean,
        desiredEnabled: Boolean
    ): Boolean = isAliasEffectivelyEnabled(componentState, manifestEnabled) != desiredEnabled

    internal fun isAliasEffectivelyEnabled(
        componentState: Int,
        manifestEnabled: Boolean
    ): Boolean = when (componentState) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
        else -> manifestEnabled
    }

    internal fun launcherAliasClassName(aliasSuffix: String): String =
        "$LAUNCHER_ALIAS_PACKAGE$aliasSuffix"

    private const val TAG = "AppIconManager"
}
