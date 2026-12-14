<!--suppress ALL -->

<h1 align="center">RoadTune</h1>

<p align="center">
  <b>一款贴近 MIUI / HyperOS 体验的 Android 音乐播放器</b>
</p>

<p align="center">
  <a href="https://github.com/Kifranei/Halcyon/releases"><img src="https://img.shields.io/github/v/release/Kifranei/Halcyon?style=flat&color=6750A4" alt="Version"></a>
  <a href="https://github.com/Kifranei/Halcyon/releases"><img src="https://img.shields.io/github/downloads/Kifranei/Halcyon/total?style=flat&color=orange" alt="Downloads"></a>
  <a href="https://github.com/Kifranei/Halcyon/commits"><img src="https://img.shields.io/github/last-commit/Kifranei/Halcyon?style=flat" alt="Last Commit"></a>
  <a href="README_en.md"><img src="https://img.shields.io/badge/Document-English-blue.svg" alt="EN"></a>
</p>

<p align="center">
  <a href="https://qm.qq.com/q/6MHSXRrjTq"><img src="https://img.shields.io/badge/QQ交流群-0084FF?style=flat&logo=qq&logoColor=white" alt="QQ Group"></a>
  <a href="https://t.me/HalcyonPlayer"><img src="https://img.shields.io/badge/Telegram-0084FF?style=flat&logo=telegram&logoColor=white" alt="Telegram"></a>
</p>

<p align="center">
  <b>本地音乐 · U 盘音乐 · 动态播放页 · 逐字歌词 · 状态栏歌词 · 车机适配</b>
</p>

---

## ✨ 项目简介

**RoadTune** 是一款基于 **Jetpack Compose、Miuix 和 AndroidX Media3** 构建的 Android 本地音乐播放器。

它以本地音乐和歌词体验为核心，提供 MIUI / HyperOS 风格界面、Compose 逐字歌词、状态栏歌词、动态封面、应用内均衡器、Monet 动态取色、U 盘音乐双通道扫描、音乐库统计、完整应用数据备份和高度可定制的播放页体验。

