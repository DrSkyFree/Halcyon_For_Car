package com.ella.music.data.lyrics.online

/** JVM / 测试用「在线获取歌词」开关；默认关闭，与产品语义一致。 */
class InMemoryOnlineLyricsGate(
    private var enabled: Boolean = false,
) : OnlineLyricsGate {
    override fun isOnlineLyricsEnabled(): Boolean = enabled
    fun setEnabled(value: Boolean) { enabled = value }
}
