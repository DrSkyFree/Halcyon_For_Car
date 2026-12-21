package com.ella.music.ui.player

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf

/** 车机：播放页右侧内容形态，队列面板与歌词面板二选一。 */
internal enum class PlayerRightPane { Queue, Lyrics }

/**
 * 右侧形态的状态。播放页据此决定右侧渲染队列还是歌词；可视化层也据此把底部波形
 * 限制在左半区，避免盖住歌词内容。
 */
internal val LocalPlayerRightPane = compositionLocalOf<MutableState<PlayerRightPane>> {
    mutableStateOf(PlayerRightPane.Queue)
}
