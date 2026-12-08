package com.ella.music

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * 车机版只随包发布简体中文。
 *
 * 英文等语种资源已随体积优化移除，应用界面语言因此固定为简体中文：
 * 系统语言、历史遗留的应用语言偏好都不再影响界面文案。
 */
internal const val HALCYON_LOCALE_TAG = "zh-CN"

internal fun Context.withHalcyonLocale(languageTag: String): Context {
    // Use this app's incoming configuration. On Android 13+ it already contains the locale
    // selected by Settings > Apps > Halcyon > Language; Resources.getSystem() loses that override.
    val incoming = resources.configuration
    val locale = resolveHalcyonLocale(languageTag)
    val configuration = Configuration(incoming).apply {
        Locale.setDefault(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setLocales(LocaleList(locale))
        } else {
            @Suppress("DEPRECATED")
            setLocale(locale)
        }
    }
    return createConfigurationContext(configuration)
}

/** 车机版固定简体中文：参数只保留签名兼容，不再参与语言选择。 */
internal fun resolveHalcyonLocale(languageTag: String): Locale = Locale.SIMPLIFIED_CHINESE

/**
 * Sync the app language to Android 13's system-managed app-language setting.
 *
 * 只剩简体中文一种语言，这里把系统侧的应用语言也钉到简体中文，
 * 避免用户在系统设置里把应用切到没有资源包的语种而看到空文案。
 */
internal fun Context.syncPlatformApplicationLocale(languageTag: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val manager = getSystemService(LocaleManager::class.java) ?: return false
    val desired = LocaleList.forLanguageTags(HALCYON_LOCALE_TAG)
    if (manager.applicationLocales == desired) return false
    manager.applicationLocales = desired
    return true
}
