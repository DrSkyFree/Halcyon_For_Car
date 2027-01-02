package com.ella.music

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.content.pm.PackageManager
import com.ella.music.ui.listmodel.MusicSortKeyCache
import java.io.File
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.activity.viewModels
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.Song
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.ella.music.ui.player.PlayerPalette
import com.ella.music.ui.player.coverContentColor
import com.ella.music.ui.player.ensureBundledInterPath
import com.ella.music.ui.theme.EllaTheme
import com.ella.music.ui.components.ScriptFontPaths
import com.ella.music.ui.components.applyHalcyonSystemBars
import com.ella.music.ui.display.CarSystemUi
import com.ella.music.ui.display.DisplaySettingsStore
import com.ella.music.ui.display.ProvideDisplaySettings
import com.ella.music.ui.components.currentAppSystemBarsMode
import com.ella.music.ui.theme.THEME_DARK
import com.ella.music.ui.theme.THEME_FOLLOW_SYSTEM
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {
    /** 全局交互埋点：点击/手势/掉帧，仅在日志抓取开启时真正写入。 */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        com.ella.music.data.AppInteractionLogger.logTouch(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        com.ella.music.data.ArtistCoverRepository.getInstance(this).clearCache()
    }

    private val startupMainViewModel: MainViewModel by viewModels()
    private val startupPlayerViewModel: PlayerViewModel by viewModels()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // 车机没有系统通知栏，通知权限一律不申请；
        // 播放用的媒体前台通知是系统强制要求，与通知权限无关。
    }

    /** 车机显示与缩放设置的读写入口（DataStore 持久化）。 */
    private val displaySettingsStore by lazy { DisplaySettingsStore(applicationContext) }

    /** 车机强制全屏的周期重挂任务；未开启全屏时为 null。 */
    private var fullscreenRemountRunnable: Runnable? = null

    /** 当前是否处于强制全屏状态。 */
    private var fullscreenActive = false

    private var mainViewModel: MainViewModel? = null
    private var appliedLanguageTag: String? = null
    private var appliedSystemBarsMode = SettingsManager.SYSTEM_BARS_MODE_SHOW_BOTH
    private var appliedSystemBarsReserveSpace = SettingsManager.DEFAULT_SYSTEM_BARS_RESERVE_SPACE
    private var currentSystemNightMode by mutableIntStateOf(Configuration.UI_MODE_NIGHT_UNDEFINED)
    var latestIntent: Intent? = null
        private set
    var onNewIntentCallback: ((Intent) -> Unit)? = null

    override fun attachBaseContext(newBase: Context) {
        val language = runBlocking(Dispatchers.IO) {
            SettingsManager.getInstance(newBase).appLanguage.first()
        }
        appliedLanguageTag = language
        super.attachBaseContext(newBase.withHalcyonLocale(language))
    }

    override fun onStop() {
        super.onStop()
        // Flush any newly computed A-Z sort keys so the next cold launch reuses them.
        lifecycleScope.launch(Dispatchers.IO) { MusicSortKeyCache.persist() }
    }

    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        latestIntent = intent
        MusicSortKeyCache.configure(File(filesDir, "music_sort_keys.json"))
        currentSystemNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        // DataStore is read before Compose creates its first frame.  Rendering hard-coded defaults
        // and replacing them a frame later made every cold launch visibly jump between themes and
        // home layouts, while delaying the ViewModels behind a spinner made the app feel slower
        // than the actual restore work.  Keep Android's system splash until this small snapshot is
        // ready, then compose the real configured UI directly.
        val settingsManager = SettingsManager.getInstance(this)
        val startupAppearance = runBlocking(Dispatchers.IO) {
            StartupAppearance(
                themeMode = settingsManager.themeMode.first(),
                appLanguage = settingsManager.appLanguage.first(),
                legacyAppFontPath = settingsManager.lyricFontPath.first(),
                globalWesternFontPath = settingsManager.globalWesternFontPath.first(),
                globalCjkFontPath = settingsManager.globalCjkFontPath.first(),
                appFontWeight = settingsManager.lyricFontWeight.first(),
                systemBarsMode = settingsManager.systemBarsMode.first()
            )
        }
        appliedSystemBarsMode = startupAppearance.systemBarsMode
        appliedSystemBarsReserveSpace = runBlocking(Dispatchers.IO) {
            settingsManager.systemBarsReserveSpace.first()
        }
        window.applyHalcyonSystemBars(appliedSystemBarsMode, appliedSystemBarsReserveSpace)
        val mainVm = startupMainViewModel
        val playerVm = startupPlayerViewModel
        // Library restoration already runs asynchronously; never block the first frame on disk I/O.
        mainViewModel = mainVm

        setContent {
            // 界面帧率探针：覆盖所有滑动与动画，5 秒一个窗口，越阈值才记 WARNING。
            com.ella.music.ui.UiFrameStatsProbe(this@MainActivity)
            val themeMode by settingsManager.themeMode.collectAsState(initial = startupAppearance.themeMode)
            val appLanguage by settingsManager.appLanguage.collectAsState(
                initial = startupAppearance.appLanguage
            )
            val legacyAppFontPath by settingsManager.lyricFontPath.collectAsState(initial = startupAppearance.legacyAppFontPath)
            val globalWesternFontPath by settingsManager.globalWesternFontPath.collectAsState(initial = startupAppearance.globalWesternFontPath)
            val globalCjkFontPath by settingsManager.globalCjkFontPath.collectAsState(initial = startupAppearance.globalCjkFontPath)
            val appFontWeight by settingsManager.lyricFontWeight.collectAsState(initial = startupAppearance.appFontWeight)
            val appFontPath = remember(legacyAppFontPath, globalWesternFontPath, globalCjkFontPath) {
                val western = globalWesternFontPath.ifBlank { legacyAppFontPath.ifBlank { ensureBundledInterPath(this@MainActivity) } }
                val cjk = globalCjkFontPath.ifBlank { com.ella.music.ui.settings.SYSTEM_FONT_PATH }
                ScriptFontPaths(western, cjk).encode()
            }
            val systemBarsMode by settingsManager.systemBarsMode.collectAsState(
                initial = startupAppearance.systemBarsMode
            )
            val systemBarsReserveSpace by settingsManager.systemBarsReserveSpace.collectAsState(
                initial = SettingsManager.DEFAULT_SYSTEM_BARS_RESERVE_SPACE
            )
            // 车机显示与缩放设置：整体缩放、字号缩放、封面尺寸、四边边距与强制全屏。
            val displaySettings by displaySettingsStore.settings.collectAsState(
                initial = com.ella.music.ui.display.DisplaySettings()
            )
            val systemDark = when (currentSystemNightMode) {
                Configuration.UI_MODE_NIGHT_YES -> true
                Configuration.UI_MODE_NIGHT_NO -> false
                else -> isSystemInDarkTheme()
            }
            val isDark = when (themeMode) {
                THEME_DARK -> true
                THEME_FOLLOW_SYSTEM -> systemDark
                else -> false
            }
            LaunchedEffect(appLanguage) {
                if (applyAppLanguage(appLanguage)) {
                    delay(260L)
                    if (!isFinishing && !isDestroyed) recreate()
                }
            }

            val view = LocalView.current
            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT
                    ) { isDark },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT
                    ) { isDark },
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }

                onDispose {}
            }

            LaunchedEffect(isDark) {
                val window = (view.context as ComponentActivity).window
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }

            LaunchedEffect(systemBarsMode, isDark, systemBarsReserveSpace) {
                appliedSystemBarsMode = systemBarsMode
                appliedSystemBarsReserveSpace = systemBarsReserveSpace
                (view.context as ComponentActivity).window.applyHalcyonSystemBars(systemBarsMode, systemBarsReserveSpace)
            }

            LaunchedEffect(Unit) {
                checkAndRequestPermissions()
            }

            LaunchedEffect(mainVm, playerVm) {
                if (!startupPlaybackHandled) {
                    startupPlaybackHandled = true
                    when (settingsManager.startupPlayMode.first()) {
                        SettingsManager.STARTUP_PLAY_RANDOM -> {
                            val songs = mainVm.songs.first { it.isNotEmpty() }
                            if (playerVm.currentSong.value == null && !playerVm.hasSavedPlaybackQueue()) {
                                val startIndex = songs.indices.random()
                                playerVm.setPlaylist(songs, startIndex)
                            }
                        }
                        SettingsManager.STARTUP_PLAY_RESUME -> {
                            if (playerVm.currentSong.value == null && playerVm.hasSavedPlaybackQueue()) {
                                playerVm.playRestoredQueue()
                            }
                        }
                    }
                }
            }

            // 车机显示配置：整体缩放、字号缩放、四边边距、强制全屏与系统栏覆盖。
            // 必须包在 EllaTheme 之外，让所有页面共享同一份 density 与边距。
            val configuration = LocalConfiguration.current
            val screenWidthDp = with(LocalDensity.current) { configuration.screenWidthDp.dp }
            val screenHeightDp = with(LocalDensity.current) { configuration.screenHeightDp.dp }
            val densityForMargins = LocalDensity.current
            // 与 DisplayFrame 中边距换算完全同源：screenHeightDp * density = 边距百分比实际参照的高度。
            val screenHeightPxForMargins = with(densityForMargins) { screenHeightDp.toPx().toInt() }
            // 首次安装打开：按检测到的状态栏 / Dock 推荐值自动预设上下边距，后续用户可手动调整。
            LaunchedEffect(displaySettings.autoMarginSeeded, screenHeightPxForMargins) {
                if (displaySettings.autoMarginSeeded || screenHeightPxForMargins <= 0) return@LaunchedEffect
                // 等首帧布局完成，给运行时 inset 上报的机会（取不到时 CarSystemUi 会退回系统资源）。
                androidx.compose.runtime.withFrameNanos { }
                androidx.compose.runtime.withFrameNanos { }
                val bars = CarSystemUi.detectSystemBars(this@MainActivity)
                // 系统栏 / Dock 检测参数必须能从日志里追溯（真全屏方案分析用）。
                com.ella.music.data.AppLogStore.info(
                    this@MainActivity,
                    "DisplayMargin",
                    "系统栏检测 statusBar=${bars.statusBarPx}px dock=${bars.dockPx}px " +
                        "screenHeight=$screenHeightPxForMargins px"
                )
                if (bars.statusBarPx <= 0 && bars.dockPx <= 0) return@LaunchedEffect
                val top = com.ella.music.ui.display.DisplayCompatibility.recommendedMarginPercent(
                    bars.statusBarPx, screenHeightPxForMargins
                )
                val bottom = com.ella.music.ui.display.DisplayCompatibility.recommendedMarginPercent(
                    bars.dockPx, screenHeightPxForMargins
                )
                if (top > 0 || bottom > 0) {
                    val applied = displaySettingsStore.seedAutoMarginsIfNeeded(top, bottom)
                    if (applied) {
                        com.ella.music.data.AppLogStore.info(
                            this@MainActivity,
                            "DisplayMargin",
                            "首次安装按系统栏检测预设边距 top=$top% bottom=$bottom% " +
                                "(statusBar=${bars.statusBarPx}px dock=${bars.dockPx}px screenHeight=$screenHeightPxForMargins px)"
                        )
                    }
                }
            }

            // 强制全屏状态变化时重新套用窗口 flag，并启动 / 停止 2000ms 周期重挂。
            LaunchedEffect(displaySettings.fullscreen) {
                setFullscreenEnabled(displaySettings.fullscreen)
            }

            // 状态栏 / Dock 分别检测（运行时 inset 优先，上报 0 时退回系统资源），
            // 全屏时窗口层隐藏系统栏，非全屏时按用户边距避让。
            val detectedSystemBars = remember(displaySettings.fullscreen) {
                CarSystemUi.detectSystemBars(this@MainActivity).also {
                    // 检测结果随全屏开关记录一条：对比全屏前后的 inset 变化，用于真全屏方案分析。
                    com.ella.music.data.AppLogStore.info(
                        this@MainActivity,
                        "DisplayMargin",
                        "系统栏参数(全屏=${displaySettings.fullscreen}) " +
                            "statusBar=${it.statusBarPx}px dock=${it.dockPx}px"
                    )
                }
            }
            ProvideDisplaySettings(
                settings = displaySettings,
                statusBarInsetPx = detectedSystemBars.statusBarPx,
                dockInsetPx = detectedSystemBars.dockPx,
                screenWidthDp = screenWidthDp,
                screenHeightDp = screenHeightDp
            ) {
            EllaTheme(
                themeMode = themeMode,
                appFontPath = appFontPath,
                appFontWeight = appFontWeight,
                systemDarkOverride = systemDark,
                // 设备形态与边距参与分辨率适配的基准推导，保证三项调整叠加后仍是最佳显示。
                displaySettings = displaySettings
            ) {
                val televisionDevice = remember { isTelevisionDevice() }
                val televisionFocusRequester = remember { FocusRequester() }
                val rootHiddenBarsModifier = Modifier
                    .then(
                        if (!systemBarsReserveSpace && systemBarsMode in setOf(
                                SettingsManager.SYSTEM_BARS_MODE_HIDE_STATUS,
                                SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
                            )
                        ) {
                            Modifier
                                .consumeWindowInsets(WindowInsets.statusBars)
                                .consumeWindowInsets(WindowInsets.statusBarsIgnoringVisibility)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (!systemBarsReserveSpace && systemBarsMode in setOf(
                                SettingsManager.SYSTEM_BARS_MODE_HIDE_NAVIGATION,
                                SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
                            )
                        ) {
                            Modifier
                                .consumeWindowInsets(WindowInsets.navigationBars)
                                .consumeWindowInsets(WindowInsets.navigationBarsIgnoringVisibility)
                        } else {
                            Modifier
                        }
                    )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(rootHiddenBarsModifier)
                        .then(
                            if (televisionDevice) {
                                Modifier
                                    .focusRequester(televisionFocusRequester)
                                    .focusable()
                                    .onPreviewKeyEvent { keyEvent ->
                                        val nativeEvent = keyEvent.nativeKeyEvent
                                        val handled = when (nativeEvent.keyCode) {
                                            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                                            android.view.KeyEvent.KEYCODE_MEDIA_PLAY,
                                            android.view.KeyEvent.KEYCODE_MEDIA_PAUSE,
                                            android.view.KeyEvent.KEYCODE_MEDIA_NEXT,
                                            android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> true
                                            else -> false
                                        }
                                        if (handled && nativeEvent.action == android.view.KeyEvent.ACTION_UP) {
                                            when (nativeEvent.keyCode) {
                                                android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> playerVm.skipToNext()
                                                android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> playerVm.skipToPrevious()
                                                android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> playerVm.pause()
                                                android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> playerVm.resume()
                                                android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> playerVm.togglePlayPause()
                                            }
                                        }
                                        handled
                                    }
                            } else {
                                Modifier
                            }
                        )
                        .background(MiuixTheme.colorScheme.background)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = ComposeColor.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            EllaApp(
                                mainViewModel = mainVm,
                                playerViewModel = playerVm,
                                isDarkTheme = isDark,
                                televisionFocusRequester = televisionFocusRequester.takeIf { televisionDevice }
                            )
                        }
                    }
                }
            }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.applyHalcyonSystemBars(currentAppSystemBarsMode, appliedSystemBarsReserveSpace)
            // 车机语音、系统浮层抢占焦点后系统栏会自己回来，有焦点时重新套用强制全屏。
            if (fullscreenActive) {
                CarSystemUi.applyFullscreen(window)
            }
        }
    }

    /**
     * 开启或关闭车机强制全屏。
     *
     * 全屏不能只设置一次：车机语音、系统浮层、休眠唤醒都可能重置系统栏，
     * 因此这里同时维护一个 2000ms 周期重挂任务。
     *
     * @param enabled 是否开启全屏
     */
    private fun setFullscreenEnabled(enabled: Boolean) {
        if (fullscreenActive == enabled) return
        fullscreenActive = enabled
        // 只在状态切换时记一条（2000ms 周期重挂不刷日志）：真全屏功能运行轨迹可追溯。
        com.ella.music.data.AppLogStore.info(
            this,
            "Fullscreen",
            if (enabled) {
                "强制全屏开启：隐藏系统状态栏与导航栏，DOCK 由应用覆盖并自动隐藏 " +
                    "(sdk=${Build.VERSION.SDK_INT})"
            } else {
                "强制全屏关闭：恢复系统栏，按用户边距避让"
            }
        )
        val runnable = fullscreenRemountRunnable
        if (enabled) {
            CarSystemUi.applyFullscreen(window)
            val task = object : Runnable {
                override fun run() {
                    if (fullscreenActive) {
                        CarSystemUi.applyFullscreen(window)
                        window.decorView.postDelayed(this, CarSystemUi.FULLSCREEN_REMOUNT_INTERVAL_MS)
                    }
                }
            }
            fullscreenRemountRunnable = task
            window.decorView.postDelayed(task, CarSystemUi.FULLSCREEN_REMOUNT_INTERVAL_MS)
        } else {
            if (runnable != null) {
                window.decorView.removeCallbacks(runnable)
            }
            fullscreenRemountRunnable = null
            CarSystemUi.clearFullscreen(window)
        }
    }

    override fun onPause() {
        super.onPause()
        // 退到后台不无谓唤醒。
        val runnable = fullscreenRemountRunnable
        if (runnable != null) {
            window.decorView.removeCallbacks(runnable)
            fullscreenRemountRunnable = null
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        currentSystemNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        window.applyHalcyonSystemBars(currentAppSystemBarsMode, appliedSystemBarsReserveSpace)
    }

    override fun onPostResume() {
        super.onPostResume()
        // 个别车机恢复前台时会重置窗口 flag，重新套用并恢复周期重挂。
        if (fullscreenActive) {
            CarSystemUi.applyFullscreen(window)
            setFullscreenEnabled(true)
        }
    }

    private fun checkAndRequestPermissions(): Boolean {
        val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, audioPermission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionLauncher.launch(audioPermission)
            return false
        }
        // 写标签需要 WRITE_EXTERNAL_STORAGE，Android 9（API 28）同样如此。
        // 原实现只在 API 29 申请，API 28 上写标签必然失败。
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return false
        }
        return true
    }

    private fun applyAppLanguage(languageTag: String): Boolean {
        val platformLocaleChanged = applicationContext.syncPlatformApplicationLocale(languageTag)
        if (platformLocaleChanged) {
            // LocaleManager restarts the Activity with the new per-app configuration.
            appliedLanguageTag = languageTag
            return false
        }
        val preferenceChanged = appliedLanguageTag != languageTag
        appliedLanguageTag = languageTag
        return preferenceChanged
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntent = intent
        onNewIntentCallback?.invoke(intent)
    }

    companion object {
        const val ACTION_OPEN_HOME_FROM_ISLAND = "com.ella.music.action.OPEN_HOME_FROM_ISLAND"
        const val ACTION_MEDIA_NOTIFICATION_CLICK = "com.ella.music.action.MEDIA_NOTIFICATION_CLICK"
        private var startupPlaybackHandled = false
    }

    private fun isTelevisionDevice(): Boolean =
        com.ella.music.util.isTelevisionDevice(this)

    private data class StartupAppearance(
        val themeMode: Int,
        val appLanguage: String,
        val legacyAppFontPath: String,
        val globalWesternFontPath: String,
        val globalCjkFontPath: String,
        val appFontWeight: Int,
        val systemBarsMode: Int
    )
}
