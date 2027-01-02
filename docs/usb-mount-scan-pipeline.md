# Halcyon 车机版：U 盘「挂载 → 扫描 → 读取 → 识别」全链路技术文档

> **用途**：把 Halcyon_For_Car（包名 `com.ella.music.car`）中外置卷（U 盘 / SD 卡）从「插上」到「曲库里能播、标签能识别」的全链路实现，整理成可复用的技术资产。
>
> **基线**：仓库 `Halcyon_For_Car_src`，`app` 版本 0.2.37；日志样本来自 0.2.35(78)。
> **锚点约定**：所有代码位置写作 `文件路径:行号`，相对仓库根目录。
> **语言约定**：车机版只发简体中文，文档正文中文；代码标识符保持英文原样。

---

## 一、日志分析：这份日志到底是什么，能证明什么

### 1.1 身份判定

附件 `RoadTune-log-20261218-080832.txt`（47 KB / 1259 行）**不是**内核挂载 trace、也不是 logcat 抓取，它是应用内「导出诊断报告」的产物：

| 报告行 | 来源代码 | 说明 |
|---|---|---|
| `Halcyon diagnostic info / Generated: / App version / Package / Device / Android` | `app/src/main/java/com/ella/music/data/AppLogStore.kt:290`（`buildDetailedReport`） | 报告头 |
| `== Device/build properties ==` + `Build.*` 28 项 | `AppLogStore.kt`（`appendDeviceProperties`） | 公开 Build 常量 |
| `-- getprop --` 全量 | 同上，`Runtime.exec("getprop")` | 系统全量属性 |
| `-- /system/build.prop --` … `-- /vendor/default.prop --`（5 个） | 同上，`BUILD_PROP_PATHS` | 逐个文件读，失败写 `<unreadable: FileNotFoundException>` |
| `Log count: 26 / Error count: 0 / Warning count: 1` | `AppLogStore.read(context)` 统计 | 应用**主动埋点缓冲**（`AppLogStore`）条数 |
| `== Logcat ==` | `AppLogcatCollector.dumpRaw()` | 见 1.2，**这一段是坏的** |

### 1.2 结论 A：logcat 段是「用法帮助」而不是日志（真 bug）

日志第 1175 行往后是 `logcat` 命令的 usage 文本，第一行就是 `Unrecognized Option`。

**根因**（`app/src/main/java/com/ella/music/data/AppLogcatCollector.kt:141` `startLogcat`）：

```kotlin
val uidCommand = buildList {
    add("logcat"); add("-v"); add("threadtime")
    add("--uid=$uid")                 // ← 本机 ROM 的 logcat 不支持
    if (dumpOnly) add("-d")
    ...
}
val pidCommand = buildList {
    add("logcat"); add("-v"); add("threadtime")
    add("--pid=$pid")                 // ← 本机支持，但只有前者失败才轮到这里
    ...
}
return runCatching {
    ProcessBuilder(uidCommand).redirectErrorStream(true).start()
}.getOrElse {
    ProcessBuilder(pidCommand).redirectErrorStream(true).start()
}
```

两个事实叠加：

1. **本机 `logcat` 不认 `--uid`**。日志里 `logcat` usage 文本列出了 `--pid=<pid>`，**没有 `--uid`**
   （API 28 / toybox logcat 尚无 `--uid` 选项）。
2. **fallback 永远不会触发**。`ProcessBuilder.start()` 在这里**不抛异常**——进程正常启动了，
   打印 usage 后退出。所以 `runCatching` 判定为成功，`--pid` 那条命令根本没跑。
   加上 `redirectErrorStream(true)`，stderr 的 usage 文本被当成「日志内容」原样写进报告。

**影响**：所有基于 `AppLogcatCollector` 的诊断报告，在 API 28 车机上 **logcat 段恒为垃圾**。
用户看到的「没有日志」不是没发生事，而是采集器根本没采到。这也解释了为什么这份"扫描日志"里
一条 `StorageRoots` / `DirectFs` / `UsbMountWatcher` 的记录都没有。

**修复方案**（改 `startLogcat`：把 `--uid` 降级为 `--pid`，并在输出里识别 usage 文本时重试）：

```kotlin
private fun startLogcat(dumpOnly: Boolean, tailLines: Int = 0): java.lang.Process {
    val pid = Process.myPid()
    val base = buildList {
        add("logcat"); add("-v"); add("threadtime")
        add("--pid=$pid")               // API 28+ 支持；--uid 在 API 28 上不存在
        if (dumpOnly) add("-d")
        if (dumpOnly && tailLines > 0) { add("-t"); add(tailLines.toString()) }
    }
    return runCatching { ProcessBuilder(base).redirectErrorStream(true).start() }
        .getOrElse { ProcessBuilder("logcat", "-v", "threadtime", "-d").redirectErrorStream(true).start() }
}
```

外加一道保险（`dumpRaw` / `dumpTail` 读取后判定）：

```kotlin
val output = process.inputStream.bufferedReader().use { it.readBoundedLogText(8 * 1024 * 1024) }
if (output.contains("Unrecognized Option") || output.startsWith("Usage: logcat")) {
    // 该 ROM 不支持这些选项 → 用最保守的裸命令重采一次
    return runCatching {
        ProcessBuilder("logcat", "-v", "threadtime", "-d")
            .redirectErrorStream(true).start()
    }.getOrNull()?.let { p -> p.inputStream.bufferedReader().use { it.readBoundedLogText(8 * 1024 * 1024) } }
        ?: "logcat 暂无可读内容\n"
}
```

> 备选方案：不依赖 logcat 选项，改为 `logcat -d -v threadtime` 全量拉取后，在
> `AppLogcatParser`（`AppLogcatCollector.kt:180+`）里按 pid 字段过滤。前者更省资源，后者兼容性最好。

### 1.3 结论 B：设备侧 U 盘能力已确认（属性 → 代码的对应）

日志里的 `getprop` 全量段落给出了这台车机的真实形态，直接对应到代码里的每一处判断：

| 属性 | 值 | 含义 | 对应代码 |
|---|---|---|---|
| `OTG_MODE` | `2` | USB 口处于 Host/OTG 模式，可挂外设 | `UsbMountWatcher` 的静态广播可被送达的前提 |
| `status_mnt_media_rw_udisk` | `6` | ROM 侧 U 盘已挂载且可读写（state=6） | `StorageRoots.fromMountDirectories` 找得到 `/mnt/media_rw/<卷名>` |
| `status_storage_emulated_0` | `6` | 内置存储已挂载 | `StorageRoots` 主卷来源 |
| `ro.sys.sdcardfs` | `1` | **sdcardfs 启用** → `/storage/<UUID>` 走 FUSE，legacy 权限即可直读 | `DirectFs` 用 `java.io.File` 直读 `/storage/<卷名>` 的前提 |
| `ro.mount.fs` | `EXT4` | 内置分区 ext4 | 与 U 盘无关，说明内置与外置文件系统不同源 |
| `sys.usb.state` / `ro.sys.usb.storage.type` | `mtp,adb` / `mtp` | **车机自身对 PC 是 MTP 设备模式**，不是 U 盘模式 | 说明车机 USB 口走的是 Host 侧挂载，与 MTP 无关 |
| `init.svc.usbd` | `stopped` | USB *device* 守护进程停 | 同上，MTP 不在工作 |
| `ro.sys.usb.bicr` / `ro.sys.usb.charging.only` | `no` / `yes` | 不强制仅充电 | U 盘可被识别为存储设备 |

**关键推论**：这台车机（MTK MT6771 / alps spm8666p1_64_car，Android 9 API 28）上，
U 盘走的是 `vold + sdcardfs` 的经典挂载路径 → 挂载点落在 `/storage/<UUID>` 或 `/mnt/media_rw/<UUID>`。
这正是 `StorageRoots.MOUNT_BASES = listOf("/storage", "/mnt/media_rw")`（`StorageRoots.kt:48`）的由来。

### 1.4 结论 C：样本版本比仓库当前版本旧

日志 `App version: 0.2.35 (78)`，而仓库 `CHANGELOG.md` 顶部已是 `0.2.37`。
说明这份诊断报告来自**较早的安装包**，其 `logcat` 段为空是必然的（1.2 的 bug 在 0.2.35 已存在）。

### 1.5 下次要拿到"真·扫描日志"怎么做

1. 先修 `AppLogcatCollector.startLogcat`（1.2 的 diff）；
2. 车机「设置 → 日志」里打开日志抓取开关（`AppLogcatCollector.setEnabled`，按需启停，避免常驻吃内存）；
3. 插 U 盘，等待 5 秒轮询周期 + 1.5 秒重扫去抖；
4. 导出报告，logcat 段应能看到这些标签行：

| 标签 | 出现时机 | 关键内容 |
|---|---|---|
| `UsbMountWatcher` | 挂载/拔出/内容变化 | `Volume event: Mounted(/storage/XXXX)` |
| `StorageRoots` | 枚举卷 | 挂载点列表 |
| `DualChannelFs` | 双通道扫描 | `FS channel scan failed`（仅失败时） |
| `MusicScanner` | 扫描编排 | `enumerateAudioFiles mediaStore=… filesystemFallback=… fs=… fsDuplicated=… merged=…` |
| `TwoStageScan` | 两阶段 | `Quick scan completed: found=… cacheHits=…` / `TwoStageScan completed: total=…` |

