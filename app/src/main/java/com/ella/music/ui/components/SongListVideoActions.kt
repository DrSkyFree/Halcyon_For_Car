package com.ella.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.Song
import com.ella.music.data.model.SongTagInfo
import com.ella.music.ui.player.DynamicCoverSource
import com.ella.music.ui.player.musicVideoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

// 车机版裁剪（D-03/D-04）：在线 MV（网易云 / JS 插件）下线，只保留本地 MV。
internal data class SongListVideoActions(
    val localSource: DynamicCoverSource? = null
)

/** MV folder and tag probing is intentionally tightly bounded across every song-list surface. */
private val SongListVideoActionLimiter = Semaphore(2)

@Composable
internal fun rememberSongListVideoActions(
    song: Song,
    loadSongTagInfo: ((Song) -> SongTagInfo)?,
    enabled: Boolean
): SongListVideoActions {
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val showLocal by settingsManager.showLocalMusicVideoInLists.collectAsState(initial = true)
    val dynamicFolders by settingsManager.dynamicCoverCustomFolders.collectAsState(initial = emptyList())
    val videoFolders by settingsManager.musicVideoCustomFolders.collectAsState(initial = emptyList())
    val actions by produceState(
        initialValue = SongListVideoActions(),
        song.id,
        song.path,
        song.onlineMvId,
        song.dateModified,
        song.fileSize,
        dynamicFolders,
        videoFolders,
        showLocal,
        loadSongTagInfo,
        enabled
    ) {
        if (!enabled || !showLocal) {
            value = SongListVideoActions()
            return@produceState
        }
        value = SongListVideoActionLimiter.withPermit {
            withContext(Dispatchers.IO) {
                val localSource = if (showLocal) {
                    song.musicVideoSource(
                        context = context,
                        customRootPaths = dynamicFolders,
                        musicVideoCustomFolders = videoFolders
                    )
                } else null
                SongListVideoActions(localSource)
            }
        }
    }
    return actions
}
