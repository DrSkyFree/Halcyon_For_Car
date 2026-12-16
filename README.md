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

## ✨ 简介

**RoadTune** 是一款面向 **Android 9.0（API 28）起车机中控屏**的本地音乐播放器，
基于 **Jetpack Compose + Miuix + AndroidX Media3** 构建。

它把手机音乐播放器的核心体验搬进车里：本地曲库与 U 盘双通道扫描、逐字歌词、
八种播放页布局、内置均衡器与空间音效，以及为车机大屏重新排布的导航与设置体系。
应用只发布简体中文，界面语言固定为简体中文。

---

## 📐 适配形态

应用只面向车机，不面向手机。设备形态只有两档，可在
**设置 → 外观与主页 → 屏幕显示与字体**中切换。

| 形态 | 布局 |
|:--|:--|
| 车机（竖屏） | 大屏手机式布局 + 底部大按钮导航栏 |
| 车机（横屏） | 左侧导航栏，底栏不渲染，列表与播放页按宽屏重排 |

针对车机的专项处理：

- **U 盘音乐**：`UsbMountWatcher` 监听插拔广播与卷指纹变化，插入后自动重扫，无需重启应用。
- **两阶段扫描**：Stage 1 先用零开销浅层扫描在数秒内呈现歌曲与封面，Stage 2 再在后台并发补全深度标签。
- **大屏排版**：列表尾部留白、索引条贴左缘、滚动条抓取区贴右缘等均按车内观看距离重新设定。
- **显示调优**：缩放、封面尺寸、四边边距、全屏策略独立成一页设置。
- **可定制导航**：底栏入口、启动页、底栏样式均可配置，条目支持拖拽排序与隐藏。

---

## 🎼 音乐库模块

曲库只保留**本地**来源：系统媒体库扫描、自定义文件夹扫描、U 盘直读
（SAF 与直接文件系统双通道并行，互为兜底）。

- 多维度浏览：专辑、艺术家、文件夹、流派、年份、作曲家、作词家。
- 两阶段扫描：Stage 1 浅层扫描秒出歌曲与封面，Stage 2 后台并发补全深度标签。
- 全标签搜索开关：启用后可搜索作曲、作词、注释、别名与自定义标签；关闭时退回更快的基础扫描。
- 音乐库支持列表与多列封面网格布局，可双指切换并尽量保持当前位置，侧边索引条支持拖动。
- 专辑识别同时考虑专辑名与专辑艺术家，避免同名专辑互相合并。
- 艺术家分割符号可自定义（`/`、`;`、`&` 等），可拆分与聚合合作曲目。
- 音乐库统计：格式、音质、采样率、位深分布；统计结果带缓存并在扫描后预热。
- 最近播放记录完整保留在本地。

## 📋 歌单与收藏模块

- 本地歌单、收藏（红心）歌单、五星歌曲歌单。
- 歌单导入 / 导出，可从其它应用迁移。
- 歌单与文件夹歌单可分别显示星级筛选与红心筛选；音乐库同样支持这两类筛选。
- 歌单页支持拖拽排序与批量操作。
- 桌面快捷方式可自定义，支持动态快捷方式。

## 🎵 播放页模块

播放页提供 **8 种布局**：RoadTune、Apple Music、沉浸歌词、黑胶唱机、卡片扇形、胶卷、
电波、杂志；横屏另有「宽屏自适应」与「CoverFlow 封面墙」两种样式。

- 非沉浸播放页可切换歌曲标题在封面上方或下方；非 1:1 封面按实际图片边界应用圆角。
- 动态视频封面：可按歌曲、专辑或全局 fallback 匹配本地视频。
- 艺术家封面支持多张轮播与 MP4/MKV/WebM/MOV 视频背景；图片与视频并存时优先播放视频。
- 长按艺术家封面进入全屏画廊：左右翻页检视多张封面，底部保存 / 分享，3 列缩略图画廊抽屉。
- 静态封面按自定义资源、独占/合作专辑艺术家、独占/合作歌曲艺术家的优先级匹配。
- Hi-Res / MQ 音质歌曲可在封面显示角标。
- 进度条可配置是否显示音质与音频信息，是否支持点击跳转。
- 沉浸播放页可切换 1:1 正方形封面。

