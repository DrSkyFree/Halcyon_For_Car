# Phase D 收尾与 0.2.0 发布 —— 续跑计划

> 用途：Token Plan 限额重置后，按本文件继续未完成的工作。
> 仓库：`D:\AppData\MiniMaxCode_Space\Workspace\Halcyon_For_Car_src`（分支 main）
> 远端：`https://github.com/DrSkyFree/Halcyon_For_Car`（**绝不触碰上游 Kifranei/Halcyon**）

## 约束提醒

- 所有实体文件只在 D 盘；C 盘仅 junction。
- 密钥零明文；签名指纹 `70:12:80:CC:03:28:00:67:F3:FC:97:46:E0:55:E0:DD:94:77:C1:7C:F0:94:6D:C7:78:23:0B:D9:5B:40:9A:76`，永不变更。
- applicationId 永久锁定 `com.ella.music.car`；versionCode 必须严格递增（0.2.0 → 43）。
- 提交信息格式 `类型：中文描述`；一次提交只做一件事。
- 未经用户确认不得 push / 打标签 / 发 Release（用户已授权本次 0.2.0 的推送与发布）。
- Git 推送必须加 `-c http.version=HTTP/1.1`（HTTP/2 通道被限流）。

## 已完成

- [x] Phase A：minSdk 28 / Java 17 / 移除 hidden-api 与厂商适配
- [x] Phase B：车机形态（DeviceProfile / 显示调节 / 车机系统 UI / 熄屏门闩）
- [x] Phase C：U 盘音乐双通道（storage 包 + FsLibrarySource + UsbMountWatcher + 4 个单测）
- [x] Phase D-01/D-05：移除 MCP/Ktor、web_player、GMS 投屏、Shizuku、OEM 适配
- [x] Phase D-02/D-03/D-04/D-06：移除远程曲库、在线账号、Last.fm 打卡、JS 插件/QuickJS、桌面悬浮歌词
- [x] Phase D-07：去 MiSans 字体、语言包收敛为中英、release APK 降到 33.6MB
- [x] Phase D-08：弹簧动效改固定时长、液态玻璃按平台能力降级
- [x] 集中清理：Manifest / 依赖 / 版本目录 / 失效测试 / 设置搜索索引
- [x] 版本号递增到 0.2.0 / versionCode 43
- [x] README.md 改写（去掉已下线功能描述、补 U 盘与体积说明）

## 待完成（按顺序执行）

### 1. 验证编译与单测

```powershell
pwsh -NoProfile -ExecutionPolicy Bypass -File D:\AppData\DevEnv\scripts\halcyon-build.ps1 :app:compileDebugUnitTestKotlin
pwsh -NoProfile -ExecutionPolicy Bypass -File D:\AppData\DevEnv\scripts\halcyon-build.ps1 :app:testDebugUnitTest
```

若仍有编译错误：只改 `app/src/test/**` 下对应文件，不要动 `app/src/main/**`。

### 2. release APK 体积复测

```powershell
pwsh -NoProfile -ExecutionPolicy Bypass -File D:\AppData\DevEnv\scripts\halcyon-build.ps1 :app:assembleRelease -PellaAbi=arm64-v8a
```

目标：单架构 release APK ≤ 35 MB。

### 3. 模拟器回归（API 28，emulator-5554）

```powershell
pwsh -NoProfile -ExecutionPolicy Bypass -File D:\AppData\DevEnv\scripts\run-emulator28.ps1
pwsh -NoProfile -ExecutionPolicy Bypass -File D:\AppData\DevEnv\scripts\emulator-test.ps1
```

需要 x86_64 debug 包时先 `:app:assembleDebug -PellaAbi=x86_64`。

### 4. README_en.md 同步

按 README.md 的同一批改动改写英文版：删除在线账号 / Navidrome / Emby / 在线音源 / MCP / 桌面歌词章节，
改为本地曲库 + U 盘 + WebDAV 备份 + DLNA；语言改为简体中文 + 英文；版本改为 0.2.0 / 43。

### 5. CHANGELOG 追加 0.2.0 条目

格式 `# 0.2.0`（与 0.1.0 一致的「中文更新日志 / English changelog」双栏结构），
分「新增 / 变更 / 修复」三栏，必含：

- 新增：U 盘音乐双通道（直接文件系统 + SAF，自动合并去重、热插拔重扫）
- 变更：功能裁剪清单（远程曲库 / 在线账号 / Last.fm 打卡 / JS 插件 / 悬浮歌词 / MCP / GMS 投屏 / Shizuku / OEM 适配全部下线）
- 变更：语言收敛为中英、去 MiSans、动画降级、版本号 0.2.0 / 43
- 变更：明确告知「在线取词下线，只保留本地标签 + sidecar + 标签内 onlineLyrics」
- 变更：保留 armeabi-v7a（有意偏离报告 D-07 的「只留 arm64」，理由：分包后不增加单包体积且兼容老旧车机）

### 6. 提交并推送

按「一次提交只做一件事」拆成多个提交，例如：

- `test：移除随功能下线而失效的单元测试`
- `chore：清理设置搜索索引与过时文案`
- `docs：同步 README 与 CHANGELOG 到 0.2.0`

推送：

```powershell
& 'D:\AppData\DevEnv\Git\cmd\git.exe' -C 'D:\AppData\MiniMaxCode_Space\Workspace\Halcyon_For_Car_src' -c http.version=HTTP/1.1 push origin main
```

### 7. 打标签并发布

```powershell
& 'D:\AppData\DevEnv\Git\cmd\git.exe' -C 'D:\AppData\MiniMaxCode_Space\Workspace\Halcyon_For_Car_src' tag v0.2.0
& 'D:\AppData\DevEnv\Git\cmd\git.exe' -C 'D:\AppData\MiniMaxCode_Space\Workspace\Halcyon_For_Car_src' -c http.version=HTTP/1.1 push origin v0.2.0
& 'D:\AppData\DevEnv\gh\gh.exe' run list --repo DrSkyFree/Halcyon_For_Car --limit 5
```

CI 跑完后检查：

- 两个 APK 资产（arm64-v8a / armeabi-v7a）各自 native-code 正确（用 HTTP Range 取 ZIP 中央目录校验，脚本 `D:\AppData\MiniMaxCode_Space\Workspace\_build\verify_remote_apk2.py`）
- 签名指纹与固化值一致
- Release 说明取自 CHANGELOG 的 0.2.0 段落

## 已知坑

- Git 推送必须 HTTP/1.1。
- Gradle `splits.abi` 同 variant 输出目录只保留最后构建的包，必须每 ABI 构建后立刻归档。
- Actions 日志会把含 `release` 的路径脱敏成 `***`。
- runner 预装 SDK 目录只读，`chmod` 会失败。
- `android-actions/setup-android@v3` 在新 cmdline-tools 上会失败 → 用 runner 预装 SDK + 自探测 `cmdline-tools/*/bin/sdkmanager`。
- `$GITHUB_PATH` 只对后续步骤生效。
- Gradle 脚本里不要用 `file(...)`（破坏 configuration cache），用 `File(...)`；不要写 `java.io.File`。
- `.ps1` 需 UTF-8 带 BOM；`.sh`/`.py`/json/yaml 用 UTF-8 无 BOM；`.bat` 纯 ASCII。
- 备份文件已放到 `D:\AppData\MiniMaxCode_Space\Workspace\_build\bak-2026-12-04\`，**不要提交进仓库**。
