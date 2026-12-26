package com.ella.music.data

import android.content.Context
import org.json.JSONObject

/**
 * 存在 DataStore 之外、但确实属于「用户配置」的可持久化状态。
 *
 * 0.2.63 盘点后发现：播放状态/队列、播放来源、分类续播、升级标记、车机熄屏门闩
 * 这些 SharedPreferences 之前完全不在备份里，恢复应用数据后「上次听到哪、接着播哪」会丢，
 * 因此并入同一套导出/恢复机制。缓存类（曲库快照、排序键、搜索快照）仍然不备份：
 * 它们由曲库重新派生，备份只会让包变大且带回过期数据。
 */
internal object AuxiliarySettingsBackup {
    private enum class Type { Boolean, Int, Long, Float, String }

    private data class Store(
        val key: String,
        val name: String,
        val types: Map<String, Type>,
        val dynamicType: Type? = null,
        val dynamicPattern: Regex? = null
    ) {
        fun type(key: String): Type? = types[key]
            ?: dynamicType?.takeIf { dynamicPattern?.matches(key) == true }
    }

    private val stores = listOf(
        Store("folder_display_settings_json", "folder_display", mapOf("size" to Type.Int, "width" to Type.Int)),
        Store("app_update_settings_json", "app_update", mapOf("prereleases" to Type.Boolean)),
        Store("playback_widget_settings_json", "playback_widget", mapOf("safe_layout" to Type.Boolean)),
        // 播放状态：队列快照 + 播放位置 + 随机/循环模式。
        Store(
            "playback_state_settings_json",
            "ella_playback_state",
            mapOf(
                "queue" to Type.String,
                "state" to Type.String,
                "app_shuffle_enabled" to Type.Boolean,
                "app_repeat_mode" to Type.Int
            )
        ),
        // 播放来源：队列来自哪个入口、来源曲目、当前所在页面。
        Store(
            "playback_source_settings_json",
            "ella_playback_source",
            mapOf(
                "queue_source" to Type.String,
                "song_sources" to Type.String,
                "active_screen" to Type.String
            )
        ),
        // 分类续播：album:<id> / playlist:<id> / folder:<path> / artist:<name> → 歌曲 JSON。
        Store(
            "category_resume_settings_json",
            "ella_category_resume",
            emptyMap(),
            dynamicType = Type.String,
            dynamicPattern = Regex("(album|playlist|folder|artist):.+")
        ),
        // 升级标记：恢复后不再重复弹「检测到从旧版本升级」提示。
        Store(
            "app_version_marker_settings_json",
            "app_version_marker",
            mapOf("last_run_version_name" to Type.String)
        ),
        // 车机熄屏门闩。
        Store(
            "car_screen_events_settings_json",
            "ella_car_screen_events",
            mapOf("screen_off_latched" to Type.Boolean)
        )
    )

    fun schema(): Map<String, SettingsBackupValueType> = stores.associate { it.key to SettingsBackupValueType.STRING }

    fun export(context: Context): JSONObject = JSONObject().apply {
        stores.forEach { store ->
            val values = JSONObject()
            context.applicationContext.getSharedPreferences(store.name, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                if (store.type(key)?.accepts(value) == true) values.put(key, value)
            }
            put(store.key, values.toString())
        }
    }

    fun restore(context: Context, payload: JSONObject) {
        stores.forEach { store ->
            val raw = payload.opt(store.key) as? String ?: return@forEach
            val values = runCatching { JSONObject(raw) }.getOrNull() ?: return@forEach
            val editor = context.applicationContext.getSharedPreferences(store.name, Context.MODE_PRIVATE).edit()
            var restored = false
            values.keys().forEach entry@ { key ->
                val type = store.type(key) ?: return@entry
                val value = values.opt(key)
                if (!type.accepts(value)) return@entry
                when (type) {
                    Type.Boolean -> editor.putBoolean(key, value as Boolean)
                    Type.Int -> editor.putInt(key, (value as Number).toInt())
                    Type.Long -> editor.putLong(key, (value as Number).toLong())
                    Type.Float -> editor.putFloat(key, (value as Number).toFloat())
                    Type.String -> editor.putString(key, value as String)
                }
                restored = true
            }
            if (restored) {
                editor.apply()
                if (store.name == "folder_display") com.ella.music.ui.folder.FolderDisplayStore.refresh(context)
            }
        }
    }

    private fun Type.accepts(value: Any?): Boolean = when (this) {
        Type.Boolean -> value is Boolean
        Type.Int -> SettingsBackupValueType.INT.accepts(value)
        Type.Long -> value is Number && runCatching {
            java.math.BigDecimal(value.toString()).longValueExact()
        }.isSuccess
        Type.Float -> value is Number && value.toFloat().isFinite()
        Type.String -> value is String
    }
}
