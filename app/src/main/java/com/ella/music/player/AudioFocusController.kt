package com.ella.music.player

import android.content.Context
import androidx.media3.common.Player
import com.ella.music.core.audiofocus.AudioAction
import com.ella.music.core.audiofocus.AudioFocusEvent
import com.ella.music.core.audiofocus.MusicAudioFocusManager
import com.ella.music.core.audiofocus.resolveAudioAction
import com.ella.music.data.AppLogStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 音乐播放的音频焦点协调器。
 *
 * 焦点申请与事件产生由 [MusicAudioFocusManager] 负责；本类负责把事件翻译成播放器动作：
 *
 * - `DUCK`：压低输出音量到 30%（导航播报、语音助手播报时音乐不中断）
 * - `PAUSE_TEMPORARY`：临时暂停（来电），焦点回来后自动续播
 * - `PAUSE_FOREVER`：永久暂停（焦点被其他应用长期抢占），不自动恢复
 * - `RESUME`：恢复播放并还原音量
 * - `RESUME_VOLUME`：只还原音量（助手/导航播报结束）
 *
 * Media3 自带的焦点处理必须关闭（`setAudioAttributes(attrs, false)`），
 * 否则两个焦点客户端会互相抢占，车机上表现为播放被随机打断。
 */
internal class AudioFocusController(
    context: Context,
    private val scope: CoroutineScope,
    private val playerProvider: () -> Player?,
    private val volumeSink: (Float) -> Unit,
) {

    companion object {
        private const val TAG = "AudioFocusController"

        /** duck 时的输出音量比例（上游 v1.4.62 取值）。 */
        private const val DUCK_VOLUME = 0.3f

        /** Interrupted 之后仍拿不回焦点时升级为暂停的等待时间。 */
        private const val INTERRUPT_ESCALATION_MS = 3_000L
    }

    /**
     * 触发 duck 的来源。
     *
     * 同一个时间可能有多个来源同时压低音量（导航播报 + 助手播报），
     * 必须逐一配对释放，否则先结束的那一路会把音量提前还原。
     */
    private enum class DuckSource {
        /** 系统焦点事件（CAN_DUCK / 临时抢占）。 */
        SYSTEM,

        /** 语音助手 TTS 播放流。 */
        ASSISTANT,

        /** 导航播报播放流。 */
        NAVIGATION,
    }

    private val appContext = context.applicationContext
    private val manager = MusicAudioFocusManager(appContext, scope)

    private val duckSources = mutableSetOf<DuckSource>()

    private var eventJob: Job? = null
    private var interruptJob: Job? = null

    /** 用户是否开启了「关闭音频焦点」。 */
    private var enabled = true

    /** 播放器是否希望持有焦点（正在播放）。 */
    private var wantsFocus = false

    /** 是否已经向系统申请过焦点。 */
    private var focusRequested = false

    /** 临时抢占之后是否已经拿回焦点。 */
    private var focusRegained = false

    /** 当前是否处于"因焦点而暂停"的状态。 */
    private var pausedByFocus = false

    /** 因焦点暂停后，是否允许焦点回来时自动续播。 */
    private var resumeOnFocusGain = false

    /** 开始订阅事件流。 */
    fun start() {
        if (eventJob != null) return
        eventJob = scope.launch {
            manager.events.collect { event -> handleEvent(event) }
        }
    }

    /**
     * 开关「关闭音频焦点」。
     *
     * 关闭时不申请焦点、不消费任何焦点事件，并还原已经压低的音量。
     */
    fun setEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
        if (!enabled) {
            manager.abandonFocus()
            focusRequested = false
            resetInterruptionState()
            AppLogStore.info(appContext, TAG, "Audio focus handling disabled")
            return
        }
        AppLogStore.info(appContext, TAG, "Audio focus handling enabled")
        // 重新开启时按当前播放状态把焦点补回来。
        requestFocus()
    }

    /**
     * 播放状态变化时调用。
     *
     * 播放中才申请焦点，停止播放立即释放，避免常驻占用焦点影响其他应用。
     */
    fun onPlaybackActive(active: Boolean) {
        wantsFocus = active
        if (active) {
            requestFocus()
        } else {
            abandonFocus()
        }
    }

    /**
     * 交叉淡入把播放权交给新解码器后调用。
     *
     * 新解码器的音量是从旧解码器拷贝的，duck 状态下必须重新下发一次当前音量，
     * 否则 duck 会在这次交接之后失效。
     */
    fun onActivePlayerChanged() {
        applyDuckVolume()
    }

    /** 释放焦点与事件订阅。 */
    fun release() {
        eventJob?.cancel()
        eventJob = null
        resetInterruptionState()
        manager.release()
        focusRequested = false
        wantsFocus = false
    }

    private fun requestFocus() {
        if (!enabled || !wantsFocus || focusRequested) return
        val granted = manager.requestFocus()
        focusRequested = true
        AppLogStore.info(appContext, TAG, "Audio focus requested, granted=$granted")
    }

    private fun abandonFocus() {
        if (!focusRequested) return
        manager.abandonFocus()
        focusRequested = false
        resetInterruptionState()
    }

    private fun handleEvent(event: AudioFocusEvent) {
        if (!enabled) return
        if (event == AudioFocusEvent.Interrupted) {
            focusRegained = false
            scheduleInterruptEscalation()
        }
        when (resolveAudioAction(event)) {
            AudioAction.DUCK -> duckSourceOf(event)?.let { addDuckSource(it) }
            AudioAction.RESUME_VOLUME -> releaseSourceOf(event)?.let { removeDuckSource(it) }
            AudioAction.RESUME -> {
                if (event == AudioFocusEvent.Gained) {
                    focusRegained = true
                    interruptJob?.cancel()
                    interruptJob = null
                }
                releaseSourceOf(event)?.let { removeDuckSource(it) }
                resumeFromFocus()
            }
            AudioAction.PAUSE_TEMPORARY -> pauseForFocus(resumable = true)
            AudioAction.PAUSE_FOREVER -> pauseForFocus(resumable = false)
            AudioAction.NONE -> Unit
        }
    }

    /**
     * 临时抢占超过 [INTERRUPT_ESCALATION_MS] 仍没拿回焦点：升级为暂停。
     *
     * 车机上被抢焦点的场景（导航短提示、蓝牙提示音）非常频繁，
     * 直接暂停会造成播放被反复打断，duck 更温和。
     */
    private fun scheduleInterruptEscalation() {
        interruptJob?.cancel()
        interruptJob = scope.launch {
            delay(INTERRUPT_ESCALATION_MS)
            if (!focusRegained) {
                pauseForFocus(resumable = true)
            }
        }
    }

    private fun pauseForFocus(resumable: Boolean) {
        val player = playerProvider() ?: return
        if (!pausedByFocus) {
            pausedByFocus = true
            // 只有暂停前确实在播放，焦点回来才自动续播；
            // 用户主动暂停的情况不能被焦点事件重新拉起。
            resumeOnFocusGain = resumable && player.playWhenReady
        } else if (!resumable) {
            // 永久抢占的语义更强：即使之前是可恢复的临时暂停，也不再自动恢复。
            resumeOnFocusGain = false
        }
        player.pause()
    }

    private fun resumeFromFocus() {
        if (!pausedByFocus) return
        val shouldResume = resumeOnFocusGain
        pausedByFocus = false
        resumeOnFocusGain = false
        if (!shouldResume) return
        playerProvider()?.play()
    }

    private fun addDuckSource(source: DuckSource) {
        duckSources.add(source)
        applyDuckVolume()
    }

    private fun removeDuckSource(source: DuckSource) {
        if (!duckSources.remove(source)) return
        applyDuckVolume()
    }

    private fun applyDuckVolume() {
        volumeSink(if (duckSources.isEmpty()) 1f else DUCK_VOLUME)
    }

    private fun resetInterruptionState() {
        interruptJob?.cancel()
        interruptJob = null
        focusRegained = false
        duckSources.clear()
        applyDuckVolume()
        pausedByFocus = false
        resumeOnFocusGain = false
    }

    private fun duckSourceOf(event: AudioFocusEvent): DuckSource? = when (event) {
        AudioFocusEvent.Ducked, AudioFocusEvent.Interrupted -> DuckSource.SYSTEM
        AudioFocusEvent.AssistantActive -> DuckSource.ASSISTANT
        AudioFocusEvent.NavigationActive -> DuckSource.NAVIGATION
        else -> null
    }

    private fun releaseSourceOf(event: AudioFocusEvent): DuckSource? = when (event) {
        AudioFocusEvent.Gained -> DuckSource.SYSTEM
        AudioFocusEvent.AssistantIdle -> DuckSource.ASSISTANT
        AudioFocusEvent.NavigationIdle -> DuckSource.NAVIGATION
        else -> null
    }
}
