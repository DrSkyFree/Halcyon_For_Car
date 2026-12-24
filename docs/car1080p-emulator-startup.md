# car1080p 车机模拟器启动流程

本文记录 `car1080p` 车机模拟器的完整启动流程与对应的代码链路，分为两层：

- **宿主层**：拉起模拟器 → 安装 APK → 拉起 Launcher（Shell 脚本，不在仓库内）
- **App 层**：`Application` → `Activity` → Compose → ViewModel → 播放服务（仓库内源码）

文档内容基于 2026-12-22 在本机的实跑验证（冷启动成功、崩溃缓冲区为空、无 FATAL）。

---

## 0. 环境与前提

| 项 | 值 |
| --- | --- |
| AVD 名称 | `car1080p` |
| AVD 目录 | `D:\AppData\DevEnv\android-home\avd\car1080p.avd` |
| 启动脚本 | `D:\AppData\DevEnv\android-home\start_car1080p.ps1` |
| 测试脚本 | `D:\AppData\DevEnv\scripts\emulator-test.ps1`（装包+启动）、`emulator-verify.ps1`（体检） |
| Android SDK | `D:\AppData\DevEnv\android-sdk` |
| ADB 设备号 | `emulator-5554` |
| 系统镜像 | `system-images\android-28\default\x86_64\`（Android 9 / API 28） |
| 屏幕 | 1920×1080，density 160，横屏 |
| 渲染 | `swiftshader_indirect`（软件渲染） |
| 仓库 | `Halcyon_For_Car_src` |

AVD 的关键配置项（`config.ini`）：

```ini
avd.id=car1080p
abi.type=x86_64
hw.lcd.width=1920
hw.lcd.height=1080
hw.lcd.density=160
hw.initialOrientation=landscape
hw.cpu.ncore=4
hw.ramSize=3072
image.sysdir.1=system-images\android-28\default\x86_64\
```

对应 APK 标识（`app/build.gradle.kts:162`）：

```kotlin
applicationId = if (originOsTestBuild) "com.ella.music.kano" else "com.ella.music.car"
minSdk = 28
targetSdk = 37
```

> 车机版包名是 `com.ella.music.car`，原厂测试版是 `com.ella.music.kano`，两者互不覆盖。

---

## 1. 宿主层：拉起模拟器

脚本：`D:\AppData\DevEnv\android-home\start_car1080p.ps1`

要点：

1. 把 `ANDROID_AVD_HOME` / `ANDROID_EMULATOR_HOME` 指向自建 AVD 目录（不是 `%USERPROFILE%\.android\avd`）；
2. 以 `-no-snapshot-save -no-audio -no-boot-anim -gpu swiftshader_indirect` 启动，**可见窗口**（不 headless），便于人工观察；
3. 不盲等固定秒数，而是轮询 `adb devices` 与 `getprop sys.boot_completed == 1`；
4. 进程早退则自动重试，最多 3 次；超时但进程存活则保留现场，不强杀。

```powershell
$env:ANDROID_AVD_HOME = 'D:\AppData\DevEnv\android-home\avd'
$env:ANDROID_SDK_ROOT = 'D:\AppData\DevEnv\android-sdk'

$args = @('-avd', 'car1080p', '-no-snapshot-save', '-no-audio',
          '-no-boot-anim', '-gpu', 'swiftshader_indirect')
$p = Start-Process -FilePath $emulator -ArgumentList $args -PassThru

$deadline = (Get-Date).AddSeconds(180)
while ((Get-Date) -lt $deadline) {
    if ($p.HasExited) { break }                       # 早退 → 重试
    if (Test-Online) {
        $boot = (& $adb shell getprop sys.boot_completed | Out-String).Trim()
        if ($boot -eq '1') { exit 0 }                 # 启动完成
    }
    Start-Sleep -Seconds 3
}
```

如果已经在跑，脚本会直接复用现有实例（`existing emulator instance is online, reuse it`）。

---

## 2. 宿主层：构建 x86_64 调试包

默认构建只产出车机需要的两种 ARM ABI，模拟器用的 x86_64 必须显式指定：

```bash
./gradlew :app:assembleDebug -PellaAbi=x86_64 -PellaBuildNative=true
```

- `-PellaAbi=x86_64`：只构建 x86_64 分包；
- `-PellaBuildNative=true`：x86_64 没有入库的预编译原生库，需要现场编译（Oboe / TagLib）。

产物：`app/build/outputs/apk/debug/app-x86_64-debug.apk`

---

## 3. 宿主层：安装 + 冷启动

脚本：`D:\AppData\DevEnv\scripts\emulator-test.ps1`

```powershell
$apk = 'app\build\outputs\apk\debug\app-x86_64-debug.apk'
& $adb -s emulator-5554 install -r -g $apk     # -r 覆盖安装，-g 授予运行时权限
& $adb -s emulator-5554 logcat -c              # 先清日志，保证后面只看到本次启动
& $adb -s emulator-5554 shell monkey -p com.ella.music.car -c android.intent.category.LAUNCHER 1
Start-Sleep -Seconds 15
```

Launcher 入口在清单里是别名，不是 Activity 本身（`app/src/main/AndroidManifest.xml`）：

```xml
<activity-alias
    android:name="com.ella.music.DefaultLauncherAlias"
    android:exported="true"
    android:targetActivity="com.ella.music.MainActivity">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
        <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
    </intent-filter>
