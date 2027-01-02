package com.ella.music.ui.player

import androidx.compose.runtime.*
import android.os.SystemClock

/**
 * 歌词帧时钟：给歌词与进度指示一个连续、跟手的位置。
 *
 * 车机只有 8 核且堆很小，这里有一处必须守住的约束：
 * **每帧不能去问播放器要真实位置**。
 *
 * 真实位置来自 MediaController（跨进程 Binder 调用），车机上一次 IPC 就够吃掉
 * 半个帧预算。实测车机播放页稳定在 28~39fps、每帧 25~40ms（刚过掉帧阈值），
 * 而 CPU 只有 54%、堆稳定 49MB —— 不是 CPU 不够、不是内存不够，
 * 是每帧多做了一次跨进程调用把帧时间顶了上去。
 *
 * 所以这里改成：**按固定间隔读一次真实位置，帧间用本地时钟插值**。
 * 位置在两次真实采样之间线性推算，误差不超过一个采样间隔（100ms），
 * 歌词扫光的观感完全一样，但 Binder 调用从每秒 60 次降到 10 次。
 */
@Composable
internal fun rememberLyricFramePosition(
    sampledMs: Long,
    playing: Boolean,
    active: Boolean = true,
    provider: (() -> Long?)? = LocalPlayerLyricPositionProvider.current,
    offsetMs: Long = 0L,
    /** 真实位置的采样间隔（毫秒）。越小越精确，跨进程调用也越多。 */
    liveSampleIntervalMs: Long = LIVE_SAMPLE_INTERVAL_MS
): State<Long> {
    val position = remember { mutableLongStateOf(sampledMs) }
    val latestSample by rememberUpdatedState(sampledMs)
    val latestProvider by rememberUpdatedState(provider)
    val latestOffset by rememberUpdatedState(offsetMs)
    SideEffect { if (!playing || !active) position.longValue = sampledMs.coerceAtLeast(0L) }
    LaunchedEffect(playing, active, liveSampleIntervalMs) {
        if (!playing || !active) return@LaunchedEffect
        var previousFrame = 0L
        // 上一次真实采样的时刻与位置：帧间插值用它们推算。
        var anchorWallMs = SystemClock.elapsedRealtime()
        var anchorPositionMs = sampledMs.coerceAtLeast(0L)
        var lastLiveSampleMs = 0L
        var lastEmitNs = 0L
        while (true) {
            val frame = withFrameNanos { it }
            // 30fps 上限：与歌词页同口径，避免逐 vsync 写状态驱动整行重绘。
            if (lastEmitNs != 0L && frame - lastEmitNs < 33_000_000L) continue
            lastEmitNs = frame
            val now = SystemClock.elapsedRealtime()
            // 到达采样间隔才问一次播放器；其余帧用本地时钟推算。
            if (now - lastLiveSampleMs >= liveSampleIntervalMs) {
                lastLiveSampleMs = now
                val live = latestProvider?.invoke()?.let { (it - latestOffset).coerceAtLeast(0L) }
                if (live != null) {
                    anchorWallMs = now
                    anchorPositionMs = live
                    position.longValue = lyricFramePositionMs(live, position.longValue, latestSample,
                        if (previousFrame == 0L) 0L else (frame - previousFrame) / 1_000_000L, playing)
                    previousFrame = frame
                    continue
                }
            }
            // 本地插值：真实位置 + 本地流逝的时间。
            //
            // 这里刻意传 null 而不是插值后的数值：lyricFramePositionMs 收到非空值时
            // 会把它当「权威实时位置」，再拿它和 250ms 节流的粗采样比距离，
            // 超过 1.5 秒就判定为「用户跳转」直接采纳 —— 插值位置和粗采样本来就可能
            // 差一秒以上，那样歌词会莫名其妙跳行。传 null 走本地平滑分支，
            // 位置按帧间隔稳步推进，与真实位置在下次采样时对齐。
            val interpolated = anchorPositionMs + (now - anchorWallMs)
            position.longValue = lyricFramePositionMs(
                livePositionMs = null,
                displayMs = if (playing) interpolated else position.longValue,
                sampledMs = interpolated,
                frameDeltaMs = if (previousFrame == 0L) 0L else (frame - previousFrame) / 1_000_000L,
                playing = playing
            )
            previousFrame = frame
        }
    }
    return position
}

/** 真实位置的采样间隔：100ms 足够歌词扫光，跨进程调用只有原来的六分之一。 */
internal const val LIVE_SAMPLE_INTERVAL_MS = 100L
