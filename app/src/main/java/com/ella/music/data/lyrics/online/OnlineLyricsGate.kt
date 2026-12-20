package com.ella.music.data.lyrics.online

/**
 * 「在线获取歌词」前置总开关。
 *
 * 所有需要联网才能获取歌词的能力（三大在线源、LRCLIB 公益库、手动搜索）
 * 都受本开关统一门控：
 *   - 关闭时，主链在「本地 + 本地混存」未命中后立即停止，返回“无歌词”，
 *     不发起任何网络请求；手动搜索也直接返回空结果。
 *   - 打开时，才进入联网获取，按源顺序依次尝试、命中即停。
 *
 * 宿主应将实现绑定到设置项（默认关闭，符合“只有打开才启用”语义）。
 */
fun interface OnlineLyricsGate {
    fun isOnlineLyricsEnabled(): Boolean
}