</activity-alias>
```

`MainActivity` 为 `singleTop`，并声明 `configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode"`，旋转与日夜切换不重建 Activity。

---

## 4. 宿主层：体检脚本

脚本：`D:\AppData\DevEnv\scripts\emulator-verify.ps1`

八项检查：

| # | 检查项 | 判定 |
| --- | --- | --- |
| 1 | 设备属性（release / sdk / wm size / wm density） | 9 / 28 / 1920x1080 / 160 |
| 2 | 已安装包名与版本 | `com.ella.music.car` |
| 3 | 进程存活 | `ps -A \| grep ella` |
| 4 | 前台 Activity | `mResumedActivity` |
| 5 | **崩溃缓冲区必须为空** | `logcat -d -b crash` |
| 6 | **主日志无 FATAL / AndroidRuntime** | 正则扫描 |
| 7 | 车机显示模块是否生效 | `CarSystemUi` / `DisplaySettings` |
| 8 | 设备上的 APK 路径 | `pm path` |

第 5、6 项是「启动不报错」的**判定标准**：两者同时为空才算通过。

---

## 5. App 层：冷启动代码链路

### 5.1 `EllaApp` — Application 初始化

文件：`app/src/main/java/com/ella/music/EllaApp.kt:18`

```kotlin
override fun onCreate() {
    super.onCreate()
    runCatching { com.ella.music.data.AppUpgradeNotice.capture(this) }
    runCatching { UsbMountWatcher.start(this) }
        .onFailure { AppLogStore.warn(this, "EllaApp", "UsbMountWatcher start failed", it) }
    AppLogStore.install(this)
    runCatching { com.ella.music.data.AppLogcatCollector.restorePersistedState(this) }
    val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        AppLogStore.crash(this, thread.name, throwable)
        previousHandler?.uncaughtException(thread, throwable)
    }
    AppLogStore.info(this, "EllaApp", "Application started")

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    appScope.launch { runCatching { LibrarySortUiState.warmUp(settingsManager) } }
}
```

### 5.2 `MainActivity` — 首帧前的状态快照

