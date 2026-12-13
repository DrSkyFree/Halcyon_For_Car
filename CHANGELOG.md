# 0.2.16

车机版把「外观与主页」下的设置重新分层，并把「使用设备 / 屏幕缩放与边距调整 / 分辨率适配」
三项调整的叠乘收敛为有界总量：三项同时开启时，界面既不会异常偏大，也不会异常偏小。

中文更新日志

### 变更

- **设置结构重组：新增「屏幕显示与字体」**：字体大小、字体设置、使用设备、屏幕缩放与边距调整、
  分辨率适配统一收进这一页；「外观与主页」只保留页面级入口，字号与显示相关的项不再散落。
- **「主题与显示」更名为「主题与界面」**：并把「系统栏与动画」「底栏入口」移入该页，
  主题、界面与系统栏三类内容归到一处。
- **「界面缩放」移入「屏幕缩放与边距调整」**：界面缩放与封面尺寸、四边边距同属屏幕缩放，
  在同一页调整更直观；页面内新增「当前生效缩放」，回显被收敛后的真实倍率。
- **功能跳转与设置内搜索同步**：新增「屏幕显示与字体」页面路由，搜索命中「字体大小」「使用设备」
  「界面缩放」「分辨率适配」时直达对应页面并高亮该条目；每个条目只保留一处入口。
- **三项显示调整相互兼容（核心修复）**：
  - 总密度倍率有界：界面缩放与分辨率适配的叠乘总量收敛在设备允许的密度区间内，
    超出部分自动回落，不再出现「放大后内容溢出屏幕」或「缩小后字小到看不清」；
  - 边距参与基准推导：分辨率适配按扣掉四边边距后的可用画布推导密度，
    加大边距不会把内容挤成一团；
  - 排版按最终画布推导：缩放后画布变窄时列宽与栏位重新计算，不再沿用旧画布的布局；
  - 形态决定基准预设：未手动选择适配预设时，设备形态自动决定基准（车机横屏 / 车机竖屏）；
  - 字号不与界面缩放叠乘过头：总文本倍率上限 175%，超出部分按比例回落到字号项上。

English changelog

### Changes

- **Settings regrouped: a new "Screen display and fonts" page**: font size, font settings, the
  device profile, screen scaling and margins, and the resolution adapter now live on one page;
  "Appearance and home" only keeps page-level entries instead of scattering font and display
  items across the tree.
- **"Theme and display" is now "Theme and interface"**, and it takes over "System bars and
  animations" and "Bottom dock entries" so theme, interface and system-bar settings sit together.
- **"Interface zoom" moved into "Screen scaling and margins"**: interface zoom belongs with the
  cover size and the screen margins, and the page now shows the effective zoom that is really
  applied after the compatibility bounds are applied.
- **Navigation and in-app search follow the new structure**: the new page has its own route, and
  searching for "font size", "device profile", "interface zoom" or "resolution" now opens the
  owning page and highlights that row; every entry keeps exactly one place to live.
- **The three display adjustments now cooperate (core fix)**:
  - the total density multiplier is bounded by the device band, so zooming in can no longer
    overflow the screen and zooming out can no longer shrink the text into unreadability;
  - the screen margins take part in the density baseline, so larger margins no longer squeeze
    the content;
  - the layout is derived from the final canvas, so a narrower canvas after zooming recomputes
    column widths and panes instead of reusing the old ones;
  - the device profile picks the matching adaptation baseline unless a preset was chosen
    manually;
  - font size and interface zoom no longer stack without a limit: the total text multiplier is
    capped at 175% and the overflow falls back onto the font size setting.

# 0.2.15

车机版把发行流水线彻底从原生工具链里解放出来：三个模块的原生库全部改为预编译随仓库分发，
发行构建不再下载 1.3 GB 的 NDK/CMake，也不再现场编译；顺带安装包又小了几十 KB。

中文更新日志

### 变更

- **发行流水线不再需要 NDK 与 CMake**：TagLib、FFmpeg JNI 桥、应用自身的 Oboe 通道
  之前还会现场编译，发行流水线因此要额外下载约 1.3 GB 的 NDK 与 CMake
  （实测 18~26 秒，网络一抖就是好几分钟）。现在这四个原生库都随仓库分发，
  构建时不再触发任何 CMake 任务。
- **预编译产物增加来源校验**：预编译的代价是「源码改了、产物没改」会静默通过，
  旧二进制一路带到用户设备上。新增 `gradle/native-prebuilt.json` 与
  `tools/verify_native_prebuilts.py`，每次构建前比对原生源码与预编译产物的哈希，
  对不上直接中止并提示如何重编；发行流水线里也会在构建前先查一遍，失败得更快。
