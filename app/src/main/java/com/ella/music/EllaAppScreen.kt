package com.ella.music

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.ella.music.ui.display.LocalDisplaySettings
import com.ella.music.ui.exitAppCompletely
import com.ella.music.ui.exitByDoubleEdgeSwipe
import com.ella.music.ui.player.PlayerMorphState
import com.ella.music.ui.player.rememberThrottledPlayerPositionState
import com.ella.music.ui.player.LocalPlayerMorphSurface
import com.ella.music.ui.player.LocalPlayerMorph
import com.ella.music.ui.player.playerMorphSurface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.ella.music.data.AllFilesAccess
import com.ella.music.data.BottomBarGlassEffect
import com.ella.music.data.BottomBarStyle
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.repository.MusicScanSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import com.ella.music.ui.components.BottomBarLiquidGlassConfig
import com.ella.music.ui.about.aboutCardBlendColors
import com.ella.music.ui.components.LocalSettingsCardFrosting
import com.ella.music.ui.components.SettingsCardFrosting
import com.ella.music.ui.components.LocalBottomBarHeight
import com.ella.music.ui.components.LocalSharedAppBackgroundVisible
import com.ella.music.ui.components.LocalBackdrop
import com.ella.music.ui.components.SafeCoverImage
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import com.ella.music.ui.components.TagEditorEditTracker
import com.ella.music.ui.navigation.AppNavigation
import com.ella.music.ui.navigation.EXTRA_SHORTCUT_ROUTE
import com.ella.music.ui.navigation.LocalAppNavigator
import com.ella.music.ui.navigation.LocalNavigationPageBackground
import com.ella.music.ui.navigation.rememberNavigationPageBackground
import com.ella.music.ui.navigation.recordNavigationPageBackground
import com.ella.music.ui.navigation.Screen
import com.ella.music.ui.player.PlayerScreen
import com.ella.music.ui.settings.BackupType
import com.ella.music.ui.settings.hasPortableBackupAssets
import com.ella.music.ui.search.LocalLibrarySearchDockState
import com.ella.music.ui.search.rememberLibrarySearchDockState
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import top.yukonga.miuix.kmp.blur.layerBackdrop as layerMiuixBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop as rememberMiuixLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun EllaApp(
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    isDarkTheme: Boolean,
    televisionFocusRequester: FocusRequester? = null
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val initialIslandHome = remember {
        activity?.intent?.action == MainActivity.ACTION_OPEN_HOME_FROM_ISLAND
    }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val navigationRoute = resolvedCurrentRoute(
        destinationRoute = navBackStackEntry?.destination?.route,
        fromDock = navBackStackEntry?.arguments?.let { args ->
            if (args.containsKey("fromDock")) args.getBoolean("fromDock") else null
        },
        metadataCategoryType = navBackStackEntry?.arguments?.getString("type")
    )
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settingsManager = remember { SettingsManager.getInstance(context) }
    // MainActivity has already primed DataStore before this composition. Read the settings that
    // shape the root surface once so the first visible frame uses the saved dock, wallpaper and
    // mini-player configuration instead of briefly drawing their defaults.
    val initialUiSettings = remember(settingsManager) {
        runBlocking(Dispatchers.IO) {
            EllaInitialUiSettings(
                miniPlayerCoverRotation = settingsManager.miniPlayerCoverRotation.first(),
                miniPlayerRightButton = settingsManager.miniPlayerRightButton.first(),
                miniPlayerSwipeToOpenPlayer = settingsManager.miniPlayerSwipeToOpenPlayer.first(),
                bottomBarStyle = settingsManager.bottomBarStyle.first(),
                bottomBarGlassEffect = settingsManager.bottomBarGlassEffect.first(),
                bottomBarCornerRadius = settingsManager.bottomBarCornerRadius.first(),
                bottomBarLiquidBlurRadius = settingsManager.bottomBarLiquidBlurRadius.first(),
                bottomBarLiquidRefractionHeight = settingsManager.bottomBarLiquidRefractionHeight.first(),
                bottomBarLiquidRefractionAmount = settingsManager.bottomBarLiquidRefractionAmount.first(),
                bottomBarLiquidChromaticAberration = settingsManager.bottomBarLiquidChromaticAberration.first(),
                bottomDockItems = settingsManager.bottomDockItems.first(),
                bottomDockStartupItem = settingsManager.bottomDockStartupItem.first(),
                startupOpenPlayer = settingsManager.startupOpenPlayer.first()
            )
        }
    }
    val mainPageCatalog = bottomDockTabCatalog()
    val mainPageState = rememberMainPageState(
        if (initialIslandHome) Screen.Home.route else
            mainPageCatalog[initialUiSettings.bottomDockStartupItem.takeIf { it in initialUiSettings.bottomDockItems }]?.route ?: Screen.Home.route
    )
    DisposableEffect(navController, mainPageState) {
        MainPageNavigation.register(navController, mainPageState)
        onDispose { MainPageNavigation.unregister(navController) }
    }
    val currentRoute = if (navigationRoute == MAIN_PAGES_ROUTE) mainPageState.selectedRoute else navigationRoute
    val scope = rememberCoroutineScope()
    val pendingAppUpgradeNotice by com.ella.music.data.AppUpgradeNotice.pending.collectAsState()
    // 日志抓取进行中：全局左下角红字提示（车机需求 P1）。
    val logCaptureOn by com.ella.music.data.AppLogcatCollector.enabled.collectAsState()
    var logCaptureTick by remember { mutableStateOf(0) }
    LaunchedEffect(logCaptureOn) {
        if (!logCaptureOn) return@LaunchedEffect
        while (true) {
            logCaptureTick++
            kotlinx.coroutines.delay(1000)
        }
    }
    val logCaptureRunning = logCaptureOn && com.ella.music.data.AppLogcatCollector.isRunning
    // 右边缘双滑退出的提示：第一次滑动后浮出，提示"再滑一次退出"。
    var exitSwipeHintVisible by remember { mutableStateOf(false) }
    LaunchedEffect(exitSwipeHintVisible) {
        if (!exitSwipeHintVisible) return@LaunchedEffect
        kotlinx.coroutines.delay(2600)
        exitSwipeHintVisible = false
    }
    // 车机：主界面上「从右边缘滑一次回桌面」与「连续滑两次完全退出」的约定打架。
    // 这里用根节点上优先级最低的 BackHandler 兜住系统返回：
    // 内层页面自己注册的返回处理后注册、优先级更高，完全不受影响；
    // 主界面收到返回只弹提示、不退出，真正退出只认右边缘连续滑两次。
    BackHandler(enabled = true) {
        exitSwipeHintVisible = true
    }
    val mainActivity = context as? MainActivity
    val launchIntent = remember { activity?.intent }
    val currentProcessingIntent = remember { mutableStateOf(launchIntent) }
    DisposableEffect(mainActivity) {
        mainActivity?.onNewIntentCallback = { intent -> currentProcessingIntent.value = intent }
        onDispose { mainActivity?.onNewIntentCallback = null }
    }
    // 打开应用自动进入播放界面 (设置 → 底部导航 → 启动页): the now-playing surface is part of the very
    // first frame, exactly like a media-notification tap, so a cold start lands on the player
    // instead of Home. The preference is read before composition, so no open animation runs at boot.
    val startupPlayerOpen = initialUiSettings.startupOpenPlayer && !initialIslandHome
    var showPlayerOverlay by remember { mutableStateOf(startupPlayerOpen) }
    // 帧统计按页面归类：车机没有 ADB，诊断包里要能一眼看出「哪一页慢」。
    LaunchedEffect(showPlayerOverlay) {
        com.ella.music.ui.UiPerfMonitor.sampler.currentScene =
            if (showPlayerOverlay) "播放页" else "主界面"
        // 跳转首帧埋点：按钮点了之后，画面多久才真的动起来。
        com.ella.music.ui.UiPerfMonitor.sampler.noteNavigation(
            if (showPlayerOverlay) "打开播放页" else "关闭播放页"
        )
    }
    // 快捷方式 / 深链打开播放器时，冷启动的导航状态恢复会再触发一次路由变化；
    // 记下打开时刻，让「路由变化就收起播放器」的逻辑在这段时间内不要把它关掉。
    var playerOpenRequestedAt by remember { mutableStateOf(0L) }
    var playerDismissProgress by remember { mutableFloatStateOf(0f) }
    var playerOverlayOpenToken by remember { mutableIntStateOf(0) }
    var snapPlayerOverlay by remember { mutableStateOf(startupPlayerOpen) }
    suspend fun openPlaybackSource() {
        // The queue occurrence carries the authoritative source. A song can occur more than
        // once in the queue, and the bridge's process-wide fallback may still point at an older
        // occurrence. Respect an explicit empty source instead of jumping to that stale route.
        val activeSong = playerViewModel.currentSong.value
        val source = if (activeSong?.playbackSourceKey != null) {
            activeSong.playbackSourceKey
                .takeIf(com.ella.music.data.PlaybackSourceNavigation::isNavigableSourceKey)
        } else {
            com.ella.music.data.PlaybackSourceNavigation.resolvedSourceKey(
                activeSong?.playlistIdentityKey()
            )
                ?: playerViewModel.playbackSourceKey.value
                ?.takeIf(com.ella.music.data.PlaybackSourceNavigation::isNavigableSourceKey)
                ?: com.ella.music.data.PlaybackSourceNavigation.resolvedSourceKey()
        }
        val route = playbackSourceRoute(source) ?: return
        val entry = navController.currentBackStackEntry
        val activeRoute = resolvedCurrentRoute(
            destinationRoute = entry?.destination?.route,
            fromDock = entry?.arguments?.let { args ->
                if (args.containsKey("fromDock")) args.getBoolean("fromDock") else null
            },
            metadataCategoryType = entry?.arguments?.getString("type")
        )
        // Inside the main pager a tab switch keeps the `main_pages` entry — the pager's
        // selected route is the effective destination. Waiting on the back-stack entry
        // alone would stall the locate request for the whole timeout (#756).
        val effectiveDestinationRoute = {
            val current = navController.currentBackStackEntry
            if (current?.destination?.route == MAIN_PAGES_ROUTE) mainPageState.selectedRoute
            else current?.destination?.route
        }
        val alreadyThere = isAtPlaybackSourceRoute(
            destinationRoute = effectiveDestinationRoute(),
            argument = { name -> entry?.arguments.navArgument(name) },
            target = route
        )
        if (!alreadyThere) {
            navController.navigatePlaybackSourceRoute(
                route = route,
                currentRoute = activeRoute
            )
        }
        withTimeoutOrNull(1_200L) {
            snapshotFlow { effectiveDestinationRoute() to navController.currentBackStackEntry }
                .first { (destination, current) ->
                    isAtPlaybackSourceRoute(
                        destinationRoute = destination,
                        argument = { name -> current?.arguments.navArgument(name) },
                        target = route
                    )
                }
        }
        snapPlayerOverlay = true
        showPlayerOverlay = false
        playerDismissProgress = 0f
        delay(48L)
        playerViewModel.requestLocateCurrentSong()
        delay(360L)
        playerViewModel.requestLocateCurrentSong()
    }
    LaunchedEffect(navController) {
        com.ella.music.data.PlaybackSourceNavigation.requests.collect {
            openPlaybackSource()
        }
    }
    val currentRouteIdentity = if (navigationRoute == MAIN_PAGES_ROUTE) mainPageIdentity(mainPageState.selectedRoute) else navRouteIdentity(
        destinationRoute = navBackStackEntry?.destination?.route,
        argument = { name -> navBackStackEntry?.arguments.navArgument(name) }
    )
    var returnToPlayerRoute by remember { mutableStateOf<String?>(null) }
    var returnToPlayerEntryId by remember { mutableStateOf<String?>(null) }
    val previousRouteIdentity = remember(navBackStackEntry, mainPageState.selectedRoute) {
        val previous = navController.previousBackStackEntry
        if (previous?.destination?.route == MAIN_PAGES_ROUTE) mainPageIdentity(mainPageState.selectedRoute) else navRouteIdentity(
            destinationRoute = previous?.destination?.route,
            argument = { name -> previous?.arguments.navArgument(name) }
        )
    }
    val restorePlayerOnBack = shouldRestorePlayerOnBack(returnToPlayerRoute, previousRouteIdentity)
    // Predictive back support was removed. Use a regular BackHandler so restore-to-player
    // and stack pops stay reliable.
    BackHandler(enabled = restorePlayerOnBack) {
        snapPlayerOverlay = true
        showPlayerOverlay = true
        playerDismissProgress = 0f
        navController.popBackStack()
    }
    // 路由跳转首帧埋点：点侧栏/底栏切页后多久出画面。
    LaunchedEffect(currentRouteIdentity) {
        com.ella.music.ui.UiPerfMonitor.sampler.noteNavigation("切换页面 " + currentRouteIdentity)
    }
    LaunchedEffect(currentRouteIdentity, navBackStackEntry?.id) {
        val saved = returnToPlayerRoute ?: return@LaunchedEffect
        if (currentRouteIdentity == saved && navBackStackEntry?.id == returnToPlayerEntryId) {
            returnToPlayerRoute = null
            returnToPlayerEntryId = null
            playerDismissProgress = 0f
            // Snap the resident overlay back instead of playing the open animation.
            // Animating made returning from artist/album/lyrics feel like a close + reopen (#469).
            snapPlayerOverlay = true
            showPlayerOverlay = true
        } else if (showPlayerOverlay) {
            val openedAt = playerOpenRequestedAt
            if (openedAt > 0L && android.os.SystemClock.uptimeMillis() - openedAt < 1500L) {
                // A shortcut / deep link just opened the player; the cold start nav restore
                // that follows must not close it again.
                return@LaunchedEffect
            }
            // Wait until the destination has painted. Hiding on the same frame as the
            // route change flashes Home under the overlay (#495, #564). This also covers
            // pushing an identical destination: same identity, different entry id (#761).
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            snapPlayerOverlay = true
            showPlayerOverlay = false
            playerDismissProgress = 0f
        }
    }
    // Keep the player surface resident in the composition tree once it has been opened, and
    // Drive the surface/artwork morph instead of adding/removing the whole
    // (very heavy) PlayerScreen each time. This removes the first-composition cost that used
    // to land on the slide-in animation frames and caused a stutter on every open.
    var playerEverShown by remember { mutableStateOf(startupPlayerOpen) }
    val playerResident = showPlayerOverlay || playerEverShown
    // 0f = expanded player, 1f = collapsed mini-player.
    val playerOpenAnim = remember {
        Animatable(if (startupPlayerOpen) 0f else 1f)
    }
    val playerMorph = remember { PlayerMorphState {
        if (!showPlayerOverlay && snapPlayerOverlay) 0f
        else (1f - playerOpenAnim.value) * (1f - playerDismissProgress)
    } }
    playerMorph.onOpeningStart = {
        playerEverShown = true
        playerDismissProgress = 0f
        playerOverlayOpenToken++
    }
    playerMorph.onOpeningComplete = {
        snapPlayerOverlay = true
        showPlayerOverlay = true
    }
    LaunchedEffect(showPlayerOverlay) {
        if (showPlayerOverlay) playerEverShown = true
        val target = if (showPlayerOverlay) 0f else 1f
        if (snapPlayerOverlay) {
            playerOpenAnim.snapTo(target)
            playerMorph.openingProgress = null
            snapPlayerOverlay = false
        } else {
            playerOpenAnim.animateTo(
                targetValue = target,
                animationSpec = tween(
                    // 进播放页是覆盖层开启动画，不是 NavHost 路由过渡。
                    // 这段时间内要重画整个封面与布局，车机 8 核上相当贵：
                    // 320ms 的滚动会把进页前的帧率拉低，因此改为 240ms。
                    durationMillis = if (showPlayerOverlay) 240 else 200,
                    easing = if (showPlayerOverlay) {
                        CubicBezierEasing(0.20f, 0.95f, 0.22f, 1f)
                    } else {
                        CubicBezierEasing(0.35f, 0f, 0.65f, 1f)
                    }
                )
            )
        }
    }
    val openingPlayer by remember { androidx.compose.runtime.derivedStateOf { playerMorph.openingProgress != null } }
    val isPlayerVisible = showPlayerOverlay || openingPlayer || currentRoute == Screen.Player.route
    val showLyrics by playerViewModel.showLyrics.collectAsState()
    var appInForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> appInForeground = true
                Lifecycle.Event.ON_STOP -> appInForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val libraryCacheLoaded by mainViewModel.libraryCacheLoaded.collectAsState()
    val isScanning by mainViewModel.isScanning.collectAsState()

    // #200: a single scan — or a burst of quick back-to-back scans (e.g. after toggling several
    // folders) — should show the "scanning" / "scan finished" toasts at most once each, not once per
    // individual scan/summary. Treat the whole scanning burst as one unit: show "scanning" on the
    // first rising edge, and "finished" only once the library has stayed idle for a short grace
    // window (LaunchedEffect(isScanning) is cancelled + relaunched whenever isScanning flips, so a
    // new scan starting within the grace window seamlessly extends the same burst).
    var scanBurstActive by remember { mutableStateOf(false) }
    var latestScanSummary by remember { mutableStateOf<MusicScanSummary?>(null) }

    LaunchedEffect(mainViewModel) {
        mainViewModel.scanSummaryEvents.collect { summary -> latestScanSummary = summary }
    }

    LaunchedEffect(isScanning) {
        if (isScanning) {
            if (!scanBurstActive) {
                scanBurstActive = true
                latestScanSummary = null
                Toast.makeText(context, context.getString(R.string.library_scan_started), Toast.LENGTH_SHORT).show()
            }
        } else if (scanBurstActive) {
            delay(900)
            scanBurstActive = false
            latestScanSummary?.let { summary ->
                Toast.makeText(
                    context,
                    context.getString(
                        R.string.library_scan_finished_summary,
                        summary.total,
                        summary.added,
                        summary.updated,
                        summary.deleted
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    LaunchedEffect(currentProcessingIntent.value) {
        val activity = context as? Activity
        if (currentProcessingIntent.value?.action == MainActivity.ACTION_OPEN_HOME_FROM_ISLAND) {
            // A card-header tap always returns Home, including a warm app left on settings
            // or the player and a cold start configured to open the now-playing surface.
            snapPlayerOverlay = true
            showPlayerOverlay = false
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            navController.navigateBottomDockRoute(Screen.Home.route, currentRoute)
            currentProcessingIntent.value?.action = null
        }
        val handoffUri = currentProcessingIntent.value?.data
            ?.takeIf { it.scheme == "halcyon" && it.host == "player" }
        if (handoffUri != null) {
            val handoffId = handoffUri.getQueryParameter("id")?.toLongOrNull()
            val handoffPath = handoffUri.getQueryParameter("path")
            val songs = mainViewModel.songs.first { it.isNotEmpty() }
            val handoffSong = songs.firstOrNull { song ->
                (handoffId != null && song.id == handoffId) ||
                    (!handoffPath.isNullOrBlank() && song.path == handoffPath)
            }
            if (handoffSong != null) {
                playerViewModel.playSong(handoffSong)
                handoffUri.getQueryParameter("position")?.toLongOrNull()?.let { positionMs ->
                    playerViewModel.seekTo(positionMs.coerceAtLeast(0L))
                }
            }
        }

        val shortcutRoute = currentProcessingIntent.value?.resolveShortcutRoute().orEmpty()
        if (shortcutRoute.isNotBlank()) {
            if (shortcutRoute == Screen.Player.route) {
                // The player is an overlay, not a NavHost destination: there is no "player"
                // destination, so navigating there was swallowed and the shortcut did nothing.
                playerOpenRequestedAt = android.os.SystemClock.uptimeMillis()
                showPlayerOverlay = true
            } else {
                runCatching {
                    navController.navigateShortcutRoute(
                        route = shortcutRoute,
                        selectedMainRoute = mainPageState.selectedRoute,
                        coldStart = currentProcessingIntent.value === launchIntent
                    )
                }
            }
        }
        currentProcessingIntent.value?.removeExtra(EXTRA_SHORTCUT_ROUTE)
        if (currentProcessingIntent.value?.action == MainActivity.ACTION_MEDIA_NOTIFICATION_CLICK) {
            currentProcessingIntent.value?.action = null
        }
        currentProcessingIntent.value?.setData(null)
    }

    val displaySettings = LocalDisplaySettings.current
    val appBackgroundColor = MiuixTheme.colorScheme.background

    @Suppress("DEPRECATION")
    LaunchedEffect(isPlayerVisible, isDarkTheme, displaySettings.deviceProfile, appBackgroundColor) {
        val window = (view.context as ComponentActivity).window
        // 车机形态下顶部有一条系统状态栏留白区，这里显式铺应用背景色：
        // 否则会露出窗口默认的浅色底，夜间模式下顶部依然是白的。
        window.statusBarColor = appBackgroundColor.toArgb()
        // 车机四周边距区没有内容绘制，把窗口底色同步成应用背景，边距不再发白。
        window.setBackgroundDrawable(ColorDrawable(appBackgroundColor.toArgb()))
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = if (isPlayerVisible) false else !isDarkTheme
            isAppearanceLightNavigationBars = if (isPlayerVisible) false else !isDarkTheme
        }
    }

    val bottomBarStyle by settingsManager.bottomBarStyle.collectAsState(initial = initialUiSettings.bottomBarStyle)
    val showBottomBar = currentRoute.isBottomDockRoute()
    val windowSize = LocalWindowInfo.current.containerSize
    val showNavigationRail = currentRoute.keepsNavigationRailRoute() && with(LocalDensity.current) {
        useNavigationRail(
            style = bottomBarStyle,
            windowWidthDp = windowSize.width.toDp().value,
            windowHeightDp = windowSize.height.toDp().value,
            tablet = true
        )
    }
    val effectiveBottomBarStyle = bottomBarStyle
    val canCompactBottomDock = showBottomBar && !showNavigationRail
    var bottomDockMode by rememberSaveable { mutableStateOf(BottomDockMode.Expanded) }
    var bottomDockHeightPx by remember { mutableIntStateOf(0) }

    val currentSong by playerViewModel.currentSong.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val librarySongs by mainViewModel.songs.collectAsState()

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        scope.launch {
            settingsManager.setAllFilesAccessPromptHandled(true)
            if (AllFilesAccess.isGranted(context)) {
                mainViewModel.scanMusic()
            }
        }
    }

    DisposableEffect(lifecycleOwner, mainViewModel, playerViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                com.ella.music.ui.components.clearArtworkModelMemoryCache()
                playerViewModel.ensurePlayerConnected()
                TagEditorEditTracker.consume()?.let { editedSong ->
                    mainViewModel.refreshSongAfterExternalEdit(editedSong) { updatedSong ->
                        playerViewModel.refreshCurrentSongAfterExternalEdit(updatedSong)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    // 播放进度是高频流。以前在 AppScreen 顶层直接读数值，每 250ms 就把整个 AppScreen
    // 作用域拖进一次重组——主界面、曲库列表、侧栏全部跟着重画，
    // 是持续 CPU 与 GC 压力的最大单一来源。
    // 现在只在这里建状态对象，数值由真正需要它的组件（底部 dock / mini 播放器）自己读，
    // 上层作用域不再被高频进度牵连。
    val currentPositionState = rememberThrottledPlayerPositionState(
        positionFlow = playerViewModel.currentPosition,
        isPlaying = isPlaying,
        anchorKey = currentSong?.id
    )
    val duration by playerViewModel.duration.collectAsState()
    val miniPlayerCoverRotation by settingsManager.miniPlayerCoverRotation.collectAsState(initial = initialUiSettings.miniPlayerCoverRotation)
    val miniPlayerRightButton by settingsManager.miniPlayerRightButton.collectAsState(initial = initialUiSettings.miniPlayerRightButton)
    val miniPlayerSwipeToOpenPlayer by settingsManager.miniPlayerSwipeToOpenPlayer.collectAsState(
        initial = initialUiSettings.miniPlayerSwipeToOpenPlayer
    )
    val bottomBarGlassEffect by settingsManager.bottomBarGlassEffect.collectAsState(initial = initialUiSettings.bottomBarGlassEffect)
    val bottomBarCornerRadius by settingsManager.bottomBarCornerRadius.collectAsState(
        initial = initialUiSettings.bottomBarCornerRadius
    )
    val bottomBarLiquidBlurRadius by settingsManager.bottomBarLiquidBlurRadius.collectAsState(
        initial = initialUiSettings.bottomBarLiquidBlurRadius
    )
    val bottomBarLiquidRefractionHeight by settingsManager.bottomBarLiquidRefractionHeight.collectAsState(
        initial = initialUiSettings.bottomBarLiquidRefractionHeight
    )
    val bottomBarLiquidRefractionAmount by settingsManager.bottomBarLiquidRefractionAmount.collectAsState(
        initial = initialUiSettings.bottomBarLiquidRefractionAmount
    )
    val bottomBarLiquidChromaticAberration by settingsManager.bottomBarLiquidChromaticAberration.collectAsState(
        initial = initialUiSettings.bottomBarLiquidChromaticAberration
    )
    val bottomDockItemIds by settingsManager.bottomDockItems.collectAsState(
        initial = initialUiSettings.bottomDockItems
    )
    // 侧边栏不再单列搜索，入口收敛到曲库头部；旧备份的合并开关不再生效。
    val bottomDockMergeSearch = true
    val showMiniPlayer = currentSong != null &&
        // 搜索界面调出时直接隐藏 mini 播放器：搜索框与结果列表占据屏幕下部，
        // 浮条会压住输入区，驾驶中也会把注意力从路面上带走。
        !currentRoute.isSearchRoute() &&
        // 车机：进入设置页后 mini 播放器不再直接隐藏，改由右侧内容区的滚动方向控制
        // （上滑隐藏、下滑恢复），避免切换页面时浮条突然消失。
        currentRoute != Screen.Player.route &&
        currentRoute != Screen.Update.route &&
        currentRoute != Screen.About.route
    LaunchedEffect(showMiniPlayer, canCompactBottomDock) {
        if (!showMiniPlayer || !canCompactBottomDock) bottomDockMode = BottomDockMode.Expanded
    }

    val inSearchDock = currentRoute.isSearchRoute()
    // 车机横屏有左侧导航栏时没有底部 dock，mini 播放器的显隐改由右侧内容区滚动方向控制：
    // 上滑隐藏、下滑恢复。这样在设置页等长列表里切换页面时浮条不会突然消失。
    var miniPlayerCollapsed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showMiniPlayer) {
        if (!showMiniPlayer) miniPlayerCollapsed = false
    }
    val dockScrollConnection = remember(showMiniPlayer, canCompactBottomDock, inSearchDock) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (inSearchDock || !showMiniPlayer || source != NestedScrollSource.UserInput) return Offset.Zero
                if (canCompactBottomDock) {
                    when {
                        available.y < -12f -> bottomDockMode = BottomDockMode.Compact
                        available.y > 16f -> bottomDockMode = BottomDockMode.Expanded
                    }
                } else {
                    // 导航栏模式：滚动收起 / 展开 mini 播放器浮条。
                    when {
                        available.y < -12f -> miniPlayerCollapsed = true
                        available.y > 16f -> miniPlayerCollapsed = false
                    }
                }
                return Offset.Zero
            }
        }
    }
    // 导航栏模式下把折叠状态传给 dock，让浮条真正隐藏 / 恢复。
    val miniPlayerVisible = showMiniPlayer && !miniPlayerCollapsed

    val miuixBackdrop = rememberMiuixLayerBackdrop()
    val useGlass = true
    val bottomDockSpecs = bottomDockTabCatalog()
    val tabs = SettingsManager.visibleBottomDockItems(bottomDockItemIds, bottomDockMergeSearch)
        .mapNotNull { bottomDockSpecs[it] }
        .ifEmpty {
            // 兜底顺序与 DEFAULT_BOTTOM_DOCK_ITEMS 保持一致：首页 → 音乐库 → 歌单 → 搜索 → 设置。
            listOfNotNull(
                bottomDockSpecs[SettingsManager.BOTTOM_DOCK_ITEM_HOME],
                bottomDockSpecs[SettingsManager.BOTTOM_DOCK_ITEM_LIBRARY],
                bottomDockSpecs[SettingsManager.BOTTOM_DOCK_ITEM_PLAYLISTS],
                bottomDockSpecs[SettingsManager.BOTTOM_DOCK_ITEM_SEARCH],
                bottomDockSpecs[SettingsManager.BOTTOM_DOCK_ITEM_SETTINGS]
            )
        }
    // Reset the compact dock on real navigation, but not on horizontal tab swipes between
    // main-pager pages: no vertical scrolling is involved there, so the dock keeps whatever
    // collapsed state the user's scroll left it in.
    val dockTabRoutes = remember(tabs) { tabs.map { it.route }.toSet() }
    var previousRouteForDockReset by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentRoute, canCompactBottomDock) {
        val previousRoute = previousRouteForDockReset
        previousRouteForDockReset = currentRoute
        val tabSwipe = previousRoute != null && previousRoute in dockTabRoutes && currentRoute in dockTabRoutes
        if (!tabSwipe) bottomDockMode = BottomDockMode.Expanded
    }
    val currentTabRoute = currentRoute.toCurrentTabRoute()
    // While the user drags the tab pager, the floating dock bubble tracks the destination
    // page mid-gesture (Miuix demo behaviour) instead of waiting for the route to settle.
    val liveDockTabRoute = if (navigationRoute == MAIN_PAGES_ROUTE) mainPageState.livePagerRoute else null
    // A shortcut/deeplink search stacked over another page returns there instead of a tab (#745).
    val searchStacked = navigationRoute != MAIN_PAGES_ROUTE && currentRoute.isSearchRoute()
    val searchPreviousRoute = if (searchStacked) navController.previousBackStackEntry?.destination?.route else null
    // 车机版 D-08：液态玻璃依赖 RenderEffect（Android 12+）。Android 9 车机没有这个能力，
    // 折射与实时模糊都跑不起来，因此统一降级为静态半透明（Blur）。
    // 统一毛玻璃：不再为高版本切换液态玻璃增强，所有版本同一套 Blur。
    val blurSupported = remember { isRenderEffectSupported() }
    val renderedBottomBarGlassEffect = BottomBarGlassEffect.Blur

    // 车机版裁剪（D-02/D-03/D-04）：在线搜索源下线，首页搜索只查本地曲库。
    val homeSearchRoute = Screen.LibrarySearch.createRoute(localOnly = true)
    // 车机版裁剪：主界面不再按当前歌曲封面取色绘制动态背景。
    // 主界面与左侧导航栏共用同一套日夜间主题色板，背景只可能是壁纸或纯色。
    val startupRoute = if (initialIslandHome) Screen.Home.route else bottomDockSpecs[initialUiSettings.bottomDockStartupItem]
        ?.takeIf { initialUiSettings.bottomDockStartupItem in initialUiSettings.bottomDockItems }
        ?.route
        ?: Screen.Home.route
    // 车机版裁剪：全局自定义壁纸已下线，主界面背景固定为主题画布色。
    val sharedAppBackgroundVisible = false
    val televisionFocusManager = LocalFocusManager.current

    // The root TV focus target lives in MainActivity so it can also receive media-key events.
    // Navigation replaces the focused destination, though, and Compose does not automatically
    // transfer focus to the newly composed destination. Re-enter the focus tree after each route
    // change so a remote never lands on an unfocused
    // screen. The small retry window covers lazy content and the 300 ms NavHost transition.
    LaunchedEffect(
        currentRouteIdentity,
        televisionFocusRequester
    ) {
        val requester = televisionFocusRequester ?: return@LaunchedEffect

        delay(320L)
        repeat(5) { attempt ->
            withFrameNanos { }
            val rootFocused = runCatching { requester.requestFocus() }.getOrDefault(false)
            if (rootFocused) {
                delay(32L)
                if (televisionFocusManager.moveFocus(FocusDirection.Enter) ||
                    televisionFocusManager.moveFocus(FocusDirection.Next)
                ) {
                    return@LaunchedEffect
                }
            }
            if (attempt < 4) delay(80L)
        }
    }
    val contentModifier = Modifier
        .fillMaxSize()
        .then(if (sharedAppBackgroundVisible) Modifier else Modifier.background(MiuixTheme.colorScheme.background))
    val bottomDockHeight = with(LocalDensity.current) { bottomDockHeightPx.toDp() }
    val appNavigationModifier = contentModifier
        .nestedScroll(dockScrollConnection)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background)
            // 最高优先级：右边缘向内连续滑两次即完全退出（车机退后台不回收，必须真的把资源放掉）。
            .exitByDoubleEdgeSwipe(
                edgeWidthPx = with(LocalDensity.current) { 56.dp.toPx() },
                minSwipeDistancePx = with(LocalDensity.current) { 120.dp.toPx() },
                minFlingVelocityPx = with(LocalDensity.current) { 600.dp.toPx() },
                onFirstSwipe = { exitSwipeHintVisible = true },
                onExitRequested = { exitAppCompletely(context) }
            )
    ) {
                    val librarySearchDockState = rememberLibrarySearchDockState()
            val sharedBackgroundBackdrop = rememberMiuixLayerBackdrop()
            val hasSharedBackground = false
            val navigationPageBackground = rememberNavigationPageBackground()
            // The dock still samples both page content and the now full-window background.
            val contentWithBackgroundBackdrop = com.ella.music.ui.components.liquid.rememberCombinedBackdrop(
                sharedBackgroundBackdrop, miuixBackdrop
            )
            val cardBlendColors = remember(isDarkTheme) { aboutCardBlendColors(isDarkTheme) }
            val settingsFrosting = remember(sharedBackgroundBackdrop, blurSupported, cardBlendColors) {
                SettingsCardFrosting(sharedBackgroundBackdrop, blurSupported, cardBlendColors)
            }
            CompositionLocalProvider(
                LocalPlayerMorph provides playerMorph,
                com.ella.music.ui.player.LocalPlayerLyricPositionProvider provides remember(playerViewModel) { playerViewModel::livePositionMs },
                LocalAppNavigator provides { route ->
                    if (showPlayerOverlay) {
                        returnToPlayerRoute = currentRouteIdentity
                        returnToPlayerEntryId = navBackStackEntry?.id
                        snapPlayerOverlay = true
                        showPlayerOverlay = false
                        playerDismissProgress = 0f
                    }
                    navController.navigateAppRoute(route, currentRoute)
                },
                LocalLibrarySearchDockState provides librarySearchDockState,
                LocalSharedAppBackgroundVisible provides sharedAppBackgroundVisible,
                LocalNavigationPageBackground provides (if (hasSharedBackground) navigationPageBackground else null),
                LocalBackdrop provides (if (hasSharedBackground) sharedBackgroundBackdrop else null),
                LocalSettingsCardFrosting provides (if (hasSharedBackground) settingsFrosting else null)
            ) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().then(
                    if (hasSharedBackground) Modifier.layerMiuixBackdrop(sharedBackgroundBackdrop) else Modifier
                ).then(
                    if (hasSharedBackground) Modifier.recordNavigationPageBackground(navigationPageBackground) else Modifier
                ))
            // Keep one navigation/content composition across window changes; only the rail's
            // measured width changes, so page state and the mini-player survive rotation.
            Row(Modifier.fillMaxSize()) {
                if (showNavigationRail) {
                    MainNavigationRail(
                        backdrop = if (hasSharedBackground) sharedBackgroundBackdrop else null,
                        tabs = tabs,
                        currentTabRoute = currentTabRoute,
                        currentRoute = currentRoute,
                        mergeSearch = bottomDockMergeSearch,
                        onNavigate = { route ->
                            bottomDockMode = BottomDockMode.Expanded
                            if (!currentRoute.matchesRoute(route)) {
                                navController.navigateBottomDockRoute(route, currentRoute)
                            }
                        },
                        onNavigateSearch = {
                            val route = homeSearchRoute
                            if (!currentRoute.matchesRoute(route)) {
                                navController.navigateBottomDockRoute(route, currentRoute)
                            }
                        }
                    )
                }
                Box(
                    Modifier.weight(1f).fillMaxHeight().then(
                        if (showNavigationRail) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                        else Modifier
                    )
                ) {
            // 把底栏浮条的实测高度下发给页面：页面底部留白跟着底栏走，
            // 既不会被底栏压住，也不用再写死 160dp。
            CompositionLocalProvider(LocalBottomBarHeight provides bottomDockHeight) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerMiuixBackdrop(miuixBackdrop)
            ) {
                AppNavigation(
                    navController = navController,
                    mainViewModel = mainViewModel,
                    playerViewModel = playerViewModel,
                    initialBottomDockItems = initialUiSettings.bottomDockItems,
                    initialStartDestination = startupRoute,
                    mainPageState = mainPageState,
                    mainPageRoutes = tabs.map { it.route }.let { routes ->
                        if (routes.any { it.startsWith(Screen.LibrarySearch.baseRoute) }) routes else routes + homeSearchRoute
                    },
                    mainPageSwipeEnabled = showBottomBar && !showNavigationRail && !showPlayerOverlay,
                    modifier = appNavigationModifier,
                    onNavigateToPlayer = {
                        playerDismissProgress = 0f
                        playerOverlayOpenToken++
                        showPlayerOverlay = true
                    }
                )
            }
            }
                FloatingBottomControls(
                    showMiniPlayer = miniPlayerVisible,
                    showBottomBar = showBottomBar && !showNavigationRail,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    coverRotationEnabled = miniPlayerCoverRotation,
                    currentPosition = currentPositionState,
                    duration = duration,
                    miniPlayerRightButton = miniPlayerRightButton,
                    miniPlayerSwipeToOpenPlayer = miniPlayerSwipeToOpenPlayer,
                    tabs = tabs,
                    currentTabRoute = currentTabRoute,
                    currentRoute = currentRoute,
                    liveTabRoute = liveDockTabRoute,
                    bottomDockMode = bottomDockMode,
                    searchReturnRoute = if (searchStacked && searchPreviousRoute == MAIN_PAGES_ROUTE) {
                        mainPageState.selectedRoute
                    } else mainPageState.searchReturnRoute,
                    searchReturnsBack = searchStacked && searchPreviousRoute != null && searchPreviousRoute != MAIN_PAGES_ROUTE,
                    canCompact = canCompactBottomDock,
                    backdrop = if (hasSharedBackground) contentWithBackgroundBackdrop else miuixBackdrop,
                    bottomBarStyle = effectiveBottomBarStyle,
                    glassEffect = renderedBottomBarGlassEffect,
                    bottomBarCornerRadiusDp = bottomBarCornerRadius,
                    liquidGlassConfig = BottomBarLiquidGlassConfig(
                        blurRadiusDp = bottomBarLiquidBlurRadius.toFloat(),
                        refractionHeightDp = bottomBarLiquidRefractionHeight.toFloat(),
                        refractionAmountDp = bottomBarLiquidRefractionAmount.toFloat(),
                        chromaticAberration = bottomBarLiquidChromaticAberration / 100f,
                    ),
                    stabilizeOverWallpaper = false,
                    mainViewModel = mainViewModel,
                    playerViewModel = playerViewModel,
                    onNavigate = { route ->
                        bottomDockMode = BottomDockMode.Expanded
                        if (!currentRoute.matchesRoute(route)) {
                            navController.navigateBottomDockRoute(route, currentRoute)
                        }
                    },
                    onNavigateSearch = {
                        bottomDockMode = BottomDockMode.Expanded
                        val route = homeSearchRoute
                        if (!currentRoute.matchesRoute(route)) {
                            navController.navigateBottomDockRoute(route, currentRoute)
                        }
                    },
                    onNavigatePlayer = {
                        playerDismissProgress = 0f
                        playerOverlayOpenToken++
                        showPlayerOverlay = true
                    },
                    onNavigatePlaybackSource = {
                        scope.launch { openPlaybackSource() }
                    },
                    onExpand = {
                        bottomDockMode = BottomDockMode.Expanded
                    },
                    onExitSearch = {
                        if (!MainPageNavigation.exitSearch(navController) && !navController.popBackStack()) {
                            navController.navigateBottomDockRoute(Screen.Home.route, currentRoute)
                        }
                    },
                    mergeSearch = bottomDockMergeSearch,
                    modifier = (if (false) {
                        Modifier
                            .fillMaxWidth()
                            .align(androidx.compose.ui.Alignment.BottomCenter)
                    } else {
                        Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                    }).onSizeChanged { size -> bottomDockHeightPx = size.height }.graphicsLayer {
                        val openProgress = playerMorph.progress
                        translationY = 0f
                        alpha = (1f - openProgress * 2.2f).coerceIn(0f, 1f)
                    }
                )
                }
            }
            }
            if (playerResident) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { playerMorph.origin = it.positionInRoot() }
                        .graphicsLayer {
                            translationY = if (playerMorph.progress <= 0f) size.height else 0f
                        }
                        .playerMorphSurface(playerMorph, true,
                            // A direct lyric entry must not replay the resident cover layer over
                            // the lyric page. Read the request before asynchronous flow collection.
                            replayArtwork = { !playerViewModel.showLyrics.value })
                ) {
                    CompositionLocalProvider(
                        LocalPlayerMorphSurface provides true,
                        LocalSettingsCardFrosting provides null,
                        LocalSharedAppBackgroundVisible provides false
                    ) {
                        PlayerScreen(
                            mainViewModel = mainViewModel,
                            playerViewModel = playerViewModel,
                            playerVisible = showPlayerOverlay || openingPlayer,
                            restorePlayerOnBack = restorePlayerOnBack,
                            onBack = {
                                playerViewModel.setShowLyrics(false)
                                // The dismiss host already collapsed the surface. Don't run a second
                                // overlay close animation or the mini-player waits twice as long (#469).
                                snapPlayerOverlay = playerDismissProgress > 0.85f
                                showPlayerOverlay = false
                            },
                            onNavigateToAlbum = { albumId ->
                                returnToPlayerRoute = currentRouteIdentity
                                returnToPlayerEntryId = navBackStackEntry?.id
                                navController.navigate(Screen.AlbumDetail.createRoute(albumId))
                            },
                            onNavigateToArtist = { artistName ->
                                returnToPlayerRoute = currentRouteIdentity
                                returnToPlayerEntryId = navBackStackEntry?.id
                                navController.navigate(Screen.ArtistDetail.createRoute(artistName))
                            },
                            onNavigateToMetadataCategory = { type, name ->
                                returnToPlayerRoute = currentRouteIdentity
                                returnToPlayerEntryId = navBackStackEntry?.id
                                navController.navigate(Screen.MetadataCategoryDetail.createRoute(type, name))
                            },
                            onNavigateToEqualizer = {
                                returnToPlayerRoute = currentRouteIdentity
                                returnToPlayerEntryId = navBackStackEntry?.id
                                navController.navigate(Screen.Equalizer.createRoute())
                            },
                            onDismissProgressChange = { progress ->
                                playerDismissProgress = progress
                            },
                            openToken = playerOverlayOpenToken
                        )
                    }
                }
            }

            // 右边缘双滑退出提示：车机屏大，提示放在底部居中更醒目。
            if (exitSwipeHintVisible) {
                Box(
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.BottomCenter)
                        .padding(bottom = 96.dp)
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .background(
                                androidx.compose.ui.graphics.Color(0xCC1B1B1F),
                                androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
                            )
                            .padding(horizontal = 28.dp, vertical = 14.dp)
                    ) {
                        top.yukonga.miuix.kmp.basic.Text(
                            text = context.getString(R.string.exit_double_swipe_hint),
                            color = androidx.compose.ui.graphics.Color.White,
                            fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                    }
                }
            }

            // 全局日志抓取指示：只保留左下角红色提示，字号小一点。
            if (logCaptureRunning) {
                top.yukonga.miuix.kmp.basic.Text(
                    text = "日志正在抓取中",
                    color = androidx.compose.ui.graphics.Color.Red,
                    fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 8.dp)
                )
            }

            val appUpgradeNotice = pendingAppUpgradeNotice
            AppUpgradeNoticeDialog(
                show = appUpgradeNotice != null && libraryCacheLoaded,
                previousVersionName = appUpgradeNotice?.previousVersionName,
                onClearData = {
                    com.ella.music.data.AppUpgradeNotice.acknowledge(context)
                    if (!openAppDetailsSettings(context)) {
                        navController.navigate(Screen.SettingsMaintenance.route)
                    }
                },
                onLater = { com.ella.music.data.AppUpgradeNotice.acknowledge(context) }
            )


            }
        
    }
}