---

## 二、全链路总览

### 2.1 端到端时序

```
                        ┌──────────────── 进程启动 ────────────────┐
  Android 9 车机        │ EllaApp.onCreate()                      │
                        │   └─ UsbMountWatcher.start(this)        │
                        │        ├─ 静态广播接收器（Manifest）      │
                        │        └─ 指纹轮询协程（5s→20s 退避）   │
                        └────────────────────┬───────────────────┘
                                             │ SharedFlow<UsbVolumeEvent>
  U 盘插入 ──────────────────────────────────┤
  vold 挂载                                   ▼
  /storage/<UUID>                   MainViewModel:153 events.collect
  /mnt/media_rw/<UUID>                    └─ 去抖 1.5s → scanMusic(refreshMediaStore=false)
                                                   │
                                                   ▼
                             MusicRepository.scan()  (MusicRepository.kt:257)
                                                   │
                                                   ▼
                             TwoStageScanCoordinator.scan()  (TwoStageScanCoordinator.kt:55)
                                │
             ┌─────────────────┴──────────────────────────────┐
             │ STAGE 1  Quick Scan                            │ STAGE 2 Enrich
             ▼                                                ▼
   MusicScanner.enumerateAudioFiles()              PersistentMetadataCache 命中判断
     ├─ MediaStore 查询（主卷）                       └─ AudioTagRepository.readTags()
     ├─ 文件系统兜底（自定义目录）                            ├─ file:// → ParcelFileDescriptor.open
     ├─ 双通道 FS 层 ← 关键                              └─ content:// → ContentResolver.openFileDescriptor
     │    ├─ DirectFs（直读外置卷）                        LyricoAudioTagReaderWriter
     │    └─ SafFs（SAF 授权目录）                        WavMetadataReader / EmbeddedArtworkReader
     └─ mergeMediaStoreWithFsEntries()（跨通道去重）
             │
             ▼
   MediaStoreAudioItem → Song（shallow）→ 补全 → publishLibrarySnapshot → 落盘缓存
             │
             ▼
   Song.playbackUri() → ExoPlayer / Media3 播放（file:// 或 content://）
```

### 2.2 阶段责任表

| 阶段 | 入口 | 核心类型 | 产物 |
|---|---|---|---|
| 0 权限 | `AllFilesAccess.isGranted` | — | 所有文件访问 / legacy 存储权限 |
| 1 挂载感知 | `UsbMountWatcher.start` | `UsbVolumeEvent` | Mounted / Ejected / ContentChanged |
| 2 卷枚举 | `StorageRoots.discover` | `StorageRoot` | 可直读卷挂载点列表 |
| 3 遍历 | `DualChannelFs.scan` | `FileEntry` | 跨通道去重后的文件条目 |
| 4 编排 | `MusicScanner.enumerateAudioFiles` | `MediaStoreAudioItem` | 全量音频条目 |
| 5 识别 | `TwoStageScanCoordinator.scan` + `AudioTagRepository` | `Song` | 带标签/时长/封面的歌曲 |
| 6 去重 | `DedupKeys.aliases` | 别名键集合 | 同文件跨通道只留一条 |
| 7 入库 | `MusicRepository` + `PersistentMetadataCache` | 曲库快照 | 内存曲库 + 落盘缓存 |
| 8 播放 | `Song.playbackUri()` | `Uri` | `file://` / `content://` / MediaStore URI |

### 2.3 数据形态的三次转换（复用时最容易踩的地方）

```
java.io.File / DocumentsContract 文档
      │  DirectFs / SafFs
      ▼
FileEntry(path, uri, absolutePath, volumeIds, relativePath, displayName,
          mimeType, sizeBytes, modifiedMs, source)          ← storage/FileEntry.kt:30
      │  toFsAudioEntry()                                   ← data/scanner/FsLibrarySource.kt:23
      ▼
MediaStoreAudioItem(id, title, artist, album, …, source=FS_DIRECT|FS_SAF)
      │  toShallowSong() / 补全
      ▼
Song(id, title, artist, album, albumId, duration, path, fileName, …)
```

**关键约定**：FS 通道条目的 `id` 是 **路径哈希取负**（`FsLibrarySource.kt:39`），
`id <= 0` 表示"不是 MediaStore 行"，下游据此走文件路径而不是 MediaStore URI
（见 `ScannerMediaItems.kt` 的 `toShallowSong`：`safeDuration <= 0L && id <= 0L` 直接丢弃）。

---

## 三、逐段代码解剖

### 3.1 前提：权限模型

`app/src/main/java/com/ella/music/data/AllFilesAccess.kt`

```kotlin
fun isGranted(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
             PackageManager.PERMISSION_GRANTED ||
         ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
             PackageManager.PERMISSION_GRANTED
```

Manifest 声明（`app/src/main/AndroidManifest.xml:10-16`）：

```xml
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="29" tools:ignore="ScopedStorage" />
<uses-permission android:name="android.permission.MANAGE_EXTERNAL_STORAGE" tools:ignore="ScopedStorage" />
<uses-feature android:name="android.hardware.usb.host" android:required="false" />
```

`settingsIntents(context)`（`AllFilesAccess.kt:36`）给出**逐级降级**的跳转链：
本应用 AFS 页 → 系统 AFS 列表页 → 本应用详情页。车机 ROM 常常不实现带 package 的 action，
不降级就会「一点就崩」——这是复用时必须照抄的细节。

### 3.2 Stage 1 — 挂载感知：`UsbMountWatcher`

`app/src/main/java/com/ella/music/data/scanner/UsbMountWatcher.kt`

**双来源设计**（`:34-44` 注释）：

1. **系统广播**：`MEDIA_MOUNTED` / `MEDIA_UNMOUNTED` / `MEDIA_EJECTED` / `MEDIA_SCANNER_FINISHED`；
2. **指纹轮询**：兜底"广播没送到"的 ROM。

```kotlin
sealed interface UsbVolumeEvent {
    data class Mounted(val path: String) : UsbVolumeEvent
    data class Ejected(val path: String) : UsbVolumeEvent
    data class ContentChanged(val path: String) : UsbVolumeEvent
}
```

**为什么必须轮询**：直读通道（`DirectFs`）**没有变更通知**（`File` API 无 observer），
只能靠卷根目录指纹感知变化。

**轮询节奏**（`:56-58`）：

```kotlin
const val DEFAULT_POLL_INTERVAL_MS = 5_000L        // 有活动
const val MAX_IDLE_POLL_INTERVAL_MS = 20_000L     // 空闲退避上限
```

轮询循环（`:96-124`）要点：
- 有变化 → 立刻回到 5s 快间隔；
- 无变化 → `idleIntervalMs * 2`，上限 20s（**压低空闲 CPU**）；
- 收到系统广播 → `fastPollRequested = true`，下一轮立刻回到快间隔。

**指纹快照**（`:198-214`）：

```kotlin
val roots = runCatching { StorageRoots.discoverForPolling(context) }.getOrDefault(emptyList())
return roots.filter { !it.primary && it.isAvailable }.associate { root ->
    root.dir.absolutePath to StorageMountRules.volumeFingerprint(
        lastModified = runCatching { root.dir.lastModified() }.getOrDefault(0L),
        childCount   = runCatching { root.dir.list()?.size ?: 0 }.getOrDefault(0)
    )
}
```

注意这里用的是 `discoverForPolling` 而非 `discover`——**轮询路径不做"目录里是否有音频"的探测**，
否则每 5 秒就要读一遍 U 盘，既费电还可能唤醒待机盘。

**广播注册**（`:176-196`）：API 33+ 必须用 `Context.RECEIVER_EXPORTED`（系统广播来自系统进程，
普通 flag 收不到）；`ACTION_MEDIA_EJECTED` 没有 framework 常量，用官方 action 字符串硬编码。

**静态接收器**（`:217-220` + `AndroidManifest.xml:173-186`）：

```xml
<receiver android:name=".data.scanner.UsbMountEventReceiver" android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.MEDIA_MOUNTED" />
        <action android:name="android.intent.action.MEDIA_UNMOUNTED" />
        <action android:name="android.intent.action.MEDIA_EJECTED" />
        <action android:name="android.intent.action.MEDIA_SCANNER_FINISHED" />
        <data android:scheme="file" />
    </intent-filter>
</receiver>
```

> 静态注册的理由写在 Manifest 注释里：**车机 ROM 的广播分发不稳定，动态注册可能整轮都收不到挂载事件**。
> 两条通道（静态 + 运行时注册）最终都汇入 `UsbMountWatcher.dispatch(intent)`（`:146-156`）。

### 3.3 Stage 2 — 卷枚举：`StorageRoots` / `StorageVolumeCompat` / `StorageMountRules`

`app/src/main/java/com/ella/music/storage/StorageRoots.kt`

**两条来源，合并去重**（`:57-64`）：

```kotlin
fun discover(context: Context): List<StorageRoot> {
    val merged = LinkedHashMap<String, StorageRoot>()
    fromStorageManager(context).forEach { merged.putIfAbsent(it.dir.absolutePath, it) }
    fromMountDirectories(probeAudio = true).forEach { merged.putIfAbsent(it.dir.absolutePath, it) }
    return merged.values.filter { it.isAvailable }
}
```

