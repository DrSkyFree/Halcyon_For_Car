package com.ella.music.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.ella.music.data.SettingsManager.Companion.AI_API_PROTOCOL_ANTHROPIC
import com.ella.music.data.SettingsManager.Companion.AI_API_PROTOCOL_COMPATIBLE
import com.ella.music.data.SettingsManager.Companion.DEFAULT_OPENAI_BASE_URL
import com.ella.music.data.SettingsManager.Companion.DEFAULT_OPENAI_MODEL
import com.ella.music.data.SettingsManager.Companion.KEY_AI_API_PROTOCOL
import com.ella.music.data.SettingsManager.Companion.KEY_LIBRARY_SOURCE
import com.ella.music.data.SettingsManager.Companion.KEY_MCP_SERVER_ENABLED
import com.ella.music.data.SettingsManager.Companion.KEY_OPENAI_API_KEY
import com.ella.music.data.SettingsManager.Companion.KEY_OPENAI_BASE_URL
import com.ella.music.data.SettingsManager.Companion.KEY_OPENAI_MODEL
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_AUTO_BACKUP_ENABLED
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_AUTO_BACKUP_INTERVAL_HOURS
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_AUTO_BACKUP_LAST_AT
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_PASSWORD
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_PATH
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_URL
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_BACKUP_USERNAME
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_CUSTOM_HEADERS
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_LAST_URL
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_PASSWORD
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_RESTORE_DEFAULT_TYPES
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_RESTORE_LAST_SEEN_AT
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_UPLOAD_TYPES
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_URL
import com.ella.music.data.SettingsManager.Companion.KEY_WEBDAV_USERNAME
import com.ella.music.data.SettingsManager.Companion.KEY_WEB_MUSIC_SERVER_ENABLED
import com.ella.music.data.SettingsManager.Companion.LIBRARY_SOURCE_LOCAL
import com.ella.music.data.SettingsManager.Companion.normalizeLibrarySource
import com.ella.music.data.webdav.WebDavHeader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/**
 * 车机版裁剪说明（D-02/D-03/D-04）：
 * 远程曲库（Navidrome / OpenSubsonic / Emby / WebDAV 曲库 / SMB / FTP / SFTP）、
 * 在线账号（网易云 / MusicFree / Lx）与 JS 插件（脚本搜索源、Lyrico 取词插件）
 * 相关的设置项已全部移除，车机版只保留本地曲库。
 *
 * 这里仅保留三类仍然需要的能力：
 * 1. librarySource：本地曲库来源选择（车机版只剩 local，但历史备份里仍会带该键）；
 * 2. WebDAV：仅用于「设置 → 备份与恢复」的 WebDAV 备份/还原，不再作为音乐曲库来源；
 * 3. MCP / Web 音乐服务开关与 AI（OpenAI 兼容）配置：属于其它阶段任务，本阶段不碰。
 */
interface RemoteSourceSettingsAccess {
    val mcpServerEnabled: Flow<Boolean>
    val webMusicServerEnabled: Flow<Boolean>
    val webDavUrl: Flow<String>
    val webDavUsername: Flow<String>
    val webDavPassword: Flow<String>
    val webDavCustomHeaders: Flow<List<WebDavHeader>>
    val webDavLastUrl: Flow<String>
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
    val openAiApiKey: Flow<String>
    val openAiBaseUrl: Flow<String>
    val openAiModel: Flow<String>
    val aiApiProtocol: Flow<Int>
    suspend fun setMcpServerEnabled(enabled: Boolean)
    suspend fun setWebMusicServerEnabled(enabled: Boolean)
    suspend fun setLibrarySource(source: String)
    suspend fun setWebDavConfig(url: String, username: String, password: String, customHeaders: List<WebDavHeader> = emptyList())
    suspend fun setWebDavLastUrl(url: String)
    suspend fun clearWebDavConfig()
    suspend fun setWebDavBackupUrl(url: String)
    suspend fun setWebDavBackupPath(path: String)
    suspend fun setWebDavBackupCredentials(username: String, password: String)
    suspend fun setWebDavAutoBackupEnabled(enabled: Boolean)
    suspend fun setWebDavAutoBackupIntervalHours(hours: Int)
    suspend fun setWebDavAutoBackupLastAt(timestamp: Long)
    suspend fun setWebDavRestoreDefaultTypes(types: String)
    suspend fun setWebDavUploadTypes(types: String)
    suspend fun setWebDavRestoreLastSeenAt(timestamp: Long)
    suspend fun setOpenAiApiKey(apiKey: String)
    suspend fun setOpenAiBaseUrl(baseUrl: String)
    suspend fun setOpenAiModel(model: String)
    suspend fun setAiApiProtocol(protocol: Int)
}