private fun Bundle?.navArgument(name: String): Any? {
    val arguments = this ?: return null
    if (!arguments.containsKey(name)) return null
    return when (name) {
        "albumId" -> arguments.getLong(name)
        else -> arguments.getString(name)
    }
}

private fun playbackSourceRoute(key: String?): String? {
    val source = key?.takeIf { it.isNotBlank() } ?: return null
    return when {
        source == com.ella.music.data.CategoryResumeKeys.DASHBOARD -> Screen.Home.route
        source == com.ella.music.data.CategoryResumeKeys.HOME -> Screen.Library.route
        source.startsWith("album:") -> source.substringAfter("album:").toLongOrNull()
            ?.let(Screen.AlbumDetail::createRoute)
        source.startsWith("playlist:") -> Screen.PlaylistDetail.createRoute(source.substringAfter("playlist:"))
        source == com.ella.music.data.CategoryResumeKeys.FOLDER_HIERARCHY -> Screen.Folder.createRoute()
        source.startsWith("folder:") -> Screen.FolderDetail.createRoute(source.substringAfter("folder:"))
        source.startsWith("artist:") -> Screen.ArtistDetail.createRoute(source.substringAfter("artist:"))
        source.startsWith("category:") -> source.split(':', limit = 3).takeIf { it.size == 3 }
            ?.let { parts -> Screen.MetadataCategoryDetail.createRoute(parts[1], parts[2]) }
        source.startsWith("analysis:") -> source.split(':', limit = 3).takeIf { it.size == 3 }
            ?.let { parts -> Screen.LibraryAnalysis.createBucketRoute(parts[1] == "quality", parts[2]) }
        else -> null
    }
}

private data class EllaInitialUiSettings(
    val miniPlayerCoverRotation: Boolean,
    val miniPlayerRightButton: Int,
    val miniPlayerSwipeToOpenPlayer: Boolean,
    val bottomBarStyle: BottomBarStyle,
    val bottomBarGlassEffect: BottomBarGlassEffect,
    val bottomBarCornerRadius: Int,
    val bottomBarLiquidBlurRadius: Int,
    val bottomBarLiquidRefractionHeight: Int,
    val bottomBarLiquidRefractionAmount: Int,
    val bottomBarLiquidChromaticAberration: Int,
    val bottomDockItems: List<String>,
    val bottomDockStartupItem: String,
    val startupOpenPlayer: Boolean,
)