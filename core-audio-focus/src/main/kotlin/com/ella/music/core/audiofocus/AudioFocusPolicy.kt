package com.ella.music.core.audiofocus

/**
 * 音乐模式事件 → 动作映射（上游 v1.4.62 行为矩阵，仅保留音乐模式一列）。
 *
 * | 事件 | 动作 | 说明 |
 * |------|------|------|
 * | Lost | PAUSE_FOREVER | 被其他播放器永久抢占，暂停且不自动恢复 |
 * | Interrupted | DUCK | 先压低音量 30%，由上层计时器决定是否升级为暂停 |
 * | Ducked | DUCK | 系统允许 duck，直接压低 |
 * | Gained | RESUME | 恢复播放 + 还原音量 |
 * | CallStarted | PAUSE_TEMPORARY | 来电立即暂停 |
 * | CallEnded | RESUME | 挂断恢复 |
 * | AssistantActive | DUCK | 助手 TTS 压低音量不中断播放 |
 * | AssistantIdle | RESUME_VOLUME | 助手静默还原音量 |
 * | NavigationActive | DUCK | 导航播报压低音量 30%，不中断 |
 * | NavigationIdle | RESUME_VOLUME | 导航播报结束还原音量 |
 *
 * 上游听书模式的差异化映射（Interrupted/Ducked 直接暂停、Assistant 事件暂停等）
 * 在本仓库不存在，故不再保留模式参数。
 */
fun resolveAudioAction(event: AudioFocusEvent): AudioAction = when (event) {
    AudioFocusEvent.Lost -> AudioAction.PAUSE_FOREVER
    AudioFocusEvent.Interrupted -> AudioAction.DUCK
    AudioFocusEvent.Ducked -> AudioAction.DUCK
    AudioFocusEvent.Gained -> AudioAction.RESUME
    AudioFocusEvent.CallStarted -> AudioAction.PAUSE_TEMPORARY
    AudioFocusEvent.CallEnded -> AudioAction.RESUME
    AudioFocusEvent.AssistantActive -> AudioAction.DUCK
    AudioFocusEvent.AssistantIdle -> AudioAction.RESUME_VOLUME
    AudioFocusEvent.NavigationActive -> AudioAction.DUCK
    AudioFocusEvent.NavigationIdle -> AudioAction.RESUME_VOLUME
}