文件：`app/src/main/java/com/ella/music/MainActivity.kt:151`

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    latestIntent = intent
    MusicSortKeyCache.configure(File(filesDir, "music_sort_keys.json"))
    currentSystemNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
    }

    // DataStore 在首帧前读完：先用系统启动图撑住，等快照就绪再直接画出配置好的界面，
    // 避免「先默认主题 → 下一帧换成配置主题」的跳变。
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
    window.applyHalcyonSystemBars(startupAppearance.systemBarsMode, appliedSystemBarsReserveSpace)

    setContent {
        val themeMode by settingsManager.themeMode.collectAsState(initial = startupAppearance.themeMode)
        // ... 字体 / 系统栏 / 车机显示设置同样用快照做 initial 值
        ProvideDisplaySettings(
            settings = displaySettings,
            statusBarInsetPx = CarSystemUi.statusBarInsetPx(this@MainActivity),
            screenWidthDp = screenWidthDp,
            screenHeightDp = screenHeightDp
        ) {
            EllaTheme(themeMode = themeMode, appFontPath = appFontPath, ...) {
                EllaApp(mainViewModel = mainVm, playerViewModel = playerVm, isDarkTheme = isDark, ...)
            }
        }
    }
}
```

语言在 `attachBaseContext`（`MainActivity.kt:136`）里处理，同样是「先读后挂」：

```kotlin
override fun attachBaseContext(newBase: Context) {
    val language = runBlocking(Dispatchers.IO) {
        SettingsManager.getInstance(newBase).appLanguage.first()
    }
    appliedLanguageTag = language
    super.attachBaseContext(newBase.withHalcyonLocale(language))
}
```

### 5.3 权限申请时机

文件：`MainActivity.kt:473`（音频/存储）、`MainActivity.kt:501`（通知）

```kotlin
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
```

通知权限要等到 Activity 真正 `RESUMED` 且窗口有焦点再申请，否则部分车机 ROM 会直接忽略：

```kotlin
private fun requestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        isFinishing || isDestroyed ||
        !hasWindowFocus() ||
        !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
        notificationPermissionRequestInFlight
    ) return
    // ...
}
```

### 5.4 曲库：启动只读缓存，不做扫描

文件：`app/src/main/java/com/ella/music/viewmodel/MainViewModel.kt:129`

```kotlin
init {
    // ...
    // 启动先恢复持久化缓存，避免首帧先渲染空列表再重建。
    loadCachedLibrary()
    // 车机版：启动不做任何歌曲扫描——曲库只从缓存载入，
    // 扫描由下拉刷新或 U 盘插拔触发。
    viewModelScope.launch {
        UsbMountWatcher.events.collect {
            usbVolumeRescanJob?.cancel()
            usbVolumeRescanJob = viewModelScope.launch {
                delay(USB_VOLUME_RESCAN_DEBOUNCE_MS)
                if (settingsManager.libraryUsbMountAutoScan.first()) {
                    scanMusic(refreshMediaStore = false)
                }
            }
        }
    }
}
```

`loadCachedLibrary()`（`MainViewModel.kt:415`）在 `Dispatchers.IO` 上执行，不阻塞首帧：

```kotlin
fun loadCachedLibrary() {
    if (_libraryCacheLoaded.value || cachedLibraryLoadJob?.isActive == true) return
    cachedLibraryLoadJob = viewModelScope.launch(Dispatchers.IO) {
        repository.loadCachedLibrary()
        _libraryCacheLoaded.value = true
        preloadLibrarySearchSnapshot()
    }
}
```

### 5.5 播放服务：异步连接，失败只记日志

文件：`app/src/main/java/com/ella/music/viewmodel/PlayerViewModel.kt:276`

```kotlin
init {
    com.ella.music.data.PlaybackSourceNavigation.attach(getApplication())
    playerManager.connect()
    startPositionUpdates()
    observeCurrentSong()
    // ...
}
```

文件：`app/src/main/java/com/ella/music/player/ExoPlayerManager.kt:219`

```kotlin
fun connect() {
    if (connectJob?.isActive == true || controllerFuture != null) return
    connectJob = commandScope.launch {
        initialRestore.await()
        connectAfterRestore()
    }
}

private fun connectAfterRestore() {
    val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    val future = MediaController.Builder(context, sessionToken).buildAsync()
    controllerFuture = future
    Futures.addCallback(future, object : FutureCallback<MediaController> {
        override fun onSuccess(result: MediaController?) { /* ... */ }
        override fun onFailure(t: Throwable) {
            if (controllerFuture !== future) return
            controllerFuture = null
            AppLogStore.error(context, "PlayerController", "Failed to connect media controller", t)
        }
    }, context.mainExecutor)
}
```

服务本体：`app/src/main/java/com/ella/music/player/PlaybackService.kt:151`（继承 `MediaLibraryService`）

### 5.6 车机专属：强制全屏与系统栏重挂

文件：`app/src/main/java/com/ella/music/ui/display/CarSystemUi.kt:75`

```kotlin
fun applyFullscreen(window: Window) {
    runCatching {
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            setDecorFitsSystemWindows(false)
            // 隐藏系统栏
        } else {
            // API 24-29（Android 9 走这一支）：systemUiVisibility 沉浸式标记
        }
    }
}
```

全屏不能只设一次：车机语音、系统浮层、休眠唤醒都会把系统栏顶回来，因此 `MainActivity.setFullscreenEnabled`（`MainActivity.kt:422`）用 **2000ms 周期重挂**兜底，并在 `onWindowFocusChanged`（`:400`）与 `onPostResume` 重新套用。

### 5.7 分辨率自适应

`1920×1080 / density 160` 下，`EllaTheme`（`app/src/main/java/com/ella/music/ui/theme/EllaTheme.kt`）按窗口物理像素重算基准密度：

```kotlin
val adaptResult = remember(baseDensity.density, baseDensity.fontScale, displayZoom,
                           resolutionAdaptEnabled, effectivePreset, contentPixels, hostView) {
    computeResolutionAdapt(
        physicalWidthPx = contentPixels.widthPx,
        physicalHeightPx = contentPixels.heightPx,
        systemDensity = baseDensity.density,
        systemFontScale = baseDensity.fontScale,
        zoomFactor = displayZoom,
        adaptEnabled = resolutionAdaptEnabled,
        safeInsets = collectSafeInsets(hostView),
        preset = effectivePreset
    )
}

