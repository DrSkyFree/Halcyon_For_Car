package com.ella.music.player

/**
 * 当前播放位置对应的通知卡片快照。
 *
 * 媒体通知用它渲染卡片文字，避免每行歌词都重建一次通知导致闪烁；
 * 外部歌词投递（状态栏 Ticker 等）下线后，这里只保留通知侧的使用。
 */
object PlaybackTickerState {
    data class Payload(
        val text: String,
        val translation: String?
    )

    @Volatile
    private var payload: Payload? = null
    private var refreshNotification: (() -> Unit)? = null

    @Synchronized
    fun setRefreshCallback(callback: (() -> Unit)?) {
        refreshNotification = callback
    }

    fun current(): Payload? = payload

    fun refresh() { refreshNotification?.invoke() }

    fun update(text: String?, translation: String?) {
        payload = text
            ?.takeIf { it.isNotBlank() }
            ?.let { Payload(it, translation?.takeIf { value -> value.isNotBlank() }) }
        refreshNotification?.invoke()
    }

    fun clear() {
        if (payload == null) return
        payload = null
        refreshNotification?.invoke()
    }
}