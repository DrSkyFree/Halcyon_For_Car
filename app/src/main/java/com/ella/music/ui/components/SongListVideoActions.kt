package com.ella.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.ella.music.data.model.Song
import com.ella.music.data.model.SongTagInfo
import com.ella.music.ui.player.DynamicCoverSource

// 车机版裁剪（D-03/D-04）：MV 功能整体下线——歌曲列表不再探测本地 MV，
// 也不再显示本地 MV / 在线 MV 入口，这里只保留空壳以兼容既有调用点。
internal data class SongListVideoActions(
    val localSource: DynamicCoverSource? = null
)

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun rememberSongListVideoActions(
    song: Song,
    loadSongTagInfo: ((Song) -> SongTagInfo)?,
    enabled: Boolean
): SongListVideoActions {
    return remember(song.id) { SongListVideoActions() }
}
