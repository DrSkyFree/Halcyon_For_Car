package com.ella.music.player

import androidx.media3.common.Player
import java.util.ArrayDeque

/**
 * 播放链路的排因信息。
 *
 * 以前日志里只有「切歌了」这种标题级记录，真出问题时（播不动、没声音、切歌卡住）
 * 看不到播放器当时处于什么状态。现在每次关键节点都留一行结构化快照：
 * 会话与曲目 ID、decoder、采样率与声道、音频会话 ID、播放位置与缓冲水位、
 * 播放状态、错误码、是否走 offload、以及当前生效的处理链。
 */
internal object PlaybackDiagnostics {
    private val lock = Any()

    @Volatile
    private var sessionCounter = 0

    @Volatile
    private var trackCounter = 0

    private val timeline = ArrayDeque<String>()

    /** 一次播放会话（APP 的一次播放生命周期）的编号。 */
    fun nextSession(): Int = synchronized(lock) {
        sessionCounter += 1
        trackCounter = 0
        sessionCounter
    }

    /** 会话内的曲目序号，便于把同一首歌的多条日志串起来。 */
    fun nextTrack(): Int = synchronized(lock) {
        trackCounter += 1
        trackCounter
    }

    fun currentSession(): Int = sessionCounter

    fun currentTrack(): Int = trackCounter

    /**
     * 结构化快照行（纯函数，便于单测）。字段顺序固定，方便 grep。
     */
    fun snapshotLine(
        event: String,
        sessionId: Int,
        trackId: Int,
        title: String,
        decoder: String?,
        sampleRate: Int,
        channelCount: Int,
        audioSessionId: Int,
        positionMs: Long,
        bufferedMs: Long,
        playbackState: String,
        error: String?,
        offload: Boolean,
        chain: String
    ): String = buildString {
        append("[s").append(sessionId).append("/t").append(trackId).append("] ")
        append(event)
        append(" | title=").append(title)
        append(" | decoder=").append(decoder ?: "?")
        append(" | fmt=").append(sampleRate).append("Hz/").append(channelCount).append("ch")
        append(" | audioSession=").append(audioSessionId)
        append(" | pos=").append(positionMs).append("ms")
        append(" | buffered=").append(bufferedMs).append("ms")
        append(" | gap=").append(bufferedMs - positionMs).append("ms")
        append(" | state=").append(playbackState)
        append(" | offload=").append(offload)
        append(" | chain=").append(chain)
        if (!error.isNullOrBlank()) append(" | error=").append(error)
    }

    /** 记录一条关键事件（时间线），只保留最近若干条。 */
    fun record(line: String) {
        synchronized(lock) {
            timeline.addLast(line)
            while (timeline.size > MAX_TIMELINE) timeline.removeFirst()
        }
    }

    /** 最近的关键事件时间线，按时间顺序。 */
    fun timelineText(): String = synchronized(lock) {
        timeline.joinToString("\n")
    }

    private const val MAX_TIMELINE = 200
}

/** 播放器的音频格式信息（取自当前选中的音轨）。 */
internal data class AudioFormatInfo(val mime: String?, val sampleRate: Int, val channelCount: Int)

internal fun Player.currentAudioFormatInfo(): AudioFormatInfo {
    val format = currentTracks.groups.asSequence()
        .filter { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
        .flatMap { group ->
            (0 until group.length).asSequence()
                .filter(group::isTrackSelected)
                .map(group::getTrackFormat)
        }
        .firstOrNull()
    return AudioFormatInfo(
        mime = format?.sampleMimeType ?: format?.containerMimeType,
        sampleRate = format?.sampleRate ?: 0,
        channelCount = format?.channelCount ?: 0
    )
}

/** 播放状态的可读名字。 */
internal fun playbackStateName(state: Int): String = when (state) {
    androidx.media3.common.Player.STATE_IDLE -> "IDLE"
    androidx.media3.common.Player.STATE_BUFFERING -> "BUFFERING"
    androidx.media3.common.Player.STATE_READY -> "READY"
    androidx.media3.common.Player.STATE_ENDED -> "ENDED"
    else -> "UNKNOWN($state)"
}

/**
 * 音频播放流是否正常的判据（纯函数，便于单测）。
 *
 * 欠载（缓冲水位低于 200ms 或为负）意味着输出端已经在「断粮」，声音会卡。
 */
internal object AudioPipelineHealth {
    const val MIN_BUFFER_GAP_MS = 200L

    fun isUnderrun(
        isPlaying: Boolean,
        playbackState: String,
        bufferedGapMs: Long
    ): Boolean = isPlaying && playbackState == "READY" && bufferedGapMs < MIN_BUFFER_GAP_MS

    /** 缓冲水位健康度描述，便于日志里一眼看出流是否顺畅。 */
    fun describe(bufferedGapMs: Long): String = when {
        bufferedGapMs < 0L -> "underrun"
        bufferedGapMs < MIN_BUFFER_GAP_MS -> "low"
        bufferedGapMs < 1500L -> "ok"
        else -> "healthy"
    }
}
