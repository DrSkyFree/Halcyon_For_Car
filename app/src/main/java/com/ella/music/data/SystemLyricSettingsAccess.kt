package com.ella.music.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.ella.music.data.SettingsManager.Companion.KEY_BLUETOOTH_LYRIC_ENABLED
import com.ella.music.data.SettingsManager.Companion.KEY_BLUETOOTH_LYRIC_PRONUNCIATION
import com.ella.music.data.SettingsManager.Companion.KEY_BLUETOOTH_LYRIC_TRANSLATION
import com.ella.music.data.SettingsManager.Companion.KEY_COLOROS_LOCK_SCREEN_LYRIC_ENABLED
import com.ella.music.data.SettingsManager.Companion.KEY_COLOROS_LOCK_SCREEN_LYRIC_MODE
import com.ella.music.data.SettingsManager.Companion.LIVE_UPDATE_LYRIC_MODE_ORIGINAL
import com.ella.music.data.SettingsManager.Companion.LIVE_UPDATE_LYRIC_MODE_PRONUNCIATION
import com.ella.music.data.SettingsManager.Companion.LIVE_UPDATE_LYRIC_DISPLAY_MODE_COMPACT
import com.ella.music.data.SettingsManager.Companion.LIVE_UPDATE_LYRIC_DISPLAY_MODE_FULL
import com.ella.music.data.SettingsManager.Companion.LIVE_UPDATE_LYRIC_SECONDARY_MODE_SONG
import com.ella.music.data.SettingsManager.Companion.LIVE_UPDATE_LYRIC_SECONDARY_MODE_PRONUNCIATION
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * System-surface lyric bridges that remain on the car build: Bluetooth (AVRCP) lyrics and
 * ColorOS lock-screen lyrics. External delivery stacks (Lyricon / SuperLyric / Lyric Getter /
 * status-bar ticker / live-update notification) were removed: they only pushed our lyrics out
 * to other apps and pulled in three third-party libraries.
 *
 * Extracted verbatim from [SettingsManager], which implements this interface via class
 * delegation so every call site keeps using settingsManager.<member> unchanged. All flow
 * properties MUST stay eagerly-initialised stored properties (never computed get() =):
 * Compose collectAsState keys on the flow instance, and a fresh instance per access would
 * restart collection on every recomposition.
 */
interface SystemLyricSettingsAccess {
    val mediaNotificationButtonIds: Flow<List<String>>
    val bluetoothLyricEnabled: Flow<Boolean>
    val bluetoothLyricTranslation: Flow<Boolean>
    val bluetoothLyricPronunciation: Flow<Boolean>
    suspend fun setBluetoothLyricEnabled(enabled: Boolean)
    suspend fun setBluetoothLyricTranslation(enabled: Boolean)
    suspend fun setBluetoothLyricPronunciation(enabled: Boolean)
}

internal class SystemLyricSettingsAccessImpl(private val context: Context) : SystemLyricSettingsAccess {

    // 车机版：通知按钮组合固定默认（播放模式、爱心），设置项已裁剪。
    override val mediaNotificationButtonIds: Flow<List<String>> =
        kotlinx.coroutines.flow.flowOf(SettingsManager.DEFAULT_MEDIA_NOTIFICATION_BUTTON_IDS)
    override val bluetoothLyricEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_BLUETOOTH_LYRIC_ENABLED] ?: false }
    override val bluetoothLyricTranslation: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_BLUETOOTH_LYRIC_TRANSLATION] ?: true }
    override val bluetoothLyricPronunciation: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_BLUETOOTH_LYRIC_PRONUNCIATION] ?: false }
    
    override suspend fun setBluetoothLyricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BLUETOOTH_LYRIC_ENABLED] = enabled }
    }

    override suspend fun setBluetoothLyricTranslation(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BLUETOOTH_LYRIC_TRANSLATION] = enabled }
    }

    override suspend fun setBluetoothLyricPronunciation(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BLUETOOTH_LYRIC_PRONUNCIATION] = enabled }
    }

}
