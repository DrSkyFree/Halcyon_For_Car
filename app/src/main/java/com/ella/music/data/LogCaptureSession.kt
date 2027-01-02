package com.ella.music.data

import android.content.Context
import android.os.Build as AndroidBuild
import com.ella.music.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 当前（或最近一次）日志落盘会话的状态，供日志页展示。 */
data class LogCaptureStatus(
    val active: Boolean = false,
    /** 公共 Download 下的保存位置（展示用）。 */
    val location: String? = null,
    val fileName: String? = null,
    val startedAt: Long = 0L,
    val lines: Int = 0,
    val bytes: Long = 0L,
    val parts: Int = 1,
    val dropped: Int = 0,
    val failures: Int = 0
)

/**
 * 日志采集的 Download 落盘会话。
 *
 * 开关开启期间，每条进入 [AppLogStore] 的日志都会经无锁队列交给单线程落盘线程，
 * 批量追加到公共 Download 下的 `RoadTune-log-<开始时间>.txt`：
 * - Android 9（车机）：直接追加文件，1 秒一批；
 * - Android 10+：作用域存储每次整份重写，5 秒一批；
 * - 单卷超过 2MB 自动续卷（`-p2.txt`），避免车机长时间采集写爆单文件；
 * - 停止采集时在文件末尾追加「关键功能自检」摘要（性能/音频/显示/封面/播放时间线/GC），
 *   不需要再手动导出也能拿到完整判断依据。
 *
 * 所有磁盘写入都在 `EllaLogSink` 线程完成，开启/关闭不会阻塞主线程。
 */
object LogCaptureSession {
    const val FILE_PREFIX = "RoadTune-log-"
    private const val MIME = "text/plain"
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024
    private const val QUEUE_CAPACITY = 4_000
    private const val FLUSH_BATCH = 500
    private const val FLUSH_INTERVAL_MS_LEGACY = 1_000L
    private const val FLUSH_INTERVAL_MS_SCOPED = 5_000L

    private val _status = MutableStateFlow(LogCaptureStatus())
    val status: StateFlow<LogCaptureStatus> = _status.asStateFlow()

