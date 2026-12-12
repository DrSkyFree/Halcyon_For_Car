package com.ella.music.core.audiofocus

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 音乐模式的音频焦点管理器（移植自 Car-Music `core-audio-focus` v1.4.62，音乐模式子集）。
 *
 * ## 职责
 * 只做"感知"：申请/释放 Android 音频焦点，并把三类外部事件统一成 [AudioFocusEvent] 流。
 * 具体的暂停/恢复/压低音量由上层（播放器侧）消费 [resolveAudioAction] 的结果执行。
 *
 * ## 与上游的差异（有意裁剪）
 * - 只保留音乐模式：没有 [AudioFocusMode] 模式枚举，映射函数签名少了模式参数。
 * - 丢弃 MediaSession 音乐流轮询与麦克风占用探测两条通道（音乐模式一律 NONE，且无消费方）。
 * - 丢弃听书模式专属的 RESUME_LATER_5S 动作。
 *
 * ## 关键参数
 * - 焦点请求类型：AUDIOFOCUS_GAIN（音乐模式统一用 GAIN）
 * - AudioAttributes：USAGE_MEDIA + CONTENT_TYPE_MUSIC
 * - acceptsDelayedFocusGain = true（被拒绝时排队等待）
 * - 不设置 willPauseWhenDucked（让系统发 DUCK 事件，由上层处理）
 *
 * ## 权限
 * - READ_PHONE_STATE：来电监听需要；本仓库不声明该权限，
 *   [TelephonyManager.listen] 会抛异常并被静默跳过，来电通道自动失效。
 * - ACTIVE_PLAYBACK_CONFIGURATIONS：隐式权限，无需声明。
 */