## 🎤 歌词模块

- 逐字 / 逐词歌词渲染，支持 ELRC、TTML 等格式解析。
- 歌词来源为本地内嵌标签与本地歌词文件。
- 逐词羽化上浮、弹簧换行与平滑重排；沉浸歌词与非沉浸播放页之间保持一致的过渡。
- 独立歌词设置页：歌词显示、来源优先级、样式、逐字高亮与不透明度。
- 独立歌词打轴编辑器：按播放进度为逐行歌词打轴，写入歌曲内嵌 LRC。
- 逐行歌词支持逐行模糊、行内不透明度与焦点行定位等参数调节。

## 🎚 音频与音效模块

内置完整音频处理链，全部本地实时计算，不依赖网络：

- **均衡器**：10 段 EQ、主增益、参数均衡。
- **动态处理**：压缩器、动态 EQ、Moog 阶梯滤波、峰值保护。
- **空间与立体声**：立体声扩展、360° 环绕与全景、耳机互馈（串音）。
- **响度与音色**：等响度、频音色调、混响、单声道低频增强、扬声器优化。
- 系统空间音频与 360° 环绕互斥时自动协调，避免双重处理。
- Oboe 低延迟音频输出，支持 ReplayGain 与交叉淡入淡出。
- 支持 DLNA 投屏到局域网设备。

## ⭐ 评分与标签模块

- 评分直接写入音频文件的 ID3 标签（`RATING` 帧），换设备、重装后依然有效。
- 读取 `RATING` / `POPM` / `RATE` 三种标签来源，兼容其它播放器写下的评分。
- 音乐库与歌单页可按红心歌曲、未评级、全部星级与 1–5 星逐档筛选，星级可与红心叠加。
- 红心收藏与「五星歌曲」歌单联动，播放页点红心即进入收藏。
- 独立标签编辑器：可编辑内嵌标签与自定义标签字段。

## 🎨 封面模块

- 艺术家图片可自动下载，来源与优先级可自定义，并受网络下载开关统一约束。
- 艺术家封面文件夹可自定义，保存位置可指定。
- 动态封面：视频与图片背景、封面轮播。
- 封面保存支持批量与画廊选择。

## 📊 统计与历史模块

- 音乐库分析：格式 / 音质 / 采样率 / 位深分布，分析图表支持长按查看对应歌曲。
- 最近播放记录：按歌曲、专辑、艺术家等维度回看。
- 听歌统计的计次比例与播放时长可自定义。
- 播放历史统计支持多种格式的导入导出，可与其它播放器的记录互通。

## 💾 数据与备份模块

- 应用内完整备份与恢复：设置、歌单、播放历史与统计数据。
- WebDAV 备份与自动备份定时任务。
- 歌单导入 / 导出。
- 维护工具：日志查看、性能诊断、缓存清理。

## 🧩 桌面与外联模块

- 桌面小组件：紧凑与扩展两种，可直接在桌面控制播放并显示进度与封面。
- 桌面快捷方式：应用内自建的快捷方式指向音乐库、歌单、搜索等入口。
- 频谱可视化独立成页。
- 支持接收其它应用发来的音频文件（分享 / 打开）直接播放。

---

## ⚙️ 设置

| 分组 | 内容 |
|:--|:--|
| 外观与主页 | 主题与界面、屏幕显示与字体、底栏入口与样式、首页自定义 |
| 歌词 | 歌词显示、歌词来源、歌词样式、逐字高亮、打轴编辑器 |
| 音乐与播放 | 音频输出、播放模式、均衡器与音效、跨设备播放 |
| 音乐库与扫描 | 扫描文件夹、标签与匹配规则、专辑合并策略、全标签搜索 |
| 封面 | 艺术家图片下载、封面文件夹、动态封面 |
| 应用数据 | 备份与恢复设置、歌单、历史与统计、维护与日志、界面性能检测 |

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

