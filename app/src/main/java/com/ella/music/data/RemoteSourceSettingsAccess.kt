package com.ella.music.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.ella.music.data.SettingsManager.Companion.AI_API_PROTOCOL_ANTHROPIC
import com.ella.music.data.SettingsManager.Companion.AI_API_PROTOCOL_COMPATIBLE
import com.ella.music.data.SettingsManager.Companion.DEFAULT_OPENAI_BASE_URL
import com.ella.music.data.SettingsManager.Companion.DEFAULT_OPENAI_MODEL
import com.ella.music.data.SettingsManager.Companion.KEY_LIBRARY_SOURCE
import com.ella.music.data.SettingsManager.Companion.LIBRARY_SOURCE_LOCAL
import com.ella.music.data.SettingsManager.Companion.normalizeLibrarySource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 车机版裁剪说明（D-01/D-02/D-03/D-04）：
 * 远程曲库（Navidrome / OpenSubsonic / Emby / SMB / FTP / SFTP）、
 * 在线账号（网易云 / MusicFree / Lx / Spotify）、JS 插件（脚本搜索源、Lyrico 取词插件）
 * 以及 MCP / Web 音乐服务开关全部移除，车机版只保留本地曲库。
 *

 */
interface RemoteSourceSettingsAccess {
    val librarySource: Flow<String>
}

internal class RemoteSourceSettingsAccessImpl(private val context: Context) : RemoteSourceSettingsAccess {

    override val librarySource: Flow<String> = context.dataStore.data.map {
        // 旧备份可能带着已下线的来源值（netease / navidrome / ...），读取时一律归一为本地，
        // 否则那些已裁剪的分支会被历史数据重新激活。
        normalizeLibrarySource(it[KEY_LIBRARY_SOURCE] ?: LIBRARY_SOURCE_LOCAL)
    }
}
