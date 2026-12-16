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
- **CI 测试分片**：`.github/workflows/release.yml` 按「模块成组 + 权重装箱」把单元测试拆成并行 matrix 分片
  （同一模块的测试任务必须同片，模块只编译一次），规划器是 `scripts/ci/plan-test-shards.py`，
  策略见 `docs/ci-test-sharding.md`。改动模块结构或测试分布后用它复核分片是否仍然合理。
