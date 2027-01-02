package com.ella.music.data

import android.content.Context
import android.os.Build
import android.util.Log
import com.ella.music.BuildConfig
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class AppLogType(val label: String) {
    APP("应用"),
    CRASH("崩溃"),
    METADATA("元数据"),
    PLAYBACK("播放"),
    LYRICS("歌词"),
    LIBRARY("音乐库"),
    ONLINE("在线"),
    DATABASE("数据"),
    NETWORK("网络")
}

data class AppLogEntry(
    val time: Long,
    val level: String,
    val tag: String,
    val message: String,
    val type: String = AppLogType.APP.name,
    val detail: String? = null,
    val relatedId: String? = null
) {
    val throwable: String? get() = detail
}

object AppLogStore {
    private const val LEGACY_FILE_NAME = "ella_logs.tsv"

    /** 主动内存缓冲：应用内埋点实时可见，不依赖车机上常读不到的 logcat 子进程。 */
    private val activeBuffer = ActiveLogBuffer()
    /** 实时日志快照（最新在前），LogScreen 订阅它动态展示。 */
    val liveEntries: StateFlow<List<AppLogEntry>> = activeBuffer.live

    /** 实时采集器尚未产出内容时，一次性读取 ring buffer 的最小间隔。 */
    private const val FALLBACK_DUMP_INTERVAL_MS = 3_000L

    @Volatile private var lastFallbackDumpAt = 0L
    private const val DEVICE_PROPERTY_READ_LIMIT_BYTES = 256 * 1024
    /** 诊断包中 System logcat 只保留尾部这么多字符：完整段动辄数 MB，且与 App log 大量重复。 */
    private const val SYSTEM_LOGCAT_REPORT_MAX_CHARS = 400_000
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

    @Volatile
    private var appContext: Context? = null

    fun install(context: Context) {
        appContext = context.applicationContext
        // Drop the old TSV snapshot. The log screen and export now read process logcat directly.
        runCatching { File(context.applicationContext.filesDir, LEGACY_FILE_NAME).delete() }
    }

    fun info(context: Context, tag: String, message: String, type: AppLogType = cachedLogType(tag)) {
        log(context.applicationContext, "INFO", type, tag, message)
    }

    fun debug(context: Context, tag: String, message: String, type: AppLogType = cachedLogType(tag)) {
        log(context.applicationContext, "DEBUG", type, tag, message)
    }

    fun warn(
        context: Context,
        tag: String,
        message: String,
        throwable: Throwable? = null,
        type: AppLogType = cachedLogType(tag)
    ) {
        log(
            context = context.applicationContext,
            level = "WARNING",
            type = type,
            tag = tag,
            message = message,
            detail = throwable?.stackTraceToString()
        )
    }

    fun error(
        context: Context,
        tag: String,
        message: String,
        throwable: Throwable? = null,
        type: AppLogType = cachedLogType(tag)
    ) {
        log(
            context = context.applicationContext,
            level = "ERROR",
            type = type,
            tag = tag,
            message = message,
            detail = throwable?.stackTraceToString()
        )
    }

    fun crash(context: Context, threadName: String, throwable: Throwable) {
        log(
            context = context.applicationContext,
            level = "ERROR",
            type = AppLogType.CRASH,
            tag = "Crash/$threadName",
            message = throwable.message ?: throwable.javaClass.name,
            detail = throwable.stackTraceToString()
        )
        recordCrash(context, threadName, throwable)
    }

