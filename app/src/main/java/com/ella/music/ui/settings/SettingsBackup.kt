package com.ella.music.ui.settings

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.verticalScroll
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.ella.music.BuildConfig
import com.ella.music.R
import com.ella.music.data.PublicDownloadWriter
import com.ella.music.data.SettingsBackupCompatibilityReport
import com.ella.music.data.buildPlaybackHistoryExportFile
import com.ella.music.data.importPlaybackHistoryFromUri
import com.ella.music.data.PlaybackStatsStore
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.EllaMiuixListItem
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.ella.music.ui.components.GlassChevronBackwardIcon
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.ella.music.ui.components.ellaBottomContentPadding

private const val TAG = "BackupSettings"

@Composable
fun BackupSettingsScreen(
    onBack: () -> Unit,
    mainViewModel: MainViewModel? = null,
    highlightKey: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupScope = remember(context, scope) { context.findComponentActivity()?.lifecycleScope ?: scope }
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val playbackStatsStore = remember { PlaybackStatsStore.getInstance(context) }
    val librarySongs by mainViewModel?.songs?.collectAsStateSeeded(initial = emptyList()) ?: remember { mutableStateOf(emptyList()) }
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val pageBackground = com.ella.music.ui.components.ellaPageBackground()
    val settingsBackdrop = rememberLayerBackdrop()
    suspend fun writeBackupFile(uri: Uri, file: File) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            file.inputStream().use { input -> input.copyTo(output) }
            output.flush()
        } ?: error(context.getString(R.string.settings_backup_open_failed))
    }
    var showExportTypeSheet by remember { mutableStateOf(false) }

    var showImportTypeSheet by remember { mutableStateOf(false) }
    var pendingExportTypes by remember { mutableStateOf<Set<BackupType>?>(null) }
    var pendingPlaybackExportFormat by remember { mutableStateOf<PlaybackExportFormat?>(null) }
    var pendingImportRoot by remember { mutableStateOf<JSONObject?>(null) }
    var pendingImportSource by remember { mutableStateOf(BackupImportSource.LocalFile) }
    var exportTypeSelection by remember { mutableStateOf(BackupType.entries.toSet()) }
    var importTypeSelection by remember { mutableStateOf(BackupType.entries.toSet()) }
    var pendingCompatibilityRestore by remember { mutableStateOf<PendingCompatibilityRestore?>(null) }
    val settingsExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(APPLICATION_BACKUP_ZIP_MIME)
    ) { uri ->
        if (uri == null) {
            pendingExportTypes = null
            return@rememberLauncherForActivityResult
        }
        val types = pendingExportTypes ?: BackupType.entries.toSet()
        pendingExportTypes = null
        backupScope.launch {
            var archive: File? = null
            runCatching {
                val createdArchive = buildApplicationBackupZipFile(context, types, librarySongs)
                archive = createdArchive
                writeBackupFile(uri, createdArchive)
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.settings_backup_export_success), Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, context.getString(R.string.settings_backup_export_failed), Toast.LENGTH_SHORT).show()
            }.also {
                withContext(Dispatchers.IO) { archive?.delete() }
            }
        }
    }
    // 导出应用数据默认落到公共 Download；没有写权限先引导授权，授权后才真正导出。
    var showExportWritePermissionDialog by remember { mutableStateOf(false) }
    var pendingExportForPermission by remember { mutableStateOf<Set<BackupType>?>(null) }
    fun exportArchiveToDownload(types: Set<BackupType>) {
        if (!PublicDownloadWriter.hasWritePermission(context)) {
            pendingExportForPermission = types
            showExportWritePermissionDialog = true
            return
        }
        backupScope.launch {
            var archive: File? = null
            runCatching {
                val created = buildApplicationBackupZipFile(context, types, librarySongs)
                archive = created
                PublicDownloadWriter.write(
                    context = context,
                    fileName = generateBackupFileName("zip"),
                    mime = APPLICATION_BACKUP_ZIP_MIME,
                    bytes = created.readBytes()
                ) ?: error("write to public Download failed")
            }.onSuccess { saved ->
                Toast.makeText(
                    context,
                    context.getString(R.string.settings_backup_export_success_to_download, saved),
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                // 公共目录写不进去时回落到系统选择器，至少让用户能把数据存出来。
                pendingExportTypes = types
                settingsExportLauncher.launch(generateBackupFileName("zip"))
            }.also {
                withContext(Dispatchers.IO) { archive?.delete() }
            }
        }
    }
    val requestExportWritePermission = rememberDownloadWritePermissionRequest(
        onGranted = {
            showExportWritePermissionDialog = false
            val types = pendingExportForPermission ?: BackupType.entries.toSet()
            pendingExportForPermission = null
            exportArchiveToDownload(types)
        },
        onDenied = {
            showExportWritePermissionDialog = false
            pendingExportForPermission = null
            Toast.makeText(
                context,
                context.getString(R.string.storage_permission_denied),
                Toast.LENGTH_SHORT
            ).show()
        }
    )
    fun exportPlayback(format: PlaybackExportFormat, uri: Uri) {
        backupScope.launch {
            var temporaryFile: File? = null
            try {
                val createdFile = buildPlaybackHistoryExportFile(
                    context = context,
                    format = format.transferFormat(),
                    history = playbackStatsStore.history.value,
                    stats = playbackStatsStore.stats.value,
                    librarySongs = librarySongs
                )
                temporaryFile = createdFile
                writeBackupFile(uri, createdFile)
                Toast.makeText(
                    context,
                    context.getString(R.string.settings_backup_export_success),
                    Toast.LENGTH_SHORT
                ).show()
            } catch (error: Throwable) {
                Log.e(TAG, "Playback history export failed", error)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.settings_backup_export_failed) +
                            ": " + transferErrorMessage(error),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                withContext(Dispatchers.IO) { temporaryFile?.delete() }
            }
        }
    }
    val playbackJsonExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val format = pendingPlaybackExportFormat
        pendingPlaybackExportFormat = null
        if (uri != null && format != null) exportPlayback(format, uri)
    }
    val playbackZipExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(APPLICATION_BACKUP_ZIP_MIME)
    ) { uri ->
        val format = pendingPlaybackExportFormat
        pendingPlaybackExportFormat = null
        if (uri != null && format != null) exportPlayback(format, uri)
    }
    val settingsImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            pendingImportRoot?.let { cleanupApplicationBackupAssets(context, it) }
            pendingImportRoot = null
            return@rememberLauncherForActivityResult
        }
        backupScope.launch {
            runCatching {
                val root = withContext(Dispatchers.IO) {
                    val tempFile = runCatching { copyAndValidateApplicationBackupUri(context, uri) }
                        .getOrElse { error(context.getString(R.string.settings_backup_read_failed)) }
                    try {
                        readApplicationBackupFile(context, tempFile)
                    } finally {
                        tempFile.delete()
                    }
                }
                // Prism Music exports are listening-history only; app-data restore expects Halcyon JSON.
                if (root.has("sessions") && !root.has("settings") && !root.has("playlists") && !root.has("playback")) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(R.string.settings_backup_restore_wrong_type), Toast.LENGTH_LONG).show()
                    }
                    return@runCatching
                }
                pendingImportSource = BackupImportSource.LocalFile
                pendingImportRoot = root
                importTypeSelection = root.availableBackupTypes()
                showImportTypeSheet = true
            }.onFailure {
                Toast.makeText(context, context.getString(R.string.settings_backup_restore_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun performRestore(
        root: JSONObject,
        selectedTypes: Set<BackupType>,
        source: BackupImportSource,
        restoreSettings: Boolean,
        onFinished: () -> Unit
    ) {
        backupScope.launch {
            runCatching {
                restoreApplicationBackup(context, root, selectedTypes, restoreSettings)
            }.onSuccess {
                val successMessage = when (source) {
                    BackupImportSource.LocalFile -> R.string.settings_backup_restore_success
                                    }
                Toast.makeText(context, context.getString(successMessage), Toast.LENGTH_SHORT).show()
                pendingImportRoot = null
                onFinished()
            }.onFailure {
                val failureMessage = when (source) {
                    BackupImportSource.LocalFile -> R.string.settings_backup_restore_failed
                                    }
                Toast.makeText(context, context.getString(failureMessage), Toast.LENGTH_SHORT).show()
                onFinished()
            }
        }
    }
    fun restoreSelectedTypes(
        root: JSONObject,
        selectedTypes: Set<BackupType>,
        source: BackupImportSource,
        onFinished: () -> Unit = {}
    ) {
        backupScope.launch {
            // Compare the backup's settings with this version before writing anything; a failed
            // check never blocks the restore.
            val report = runCatching {
                withContext(Dispatchers.Default) {
                    checkBackupSettingsCompatibility(
                        root = root,
                        selectedTypes = selectedTypes,
                        currentSchema = settingsManager.restorableSettingsSchema(),
                        currentVersionName = BuildConfig.VERSION_NAME
                    )
                }
            }.onFailure { Log.w(TAG, "Backup compatibility check failed", it) }.getOrNull()
            if (report != null && report.shouldWarn) {
                pendingCompatibilityRestore = PendingCompatibilityRestore(
                    root = root,
                    selectedTypes = selectedTypes,
                    source = source,
                    onFinished = onFinished,
                    report = report
                )
            } else {
                performRestore(root, selectedTypes, source, restoreSettings = true, onFinished = onFinished)
            }
        }
    }


    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        EllaSmallTopAppBar(
            modifier = Modifier.zIndex(1f),
            backdrop = settingsBackdrop,
            enableProgressiveBlur = true,
            title = stringResource(R.string.settings_backup),
            color = Color.Transparent,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = GlassChevronBackwardIcon,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(settingsBackdrop)
                .verticalScroll(rememberSettingsScrollState("settings_backup"))
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(64.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()))
            SmallTitle(text = stringResource(R.string.settings_backup_settings_section))

            SettingsCardGroup(highlight = highlightKey == "backup_settings") {
                Column {
                    SettingsFocusAnchor(active = highlightKey == "backup_settings") {
                        // search-anchor:start
                        SettingsSearchAnchor(R.string.settings_backup_export_settings_title) {
                        ArrowPreference(
                            title = stringResource(R.string.settings_backup_export_settings_title),
                            summary = stringResource(R.string.settings_backup_export_settings_summary),
                            onClick = {
                                showExportTypeSheet = true
                            }
                        )
                        } // search-anchor:end
                        // search-anchor:start
                        SettingsSearchAnchor(R.string.settings_backup_restore_settings_title) {
                        ArrowPreference(
                            title = stringResource(R.string.settings_backup_restore_settings_title),
                            summary = stringResource(R.string.settings_backup_restore_settings_summary),
                            onClick = {
                                pendingImportRoot?.let { cleanupApplicationBackupAssets(context, it) }
                                pendingImportRoot = null
                                settingsImportLauncher.launch(arrayOf(APPLICATION_BACKUP_ZIP_MIME, "application/json", "text/json", "text/*"))
                            }
                        )
                        } // search-anchor:end
                    }
                }
            }
        }
    }

    BackupTypeSelectionSheet(
        show = showExportTypeSheet,
        title = stringResource(R.string.settings_backup_export_type_title),
        confirmText = stringResource(R.string.common_export),
        onDismiss = { showExportTypeSheet = false },
        initialSelected = exportTypeSelection,
        onConfirm = { selectedTypes ->
            exportTypeSelection = selectedTypes
            exportArchiveToDownload(selectedTypes)
        }
    )

    StorageWritePermissionDialog(
        show = showExportWritePermissionDialog,
        onDismiss = {
            showExportWritePermissionDialog = false
            pendingExportForPermission = null
        },
        onRequest = {
            showExportWritePermissionDialog = false
            requestExportWritePermission()
        }
    )

    BackupTypeSelectionSheet(
        show = showImportTypeSheet,
        title = stringResource(R.string.settings_backup_import_type_title),
        confirmText = stringResource(R.string.common_import),
        onDismiss = {
            showImportTypeSheet = false
            pendingImportRoot?.let { cleanupApplicationBackupAssets(context, it) }
            pendingImportRoot = null
                        pendingImportSource = BackupImportSource.LocalFile
        },
        initialSelected = importTypeSelection,
        availableTypes = pendingImportRoot?.availableBackupTypes().orEmpty(),
        onConfirm = { selectedTypes ->
            importTypeSelection = selectedTypes
            val root = pendingImportRoot
            val source = pendingImportSource
            pendingImportRoot = null
            pendingImportSource = BackupImportSource.LocalFile
            if (root != null) {
                restoreSelectedTypes(root, selectedTypes, source) {
                }
            }
        }
    )

    val compatibilityRestore = pendingCompatibilityRestore
    BackupCompatibilityDialog(
        report = compatibilityRestore?.report,
        onReconfigure = {
            pendingCompatibilityRestore = null
            compatibilityRestore?.let {
                performRestore(it.root, it.selectedTypes, it.source, restoreSettings = false, onFinished = it.onFinished)
            }
        },
        onRestoreAnyway = {
            pendingCompatibilityRestore = null
            compatibilityRestore?.let {
                performRestore(it.root, it.selectedTypes, it.source, restoreSettings = true, onFinished = it.onFinished)
            }
        },
        onDismiss = {
            pendingCompatibilityRestore = null
            compatibilityRestore?.let {
                cleanupApplicationBackupAssets(context, it.root)
                it.onFinished()
            }
        }
    )


}

private fun transferErrorMessage(error: Throwable): String {
    val messages = buildList {
        var current: Throwable? = error
        while (current != null && size < 3) {
            current.message
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?.let(::add)
            current = current.cause
        }
    }.distinct()
    return messages.joinToString("; ")
        .ifBlank { error::class.java.simpleName }
}

private enum class BackupImportSource {
    LocalFile
}

/** A restore held back until the user answers the backup compatibility dialog. */
private class PendingCompatibilityRestore(
    val root: JSONObject,
    val selectedTypes: Set<BackupType>,
    val source: BackupImportSource,
    val onFinished: () -> Unit,
    val report: SettingsBackupCompatibilityReport
)
