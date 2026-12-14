<!--suppress ALL -->

<h1 align="center">RoadTune</h1>

<p align="center">
  <b>面向 Android 车机中控屏的本地音乐播放器</b>
</p>

<p align="center">
  <a href="https://github.com/DrSkyFree/Halcyon_For_Car/releases"><img src="https://img.shields.io/github/v/release/DrSkyFree/Halcyon_For_Car?style=flat&color=6750A4" alt="Version"></a>
  <a href="https://github.com/DrSkyFree/Halcyon_For_Car/releases"><img src="https://img.shields.io/github/downloads/DrSkyFree/Halcyon_For_Car/total?style=flat&color=orange" alt="Downloads"></a>
  <a href="https://github.com/DrSkyFree/Halcyon_For_Car/commits"><img src="https://img.shields.io/github/last-commit/DrSkyFree/Halcyon_For_Car?style=flat" alt="Last Commit"></a>
  <a href="README_en.md"><img src="https://img.shields.io/badge/Document-English-blue.svg" alt="EN"></a>
</p>

<p align="center">
  <b>本地音乐 · U 盘音乐 · 逐字歌词 · 多形态播放页 · 车机适配</b>
</p>

---

## ✨ 项目简介

**RoadTune** 是一款基于 **Jetpack Compose、Miuix 和 AndroidX Media3** 构建的 Android 本地音乐播放器，
面向 **Android 9.0（API 28）起的车机中控屏**。

它把手机端音乐播放器的核心体验带到车机：本地曲库与 U 盘双通道扫描、逐字歌词、多种播放页布局、
内置均衡器与空间音效，以及为车机大屏重新排布的导航与设置体系。应用只发布简体中文，
界面为简体中文固定语言。