1. `fromStorageManager`（`:81-107`）：`StorageManager.getStorageVolumes()`（API 24+），
   能拿到 UUID 与展示名；2. `fromMountDirectories`（`:109-137`）：按**挂载点名**兜底。

**为什么需要兜底**：车机 ROM 挂载点名极不统一，常见 `1A2B-3C4D`（UUID 形态）、`1234`（短标识）、
`usb0`、`udisk0`、`disk1`、`sdcard0`。系统卷表拿不全时要靠目录名补齐
（正则见 `StorageMountRules.kt:17-19`）。

**兜底的准入门槛**：目录必须「可读 **且** 含音频文件」才纳入（`containsAudioFiles`，`:139-166`），
避免把系统目录当音乐卷；探测深度 2 层、最多 200 个条目（`:51-54`）。

**版本兼容层** `StorageVolumeCompat`（`storage/StorageVolumeCompat.kt`）——API 28 上的关键反射：

| 目标 | API 30+ | API 28 做法 |
|---|---|---|
| 挂载路径 | `getDirectory()` | 反射 `getPath()` → `getPathFile()`（`:58-73`） |
| UUID | `getUuid()` / `getStorageUuid()` | 反射 `getUuid()`（`:75-88`） |

设计原则写得很明确：**失败就返回 null，宁可这个卷不出现，也不用猜出来的路径去扫盘**。

**纯规则层** `StorageMountRules`（`storage/StorageMountRules.kt`，不引用 `android.*`，可单测）：

```kotlin
val MOUNT_CANDIDATE_PATTERN: Regex = Regex(
    """^(?:[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}|[0-9A-Fa-f]{8}|[0-9A-Fa-f]{4}|sdcard\d*|usb\d+|udisk\d*|disk\d+)$"""
)
const val INTERNAL_MOUNT_PREFIX = "/storage/emulated"
const val INTERNAL_SELF_MOUNT = "/storage/self"

fun volumeFingerprint(lastModified: Long, childCount: Int): Long = lastModified * 31L + childCount.toLong()

fun combineFingerprints(fingerprints: List<Long>): Long =
    fingerprints.fold(0L) { acc, value -> acc * 31L + value }

data class VolumeFingerprintDiff(val mounted: List<String>, val ejected: List<String>, val changed: List<String>)
```

> **指纹设计的两个要点**（`:36-44` 注释）：
> ① 只取**根目录一层**的 mtime 与直接子项数——递归求指纹等于每轮全量扫描，得不偿失；
> ② 乘 31 是为了让「子项数变了但 mtime 没变」也落进不同指纹。

### 3.4 Stage 3 — 遍历：直读通道 / SAF 通道 / 双通道编排

#### 3.4.1 直读通道 `DirectFs`（`storage/DirectFs.kt`）

> 文档原话：**"这是 Android 9 上发现 U 盘音乐的唯一可靠路径——API 28 的 MediaStore 没有多卷支持，
> U 盘根本不会被索引。"**（`DirectFs.kt:14-16`）

```kotlin
class DirectFs(
    private val roots: List<StorageRoot>,
    private val maxDepth: Int = DEFAULT_MAX_DEPTH,      // 12
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,  // 200_000
    private val parallelism: Int = DEFAULT_PARALLELISM  // 8
)
```

遍历策略（`scan()` `:49-79` + `listDirectory()` `:77-140`）：

| 策略 | 实现 | 为什么 |
|---|---|---|
| 只扫外置卷 | `roots.filter { it.isAvailable && !it.primary }` | 主卷由 MediaStore 覆盖，否则同一批内置歌曲被两条通道各收一遍 |
| 目录级并发 | `Channel<DirectoryTask>(UNLIMITED)` + N 个 worker | 固定并发度，避免 U 盘随机读被打乱 |
| 跳过隐藏文件 | `if (name.startsWith('.')) return@forEach` | 车载 U 盘上多为系统垃圾 |
| 跳过 0 字节文件 | `if (size <= 0L) return@forEach` | 取消拷贝留下的空壳，进流水线只白占一次标签解析 |
| 单目录失败只跳过该目录 | `runCatching { task.dir.listFiles() }.getOrNull() ?: return` | 车机上这张盘可能有一半是坏目录 |
| 软链回环防护 | `visitedDirs.add(child.canonicalPath)` | `/storage/self/primary` 之类会导致无限递归 |
| 深度与条目上限 | 12 层 / 20 万条 | 防止异常目录把扫描拖死 |

条目构造（`:120-133`）：

```kotlin
FileEntry(
    path = child.absolutePath,
    uri = Uri.fromFile(child).toString(),
    absolutePath = child.absolutePath,
    volumeIds = task.root.identifiers.ifEmpty { listOf(task.root.volumeId) },
    relativePath = childRelative,          // 卷内相对路径
    displayName = name,
    mimeType = AudioMime.of(name),         // 按扩展名推，不信 ROM 的 MIME
    sizeBytes = size,
    modifiedMs = runCatching { child.lastModified() }.getOrDefault(0L),
    source = FsSource.DIRECT
)
```

#### 3.4.2 SAF 通道 `SafFs`（`storage/SafFs.kt`）

> 直读**看不见**"用户只授权了 U 盘某个子目录"的场景，SAF 是那一场景的**唯一入口**；
> 反过来直读能覆盖整卷而 SAF 只能覆盖被授权的目录。**两条通道互补，因此都要有。**

关键差异与实现：

| 项 | DirectFs | SafFs |
|---|---|---|
| 并发度 | 8 | 4（`SafFs.kt:215`，跨进程调用更贵） |
| 投影列 | — | 只查 5 列（`:208-214`）：多查一列就多一次跨进程序列化，几万文件上是线性放大 |
| 缺列容错 | — | 一律 `getColumnIndex` 安全取值，不因 provider 缺列整目录报废（`:92-96`） |
| 卷内路径来源 | 遍历累计 | **documentId 的冒号后半段**（`:194-199`）——只有它能和直读/MediaStore 对齐 |
| 变更通知 | 无 | `registerContentObserver(treeUri, notifyForDescendants=true)` + 500ms 防抖（`:164-184`） |

`SafFs.observeChanges()` 的注释值得复用时照抄：

> 挂在 tree uri 上的 observer，U 盘拔出时 provider 会先失联，observer 会随之收到一次变更通知，
> 正好用于触发重扫；加 500ms 防抖，是因为一次拷贝几千首歌会连续触发几百次 onChange。

#### 3.4.3 双通道编排 `DualChannelFs`（`storage/DualChannelFs.kt`）

```kotlin
suspend fun scan(onProgress: ((Int) -> Unit)? = null): List<FileEntry> {
    val sources = listOfNotNull(direct, saf)
    if (sources.isEmpty()) return emptyList()
    val seen = HashSet<String>()
    val merged = ArrayList<FileEntry>()
    var succeeded = 0
    var firstFailure: Throwable? = null
    sources.forEach { source ->                       // 串行，不并行
        val result = runCatching { when (source) { is DirectFs -> source.scan(); is SafFs -> source.scan(onProgress) } }
        result.onSuccess { items ->
            succeeded++
            items.forEach { entry ->
                val aliases = entry.aliases()
                if (aliases.isEmpty() || aliases.none { seen.contains(it) }) {
                    aliases.forEach { seen.add(it) }
                    merged += entry
                    onProgress?.invoke(merged.size)
                }
            }
        }.onFailure { error -> if (firstFailure == null) firstFailure = error }
    }
    if (succeeded == 0) { firstFailure?.let { throw it } }   // 一路成功即算成功
    return merged
}
```

**三条设计决策**（`:11-25` 注释）：

1. **顺序：先直扫后 SAF**——直扫更快，且拿到的 `file://` 对本地播放器更友好；SAF 后跑，重复项被去重键挡掉；
2. **串行不并行**——并行会同时抢 U 盘的顺序读带宽，在 FAT32 上反而更慢，而且串行才能让 `seen` 免加锁；
3. **一路成功即算成功**——SAF 授权过期这类局部问题不应该让整张音乐库清空。

### 3.5 Stage 4 — 编排：`MusicScanner.enumerateAudioFiles`

`app/src/main/java/com/ella/music/data/scanner/MusicScanner.kt:35`

```kotlin
suspend fun enumerateAudioFiles(
    includeFolders: List<String> = emptyList(),
    excludeFolders: List<String> = emptyList(),
    filesystemFallbackFolders: List<String> = includeFolders,
    filterVideoFiles: Boolean = true,
    refreshMediaStore: Boolean = false,
    includeExternalVolumes: Boolean = true
): List<MediaStoreAudioItem> = withContext(Dispatchers.IO) {
    if (refreshMediaStore) MediaStoreLibraryIndexer.refreshIndexedAudio(context, filesystemFallbackFolders)
    val items = queryMediaStoreAudioItems(...)                       // ① MediaStore
    val fallbackItems = filesystemFallbackAudioItems(...)             // ② 文件系统兜底
    val indexedItems = discoverUnindexedCustomFolderItems(...)       // ③ 未索引目录补扫
    val (merged, stats) = mergeMediaStoreAndFilesystemItems(...)     // ④ 合并
    val fsEntries = if (includeExternalVolumes) fsChannelAudioEntries(excludeFolders) else emptyList()  // ⑤ 双通道 FS
    val (mergedWithFs, fsStats) = mergeMediaStoreWithFsEntries(merged, fsEntries)                      // ⑥ 跨通道去重
    mergedWithFs.map { it.withLocalFileSnapshot() }                   // ⑦ 校正 size/mtime
}
```