CompositionLocalProvider(
    LocalDensity provides adjustedDensity,
    LocalResolutionSpec provides resolutionSpec
) { content() }
```

预设枚举在 `app/src/main/java/com/ella/music/ui/display/ResolutionAdapt.kt`：`DEFAULT` / `CAR_LANDSCAPE` / `CAR_REAL` / `CAR_HIGH_DENSITY`。未显式选预设时，由 `DisplayCompatibility.resolvePreset`（`app/src/main/java/com/ella/music/ui/display/DisplayCompatibility.kt:35`）按设备形态决定基准画布。

真实车机锚点常量在 `core-density-adapter/src/main/kotlin/com/ella/music/core/adapter/CarScreenProfile.kt`（`RealCarAnchor`）：应用侧 density 1.83125 px/dp、系统侧 1.1625 px/dp。

---

## 6. 「启动不报错」的六道防线

| # | 防线 | 位置 | 作用 |
| --- | --- | --- | --- |
| 1 | Application 全链路兜底 | `EllaApp.kt:21-45` | 升级检测 / U 盘监听 / 日志 / 崩溃捕获各自独立 `runCatching`，单项失败只落 warn |
| 2 | DataStore 快照先行 | `MainActivity.kt:168` | 首帧前读主题、字体、系统栏、缩放，避免二次重建与主题跳变 |
| 3 | 启动不做曲库扫描 | `MainViewModel.kt:129` | 只恢复本地缓存，扫描交给下拉刷新 / U 盘插拔，避免冷启动 IO 峰值 |
| 4 | 播放连接异步容错 | `ExoPlayerManager.kt:227` | `MediaController` 连接失败只写错误日志，不抛异常、不崩进程 |
| 5 | 权限申请时机收敛 | `MainActivity.kt:501` | 通知权限等 `RESUMED` + 有焦点再申请，避开 ROM 忽略首帧弹窗 |
| 6 | API 28 分支正确 | `MainActivity.kt:473` | 写标签权限在 `≤Q` 才申请，适配 Android 9 车机 |

补充：`EllaApp` 注册了全局 `UncaughtExceptionHandler`，崩溃会写入 `AppLogStore`，可在应用内「日志」页导出诊断信息。

---

## 7. 实测验证记录（2026-12-22）

启动脚本输出：

```
[car1080p] starting emulator (attempt 1/3) ...
[car1080p] boot completed. Visible window: Android Emulator - car1080p:5554
```

安装与启动输出：

```
--- install ---
Performing Streamed Install
Success
--- launch ---
Events injected: 1
--- resumed activity ---
mResumedActivity: ActivityRecord{51caa7a u0 com.ella.music.car/com.ella.music.DefaultLauncherAlias t48}
--- process ---
u0_a68  2913  1870  4183180  218872  0  S  com.ella.music.car
--- crash buffer ---
（空）
--- fatal scan ---
（空）
```

体检脚本输出：

```
=== 1. device props ===
9
28
Physical size: 1920x1080
Physical density: 160
=== 5. crash buffer (must be empty) ===
CRASH_BUFFER_EMPTY=YES
=== 6. FATAL / AndroidRuntime in main log ===
NO_FATAL=YES
```

启动日志时间线：

```
08:44:33.809  I EllaApp : Application started
08:44:35.500  I .ella.music.ca: JIT allocated 101KB for stack maps of ... EllaAppScreenKt.EllaApp(...)
08:44:36.223  I PlaybackService: Decoder mode=auto-system-first
08:44:36.223  I PlaybackService: Audio output backend=0, bitDepth=0, sampleRate=0
08:44:36.439  I PlaybackService: PlaybackService created
```

界面正常渲染：首页（听音乐 / 我喜欢 / 艺术家 / 专辑 / 最近播放 / 文件夹层次结构 / 歌曲）与底部 mini 播放器（Imagine - John Lennon）均显示正常。

---

## 8. 资源回收

按项目规则，验收通过后 5 分钟内关闭本次由 AI 启动的进程：

```powershell
adb -s emulator-5554 emu kill          # 优雅关闭；超时 30 秒则 taskkill /F
./gradlew --stop                       # 停止 Gradle 守护进程，释放 6G 堆
```

复核：

```powershell
adb devices                              # 应为空
Get-Process emulator, qemu-system-x86_64 | Measure-Object   # 应为 0
./gradlew --status                       # 应为 No Gradle daemons are running
```

注意：`adb emu kill` 后可能残留 2 个 `emulator.exe` 启动器进程（父进程 + 子进程），需按启动时间确认是本次实例后再 `Stop-Process -Force`，避免误杀用户自己开的实例。

---

## 9. 常见问题

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `monkey` 报找不到包 | 装的是 `com.ella.music.kano` 或旧包 | 默认构建包名是 `com.ella.music.car` |
| 装包报 ABI 不匹配 | 用的是默认 ARM 包 | 重新 `assembleDebug -PellaAbi=x86_64 -PellaBuildNative=true` |
| 模拟器启动即退 | 快照损坏 | 加 `-no-snapshot-save`，或删 `car1080p.avd` 重建 |
| 首帧卡在启动图 | DataStore 读取慢 | 看 `EllaApp` 日志；快照读取是 IO 线程，正常应在秒级完成 |
| 播放页无声音 | 系统音量 0 / 静音 | 可视化仍会动画，不影响判定 |
| 应用级 GC 事件为 0 | 模拟器堆大于车机 | 模拟器复现不了车机 GC 风暴，量化指标以车机诊断日志为准 |

---

## 10. 相关文件索引

**宿主层（仓库外）**

- `D:\AppData\DevEnv\android-home\start_car1080p.ps1` — 启动模拟器
- `D:\AppData\DevEnv\scripts\emulator-test.ps1` — 装包 + 启动 + 崩溃检查
- `D:\AppData\DevEnv\scripts\emulator-verify.ps1` — 八项体检
- `D:\AppData\DevEnv\scripts\emu-car.ps1` — 切车机横屏 + 截图 + 崩溃缓冲区检查

**App 层（仓库内）**

| 文件 | 职责 |
| --- | --- |
| `app/src/main/AndroidManifest.xml` | Application / Activity / 播放服务 / 静态广播接收器声明 |
| `app/src/main/java/com/ella/music/EllaApp.kt` | Application 初始化与全局崩溃捕获 |
| `app/src/main/java/com/ella/music/MainActivity.kt` | 首帧快照、系统栏、全屏、权限 |
| `app/src/main/java/com/ella/music/EllaAppScreen.kt` | 根组合与导航、播放器浮层 |
| `app/src/main/java/com/ella/music/MainRoutes.kt` | 路由解析与深链 |
| `app/src/main/java/com/ella/music/ui/navigation/AppNavigation.kt` | NavHost 与起始目的地 |
| `app/src/main/java/com/ella/music/ui/theme/EllaTheme.kt` | 主题、字体、密度下发 |
| `app/src/main/java/com/ella/music/ui/display/ResolutionAdapt.kt` | 分辨率适配预设 |
| `app/src/main/java/com/ella/music/ui/display/DisplayCompatibility.kt` | 预设解析与可用画布 |
| `app/src/main/java/com/ella/music/ui/display/CarSystemUi.kt` | 车机系统栏 / 全屏 / leanback 判定 |
| `app/src/main/java/com/ella/music/ui/display/DisplaySettingsStore.kt` | 车机显示设置持久化 |
| `app/src/main/java/com/ella/music/viewmodel/MainViewModel.kt` | 曲库缓存恢复与扫描调度 |
| `app/src/main/java/com/ella/music/viewmodel/PlayerViewModel.kt` | 播放状态与各项设置桥接 |
| `app/src/main/java/com/ella/music/player/PlaybackService.kt` | MediaLibraryService 播放服务 |
| `app/src/main/java/com/ella/music/player/ExoPlayerManager.kt` | MediaController 连接与会话恢复 |
| `app/src/main/java/com/ella/music/data/scanner/UsbMountWatcher.kt` | U 盘热插拔监听 |
| `core-density-adapter/src/main/kotlin/com/ella/music/core/adapter/CarScreenProfile.kt` | 车机屏幕物理画像与真实车机锚点 |
| `app/build.gradle.kts` | applicationId / minSdk / targetSdk / ABI 分包配置 |
