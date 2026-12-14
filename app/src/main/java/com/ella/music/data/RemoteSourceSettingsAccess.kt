package com.ella.music.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.ella.music.data.SettingsManager.Companion.AI_API_PROTOCOL_ANTHROPIC
import com.ella.music.data.SettingsManager.Companion.AI_API_PROTOCOL_COMPATIBLE
import com.ella.music.data.SettingsManager.Companion.DEFAULT_OPENAI_BASE_URL
import com.ella.music.data.SettingsManager.Companion.DEFAULT_OPENAI_MODEL
import com.ella.music.data.SettingsManager.Companion.KEY_LIBRARY_SOURCE
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_AUTO_BACKUP_ENABLED
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_AUTO_BACKUP_INTERVAL_HOURS
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_AUTO_BACKUP_LAST_AT
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_PASSWORD
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_PATH
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_URL
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_USERNAME
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_RESTORE_DEFAULT_TYPES
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_RESTORE_LAST_SEEN_AT
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_UPLOAD_TYPES
import com.ella.music.data.SettingsManager.Companion.LIBRARY_SOURCE_LOCAL
import com.ella.music.data.SettingsManager.Companion.normalizeLibrarySource
import com.ella.music.data.webdav.WebDavHeader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/**
 * 车机版裁剪说明（D-01/D-02/D-03/D-04）：
 * 远程曲库（Navidrome / OpenSubsonic / Emby / WebDAV 曲库 / SMB / FTP / SFTP）、
 * 在线账号（网易云 / MusicFree / Lx / Spotify）、JS 插件（脚本搜索源、Lyrico 取词插件）
 * 以及 MCP / Web 音乐服务开关全部移除，车机版只保留本地曲库。
 *
 * 这里仅保留两类仍然需要的能力：
 * 1. librarySource：本地曲库来源选择（车机版只剩 local，但历史备份里仍会带该键）；
 * 2. WebDAV：仅用于「设置 → 备份与恢复」的 WebDAV 备份/还原，不再作为音乐曲库来源。
 */
interface RemoteSourceSettingsAccess {
    val webDavBackupUrl: Flow<String>
    val webDavBackupPath: Flow<String>
    val webDavBackupUsername: Flow<String>
    val webDavBackupPassword: Flow<String>
    val webDavAutoBackupEnabled: Flow<Boolean>
    val webDavAutoBackupIntervalHours: Flow<Int>
    val webDavAutoBackupLastAt: Flow<Long>
    val webDavRestoreDefaultTypes: Flow<String>
    val webDavUploadTypes: Flow<String>
    val webDavRestoreLastSeenAt: Flow<Long>
    val librarySource: Flow<String>
    suspend fun setLibrarySource(source: String)
    suspend fun setWebDavBackupUrl(url: String)
    suspend fun setWebDavBackupPath(path: String)
    suspend fun setWebDavBackupCredentials(username: String, password: String)
    suspend fun setWebDavAutoBackupEnabled(enabled: Boolean)
    suspend fun setWebDavAutoBackupIntervalHours(hours: Int)
    suspend fun setWebDavAutoBackupLastAt(timestamp: Long)
    suspend fun setWebDavRestoreDefaultTypes(types: String)
    suspend fun setWebDavUploadTypes(types: String)
    suspend fun setWebDavRestoreLastSeenAt(timestamp: Long)
}

internal class RemoteSourceSettingsAccessImpl(private val context: Context) : RemoteSourceSettingsAccess {

