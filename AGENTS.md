# Halcyon Agent Notes（项目规则）

> 全局规则：`D:\AppData\MiniMaxCode_Space\.minimax\rules\`（SessionStart Hook 注入）。本文件为项目专属，更具体处优先。

## 构建与发布
- 一批 issue/功能改完并编译验证通过后，每次打 release 包：`./gradlew :app:assembleRelease`，产物在 `app/build/outputs/apk/release/`（默认分 `arm64-v8a`、`armeabi-v7a` 两包；要 universal 或模拟器架构加 `-PellaAbi=arm64-v8a,armeabi-v7a,x86_64,x86 -PellaUniversal=true`）。
- 提速：默认只构建两种 ARM ABI（原生库同）；`-PellaUniversal=false` 跳过 universal；不加 `--no-daemon`（守护进程常驻复用增量缓存）。快速验证：`./gradlew :app:compileReleaseKotlin`。
- 内存：Gradle 堆 6G、Kotlin 编译 in-process（`gradle.properties`）；4G 堆或独立 Kotlin 守护进程会在 R8 报 `GC overhead limit exceeded`（13.8G 开发机再开模拟器更易触发）。
- 体积：只留有用的原生能力（ffmpeg 用 audio 包，不用 full）；新增原生依赖先确认必要；默认 release 分包约 24 MB。
- **发布流程（2026-12-16 定，最高优先）**：① 改代码后先本地自建验收（编译/单测/复扫），不过不推送；② 通过后带 `[skip ci]` 提交推送（不跑 Actions），同时本地 `assembleRelease` 出新签名 APK 给用户；③ 本地出包不推 tag、不触发发布；仅用户明确下令「发发行版」才由 Actions 推 tag 构建发布。与「每次打 release 包」不冲突：推+本地出包同时做，发发行版须下令。
- 备份：`Halcyon_For_Car_backups/` 保留当前 + 前 3 个版本（共 4 个目录），出新包后自动删更早版本。
- 文档：改动后更新 `CHANGELOG.md`（只写中文，不再写英文段落）与 `values/` 字符串；车机版只发布简体中文，不新增 `values-<locale>`（`values-night` 仅夜间主题可留）；语言在 `AppLocale.kt` 固定为简体中文。

## 闸门（用户 2026-12-21 定）
- **模拟器前询问**：每批代码改完、进模拟器验证前，先弹框问「是否还有其他任务要继续」；5 分钟无回应则自动继续模拟器验证及之后的升版、推送、本地出包流程。
- **施工计划审批**：接任务先出计划与方案（必要时带预览图），用非开发者能懂的话讲清改什么/为什么/影响范围/验收标准/回退方式；用户逐项确认后再施工；10 分钟未确认按最小风险施工（最小改动、可回退、不扩范围）；完成后逐项核对与计划一致并汇报。
- **打断续作**：恢复并接新任务时先分析上下文判断前序任务完成还是被打断；未完工则弹窗问先续前序还是先开新任务（可手动输入顺序）；2 分钟未确认默认先续前序再新增。
- **停滞熔断**：任一命中即停——① 同一症状连续 3 轮施工/验证未修复；② 同一根因假设被推翻 2 次以上且无新证据（已试 ≥3 个不同假设均失败）；③ 单任务 >30 分钟未过验收；④ 单任务约 15 万 tokens 未过验收。动作为停尝试、停后台轮询与构建，保留现场（现象/日志/截图/已试方案及结果），弹窗报瓶颈与可选下一步，等用户指令；仅用户新指令可解除。
- **资源回收**：验收通过后 5 分钟内关闭本次 AI 调用的工具与模拟器进程。只回收本会话 AI 亲自启动的（模拟器、Gradle 守护、后台构建），不误关用户实例；有未完成构建/测试则延后；顺序 `adb emu kill`（30 秒超时则 `taskkill /F` 结束 qemu-system）→ `./gradlew --stop`（释放 6G 堆）→ `gradle --status` 与进程列表复核；任一步失败不阻断，幂等可重入，最终汇报说明；倒计时内用户新任务需构建环境则取消回收；之后按需重启（模拟器 `-no-snapshot-load -no-boot-anim`，Gradle 按需常驻）。

## 目标车机与性能硬约束
- 车机 `spm8666p1_64_car`（`full_spm8666p1_64_car`），Android 9.0 (API 28)，arm64-v8a（兼容 armeabi-v7a/armeabi）；MT8666 8 核，真实内存 5.67G（已用 3.11G），虚拟内存 1024M（已用 104.04M），**APP Java 堆仅约 50MB**。
- 所有改动须在该车机流畅：前后台都不得让车机切到其他应用时卡顿或无响应。
- 小堆 + GC 敏感：禁每帧分配（Brush/Path/ByteArray/列表）；禁无节流后台线程；禁在音频线程做重活或分配。
- 页面不可见（`LocalPlayerSurfaceActive` 为 false）必须停止绘制与频谱计算；可视化等非必要功能按需工作，关闭或不可见时零 CPU。

## CI / Actions（不付费优先，2026-12-16 定）
- 日常推送一律带 `[skip ci]`，不触发 Actions。
- git 直连 github 常 `Connection reset`：推送走 GitHub API（`gh` / git data API）到 main，不反复重试直连。
- 额度用尽时作业无法启动：每月 1 日免费 2000 分钟重置后，发行才走 Actions。
- 测试分片：`.github/workflows/release.yml` 按「模块成组 + 权重装箱」拆并行 matrix（同模块测试同片、模块只编一次），规划器 `scripts/ci/plan-test-shards.py`，策略 `docs/ci-test-sharding.md`；模块结构或测试分布变化后用它复核。