> **本仓库是车机版分支**，在 [上游 Halcyon](https://github.com/Kifranei/Halcyon) 基础上做了系统版本适配、
> 车机形态适配、U 盘音乐支持与大规模功能裁剪。包名 `com.ella.music.car` 与上游互不冲突，
> 可以和上游同时装在一台设备上。

---

## 🚗 车机适配

RoadTune 只面向车机，不面向手机。

| 形态 | 布局 |
|:--|:--|
| 车机（竖屏） | 大屏手机式布局 + 底部大按钮导航栏 |
| 车机（横屏） | 左侧导航栏，底栏不渲染，列表与播放页按宽屏重排 |

设备形态只有这两档，可在「设置 → 外观与主页 → 屏幕显示与字体」里切换。
底栏入口、启动页、底栏样式均可自定义，导航栏条目支持拖拽排序与隐藏。

针对车机的专项处理：

- **U 盘音乐**：`UsbMountWatcher` 监听插拔与卷指纹变化，插入后自动重扫，无需重启应用。
- **两阶段扫描**：Stage 1 先用零开销浅层扫描在数秒内呈现歌曲与封面，Stage 2 再在后台并发补全深度标签。
- **大屏排版**：列表尾部留白、索引条贴左缘、滚动条抓取区贴右缘等均按车机观看距离重新设定。
- **车机显示调优**：缩放、封面尺寸、四边边距、全屏策略独立成一页设置。

---

## 🎵 功能特性

### 音乐库与歌单

- 曲库只保留**本地**来源：系统媒体库扫描、自定义文件夹扫描、U 盘直读（SAF 与直接文件系统双通道）。
- 支持专辑、艺术家、文件夹、流派、年份、作曲家、作词家等多维度浏览；音乐库支持列表与多列封面网格布局，可双指切换并尽量保持当前位置。
- 首次扫描前可选择是否启用全标签搜索：启用后可搜索作曲、作词、注释、别名与自定义标签。
- 支持本地歌单、收藏歌单、五星歌曲歌单、歌单导入 / 导出、桌面快捷方式与自定义拖拽排序。
- 歌单与文件夹歌单可分别显示星级 / 红心筛选；音乐库同样支持这两类筛选。
- 专辑识别同时考虑专辑名与专辑艺术家，避免不同艺术家的同名专辑互相合并。
- 支持艺术家分割符号自定义（`/`、`;`、`&` 等），可拆分与聚合合作曲目。
- 艺术家简介与图片可从 Wikipedia、Last.fm 等公开来源获取，并可自定义来源与优先级。
- 专辑详情页支持独立介绍页与手动编辑，本地专辑优先写入同目录 `album.nfo` 的 `<review>`，目录不可写时退回应用内存储。
- 音乐库统计（格式 / 音质 / 采样率 / 位深分布）与最近播放记录完全保存在本地。

### 播放页与歌词

- 播放页提供 8 种布局：RoadTune、Apple Music、沉浸歌词、黑胶唱机、卡片扇形、胶卷、电波、杂志；
  横屏另有「宽屏自适应」与「CoverFlow 封面墙」两种样式。
- 逐字 / 逐词歌词，支持 ELRC、TTML 等格式解析；歌词来源为本地内嵌与本地歌词文件。
- 支持动态视频封面：可按歌曲、专辑或全局 fallback 匹配本地视频。
- 艺术家封面支持多张轮播与 MP4/MKV/WebM/MOV 视频背景；长按封面进入全屏画廊，可左右翻页、保存与分享。
- 内置均衡器：10 段 EQ、主增益、参数均衡、频音色调、压缩器、动态 EQ、Moog 阶梯滤波、峰值保护、
  立体声扩展、360° 环绕与全景、耳机互馈（串音）、等响度、混响、单声道低频增强与扬声器优化。
- Oboe 低延迟音频输出，支持 ReplayGain 与交叉淡入淡出；支持 DLNA 投屏。
- 频谱可视化与歌词打轴编辑器独立成页。
- 提供紧凑与扩展两种桌面小组件，可直接在桌面控制播放并显示进度与封面。

### 歌曲评分与收藏

- 评分直接写入音频文件的 ID3 标签（`RATING` 帧），换设备、重装后依然有效；
  支持读取 `RATING` / `POPM` / `RATE` 三种标签来源。
- 音乐库与歌单页可按红心歌曲、未评级、全部星级与 1–5 星逐档筛选。
- 红心收藏与「五星歌曲」歌单联动，播放页点红心即进入收藏。

### 数据与备份

- 应用内完整备份与恢复（设置、歌单、播放历史与统计数据）。
- WebDAV 备份与自动备份定时任务。
- 歌单导入 / 导出，支持从其它应用迁移。

---

## ⚙️ 设置分组

| 分组 | 内容 |
|:--|:--|
| 外观与主页 | 主题与界面、屏幕显示与字体、底栏入口与样式、首页自定义 |
| 歌词 | 歌词显示、歌词来源、歌词样式、逐字高亮、打轴编辑器 |
| 音乐与播放 | 音频输出、播放模式、均衡器与音效、跨设备播放 |
| 音乐库与扫描 | 扫描文件夹、标签与匹配规则、专辑合并策略、全标签搜索 |
| 封面 | 艺术家图片下载、封面文件夹、动态封面 |
| 应用数据 | 备份与恢复设置、歌单、历史与统计、维护与日志、性能诊断 |

设置页内置搜索框，可按名称、说明与关键词直接定位到对应设置项。

---

## 🏗️ 构建

### 环境要求

| 项目 | 版本 |
|:--|:--|
| JDK | 17 |
| Android Gradle Plugin | 9.4.1 |
| Kotlin | 2.4.20 |
| compileSdk / targetSdk | 37 |
| minSdk | 28（Android 9.0） |
| Gradle | 9.8 |

### 快速编译

```bash
./gradlew :app:compileReleaseKotlin      # 快速编译验证
./gradlew :app:assembleRelease          # 出 release 包
```

默认只构建车机需要的两种 ARM ABI（`arm64-v8a` 与 `armeabi-v7a`），产物在
`app/build/outputs/apk/release/`。单个 release 包约 23 MB。

常用构建参数：

```bash
# 指定 ABI
./gradlew :app:assembleRelease -PellaAbi=arm64-v8a,armeabi-v7a

# 额外构建 x86_64 模拟器包（需要本机 NDK / CMake，会现场编译原生库）
./gradlew :app:assembleDebug -PellaAbi=x86_64 -PellaBuildNative=true

# 需要 universal 单包时
./gradlew :app:assembleRelease -PellaUniversal=true
```

### 固化签名

发布包使用项目生命周期内固定的密钥签名，**签名一经确定永久禁止更换**——换了签名用户只能
卸载重装，数据全部丢失。构建 release 需要四个环境变量：

| 变量 | 说明 |
|:--|:--|
| `RELEASE_STORE_FILE` | 密钥库文件路径 |
| `RELEASE_STORE_PASSWORD` | 密钥库口令 |
| `RELEASE_KEY_ALIAS` | 密钥别名 |
| `RELEASE_KEY_PASSWORD` | 私钥口令 |

变量缺失时本地构建会被 `verifyReleaseSigning` 任务中止。密钥元信息与 GitHub Secrets
的对应关系见 [scripts/SIGNING.md](scripts/SIGNING.md)。

### 仓库结构

```
├── app/                  主应用模块
├── lyrico-audiotag/      TagLib 音频标签读写模块
├── ffmpeg-decoder/       FFmpeg JNI 桥（解码与音频处理）
├── core-audio-focus/     音频焦点模块
├── core-density-adapter/ 屏幕密度适配模块
├── scripts/ci/           CI 归档脚本
├── tools/                许可证与原生库校验、设置搜索索引生成
└── .github/workflows/    发布流水线
```

原生库（Oboe、FFmpeg JNI、TagLib）以预编译产物随仓库分发，发行流水线因此不需要
NDK 与 CMake。清单与校验见 [gradle/native-prebuilt.json](gradle/native-prebuilt.json)，
`tools/verify_native_prebuilts.py` 会核对预编译产物与仓库里的原生源码是否一致。

---

## 🚢 发布流程

推送 `v*` 标签触发 [`.github/workflows/release.yml`](.github/workflows/release.yml)：

1. 校验许可证来源与预编译原生库；
2. 还原签名密钥并校验指纹；
3. 一次 Gradle 调用产出 `arm64-v8a` 与 `armeabi-v7a` 两个分包；
4. 按 APK 内部 `lib/<abi>/` 二次确认架构，杜绝文件名与内容不符；
5. 逐个校验产物证书指纹后上传 GitHub Release。

拉取请求只做编译检查，不出包、不签名、不发布。

---

## 🧰 技术栈

| 领域 | 选型 |
|:--|:--|
| UI | Jetpack Compose 1.12.1 + Miuix 0.9.5-beta04 |
| 播放 | AndroidX Media3 1.11.1 |
| 音频输出 | Oboe 1.11.0（低延迟）+ ffmpeg-kit-audio 6.0-2.LTS |
| 标签读写 | TagLib（经 `:lyrico-audiotag` 模块） |
| 网络 / 图片 | OkHttp 5.5.0 + Coil 3.6.3 |
| 存储 | DataStore Preferences 1.2.1 + SAF / 直接文件系统双通道 |
| 语言 | Kotlin 2.4.20 / AGP 9.4.1 / JDK 17 |

---

## 📄 许可与致谢

- 遵循上游项目的许可条款，详见 [LICENSE](LICENSE)。
- 第三方依赖的来源与许可见 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)。

RoadTune 使用的开源项目包括 Miuix、Media3、FFmpeg、TagLib、Coil、OkHttp、
Reorderable、OpenCC4J 等，感谢这些项目的贡献者。

本仓库的上游项目 Halcyon 由 Kifranei 开发，感谢其开源工作。

## 📮 反馈

问题反馈与功能建议请提交 Issue；上游项目的讨论群见 [上游仓库](https://github.com/Kifranei/Halcyon)。