    override val webDavBackupUrl: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_BACKUP_URL] ?: "" }
    override val webDavBackupPath: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_BACKUP_PATH] ?: "" }
    override val webDavBackupUsername: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_BACKUP_USERNAME] ?: "" }
    override val webDavBackupPassword: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_BACKUP_PASSWORD] ?: "" }
    override val webDavAutoBackupEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_WEBDAV_AUTO_BACKUP_ENABLED] ?: false }
    override val webDavAutoBackupIntervalHours: Flow<Int> = context.dataStore.data.map {
        (it[KEY_WEBDAV_AUTO_BACKUP_INTERVAL_HOURS] ?: 24).coerceIn(1, 168)
    }
    override val webDavAutoBackupLastAt: Flow<Long> = context.dataStore.data.map {
        it[KEY_WEBDAV_AUTO_BACKUP_LAST_AT]?.toLongOrNull() ?: 0L
    }
    override val webDavRestoreDefaultTypes: Flow<String> = context.dataStore.data.map {
        it[KEY_WEBDAV_RESTORE_DEFAULT_TYPES].orEmpty()
    }
    override val webDavUploadTypes: Flow<String> = context.dataStore.data.map {
        it[KEY_WEBDAV_UPLOAD_TYPES].orEmpty()
    }
    override val webDavRestoreLastSeenAt: Flow<Long> = context.dataStore.data.map {
        it[KEY_WEBDAV_RESTORE_LAST_SEEN_AT]?.toLongOrNull() ?: 0L
    }
    override val librarySource: Flow<String> = context.dataStore.data.map {
        it[KEY_LIBRARY_SOURCE] ?: LIBRARY_SOURCE_LOCAL
    }

    override suspend fun setLibrarySource(source: String) {
        val normalized = normalizeLibrarySource(source)
        context.dataStore.edit { it[KEY_LIBRARY_SOURCE] = normalized }
    }

    override suspend fun setWebDavBackupUrl(url: String) {
        context.dataStore.edit {
            if (url.isBlank()) it.remove(KEY_WEBDAV_BACKUP_URL) else it[KEY_WEBDAV_BACKUP_URL] = url.trim()
        }
    }

    override suspend fun setWebDavBackupPath(path: String) {
        context.dataStore.edit {
            if (path.isBlank()) it.remove(KEY_WEBDAV_BACKUP_PATH) else it[KEY_WEBDAV_BACKUP_PATH] = path.trim()
        }
    }

    override suspend fun setWebDavBackupCredentials(username: String, password: String) {
        context.dataStore.edit {
            if (username.isBlank()) it.remove(KEY_WEBDAV_BACKUP_USERNAME) else it[KEY_WEBDAV_BACKUP_USERNAME] = username
            if (password.isBlank()) it.remove(KEY_WEBDAV_BACKUP_PASSWORD) else it[KEY_WEBDAV_BACKUP_PASSWORD] = password
        }
    }

    override suspend fun setWebDavAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_WEBDAV_AUTO_BACKUP_ENABLED] = enabled }
    }

    override suspend fun setWebDavAutoBackupIntervalHours(hours: Int) {
        context.dataStore.edit { it[KEY_WEBDAV_AUTO_BACKUP_INTERVAL_HOURS] = hours.coerceIn(1, 168) }
    }

    override suspend fun setWebDavAutoBackupLastAt(timestamp: Long) {
        context.dataStore.edit { it[KEY_WEBDAV_AUTO_BACKUP_LAST_AT] = timestamp.coerceAtLeast(0L).toString() }
    }

    override suspend fun setWebDavRestoreDefaultTypes(types: String) {
        context.dataStore.edit { prefs ->
            if (types.isBlank()) prefs.remove(KEY_WEBDAV_RESTORE_DEFAULT_TYPES)
            else prefs[KEY_WEBDAV_RESTORE_DEFAULT_TYPES] = types
        }
    }

    override suspend fun setWebDavUploadTypes(types: String) {
        context.dataStore.edit { prefs ->
            if (types.isBlank()) prefs.remove(KEY_WEBDAV_UPLOAD_TYPES)
            else prefs[KEY_WEBDAV_UPLOAD_TYPES] = types
        }
    }

    override suspend fun setWebDavRestoreLastSeenAt(timestamp: Long) {
        context.dataStore.edit { it[KEY_WEBDAV_RESTORE_LAST_SEEN_AT] = timestamp.coerceAtLeast(0L).toString() }
    }

}

internal fun String.toWebDavCustomHeaders(): List<WebDavHeader> {
    val raw = trim()
    if (raw.isEmpty()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                add(WebDavHeader(name = name, value = obj.optString("value")))
            }
        }
    }.getOrDefault(emptyList())
}

internal fun List<WebDavHeader>.toWebDavCustomHeadersJson(): String {
    val array = JSONArray()
    forEach { header ->
        val name = header.name.trim()
        if (name.isBlank()) return@forEach
        array.put(
            JSONObject()
                .put("name", name)
                .put("value", header.value)
        )
    }
    return array.toString()
}
