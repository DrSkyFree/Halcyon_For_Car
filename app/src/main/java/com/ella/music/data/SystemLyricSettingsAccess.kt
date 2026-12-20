package com.ella.music.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * System-surface lyric bridges that remain on the car build: the notification button selection.
 * Bluetooth (AVRCP) lyric delivery, ColorOS lock-screen lyrics and other external delivery stacks
 * were removed: they had no car UI entry and only pushed our lyrics out to other apps.
 *
 * Extracted verbatim from [SettingsManager], which implements this interface via class
 * delegation so every call site keeps using settingsManager.<member> unchanged. All flow
 * properties MUST stay eagerly-initialised stored properties (never computed get() =):
 * Compose collectAsState keys on the flow instance, and a fresh instance per access would
 * restart collection on every recomposition.
 */
interface SystemLyricSettingsAccess {
    val mediaNotificationButtonIds: Flow<List<String>>
}

internal class SystemLyricSettingsAccessImpl(private val context: Context) : SystemLyricSettingsAccess {

    // 车机版：通知按钮组合固定默认（播放模式、爱心），设置项已裁剪。
    override val mediaNotificationButtonIds: Flow<List<String>> =
        kotlinx.coroutines.flow.flowOf(SettingsManager.DEFAULT_MEDIA_NOTIFICATION_BUTTON_IDS)

}
