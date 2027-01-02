# Vinyl 两大视觉功能引入 Halcyon_For_Car 的可行性评估

日期：2026-12-30
评估对象：[imnotkhalil/Vinyl](https://github.com/imnotkhalil/Vinyl) v1.4.7 主播放舞台的两项能力
目标平台：Halcyon_For_Car（车机版），Android 9.0 / API 28 / arm64-v8a

---

## 0. 结论速览

| 特性 | 结论 | 核心理由 |
| --- | --- | --- |
| 拟物黑胶唱盘（转盘 + 唱臂 + 沟槽纹理） | **可引入**，建议做「轻量拟物版」 | 纯几何 + 一处 rotation 动画，车机现有 MiniCoverDisc 已有同源实现，代价可控 |
| 高透液态玻璃（光学引擎 / 折射 / 色散 / Fresnel） | **只能引入「静态拟态」，无法引入「真光学」** | AGSL RuntimeShader 是 API 33+，车机 API 28 走 isRuntimeShaderSupported()==false 降级分支，折射/色散在车机上物理不存在 |
| 120fps 纵深 3D CoverFlow 唱片架 | **可引入「60fps 版纵深」，且已有一半** | Halcyon 横屏已有 rotationY 纵深封面架（角度仅 13°）；120fps 目标本身在 60Hz 面板上无意义 |
| 整仓直接搬运 / 抄源码 | **技术上可行、但不建议** | Vinyl 声明 MIT（README 明写「本项目代码基于 MIT License 开源发布」并附标准条款链接，package.json 也写 "license": "MIT"），但仓库根目录**未落 LICENSE 正文文件**、GitHub 也未识别出 license 标签——授权意图明确、载体缺失 |

一句话：**视觉语言可以移植，渲染实现必须重写**。可移植的是「构图与交互逻辑」，不可移植的是「Chromium 的 GPU 合成与 AGSL 光学」。

---

## 1. Vinyl 的技术底座（决定了什么能抄）

Vinyl 不是 WebGL 3D 引擎，是 **Electron + React 19 + TypeScript** 的桌面应用，渲染分三层：

| 层 | 实现 | 关键文件 |
| --- | --- | --- |
| 主舞台拟物 | **纯 DOM + CSS 3D transform + 内联 SVG** | VinylDisc.tsx（SVG 画 104 条微沟槽 GROOVE_SPECS + 72 个频闪点）、Tonearm.tsx |
| 唱片架 3D | **CSS transform: perspective(1000px) rotateY(...)** + backdrop-filter | RecordShelf.tsx、v11Features.css |
| 液态玻璃 | **CSS 变量驱动的 DOM 光学 + backdrop-filter: blur(16px) saturate(165%)** | LiquidGlassEngine.tsx、v11Features.css |
| 流体背景 | **WebGL 片元着色器**（唯一真正的 GPU 着色） | FluidBackdrop.tsx |

120fps 的真实做法（RecordShelf.tsx 的 layoutCards()、VinylDisc.tsx 的角积分器）：

- requestAnimationFrame 里**直写 el.style.transform**，绕开 React 渲染树；
- 姿态由「二阶临界阻尼弹簧」求解（tiltRef：vrx/vry/vsc/vtx/vty + targetRx/...）；
- computeCoverPose(d) 把「距中心偏移」映射为 tx/tz/rotY/sc/opacity/zIndex，|d| > 6.2 开始淡出；
- **窗口不可见时整个 RAF 停摆**（subscribeWindowVisibility），这是它能常年 120fps 而不烧 CPU 的前提。

> **可移植的核心不是「120fps」，而是「零重渲染直写 + 可见性停摆」这套骨架。** 在 Compose 里对应的是 graphicsLayer lambda + withFrameNanos 驱动 + LocalPlayerSurfaceActive 门控。

---

## 2. 车机侧的硬约束（决定了什么不能抄）

| 约束 | 事实 | 出处 |
| --- | --- | --- |
| Android 9.0 / API 28 | minSdk = 28，targetSdk = 37 | app/build.gradle.kts:164-165 |
| 屏幕 | 1920×1080，density 160（模拟器锚点）；真实车机应用侧 density 1.83 → 画布约 1047×589dp | docs/car1080p-emulator-startup.md、core-density-adapter/.../CarScreenProfile.kt |
| CPU / 内存 | MT8666 8 核，5.67G 内存，**APP Java 堆仅约 50MB** | docs/perf-probe-car.md |
| **没有 RenderEffect** | RenderEffect 是 API 31+，API 28 上 Compose Modifier.blur 是**空操作** | app/.../ui/player/SoftBlur.kt:11-14（项目已自建多层叠加柔化替代） |
| **没有 AGSL** | RuntimeShader 是 API 33+。isRuntimeShaderSupported() 在 API 28 为 false，Lens.kt:32 的折射函数**第一行就 return**；GlassPanel.kt:46 走 fallback 分支（仅 alpha + dropShadow + clip） | app/.../ui/components/liquid/Lens.kt、top/yukonga/miuix/kmp/glass/GlassPanel.kt:46 |
| 项目自己已记录 | 关于页注释明写「车机版刻意去掉 GPU 着色器磨砂效果……部分车机 GPU 不支持 RuntimeShader」 | app/.../ui/about/AboutScreen.kt:46-49 |
| 帧率目标 | 车机现有可视化按需工作，visFps < 45 即告警；曾有「每 0.6 秒回收 7–8MB」的 GC 风暴史 | docs/perf-probe-car.md |

### 2.1 关于 120fps

车机屏刷新率**未取到实证**（adb devices 当前无设备在线），但有两点已可确定：

1. 60Hz 面板上渲染 120fps 帧没有可观测收益，只会翻倍 GPU/CPU 占用；
2. 120fps × 满屏 DOM 合成（Chromium）与 120fps × Compose graphicsLayer（单 RenderNode）不是同一量级的开销。Compose 的 graphicsLayer 只改矩阵、不重绘内容，**成本远低于 DOM 重排**，但也不是免费的。

因此本项目若做纵深封面架，**目标帧率应定在 60fps（对齐面板刷新）**，而不是 120fps。

---

## 3. 逐项可行性

### 3.1 拟物黑胶唱盘 —— 可引入（轻量版）

**Vinyl 做了什么**

- VinylDisc.tsx：SVG 画 104 圈微沟槽（半径 84→192.5，步长 1.05），5 处高光「分轨带」，中心纸标签径向渐变，72 个频闪点，外圈 194.2 半径导入倒角；
- 转盘旋转：angle += omega * dt，目标角速度 105°/s，一阶低通（response 2.2/1.6）做起停惯性与刹车，**暂停且 omega < 0.08 时整个 RAF 停掉**（0% CPU）；
- Tonearm.tsx：唱臂静止角 -22°，外槽 4°、内槽 25.5°，按 currentTime/duration 插值；支持**拖拽唱臂直接 seek**（角度反解进度），拖拽中不打断播放。

**Halcyon 已有的地基**

MiniPlayerSkeuomorphic.kt 的 MiniCoverDisc 已经是同一套语言的车机版：圆形封面 + 内圈沟槽纹理 + 环形进度弧 + 30fps 流光（acc >= 50f 才更新，刻意压帧）。**这说明「拟物唱片窗」在本项目已被验证可行**，不必从零设计。

**引入建议（分两级）**

| 级别 | 内容 | 代价 | 风险 |
| --- | --- | --- | --- |
| **L1 推荐** | 播放页主封面升级为「黑胶唱片窗」：复用 MiniCoverDisc 的沟槽+进度环做法，加 SVG 静态沟槽纹理、中心纸标签、频闪点；播放时 60fps 旋转、暂停即停 | 低：单 Canvas + 一个 rotation 状态 | 低。但**必须**按 MiniPlayerSkeuomorphic 的 30fps 节流思路再做一层，且页面不可见时停摆 |
| L2 可选 | 唱臂（可拖拽 seek） | 中：指针手势与进度条手势冲突，需仲裁 | 中。**车机是触摸设备**，Vinyl 的唱臂拖拽是为鼠标设计的，车机上交互收益低、冲突风险高 |

**结论：唱盘外观可引入；唱臂交互不建议引入。**

### 3.2 高透液态玻璃 —— 只能做「拟态」，做不了「真光学」

Vinyl 的液态玻璃由三部分组成，逐条对照：

| Vinyl 的做法 | 车机 API 28 能否实现 | 原因 |
| --- | --- | --- |
| backdrop-filter: blur(16px) saturate(165%)（真背景模糊） | **不能** | Compose Modifier.blur 依赖 RenderEffect（API 31+），API 28 空操作。项目已有 SoftBlur 多层叠加柔化做替代，但那是「描边叠加」，不是背景真实模糊 |
| 折射 / 色散 / 色散边缘（Lens.kt + AGSL GlassShader） | **不能** | AGSL RuntimeShader 是 API 33+；isRuntimeShaderSupported() 为 false 时 Lens.kt:32 直接 return，玻璃只剩裁剪+投影+描边 |
| 指针跟随的 Fresnel 高光、液态滴落弹簧（LiquidGlassEngine.tsx） | **不能** | 依赖 CSS 变量 + 浏览器合成；Compose 侧无等价机制，且**车机无鼠标指针**，这个交互在车机上根本没有输入源 |

**但 Halcyon 已经有自己的「液态玻璃」体系**，且是针对 API 28 设计的：

- GlassPill.kt：48×48 灰度噪声 BitmapShader 磨砂颗粒 + TouchHighlight 触摸跟随高光 + 边缘描边；
- GlassEffect.kt：blur / LiquidGlass 两种效果分档，折射走 lens()（无 AGSL 时自动跳过）；
- GlassShader.kt（AGSL 源）+ GlassPanel.kt 降级分支：有 AGSL 走真光学，无 AGSL 走 fallback。

**结论：不要引入 Vinyl 的液态玻璃实现；要引入的是它「统一的通透光学语言」，用 Halcyon 现有的 GlassPill / GlassEffect 材质体系实现。** 换句话说：把 Vinyl 的**皮肤**套到 Halcyon 现有的**骨架**上，而不是把 Vinyl 的代码搬过来。

### 3.3 120fps 纵深 3D CoverFlow 唱片架 —— 已有一半，可加深

**Halcyon 现状（横屏播放页）**

PlayerLandscapeCoverVisuals.kt 的 LandscapeCoverStack 已经是一个横屏纵深封面架：

- HorizontalPager 驱动，beyondViewportPageCount = 2；
- 每张封面 graphicsLayer { rotationY = -position * 13f; cameraDistance = 18f * density; scaleX/Y = 1 - distance*0.13; alpha = 1 - distance*0.14 }；
- zIndex(10f - abs(page - currentPage)) 做前后遮挡；
- 底部 LandscapeCoverReflection（scaleY = -0.34f 镜像倒影）；
- 居中封面走 playerMorphArtwork 形变。

**触发条件**：SettingsManager.PLAYER_LANDSCAPE_STYLE_COVER_FLOW = 2（默认是 WIDE = 0）；PlayerLandscapeOverlayHost.kt:80-83 里若为 WIDE 则直接 return，不进 CoverFlow 覆盖层。

**与 Vinyl 的差距**

| 维度 | Vinyl | Halcyon 现状 | 差距 |
| --- | --- | --- | --- |
| 侧翻角 | ±63° | ±13° | **差 5 倍**，视觉纵深弱很多 |
| 纵深位移 | tz 随 \|d\| 递增，中心前凸 | 无 z 位移（仅靠 scale + rotationY 模拟） | 中 |
| 边缘淡出 | \|d\| > 6.2 起淡出，两翼收缩到 0.75 | 固定 alpha 衰减 0.14/档 | 小 |
| 物理感 | 二阶临界阻尼弹簧 + 甩动惯量 | Pager fling（tween(200ms)） | 中 |
| 帧率 | 120fps | 面板 60fps（**未取证**） | 目标本身要改 |

**引入建议**

1. **把侧翻角从 13° 调到 45°~63°**，加 translationZ 纵深、中心前凸——这是「纵深感」的最大来源，改动集中在 PlayerLandscapeCoverVisuals.kt 一处 graphicsLayer；
2. **弹性甩动**：用 Animatable + 二阶弹簧替掉 Pager 的固定 tween(200ms)，让过冲与回弹可感知；
3. **帧率定 60**，绝不为 120fps 付费；
4. **可见性门控**：LocalPlayerSurfaceActive 为 false 时停止姿态计算（这是 AGENTS.md 硬约束）；
5. **零每帧分配**：姿态计算用 Float 局部变量，禁止在 graphicsLayer lambda 里建对象；zIndex 变化会触发重排，需注意是否每帧变动。

> 注意：zIndex 在 Compose 中参与绘制顺序排序，每帧变动可能触发 layout 而非仅 redraw——纵深动画里应把 zIndex 量化为整数档位（如每 0.5 档一档），避免排序抖动。

**结论：这是三项里性价比最高的一项。** 视觉提升明显、改动面小、且不依赖任何 API 28 缺失的能力。

### 3.4 许可核验明细（2026-12-30 实测）

| 证据 | 实际内容 |
| --- | --- |
| 仓库根目录文件清单 | .github / .gitignore / .node-version / README.md / app / index.html / macOS.md / package-lock.json / package.json / postcss.config.js / public / src / tailwind.config.js / tsconfig*.json / vite.config.ts / wrangler.jsonc —— **无 LICENSE、无 LICENSE.md** |
| README 徽章 | shields.io badge `License-MIT` |
| README 正文 | 「本项目代码基于 **[MIT License](https://opensource.org/licenses/MIT)** 开源发布。」 |
| app/package.json | "license": "MIT" |
| GitHub API license 字段 | null（因无 LICENSE 文件未能自动识别） |
| 第三方索引（upstar） | 判定 "No license: the code isn't free to reuse by default"（其判据为仓库内无授权文件） |

**结论**：作者以 README 明文声明 MIT，**授权意图明确**；缺失的只是标准 LICENSE 正文载体。因此「直接抄源码」在授权上并非绝对禁止，但仍应自行实现——本项目需要的只是视觉方案，且混用他人 CSS/TS 会带来来源标注与后续维护负担。

---

## 4. 风险清单

| 级别 | 风险 | 说明 | 缓解 |
| --- | --- | --- | --- |
| **中** | **许可载体缺失** | 作者的 MIT 授权意图明确（README 写明「本项目代码基于 MIT License 开源发布」+ 标准条款链接，package.json 也写 "license": "MIT"），但仓库根目录**没有 LICENSE 文件**，GitHub license 字段为 null。授权文本缺失不影响 MIT 本身的效力，但在商用分发场景下举证不便 | 即使按 MIT 授权，**也不搬运 Vinyl 源码/样式/资产**：本项目只需要视觉思路，全部自行实现，避免来源争议 |
| **高** | 帧率与 GC | 车机 APP 堆约 50MB，历史上有 GC 风暴 | 每帧零分配；姿态/角度用原始 Float；复用已有 drawWithCache / 常驻 Stroke 模式 |
| **中** | 触摸手势冲突 | 唱臂拖拽、封面滑动、歌词滑动三者争抢 | 不引入唱臂；纵深增强不新增手势 |
| **中** | 视觉误读 | 驾驶场景下强烈 3D 动效可能分散注意力 | 纵深动画幅度受控；拟物仅作用于封面区，不动控制区 |
| **低** | 屏幕刷新率未知 | 120/60Hz 未取证 | 以 60fps 为目标，两档都不冲突 |

---

## 5. 分期建议

**第 1 期（低风险、收益明确）**

1. 横屏 CoverFlow 纵深增强：侧翻角 13° → 48°，加 translationZ，中心前凸，zIndex 量化分档；
2. 弹性 fling（Animatable 二阶弹簧）替换固定 tween(200ms)；
3. 可见性门控 + 每帧零分配复核；
4. 验收：车机实测 dumpsys gfxinfo 无 janky 帧抬升、GC 无异常、后台 CPU 近 0。

**第 2 期（需单独设计评审）**

5. 播放页主封面升级为黑胶唱片窗（沟槽纹理 + 纸标签 + 频闪点 + 60fps 旋转 + 暂停停摆）；
6. 玻璃材质统一到 GlassPill / GlassEffect 体系（API 28 安全路径），不引入 AGSL。

**不做**

- 不引入 Vinyl 的 LiquidGlassEngine（无鼠标输入源 + 无 AGSL）；
- 不引入唱臂拖拽 seek（触摸场景收益低、冲突高）；
- 不追求 120fps（面板 60Hz，目标无意义）；
- 不搬运任何 Vinyl 源码/样式/资产（MIT 已声明亦如此做，见第 4 节许可行）。

---

## 6. 尚未取证的事项

以下三点在本次评估中**没有实证**，若要进入施工需在真车上补测：

1. **车机屏幕刷新率**（60Hz / 90Hz / 120Hz？）——adb devices 当前无设备在线，未取到；
2. **车机 GPU 型号**——项目文档只记录「部分车机 GPU 不支持 RuntimeShader」，未记录具体型号；
3. **真机 vs 模拟器的 GPU 差异**——docs/perf-probe-car.md 明确「模拟器（软件渲染）复现不了车机的 GC 风暴，绝对帧率也不代表车机」，因此模拟器上的 fps 只能作为功能存在性验证，不能作为性能验收依据。

---

## 7. 附：关键代码位置索引

| 主题 | 位置 |
| --- | --- |
| 横屏纵深封面架（待增强） | app/src/main/java/com/ella/music/ui/player/PlayerLandscapeCoverVisuals.kt:82（LandscapeCoverStack）、:157-166（graphicsLayer 姿态） |
| 横屏播放宿主（样式分流） | app/src/main/java/com/ella/music/ui/player/PlayerLandscapeOverlayHost.kt:80-83 |
| 横屏样式常量 | app/src/main/java/com/ella/music/data/SettingsManager.kt:571-573 |
| 拟物玻璃唱片窗（可复用） | app/src/main/java/com/ella/music/ui/components/MiniPlayerSkeuomorphic.kt:392（MiniCoverDisc） |
| API 28 柔化替代方案 | app/src/main/java/com/ella/music/ui/player/SoftBlur.kt |
| 玻璃材质体系 | app/src/main/java/com/ella/music/ui/components/GlassEffect.kt、GlassPill.kt、liquid/Lens.kt |
| AGSL 着色器与降级分支 | app/src/main/java/top/yukonga/miuix/kmp/glass/internal/GlassShader.kt、glass/GlassPanel.kt:46 |
| 车机 GPU 限制记录 | app/src/main/java/com/ella/music/ui/about/AboutScreen.kt:46-49 |
| 车机性能取证清单 | docs/perf-probe-car.md |
| 车机屏幕与启动流程 | docs/car1080p-emulator-startup.md |