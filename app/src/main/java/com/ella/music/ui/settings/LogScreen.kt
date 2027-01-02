package com.ella.music.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.AppLogEntry
import com.ella.music.data.AppLogcatCollector
import com.ella.music.data.PublicDownloadWriter
import com.ella.music.data.AppLogStore
import com.ella.music.data.LogCaptureSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.ella.music.ui.components.EllaMiuixDialog
import com.ella.music.ui.components.EllaMiuixDialogActions
import com.ella.music.ui.components.EllaSmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.ella.music.ui.components.GlassChevronBackwardIcon
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Share
import com.ella.music.ui.components.EllaSpinnerPreference
import com.ella.music.ui.components.sheetContentMaxHeight
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import java.io.File
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun LogScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    var refreshKey by remember { mutableIntStateOf(0) }
    var selectedEntry by remember { mutableStateOf<AppLogEntry?>(null) }
    var showDetailSheet by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var crashLogFiles by remember { mutableStateOf(emptyList<File>()) }
    var selectedCrashContent by remember { mutableStateOf<String?>(null) }
    var showCrashDialog by remember { mutableStateOf(false) }

    // 车机版：日志采集由用户在设置里显式开关，打开日志页不再自动启动，
    // 避免"只是进来看看"也拉起一个常驻 logcat 子进程。
    val loggingEnabled by AppLogcatCollector.enabled.collectAsState()
    val permissionMissing by AppLogcatCollector.permissionMissing.collectAsState()
    val storageBlocked by AppLogcatCollector.storageBlocked.collectAsState()
    val captureStatus by LogCaptureSession.status.collectAsState()
    var runningTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(loggingEnabled) {
        if (!loggingEnabled) return@LaunchedEffect
        while (isActive) {
            runningTick++
            delay(1_000)
        }
    }
    val collectorRunning = remember(runningTick, loggingEnabled) {
        loggingEnabled && AppLogcatCollector.isRunning
    }
    // 采集起不来（本机 logcat 不可用）时要如实说明，而不是一直显示"启动中"。
    val collectorFailed = remember(runningTick, loggingEnabled) {
        loggingEnabled && !collectorRunning && AppLogcatCollector.startFailed
    }

    // 主动埋点缓冲的最新在前快照：StateFlow 变化即重组，实现真正的动态展示。
    val liveEntries by AppLogStore.liveEntries.collectAsState()
    // 实时快照在有订阅者时按 250ms 节流发布，刚进入页面先补发一次最新快照。
    LaunchedEffect(Unit) { AppLogStore.refreshLive() }
    // 抓取关闭后列表冻结在关闭那一刻：否则会出现「开关已关、日志还在动」的错觉。
    var frozenEntries by remember { mutableStateOf(emptyList<AppLogEntry>()) }
    LaunchedEffect(loggingEnabled) {
        if (!loggingEnabled) {
            AppLogStore.refreshLive()
            frozenEntries = AppLogStore.liveEntries.value
        }
    }
    val entries = if (loggingEnabled) liveEntries else frozenEntries

    // 崩溃日志仍按需从磁盘读取。
    LaunchedEffect(Unit) {
        while (isActive) {
            crashLogFiles = withContext(Dispatchers.IO) { AppLogStore.getCrashLogs(context) }
            delay(5_000)
        }
    }

    val logClipLabel = stringResource(R.string.logs_clip_label)
    val copiedToast = stringResource(R.string.logs_copied)

    fun showToast(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    // 写公共 Download 前先确认写权限，避免「保存失败」却查不到原因。
    var showWritePermissionDialog by remember { mutableStateOf(false) }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }
    var promptedMissingPermission by remember { mutableStateOf(false) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun openAppSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun enableCapture() {
        scope.launch {
            val access: com.ella.music.data.LibrarySettingsAccess =
                com.ella.music.data.SettingsManager.getInstance(context)
            val ok: Boolean = runCatching { access.setLogCaptureEnabled(true) }.getOrDefault(false)
            if (!ok) showToast(context.getString(R.string.logs_capture_enable_failed))
        }
    }

    val requestWritePermission = rememberDownloadWritePermissionRequest(
        onGranted = {
            showWritePermissionDialog = false
            pendingPermissionAction?.let { action ->
                pendingPermissionAction = null
                action()
            }
        },
        onDenied = {
            showWritePermissionDialog = false
            pendingPermissionAction = null
            // 拒绝后给出明确指引（含「去设置」入口），不再只是一条一闪而过的提示。
            showPermissionDeniedDialog = true
        }
    )
    fun requireWritePermissionThen(action: () -> Unit) {
        if (PublicDownloadWriter.hasWritePermission(context)) {
            action()
        } else {
            pendingPermissionAction = action
            showWritePermissionDialog = true
        }
    }

    // 持久化开关为开、但权限被撤销（或换机恢复）：进页面即引导授权，授权后自动恢复采集。
    LaunchedEffect(permissionMissing) {
        if (permissionMissing && !promptedMissingPermission) {
            promptedMissingPermission = true
            pendingPermissionAction = { enableCapture() }
            showWritePermissionDialog = true
        }
    }

    fun shareLogs() {
        requireWritePermissionThen {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { AppLogStore.exportToDownload(context) }
                if (saved != null) {
                    showToast(context.getString(R.string.logs_saved_to_download, saved))
                } else {
                    showToast(context.getString(R.string.logs_save_failed))
                }
            }
        }
    }

    StorageWritePermissionDialog(
        show = showWritePermissionDialog,
        onDismiss = {
            showWritePermissionDialog = false
            pendingPermissionAction = null
        },
        onRequest = {
            showWritePermissionDialog = false
            requestWritePermission()
        },
        title = stringResource(R.string.logs_permission_dialog_title),
        summary = stringResource(R.string.logs_permission_dialog_message)
    )

    if (showPermissionDeniedDialog) {
        EllaMiuixDialog(
            show = true,
            title = stringResource(R.string.logs_permission_dialog_title),
            summary = stringResource(R.string.logs_permission_denied_guide),
            onDismissRequest = { showPermissionDeniedDialog = false }
        ) {
            EllaMiuixDialogActions(
                cancelText = stringResource(R.string.common_cancel),
                confirmText = stringResource(R.string.logs_permission_open_settings),
                onCancel = { showPermissionDeniedDialog = false },
                onConfirm = {
                    showPermissionDeniedDialog = false
                    openAppSettings()
                }
            )
        }
    }

    fun copyEntry(entry: AppLogEntry) {
        copyDiagnosticsText(
            context = context,
            label = logClipLabel,
            text = entry.formatForCopy(context),
            toastMessage = copiedToast
        )
        showDetailSheet = false
    }

    val pageBackground = diagnosticsPageBackground()
    val settingsBackdrop = rememberLayerBackdrop()
    Scaffold(
        modifier = Modifier.background(pageBackground),
        topBar = {
            EllaSmallTopAppBar(
                backdrop = settingsBackdrop,
                enableProgressiveBlur = true,
                title = stringResource(R.string.logs_title),
                color = pageBackground,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = GlassChevronBackwardIcon,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = ::shareLogs
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Regular.Share,
                            contentDescription = stringResource(R.string.logs_share_action)
                        )
                    }
                    IconButton(
                        enabled = entries.isNotEmpty(),
                        onClick = { showClearDialog = true }
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Regular.Delete,
                            contentDescription = stringResource(R.string.logs_clear_action),
                            tint = MiuixTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(settingsBackdrop)
                .background(pageBackground)
                .scrollEndHaptic()
                .overScrollVertical(),
            contentPadding = PaddingValues(
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 120.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            overscrollEffect = null
        ) {
            item("collector-switch") {
                DiagnosticsCard {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.logs_collector_enabled),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        permissionMissing -> stringResource(R.string.logs_collector_permission_needed)
                                        storageBlocked -> stringResource(R.string.logs_collector_storage_blocked)
                                        !loggingEnabled -> stringResource(R.string.logs_collector_stopped)
                                        collectorRunning -> stringResource(R.string.logs_collector_running)
                                        collectorFailed -> stringResource(R.string.logs_collector_failed)
                                        else -> stringResource(R.string.logs_collector_starting)
                                    },
                                    color = when {
                                        permissionMissing || storageBlocked -> MiuixTheme.colorScheme.error
                                        collectorRunning -> MiuixTheme.colorScheme.primary
                                        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    },
                                    fontSize = 13.sp
                                )
                                // 采集开启（或刚结束）时显示落盘文件与已写入条数，一眼确认日志落在 Download。
                                val savedName = captureStatus.fileName
                                if (savedName != null && (loggingEnabled || captureStatus.lines > 0)) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.logs_collector_saved_to,
                                            savedName,
                                            captureStatus.lines
                                        ),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            top.yukonga.miuix.kmp.basic.Switch(
                                checked = loggingEnabled,
                                onCheckedChange = { on ->
                                    if (!on) {
                                        // 关闭：先停采集（立刻生效），再落盘；
                                        // 落盘同时会排空队列并在文件末尾追加收尾摘要。
                                        AppLogcatCollector.setEnabled(context, false)
                                        scope.launch {
                                            runCatching {
                                                com.ella.music.data.SettingsManager.getInstance(context)
                                                    .setLogCaptureEnabled(false)
                                            }
                                        }
                                    } else {
                                        // 开启前先确认能写公共 Download：采集必须实时落到 Download 才算开启成功。
                                        requireWritePermissionThen { enableCapture() }
                                    }
                                }
                            )
                        }
                    }
                }
            }
            if (crashLogFiles.isNotEmpty()) {
                item("crash-banner") {
                    DiagnosticsCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "检测到 ${crashLogFiles.size} 份闪退日志",
                                    color = MiuixTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val latest = crashLogFiles.firstOrNull()
                                            if (latest != null) {
                                                // Read off the main thread; old reports can be megabytes.
                                                scope.launch {
                                                    selectedCrashContent = withContext(Dispatchers.IO) { AppLogStore.readCrashLog(latest) }
                                                    showCrashDialog = true
                                                }
                                            }
                                        }
                                    ) {
                                        Text("查看最新")
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    AppLogStore.clearCrashLogs(context)
                                                    crashLogFiles = AppLogStore.getCrashLogs(context)
                                                }
                                                showToast("已清理崩溃日志")
                                            }
                                        }
                                    ) {
                                        Text("清理")
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "应用闪退时已自动抓取异常堆栈、内存状态及系统 Logcat 缓冲。",
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // abts_car 式：所有日志按单行等宽文本连续滚屏，不再每条一张卡片。
            item("log-stream") {
                SelectionContainer {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        for (entry in entries) {
                            val line = buildLogLine(entry)
                            Text(
                                text = line,
                                color = logLineColor(entry.level),
                                fontSize = 11.sp,
                                fontFamily = MiuixTheme.textStyles.main.fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    AppLogDetailSheet(
        show = showDetailSheet,
        entry = selectedEntry,
        onDismiss = { showDetailSheet = false },
        onDismissFinished = {
            showDetailSheet = false
            selectedEntry = null
        },
        onCopy = ::copyEntry
    )

    EllaMiuixDialog(
        show = showClearDialog,
        title = stringResource(R.string.logs_clear_action),
        summary = stringResource(R.string.logs_clear_message, entries.size),
        onDismissRequest = { showClearDialog = false }
    ) {
        EllaMiuixDialogActions(
            cancelText = stringResource(R.string.common_cancel),
            confirmText = stringResource(R.string.common_clear),
            confirmDangerous = true,
            onCancel = { showClearDialog = false },
            onConfirm = {
                scope.launch {
                    withContext(Dispatchers.IO) { AppLogStore.clear(context) }
                    refreshKey++
                    showClearDialog = false
                    showToast(context.getString(R.string.logs_cleared))
                }
            }
        )
    }

    if (showCrashDialog && selectedCrashContent != null) {
        val crashContent = selectedCrashContent.orEmpty()
        EllaMiuixDialog(
            show = true,
            title = "闪退崩溃日志详情",
            onDismissRequest = {
                showCrashDialog = false
                selectedCrashContent = null
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetContentMaxHeight(0.62f))
                    .padding(vertical = 8.dp)
            ) {
                // One lazily composed item per chunk of lines: a single multi-megabyte Text froze and
                // could crash the app while measuring.
                val crashChunks = remember(crashContent) { crashContent.lines().chunked(40) { it.joinToString("\n") } }
                SelectionContainer {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(crashChunks.size) { index ->
                            Text(
                                text = crashChunks[index],
                                fontSize = 12.sp,
                                fontFamily = MiuixTheme.textStyles.main.fontFamily,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            EllaMiuixDialogActions(
                cancelText = "复制内容",
                confirmText = "分享日志",
                onCancel = {
                    val clipped = crashContent.length > AppLogStore.MAX_CLIPBOARD_CHARS
                    copyDiagnosticsText(
                        context = context,
                        label = "崩溃日志",
                        text = if (clipped) crashContent.take(AppLogStore.MAX_CLIPBOARD_CHARS) else crashContent,
                        toastMessage = if (clipped) "日志过长，已复制前半部分；完整内容请用分享" else "已复制崩溃日志"
                    )
                },
                onConfirm = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            File(context.cacheDir, "shared_logs").apply { mkdirs() }
                                .resolve("halcyon-crash-${System.currentTimeMillis()}.txt")
                                .also { it.writeText(crashContent) }
                        }
                        shareDiagnosticsTextFile(
                            context = context,
                            file = file,
                            subject = "Halcyon 闪退崩溃日志",
                            chooserTitle = "分享崩溃日志"
                        )
                    }
                }
            )
        }
    }
}


/** abts_car 式单行日志：时间 [级别] [Tag] 消息。 */
private fun buildLogLine(entry: AppLogEntry): String {
    val time = formatDiagnosticsTimeOnly(entry.time)
    return "$time [${entry.level}] [${entry.tag}] ${entry.message}"
}

/** 按级别着色：ERROR/CRASH 红、WARN 橙、其余用主题次要色。 */
@Composable
private fun logLineColor(level: String): androidx.compose.ui.graphics.Color {
    return when (level.uppercase(java.util.Locale.ROOT)) {
        "ERROR", "CRASH", "FATAL" -> androidx.compose.ui.graphics.Color(0xFFFF5252)
        "WARNING", "WARN" -> androidx.compose.ui.graphics.Color(0xFFFFB74D)
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
}