### 常用命令

```bash
./gradlew :app:compileReleaseKotlin      # 快速编译验证
./gradlew :app:assembleRelease          # 出 release 包
```

默认只构建车机需要的两种 ARM ABI（`arm64-v8a` 与 `armeabi-v7a`），产物在
`app/build/outputs/apk/release/`，单个 release 包约 23 MB。

```bash
# 指定 ABI
./gradlew :app:assembleRelease -PellaAbi=arm64-v8a,armeabi-v7a

# 额外构建 x86_64 模拟器包（需本机 NDK / CMake，会现场编译原生库）
./gradlew :app:assembleDebug -PellaAbi=x86_64 -PellaBuildNative=true

# 需要 universal 单包时
./gradlew :app:assembleRelease -PellaUniversal=true
```

### 固化签名

发布包使用项目生命周期内固定的密钥签名，**签名一经确定永久禁止更换**——换了签名用户
只能卸载重装，数据全部丢失。构建 release 需要四个环境变量：

| 变量 | 说明 |
|:--|:--|
| `RELEASE_STORE_FILE` | 密钥库文件路径 |
| `RELEASE_STORE_PASSWORD` | 密钥库口令 |
| `RELEASE_KEY_ALIAS` | 密钥别名 |
| `RELEASE_KEY_PASSWORD` | 私钥口令 |

变量缺失时本地构建会被 `verifyReleaseSigning` 任务中止。密钥元信息与 GitHub Secrets
的对应关系见 [scripts/SIGNING.md](scripts/SIGNING.md)。

### 模块结构

| 模块 | 职责 |
|:--|:--|
| `:app` | 主应用：界面、播放、扫描、业务逻辑 |
| `:lyrico-audiotag` | 基于 TagLib 的音频标签读写 |
| `:ffmpeg-decoder` | FFmpeg JNI 桥：解码与音频处理 |
| `:core-audio-focus` | 音频焦点处理 |
| `:core-density-adapter` | 屏幕密度与尺寸适配 |

原生库（Oboe、FFmpeg JNI、TagLib）以预编译产物随仓库分发，发行流水线因此不需要
NDK 与 CMake。清单见 [gradle/native-prebuilt.json](gradle/native-prebuilt.json)，
`tools/verify_native_prebuilts.py` 会核对预编译产物与仓库里的原生源码是否一致。

---

## 🚢 发布流程

推送 `v*` 标签触发 [`.github/workflows/release.yml`](.github/workflows/release.yml)：

1. 校验许可证来源与预编译原生库；
2. **规划测试分片**：按模块成组、按权重装箱，产出并行测试的 matrix；
3. **并行跑测试**：每个分片一台 runner，只跑本分片的模块测试任务
   （同一模块的测试任务固定落在同一片，该模块只编译一次）；
4. 全部分片通过后还原签名密钥并校验指纹；
5. 一次 Gradle 调用产出 `arm64-v8a` 与 `armeabi-v7a` 两个分包；
6. 按 APK 内部 `lib/<abi>/` 二次确认架构，杜绝文件名与内容不符；
7. 逐个校验产物证书指纹后上传 GitHub Release。

发行资产命名为 `RoadTune-<版本>-<abi>.apk`。手动触发时可用 `test_shards` 输入指定分片
数量（`auto` = 每个含测试的模块各占一片）。分片策略详见
[docs/ci-test-sharding.md](docs/ci-test-sharding.md)。拉取请求只跑测试分片与发行变体
编译检查，不出包、不签名、不发布。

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

- 许可条款见 [LICENSE](LICENSE)。
- 第三方依赖来源与许可见 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)。

RoadTune 使用的开源项目包括 Miuix、Media3、FFmpeg、TagLib、Coil、OkHttp、
Reorderable、OpenCC4J 等，感谢这些项目的贡献者。

## 📮 反馈

问题反馈与功能建议请提交 Issue。
