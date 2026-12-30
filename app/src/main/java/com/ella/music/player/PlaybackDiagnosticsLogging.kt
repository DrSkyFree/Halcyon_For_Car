package com.ella.music.player

import android.content.Context
import androidx.media3.common.Player
import com.ella.music.data.AppLogStore

/**
 * 写一条播放链路快照：出了播不动/没声音/切歌卡住的问题时，靠它判断播放器当时处于什么状态。
 */
internal fun logPlaybackSnapshot(
    context: Context,
    player: Player,
    event: String,
    title: String = "",
    error: String? = null
) {
    val format = player.currentAudioFormatInfo()
    val line = PlaybackDiagnostics.snapshotLine(
        event = event,
        sessionId = PlaybackDiagnostics.currentSession(),
        trackId = PlaybackDiagnostics.currentTrack(),
        title = title.ifBlank { player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty() },
        decoder = format.mime,
        sampleRate = format.sampleRate,
        channelCount = format.channelCount,
        audioSessionId = player.audioSessionId,
        positionMs = player.currentPosition,
        bufferedMs = player.bufferedPosition,
        playbackState = playbackStateName(player.playbackState),
        error = error,
        offload = false,
        chain = PlaybackAudioOutputState.info.value.outputBackend
    )
    AppLogStore.info(context, "Playback", line)
    PlaybackDiagnostics.record(line)
}

/**
 * 音频播放流健康检查：播放中缓冲水位过低说明输出端已经断粮，声音会卡。
 * 连续两次异常才记 WARNING，避免瞬时抖动刷屏。
 */
internal object AudioHealthWatch {
    private var lowCount = 0

    fun check(context: Context, player: Player) {
        if (!player.isPlaying) {
            lowCount = 0
            return
        }
        val gap = player.bufferedPosition - player.currentPosition
        val state = playbackStateName(player.playbackState)
        val underrun = AudioPipelineHealth.isUnderrun(player.isPlaying, state, gap)
        // 水位无论高低都留一个样本：只有「低到报警」才记录的话，
        // 导出包里看不到水位分布，也就无法判断抖动是偶发还是持续。
        AudioDiagnostics.noteBufferGap(gap, underrun)
        if (!underrun) {
            lowCount = 0
            return
        }
        lowCount += 1
        if (lowCount < 2) return
        val line = "audio-underrun gap=" + gap + "ms state=" + state +
            " health=" + AudioPipelineHealth.describe(gap)
        AppLogStore.warn(context, "Playback", line)
        PlaybackDiagnostics.record(line)
    }
}
