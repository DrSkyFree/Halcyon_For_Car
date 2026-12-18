package com.ella.music.data.scanner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import com.ella.music.storage.StorageMountRules
import com.ella.music.storage.StorageRoots
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 外置卷（U 盘 / SD 卡）变化事件。 */
sealed interface UsbVolumeEvent {
    /** 新卷挂载。 */
    data class Mounted(val path: String) : UsbVolumeEvent

    /** 卷被拔出。 */
    data class Ejected(val path: String) : UsbVolumeEvent

    /** 卷内内容发生变化（拷贝文件、媒体库扫描完成等）。 */
    data class ContentChanged(val path: String) : UsbVolumeEvent
}

/**
 * U 盘热插拔监听。
 *
 * 两条来源：
 * 1. 系统广播 MEDIA_MOUNTED / MEDIA_UNMOUNTED / MEDIA_EJECTED / MEDIA_SCANNER_FINISHED；
 * 2. 轮询卷指纹（根目录 mtime × 31 + 直接子项数），兜底「广播没送到」的 ROM。
 *
 * 直读通道没有变更通知（见 [com.ella.music.storage.DirectFs]），只能靠指纹轮询发现问题；
 * 有外部卷活动时轮询间隔为 5 秒，因此插入 U 盘后最迟一个轮询周期（5 秒）内一定有事件；
 * 长时间没有变化时轮询间隔会逐步退避到 20 秒，避免空闲状态下反复遍历外置卷目录。
 */
object UsbMountWatcher {

    private const val TAG = "UsbMountWatcher"

    /**
     * 弹出 U 盘的系统广播。
     *
     * framework 只公开了 ACTION_MEDIA_UNMOUNTED，EJECTED 没有对应常量，
     * 这里按官方 action 字符串硬编码（与 Manifest 里的声明保持一致）。
     */
    const val ACTION_MEDIA_EJECTED = "android.intent.action.MEDIA_EJECTED"

    /** 指纹轮询间隔：外部卷有活动时的快轮询间隔。 */
    const val DEFAULT_POLL_INTERVAL_MS = 5_000L

    /** 空闲时的轮询上限：连续没有变化就逐步退避到这里，压低持续运行的 CPU 占用。 */
    const val MAX_IDLE_POLL_INTERVAL_MS = 20_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _events = MutableSharedFlow<UsbVolumeEvent>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** 卷变化事件流。 */
    val events: SharedFlow<UsbVolumeEvent> = _events.asSharedFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var started = false

    /** 系统广播到达说明外部卷正在活动，下一轮轮询立刻回到快间隔。 */
    @Volatile
    private var fastPollRequested = false

    private var pollJob: Job? = null
    private var receiver: BroadcastReceiver? = null
    private var lastFingerprints: Map<String, Long> = emptyMap()

    /** 启动监听（幂等，可在进程内多次调用）。 */
    @Synchronized
    fun start(context: Context) {
        if (started) return
        started = true
        val application = context.applicationContext
        appContext = application
        registerReceiver(application)
        pollJob = scope.launch {
            lastFingerprints = fingerprintSnapshot()
            var idleIntervalMs = DEFAULT_POLL_INTERVAL_MS
            while (isActive) {
                delay(idleIntervalMs)
                if (fastPollRequested) {
                    fastPollRequested = false
                    idleIntervalMs = DEFAULT_POLL_INTERVAL_MS
                }
                val current = fingerprintSnapshot()
                val diff = StorageMountRules.diffVolumeFingerprints(lastFingerprints, current)
                lastFingerprints = current
                val changed = diff.mounted.isNotEmpty() ||
                    diff.ejected.isNotEmpty() ||
                    diff.changed.isNotEmpty()
                // 有变化就回到快轮询；长时间没有变化则逐步退避，
                // 空闲状态下不再每 5 秒遍历一次外置卷目录。
                idleIntervalMs = if (changed) {
                    DEFAULT_POLL_INTERVAL_MS
                } else {
                    (idleIntervalMs * 2).coerceAtMost(MAX_IDLE_POLL_INTERVAL_MS)
                }
                diff.mounted.forEach { emit(UsbVolumeEvent.Mounted(it)) }
                diff.ejected.forEach { emit(UsbVolumeEvent.Ejected(it)) }
                diff.changed.forEach { emit(UsbVolumeEvent.ContentChanged(it)) }
            }
        }
    }

