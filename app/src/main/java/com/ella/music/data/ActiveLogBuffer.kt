package com.ella.music.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 车机版主动日志缓冲（借鉴 abts_car LogCollector 的双缓冲设计）。
 *
 * 背景：原实现只靠 logcat 子进程被动读取，车机上常读不到，导致「实时日志」空白。
 * 这里让每一条 AppLogStore 埋点在写入 logcat 之外，同时进入应用内内存缓冲：
 * - 普通 buffer：最近 3000 条 FIFO，覆盖播放/扫描等高频日志；
 * - 关键 buffer：最近 800 条，只收 W/E 级和播放生命周期、音频焦点、媒体会话、
 *   扫描入库、闪退等决策链来源，永不被高频日志挤掉（熄火/崩溃前取证）。
 *
 * 两条 buffer 都有界（各 <0.5MB），对车机内存无压力；不阻塞主线程，只做 add + slice。
 */
internal class ActiveLogBuffer(
    private val maxEntries: Int = 3_000,
    private val maxKeyEntries: Int = 800
) {
    private val entries = ArrayDeque<AppLogEntry>()
    private val keyEntries = ArrayDeque<AppLogEntry>()

    private val _live = MutableStateFlow<List<AppLogEntry>>(emptyList())
    /** 实时快照（普通 buffer 的逆序，最新在前），供 UI 订阅。 */
    val live: StateFlow<List<AppLogEntry>> = _live.asStateFlow()

    @Synchronized
    fun add(entry: AppLogEntry) {
        val safe = entry.boundedForSnapshot(8_192)
        val previous = entries.lastOrNull()
        if (previous != null && previous.time == safe.time && previous.level == safe.level &&
            previous.tag == safe.tag && previous.message == safe.message) return

        entries.addLast(safe)
        while (entries.size > maxEntries) entries.removeFirst()

        if (isKey(safe)) {
            keyEntries.addLast(safe)
            while (keyEntries.size > maxKeyEntries) keyEntries.removeFirst()
        }
        // 发布一份不可变快照；限制 UI 只取最新 N 条，避免大面积重组。
        _live.value = entries.asReversed().take(LIVE_PUBLISH_LIMIT)
    }

    /** 导出用：关键 + 普通按时间合并去重。 */
    @Synchronized
    fun mergedForExport(): List<AppLogEntry> {
        val seen = HashSet<Long>()
        val result = ArrayList<AppLogEntry>(keyEntries.size + entries.size)
        (keyEntries + entries).forEach { entry ->
            val key = entry.time * 100_000L + entry.message.hashCode().toLong() and 0xFFFFFL
            if (seen.add(key)) result.add(entry)
        }
        return result.sortedBy { it.time }
    }

    /**
     * 导出全部缓冲条目（按时间正序）。
     *
     * 这是诊断导出的**权威来源**：车机 ROM 的 logcat 常常不可读（不支持 --uid/--pid，
     * 或只打印用法说明），而应用自身的埋点缓冲永远可用。
     */
    @Synchronized
    fun exportText(timeFormat: (Long) -> String, sinceMillis: Long = 0L): String {
        val all = (keyEntries + entries).distinctBy { it.time to it.message }
            .filter { it.time >= sinceMillis }
            .sortedBy { it.time }
        return all.joinToString("\n") { entry ->
            val detail = entry.detail?.takeIf { it.isNotBlank() }?.let { " | $it" }.orEmpty()
            "${timeFormat(entry.time)} [${entry.level}] [${entry.tag}] ${entry.message}$detail"
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        keyEntries.clear()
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
        private val KEY_TAGS = listOf(
            "PlaybackService", "AudioFocus", "BtAutoPlay", "BtAutoPause",
            "Lifecycle", "MediaSession", "Crash", "MusicScanner", "LibraryScan",
            "UsbScanTrace", "LogExport"
        )
    }
}