    @Volatile
    private var current: CaptureSession? = null

    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "EllaLogSink").apply { isDaemon = true }
    }

    private val timeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    }
    private val fileStampFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
    }

    /** 当前是否正在落盘。 */
    val isActive: Boolean
        get() = current?.usable == true

    /**
     * 开始一次落盘会话：在公共 Download 建文件并写入文件头。
     *
     * @return false 表示公共目录不可写（无权限或创建失败），调用方不得把采集开关置为开启。
     */
    fun start(context: Context): Boolean {
        val app = context.applicationContext
        if (current?.usable == true) return true
        if (!PublicDownloadWriter.hasWritePermission(app)) return false
        val baseName = FILE_PREFIX + fileStampFormat.get()!!.format(Date())
        val fileName = "$baseName.txt"
        val sink = PublicDownloadWriter.openAppendSession(app, fileName, MIME) ?: run {
            android.util.Log.w("LogCaptureSession", "open session failed for $fileName")
            return false
        }
        val header = buildHeader(app, baseName)
        val headerBytes = header.toByteArray(Charsets.UTF_8)
        if (!sink.append(headerBytes)) {
            android.util.Log.w("LogCaptureSession", "write header failed for $fileName")
            runCatching { sink.close() }
            return false
        }
        val session = CaptureSession(
            context = app,
            sink = sink,
            baseName = baseName,
            fileName = fileName,
            location = sink.location,
            bytesInFile = headerBytes.size.toLong()
        ).apply { totalBytes.set(headerBytes.size.toLong()) }
        current = session
        _status.value = statusOf(session, active = true)
        val interval = if (AndroidBuild.VERSION.SDK_INT >= AndroidBuild.VERSION_CODES.Q) {
            FLUSH_INTERVAL_MS_SCOPED
        } else {
            FLUSH_INTERVAL_MS_LEGACY
        }
        session.task = executor.scheduleWithFixedDelay(
            { flushPeriodic(session) },
            interval,
            interval,
            TimeUnit.MILLISECONDS
        )
        return true
    }

    /** 追加一条日志到落盘队列（非阻塞；采集未开启时直接忽略）。 */
    fun append(entry: AppLogEntry) {
        val session = current ?: return
        if (!session.usable) return
        if (!session.queue.offer(entry)) session.dropped.incrementAndGet()
    }

    /**
     * 结束落盘会话：异步排空队列、追加收尾摘要、关闭文件。
     * 返回后 [isActive] 立即为 false，可以马上再次 [start]。
     */
    fun stop() {
        val session = current ?: return
        current = null
        session.closed = true
        session.task?.cancel(false)
        session.task = null
        executor.execute { finalizeSession(session) }
    }

    private fun flushPeriodic(session: CaptureSession) {
        if (session.closed) return
        runCatching {
            flushPending(session)
            _status.value = statusOf(session, active = true)
        }.onFailure { session.failures.incrementAndGet() }
    }

    private fun flushPending(session: CaptureSession) {
        val batch = ArrayList<AppLogEntry>(FLUSH_BATCH)
        while (true) {
            val drained = session.queue.drainTo(batch, FLUSH_BATCH)
            if (drained <= 0) break
            writeText(session, formatEntriesForFile(batch))
            session.lines.addAndGet(drained)
            batch.clear()
        }
    }

    private fun finalizeSession(session: CaptureSession) {
        runCatching {
            val batch = ArrayList<AppLogEntry>()
            val drained = session.queue.drainTo(batch)
            if (drained > 0) {
                writeText(session, formatEntriesForFile(batch))
                session.lines.addAndGet(drained)
            }
        }
        val endStatus = statusOf(session, active = false)
        runCatching {
            val trailer = AppLogStore.buildCaptureTrailer(session.context, endStatus)
            writeText(session, trailer)
        }
        runCatching { session.sink.close() }
        // 结束期间如果用户马上又开启了新会话，不要用旧会话的状态覆盖它。
        if (current == null) {
            _status.value = statusOf(session, active = false)
        }
    }

    private fun writeText(session: CaptureSession, text: String): Boolean {
        if (text.isEmpty()) return true
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (session.bytesInFile > 0 && session.bytesInFile + bytes.size > MAX_FILE_BYTES) {
            if (!rotate(session)) return false
        }
        val ok = session.sink.append(bytes)
        if (ok) {
            session.bytesInFile += bytes.size
            session.totalBytes.addAndGet(bytes.size.toLong())
        } else {
            session.failures.incrementAndGet()
        }
        return ok
    }

    private fun rotate(session: CaptureSession): Boolean {
        val nextPart = session.parts + 1
        val nextName = "${session.baseName}-p$nextPart.txt"
        val nextSink = PublicDownloadWriter.openAppendSession(session.context, nextName, MIME) ?: run {
            session.failures.incrementAndGet()
            return false
        }
        val partHeader = "== 续卷 p$nextPart（上一卷已满 $MAX_FILE_BYTES 字节） ==\n"
        val headerBytes = partHeader.toByteArray(Charsets.UTF_8)
        if (!nextSink.append(headerBytes)) {
            runCatching { nextSink.close() }
            session.failures.incrementAndGet()
            return false
        }
        runCatching { session.sink.close() }
        session.sink = nextSink
        session.fileName = nextName
        session.location = nextSink.location
        session.parts = nextPart
        session.bytesInFile = headerBytes.size.toLong()
        session.totalBytes.addAndGet(headerBytes.size.toLong())
        return true
    }

    private fun statusOf(session: CaptureSession, active: Boolean): LogCaptureStatus = LogCaptureStatus(
        active = active,
        location = session.location,
        fileName = session.fileName,
        startedAt = session.startedAt,
        lines = session.lines.get(),
        bytes = session.totalBytes.get(),
        parts = session.parts,
        dropped = session.dropped.get(),
        failures = session.failures.get()
    )

    private fun buildHeader(context: Context, baseName: String): String = buildString {
        appendLine("== RoadTune 日志采集 ==")
        appendLine("采集开始: ${formatTime(System.currentTimeMillis())}")
        appendLine("应用版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine(
            "设备: ${AndroidBuild.MANUFACTURER} ${AndroidBuild.MODEL} (${AndroidBuild.DEVICE}) / " +
                "Android ${AndroidBuild.VERSION.RELEASE} (API ${AndroidBuild.VERSION.SDK_INT})"
        )
        appendLine("包名: ${context.packageName}")
        appendLine("保存位置: Download/${baseName}.txt")
        appendLine("说明: 下方为实时采集的应用日志；停止采集时在文件末尾追加「关键功能自检」摘要。")
        appendLine()
    }

    /** 把一批日志格式化成落盘文本（时间 [级别] [Tag] 消息 | 附加信息）。 */
    internal fun formatEntriesForFile(entries: List<AppLogEntry>): String = buildString {
        val formatter = timeFormat.get()!!
        entries.forEach { entry ->
            append(formatter.format(Date(entry.time)))
            append(" [").append(entry.level).append("] [").append(entry.tag).append("] ").append(entry.message)
            entry.relatedId?.takeIf { it.isNotBlank() }?.let { append(" | related=").append(it) }
            entry.detail?.takeIf { it.isNotBlank() }?.let { append(" | ").append(it) }
            appendLine()
        }
    }

    private fun formatTime(time: Long): String = timeFormat.get()!!.format(Date(time))

    private class CaptureSession(
        val context: Context,
        var sink: DownloadAppendSession,
        val baseName: String,
        var fileName: String,
        var location: String,
        val startedAt: Long = System.currentTimeMillis(),
        var bytesInFile: Long
    ) {
        val queue = ArrayBlockingQueue<AppLogEntry>(QUEUE_CAPACITY)
        val lines = AtomicInteger(0)
        val dropped = AtomicInteger(0)
        val failures = AtomicInteger(0)
        val totalBytes = AtomicLong(0)
        var parts: Int = 1
        var task: ScheduledFuture<*>? = null

        @Volatile
        var closed: Boolean = false

        val usable: Boolean get() = !closed
    }
}