class MusicAudioFocusManager(
    context: Context,
    private val scope: CoroutineScope,
) {

    companion object {
        /** usage 探测轮询间隔。 */
        private const val PROBE_INTERVAL_MS = 500L

        /** 助手 TTS 静默防抖：覆盖逐句之间 2-5 秒的停顿。 */
        private const val ASSISTANT_IDLE_DEBOUNCE_MS = 10_000L

        /** 导航播报静默防抖：覆盖播报的自然停顿。 */
        private const val NAVIGATION_IDLE_DEBOUNCE_MS = 3_000L

        // AudioAttributes usage 常量（不同 API 级别的常量名不一致，直接用 Int 比对更稳）。
        private const val USAGE_ASSISTANCE_SONIFICATION = 5
        private const val USAGE_ASSISTANT = 12
        private const val USAGE_ASSISTANCE_NAVIGATION_GUIDANCE = 13
    }

    private val appContext = context.applicationContext

    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val telephonyManager =
        appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val _events = MutableSharedFlow<AudioFocusEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** 焦点相关事件流。 */
    val events: SharedFlow<AudioFocusEvent> = _events.asSharedFlow()

    private var focusRequest: AudioFocusRequest? = null
    private var probeJob: Job? = null
    private var phoneListener: PhoneStateListener? = null
    private var phoneListenerRegistered = false
    private var lastCallState = TelephonyManager.CALL_STATE_IDLE

    private var assistantReportedActive = false
    private var navigationReportedActive = false
    private var assistantSeenAtMs = System.currentTimeMillis()
    private var navigationSeenAtMs = System.currentTimeMillis()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        val event = when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> AudioFocusEvent.Lost
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> AudioFocusEvent.Interrupted
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> AudioFocusEvent.Ducked
            AudioManager.AUDIOFOCUS_GAIN -> AudioFocusEvent.Gained
            else -> null
        }
        if (event != null) {
            scope.launch { _events.emit(event) }
        }
    }

    /**
     * 申请音频焦点。
     *
     * @return true 表示系统立即授予；false 表示被拒绝或延迟授予（延迟授予会等 GAIN 回调）。
     */
    fun requestFocus(): Boolean {
        if (focusRequest != null) return true
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener(focusListener, Handler(Looper.getMainLooper()))
            .setAcceptsDelayedFocusGain(true)
            .build()
        val result = try {
            audioManager.requestAudioFocus(request)
        } catch (_: Throwable) {
            AudioManager.AUDIOFOCUS_REQUEST_FAILED
        }
        focusRequest = request
        startProbes()
        registerPhoneListener()
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    /** 释放音频焦点，并停止 usage 探测与来电监听。 */
    fun abandonFocus() {
        stopProbes()
        unregisterPhoneListener()
        focusRequest?.let { request ->
            try {
                audioManager.abandonAudioFocusRequest(request)
            } catch (_: Throwable) {
                // 释放失败不影响后续播放：下次申请会重新构造 AudioFocusRequest。
            }
        }
        focusRequest = null
    }

    /** 当前是否持有音频焦点请求。 */
    fun hasFocusRequest(): Boolean = focusRequest != null

    /** 彻底释放：与 [abandonFocus] 等价，语义上用于服务销毁。 */
    fun release() {
        abandonFocus()
    }

    // ------------------------------------------------------------------ //
    //                            内部实现                                  //
    // ------------------------------------------------------------------ //

    private fun startProbes() {
        if (probeJob?.isActive == true) return
        probeJob = scope.launch {
            while (isActive) {
                probeActiveUsages()
                delay(PROBE_INTERVAL_MS)
            }
        }
    }

    private fun stopProbes() {
        probeJob?.cancel()
        probeJob = null
        assistantReportedActive = false
        navigationReportedActive = false
    }

    /**
     * usage 级探测：车机语音助手不走 AudioFocus，导航播报又常以 MAY_DUCK 抢焦点，
     * 被 duck 的一方收不到任何焦点事件，只能直接看活跃播放流的 usage。
     */
    private fun probeActiveUsages() {
        val usages = try {
            audioManager.activePlaybackConfigurations.map { it.audioAttributes?.usage }
        } catch (_: Throwable) {
            null
        } ?: return

        val now = System.currentTimeMillis()

        val assistantActive = usages.any {
            it == USAGE_ASSISTANT || it == USAGE_ASSISTANCE_SONIFICATION
        }
        if (assistantActive) {
            assistantSeenAtMs = now
            if (!assistantReportedActive) {
                assistantReportedActive = true
                emit(AudioFocusEvent.AssistantActive)
            }
        } else if (assistantReportedActive &&
            now - assistantSeenAtMs >= ASSISTANT_IDLE_DEBOUNCE_MS
        ) {
            assistantReportedActive = false
            assistantSeenAtMs = now
            emit(AudioFocusEvent.AssistantIdle)
        }

        val navigationActive = usages.any { it == USAGE_ASSISTANCE_NAVIGATION_GUIDANCE }
        if (navigationActive) {
            navigationSeenAtMs = now
            if (!navigationReportedActive) {
                navigationReportedActive = true
                emit(AudioFocusEvent.NavigationActive)
            }
        } else if (navigationReportedActive &&
            now - navigationSeenAtMs >= NAVIGATION_IDLE_DEBOUNCE_MS
        ) {
            navigationReportedActive = false
            navigationSeenAtMs = now
            emit(AudioFocusEvent.NavigationIdle)
        }
    }

    private fun emit(event: AudioFocusEvent) {
        _events.tryEmit(event)
    }

    @Suppress("DEPRECATION")
    private fun registerPhoneListener() {
        if (phoneListenerRegistered) return
        val telephony = telephonyManager ?: return
        val listener = @Suppress("DEPRECATION") object : PhoneStateListener() {
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                handleCallState(state)
            }
        }
        try {
            telephony.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            phoneListener = listener
            phoneListenerRegistered = true
        } catch (_: Throwable) {
            // 没有 READ_PHONE_STATE 权限或设备没有电话硬件：静默跳过来电通道。
        }
    }

    private fun unregisterPhoneListener() {
        if (!phoneListenerRegistered) return
        val telephony = telephonyManager ?: return
        phoneListener?.let { listener ->
            try {
                telephony.listen(listener, 0)
            } catch (_: Throwable) {
                // 同上：注销失败无需处理。
            }
        }
        phoneListener = null
        phoneListenerRegistered = false
    }

    private fun handleCallState(state: Int) {
        val wasUp = lastCallState != TelephonyManager.CALL_STATE_IDLE
        val isUp = state != TelephonyManager.CALL_STATE_IDLE
        if (wasUp == isUp) return
        lastCallState = state
        emit(if (isUp) AudioFocusEvent.CallStarted else AudioFocusEvent.CallEnded)
    }
}
