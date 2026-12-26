package com.ella.music.data

import android.content.Context
import android.os.Process
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.first

/**
 * Reads this process's logcat buffer the same way `adb logcat --pid` does.
 *
 * The system logcat ring buffer is the export source of truth. The live UI snapshot has a
 * byte-equivalent budget so long playback sessions cannot retain every log line forever.
 */
object AppLogcatCollector {
    private const val TAG = "AppLogcatCollector"

    @Volatile private var liveProcess: java.lang.Process? = null

    /** 采集器是否在运行（按需启动，可反复启停）。 */
    @Volatile private var running = false

    /**
     * 全局日志抓取开关。用户在设置里显式开启后才常驻采集，
     * 关闭时立即回收 logcat 子进程——车机内存紧张，不能长期挂一个读日志线程。
     */
    private val _enabled = kotlinx.coroutines.flow.MutableStateFlow(false)
    val enabled: kotlinx.coroutines.flow.StateFlow<Boolean> = _enabled

    /** 当前是否真的有一条 logcat 读取在跑（供 UI 展示实时状态）。 */
    val isRunning: Boolean get() = running

    /** 上一次启动采集是否失败（某些车机 ROM 的 logcat 不可用），UI 据此提示而不是一直显示“启动中”。 */
    @Volatile private var lastStartFailed = false
    val startFailed: Boolean get() = lastStartFailed

    /** 用户开启/关闭日志抓取。 */
    fun setEnabled(context: Context, on: Boolean) {
        _enabled.value = on
        AppInteractionLogger.setEnabled(context, on)
        if (on) start(context) else stop()
    }

    /** 进程启动时按持久化开关恢复抓取，避免用户每次开机都要重新打开。 */
    fun restorePersistedState(context: Context) {
        runCatching {
            val enabled = kotlinx.coroutines.runBlocking {
                com.ella.music.data.SettingsManager.getInstance(context)
                    .logCaptureEnabled
                    .first()
                    ?: false
            }
            _enabled.value = enabled
            AppInteractionLogger.setEnabled(context, enabled)
            if (enabled) start(context) else stop()
        }
    }
    private val lock = Any()
    private val entries = BoundedAppLogBuffer()
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "EllaLogcatCollector").apply { isDaemon = true }
    }

    /**
     * 启动实时采集。常驻采集会在整个进程生命周期里多出一个 logcat 子进程、
     * 一条读日志的常驻线程和一份环形缓冲，因此改为按需启停：只有打开日志页时才采集。
     */
    fun start(context: Context) {
        AppLogStore.install(context)
        synchronized(lock) {
            if (running) return
            running = true
            lastStartFailed = false
        }
        executor.execute {
            runCatching { collectLive() }
                .onFailure { error ->
                    Log.w(TAG, "logcat collector unavailable", error)
                    synchronized(lock) { lastStartFailed = true }
                }
            synchronized(lock) { running = false }
        }
    }

    /** 停止实时采集并回收 logcat 子进程。 */
    fun stop() {
        synchronized(lock) {
            running = false
            lastStartFailed = false
        }
        liveProcess?.destroy()
    }

    /** 一次性读取系统 logcat ring buffer 并解析成条目（不常驻采集）。 */
    fun dumpRawEntries(): List<AppLogEntry> = runCatching {
        AppLogcatParser.parseDump(dumpRaw())
    }.getOrElse { emptyList() }

    fun snapshot(): List<AppLogEntry> = synchronized(lock) {
        entries.snapshot()
    }

    fun clearSnapshot() = synchronized(lock) {
        entries.clear()
    }

    /** Last [maxLines] lines only; used by the crash handler, which must stay fast and small. */
    fun dumpTail(maxLines: Int): String {
        val output = runLogcat(dumpOnly = true, tailLines = maxLines, maxBytes = 256 * 1024)
        return output.ifBlank { "logcat 暂无可读内容\n" }
    }

    fun dumpRaw(): String {
        val output = runLogcat(dumpOnly = true, tailLines = 0, maxBytes = 8 * 1024 * 1024)
        return output.ifBlank { "logcat 暂无可读内容\n" }
    }

    /**
     * 某些车机 ROM（如 Android 9 的 MTK 定制系统）不支持 logcat 的 --uid/--pid 参数，
     * 并且只打印用法说明而**不报错退出**——那样会把 usage 文本当成日志内容。
     * 因此按候选顺序尝试命令，取第一个真正产出日志的结果。
     */
    private fun logcatCommands(dumpOnly: Boolean, tailLines: Int): List<List<String>> {
        val uid = Process.myUid()
        val pid = Process.myPid()
        fun base() = listOf("logcat", "-v", "threadtime")
        fun tail(cmd: List<String>): List<String> {
            if (!dumpOnly) return cmd
            val out = cmd.toMutableList()
            out.add("-d")
            if (tailLines > 0) { out.add("-t"); out.add(tailLines.toString()) }
            return out
        }
        return listOf(
            tail(base() + "--uid=$uid"),
            tail(base() + "--pid=$pid"),
            tail(base())
        )
    }

    /** 输出是否其实是 logcat 的用法说明（而非日志）。 */
    private fun isUsageOutput(text: String): Boolean {
        if (text.isBlank()) return false
        val head = text.take(600)
        return head.contains("Unrecognized Option", ignoreCase = true) ||
            head.contains("Usage: logcat", ignoreCase = true) ||
            head.contains("usage: logcat", ignoreCase = true) ||
            head.contains("filterspecs are a series of", ignoreCase = true)
    }

    /** 执行 logcat 并返回真实日志内容；所有候选都失败时返回空串。 */
    private fun runLogcat(dumpOnly: Boolean, tailLines: Int, maxBytes: Int): String {
        for (command in logcatCommands(dumpOnly, tailLines)) {
            val output = runCatching {
                val process = ProcessBuilder(command).redirectErrorStream(true).start()
                try {
                    process.inputStream.bufferedReader().use { it.readBoundedLogText(maxBytes) }
                } finally { process.destroy() }
            }.getOrElse { continue }
            if (isUsageOutput(output)) continue
            return output
        }
        return ""
    }

    private fun collectLive() {
        // 车机 ROM 可能不支持 --uid/--pid：逐个候选尝试，遇到 usage 输出就换下一个。
        for (command in logcatCommands(dumpOnly = false, tailLines = 0)) {
            val process = runCatching {
                ProcessBuilder(command).redirectErrorStream(true).start()
            }.getOrElse { continue }
            liveProcess = process
            var pending: AppLogEntry? = null
            var sawUsage = false
            try {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        if (isUsageOutput(line)) { sawUsage = true; return@forEach }
                        val (completed, nextPending) = AppLogcatParser.consumeLine(line, pending)
                        pending = nextPending
                        completed?.let(::append)
                    }
                }
                pending?.let(::append)
            } catch (error: Throwable) {
                Log.w(TAG, "live logcat read failed", error)
            } finally {
                liveProcess = null
                process.destroy()
            }
            // 拿到真实日志或流已结束才返回；只有 usage 输出才尝试下一个候选。
            if (!sawUsage) return
        }
    }

    private fun append(entry: AppLogEntry) = synchronized(lock) {
        entries.add(entry)
    }

}