> **本仓库是车机版分支**，面向 Android 9.0（API 28）车机中控屏，在上游 Halcyon 基础上做了系统版本适配、车机形态适配、U 盘音乐支持与功能裁剪。完整差异见 [车机版说明](#-车机版说明halcyoncar)。

---

## 🚀 功能特性

### 🎵 音乐库与歌单

- 支持本地媒体库与自定义文件夹扫描，提供专辑、艺术家、文件夹、流派、年份、作曲家和作词家等多维度浏览；重构音乐库两阶段极速扫描机制：Stage 1 零开销浅层扫描数秒内呈现歌曲与封面，Stage 2 后台多协程并发补全深度标签，支持下拉刷新与文件夹管理联动自动扫描。
- 首次扫描前会询问是否启用全标签搜索：启用后可搜索作曲、作词、注释、别名和自定义标签；关闭后使用更快的基础媒体库扫描，仅搜索歌名、艺术家、专辑等基本信息。
- 音乐库只保留**本地**来源（系统媒体库 / 自定义文件夹 / U 盘），车机版不再接入任何远程曲库。
- 提供独立音乐库搜索页，支持歌曲、专辑、歌手、歌词、重复歌曲和全标签搜索，支持搜索历史、批量选择和范围选择。
- 支持本地歌单、收藏歌单、五星歌曲、歌单导入 / 导出、桌面快捷方式和自定义拖拽排序。
- 歌单与文件夹歌单可分别显示星级 / 红心筛选；音乐库支持列表、双列/多列与封面网格布局，可双指切换并在切换时尽量保持当前位置，侧边快速定位条支持拖动。
- 专辑识别会同时考虑专辑名与专辑艺术家，避免不同艺术家的同名专辑互相合并。
- 艺术家匹配与多源信息：支持自定义本地艺术家文件夹匹配，自动关联图片与视频背景；支持自定义艺术家分割符号（如 `/`、`;`、`&`、`、` 等），精确拆分与聚合合作曲目；支持从 Wikipedia、Last.fm 等多个数据源拉取艺术家简介与多语言信息，并可选择艺术家图片来源及优先级，内置 Cloudflare 验证交互 Sheet 以便安全重试。
- 艺术家静态封面与动态背景按自定义资源、独占/合作专辑艺术家、独占/合作歌曲艺术家的优先级智能匹配；支持多张封面轮播与 MP4/MKV/WebM/MOV 视频背景，同时包含图片与视频时优先播放视频。
- 专辑详情页支持独立的专辑介绍页面和手动编辑，支持从多个来源在线获取专辑介绍（每次可选择来源）；本地专辑优先写入同目录 `album.nfo` 的 `<review>`，目录不可写时自动保存到应用内。
- 支持音乐库统计分析、听歌日历、播放次数排行、听歌时长排行、格式分布和音质分布。
- 听歌统计可自定义计次所需的播放比例和播放时长；分析图表支持长按条目查看对应歌曲。
- 听歌历史与播放统计完整保留在本地；Last.fm 打卡功能已下线，但艺术家简介与图片仍可从 Last.fm 公开页面获取。
- 音乐库分析支持缓存与扫描后预热，较大的本地曲库也能更快打开统计页面。

### 🖼 播放页与动态封面

- 提供可指定的横屏播放样式，并支持分别显示或隐藏状态栏、导航栏以及保留被隐藏系统栏的布局占位，兼顾手机、平板、车机和超宽屏；ColorOS 手势栏场景也会保持底栏抬高。
- 新安装默认使用非沉浸圆角封面播放页；非 1:1 封面会按实际图片边界应用圆角。
- 支持动态视频封面，可按歌曲、专辑或全局 fallback 匹配视频封面。
- 支持自定义艺术家封面文件夹与多张封面轮播；长按艺术家封面进入画廊式全屏大图预览，支持左右滑动翻页检视多张封面、底部保存/分享药丸栏与 3 列缩略图画廊抽屉选择。
- 艺术家封面支持 MP4/MKV/WebM/MOV 本地视频作为动态背景，同时包含图片与视频时优先播放视频；长按预览页始终以视频作为首项（`1/xxx`），支持点击播放/暂停。
- 艺术家静态封面按自定义资源、独占/合作专辑艺术家、独占/合作歌曲艺术家的顺序选择。
- Apple Music 沉浸播放页支持「1:1 沉浸」正方形封面切换；MV 沉浸歌词模式支持进入时默认隐藏系统状态栏与导航栏。
- 支持全局自定义壁纸、开屏海报、自定义 Hi-Res 标识和播放页按钮轮廓。
- 支持 Beautiful Lyrics 风格动态背景，可应用于歌词页、平板横屏播放页和横屏封面页，并提供速度、模糊和亮度调节。
- Compose 歌词页支持 Apple Music 风格动态背景、逐词羽化上浮、弹簧换行与平滑重排，并保持沉浸式歌词 / 非沉浸播放页之间的一致过渡。
- Apple Music 流光支持独立速度调节；当前歌曲流光可统一延伸到首页、音乐库和各列表页，并与沉浸播放页 / 歌词页保持同一坐标与动画状态。
- 支持 Monet 动态取色，可从系统壁纸或当前歌曲封面生成全局强调色。
- 非沉浸播放页可为 Hi-Res / MQ 音质歌曲显示封面角标。
- 播放页支持跟手下拉关闭、动态背景、模糊背景、封面左右滑切歌和横屏队列封面切换；平板横屏可在底部播放条和紧凑导航条显示当前歌词，底栏可在普通、悬浮和液态玻璃样式间切换并自定义圆角/效果参数。
- 播放页提供流光、波形和分段刻度三种进度条，以及流光曲线 / RawS 镜像频谱可视化；音质、音频信息、回放增益和输出设备胶囊可分别配置。
- 支持本地 MV 与在线 MV：本地视频支持 MP4、MKV、WebM 和 MOV，可在播放页同步静音播放并在详情页独立有声播放；歌曲带有在线 MV 信息时会额外显示在线 MV 入口，可选择内置播放器或外部打开。两者可以同时存在。
- 信息页打开本地 MV 默认直接进入横屏，并支持手动/后台自动画中画、辉光进度条、截图分享、半透明可滚动字幕设置侧栏、可拖动/锁定字幕、KTV 歌词、伴奏测试以及 LunaBeat `mv_offsets.json` 字幕偏移。
- 新安装默认开启 Apple Music 背景流动、播放控制按钮轮廓、进度条总时长和同步播放无声 MV；升级用户已保存的选择不会被覆盖。
- 长按播放页封面可预览原图，支持双击缩放、单指拖动、分享和保存。
- 封面按歌曲而非仅按专辑解析，同一专辑包含多张内嵌封面时，播放页、迷你播放条、更多菜单、媒体通知和锁屏仍会使用当前歌曲的正确封面与取色。

### 🎤 歌词体验

- 支持 LRC、增强 LRC、ELRC、TTML、AMLL TTML 和 Lyricify 歌词解析。
- 支持逐字 / 逐词歌词、逐行 TTML、翻译、罗马音 / 注音、背景人声、TTML 对唱和 ELRC V1/V2 对唱。
- 歌词页更多菜单将字号、缩放和透视角度等滑动条收纳到二级「歌词样式」页，减少一级菜单长度。
- 支持外置歌词和内嵌歌词读取，并可从同名 `.lrc`、`.ttml`、`.elrc` 文件自动匹配。
- 歌词来源为**本地**：内嵌标签歌词、同名 `.lrc` / `.ttml` / `.elrc` 外置文件，以及标签中自带的 `onlineLyrics` 字段；在线取词服务（网易云 / Lx / 酷我 / JS 取词插件）已下线。
- 提供状态栏歌词、媒体通知歌词、词幕、SuperLyricApi 和 Lyric Getter API 集成；桌面悬浮歌词与小米 HyperOS 超级小岛已下线。
- 状态栏歌词的长文本会带间隔连续循环，避免滚动结束时闪跳。
- 可按需隐藏歌词中的作词、作曲及简写“词 / 曲”等额外信息；MV 字幕可独立控制是否显示歌词翻译。
- 歌词分享卡片升级为 Apple Music 贴纸样式与流光磨砂下巴；支持字体导入与系统字体选择器、歌词偏移、歌词点击跳转和副行内容配置。
- 播放页迷你歌词拥有独立缩放、字号、行距和对齐设置；歌词点击支持逐字精确定位、连续时间跳转和可关闭的扩散轮廓反馈，非沉浸模式也保留当前词的羽化推进效果。
- 可在第一句歌词前按模板显示歌曲名、艺术家、专辑等信息；暂停时可仅高亮当前歌词，沉浸模式歌词区域也可按开关启用横滑切歌。
- 内置全屏歌词打轴器：支持逐行 / 逐词打点、固定底部传输控制、撤销 / 重做、V1 / V2 / V1000 对唱角色、翻译、音译、`x-bg` 背景人声，并可内嵌或导出 LRC、ELRC、TTML。

### 💾 WebDAV 备份与局域网投放

- 支持 WebDAV 备份 / 恢复：把设置、播放记录、收藏、歌单等应用数据加密后上传到自建或第三方 WebDAV，可配置自动备份与手动恢复。
- 支持局域网 DLNA 投放：把当前歌曲投到同网段的 DLNA MediaRenderer 设备，播放不依赖 Google Play 服务（GMS），因此在没有 GMS 的车机上也能用。
- 车机版**不再提供**远程曲库（Navidrome / OpenSubsonic / Emby / WebDAV 曲库 / SMB / FTP / SFTP）、在线音乐账号、在线音源插件与局域网 Web 音乐服务。

### 🎚 音效、解码、标签与音质

- 提供应用内软件 10 段参数均衡器，不依赖系统 Equalizer，并根据设备能力显示低音增强和虚拟化选项。
- 均衡器提供独立总增益，可在全部软件音效之后统一增减音量，并对正增益峰值给出削波风险提示。
- 支持原生 Oboe 音频输出（AAudio / OpenSL ES）；交叉淡入淡出支持恒定响度、线性、平滑和保持原音量曲线。
- 播放页可查看音源、实际播放链、重采样状态和输出设备等实时音频输出信息；交叉淡入淡出会提前交接下一首界面，并保持暂停状态切歌语义。
- 本地音频标签读取使用 lyrico-audiotag 主路径，支持常见音频格式的封面、基础标签、内嵌歌词和多值标签读取。
- 内置独立分卡片标签编辑器，支持编辑基础标签、音轨信息、创作信息、歌词、歌曲封面和交互式星级评分。
- 提供系统解码、FFmpeg 解码和自动解码模式，提升 ALAC / AAC / M4A 等格式兼容性。
- 支持 ReplayGain、随机队列恢复、音质标签展示和 24-bit / 96 kHz 等规格识别。
- 支持读取歌曲内嵌的来源信息标签，提取歌曲、专辑、歌手与 MV 信息并跳转对应页面；跳转链接可使用网页、应用或自定义模板。
- 提供本地音频工具，可进行格式转换、多音频流导出和 CUE 整轨分轨；内置频谱查看器可生成频谱图，也可按用户选择跳转 Aspect Pro、Kaspek 或 Salt Audio Analyzer 等外部频谱应用。
- 投放设备页提供系统音频输出与 DLNA MediaRenderer；DLNA 通过应用内局域网媒体服务投放当前歌曲，不依赖 GMS。

### 🎨 界面与扩展

- 基于 Miuix 0.9.5-beta04 构建 MIUI / HyperOS 风格界面，1.3.1 进一步向 HyperOS 4 / OS4 视觉迁移：悬浮底部导航、紧凑迷你播放条、模糊 / 液态玻璃组件、渐进模糊顶栏、悬浮玻璃圆形按钮、液态玻璃弹窗和中性白色玻璃筛选胶囊；底栏支持普通、悬浮与 iOS 风格液态玻璃样式，固定页面支持左右滑动切换，支持搜索栏合并至底栏自定义入口并使收缩态迷你播放条拉满显示歌词；深色系统下启动界面保持深色，避免启动遮罩闪白。
- 支持简体中文与英文两种界面语言，可在应用内切换（跟随系统 / 简体中文 / English）；车机版为控制安装包体积不再内置 MiSans 字体，中文回退系统字体。支持应用字体大小与整体界面缩放、GitHub 更新页、应用日志、完整应用数据备份 / 恢复和 Prism Music 听歌历史导出；日志导出会附带设备属性、`getprop` 与可读取的 `build.prop`。
- 备份可包含艺术家 / 专辑置顶等音乐库展示设置；WebDAV 会提示较新的云端自动备份，并可预设手动与自动恢复时默认导入的分类。
- 支持切换应用图标、配置长按桌面图标的快捷方式、在首页分类卡片创建快捷方式，以及紧凑 / 扩展两种桌面播放小组件；小组件显示持久化封面、封面取色模糊背景、实时播放时间和控制按钮，并提供防止非 4×6 桌面网格裁切的兼容布局开关。
- 支持歌曲信息查看、标签编辑、歌词打轴软件跳转、外部标签编辑器适配和通用 AI 歌曲解读。
- 播放页与列表的「更多操作」可分别排序或隐藏；点击媒体通知进入播放页、搜索结果入队方式等行为也可单独设置。
- 支持 MediaSession 自定义命令，通知 / 控制中心可显示收藏和播放模式按钮；蓝牙音频断开时可按设置暂停播放，连接后可自动播放。

### 🤖 AI 歌曲解读

- AI 歌曲解读为通用 AI 供应商配置，默认支持 DeepSeek 与 Anthropic 协议，支持自定义 Base URL、模型并一键拉取模型列表。
- 支持曲库听歌助手：可根据本地曲库、最近播放和听歌统计生成推荐歌单、回答音乐偏好；只会读取曲库并播放本地歌曲，不会删除或修改文件。
- 首页 AI 播放助手入口默认开启，并会显示当前实际曲库歌曲数量；可在设置中关闭。
- 内置 MCP 服务器已下线；如需远程控制播放，请在车机上直接操作。

---

## 📱 运行要求

| 项目 | 要求                              |
|:--|:--------------------------------|
| Android 版本 | **Android 9.0 / API 28 或更高版本（车机版）**       |
| Target SDK | Android 17 / API 37             |
| 最低 API | 28（车机版） |
| 支持架构 (ABI) | `arm64-v8a`、`armeabi-v7a`（车机版发布这两个架构；`x86_64` 仅供本地模拟器测试） |
| 网络 | 联网功能（WebDAV 备份、DLNA 投放、AI 解读、艺术家资料）需要网络 |
| 视频权限 | Android 13+ 使用动态视频封面时可能需要视频媒体权限 |
| 通知权限 | Android 13 及以上需要                |

---

## 🚗 车机版说明（HalcyonCar）

本仓库是 Halcyon 上游的**车机适配分支**，面向 Android 9.0（API 28）车机屏幕，
例如 MT8666 这类 12-16 寸、720P-2.5K 的中控屏。

### 与上游 Halcyon 的差异

| 维度 | 上游 Halcyon | 本仓库（车机版） |
|:|:--|:--|
| 最低系统 | Android 11 / API 30 | **Android 9.0 / API 28** |
| Java / Kotlin 目标 | Java 21 | **Java 17** |
| 设备形态 | 手机 / 平板 | **手机 / 车机竖屏 / 车机横屏 三档** |
| 显示调节 | 系统字号 + 应用内缩放 | **界面缩放 / 字号缩放 / 封面尺寸 / 四边边距 / 强制全屏** |
| 隐藏 API | 依赖 `hidden-api` 模块与 hiddenapibypass | **已整体移除** |
| 签名 | 上游签名 | **本仓库固化签名（覆盖安装）** |
| 应用包名 | `com.ella.music` | **`com.ella.music.car`**（可与上游共存） |
| 版本号 | 1.3.1 / 41 | **0.2.0 / 43** |
| 音乐来源 | 本地 + 远程曲库 + 在线账号 | **仅本地（系统媒体库 / 自定义文件夹 / U 盘）** |
| 界面语言 | 10 种 | **简体中文 + 英文** |
| 安装包体积 | — | **约 31 MB（单架构 release APK）** |

### 车机形态

| 形态 | 布局 | 顶栏 | 导航 |
|:|:--|:--|:--|
| 手机 / 平板 | 单栏 + 底部导航 | 56dp | 底部导航栏 |
| 车机（竖屏） | 大屏手机布局，全宽列表 | 72dp | 底部大按钮导航 |
| 车机（横屏） | 宽屏侧栏，左主视觉 38% + 右列表 62% | 72dp + 状态栏预留 | 无底部导航 |

### 屏幕缩放与边距调整

设置 → 外观 → **使用设备** 选择当前形态，
再进入 **屏幕缩放与边距调整** 精细调节：

| 设置项 | 范围 | 说明 |
|:|:--|:--|
| 界面缩放 | 70% - 140% | 所有 dp 尺寸同步缩放 |
| 字号缩放 | 80% - 200% | 在系统字号之上再乘一次 |
| 封面尺寸 | 60% - 130% | 封面越大，每行列数越少 |
| 四边边距 | 0% - 30% | 按屏幕宽高百分比设置，用于避让中控状态栏 |
| 强制全屏 | 开关 | 隐藏状态栏与导航栏，开启后边距不生效 |

> 车机 ROM 常把状态栏做成固定层，WindowInsets 未必上报。
> 若顶栏按钮被状态栏遮挡，把「上边距」调到 6% - 10% 即可避让。

### U 盘音乐（双通道扫描）

车机常用 U 盘放音乐，本版本新增 U 盘双通道支持：

- **通道一（直接文件系统）**：应用已获得「所有文件访问权限」时，直接读写 U 盘原始目录，
  扫描速度最快，不经过系统文件选择器的层层拷贝。
- **通道二（SAF 安全存储访问框架）**：没有全文件权限时，退回到系统提供的文档选择器通道，
  同样可以扫描并播放 U 盘音乐。
- 两条通道的扫描结果**自动合并并按文件指纹去重**，不会因为「同一个 U 盘被两条通道各看到一次」
  而出现重复歌曲。
- 注册了 U 盘挂载广播监听，**热插拔** U 盘后无需重启应用即可重新扫描。

### 车机原生能力

- **强制全屏重挂**：车机语音、系统浮层、休眠唤醒都可能重置系统栏，
  因此在窗口获得焦点、Activity 恢复前台时重新套用，并每 2000ms 周期重挂一次。
- **熄屏播放门闩**：静态注册 `SCREEN_OFF` / `BOOT_COMPLETED`，
  熄火后暂停播放并禁止自动续播（车机 ROM 熄火时通常只销毁 Activity，不杀播放服务进程）。
- **状态栏兜底**：状态栏无法隐藏时，上层按实际 inset 高度整体下移内容。
- **屏幕常亮**：播放时保持屏幕常亮，可随时关闭。
- **车机音频焦点**：只在播放时按需申请系统音频焦点，不常驻占用；
  导航播报与语音助手播报会把音乐压低到 30% 而不是打断播放，
  来电则临时暂停、挂断后自动续播。可在设置 → 音频 → 系统里关闭。

---
## 📦 下载

请从 [Releases](https://github.com/DrSkyFree/Halcyon_For_Car/releases) 下载最新版本。

车机版发布两个 ABI 的安装包：`arm64-v8a`（车机主用）、`armeabi-v7a`（老旧车机）。
所有版本使用同一份固化签名，后续版本可以直接覆盖安装，不丢数据。

`x86_64` 只用于模拟器测试，真实车机都是 ARM 架构，因此默认不出包。
需要模拟器安装包时，在 Actions 里手动触发 `Release` 工作流并把 `include_emulator` 设为 `true` 即可。

首次使用建议流程：

1. 安装 RoadTune。
2. 授予音乐文件访问权限，并选择扫描模式（媒体库扫描或自定义文件夹扫描）。
3. 想播放 U 盘里的音乐时，直接插入 U 盘即可；应用会自动识别并扫描。
4. 扫描完成即可使用。如需在其他页面上显示歌词，请前往设置页面开启。
5. 如需跨设备同步数据，可在设置 → 备份中配置 WebDAV。
---

## 🖼 动态视频封面

动态视频封面用于播放页封面区域。推荐使用专辑级配置：

```text
Music/
├── 专辑名.mp4
├── 歌曲A.flac
├── 歌曲B.flac
└── 歌曲C.flac
```

或
```text
Music/专辑名文件夹/
├── cover.mp4
├── 歌曲A.flac
├── 歌曲B.flac
└── 歌曲C.flac
```

同一专辑中的所有歌曲可以共用同一个视频，避免为每首歌曲重复存放视频文件。

支持集中管理：

```text
Movies/Halcyon/DynamicCovers/
├── Album/
│   └── Album Name.mp4
├── Song/
│   └── Artist - Title.mp4
└── cover.mp4
```

也支持单文件配置：
```text
Music/歌曲文件名.m4a
Music/歌曲文件名.mp4
```

实际匹配顺序以实现为准：通常会先检查歌曲所在本地文件夹，再检查 DynamicCovers 下的歌曲 / 专辑视频，最后使用全局 fallback 视频。

---

## 🎬 本地 MV、在线 MV 与字幕偏移

### 推荐方式：使用独立 MV 文件夹

前往「设置 → 外观 → MV 文件夹」选择一个或多个只存放 MV 的目录。独立 MV 文件夹支持：

- 容器格式：`.mp4`、`.mkv`、`.webm`、`.mov`。
- 文件名：`歌手 - 歌名`、`歌手-歌名`、`歌名 - 歌手` 或音频文件名。
- 多歌手歌曲会同时尝试完整艺术家字符串和拆分后的首位艺术家。
- 文件名可以直接使用，也可以追加 `_MV` 或 `-MV`。

示例：

```text
Movies/My Music Videos/
├── Charlie Puth - Attention.mkv
├── Charlie Puth-We Don't Talk Anymore.mp4
├── See You Again - Wiz Khalifa.webm
└── 01 One Call Away-MV.mov
```

### 与歌曲放在一起

为避免把普通动态封面误判成 MV，歌曲同目录和传统 `DynamicCovers` 目录中的 MV 必须带 `_MV` 或 `-MV` 后缀：

```text
Music/Nine Track Mind/
├── 01 One Call Away.flac
├── 01 One Call Away_MV.mkv
├── 02 Dangerously.flac
└── Charlie Puth - Dangerously-MV.mp4
```

匹配优先级为：独立 MV 文件夹 → 歌曲同目录 → 传统动态封面目录。普通动态视频封面仍只使用 MP4，不会把 MKV MV 当作循环封面。

播放页左侧信息页会分别显示：

- **MV 分类 → 本地 MV**：显示视频缩略图与时长，点击后使用 Halcyon 内置播放器有声播放。
- **在线 MV**：歌曲带有在线 MV 信息时显示，可在内置播放器在线播放（支持画质切换）或外部打开。

若两者都存在，会在各自分类中同时显示；在线 MV 不会挤占或替代本地 MV，也不会参与播放页静音同步。

### LunaBeat MV 偏移

Halcyon 支持 LunaBeat 的 `mv_offsets.json`。可以把文件放在本地 MV 同目录，或从「设置 → 音乐库 → 标签与刮削 → LunaBeat MV 偏移值」导入：

```json
{
  "offsets": {
    "Charlie Puth - Attention.mkv": 1.25,
    "01 One Call Away_MV.mp4": -0.4
  }
}
```

键名是 MV 的完整文件名，数值单位为秒；正数让字幕/歌词更晚出现，负数让字幕/歌词提前出现。导入的文件同时适用于详情页 MV 与播放页横屏 MV。

> MKV、WebM 和 MOV 是容器格式，能够识别文件不等于设备一定能够解码其中的视频与音频。常见 8-bit H.264、H.265 和 VP9 通常可以直接播放；H.264 High 10、部分 HEVC Main 10 以及 TrueHD 组合需要设备提供相应硬件解码能力。Halcyon 当前没有 FFmpeg 视频软解回退，不兼容时会播放失败。

---

## 🛠 构建

```bash
git clone https://github.com/DrSkyFree/Halcyon_For_Car.git
cd Halcyon_For_Car
./gradlew :app:assembleDebug -PellaAbi=arm64-v8a
```

Windows PowerShell：

```powershell
git clone https://github.com/DrSkyFree/Halcyon_For_Car.git
cd Halcyon_For_Car
.\gradlew.bat :app:assembleDebug -PellaAbi=arm64-v8a
```

Release 构建会优先读取以下环境变量：

```bash
RELEASE_STORE_FILE
RELEASE_STORE_PASSWORD
RELEASE_KEY_ALIAS
RELEASE_KEY_PASSWORD
```

如果没有可用的 release keystore，本地 release 构建会在打包阶段被 `verifyReleaseSigning` 任务拦截；只有显式设置 `ALLOW_DEBUG_SIGNED_RELEASE=true` 时才会改用 debug 签名产出测试用 release APK。车机版使用固化签名（指纹记录在 `scripts/SIGNING.md`），后续版本可直接覆盖安装而不丢数据。

日常开发建议使用 `assembleDebug` 验证；`fastRelease` / release 构建仅在发版时使用。默认 native 库走预编译 `.so` 打包，如需更新 FFmpeg 或 lyrico-audiotag native，再手动运行对应脚本重新生成。发版后请同步推送 GitHub 与 GitLab 远端。

### 构建耗时与快速构建

release 构建的耗时主要花在三处：原生库编译、R8 混淆与资源压缩、APK 打包与签名。
默认配置已经把这三处收敛到「车机真正需要的范围」：

| 开关 | 作用 | 默认 |
|:--|:--|:--|
| `-PellaAbi=<abi,...>` | 只构建这些 ABI，原生库也只编译这些 ABI，其余架构完全不参与构建 | `arm64-v8a,armeabi-v7a` |
| `-PellaUniversal=false` | 不生成 universal 包（一个 APK 塞进全部四个 ABI，打包与签名耗时是单 ABI 包的数倍） | 仅在指定全部四个 ABI 时才生成 |
| `-PellaBuildNative=true` | 强制从源码编译 native（默认能用预编译 `.so` 的 ABI 不编译） | 关闭 |

常用命令：

```powershell
# 车机主用架构，最快：不出 universal 包，native 走预编译
.\gradlew.bat :app:assembleRelease -PellaAbi=arm64-v8a -PellaUniversal=false

# 发版用：两种 ARM ABI 各出一个包（分两次构建，各自走最优 native 路径）
.\gradlew.bat :app:assembleRelease -PellaAbi=arm64-v8a -PellaUniversal=false
.\gradlew.bat :app:assembleRelease -PellaAbi=armeabi-v7a -PellaUniversal=false

# 自测用：fastRelease 变体跳过 R8 混淆与资源压缩
.\gradlew.bat :app:assembleFastRelease -PellaAbi=arm64-v8a -PellaUniversal=false

# 需要模拟器包时，再显式加上 x86_64 / x86
.\gradlew.bat :app:assembleRelease -PellaAbi=arm64-v8a,armeabi-v7a,x86_64,x86 -PellaUniversal=true
```

不要加 `--no-daemon`：常驻的 Gradle 守护进程会保留依赖解析、Kotlin DSL 与增量编译的
缓存状态，第二次起的构建能省掉 JVM 启动与脚本编译的时间。

实测（GitHub Actions，同规格 runner）：

| 场景 | 墙钟时间 |
|:--|:--|
| 旧流水线：同一个 job 里串行两次 Gradle 调用 | 10.8 ~ 11.3 分钟 |
| 新流水线：矩阵并行，Gradle 依赖缓存冷启动 | 10.1 分钟 |
| 新流水线：矩阵并行，依赖缓存与构建缓存均命中 | 5.2 分钟 |

并行之后，墙钟时间等于「最慢的那一个 job」而不是「两个 job 之和」；命中 Gradle
构建缓存时，R8 混淆与资源压缩的结果直接复用，出包更快。

提示：`actions/setup-java` 的 Gradle 缓存键包含 `**/*.gradle*` 的哈希，**改动构建脚本
会让依赖缓存失效一次**，两个 job 各自重新下载约 900 MB 依赖、并行时还会互相争抢
带宽。改完构建脚本后的第一次流水线明显偏慢属于正常现象，第二次起才回到上表的热态耗时。

### GitHub Actions 出包

推送 `v*` 标签（如 `v0.2.0`）会触发 `.github/workflows/release.yml`：

1. 还原固化签名密钥（`KEYSTORE_BASE64` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` 存放在仓库 Secrets）；
2. **矩阵并行构建**：`arm64-v8a`、`armeabi-v7a` 两个 release APK 各由一个独立 job 并行构建
   （`x86_64` 为模拟器专用，默认不出包，需手动触发并开启 `include_emulator`）。
   并行后整条流水线的墙钟时间等于「最慢的那一个 job」，而不是「两个 job 之和」；
3. 每个 job 各自校验签名证书 SHA-256 指纹与既有指纹一致，不一致立即中止；
4. 汇总 job 重新下载产物、复核指纹与 native-code，再上传到 Releases，
   并把 CHANGELOG 对应版本内容作为发布说明。

---

## 🎧 native 库

预编译的 FFmpeg 与 lyrico-audiotag native 库默认位于：

```text
ffmpeg-decoder/src/main/jniLibs/arm64-v8a/libffmpegJNI.so
lyrico-audiotag/src/main/jniLibs/arm64-v8a/liblyrico_taglib.so
```

如需在 fresh clone 后恢复 FFmpeg 预编译输入，请先运行：

```powershell
.\scripts\download_ffmpeg_prebuilt.ps1
```

如需在 Windows 上手动更新 FFmpeg native，请运行：

```powershell
.\build_ffmpeg.ps1
```

如需更新 lyrico-audiotag / TagLib native 产物，请运行：

```powershell
.\build_lyrico_taglib.ps1
```

普通 `assembleDebug` 不会默认重新编译 native；发版前确认 APK 内包含所需 arm64-v8a `.so`。如果只需要日常构建，无需拉取完整 FFmpeg 源码。

`liblyrico_taglib.so` 是 lyrico-audiotag 的 native 标签读写产物，用于本地音频文件的元数据读写。

---

## 👥 致谢

- **BetterLyrics** — 为模糊封面背景和歌词展示提供视觉参考。
- **Beautiful Lyrics** — 为动态背景、全屏歌词与歌词视觉体验提供参考。
- **LySy** — 为内置原生 Kotlin / Compose 歌词打轴页提供交互与时间轴算法参考。
- **Lyrico** — 为外部标签编辑器适配、歌曲标签读取和日志页面交互提供参考。
- **RawS Music** — 为 10 段均衡器、BiQuad 参数均衡、360° 环绕 / 全景音、等响度、动态均衡/齿音抑制、Moog 梯形滤波器与峰值保护提供算法参考与 Kotlin 移植基础。
- **光锥音乐** — 界面设计与功能实现参考。
- 感谢 Halcyon 所使用的 Miuix、Media3、FFmpeg、Lyricon、SuperLyricApi、LyricGetter-API、lyrico-audiotag / Lyrico、TagLib、Coil、OkHttp、Reorderable、LySy、Beautiful Lyrics、RawS Music 以及其它开源项目。

* 以及感谢各位群友积极的测试反馈。Halcyon 的开发与测试过程，也离不开各位群友的支持与鼓励。

---

## 赞助

此项目确实让我感受到个人开发者的艰难。开发不易，且无偿开发4个月了。如果您觉得 Halcyon 对您有帮助，欢迎赞助支持，谢谢。

<img src="./fundingimg/alipay.jpg" alt="支付宝" width="200" />
<img src="./fundingimg/weixin.png" alt="微信赞赏码" width="200" />

---

## 👀 访问统计

<p align="center">
  <img src="https://count.getloli.com/get/@kifranei_halcyon?theme=capoo-2" alt="Visitor Count" />
</p>

---
## 友情推广链接

- [Lyrico](https://github.com/Replica0110/Lyrico)
 强大的歌曲标签编辑工具，同样使用 Miuix 构建，支持匹配歌词、封面、ReplayGain 等。

- [RawS Music](https://github.com/QFDY-GZC/RawS-Music)
  一个支持 USB DAC 独占，且支持EQ、环绕音效等的开源本地播放器，同样使用 Miuix 构建，推荐试试。

- [词幕](https://github.com/tomakino/Lyricon)
  为 Android 提供逐字和对唱显示的状态栏歌词插件。需要启用 Xposed 或 LSPosed 框架。

- [棱镜音乐](https://github.com/Ryderwe/PrismMusic-Release)
由 leguan 开发的本地播放器。播放页面等也非常美观，推荐一试。

- [LunaBeat](https://github.com/2755337087/LunaBeat)
可以在手机上实现歌词打轴，同时也是具有美观的播放和歌词页面的播放器。Halcyon 的歌词打轴界面参考了其设计。

软件更新页右上角可选择稳定版或预发布渠道；预发布渠道同时接收后续正式版更新。

反馈问题前，请确认使用的是最新版本，并在清除应用数据后的干净安装中复现；旧版本覆盖安装且未清除数据时，残留设置可能引发正常使用中不会出现的问题。