- **Oboe 原生库一并入库**：Oboe 是 prefab-only 包，它的原生库只由「应用有原生构建」
  这条路径打进 APK。应用不再现场编译后若不同步入库，运行时的音频通道会直接加载失败。
- **安装包再小一点**：APK 里的 `libc++_shared.so` 换成 FFmpegKit AAR 自带的裁剪版，
  并逐个核对了应用与 Oboe 需要的 55 个 STL 符号全部命中；
  arm64 安装包减少 95.6 KB，armeabi-v7a 减少 114.6 KB。

English changelog

### Changes

- **The release pipeline no longer needs the NDK or CMake**: TagLib, the FFmpeg JNI bridge
  and the app's own Oboe channel were still compiled from source, so the release pipeline
  had to download about 1.3 GB of NDK and CMake on top of the build (18-26 seconds on a
  good network, several minutes when the network stalls). All four native libraries are
  now distributed with the repository and no CMake task runs during a release build.
- **Prebuilt libraries are now checked against their sources**: the price of prebuilt
  binaries is that "the source changed but the binary did not" passes silently and the
  stale binary ships to the device. `gradle/native-prebuilt.json` and
  `tools/verify_native_prebuilts.py` compare the hashes of the native sources and the
  prebuilt artifacts before every build and abort with instructions when they diverge;
  the release pipeline runs the same check up front so failures show up faster.
- **Oboe's native library is shipped as well**: Oboe is a prefab-only package whose
  native library only reaches the APK through a native build in the app. Without adding
  it to the repository, the audio path would fail to load at runtime.
- **A slightly smaller package**: `libc++_shared.so` in the APK is now the stripped copy
  shipped by the FFmpegKit AAR, and all 55 STL symbols needed by the app and by Oboe
  were checked to be present. The arm64 package shrinks by 95.6 KB and armeabi-v7a by
  114.6 KB.
# 0.2.14

车机版修正了上一版引入的流水线回退：NDK / CMake 的缓存步骤实测是净负收益，已移除。
发行构建的墙钟时间因此回到上一版的水平。

中文更新日志

### 变更

- **移除 NDK / CMake 的流水线缓存**：上一版认为 NDK（约 1.2 GB）与 CMake（约 100 MB）
  是发行流水线最重的两次下载，于是按版本号做了缓存。实测下来这条缓存并不划算：
  未命中时 job 结束前要为约 1.5 GB 的缓存上传付出 320 秒，而 runner 直接用 sdkmanager
  安装只要 19~25 秒；命中时也仍要完整下载一遍。缓存既没省掉下载，还额外多付了一次
  上传（或一次等量的下载），因此这一版改回直接安装。
- **实测**：移除该步骤后，整条流水线从 805 秒降到 507 秒（-37%），
  剩下的耗时几乎全在 Kotlin 编译与 R8 上。
- **记录构建耗时方差的实测结论**：上一版 `:app:assembleRelease` 从 317 秒涨到 413 秒，
  按任务粒度拆开是 Kotlin 编译 73 → 107 秒、R8 混淆 92 → 174 秒。两次运行用的是同一套
  runner 镜像与同一档规格，而那一版的改动只会让 R8 的输入变小（移除了 bcprov 与
  material-icons-extended），产物 APK 也确实小了 654 KB——输入更少却更慢，只能是
  GitHub 托管 runner 宿主机在高峰期的性能波动，不是代码问题。
- **补充体积与构建分析文档**：新增「流水线耗时构成」一节，逐项列出两次运行的
  分步耗时、缓存步骤的收益核算，以及该结论的复现方式。

English changelog

### Changes

- **The NDK / CMake pipeline cache is gone**: the previous release cached the NDK
  (about 1.2 GB) and CMake (about 100 MB) by version, assuming they were the heaviest
  downloads of the release pipeline. Measurement showed the cache never pays off: on a
  miss the job has to upload roughly 1.5 GB before it can finish, which cost 320
  seconds, while installing them straight from sdkmanager takes 19 to 25 seconds; on a
  hit they still have to be downloaded in full. The cache saved no download and added
  an upload (or an equally sized download), so this release installs them directly.
- **Measured**: with the step gone the whole pipeline went from 805 seconds down to
  507 seconds (-37%); what is left is almost entirely Kotlin compilation and R8.
- **The build-time variance is now documented**: the previous release's
  `:app:assembleRelease` went from 317 to 413 seconds. Broken down per task, the
  Kotlin compilation took 73 -> 107 seconds and the R8 shrinking 92 -> 174 seconds.
  Both runs used the same runner image and the same machine size, while that release's
  changes could only make R8's input smaller (bcprov and material-icons-extended were
  dropped) and the resulting APK really was 654 KB smaller. Less input but slower means
  the GitHub-hosted runner host was contended; it is not a code regression.