**⑤ 的入口**（`:97-114`）：

```kotlin
internal suspend fun fsChannelAudioEntries(excludeFolders: List<String>): List<FsAudioEntry> {
    val roots = runCatching { StorageRoots.discover(context) }.getOrDefault(emptyList())
    val dual = DualChannelFs.create(context, roots, persistedExternalTreeUris()) ?: return emptyList()
    val entries = runCatching { dual.scan() }.getOrDefault(emptyList())   // 失败不抛
    ...
}
```

**SAF 授权目录的选取策略**（`persistedExternalTreeUris()`，`:116-141`）——这是很容易做错的一段：

1. 优先用用户在「扫描设置 → U 盘目录」里**显式添加**的音乐目录（`SettingsManager.usbFolderUris`）；
2. 没配置时回退到"全部非主卷授权目录"（避免老设备曲库变空）；
3. **排除 `primary`**——主卷由 MediaStore 覆盖，重复遍历既慢又会产生同一首歌的第二条记录。

### 3.6 Stage 5 — 识别：格式判定 → 两阶段补全 → 标签读取

#### 3.6.1 格式判定 `AudioMime`（`storage/AudioMime.kt`）

纯函数，无 `android.*` 依赖，可单测（`app/src/test/java/com/ella/music/storage/AudioMimeTest.kt`）。

三个必须知道的判定：

```kotlin
/** audio/mp4 既可能是 AAC（有损）也可能是 ALAC（无损），只看 MIME 会误判 → 判定依据是扩展名 */
private val LOSSLESS_EXTENSIONS = setOf("flac","alac","wav","wave","aiff","aif","aifc","afc","ape","dsf","dff","dsdiff","wv","tta","mpc","shn")

/** mp4 不在视频白名单里：它同时承载 m4a 音频 */
private val VIDEO_EXTENSIONS = setOf("mkv","webm","avi","mov","flv","wmv","mpg","mpeg","3gp","3g2","ts","m4v","vob","ogv","rmvb","rm","mts","m2ts")

/** octet-stream 走扩展名二次确认：U 盘上的 flac/ape 大量被报成 octet-stream */
fun isAudioCandidate(mimeType: String?, fileName: String): Boolean {
    val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
    if (normalizedMime.startsWith("audio/")) return true
    val extension = extensionOf(fileName)
    return normalizedMime == OCTET_STREAM && extension in audioExtensions
}
```

扩展名白名单共 34 种（`:19-58`）：mp3/mp2/mpga、flac、alac、ogg/oga/opus/spx、aac、m4a/m4b/m4r/m4p/mp4、
wav/wave、wma/asf、aiff/aif/aifc/afc、ape、dsf、dff/dsdiff、dts/dtshd、wv、tta、mpc、shn、mka、amr、mid/midi。

#### 3.6.2 两阶段扫描 `TwoStageScanCoordinator`（`data/scanner/TwoStageScanCoordinator.kt`）

事件模型（`:20-42`）：`Started` → `QuickProgress` → `QuickCompleted` → `EnrichProgress`/`EnrichBatchCompleted` → `FullyCompleted`（或 `Error`）。

**STAGE 1 Quick Scan**（`:88`）：

```kotlin
val items = scanner.enumerateAudioFiles(...)                    // 枚举
for (item in items) {
    // 外置卷 FS 通道条目不参与「自定义目录」筛选：
    // U 盘是独立来源，用户选了某个内置目录并不代表不要 U 盘上的歌；但排除目录仍然生效。
    val folderAllowed = if (item.source.isExternalFsChannel)
        item.path.isAllowedByFolderFilters(emptyList(), excludeFolders)
    else
        item.path.isAllowedByFolderFilters(includeFolders, excludeFolders)
    if (!folderAllowed) continue
    val normalizedPath = item.path.trim().lowercase()
    if (normalizedPath.isBlank() || !seenPaths.add(normalizedPath)) continue
    val shallow = item.toShallowSong(minDurationMs) ?: /* 兜底构造 */
    // ① 命中落盘元数据缓存
    val cached = cache.get(shallow)
    // ② 命中上一轮曲库（size + mtime 都没变才迁移）
    val prev = previousByPath[normalizedPath]
    if (prev != null && prev.fileSize == shallow.fileSize && prev.dateModified == shallow.dateModified && …) { … }
}
```

**STAGE 2 标签补全**（`:194`）：

```kotlin
val songsToEnrich = quickSongs.filter { song ->
    !cache.contains(song) || song.needsMetadataPlaceholderRefresh(
        folderNameAsAlbumWhenMissing = folderNameAsAlbumWhenMissing,
        folderAlbumConfirmed = cache.isFolderAlbumConfirmed(song),
        cachedDurationMs = cache.cachedDuration(song)
    )
}
val semaphore = Semaphore(workerCount)     // workerCount = availableProcessors().coerceIn(2, 6)
for (chunk in songsToEnrich.chunked(batchSize)) {   // batchSize = 64
    val chunkResults = coroutineScope {
        chunk.map { song -> async(Dispatchers.IO) { semaphore.withPermit { enrichSong(song) } } }.awaitAll()
    }
    // 增量落盘：脏 256 条且距上次保存 ≥ 10s 才 save()
}
```

`needsMetadataPlaceholderRefresh`（`:296-311`）的四条刷新条件：

```kotlin
(duration <= 0L && (cachedDurationMs ?: 0L) <= 0L) ||           // 时长为 0（vendor MediaStore 没解码）
LibraryNormalizer.isGeneratedUnknownArtistPlaceholder(artist) ||
LibraryNormalizer.isGeneratedUnknownAlbumPlaceholder(album)  ||
(!folderAlbumConfirmed && hasFolderLookalikeAlbum(folderNameAsAlbumWhenMissing))
```

> 注释里的经验值得复用：**"缓存里已经有时长就不必再刷新，否则 U 盘歌曲每轮扫描都会被全量重解析。"**

#### 3.6.3 标签读取 `AudioTagRepository`（`data/metadata/AudioTagRepository.kt`）

**两条文件打开路径**（`withPfd`，`:474-488`）——这是 U 盘场景的关键分叉：

```kotlin
private suspend fun <T> withPfd(path: String, mode: Int, block: suspend (ParcelFileDescriptor) -> T): T? =
    withContext(Dispatchers.IO) {
        if (path.isContentAudioSource()) {                     // SAF 通道：content://
            val resolver = appContext?.contentResolver ?: return@withContext null
            val accessMode = if (mode == ParcelFileDescriptor.MODE_READ_ONLY) "r" else "rw"
            return@withContext resolver.openFileDescriptor(Uri.parse(path), accessMode)?.use { pfd -> block(pfd) }
        }
        val file = File(path)                                   // 直读通道：绝对路径
        if (!file.exists() || !file.isFile) return@withContext null
        ParcelFileDescriptor.open(file, mode).use { pfd -> block(pfd) }
    }
```

> 原注释（`AudioTagRepository.kt:247-252`）：
> **"SAF 通道（U 盘授权目录）的路径是 `content://` URI，不是本地文件路径。这里过去用 `File(path).exists()`
> 判断可读性，content:// 路径一律不存在，曲库的所有归类维度都会是 0。"**
> 这条坑务必照抄规避。

读取栈：

| 层 | 位置 | 职责 |
|---|---|---|
| `AudioTagRepository` | `:91` | 缓存 + 回退编排（`tagsCache`/`coverDataCache`/`lyricsCache`，LruCache 64/8K/16K） |
| `LyricoAudioTagReaderWriter` | `:332` | 真正的 tag 解析（lyrico-audiotag 模块，native） |
| `WavMetadataReader` | `data/metadata/WavMetadataReader.kt` | WAV 专用补齐（Lyrico 对 WAV 常常返回空 tag） |
| `EmbeddedArtworkReader` | `data/metadata/EmbeddedArtworkReader.kt:33` | 内嵌封面（也支持 content:// 的 `openFileDescriptor`） |

**缓存键是「入口是否可读」的唯一闸门**（`AudioTagRepository.kt:256`）：

```kotlin
private fun cacheKey(path: String, contentStamp: String? = null): String? =
    when {
        path.isContentAudioSource() -> "content:$path" + (contentStamp?.let { ":$it" } ?: "")
        path.startsWith("file://") || path.startsWith("/") -> {
            val file = File(path.removePrefix("file://"))
            if (!file.exists() || !file.isFile) null
            else "${file.absolutePath}:${file.lastModified()}:${file.length()}"
        }
        else -> null          // http(s) / 空路径 → 整体短路
    }
```

> 注释（`AudioTagRepository.kt:243-255`）记录了历史坑：**过去用 `File(path).exists()` 判断，
> content:// 路径一律不存在，`cacheKey` 恒为 null → 整条识别链短路 → U 盘歌曲歌手/专辑恒为空。**
> 复用时务必把 cacheKey / withPfd 都按 URI scheme 分叉。

