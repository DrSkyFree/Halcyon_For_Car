package com.ella.music.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 车机版主动日志缓冲（借鉴 abts_car LogCollector 的双缓冲设计）。
 *
 * 背景：原实现只靠 logcat 子进程被动读取，车机上常读不到，导致「实时日志」空白。
 * 这里让每一条 AppLogStore 埋点在写入 logcat 之外，同时进入应用内内存缓冲：
 * - 普通 buffer：最近 3000 条 / 最多 512KB 字符预算，覆盖播放/扫描等高频日志；
 * - 关键 buffer：最近 800 条，只收 W/E 级和播放生命周期、音频焦点、媒体会话、
 *   扫描入库、闪退等决策链来源，永不被高频日志挤掉（熄火/崩溃前取证）。
 *
 * 两条 buffer 都有界，对车机内存无压力；实时快照只在有界面订阅且距上次发布
 * 至少 250ms 时才生成，日志页没打开时不会为每条日志分配一份 200 条的列表。
 */
internal class ActiveLogBuffer(
    private val maxEntries: Int = 3_000,
    private val maxKeyEntries: Int = 800,
    private val maxChars: Int = 512 * 1024
) {
    private val entries = ArrayDeque<AppLogEntry>()
    private val keyEntries = ArrayDeque<AppLogEntry>()
    private var retainedChars = 0

    private val _live = MutableStateFlow<List<AppLogEntry>>(emptyList())
    /** 实时快照（普通 buffer 的逆序，最新在前），供 UI 订阅。 */
    val live: StateFlow<List<AppLogEntry>> = _live.asStateFlow()

    private var lastPublishAtMs = 0L
    private var publishPending = false

    @Synchronized
    fun add(entry: AppLogEntry) {
        val safe = entry.boundedForSnapshot(8_192)
        val previous = entries.lastOrNull()
        if (previous != null && previous.time == safe.time && previous.level == safe.level &&
            previous.tag == safe.tag && previous.message == safe.message) return

        entries.addLast(safe)
        retainedChars += safe.logSnapshotCost()
        while (entries.isNotEmpty() && (entries.size > maxEntries || retainedChars > maxChars)) {
            retainedChars -= entries.removeFirst().logSnapshotCost()
        }
        if (retainedChars < 0) retainedChars = 0

        if (isKey(safe)) {
            keyEntries.addLast(safe)
            while (keyEntries.size > maxKeyEntries) keyEntries.removeFirst()
        }
        publishLocked(force = false)
    }

    /**
     * 发布实时快照。
     *
     * - 没有订阅者（日志页未打开）时直接跳过，避免每条日志都 asReversed().take(200) 分配；
     * - 有订阅者时节流到至少 250ms 一次，最后一次变更在下一批更新时补发。
     */
    private fun publishLocked(force: Boolean) {
        if (!force && _live.subscriptionCount.value <= 0) {
            publishPending = true
            return
        }
        val now = System.nanoTime() / 1_000_000L
        if (!force && now - lastPublishAtMs < LIVE_PUBLISH_MIN_INTERVAL_MS) {
            publishPending = true
            return
        }
        lastPublishAtMs = now
        publishPending = false
        _live.value = entries.asReversed().take(LIVE_PUBLISH_LIMIT)
    }

    /** 立即发布一次最新快照（日志页刚打开或关闭采集冻结列表时调用）。 */
    @Synchronized
    fun publishNow() = publishLocked(force = true)

    /** 当前是否有尚未发布的实时变更（诊断用）。 */
    @Synchronized
    fun hasPendingPublish(): Boolean = publishPending

    /** 当前普通缓冲占用（条数与字符数，诊断/单测用）。 */
    @Synchronized
    fun retainedSize(): Int = entries.size

    @Synchronized
    fun retainedChars(): Int = retainedChars

    /**
     * 导出用：合并关键 + 普通缓冲，按条目值去重后按时间正序返回。
     *
     * 之前的去重键 `time * 100_000 + hashCode and 0xFFFFF` 运算符优先级有误
     * （`and` 最后才生效），不同时间的条目会撞键被误删；现在直接按不可变条目本身去重。
     */
    @Synchronized
    fun exportEntries(sinceMillis: Long = 0L): List<AppLogEntry> {
        val merged = LinkedHashSet<AppLogEntry>(keyEntries.size + entries.size)
        merged.addAll(keyEntries)
        merged.addAll(entries)
        if (sinceMillis <= 0L) return merged.sortedBy { it.time }
        return merged.filter { it.time >= sinceMillis }.sortedBy { it.time }
    }

    /** 导出用：关键 + 普通按时间合并去重。 */
    @Synchronized
    fun mergedForExport(): List<AppLogEntry> = exportEntries()

    /**
     * 导出全部缓冲条目（按时间正序）。
     *
     * 这是诊断导出的**权威来源**：车机 ROM 的 logcat 常常不可读（不支持 --uid/--pid，
     * 或只打印用法说明），而应用自身的埋点缓冲永远可用。
     */
    @Synchronized
    fun exportText(timeFormat: (Long) -> String, sinceMillis: Long = 0L): String {
        return exportEntries(sinceMillis).joinToString("\n") { entry ->
            val detail = entry.detail?.takeIf { it.isNotBlank() }?.let { " | $it" }.orEmpty()
            "${timeFormat(entry.time)} [${entry.level}] [${entry.tag}] ${entry.message}$detail"
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        keyEntries.clear()
        retainedChars = 0
        publishPending = false
        lastPublishAtMs = 0L
        _live.value = emptyList()
    }

    @Synchronized
    fun isEmpty(): Boolean = entries.isEmpty() && keyEntries.isEmpty()

    private fun isKey(entry: AppLogEntry): Boolean {
        if (entry.level == "ERROR" || entry.level == "WARNING") return true
        val t = entry.tag
        return KEY_TAGS.any { t.startsWith(it) }
    }

    companion object {
        private const val LIVE_PUBLISH_LIMIT = 200
        private const val LIVE_PUBLISH_MIN_INTERVAL_MS = 250L
        private val KEY_TAGS = listOf(
            "PlaybackService", "AudioFocus", "BtAutoPlay", "BtAutoPause",
            "Lifecycle", "MediaSession", "Crash", "MusicScanner", "LibraryScan",
            "UsbScanTrace", "LogExport", "LogCapture"
        )
    }
}