    /** 停止监听（进程级，正常不需要调用）。 */
    @Synchronized
    fun stop() {
        pollJob?.cancel()
        pollJob = null
        val context = appContext
        val current = receiver
        receiver = null
        if (context != null && current != null) {
            runCatching { context.unregisterReceiver(current) }
                .onFailure { Log.w(TAG, "Unable to unregister media broadcast receiver", it) }
        }
        started = false
    }

    /**
     * 处理系统广播。
     *
     * 静态接收器（[UsbMountEventReceiver]）与运行时注册的接收器都走这里。
     */
    fun dispatch(intent: Intent) {
        fastPollRequested = true
        val path = intent.data?.path ?: intent.data?.toString().orEmpty()
        val source = "broadcast:" + (intent.action?.substringAfterLast('.') ?: "unknown")
        when (intent.action) {
            Intent.ACTION_MEDIA_MOUNTED -> emit(UsbVolumeEvent.Mounted(path), source)
            Intent.ACTION_MEDIA_UNMOUNTED,
            ACTION_MEDIA_EJECTED -> emit(UsbVolumeEvent.Ejected(path), source)
            Intent.ACTION_MEDIA_SCANNER_FINISHED -> emit(UsbVolumeEvent.ContentChanged(path), source)
            else -> Unit
        }
    }

    private fun emit(event: UsbVolumeEvent, source: String = "poll") {
        Log.i(TAG, "Volume event: $event")
        val (name, path) = when (event) {
            is UsbVolumeEvent.Mounted -> "Mounted" to event.path
            is UsbVolumeEvent.Ejected -> "Ejected" to event.path
            is UsbVolumeEvent.ContentChanged -> "ContentChanged" to event.path
        }
        UsbScanTrace.mount(name, path, source)
        _events.tryEmit(event)
    }

    /** 注册运行时广播接收器（静态接收器收不到的部分靠它兜底）。 */
    private fun registerReceiver(context: Context) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(ACTION_MEDIA_EJECTED)
            addAction(Intent.ACTION_MEDIA_SCANNER_FINISHED)
            addDataScheme("file")
        }
        val newReceiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                val safeIntent = intent ?: return
                dispatch(safeIntent)
            }
        }
        val result = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // 系统广播来自系统进程，必须用 EXPORTED 才能收到。
                context.registerReceiver(newReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(newReceiver, filter)
            }
        }
        result.onFailure { error ->
            Log.w(TAG, "Unable to register media broadcast receiver", error)
        }
        if (result.isSuccess) receiver = newReceiver
    }

    /**
     * 当前可读外置卷的指纹快照。
     *
     * 只看根目录一层的 mtime 与直接子项数：不递归，否则每 5 秒都要全盘遍历。
     */
    private fun fingerprintSnapshot(): Map<String, Long> {
        val context = appContext ?: return emptyMap()
        // 用轻量枚举：轮询里不做「是否含音频」探测，避免每 5 秒读一次 U 盘。
        val roots = runCatching { StorageRoots.discoverForPolling(context) }.getOrDefault(emptyList())
        return roots
            .filter { !it.primary && it.isAvailable }
            .associate { root ->
                root.dir.absolutePath to StorageMountRules.volumeFingerprint(
                    lastModified = runCatching { root.dir.lastModified() }.getOrDefault(0L),
                    childCount = runCatching { root.dir.list()?.size ?: 0 }.getOrDefault(0)
                )
            }
    }
}

/**
 * 静态广播接收器。
 *
 * Manifest 里静态注册：车机 ROM 的广播分发不稳定，动态注册可能整轮都收不到挂载事件。
 */
class UsbMountEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        UsbMountWatcher.dispatch(intent)
    }
}
