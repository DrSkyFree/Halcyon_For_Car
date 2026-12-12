package com.ella.music.core.audiofocus

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 音乐模式行为矩阵单测（上游 v1.4.62 音乐模式一列）。
 */
class AudioFocusPolicyTest {

    @Test
    fun lostPausesForever() {
        assertEquals(AudioAction.PAUSE_FOREVER, resolveAudioAction(AudioFocusEvent.Lost))
    }

    @Test
    fun interruptedDucksFirst() {
        // v1.4.62 起 Interrupted 不再直接暂停，先 duck，由上层计时器分流。
        assertEquals(AudioAction.DUCK, resolveAudioAction(AudioFocusEvent.Interrupted))
    }

    @Test
    fun duckedDucks() {
        assertEquals(AudioAction.DUCK, resolveAudioAction(AudioFocusEvent.Ducked))
    }

    @Test
    fun gainedResumes() {
        assertEquals(AudioAction.RESUME, resolveAudioAction(AudioFocusEvent.Gained))
    }

    @Test
    fun callStartedPausesTemporarily() {
        assertEquals(AudioAction.PAUSE_TEMPORARY, resolveAudioAction(AudioFocusEvent.CallStarted))
    }

    @Test
    fun callEndedResumes() {
        assertEquals(AudioAction.RESUME, resolveAudioAction(AudioFocusEvent.CallEnded))
    }

    @Test
    fun assistantActiveDucksAndIdleRestoresVolume() {
        assertEquals(AudioAction.DUCK, resolveAudioAction(AudioFocusEvent.AssistantActive))
        assertEquals(AudioAction.RESUME_VOLUME, resolveAudioAction(AudioFocusEvent.AssistantIdle))
    }

    @Test
    fun navigationActiveDucksAndIdleRestoresVolume() {
        assertEquals(AudioAction.DUCK, resolveAudioAction(AudioFocusEvent.NavigationActive))
        assertEquals(AudioAction.RESUME_VOLUME, resolveAudioAction(AudioFocusEvent.NavigationIdle))
    }

    @Test
    fun everyMusicModeEventIsMapped() {
        // 音乐模式下不存在 NONE：被裁掉的听书专属事件不在这个集合里。
        val expected = mapOf<AudioFocusEvent, AudioAction>(
            AudioFocusEvent.Lost to AudioAction.PAUSE_FOREVER,
            AudioFocusEvent.Interrupted to AudioAction.DUCK,
            AudioFocusEvent.Ducked to AudioAction.DUCK,
            AudioFocusEvent.Gained to AudioAction.RESUME,
            AudioFocusEvent.CallStarted to AudioAction.PAUSE_TEMPORARY,
            AudioFocusEvent.CallEnded to AudioAction.RESUME,
            AudioFocusEvent.AssistantActive to AudioAction.DUCK,
            AudioFocusEvent.AssistantIdle to AudioAction.RESUME_VOLUME,
            AudioFocusEvent.NavigationActive to AudioAction.DUCK,
            AudioFocusEvent.NavigationIdle to AudioAction.RESUME_VOLUME,
        )
        val actual = expected.keys.associateWith { resolveAudioAction(it) }
        assertEquals(expected, actual)
    }

    @Test
    fun actionSetHasNoListenOnlyEntry() {
        // RESUME_LATER_5S 只服务听书模式，随听书模式一起裁掉。
        assertEquals(
            setOf(
                AudioAction.DUCK,
                AudioAction.PAUSE_TEMPORARY,
                AudioAction.PAUSE_FOREVER,
                AudioAction.RESUME,
                AudioAction.RESUME_VOLUME,
                AudioAction.NONE,
            ),
            AudioAction.entries.toSet(),
        )
    }
}