**失败与降级策略**（复用价值很高）：

| 点 | 位置 | 策略 |
|---|---|---|
| `readWithFallback` | `:229` | `runCatching { block(primary) }`，捕获普通异常 → 记 `Log.d` → 返回 null |
| `OutOfMemoryError` | `:229` | **不吞、直接抛出**——避免把内存压力误判成「无封面」并永久缓存成缺失 |
| `hasUsefulTagData` | `:266` | 18 个文本字段任一非空，或 `trackNumber/discNumber != null`，或 `durationMs > 0`，或 `customTags` 非空，否则视为「无标签」 |
| WAV 合并 | `:274` `mergeMissingFieldsFrom` | Lyrico 对 WAV 常返回「非 null 但全空」，用 `WavMetadataReader` 逐字段非空优先补齐 |
| 封面三段兜底 | `EmbeddedArtworkReader.kt:47-68` | ① `FileInputStream` 直读（ID3v2/FLAC/RIFF）→ ② `RandomAccessFile`（MP4 `covr`/WAV chunk）→ ③ ffmpeg CLI |
| 标签体上限 | `EmbeddedArtworkReader.kt:27` | `MAX_TAG_READ_BYTES = 32 * 1024 * 1024L`（防止畸形标签撑爆内存） |
| ID3v2 图片判定 | `EmbeddedArtworkReader.kt:197` | 按**字节魔数**（JPEG/PNG/WebP/GIF/BMP）判定，不依赖 `pictureType=3`，能取到 >1MB 或 type≠3 的封面 |

`AudioTagInfo` 字段（`:22-51`）：`title/artist/album/albumArtist/composer/arranger/lyricist/producer/copyright/
language/songwriters/genre/year/trackNumber/discNumber/comment/lyrics/ttmlLyrics/replayGain…`。

#### 3.6.4 补全优先级：`MusicRepository.withRepositoryTags`

`app/src/main/java/com/ella/music/data/repository/MusicRepository.kt:1129`
（这是 `enrichSong = { song -> song.withRepositoryTags() }` 的实现，也是整条链路的「识别大脑」）：

| 字段 | 优先级（从左到右取第一个非空） |
|---|---|
| 歌手 | 标签 artist → WAV artist → 曲库已有 artist（**需过 `isStaleDerivedValue` 反陈旧检查**）→ 文件名解析 artist → `"Unknown Artist"` |
| 专辑 | 标签 album → WAV album → 已有 album → `""`（由 `withFinalLibraryFallbacks`（`:1266`）决定是否用父目录） |
| 专辑艺术家 | 缺失时回落主艺术家，避免同专辑被拆开 |
| 标题 | 标签 title → WAV title → 已有 title → 文件名解析 title → 去扩展名文件名 → 路径末段；**若标签 title 恰好等于文件名副本，则换成解析出的歌名** |
| 时长 | `tagInfo?.durationMs?.takeIf { it > 0L } ?: duration`（`:1194`） |
| 其余 | genre / year / composer / arranger / lyricist / producer / track / disc / customTags 同构回落 |

> 时长那行的原注释直指 U 盘场景：**「U 盘歌曲时长只能从标签读出，否则列表永远 0:00。」**

**文件名兜底与「陈旧值」检测**（`data/FileNameMetadataParser.kt`）：

```kotlin
object FileNameMetadataParser {
    enum class FileNameParseMode { OFF, ARTIST_FIRST, TITLE_FIRST }   // :11
    private val SEPARATORS = listOf(" - ", " – ", " — ", "－", "·")      // :42
    fun parse(fileName: String, mode: FileNameParseMode): ParsedFileName  // :51
    fun variants(fileName: String): Variants                            // :84 各模式下的候选 artist/title
    fun isStaleDerivedValue(value: String, currentMode: FileNameParseMode, variants: Any): Boolean  // :101
}
```

- 纯数字一侧视为音轨号，不拆分（`:63`）；无分隔符 → artist 空、title 为去扩展名；
- `isStaleDerivedValue`：值等于「另一种解析顺序」的候选 ⇒ 判为陈旧 ⇒ 必须重算。
  使用点：`MusicRepository.kt:1150-1155`（artist）、`:1175-1180`（title）、
  `TwoStageScanCoordinator.kt:315`（Stage1 决定是否复用上一轮结果）。

**文本清洗**（`data/LibraryNormalizer.kt:5`）：

| 函数 | 作用 |
|---|---|
| `cleanedTagText`（`:6`） | 剔除 `<unknown>`（`:48`）与乱码特征（`\uFFFD` / 「锟斤拷」，`:80`） |
| `cleanedArtistText`（`:12`） | 额外剔除 `Unknown Artist` / `未知歌手` / `未知艺术家`（`:51`） |
| `cleanedAlbumText`（`:18`） | 额外剔除 `Unknown Album` / `未知专辑`（`:64`） |
| `resolveLibraryAlbum`（`:106`） | 专辑最终判定（是否用父目录名兜底） |

### 3.7 Stage 6 — 跨通道去重：`DedupKeys` / `FileEntry`

**问题**：同一个物理文件在三条通道里形态各异：

- MediaStore 通道：`/storage/<卷>/Music/a.flac`
- 直读通道：`/storage/<挂载点>/Music/a.flac`
- SAF 通道：`content://…/document/<卷>:<相对路径>`

曲库按路径去重 ⇒ 同一首歌会入库两次。解法是**每条记录算一组别名键**，共享任意一个别名键即判为同一文件。

`storage/DedupKeys.kt`：

```kotlin
const val ABSOLUTE_PREFIX = "abs:"
const val VOLUME_PREFIX   = "vol:"
const val URI_PREFIX      = "uri:"

fun aliases(volumeIds: List<String>, relativePath: String, path: String): Set<String> {
    val result = LinkedHashSet<String>()
    val trimmed = path.trim()
    if (trimmed.isEmpty()) return result
    if (trimmed.startsWith("/")) result += ABSOLUTE_PREFIX + normalizedPathKey(trimmed)
    else if (trimmed.startsWith("content://", ignoreCase = true)) result += URI_PREFIX + trimmed.lowercase()
    val relative = relativePath.trim().trim('/').replace('\\', '/').lowercase()
    if (relative.isNotEmpty()) {
        volumeIds.filter { it.isNotBlank() }.forEach { token ->
            result += VOLUME_PREFIX + token.trim().lowercase() + ":" + relative
        }
        return result
    }
    // 没有显式卷内相对路径时（例如 MediaStore 条目），从绝对路径反推
    if (trimmed.startsWith("/")) {
        volumeIdAndRelativeFromAbsolutePath(trimmed)?.let { (volume, inferredRelative) ->
            if (inferredRelative.isNotEmpty()) result += VOLUME_PREFIX + volume.lowercase() + ":" + inferredRelative.lowercase()
        }
    }
    return result
}
```

`volumeIds` 之所以是 **List** 而不是 String：挂载点名与 UUID 可能不同（如 `1A2B-3C4D` vs `1234`），
两者都给出来能提高匹配率（`StorageVolumeCompat.describe` 的 `identifiers` 就是这个用途）。

卷标识与卷内相对路径的推导（`storage/FileEntry.kt:55-79`）：

```kotlin
fun volumeIdAndRelativeFromAbsolutePath(path: String): Pair<String, String>? {
    val segments = normalized.split('/').filter { it.isNotEmpty() }
    val primaryIndex = segments.indexOf("emulated")
    if (primaryIndex >= 0 && segments.getOrNull(primaryIndex + 1) == "0") return "primary" to segments.drop(primaryIndex + 2).joinToString("/")
    val selfIndex = segments.indexOf("self")
    if (selfIndex >= 0 && segments.getOrNull(selfIndex + 1) == "primary") return "primary" to segments.drop(selfIndex + 2).joinToString("/")
    val anchor = segments.indexOfFirst { it == "storage" || it == "media_rw" }
    if (anchor >= 0) {
        val volume = segments.getOrNull(anchor + 1)?.takeIf { it.isNotEmpty() } ?: return null
        return volume to segments.drop(anchor + 2).joinToString("/")
    }
    return null
}
```

> 归一化 key 一律小写 + 正斜杠（`normalizedPathKey`，`FileEntry.kt:45-47`）：
> Android 上路径大小写不敏感，`/Music/a.FLAC` 与 `/music/a.flac` 是同一个文件。

### 3.8 Stage 7 — 入库：`MusicRepository`

`app/src/main/java/com/ella/music/data/repository/MusicRepository.kt:257`

```kotlin
TwoStageScanCoordinator.scan(
    context = context, scanner = scanner, …,
    forceClearCache = fullRescan,
    previousSongs = previousSongs,
    fileNameParseMode = fileNameParseMode,
    enrichSong = { song -> song.withRepositoryTags() }        // ← 标签补全入口
).collect { event -> when (event) { … } }
```

事件消费：

| 事件 | 动作 |
|---|---|
| `QuickCompleted` | `publishLibrarySnapshot(generation, songs)` + `saveLibraryCacheTo(...)`（**先出曲库再补标签**） |
| `EnrichBatchCompleted` | 按 path 合并进当前曲库并再次发布（**增量 UI 更新**） |
| `FullyCompleted` | 发布最终快照 + `saveLibraryCacheTo` + `saveLocalScanBaseline` + 统计摘要 |

