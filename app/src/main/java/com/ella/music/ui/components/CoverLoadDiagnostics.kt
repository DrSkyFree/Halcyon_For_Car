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

    // 汇总计数：一眼判断「闪烁修复」是否落在位图直画路径上（coil 请求数应为 0）。
    private var requests = 0
    private var decoded = 0
    private var failed = 0
    private var coilRequests = 0
    private var bitmapRequests = 0
    private var totalDecodeMs = 0L
    private var maxDecodeMs = 0L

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
            requests++
            if (viaCoil) coilRequests++ else bitmapRequests++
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
        synchronized(lock) {
            val start = startedAt.remove(key)
            val elapsedMs = if (start == null) -1L else now - start
            decoded++
            if (elapsedMs >= 0) {
                totalDecodeMs += elapsedMs
                if (elapsedMs > maxDecodeMs) maxDecodeMs = elapsedMs
            }
            val via = if (viaCoil) "coil" else "bitmap"
            val cost = if (elapsedMs >= 0) elapsedMs.toString() + "ms" else "?"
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
            failed++
            events.addLast("failed | key=$key | reason=$reason")
            while (events.size > MAX_EVENTS) events.removeFirst()
        }
    }

    /** 汇总行：请求/解码/失败计数、两条路径占比与平均解码耗时。 */
    fun summaryText(): String = synchronized(lock) {
        val avg = if (decoded > 0) totalDecodeMs / decoded else 0L
        val blankVerdict = if (coilRequests == 0) {
            "无「先空后有」空档路径（全部为位图直画）"
        } else {
            "存在 coil 解码请求 $coilRequests 次，可能产生空白帧"
        }
        "汇总: 请求=$requests 解码=$decoded 失败=$failed | coil=$coilRequests bitmap=$bitmapRequests" +
            " | 平均解码=${avg}ms 最大=${maxDecodeMs}ms | 判定: $blankVerdict"
    }

    /** 最近的封面加载事件，按时间顺序（首行为汇总，便于直接判定）。 */
    fun exportText(): String = synchronized(lock) {
        val summary = summaryTextLocked()
        if (events.isEmpty()) {
            "$summary\n（本次会话没有记录到封面加载事件）"
        } else {
            "判定: $summary\n" + events.joinToString("\n")
        }
    }

    private fun summaryTextLocked(): String {
        val avg = if (decoded > 0) totalDecodeMs / decoded else 0L
        val blankVerdict = if (coilRequests == 0) {
            "无「先空后有」空档路径（全部为位图直画）"
        } else {
            "存在 coil 解码请求 $coilRequests 次，可能产生空白帧"
        }
        return "汇总: 请求=$requests 解码=$decoded 失败=$failed | coil=$coilRequests bitmap=$bitmapRequests" +
            " | 平均解码=${avg}ms 最大=${maxDecodeMs}ms | $blankVerdict"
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