internal class RemoteSourceSettingsAccessImpl(private val context: Context) : RemoteSourceSettingsAccess {
    override val mcpServerEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_MCP_SERVER_ENABLED] ?: false }
    override val webMusicServerEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_WEB_MUSIC_SERVER_ENABLED] ?: false }

    override val webDavUrl: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_URL] ?: "" }
    override val webDavUsername: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_USERNAME] ?: "" }
    override val webDavPassword: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_PASSWORD] ?: "" }
    override val webDavCustomHeaders: Flow<List<WebDavHeader>> = context.dataStore.data.map {
        it[KEY_WEBDAV_CUSTOM_HEADERS].orEmpty().toWebDavCustomHeaders()
    }
    override val webDavLastUrl: Flow<String> = context.dataStore.data.map { it[KEY_WEBDAV_LAST_URL] ?: "" }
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
    override val openAiApiKey: Flow<String> = context.dataStore.data.map { it[KEY_OPENAI_API_KEY] ?: "" }
    override val openAiBaseUrl: Flow<String> =
        context.dataStore.data.map { it[KEY_OPENAI_BASE_URL] ?: DEFAULT_OPENAI_BASE_URL }
    override val openAiModel: Flow<String> =
        context.dataStore.data.map { it[KEY_OPENAI_MODEL] ?: DEFAULT_OPENAI_MODEL }
    override val aiApiProtocol: Flow<Int> =
        context.dataStore.data.map {
            (it[KEY_AI_API_PROTOCOL] ?: AI_API_PROTOCOL_COMPATIBLE)
                .coerceIn(AI_API_PROTOCOL_COMPATIBLE, AI_API_PROTOCOL_ANTHROPIC)
        }

    override suspend fun setMcpServerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_MCP_SERVER_ENABLED] = enabled }
    }

    override suspend fun setWebMusicServerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_WEB_MUSIC_SERVER_ENABLED] = enabled }
    }

    override suspend fun setLibrarySource(source: String) {
        val normalized = normalizeLibrarySource(source)
        context.dataStore.edit { it[KEY_LIBRARY_SOURCE] = normalized }
    }

    override suspend fun setWebDavConfig(
        url: String,
        username: String,
        password: String,
        customHeaders: List<WebDavHeader>
    ) {
        context.dataStore.edit {
            it[KEY_WEBDAV_URL] = url.trim()
            it[KEY_WEBDAV_USERNAME] = username
            it[KEY_WEBDAV_PASSWORD] = password
            it[KEY_WEBDAV_CUSTOM_HEADERS] = customHeaders.toWebDavCustomHeadersJson()
            it[KEY_WEBDAV_LAST_URL] = url.trim()
        }
    }

    override suspend fun setWebDavLastUrl(url: String) {
        context.dataStore.edit {
            if (url.isBlank()) it.remove(KEY_WEBDAV_LAST_URL) else it[KEY_WEBDAV_LAST_URL] = url.trim()
        }
    }

    override suspend fun clearWebDavConfig() {
        context.dataStore.edit {
            it.remove(KEY_WEBDAV_URL)
            it.remove(KEY_WEBDAV_USERNAME)
            it.remove(KEY_WEBDAV_PASSWORD)
            it.remove(KEY_WEBDAV_CUSTOM_HEADERS)
            it.remove(KEY_WEBDAV_LAST_URL)
        }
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

    override suspend fun setOpenAiApiKey(apiKey: String) {
        context.dataStore.edit {
            val trimmed = apiKey.trim()
            if (trimmed.isBlank()) it.remove(KEY_OPENAI_API_KEY) else it[KEY_OPENAI_API_KEY] = trimmed
        }
    }

    override suspend fun setOpenAiBaseUrl(baseUrl: String) {
        context.dataStore.edit {
            it[KEY_OPENAI_BASE_URL] = baseUrl.trim().ifBlank { DEFAULT_OPENAI_BASE_URL }
        }
    }

    override suspend fun setOpenAiModel(model: String) {
        context.dataStore.edit {
            it[KEY_OPENAI_MODEL] = model.trim().ifBlank { DEFAULT_OPENAI_MODEL }
        }
    }

    override suspend fun setAiApiProtocol(protocol: Int) {
        context.dataStore.edit {
            it[KEY_AI_API_PROTOCOL] = protocol.coerceIn(
                AI_API_PROTOCOL_COMPATIBLE,
                AI_API_PROTOCOL_ANTHROPIC
            )
        }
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
