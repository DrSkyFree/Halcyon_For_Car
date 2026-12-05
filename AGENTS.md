# Halcyon Agent Notes

- 完成一批 issue/功能改动并编译验证通过后，**每次都打 release 包**:`./gradlew :app:assembleRelease`，产物在 `app/build/outputs/apk/release/`(默认出 `arm64-v8a` 与 `armeabi-v7a` 两个分包；需要 universal 包或模拟器架构时加 `-PellaAbi=arm64-v8a,armeabi-v7a,x86_64,x86 -PellaUniversal=true`)。
- **构建提速**：默认只构建车机需要的两种 ARM ABI，原生库也只编译这些 ABI；`-PellaUniversal=false` 跳过 universal 包；构建命令不要加 `--no-daemon`，让 Gradle 守护进程常驻以复用增量缓存。
- 改动完成后记得更新 `CHANGELOG.md`（中英双语）与所有 `values-*` 字符串资源（共 10 个 locale:values、values-en、values-zh-rTW、values-ja、values-ko、values-de、values-fr、values-ru、values-tr、values-ar)。
- 快速编译验证：`./gradlew :app:compileReleaseKotlin`。
