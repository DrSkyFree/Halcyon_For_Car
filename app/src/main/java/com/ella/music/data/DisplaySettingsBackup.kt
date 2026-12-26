package com.ella.music.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.JSONObject

/**
 * 车机显示设置的备份适配。
 *
 * 这些键与其它设置共用同一个 DataStore，但不在设置页的键位清单里，
 * 而且四条边距是 Float——旧的导出只处理 Boolean/Int/String，连导出都没有，
 * 于是「导出应用数据 → 换台机器恢复」会把车机显示配置丢掉。
 */
internal object DisplaySettingsBackup {
    private val deviceKey = stringPreferencesKey("display_device")
    private val marginTopKey = floatPreferencesKey("display_margin_top")
    private val marginBottomKey = floatPreferencesKey("display_margin_bottom")
    private val marginLeftKey = floatPreferencesKey("display_margin_left")
    private val marginRightKey = floatPreferencesKey("display_margin_right")
    private val fullscreenKey = booleanPreferencesKey("display_fullscreen")
    private val statusBarKey = booleanPreferencesKey("display_override_status_bar")
    private val navBarKey = booleanPreferencesKey("display_override_nav_bar")

    private data class Entry<T>(val key: Preferences.Key<T>, val type: SettingsBackupValueType)

    private val entries: List<Entry<*>> = listOf(
        Entry(deviceKey, SettingsBackupValueType.STRING),
        Entry(marginTopKey, SettingsBackupValueType.FLOAT),
        Entry(marginBottomKey, SettingsBackupValueType.FLOAT),
        Entry(marginLeftKey, SettingsBackupValueType.FLOAT),
        Entry(marginRightKey, SettingsBackupValueType.FLOAT),
        Entry(fullscreenKey, SettingsBackupValueType.BOOLEAN),
        Entry(statusBarKey, SettingsBackupValueType.BOOLEAN),
        Entry(navBarKey, SettingsBackupValueType.BOOLEAN)
    )

    fun schema(): Map<String, SettingsBackupValueType> =
        entries.associate { it.key.name to it.type }

    /** 把显示设置写回 DataStore；payload 里没有的键保持当前设备的值不动。 */
    suspend fun restore(context: Context, payload: JSONObject) {
        val present = entries.filter { payload.has(it.key.name) }
        if (present.isEmpty()) return
        context.dataStore.edit { prefs ->
            present.forEach { entry ->
                val raw = payload.opt(entry.key.name)
                if (raw == null || !entry.type.accepts(raw)) return@forEach
                when (entry.key) {
                    deviceKey -> prefs[deviceKey] = raw as String
                    marginTopKey -> prefs[marginTopKey] = (raw as Number).toFloat()
                    marginBottomKey -> prefs[marginBottomKey] = (raw as Number).toFloat()
                    marginLeftKey -> prefs[marginLeftKey] = (raw as Number).toFloat()
                    marginRightKey -> prefs[marginRightKey] = (raw as Number).toFloat()
                    fullscreenKey -> prefs[fullscreenKey] = raw as Boolean
                    statusBarKey -> prefs[statusBarKey] = raw as Boolean
                    navBarKey -> prefs[navBarKey] = raw as Boolean
                }
            }
        }
    }
}
