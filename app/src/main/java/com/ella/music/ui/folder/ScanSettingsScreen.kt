package com.ella.music.ui.folder

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ella.music.data.AllFilesAccess
import com.ella.music.data.FileNameParseMode
import com.ella.music.data.SettingsManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.storage.SafLocations
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.ScanRefreshIconButton
import com.ella.music.ui.components.ellaPageBackground
import com.ella.music.ui.settings.rememberSettingsLazyListState
import com.ella.music.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import com.ella.music.ui.components.GlassChevronBackwardIcon
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

@Composable
fun ScanSettingsScreen(
    mainViewModel: MainViewModel,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    highlightKey: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isScanning by mainViewModel.isScanning.collectAsState()
    val scanProgress by mainViewModel.scanProgress.collectAsState()
    val scanIncludeFolders by mainViewModel.settingsManager.scanIncludeFolders.collectAsState(initial = "")
    val scanExcludeFolders by mainViewModel.settingsManager.scanExcludeFolders.collectAsState(initial = "")
    val useAndroidMediaLibrary by mainViewModel.settingsManager.useAndroidMediaLibrary.collectAsState(initial = true)
    val fullTagSearchEnabled by mainViewModel.settingsManager.fullTagSearchEnabled.collectAsState(initial = true)
    val pullRefreshScanEnabled by mainViewModel.settingsManager.libraryPullRefreshScan
        .collectAsState(initial = SettingsManager.DEFAULT_LIBRARY_PULL_REFRESH_SCAN)
    val usbMountAutoScanEnabled by mainViewModel.settingsManager.libraryUsbMountAutoScan
        .collectAsState(initial = SettingsManager.DEFAULT_LIBRARY_USB_MOUNT_AUTO_SCAN)
    val fileNameParseMode by mainViewModel.settingsManager.fileNameParseMode
        .collectAsState(initial = FileNameParseMode.ARTIST_FIRST)
    var allFilesAccessGranted by remember { mutableStateOf(AllFilesAccess.isGranted(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    // SAF 授权可能被用户在系统设置里撤销，回到页面时重新校验一次。
    var safPermissionCheckToken by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allFilesAccessGranted = AllFilesAccess.isGranted(context)
                safPermissionCheckToken++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        allFilesAccessGranted = AllFilesAccess.isGranted(context)
    }
    val savedFolders = remember(scanIncludeFolders) { scanIncludeFolders.toFolderSettingList() }
    val blockedFolders = remember(scanExcludeFolders) { scanExcludeFolders.toFolderSettingList() }
    val blockedFolderKeys = remember(blockedFolders) {
        blockedFolders.map { it.normalizeFolderPath().lowercase(Locale.ROOT) }.toSet()
    }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var confirmForceFullRescan by remember { mutableStateOf(false) }
    var pendingRemoveScanFolder by remember { mutableStateOf<String?>(null) }
    var pendingRemoveUsbUri by remember { mutableStateOf<String?>(null) }
    // 正在被「重新选择」替换的失效 URI。
    var pendingReselectUri by remember { mutableStateOf<String?>(null) }

    // 读原始存储值：已失效的授权也要列出来，才能提示用户重新选择。
    val usbFolderUrisRaw by mainViewModel.settingsManager.usbFolderUrisStored.collectAsState(initial = "")
    val usbFolderUris = remember(usbFolderUrisRaw) {
        usbFolderUrisRaw.split('\n').map { it.trim() }.filter { it.isNotBlank() }
    }
    var authorizedUsbUris by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(usbFolderUris, safPermissionCheckToken) {
        val authorized = withContext(Dispatchers.IO) {
            SafLocations.filterAuthorizedStrings(context, usbFolderUris)
        }
        authorizedUsbUris = authorized.toSet()
    }
    val listState = rememberSettingsLazyListState("settings_scan")

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) {
            // 用户取消选择：放弃这次「重新授权」，列表保持原样。
            pendingReselectUri = null
            return@rememberLauncherForActivityResult
        }
        val readOnly = Intent.FLAG_GRANT_READ_URI_PERMISSION
        val readWrite = readOnly or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        // 部分车机 ROM 的 DocumentsProvider 会静默忽略取授权请求（不抛异常），
        // 所以必须回查 persistedUriPermissions 才能确认持久授权真的拿到了。
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(uri, readWrite)
        }.recoverCatching {
            context.contentResolver.takePersistableUriPermission(uri, readOnly)
        }.isSuccess && SafLocations.isAuthorized(context, uri)
        val folderPath = uri.toPrimaryStoragePath()
        if (folderPath == null) {
            // Non-primary storage (e.g. USB drive) -- store the SAF URI instead
            val reselectTarget = pendingReselectUri
            pendingReselectUri = null
            scope.launch {
                mainViewModel.settingsManager.setUseAndroidMediaLibrary(false)
                if (reselectTarget != null) {
                    mainViewModel.settingsManager.replaceUsbFolderUri(reselectTarget, uri.toString())
                } else {
                    // 同一目录只保留一条：重新授权后旧记录（授权对象可能不同）会被替换。
                    mainViewModel.settingsManager.upsertUsbFolderUri(uri.toString())
                }
                mainViewModel.scanMusic()
            }
            Toast.makeText(
                context,
                if (persisted) R.string.folder_usb_added else R.string.folder_usb_auth_failed,
                Toast.LENGTH_SHORT
            ).show()
        } else {
            pendingReselectUri = null
            scope.launch {
                mainViewModel.settingsManager.setUseAndroidMediaLibrary(false)
                mainViewModel.settingsManager.setScanIncludeFolders(
                    (savedFolders + folderPath).distinct().joinToString("；")
                )
                mainViewModel.scanMusic()
            }
        }
    }

    val pageBackground = ellaPageBackground()
    val folderBackdrop = rememberLayerBackdrop()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        EllaSmallTopAppBar(
            backdrop = folderBackdrop,
            title = stringResource(R.string.folder_scan_settings),
            color = pageBackground,
            navigationIcon = {
                if (showBackButton) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = GlassChevronBackwardIcon,
                            contentDescription = stringResource(R.string.common_back),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            titleStartPadding = if (showBackButton) 64.dp else 20.dp,
            actions = {
                ScanRefreshIconButton(
                    enabled = !isScanning,
                    onScan = { mainViewModel.scanMusic() },
                    contentDescription = stringResource(R.string.folder_full_scan)
                )
                IconButton(onClick = { folderPicker.launch(null) }) {
                    Icon(
                        imageVector = MiuixIcons.Regular.Add,
                        contentDescription = stringResource(R.string.folder_add_custom_directory),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().layerBackdrop(folderBackdrop),
            contentPadding = PaddingValues(bottom = 120.dp)
        ) {
            if (isScanning) {
                item { ScanStatusCard(scanProgress = scanProgress) }
            }

            item {
                MediaSourceModeCard(
                    useAndroidMediaLibrary = useAndroidMediaLibrary,
                    fullTagSearchEnabled = fullTagSearchEnabled,
                    fileNameParseMode = fileNameParseMode,
                    customFolderCount = savedFolders.size,
                    allFilesAccessGranted = allFilesAccessGranted,
                    highlight = highlightKey == "scan_media_source",
                    onUseAndroidMediaLibraryChange = { enabled ->
                        scope.launch {
                            mainViewModel.settingsManager.setUseAndroidMediaLibrary(enabled)
                            mainViewModel.scanMusic()
                        }
                    },
                    onFullTagSearchEnabledChange = { enabled ->
                        scope.launch {
                            mainViewModel.settingsManager.setFullTagSearchEnabled(enabled)
                            if (!enabled) {
                                mainViewModel.settingsManager.setUseAndroidMediaLibrary(true)
                                mainViewModel.clearLibrarySnapshotCache()
                            }
                            mainViewModel.scanMusic()
                        }
                    },
                    onFileNameParseModeChange = { mode ->
                        // 解析顺序变了，歌手 / 歌名需要重新归类：
                        // 作废按旧顺序归类出来的缓存后再重扫。
                        mainViewModel.setFileNameParseMode(mode)
                    },
                    onAllFilesAccessClick = {
                        // 车机 ROM 常没有「所有文件访问」设置页，逐级降级；
                        // 全部失败时退回 SAF 目录授权（不依赖该权限也能扫 U 盘）。
                        val launched = AllFilesAccess.settingsIntents(context).any { intent ->
                            runCatching { allFilesAccessLauncher.launch(intent) }.isSuccess
                        }
                        if (!launched) {
                            folderPicker.launch(null)
                        }
                    },
                    onForceFullRescan = { confirmForceFullRescan = true },
                    pullRefreshScanEnabled = pullRefreshScanEnabled,
                    usbMountAutoScanEnabled = usbMountAutoScanEnabled,
                    onPullRefreshScanChange = { enabled ->
                        scope.launch { mainViewModel.settingsManager.setLibraryPullRefreshScan(enabled) }
                    },
                    onUsbMountAutoScanChange = { enabled ->
                        scope.launch { mainViewModel.settingsManager.setLibraryUsbMountAutoScan(enabled) }
                    },
                    onIncrementalScan = { mainViewModel.scanMusic() }
                )
            }

            item {
                SavedScanFoldersCard(
                    folders = savedFolders,
                    hiddenFolders = blockedFolderKeys,
                    highlight = highlightKey == "scan_folders",
                    onVisibilityChange = { folderPath, visible ->
                        // Save the selection atomically, then let the user choose Scan or Force
                        // rescan. Leaving/recreating this page must not schedule another scan.
                        scope.launch {
                            val normalizedPath = folderPath.normalizeFolderPath()
                            mainViewModel.settingsManager.updateScanExcludeFolders { current ->
                                val currentBlocked = current.toFolderSettingList()
                                val nextBlockedFolders = if (visible) {
                                    currentBlocked.filterNot {
                                        it.normalizeFolderPath().equals(normalizedPath, ignoreCase = true)
                                    }
                                } else {
                                    (currentBlocked + normalizedPath).distinctBy {
                                        it.normalizeFolderPath().lowercase(Locale.ROOT)
                                    }
                                }
                                nextBlockedFolders.joinToString("；")
                            }
                            Toast.makeText(
                                context,
                                if (visible) R.string.scan_folder_added else R.string.scan_folder_unselected,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onRemove = { folderPath ->
                        pendingRemoveScanFolder = folderPath
                    },
                    scanEnabled = !isScanning,
                    onScan = { mainViewModel.scanMusic() }
                )
            }

            item {
                BlockedFoldersEntryCard(
                    count = blockedFolders.size,
                    highlight = highlightKey == "scan_blocked_folders",
                    onClick = { showBlockedDialog = true }
                )
            }

            // 常驻显示：没有「所有文件访问」权限时，SAF 目录授权是扫 U 盘的唯一入口。
            item {
                UsbFoldersCard(
                    usbFolderUris = usbFolderUris.map { UsbFolderEntry(it, it in authorizedUsbUris) },
                    highlight = highlightKey == "scan_usb_folders",
                    onRemove = { uri -> pendingRemoveUsbUri = uri },
                    onReselect = { uri ->
                        pendingReselectUri = uri
                        folderPicker.launch(null)
                    },
                    onAdd = { folderPicker.launch(null) },
                    scanEnabled = !isScanning,
                    onScan = { mainViewModel.scanMusic() }
                )
            }
        }

        if (confirmForceFullRescan) {
            ConfirmDangerDialog(
                show = true,
                title = stringResource(R.string.folder_force_full_rescan),
                message = stringResource(R.string.folder_force_full_rescan_confirm),
                confirmText = stringResource(R.string.folder_full_scan),
                onDismiss = { confirmForceFullRescan = false },
                onConfirm = {
                    confirmForceFullRescan = false
                    mainViewModel.fullRescanMusic()
                }
            )
        }

        if (showBlockedDialog) {
            BlockedFoldersDialog(
                folders = blockedFolders,
                onDismiss = { showBlockedDialog = false },
                onRemove = { folderPath ->
                    scope.launch {
                        mainViewModel.settingsManager.setScanExcludeFolders(
                            blockedFolders.filterNot { it == folderPath }.joinToString("；")
                        )
                        mainViewModel.scanMusic()
                    }
                },
                onClear = {
                    scope.launch {
                        mainViewModel.settingsManager.setScanExcludeFolders("")
                        mainViewModel.scanMusic()
                    }
                    showBlockedDialog = false
                },
                onAdd = { path ->
                    val normalizedPath = path.normalizeFolderPath()
                    scope.launch {
                        mainViewModel.settingsManager.updateScanExcludeFolders { current ->
                            (current.toFolderSettingList() + normalizedPath)
                                .distinctBy { it.normalizeFolderPath().lowercase(Locale.ROOT) }
                                .joinToString("；")
                        }
                        mainViewModel.scanMusic()
                    }
                    Toast.makeText(context, R.string.scan_folder_unselected, Toast.LENGTH_SHORT).show()
                }
            )
        }

        pendingRemoveScanFolder?.let { folderPath ->
            ConfirmDangerDialog(
                show = true,
                title = stringResource(R.string.folder_remove_scan_folder_title),
                message = stringResource(R.string.folder_remove_scan_folder_message, folderPath),
                confirmText = stringResource(R.string.common_remove),
                onDismiss = { pendingRemoveScanFolder = null },
                onConfirm = {
                    scope.launch {
                        val normalizedPath = folderPath.normalizeFolderPath()
                        mainViewModel.settingsManager.setScanIncludeFolders(
                            savedFolders.filterNot {
                                it.normalizeFolderPath().equals(normalizedPath, ignoreCase = true)
                            }.joinToString("；")
                        )
                        mainViewModel.settingsManager.setScanExcludeFolders(
                            blockedFolders.filterNot {
                                it.normalizeFolderPath().equals(normalizedPath, ignoreCase = true)
                            }.joinToString("；")
                        )
                        // Removing a directory only saves the selection, exactly like the row
                        // checkbox: the library is not rescanned behind the user's back. Press the
                        // scan button in this card (or pull to refresh) when the change should apply.
                        Toast.makeText(context, R.string.scan_folder_removed, Toast.LENGTH_SHORT).show()
                    }
                    pendingRemoveScanFolder = null
                }
            )
        }

        pendingRemoveUsbUri?.let { uri ->
            ConfirmDangerDialog(
                show = true,
                title = stringResource(R.string.folder_remove_usb_folder_title),
                message = stringResource(R.string.folder_remove_usb_folder_message),
                confirmText = stringResource(R.string.common_remove),
                onDismiss = { pendingRemoveUsbUri = null },
                onConfirm = {
                    scope.launch {
                        mainViewModel.settingsManager.removeUsbFolderUri(uri)
                    }
                    Toast.makeText(context, R.string.folder_usb_removed, Toast.LENGTH_SHORT).show()
                    pendingRemoveUsbUri = null
                }
            )
        }
    }
}

internal fun Uri.toPrimaryStoragePath(): String? {
    val documentId = runCatching { DocumentsContract.getTreeDocumentId(this) }.getOrNull() ?: return null
    val parts = documentId.split(':', limit = 2)
    val volume = parts.firstOrNull().orEmpty()
    val path = parts.getOrNull(1).orEmpty().trim('/')
    return when {
        volume.equals("primary", ignoreCase = true) && path.isBlank() -> "/storage/emulated/0"
        volume.equals("primary", ignoreCase = true) -> "/storage/emulated/0/$path"
        else -> null
    }
}
