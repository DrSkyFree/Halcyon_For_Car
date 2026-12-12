package com.ella.music.core.audiofocus

/**
 * 音频焦点建议动作（音乐模式子集，共 6 种）。
 *
 * 上游的 7 种动作里 RESUME_LATER_5S 只服务听书模式（延迟恢复给助手退出唤醒留缓冲），
 * 随听书模式一起裁掉。
 */
enum class AudioAction {
    /** 压低音量到 30%，播放不中断。 */
    DUCK,

    /** 暂停，等待恢复事件自动恢复。 */
    PAUSE_TEMPORARY,

    /** 暂停，必须用户手动恢复。 */
    PAUSE_FOREVER,

    /** 恢复播放 + 还原音量。 */
    RESUME,

    /** 仅还原被压低的音量（不触发播放状态变化）。 */
    RESUME_VOLUME,

    /** 忽略此事件。 */
    NONE,
}