**空结果保护**（`MusicRepository.kt` 内 `preservePreviousLibrary`）：

```kotlin
val preservePreviousLibrary = !fullRescan && songs.isEmpty() && previousSongs.isNotEmpty()
val resolvedSongs = if (preservePreviousLibrary) previousSongs else event.allSongs
```

> U 盘刚拔出那一瞬间扫描必然为空，没有这条保护会把整张曲库清掉。

**`includeExternalVolumes = false` 的唯一使用点**（`MusicRepository.kt:385-394`，`refreshFolders`）：
文件夹歌单刷新时**不应该把整个 U 盘卷拉进来**——只重扫指定目录。

#### 3.8.1 落盘元数据缓存 `PersistentMetadataCache`

`app/src/main/java/com/ella/music/data/scanner/PersistentMetadataCache.kt`

| 项 | 值 / 规则 | 位置 |
|---|---|---|
| 缓存键 | `"${path.trim().lowercase()}|$fileSize|$dateModified"` | `:100` |
| 落盘文件 | `File(context.filesDir, "music_metadata_cache.json")` | `:97` |
| 版本 | `CACHE_VERSION = 2` | `:98` |
| 写盘方式 | 原子写（临时文件 + 替换） | `:77` |
| `put()` 前置校验 | `path` 非空、`fileSize > 0`、`dateModified > 0`，否则**不写缓存** | `:36-42` |
| 整批失效 | 落盘里的 `fileNameParseMode` 与当前模式不同 → `map.clear()` + `invalidatedByModeChange = true` | `:127-140` |
| `applyTo` 回落 | 缓存值空则保留浅 Song 原值；`duration > 0` 才覆盖；`customTags` 仅在 `customTagsLoaded` 为真时覆盖 | `:152` |

缓存记录字段（`CachedMetadata`，`:133`）：`path / fileSize / dateModified / title / artist / album /
albumArtist / genre / year / composer / arranger / lyricist / producer / trackNumber / discNumber /
duration / folderAlbumConfirmed / customTags / customTagsLoaded`。

> 缓存节流策略（`TwoStageScanCoordinator.kt:249`）：脏记录 ≥ 256 条**且**距上次保存 ≥ 10 秒才 `save()`，
> 扫描结束再落一次盘（`:277`）。

#### 3.8.2 曲库快照落盘（无 Room，JSON 单文件）

| 文件 | 内容 | 位置 |
|---|---|---|
| `music_library_cache.json` | 曲库快照（歌曲 + 专辑） | `data/repository/MusicLibraryCacheStore.kt:22` |
| `music_local_scan_baseline.json` | 本地扫描基线，用于 added/deleted/updated 增量对比 | `MusicLibraryCacheStore.kt:23`（`readLocalScanBaselineSongs` `:57`） |

全仓没有 Room / `@Entity`，**曲库持久化只有 JSON 快照这一条路径**——复用时若要接 Room，只需替换
`publishLibrarySnapshot` + `saveLibraryCacheTo` 两个落点，扫描链路完全不用动。

写入时机：`QuickCompleted` → 先发布快照再落盘（**快速阶段即可见曲库**）；
`EnrichBatchCompleted` → 按 path 覆盖当前快照对应条目（增量 UI 更新）；
`FullyCompleted` → 发布最终快照 + 落盘 + 写基线。

**去重发生在「枚举合并」阶段而不是入库阶段**，共三道：

1. `DualChannelFs.scan()`（直读 vs SAF 的别名去重）；
2. `mergeMediaStoreWithFsEntries()`（MediaStore vs FS 通道的别名去重，MediaStore 优先）；
3. `TwoStageScanCoordinator` 的 `seenPaths`（路径级再兜一层，键为 `item.path.trim().lowercase()`）。

### 3.9 Stage 8 — 播放读取：`Song.playbackUri()`

`app/src/main/java/com/ella/music/player/ExoPlayerManagerSupport.kt:83`

```kotlin
internal fun Song.playbackUri(): Uri {
    if (path.isUriAudioSource()) return path.toUri()                 // content:// / file:// / http(s)://
    if (onlineSource.isBlank() && path.startsWith("/") && id > 0L)
        return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)  // MediaStore 行
    return if (path.startsWith("/")) Uri.fromFile(File(path)) else path.toUri()            // FS 通道负 id 走这里
}
```

判定顺序很重要：FS 通道的 `id <= 0` ⇒ 不会误走 MediaStore URI。

### 3.10 UI 侧接线（三处）

| 场景 | 位置 | 行为 |
|---|---|---|
| 热插拔自动重扫 | `MainViewModel.kt:153-160` | `UsbMountWatcher.events.collect` → 取消上一个 job → `delay(1.5s)` → `scanMusic(refreshMediaStore = false)` |
| 下拉刷新（只扫 U 盘） | `MainViewModel.kt:210-235` `rescanUsbLibrary()` | 枚举 `removable && isAvailable` 卷 → 以它们为 includeFolders 重扫；**没插 U 盘时退回一次全量扫描**，保证下拉刷新永远有反馈 |
| 用户授权 U 盘目录 | `ui/folder/ScanSettingsScreen.kt:119-176` | `OpenDocumentTree` → `takePersistableUriPermission` → **回查 `persistedUriPermissions` 确认真的拿到了** → 存 URI → `scanMusic()` |

`ScanSettingsScreen.kt:130-137` 的注释是 SAF 授权的真坑：

> 部分车机 ROM 的 DocumentsProvider 会静默忽略取授权请求（不抛异常），
> 所以必须回查 persistedUriPermissions 才能确认持久授权真的拿到了。

对应实现（`storage/SafLocations.kt`）：

```kotlin
fun isAuthorized(context: Context, uri: Uri): Boolean = findPersisted(context, uri) != null

fun findPersisted(context: Context, uri: Uri): UriPermission? {
    val target = uri.toString()
    return context.contentResolver.persistedUriPermissions.firstOrNull { permission ->
        permission.isReadPermission && SafUriMatcher.matches(permission.uri.toString(), target)
    }
}
```

`SafUriMatcher`（`SafLocations.kt:56+`，纯 Kotlin 可单测）三件事：

- `matches(granted, target)`：完全一致，或目标落在已授予 tree 之下（部分 provider 只授予上一级）；
- `folderKey(uri)`：取 documentId 里的**卷内相对路径**做目录去重键——**不能带卷标识**，
  否则换 U 盘后 UUID 变了，重新授权会同时留下新旧两条同一目录的记录；
- `dedupeByFolder(uris)`：同一目录只保留最后一条（重新授权时新 URI 在最后，旧记录被替换）。

---

## 四、可复用清单

### 4.1 分级表

| 档 | 文件 | 依赖 `android.*`？ | 解决什么问题 | 复用方式 |
|---|---|---|---|---|
| **A 直接复制** | `storage/StorageMountRules.kt` | ❌ 纯 Kotlin | 挂载点名识别、卷指纹、指纹差异 | 原样复制进新项目（放 `util/` 或 `storage/`） |
| **A 直接复制** | `storage/DedupKeys.kt` | ❌ 纯 Kotlin | 跨通道去重别名键 | 原样复制 |
| **A 直接复制** | `storage/FileEntry.kt` | ❌ 纯 Kotlin | 统一文件模型 + 卷内路径推导 | 原样复制（连带 `FsSource`） |
| **A 直接复制** | `storage/AudioMime.kt` | ❌ 纯 Kotlin | 扩展名/MIME/无损/视频判定 | 原样复制 |
| **A 直接复制** | `storage/SafLocations.kt`（`SafUriMatcher` 部分） | ⚠️ 部分 | SAF 授权匹配 / documentId 解析 / 目录去重 | 复制 `SafUriMatcher`；`SafLocations` 保留 android 依赖 |
| **A 直接复制** | `data/FileNameMetadataParser.kt` | ❌ 纯 Kotlin | 无标签歌曲的歌手/歌名兜底 + 解析顺序切换后的陈旧值检测 | 原样复制（`variants` / `isStaleDerivedValue` 一起带走） |
| **A 直接复制** | `data/LibraryNormalizer.kt` | ❌ 纯 Kotlin | 占位符/乱码清洗、专辑最终判定 | 原样复制 |
| **A 直接复制** | `data/scanner/ScannerTagUtils.kt`（部分） | ❌ 纯函数 | `canonicalizeStoragePath` / `isPathInsideFolder` / `isAllowedByFolderFilters` / `replayGainForMode` | 复制这几个扩展函数 |
| **A 直接复制** | `data/AudioSource.kt` | ❌ 纯字符串 | `isContentAudioSource` / `isHttpAudioSource` 路径类型判定 | 原样复制 |
| **B 改造复制** | `storage/StorageRoots.kt` | ✅ | 卷枚举双来源 | 复制后改 `MOUNT_BASES` 与 `containsAudioFiles` 阈值 |
| **B 改造复制** | `storage/StorageVolumeCompat.kt` | ✅ | API 24~30 卷信息反射 | 原样可用；按目标 minSdk 调整 |
| **B 改造复制** | `storage/DirectFs.kt` | ✅ | 直读遍历 | 原样可用；按盘容量调 `maxEntries`/`parallelism` |
| **B 改造复制** | `storage/SafFs.kt` | ✅ | SAF 遍历 + 变更观察 | 原样可用 |
| **B 改造复制** | `storage/DualChannelFs.kt` | ✅ | 双通道合并去重 | 原样可用 |
| **B 改造复制** | `data/scanner/UsbMountWatcher.kt` | ✅ | 热插拔监听 + 指纹轮询 | 原样可用；`ACTION_MEDIA_EJECTED` 常量需保留 |
| **B 改造复制** | `data/scanner/FsLibrarySource.kt` | ✅ | FS 条目 → 扫描条目 | 需自备 `MediaStoreAudioItem` 等价模型 |
| **C 只读参考** | `data/scanner/MusicScanner.kt` | ✅ | 枚举编排 | 抄它的**编排顺序**与失败降级策略 |
| **C 只读参考** | `data/scanner/TwoStageScanCoordinator.kt` | ✅ | 两阶段扫描 | 抄"先出曲库再补标签"与缓存失效规则 |
| **C 只读参考** | `data/metadata/AudioTagRepository.kt` | ✅ | 标签读取 | 抄 `withPfd` 的双路径分叉 |
| **C 只读参考** | `data/scanner/PersistentMetadataCache.kt` | ✅ | 落盘元数据缓存 | 抄缓存键与失效条件 |