    fun recordCrash(context: Context, threadName: String, throwable: Throwable) {
        val appContext = context.applicationContext
        val outOfMemory = throwable is OutOfMemoryError
        if (outOfMemory) AppLogcatCollector.clearSnapshot()
        val crashDir = File(appContext.filesDir, "crash_logs").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val crashFile = File(crashDir, "crash-$now.log")

        val report = buildString {
            appendLine("=== Halcyon 闪退崩溃日志 ===")
            appendLine("时间: ${formatTime(now)}")
            appendLine("应用版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("包名: ${appContext.packageName}")
            appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("系统: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("崩溃线程: $threadName")
            appendLine("异常类型: ${throwable.javaClass.name}")
            appendLine("异常信息: ${throwable.message ?: "无详细信息"}")
            appendLine()
            appendLine("=== 异常堆栈 ===")
            appendLine(throwable.stackTraceToString())
            appendLine()
            appendLine("=== 内存状态 ===")
            val runtime = Runtime.getRuntime()
            val usedMem = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
            val maxMem = runtime.maxMemory() / (1024 * 1024)
            appendLine("JVM Heap: ${usedMem}MB / ${maxMem}MB")
            appendLine("Native Heap: ${android.os.Debug.getNativeHeapAllocatedSize() / (1024 * 1024)}MB")
            appendLine()
            appendLine("=== 近期系统 Logcat 缓冲 ===")
            // Only the tail: a full dump was ~1.5 MB, slow to write during a crash and to open later.
            val logcatDump = if (outOfMemory) {
                "内存不足时跳过启动 logcat 子进程，避免崩溃报告再次耗尽内存。"
            } else runCatching { AppLogcatCollector.dumpTail(CRASH_LOGCAT_TAIL_LINES) }
                .getOrElse { "读取 Logcat 失败: ${it.message}" }
            appendLine(logcatDump)
        }

        runCatching {
            java.io.FileOutputStream(crashFile).use { fos ->
                fos.write(report.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
        }

        runCatching {
            val existing = crashDir.listFiles { file -> file.isFile && file.name.startsWith("crash-") } ?: emptyArray()
            if (existing.size > 10) {
                existing.sortedBy { it.lastModified() }
                    .take(existing.size - 10)
                    .forEach { it.delete() }
            }
        }
        // 日志采集开启时，崩溃报告同时留一份到公共 Download，车机上不用 ADB 也能取到。
        if (LogCaptureSession.isActive && PublicDownloadWriter.hasWritePermission(appContext)) {
            runCatching {
                val downloadName = "RoadTune-crash-${exportTimeFormat()}.txt"
                PublicDownloadWriter.write(appContext, downloadName, "text/plain", report.toByteArray(Charsets.UTF_8))
            }
        }
    }

    fun getCrashLogs(context: Context): List<File> {
        val crashDir = File(context.applicationContext.filesDir, "crash_logs")
        if (!crashDir.exists()) return emptyList()
        return crashDir.listFiles { file -> file.isFile && file.name.startsWith("crash-") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun readCrashLog(file: File): String {
        return runCatching { file.readText() }.getOrDefault("读取崩溃日志失败")
    }

    const val CRASH_LOGCAT_TAIL_LINES = 1500

    /** Clipboard transactions over ~1 MB fail with TransactionTooLargeException; keep copies bounded. */
    const val MAX_CLIPBOARD_CHARS = 200_000

    fun clearCrashLogs(context: Context) {
        val crashDir = File(context.applicationContext.filesDir, "crash_logs")
        if (crashDir.exists()) {
            crashDir.listFiles()?.forEach { it.delete() }
        }
    }

    fun network(tag: String, message: String, detail: String? = null, level: String = "WARNING") {
        logGlobal(level = level, type = AppLogType.NETWORK, tag = tag, message = message, detail = detail)
    }

    fun logGlobal(
        level: String,
        type: AppLogType,
        tag: String,
        message: String,
        detail: String? = null,
        relatedId: String? = null,
        echoToLogcat: Boolean = true,
        skipIfRecent: Boolean = false
    ) {
        log(appContext ?: return, level, type, tag, message, detail, relatedId, echoToLogcat, skipIfRecent)
    }

    fun log(
        context: Context,
        level: String,
        type: AppLogType,
        tag: String,
        message: String,
        detail: String? = null,
        relatedId: String? = null,
        echoToLogcat: Boolean = true,
        skipIfRecent: Boolean = false
    ) {
        val normalized = normalizeLevel(level)
        val safeTag = tag.ifBlank { "RoadTune" }.take(23)
        // 主动埋点入内存缓冲：这是实时日志的唯一可靠来源（车机 logcat 常不可读）。
        val entry = AppLogEntry(
            time = System.currentTimeMillis(),
            level = normalized,
            tag = safeTag,
            message = message,
            type = type.name,
            detail = detail,
            relatedId = relatedId
        )
        activeBuffer.add(entry)
        // 采集开关开启时同步写入公共 Download 的会话文件（未开启时此调用立即返回）。
        LogCaptureSession.append(entry)
        if (!echoToLogcat) return
        val priority = normalized.logPriority()
        Log.println(priority, safeTag, message)
        if (!detail.isNullOrBlank()) {
            Log.println(priority, safeTag, detail)
        }
        if (!relatedId.isNullOrBlank()) {
            Log.println(priority, safeTag, "related=$relatedId")
        }
    }

    /** 立即发布一次实时快照（日志页打开 / 冻结列表时调用）。 */
    fun refreshLive() {
        activeBuffer.publishNow()
    }

    fun read(context: Context): List<AppLogEntry> {
        // 主动埋点缓冲优先：实时、可靠，覆盖点击/播放/扫描/闪退全生命周期。
        // 不再读 live 快照（它只在有订阅者时按节流发布），直接取缓冲里的完整条目。
        val active = activeBuffer.exportEntries()
        if (active.isNotEmpty()) return active.reversed()
        // 主动缓冲为空时才退回 logcat（例如进程刚启动、尚无应用埋点）。
        val snapshot = AppLogcatCollector.snapshot()
        if (snapshot.isNotEmpty()) return snapshot
        val now = System.currentTimeMillis()
        if (now - lastFallbackDumpAt < FALLBACK_DUMP_INTERVAL_MS) return emptyList()
        lastFallbackDumpAt = now
        return AppLogcatCollector.dumpRawEntries()
    }

    fun clear(context: Context) {
        activeBuffer.clear()
        AppLogcatCollector.clearSnapshot()
    }

    fun buildDetailedReport(
        context: Context,
        entries: List<AppLogEntry> = emptyList(),
        scopeDescription: String? = null,
        /** 导出时间窗（分钟）：只保留这段时间内的日志，避免 logcat 过大。 */
        windowMinutes: Int = 30
    ): String {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val sinceMillis = now - windowMinutes.coerceAtLeast(1) * 60_000L
        // 正文始终以主动缓冲为准；entries 参数仅作为缓冲为空时的兜底（兼容旧调用）。
        val exported = activeBuffer.exportEntries(sinceMillis).ifEmpty { entries }
        return buildString {
            appendLine("Halcyon diagnostic info")
            appendLine("Generated: ${formatTime(now)}")
            appendLine("App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Package: ${appContext.packageName}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine()
            appendLine("== Device/build properties ==")
            appendDeviceProperties()
            scopeDescription?.takeIf { it.isNotBlank() }?.let { appendLine("Export scope: $it") }
            appendLine("Exported log lines (last $windowMinutes min): ${exported.size}")
            appendLine("Error count: ${exported.count { it.level == "ERROR" }}")
            appendLine("Warning count: ${exported.count { it.level == "WARNING" }}")
            appendLine()
            appendLine("== 采集状态 (本次会话) ==")
            appendLine(describeCaptureState())
            appendLine()
            appendLine("== App log (authoritative, last $windowMinutes min) ==")
            if (exported.isEmpty()) {
                appendLine("（应用日志缓冲为空：可能未开启日志抓取，或本次会话没有新埋点）")
            } else {
                exported.forEach { appendLine(formatEntryLine(it)) }
            }
            appendLine()
            appendStructuredDiagnostics(includeSystemLogcat = true)
        }
    }

    /** 单条应用日志的报告格式（时间 [级别] [Tag] 消息 | 附加信息）。 */
    fun formatEntryLine(entry: AppLogEntry): String = buildString {
        append(formatTime(entry.time))
        append(" [").append(entry.level).append("] [").append(entry.tag).append("] ").append(entry.message)
        entry.relatedId?.takeIf { it.isNotBlank() }?.let { append(" | related=").append(it) }
        entry.detail?.takeIf { it.isNotBlank() }?.let { append(" | ").append(it) }
    }

    /**
     * 关键功能自检各节。
     *
     * 导出报告与采集收尾摘要共用同一份口径，避免「导出能看、落盘文件看不到」。
     * [includeSystemLogcat] 为 false 时（落盘收尾）只保留 GC 统计，不重复贴大段 logcat。
     */
    private fun StringBuilder.appendStructuredDiagnostics(
        includeSystemLogcat: Boolean,
        logcatDump: String? = null
    ) {
        appendLine("== 性能目标核对（本轮优化目标 vs 实测） ==")
        appendLine(com.ella.music.ui.UiPerfMonitor.sampler.exportSummary())
        appendLine(allocatedObjectsSummary())
        appendLine()
        appendLine("== 交互与跳转响应 (输入→出帧 / 跳转首帧 / 长帧归因) ==")
        appendLine(com.ella.music.ui.UiPerfMonitor.sampler.exportInteractions())
        appendLine()
        appendLine("== Frame stats (滑动 / 动画帧率, 每 5s 一个窗口) ==")
        appendLine(com.ella.music.ui.UiPerfMonitor.sampler.exportText())
        appendLine()
        appendLine("== 音频诊断 (链路 / 解码 / 采样 / 抖动 / 响度 / 输出) ==")
        appendLine(com.ella.music.player.AudioDiagnostics.exportText())
        appendLine()
        appendLine("== 画面留白自检 (内容实际落点，用于排查被状态栏/Dock 裁切) ==")
        appendLine(com.ella.music.ui.display.DisplayInsetDiagnostics.exportText())
        appendLine()
        appendLine("== 封面加载 (请求->解码->上屏，用于排查封面闪烁) ==")
        appendLine(com.ella.music.ui.components.CoverLoadDiagnostics.exportText())
        appendLine()
        appendLine("== Audio pipeline (播放流状态时间线) ==")
        val timeline = com.ella.music.player.PlaybackDiagnostics.timelineText()
        appendLine(if (timeline.isBlank()) "（本次会话没有关键播放事件）" else timeline)
        appendLine()
        appendLine("== Memory & CPU ==")
        appendRuntimeHealth()
        val dump = logcatDump ?: runCatching { AppLogcatCollector.dumpRaw() }.getOrDefault("")
        if (includeSystemLogcat) {
            appendLine()
            appendLine(
                "== System logcat (supplementary, tail ${SYSTEM_LOGCAT_REPORT_MAX_CHARS / 1024}K chars) =="
            )
            if (dump.isBlank()) {
                appendLine("logcat 暂无可读内容")
            } else {
                val tail = dump.takeLastChars(SYSTEM_LOGCAT_REPORT_MAX_CHARS)
                if (tail.length < dump.length) {
                    appendLine("（仅保留尾部 ${tail.length} 字符，前 ${dump.length - tail.length} 字符已省略）")
                }
                append(tail)
                if (!tail.endsWith("\n")) appendLine()
            }
        }
        appendLine()
        appendLine("== GC / 卡顿 (应用进程 GC 记录统计) ==")
        appendLine(summarizeGcLines(dump))
    }

    /**
     * 采集会话结束时的收尾摘要：状态汇总 + 关键功能自检各节。
     *
     * 采集落盘的会话文件以实时日志为主体，停止时追加本摘要，使单个文件即可独立判断
     * 本轮修复/新增功能是否生效，无需再手动导出诊断包。
     */
    fun buildCaptureTrailer(context: Context, status: LogCaptureStatus): String = buildString {
        appendLine()
        appendLine("== 采集结束 ==")
        appendLine("结束时间: ${formatTime(System.currentTimeMillis())}")
        appendLine("开始时间: ${formatTime(status.startedAt)}")
        appendLine("保存位置: ${status.location ?: "<未知>"}")
        appendLine(
            "写入日志: ${status.lines} 条 / ${status.bytes} 字节 / 共 ${status.parts} 卷" +
                (if (status.dropped > 0) " / 队列溢出丢弃 ${status.dropped} 条" else "") +
                (if (status.failures > 0) " / 写入失败 ${status.failures} 次" else "")
        )
        appendLine()
        appendLine("== 关键功能自检摘要 ==")
        appendLine(
            "应用版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) / " +
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
        appendLine()
        appendStructuredDiagnostics(includeSystemLogcat = false)
        appendLine()
        appendLine("== 采集结束（文件到此为止） ==")
    }.trimEnd()

    /** 日志采集与落盘状态一行式描述（报告与日志页共用口径）。 */
    fun describeCaptureState(): String {
        val status = LogCaptureSession.status.value
        val ctx = appContext
        return buildString {
            appendLine("captureSwitch=${if (AppLogcatCollector.enabled.value) "ON" else "OFF"}")
            appendLine("logcatCollector=${if (AppLogcatCollector.isRunning) "running" else "stopped"}")
            appendLine(
                "sinkActive=${status.active} | file=${status.fileName ?: "<无>"} | lines=${status.lines}" +
                    " | bytes=${status.bytes} | parts=${status.parts} | dropped=${status.dropped}" +
                    " | writeFailures=${status.failures}"
            )
            appendLine("savePermission=${if (ctx != null) PublicDownloadWriter.hasWritePermission(ctx) else false}")
        }.trimEnd()
    }

    private fun String.takeLastChars(maxChars: Int): String =
        if (length <= maxChars) this else substring(length - maxChars)

    /** 上一次导出时的累计分配对象数（用于算两次导出之间的分配速率）。 */
    private var lastAllocatedObjects = -1L
    private var lastAllocatedAtMs = 0L

    /**
     * ART 累计分配对象数与分配速率。
     *
     * 这是运行时唯一能直接量化「每秒分配多少对象」的指标：
     * 两次导出之间相减，就是这段时间真正分配出去的对象总数。
     * GC 记录只告诉你「回收了多少」，这里才能告诉你「到底谁在分配」。
     */
    private fun allocatedObjectsSummary(): String {
        val now = java.lang.System.currentTimeMillis()
        val stats = runCatching { android.os.Debug.getRuntimeStats().toList() }.getOrNull()
        var total = -1L
        stats?.forEach { entry ->
            if (entry.first == "art.gc.objects-allocated") {
                total = entry.second.toLongOrNull() ?: -1L
            }
        }
        if (total < 0L) {
            return "累计分配对象数=（该 ROM 未提供 art.gc.objects-allocated）"
        }
        val previous = lastAllocatedObjects
        val previousAt = lastAllocatedAtMs
        lastAllocatedObjects = total
        lastAllocatedAtMs = now
        if (previous < 0L || previousAt <= 0L) {
            return "累计分配对象数=" + total + "（首次导出，下次可算出分配速率）"
        }
        val delta = (total - previous).coerceAtLeast(0L)
        val seconds = ((now - previousAt) / 1000L).coerceAtLeast(1L)
        val perSecond = delta / seconds
        return "累计分配对象数=" + total +
            "  本次导出新增=" + delta + "（约 " + perSecond + " 对象/秒）"
    }

    /**
     * 统计应用进程最近的 GC 记录。
     *
     * 车机没有 ADB 时，导出的诊断包是唯一能拿到 GC 证据的渠道：这里直接数
     * 「回收了几次、总共多久、最长多久」，用来判断 GC 风暴是否还在。
     */
    internal fun summarizeGcLines(logcatText: String): String {
        val lines = logcatText.lineSequence().filter { it.contains("GC freed") }.toList()
        if (lines.isEmpty()) {
            return "（最近日志窗口内没有 GC 记录：说明日志缓冲已滚动，或这段时间确实没触发回收）"
        }
        // ART 的 GC 行是 "total 248.178ms" 这样的小数格式。
        val durations = lines.mapNotNull { line ->
            GC_TOTAL_REGEX.find(line)?.groupValues?.get(1)?.toDoubleOrNull()
        }
        val totalMs = durations.sum()
        val longestMs = durations.maxOrNull() ?: 0.0
        val slowCount = durations.count { it >= 100.0 }
        // 回收时间戳：用来算 GC 频率与分配速率，直接回答「分配风暴压住了没有」。
        val stamps = lines.mapNotNull { line ->
            val m = GC_STAMP_REGEX.find(line)
            if (m == null) {
                null
            } else {
                val g = m.groupValues
                g[1].toLong() * 3600 + g[2].toLong() * 60 + g[3].toLong() + g[4].toLong() / 1000.0
            }
        }
        val freedMb = lines.sumOf { line ->
            GC_FREED_MB_REGEX.find(line)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        }
        return buildString {
            appendLine(
                "GC 次数=${lines.size}  累计=${String.format(Locale.US, "%.1f", totalMs)}ms  " +
                    "最长=${String.format(Locale.US, "%.1f", longestMs)}ms  " +
                    "单次≥100ms 的回收=${slowCount} 次"
            )
            if (stamps.size >= 2) {
                val spanSeconds = (stamps.max() - stamps.min()).coerceAtLeast(1.0)
                val perMinute = lines.size * 60.0 / spanSeconds
                val target = 12.0
                appendLine(
                    "GC 频率=" + String.format(Locale.US, "%.1f", perMinute) + " 次/分钟" +
                        "（目标 <= " + target.toInt() + " 次/分钟）-> " +
                        if (perMinute <= target) "达标" else "未达标"
                )
                appendLine(
                    "估算分配速率=" + String.format(Locale.US, "%.1f", freedMb * 60.0 / spanSeconds) +
                        " MB/分钟（回收量合计 " + String.format(Locale.US, "%.0f", freedMb) +
                        "MB / 覆盖 " + String.format(Locale.US, "%.0f", spanSeconds) + " 秒）"
                )
                // logcat 缓冲是滚动窗口：这里只覆盖会话末段，早期窗口没有 GC 记录。
                // 不说清楚的话，看分析者会把「早期没有 GC 行」误读成「早期没有 GC」。
                appendLine(
                    "GC 可见窗口=" + String.format(Locale.US, "%.0f", spanSeconds) +
                        " 秒（logcat 缓冲已滚动，早于该区间的 GC 记录不在本包内，" +
                        "不可据此判断那一段有没有 GC）"
                )
                val pausedUs = lines.mapNotNull { line ->
                    GC_PAUSED_REGEX.find(line)?.let { m ->
                        val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
                        if (m.groupValues[2] == "ms") v * 1000.0 else v
                    }
                }
                if (pausedUs.isNotEmpty()) {
                    appendLine(
                        "GC 暂停(paused) 均=" + String.format(Locale.US, "%.0f", pausedUs.average()) +
                            "us  最大=" + String.format(Locale.US, "%.0f", pausedUs.max()) +
                            "us  -> 主线程几乎不被停住，GC 的代价是占用 CPU 而非冻结界面"
                    )
                }
                val freedObjects = lines.sumOf { line ->
                    GC_FREED_OBJECTS_REGEX.find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                }
                if (freedObjects > 0L) {
                    appendLine(
                        "GC 释放对象数=" + freedObjects +
                            "  约 " + String.format(Locale.US, "%.0f", freedObjects / spanSeconds) +
                            " 对象/秒  平均对象 " +
                            String.format(Locale.US, "%.1f", freedMb * 1048576.0 / freedObjects) + " 字节"
                    )
                }
            } else {
                appendLine("（GC 时间戳不足，无法计算频率与分配速率）")
            }
            appendLine("（原始 GC 行见报告 System logcat 段或设备 logcat，此处只保留统计，不重复贴出；GC 次数等计数请以上面的 GC 次数为准）")
        }.trimEnd()
    }

    private val GC_TOTAL_REGEX = Regex("total ([\\d.]+)ms")
    private val GC_STAMP_REGEX = Regex("([0-9]{2}):([0-9]{2}):([0-9]{2})[.]([0-9]{3})")
    private val GC_FREED_MB_REGEX = Regex("freed [0-9]+[(]([0-9]+)MB[)]")
    private val GC_PAUSED_REGEX = Regex("paused ([\\d.]+)(us|ms)")
    private val GC_FREED_OBJECTS_REGEX = Regex("freed ([0-9]+)[(]")

    /**
     * Adds the same low-level context that is normally requested alongside a bug report.  The
     * values are collected at export time so a report copied from a different device/process is
     * still self describing.  Some Android releases make individual build.prop files unreadable;
     * failures are intentionally represented as a short marker while the public Build values and
     * getprop output remain available.
     */
    /**
     * 运行期内存与 CPU 摘要：车机堆很小，这一节能直接看出是不是内存或 CPU 压力导致的卡顿。
     */
    private fun StringBuilder.appendRuntimeHealth() {
        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / 1024f / 1024f
        val maxMb = runtime.maxMemory() / 1024f / 1024f
        val format = java.util.Locale.US
        appendLine("Java heap used: " + String.format(format, "%.1f", usedMb) + "MB / max " + String.format(format, "%.1f", maxMb) + "MB")
        appendLine("App CPU: " + String.format(format, "%.1f", com.ella.music.ui.readProcessCpuPercent()) + "%")
        val load = runCatching { java.io.File("/proc/loadavg").readText().trim() }.getOrNull()
        appendLine("System load: " + (load ?: "<unavailable>"))
        val anr = runCatching {
            java.io.File("/data/anr").list()?.take(5)?.joinToString(", ")
        }.getOrNull()
        appendLine("ANR files (需要 adb 才能读取): " + (anr ?: "<app 不可读>"))
    }
    private fun StringBuilder.appendDeviceProperties() {
        fun appendValue(name: String, value: String?) {
            appendLine("$name: ${value?.takeIf { it.isNotBlank() } ?: "<unavailable>"}")
        }

        appendValue("Build.BRAND", Build.BRAND)
        appendValue("Build.MANUFACTURER", Build.MANUFACTURER)
        appendValue("Build.MODEL", Build.MODEL)
        appendValue("Build.DEVICE", Build.DEVICE)
        appendValue("Build.PRODUCT", Build.PRODUCT)
        appendValue("Build.BOARD", Build.BOARD)
        appendValue("Build.HARDWARE", Build.HARDWARE)
        appendValue("Build.FINGERPRINT", Build.FINGERPRINT)
        appendValue("Build.ID", Build.ID)
        appendValue("Build.DISPLAY", Build.DISPLAY)
        appendValue("Build.TYPE", Build.TYPE)
        appendValue("Build.TAGS", Build.TAGS)
        appendValue("Build.HOST", Build.HOST)
        appendValue("Build.USER", Build.USER)
        appendValue("Build.BOOTLOADER", Build.BOOTLOADER)
        appendValue("Build.SUPPORTED_ABIS", Build.SUPPORTED_ABIS.joinToString(","))
        appendValue("Build.VERSION.SECURITY_PATCH", Build.VERSION.SECURITY_PATCH)
        appendValue("Build.VERSION.INCREMENTAL", Build.VERSION.INCREMENTAL)
        appendValue("Build.VERSION.CODENAME", Build.VERSION.CODENAME)
        appendValue("Build.VERSION.BASE_OS", Build.VERSION.BASE_OS)
        appendValue(
            "Build.VERSION.PREVIEW_SDK_INT",
            Build.VERSION.PREVIEW_SDK_INT.toString()
        )
        runCatching { Build.getRadioVersion() }
            .onSuccess { appendValue("Build.RADIO", it) }

        runCatching {
            val process = Runtime.getRuntime().exec(arrayOf("getprop"))
            val output = process.inputStream.use { it.readLimitedText(DEVICE_PROPERTY_READ_LIMIT_BYTES) }
            process.waitFor(2L, TimeUnit.SECONDS)
            process.destroy()
            output.takeIf { it.isNotBlank() }?.let {
                appendLine()
                appendLine("-- getprop（设备属性全集；不再重复转储 build.prop 文件，内容与此重复） --")
                appendLine(it.trimEnd())
            }
        }.onFailure { appendLine("getprop: <unavailable: ${it.javaClass.simpleName}>") }
    }

    private fun java.io.InputStream.readLimitedText(limitBytes: Int): String {
        val bytes = ByteArray(16 * 1024)
        var total = 0
        val output = java.io.ByteArrayOutputStream()
        while (total < limitBytes) {
            val read = read(bytes, 0, minOf(bytes.size, limitBytes - total))
            if (read <= 0) break
            output.write(bytes, 0, read)
            total += read
        }
        return output.toString(Charsets.UTF_8.name())
    }

    fun exportDetailedReport(
        context: Context,
        entries: List<AppLogEntry> = read(context),
        scopeDescription: String? = null
    ): File {
        val dir = File(context.cacheDir, "shared_logs").apply { mkdirs() }
        val file = File(dir, "halcyon-log-${exportTimeFormat()}.txt")
        file.writeText(buildDetailedReport(context, entries, scopeDescription))
        return file
    }

    /**
     * 车机版：导出日志直接保存到 Android 9.0 车机系统的 Download 文件夹，
     * 成功后由调用方提示"已保存成功"。失败时回落到应用外部文件目录。
     * 返回实际保存的 File，失败返回 null。
     */
    fun exportToDownload(context: Context): String? {
        val report = buildDetailedReport(context = context)
        val fileName = "RoadTune-log-${exportTimeFormat()}.txt"
        // 优先写公共 Download：Android 9 需要写权限，Android 10+ 走 MediaStore 免权限。
        PublicDownloadWriter.write(context, fileName, "text/plain", report.toByteArray(Charsets.UTF_8))?.let {
            info(context, "LogExport", "Saved to $it")
            return it
        }
        // 公共目录不可写时回落到应用私有目录，至少让用户拿得到文件。
        val fallbackDir = context.getExternalFilesDir(null) ?: context.filesDir
        return runCatching {
            val file = File(fallbackDir, fileName)
            file.parentFile?.mkdirs()
            file.writeText(report, Charsets.UTF_8)
            info(context, "LogExport", "Saved to ${file.absolutePath} (app private fallback)")
            file.absolutePath
        }.onFailure { error ->
            warn(context, "LogExport", "Save failed: ${error.message.orEmpty()}")
        }.getOrNull()
    }

    fun formatTime(time: Long): String = synchronized(timeFormat) {
        timeFormat.format(Date(time))
    }

    private fun exportTimeFormat(): String {
        val formatter = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
        return formatter.format(Date())
    }
}

internal fun normalizeLogLevel(level: String): String = when (level.uppercase(Locale.ROOT)) {
    "V", "VERBOSE" -> "DEBUG"
    "D", "DEBUG" -> "DEBUG"
    "I", "INFO" -> "INFO"
    "W", "WARN", "WARNING" -> "WARNING"
    "E", "ERROR", "CRASH", "F", "FATAL" -> "ERROR"
    else -> level.uppercase(Locale.ROOT).ifBlank { "INFO" }
}

/**
 * 按 Tag 缓存日志分类。
 *
 * 以前 `info/debug/warn/error` 的默认参数每次调用都 `tag.detectLogType()`：
 * 小写化 + 约 60 个关键词扫描，高频埋点（队列/播放）每一条都在分配字符串。
 * Tag 集合是有限的应用常量，按 Tag 记忆后只剩一次 Map 读取。
 */
private val logTypeCache = java.util.concurrent.ConcurrentHashMap<String, AppLogType>()

internal fun cachedLogType(tag: String): AppLogType {
    val cached = logTypeCache[tag]
    if (cached != null) return cached
    val detected = tag.detectLogType()
    if (logTypeCache.size > 512) logTypeCache.clear()
    logTypeCache[tag] = detected
    return detected
}

internal fun String.detectLogType(): AppLogType {
    val haystack = lowercase(Locale.ROOT)
    return when {
        listOf("crash", "fatal", "exception", "闪退", "崩溃").any { it in haystack } -> AppLogType.CRASH
        listOf("http", "network", "okhttp", "download", "api", "url=", "网络", "下载").any { it in haystack } -> AppLogType.NETWORK
        listOf("player", "playback", "exo", "media3", "decoder", "queue", "audio focus", "播放", "解码", "队列").any { it in haystack } -> AppLogType.PLAYBACK
        listOf("lyric", "ticker", "superlyric", "lyricon", "flyme", "samsung", "歌词", "词幕").any { it in haystack } -> AppLogType.LYRICS
        listOf("scan", "scanner", "library", "folder", "album", "artist", "cover", "音乐库", "扫描", "封面").any { it in haystack } -> AppLogType.LIBRARY
        listOf("tag", "metadata", "taglib", "wav", "alac", "元数据", "标签").any { it in haystack } -> AppLogType.METADATA
        listOf("lx", "online", "quickjs", "在线").any { it in haystack } -> AppLogType.ONLINE
        listOf("database", "db", "cache", "playlist", "stats", "backup", "restore", "数据", "备份").any { it in haystack } -> AppLogType.DATABASE
        else -> AppLogType.APP
    }
}

private fun String.logPriority(): Int = when (this) {
    "DEBUG" -> Log.DEBUG
    "WARNING" -> Log.WARN
    "ERROR" -> Log.ERROR
    else -> Log.INFO
}

private fun normalizeLevel(level: String): String = normalizeLogLevel(level)