internal object AppLogcatParser {
    private val threadTimeRegex =
        Regex("""(\d{2}-\d{2})\s+(\d{2}:\d{2}:\d{2}\.\d+)\s+(\d+)\s+(\d+)\s+([VDIWEF])\s+([^:]+):\s?(.*)""")

    fun parseDump(text: String, pid: String? = null): List<AppLogEntry> {
        var pending: AppLogEntry? = null
        val result = ArrayList<AppLogEntry>()
        text.lineSequence().forEach { line ->
            val (completed, nextPending) = consumeLine(line, pending, pid)
            pending = nextPending
            completed?.let(result::add)
        }
        pending?.let(result::add)
        return result
    }

    fun consumeLine(
        line: String,
        pending: AppLogEntry?,
        pidFilter: String? = null
    ): Pair<AppLogEntry?, AppLogEntry?> {
        val match = threadTimeRegex.matchEntire(line.trim())
        if (match == null) {
            if (pending == null || line.isBlank()) return null to pending
            val extra = line.trimEnd()
            val currentDetail = pending.detail.orEmpty()
            // Native decoders can emit very large multi-line traces. Stop accumulating once
            // this pending entry reaches its budget, before it ever enters the ring snapshot.
            if (currentDetail.length >= 32_768) return null to pending
            val mergedDetail = if (currentDetail.isBlank()) extra.take(32_768)
                else (currentDetail + "\n" + extra.take(32_768 - currentDetail.length)).take(32_768)
            return null to pending.copy(
                message = if (pending.message.isBlank()) extra else pending.message,
                detail = mergedDetail.takeIf { it.isNotBlank() && it != pending.message }
            ).boundedForSnapshot()
        }
        val pid = match.groupValues[3]
        if (pidFilter != null && pid != pidFilter) return null to pending
        val parsed = AppLogEntry(
            time = parseThreadTime(match.groupValues[1], match.groupValues[2]),
            level = normalizeLogLevel(match.groupValues[5]),
            tag = match.groupValues[6].trim(),
            message = match.groupValues[7],
            type = "${match.groupValues[6]} ${match.groupValues[7]}".detectLogType().name
        )
        return pending to parsed.boundedForSnapshot()
    }

    private fun parseThreadTime(date: String, time: String): Long {
        val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        val year = Calendar.getInstance().get(Calendar.YEAR)
        return runCatching {
            parser.parse("$year-$date $time")?.time
        }.getOrNull() ?: System.currentTimeMillis()
    }
}