### 4.2 A 档文件的依赖关系（可整体打包复制）

```
StorageMountRules.kt   ← 无依赖
DedupKeys.kt           ← 依赖 FileEntry.kt 的 volumeIdAndRelativeFromAbsolutePath + normalizedPathKey
FileEntry.kt           ← 无依赖（仅 java.io / kotlin）
AudioMime.kt           ← 无依赖
SafUriMatcher          ← 无依赖（仅 java.io / java.util.Locale）
FileNameMetadataParser ← 无依赖
LibraryNormalizer      ← 无依赖
AudioSource.kt         ← 无依赖
ScannerTagUtils        ← 仅取纯扩展函数（canonicalizeStoragePath / isPathInsideFolder / isAllowedByFolderFilters / replayGainForMode）
```

> 这 5 个文件构成一个 **零 Android 依赖** 的内核，可以直接放进任何 JVM/Android 项目的
> `com.<pkg>.storage` 包，并在 JVM 单元测试里直接验证（仓库现有测试：
> `app/src/test/java/com/ella/music/storage/StorageMountRulesTest.kt`、
> `DedupKeysTest.kt`、`SafLocationsTest.kt`、`AudioMimeTest.kt`）。

### 4.3 最小移植骨架（新项目照此接线）

```
com/example/usb/
├── StorageMountRules.kt     (A 档，纯 Kotlin)
├── DedupKeys.kt             (A 档，纯 Kotlin)
├── FileEntry.kt             (A 档，纯 Kotlin)
├── AudioMime.kt             (A 档，纯 Kotlin)
├── SafUriMatcher.kt         (A 档，纯 Kotlin，从 SafLocations.kt 拆出)
├── StorageVolumeCompat.kt   (B 档)
├── StorageRoots.kt          (B 档)
├── DirectFs.kt              (B 档)
├── SafFs.kt                 (B 档)
├── DualChannelFs.kt         (B 档)
├── UsbMountWatcher.kt       (B 档)
└── UsbMountEventReceiver.kt (B 档，同文件内)
```

**接线清单**：

1. `Application.onCreate` → `UsbMountWatcher.start(this)`（对应 `EllaApp.kt:23`）；
2. `AndroidManifest` → 静态 receiver + `READ/WRITE_EXTERNAL_STORAGE`（或 `MANAGE_EXTERNAL_STORAGE`）；
3. `MainViewModel` → 订阅 `UsbMountWatcher.events`，去抖后触发扫描；
4. 扫描结果 → 自己的曲库模型（注意 **`id <= 0` 表示非 MediaStore 行**）；
5. 播放 → 记住 `content://` 通道的 URI 需要持久授权（`takePersistableUriPermission`）。

---

## 五、已知坑与修复建议

| # | 坑 | 位置 | 后果 | 处理 |
|---|---|---|---|---|
| 1 | `logcat --uid` 在 API 28 不存在，且 fallback 永不触发 | `AppLogcatCollector.kt:141` | 诊断报告 logcat 段恒为 usage 文本 | 见 §1.2 的 diff：改 `--pid` + 识别 usage 重试 |
| 2 | `content://` 路径用 `File(path).exists()` 判断可读 | `AudioTagRepository.kt:247`（历史坑，现已修） | 曲库所有归类维度为 0 | 统一走 `withPfd` 的 `contentResolver.openFileDescriptor` 分支 |
| 3 | SAF 授权 `takePersistableUriPermission` 静默 no-op | `ScanSettingsScreen.kt:130` | 用户以为授权成功，实际扫不到歌 | 回查 `persistedUriPermissions`（`SafLocations.isAuthorized`） |
| 4 | 目录去重键带卷 UUID | `SafUriMatcher.folderKey` | 换 U 盘后同一目录出现两条记录 | 去重键只用卷内相对路径 |
| 5 | 直读与 SAF 同时扫到同一文件 | `DualChannelFs.scan` | 同一首歌入库两次 | `DedupKeys` 别名键（卷 id + 卷内相对路径） |
| 6 | 轮询里做"目录是否含音频"探测 | `StorageRoots.discover` vs `discoverForPolling` | 每 5 秒读一次 U 盘，费电并可能唤醒待机盘 | 轮询路径必须用 `discoverForPolling` |
| 7 | 递归求卷指纹 | 早期设想 | 每轮全盘遍历 | 根目录 mtime × 31 + 直接子项数 |
| 8 | U 盘上的 flac/ape 被 ROM 报成 octet-stream | `AudioMime.isAudioCandidate` | 整张无损专辑漏掉 | octet-stream 走扩展名二次确认 |
| 9 | `audio/mp4` 混淆 AAC 与 ALAC | `AudioMime.isLossless` | 无损判定错误 | 无损判定依据扩展名而非 MIME |
| 10 | U 盘拔出瞬间扫描结果为空 | `MusicRepository` | 整张曲库被清空 | `preservePreviousLibrary` 保护 |
| 11 | 时长为 0 被当"坏文件"丢掉 | `ScannerMediaItems.toShallowSong` | 无损专辑整张不显示 | `id <= 0 && duration <= 0` 才丢，Stage 2 会补时长 |
| 12 | 广播分发不稳 / 直读无变更通知 | `UsbMountWatcher` | 插盘无反应 | 静态 receiver + 指纹轮询双保险 |
| 13 | `MediaStore` 在 API 28 不索引 U 盘 | `MusicScanner.fsChannelAudioEntries` | 只能扫到内置存储 | 外置卷必须走双通道 FS 层 |
| 14 | 0 字节文件进标签流水线 | `DirectFs.listDirectory` | 白占一次标签解析 | 直读通道直接跳过 `size <= 0` |
| 15 | SAF 通道封面兜底失效 | `AudioTagRepository.kt:131-134` | content:// 歌曲拿不到内嵌封面 | 兜底调用 `extractCoverArt(path)` **未传 context**，而 `EmbeddedArtworkReader.kt:33-34` 对 content:// 是 `context?.contentResolver ?: return null` → 必须传 context（`MusicCoverArtManager.kt:111` 是正确写法） |
| 16 | 文件不可见即「整体无标签」 | `AudioTagRepository.kt:260-262` | U 盘掉线时表现为「静默无标签」而不是报错 | `cacheKey` 返回 null → `readTags` 直接短路；需要在 UI 层区分「读不到」与「没标签」 |
| 17 | 时长恒为 0 且每轮重解析 | `TwoStageScanCoordinator.kt:296-303` | 列表永远 0:00，且全量 U 盘歌曲每轮重跑补全 | `duration <= 0 && cachedDuration <= 0` 恒真；`readQualityInfoBlocking`（`:168`）用 `MediaExtractor` 能拿时长，但**补全链路没有调用它**——复用时应把这条路补上 |
| 18 | 落盘缓存键与内容变更脱节 | `PersistentMetadataCache.kt:100` | 重新授权同一 U 盘不同子目录 → URI 变 → 旧缓存成孤儿（只增不减） | 缓存只随 `clear()` 清理；建议给缓存加 TTL 或容量上限 |
| 19 | 缓存键可能每轮都变 | `FsLibrarySource.kt:30` | 缓存永不命中，等于没有缓存 | `modifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis()` 兜底让 `dateModified` 每轮变化；应改成固定 0 而非当前时间 |
| 20 | DIRECT 与 SAF 双重收录同一首歌 | `DirectFs.kt:114` vs `SafFs.kt:187` | 曲库里出现两条同一首歌 | 直读给「uuid + 挂载名」，SAF 只给 documentId 卷段；若两者不是同一个串，别名无交集 → 去重失效。复用时应把挂载名与 uuid **双向补齐** |
| 21 | SAF 通道永远没有父目录专辑 | `LibraryNormalizer.parentFolderName`（`:88-98`） | SAF 来源歌曲一律 `Unknown Album` | 对 content:// 取父目录名需要从 documentId 的冒号后半段反推 |
| 22 | 解析顺序切换导致全量重解析 | `PersistentMetadataCache.kt:127-140` | 一次设置切换 = 一次完整重扫，成本随曲库线性放大 | 属设计取舍；车机曲库大时建议分批重解析 |
| 23 | SAF 授权目录回退可能引入非音乐目录 | `MusicScanner.kt:131-136` | 封面/歌词/导出目录被当音乐源扫入曲库 | 回退路径只认「非主卷 tree uri」，仍需按目录用途过滤 |
| 24 | ReplayGain 在 SAF 通道读不到 | `MusicScanner.kt:466-469` | content:// 歌曲 ReplayGain 恒为空 | 首行 `File(path).exists()` 对 content:// 恒 false → 直接返回 null |
| 25 | 扫描器层另有一套并行标签实现 | `MusicScanner.kt:24`、`:486` | content:// 的内存缓存键缺指纹，文件被替换后可能命中旧标签 | 扫描器自建的 `LyricoAudioTagReaderWriter` 不传 `contentStamp`；应统一走 `AudioTagRepository` |
| 26 | 未知占位符变体未覆盖 | `LibraryNormalizer.kt:51-73` | 如「未知演出者」等变体会被当真实歌手入库，维度计数失真 | 清洗表需按 ROM 实际写入的文案扩充 |

