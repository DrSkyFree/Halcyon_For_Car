package com.ella.music.core.audiofocus

/**
 * 音频焦点事件（音乐模式子集，共 10 种）。
 *
 * 移植自 Car-Music 的 `core-audio-focus`（上游 v1.4.62），只保留音乐模式
 * （AudioAttributes.CONTENT_TYPE_MUSIC）真正有消费方的 10 种事件。
 *
 * 上游的 14 种事件里，下列 4 种在音乐模式一律映射为 NONE，且没有任何消费方，
 * 属于纯残留，随听书模式一起裁掉：
 * - MusicActive / MusicInactive（MediaSession 轮询通道）
 * - MicActive / MicIdle（麦克风占用探测通道）
 *
 * 保留的通道：
 * 1. Android AudioFocus 回调：Lost / Interrupted / Ducked / Gained
 * 2. PhoneStateListener：CallStarted / CallEnded
 * 3. AudioManager 活跃播放流 usage 探测：AssistantActive / AssistantIdle /
 *    NavigationActive / NavigationIdle
 */
sealed interface AudioFocusEvent {

    /** 其他播放器永久抢占焦点：暂停且不自动恢复。 */
    data object Lost : AudioFocusEvent

    /** 焦点被临时抢占（来电、短提示音）：先压低音量，超时未恢复再升级为暂停。 */
    data object Interrupted : AudioFocusEvent

    /** 系统允许 duck（导航播报、提示音）：只压低音量，播放不中断。 */
    data object Ducked : AudioFocusEvent

    /** 焦点恢复。 */
    data object Gained : AudioFocusEvent

    /** 来电开始（响铃/接听）：立即暂停。 */
    data object CallStarted : AudioFocusEvent

    /** 来电结束（挂断/未接）：恢复播放。 */
    data object CallEnded : AudioFocusEvent

    /** 语音助手 TTS 播放流活跃：压低音量，播放不中断。 */
    data object AssistantActive : AudioFocusEvent

    /** 语音助手 TTS 静默（连续 10 秒防抖）：还原音量。 */
    data object AssistantIdle : AudioFocusEvent

    /** 导航播报流活跃：压低音量 30%，播放不中断。 */
    data object NavigationActive : AudioFocusEvent

    /** 导航播报静默（连续 3 秒防抖）：还原音量。 */
    data object NavigationIdle : AudioFocusEvent
}