- **The size and build analysis document grew a pipeline section**: it now lists the
  per-step timings of both runs, the cost/benefit accounting of the cache step, and how
  to reproduce the numbers.

# 0.2.13

车机版做了一轮安装包体积与发行流水线优化：arm64 安装包再减 654 KB，
发行构建不再现场编译 TagLib。

中文更新日志

### 变更

- **内置歌词字体子集化**：内置的 Inter Bold 原本带完整的拉丁 / 希腊 / 西里尔字形（410 KB），
  实际只用来渲染歌词里的拉丁字母与数字。现在只保留真正用得到的字符集，
  字体文件缩到 59 KB，OFL 许可证文件保留。
- **启动图标与 Hi-Res 徽标改用 WebP**：这三张图原本是明显超采样的 PNG / JPG
  （loli 启动图标 1254²、Hi-Res 徽标 1153²），改成按实际显示尺寸降采样并转 WebP，
  合计从 618 KB 降到 103 KB。资源名不变，设置页与启动器上的引用完全不受影响。
- **应用与启动器图标矢量精简**：关于页插图与默认启动器前景是同一份 562 条路径，
  坐标按整数取整后重排（视口 1536，取整误差在 432 px 图标下不足 0.3 px，
  与原路径逐像素一致），路径数据从 234 KB 降到 122 KB。
- **移除 BouncyCastle 残留依赖**：车机版早已下线 SMB / FTP / SFTP 远程曲库
  与 opencc4j 繁简转换，但 `bcprov` 依赖、以及当初给 jsch / smbj / opencc4j 写的
  混淆保留规则还留着，属于纯残留，一并清掉。
- **发行构建不再现场编译 TagLib**：两个车机架构的 TagLib 产物改为随仓库分发，
  构建时直接使用。实测本地双架构源码编译要 74 秒，CI 的 runner 更慢。
- **流水线缓存 NDK 与 CMake**：NDK 约 1.2 GB、CMake 约 100 MB，版本固定，
  按版本号缓存后命中即跳过下载。
- **新增体积与构建分析文档**：`docs/车机版体积与构建优化.md` 记录每个数字的来源
  与测量方法，并给出 FFmpegKit 替换方案的量化评估（预计还能再减 5~6 MB，
  但需要重编 FFmpeg 并自研 JNI 桥接层，属独立工程）。

English changelog

### Changes

- **The bundled lyric font is subsetted**: Inter Bold shipped the full Latin/Greek/Cyrillic
  glyph set (410 KB) although it is only used to render Latin letters and digits inside
  lyrics. Only the characters that can actually appear are kept now, bringing the file
  down to 59 KB; the OFL licence file is kept.
- **Launcher icons and the Hi-Res badge switch to WebP**: three of them were clearly
  oversized PNG/JPG files (the loli launcher icon was 1254², the Hi-Res badge 1153²).
  They are now downsampled to their real display size and encoded as WebP, from 618 KB
  down to 103 KB in total. Resource names are unchanged, so nothing in the settings or
  on the launcher needs to be touched.
- **Vector artwork is slimmed down**: the About hero and the default launcher foreground
  are the same 562-path drawing. Its coordinates are now rounded to integers and the path
  data re-laid out (viewport 1536, so the rounding error stays below 0.3 px on a 432 px
  icon and the result is pixel-identical to the original), halving the path data from
  234 KB to 122 KB.
- **The leftover BouncyCastle dependency is gone**: the car build already dropped the
  SMB/FTP/SFTP remote libraries and the opencc4j Chinese conversion, but the bcprov
  dependency and the keep rules written for jsch/smbj/opencc4j were still around.
  They were pure leftovers and are removed as well.
- **The release build no longer compiles TagLib from source**: the TagLib binaries for
  both car architectures are now distributed with the repository and used as-is.
  Compiling them locally took 74 seconds for both ABIs, and CI runners are slower.
- **The pipeline caches the NDK and CMake**: the NDK is about 1.2 GB and CMake about
  100 MB. Both are version-pinned, so caching them by version skips the download.
- **New size and build analysis document**: docs/车机版体积与构建优化.md records where
  every number comes from, how to measure it, and gives a quantified evaluation of
  replacing FFmpegKit (another 5-6 MB, but it needs a rebuilt FFmpeg and a hand-written
  JNI bridge, so it stays a separate project).

# 0.2.12

车机版接入 Car-Music 的音乐模式音频焦点方案：导航播报与语音助手播报不再打断音乐，
来电临时暂停、挂断自动续播。

中文更新日志

### 变更

- **接入车机音频焦点方案（音乐模式）**：新增 `core-audio-focus` 模块，
  由它统一申请与释放系统音频焦点，并感知焦点回调、来电状态、系统活跃播放流三类事件。
  Media3 自带的焦点处理同步关闭，避免两个焦点客户端互相抢占、播放被随机打断。
