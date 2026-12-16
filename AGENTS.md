# Halcyon Agent Notes

- 完成一批 issue/功能改动并编译验证通过后，**每次都打 release 包**:`./gradlew :app:assembleRelease`，产物在 `app/build/outputs/apk/release/`(默认出 `arm64-v8a` 与 `armeabi-v7a` 两个分包；需要 universal 包或模拟器架构时加 `-PellaAbi=arm64-v8a,armeabi-v7a,x86_64,x86 -PellaUniversal=true`)。
- **构建提速**：默认只构建车机需要的两种 ARM ABI，原生库也只编译这些 ABI；`-PellaUniversal=false` 跳过 universal 包；构建命令不要加 `--no-daemon`，让 Gradle 守护进程常驻以复用增量缓存。
- **构建内存**：Gradle 守护进程堆 6G、Kotlin 编译走 in-process（`gradle.properties`）。
  用 4G 堆或独立 Kotlin 守护进程时，`:app:assembleRelease` 会在 R8 阶段报
  `GC overhead limit exceeded`；13.8G 的开发机再开模拟器更容易触发。
- **依赖体积**：车机版只保留用得到的原生能力（ffmpeg 用 audio 包，不用 full）。
  新增原生依赖前先确认真的需要，默认 release 分包控制在 24 MB 上下。
- 改动完成后记得更新 `CHANGELOG.md`（中英双语）与 `values/` 字符串资源。车机版**只发布简体中文**：不要新增 `values-<locale>` 目录（`values-night` 只放夜间主题，允许保留），应用语言在 `AppLocale.kt` 里固定为简体中文。
- 快速编译验证：`./gradlew :app:compileReleaseKotlin`。
- **发布流程（用户 2026-12-16 定的固定流程，优先级最高）**：
  1. 改代码后先本地自建验收（编译 / 单测 / 复扫），**验收不通过不推送**；
  2. **自建验收通过后**：提交带 `[skip ci]` 推送仓库（不跑 Actions），**同时自动在本地跑 assembleRelease** 出新签名 APK 发给用户；
  3. 本地出包**不推 tag、不触发发布**；只有用户**明确下令"发发行版"**时，才由 Actions 完成构建 + 发布（推 tag 触发）。
  注意：与"完成一批 issue 每次都打 release 包"不冲突——**验收通过后推送 + 本地出包同时做**，但**只有下令才发发行版**。

- **备份保留策略（用户 2026-12-16 定）**：本地签名包备份目录 `Halcyon_For_Car_backups/` 只保留**当前版本 + 前一个版本**，每次出新包后自动删除更早的版本目录，避免长期占用磁盘。

- **CI / Actions 策略（不付费优先，用户 2026-12-16 定）**：
  - 不为日常 CI 付费：日常代码推送一律带 `[skip ci]`，不触发任何 Actions。
  - git 直连 github 常被 `Connection reset`：推送改走 GitHub API（`gh` / git data API）到 main，避免反复重试直连。
  - GitHub Actions 额度用尽被拦时作业无法启动：待每月 1 日免费 2000 分钟重置后，发行才走 Actions。

- **CI 测试分片**：`.github/workflows/release.yml` 按「模块成组 + 权重装箱」把单元测试拆成并行 matrix 分片
  （同一模块的测试任务必须同片，模块只编译一次），规划器是 `scripts/ci/plan-test-shards.py`，
  策略见 `docs/ci-test-sharding.md`。改动模块结构或测试分布后用它复核分片是否仍然合理。