> 15–26 条来自静态代码勘察（标注了行号依据），**未做运行时复现**；复用时建议逐条在目标机型上验证。

---

## 六、验证清单

### 6.1 现有单元测试（可直接搬去新项目）

| 测试文件 | 覆盖 |
|---|---|
| `app/src/test/java/com/ella/music/storage/StorageMountRulesTest.kt` | 挂载点正则、内部路径排除、指纹计算、指纹 diff |
| `app/src/test/java/com/ella/music/storage/DedupKeysTest.kt` | 别名键生成、跨通道匹配、MediaStore 路径反推 |
| `app/src/test/java/com/ella/music/storage/SafLocationsTest.kt` | 授权匹配、documentId 解析、目录去重、百分号解码 |
| `app/src/test/java/com/ella/music/storage/AudioMimeTest.kt` | 扩展名→MIME、无损/视频判定、octet-stream 二次确认 |

### 6.2 设备侧验证（adb）

```bash
# 1. 看 U 盘是否被识别 + 挂载点在哪
adb shell getprop | grep -Ei "udisk|otg|usb|sdcardfs|mount"
adb shell ls -l /storage/ /mnt/media_rw/
adb shell "cat /proc/mounts | grep -Ei 'sdcardfs|fuse|exfat|vfat'"

# 2. 看应用是否收到挂载广播
adb shell dumpsys activity broadcasts | grep -A3 MEDIA_MOUNTED

# 3. 看扫描日志（修完 §1.2 之后）
adb logcat -v threadtime | grep -E "UsbMountWatcher|StorageRoots|MusicScanner|TwoStageScan|DualChannelFs"

# 4. 看 MediaStore 是否索引了外置卷（预期：API 28 上没有）
adb shell content query --uri content://media/external/audio/media --projection _id:_data | grep -i storage
```

### 6.3 真机功能验证步骤

1. 插 U 盘 → 5 秒内应出现 `UsbMountWatcher: Volume event: Mounted(...)`；
2. 再 1.5 秒去抖 → 自动重扫 → 曲库出现 U 盘歌曲；
3. 拷贝几首歌到 U 盘 → `ContentChanged` → 重扫 → 曲库更新；
4. 拔出 U 盘 → `Ejected` → 重扫 → **U 盘歌曲消失但内置歌曲保留**（`preservePreviousLibrary` 生效）；
5. 同一首歌同时被直读与 SAF 授权覆盖 → 曲库里**只有一条**（`DedupKeys` 生效）；
6. 插一张只授权了子目录的 U 盘 → 直读看不到该子目录时，SAF 通道仍能扫到。

---

## 七、代码索引表

| 文件 | 行数 | 职责 | 层级 |
|---|---|---|---|
| `app/src/main/java/com/ella/music/storage/StorageMountRules.kt` | 92 | 挂载点正则、内部路径排除、卷指纹、指纹 diff | 纯逻辑 |
| `app/src/main/java/com/ella/music/storage/StorageRoots.kt` | 166 | 卷枚举（系统卷表 + 挂载点名兜底） | Android |
| `app/src/main/java/com/ella/music/storage/StorageVolumeCompat.kt` | 108 | `StorageVolume` 跨版本反射封装 | Android |
| `app/src/main/java/com/ella/music/storage/DirectFs.kt` | 152 | 直读通道遍历 | Android |
| `app/src/main/java/com/ella/music/storage/SafFs.kt` | 236 | SAF 通道遍历 + 变更观察 | Android |
| `app/src/main/java/com/ella/music/storage/DualChannelFs.kt` | 105 | 双通道编排 + 跨通道去重 | Android |
| `app/src/main/java/com/ella/music/storage/FileEntry.kt` | 79 | 统一文件模型 + 卷内路径推导 | 纯逻辑 |
| `app/src/main/java/com/ella/music/storage/DedupKeys.kt` | 71 | 跨通道去重别名键 | 纯逻辑 |
| `app/src/main/java/com/ella/music/storage/AudioMime.kt` | 141 | 扩展名/MIME/无损/视频判定 | 纯逻辑 |
| `app/src/main/java/com/ella/music/storage/SafLocations.kt` | 137 | SAF 授权有效性 + URI 纯运算 | 混合 |
| `app/src/main/java/com/ella/music/data/scanner/UsbMountWatcher.kt` | 220 | 热插拔监听 + 指纹轮询 | Android |
| `app/src/main/java/com/ella/music/data/scanner/MusicScanner.kt` | 490 | 扫描编排（MediaStore + 兜底 + 双通道） | Android |
| `app/src/main/java/com/ella/music/data/scanner/FsLibrarySource.kt` | 108 | FS 条目适配 + 与 MediaStore 合并 | 混合 |
| `app/src/main/java/com/ella/music/data/scanner/ScannerMediaItems.kt` | 185 | 扫描层数据模型 + 浅层 Song 构造 | 混合 |
| `app/src/main/java/com/ella/music/data/scanner/MediaStoreLibraryIndexer.kt` | 133 | MediaStore 索引触发与路径重建 | Android |
| `app/src/main/java/com/ella/music/data/scanner/TwoStageScanCoordinator.kt` | 330 | 两阶段扫描 + 缓存命中 + 并发补全 | Android |
| `app/src/main/java/com/ella/music/data/scanner/PersistentMetadataCache.kt` | 300 | 落盘元数据缓存与失效 | Android |
| `app/src/main/java/com/ella/music/data/metadata/AudioTagRepository.kt` | 640 | 标签/封面/歌词读取与缓存 | Android |
| `app/src/main/java/com/ella/music/data/metadata/EmbeddedArtworkReader.kt` | 200+ | 内嵌封面字节级解析（ID3v2/FLAC/MP4/WAV + ffmpeg 兜底） | 混合 |
| `app/src/main/java/com/ella/music/data/FileNameMetadataParser.kt` | 120 | 文件名解析 artist/title + 陈旧值检测 | 纯逻辑 |
| `app/src/main/java/com/ella/music/data/LibraryNormalizer.kt` | 120 | 文本清洗 / 占位符判定 / 专辑判定 | 纯逻辑 |
| `app/src/main/java/com/ella/music/data/scanner/ScannerTagUtils.kt` | 200 | 路径归一、目录过滤、ReplayGain 归一 | 纯逻辑 |
| `app/src/main/java/com/ella/music/data/AudioSource.kt` | 30 | 路径类型判定（content/http/file） | 纯逻辑 |
| `app/src/main/java/com/ella/music/data/repository/MusicLibraryCacheStore.kt` | — | 曲库 JSON 快照落盘 | Android |
| `app/src/main/java/com/ella/music/data/repository/LibraryCacheJson.kt` | 200+ | JSON 序列化 + 原子写 | 纯逻辑 |
| `app/src/main/java/com/ella/music/data/repository/MusicRepository.kt` | 1500+ | 曲库编排与入库 | Android |
| `app/src/main/java/com/ella/music/player/ExoPlayerManagerSupport.kt` | 120+ | `playbackUri()` 播放源解析 | Android |
| `app/src/main/java/com/ella/music/ui/folder/ScanSettingsScreen.kt` | 400+ | U 盘目录 SAF 授权 UI | Android |
| `app/src/main/java/com/ella/music/data/AppLogcatCollector.kt` | 210 | logcat 子进程采集（**§1.2 的 bug 在这**） | Android |

---

## 附：一句话总结

Halcyon 车机版的 U 盘链路是 **「静态广播 + 指纹轮询」感知挂载 → 「系统卷表 + 挂载点名兜底」枚举卷 →
「直读 + SAF」双通道遍历 → 「扩展名白名单 + octet-stream 二次确认」判定音频 → 「别名键」跨通道去重 →
「两阶段扫描」先出曲库再补标签 → 「落盘缓存 + 快照发布」入库** 的组合，
其中**纯逻辑层（`StorageMountRules` / `DedupKeys` / `FileEntry` / `AudioMime` / `SafUriMatcher`）零 Android 依赖，
可整体复制复用**，Android 层按上文骨架接线即可。