- **导航播报与语音助手播报只压低音量，不再打断播放**：
  车机的语音助手根本不走 Android 音频焦点，导航播报又常用"允许 duck"的方式抢焦点，
  被 duck 的一方收不到任何焦点事件——这些场景过去只能靠猜。
  新方案改为直接看系统活跃播放流的 usage，
  命中语音助手（usage=ASSISTANT）与导航播报（usage=ASSISTANCE_NAVIGATION_GUIDANCE）时
  把音乐压低到 30%，播报结束后再还原；多个来源同时压低时会逐一配对释放。
- **来电临时暂停、挂断自动续播**：焦点被临时抢占时先压低音量，
  3 秒内拿不回来才升级为暂停；焦点永久丢失则暂停且不自动恢复。
  用户自己按下的暂停不会被焦点事件重新拉起。
- **焦点只在播放时占用**：开始播放才申请焦点，停止播放立即释放，
  不再常驻占用焦点去影响导航、电话等车机系统应用。
- **「关闭音频焦点」开关实时生效**：该开关现在直接门控新模块的申请与事件消费，
  切换后立即生效，不再需要重启播放服务。

English changelog

### Changes

- **Car audio focus handling (music mode) is now in place**: a new `core-audio-focus` module
  owns requesting and releasing the system audio focus and senses three kinds of external
  events — focus callbacks, call state, and the system's active playback streams. Media3's
  built-in focus handling is switched off accordingly, so the two focus clients no longer
  fight each other and interrupt playback at random.
- **Navigation guidance and voice-assistant announcements duck the music instead of
  interrupting it**: a car voice assistant does not go through the Android audio focus API at
  all, and navigation guidance usually grabs focus in a "duck is allowed" way that leaves the
  ducked app completely blind. Those cases used to be guesswork. The new module watches the
  usage of the system's active playback streams instead and ducks the music to 30% when it
  sees assistant TTS (usage=ASSISTANT) or navigation guidance
  (usage=ASSISTANCE_NAVIGATION_GUIDANCE), restoring the level once the announcement ends.
  Several simultaneous sources are tracked and released one by one.
- **Incoming calls pause temporarily and resume afterwards**: a transient focus loss ducks
  first and only escalates to a pause if the focus is not back within 3 seconds; a permanent
  focus loss pauses without auto-resuming. A pause the user triggered themselves is never
  undone by a focus event.
- **The focus is held only while music plays**: it is requested when playback starts and
  released as soon as playback stops, instead of being held permanently and getting in the way
  of navigation or phone apps on the head unit.
- **The "disable audio focus" switch now takes effect immediately**: it gates the new module's
  focus requests and event consumption directly and no longer needs the playback service to
  restart.

# 0.2.11

车机版下线 USB DAC 独占模式，并取消听歌统计两项阈值的手动调整入口。

中文更新日志

### 变更

- **USB DAC 独占模式整体下线**：设置里的「USB DAC 独占模式」开关删除，
  随之清掉的是整条独占链路——USB 设备路由控制器、AAudio Exclusive 会话与状态、
  渲染层的独占开流分支，以及原生 Oboe 层里"请求 Exclusive + 绑定设备 +
  禁止重采样"的那套参数（JNI 签名同步收窄为共享模式）。
  音频输出后端（系统 / AAudio / OpenSL ES）、位深与采样率设置全部保留，
  车机常用的这些能力不受影响。
- **听歌统计的「播放比例」与「播放时长」不再可调**：「音频」页里这两个滑杆删除，
  对应的持久化键与备份恢复项一并移除。
  计入判定逻辑本身不变——仍是"达到 50% 或达到 3 分钟，满足其一即计入一次"，
  只是不再让用户手动改这两个数。

English changelog

### Changes

- **The USB DAC exclusive mode is gone**: the "USB DAC exclusive mode" switch is removed from
  the audio settings, and with it the whole exclusive chain — the USB device routing
  controller, the AAudio exclusive session and its status, the exclusive branch of the
  renderer's open path, and the native Oboe layer's "request Exclusive + pin the device +
  forbid resampling" parameters (the JNI signature is narrowed to shared mode accordingly).
  The audio output backend (system / AAudio / OpenSL ES), bit depth and sample rate
  settings are all kept, so what a head unit actually uses is unaffected.
- **The listening-stats "play ratio" and "play duration" are no longer adjustable**: both
  sliders are removed from the audio page, together with their persisted keys and their
  backup/restore entries. The counting rule itself is unchanged — a play still counts
  once it reaches 50% or 3 minutes, whichever comes first — users just cannot change
  those two numbers anymore.

