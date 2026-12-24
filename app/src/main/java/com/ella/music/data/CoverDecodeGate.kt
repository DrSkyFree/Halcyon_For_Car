package com.ella.music.data

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

/**
 * 封面解码闸门。
 *
 * 车机只有 8 核、APP 堆约 50MB：曲库滑动时正在解码的封面、扫描时正在解析的标签，
 * 都会和界面抢 CPU，实测能把帧率压到 30fps，并让进播放页明显卡顿。
 *
 * 这里只做「推迟」，不做「取消」：解码请求会等到闸门打开再执行，
 * 最长等 [MAX_GATE_WAIT_MS]，超时就照常执行，保证封面不会一直空着。
 */
object CoverDecodeGate {
    /** 闸门轮询间隔。 */
    private const val POLL_INTERVAL_MS = 60L

    /**
     * 单次等待上限。滑动可能持续很久，但不能让封面永远不出现，
     * 所以等超过这个时间就放行（用一点延迟换回「不空着」）。
     */
    const val MAX_GATE_WAIT_MS = 3_000L

    /** 正在滚动的列表。用 token 记录，列表销毁时能精确注销，不会把闸门永久关死。 */
    private val scrollingLists = ConcurrentHashMap.newKeySet<Any>()

    /**
     * 是否有扫描正在进行。
     *
     * 这里用布尔量而不是计数器：全量重扫会顶掉正在跑的扫描，
     * 而旧扫描的 finishScanning() 会被跳过（见 MainViewModel 的 scanJob 归属判断），
     * 计数就会漏减、把闸门永久关死。布尔量与 isScanning 的语义一致，不会漂移。
     */
    private val scanning = AtomicBoolean(false)

    /** 当前是否应当推迟封面解码。 */
    val isPaused: Boolean
        get() = scrollingLists.isNotEmpty() || scanning.get()

    /** 一个列表开始滚动。[token] 由调用方持有，用于精确结束。 */
    fun beginScroll(token: Any) {
        scrollingLists.add(token)
    }

    /** 一个列表停止滚动。 */
    fun endScroll(token: Any) {
        scrollingLists.remove(token)
    }

    /** 扫描开始 / 结束。 */
    fun setScanning(active: Boolean) {
        scanning.set(active)
    }

    /** 闸门放行后的最小解码间隔：滑动一停错峰放行，避免几十张封面同时解码制造 GC 尖峰。 */
    const val RELEASE_STAGGER_MS = 40L
    private var lastReleaseMs = 0L
    private val staggerLock = Any()

    /**
     * 等到闸门打开为止（最多等 [MAX_GATE_WAIT_MS]）；真正等待过的调用方再按全局最小间隔错峰。
     * 返回是否经历了等待（未等待的调用直接执行，不受错峰影响）。
     */
    suspend fun awaitOpenStaggered(): Boolean {
        if (!isPaused) return false
        var waited = 0L
        while (isPaused && waited < MAX_GATE_WAIT_MS) {
            delay(POLL_INTERVAL_MS)
            waited += POLL_INTERVAL_MS
        }
        // 全局放行间隔：多个等待者依次拿到 0/40/80ms… 的错峰延迟，而不是同时醒来一起解码。
        val staggerMs = synchronized(staggerLock) {
            val now = System.currentTimeMillis()
            val d = (lastReleaseMs + RELEASE_STAGGER_MS - now).coerceAtLeast(0L)
            lastReleaseMs = now + d
            d
        }
        if (staggerMs > 0) delay(staggerMs)
        return true
    }

    /**
     * 等到闸门打开为止；最多等 [MAX_GATE_WAIT_MS]，避免请求永远悬着。
     */
    suspend fun awaitOpen() {
        awaitOpenStaggered()
    }
}
