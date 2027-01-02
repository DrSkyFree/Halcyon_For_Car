package com.ella.music.ui.components

import java.util.ArrayDeque

/**
 * 封面加载的排因信息。
 *
 * 「封面滑动选中后短暂消失再出现」这类问题是纯视觉的：画面上只闪了一帧，
 * 日志里什么也看不出来。以前只能靠读代码去猜是不是走了 Coil、是不是重解码了。
 *
 * 这里把一次封面加载的关键节点记下来：请求发起时记下走的是哪条路
 * （已解码位图直画，还是交给 Coil 解码）、解码完成时记下耗时，
 * 于是「封面闪了一下」就能直接对上一行「Coil 解码 180ms」这样的证据。
 */
internal object CoverLoadDiagnostics {
    private val lock = Any()

    /** 单调时钟（毫秒）。用 System.nanoTime 而不是 android.os.SystemClock，JVM 单测里也能跑。 */
    private fun nowMs(): Long = System.nanoTime() / 1_000_000L

    private val events = ArrayDeque<String>()

    /** 一次封面加载的起始时刻（毫秒），按模型标识分组。 */
    private val startedAt = HashMap<String, Long>()

    /**
     * 记录一次封面请求。
     *
     * @param key 封面标识（歌曲键或 URL），用来把请求与完成配对
     * @param viaCoil 是否交给 Coil 解码（false = 已解码位图直接绘制）
     * @param sizePx 请求的目标尺寸
     */
    fun recordRequest(key: String, viaCoil: Boolean, sizePx: Int) {
        val now = nowMs()
        synchronized(lock) {
            startedAt[key] = now
            val via = if (viaCoil) "coil" else "bitmap"
            events.addLast("request | key=$key | via=$via | size=${sizePx}px")
            while (events.size > MAX_EVENTS) events.removeFirst()
        }
    }

    /**
     * 记录一次封面解码完成。
     *
     * @param key 封面标识
     * @param viaCoil 是否由 Coil 解码完成
     */
    fun recordDecoded(key: String, viaCoil: Boolean) {
        val now = nowMs()
        val elapsedMs = synchronized(lock) {
            val start = startedAt.remove(key)
            if (start == null) -1L else now - start
        }
        val via = if (viaCoil) "coil" else "bitmap"
        val cost = if (elapsedMs >= 0) elapsedMs.toString() + "ms" else "?"
        synchronized(lock) {
            events.addLast("decoded | key=$key | via=$via | cost=$cost")
            while (events.size > MAX_EVENTS) events.removeFirst()
        }
    }

    /**
     * 记录封面加载失败。
     *
     * @param key 封面标识
     * @param reason 失败原因
     */
    fun recordFailed(key: String, reason: String) {
        synchronized(lock) {
            startedAt.remove(key)
            events.addLast("failed | key=$key | reason=$reason")
            while (events.size > MAX_EVENTS) events.removeFirst()
        }
    }

    /** 最近的封面加载事件，按时间顺序。 */
    fun exportText(): String = synchronized(lock) {
        if (events.isEmpty()) {
            "（本次会话没有记录到封面加载事件）"
        } else {
            events.joinToString("\n")
        }
    }

    /**
     * 封面是否会经历「先空后有」的空档。
     *
     * 纯函数，便于单测：交给 Coil 解码的封面，在解码完成前必然没有画面，
     * 所以「闪一下」只能来自这条路径；位图直画则不存在空档。
     */
    fun hasBlankWindow(viaCoil: Boolean): Boolean = viaCoil

    private const val MAX_EVENTS = 60
}
