# Phase D 收尾与 0.2.0 发布 —— 续跑计划

> 用途：Token Plan 限额重置后，按本文件继续未完成的工作。
> 仓库：`D:\AppData\WorkBudy_Space\spaces\2026_11_27_15-55-43\projects\Halcyon_For_Car_src`（分支 main）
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
- [x] README.md / README_en.md 改写（去掉已下线功能描述、补 U 盘与体积说明、英文版车机说明整节）
- [x] CHANGELOG 重写：0.2.0 中英双语 + 补回被截断的 0.1.0 完整双语段 + 上游 1.3.1→1.2.0 全历史
- [x] 失效测试修复：相对 origin/main 删除 37 个、改写 21 个；上游自带的 17 个失效用例修掉 14 个
- [x] 全量单测：1144 项 / 3 failed / 4 skipped（剩余 3 项为上游自带 Robolectric 弹层用例，基线同样失败）
- [x] release APK 复测：31.18 MB（32,691,304 字节）、versionCode 43、仅 arm64-v8a、签名指纹一致
- [x] 修复发布流水线第一步的许可校验：同步 Miuix 衍生文件来源哈希
- [x] 推送 main（068a7e4）
- [x] Phase E：清理设置详情页里已裁剪功能的残留入口（歌词外部投递 / MV / AI 与集成 /
  听歌历史导入导出 / 最近任务图标 / 桌面快捷方式 / 自定义桌面图标 / 小部件兼容布局），
  并同步清掉 10 个语言包里 2162 行失效文案
- [x] 车机 UI 修复：播放页封面溢出（按可用宽高取最小值 + 封面尺寸系数）、
  车机形态状态栏夜间模式发白、mini 播放器悬浮化与增高、车机横屏双栏曲库页
- [x] 发布流水线签名修复：导出 RELEASE_* 变量名，并逐个 APK 比对证书指纹
- [x] 全量单测复跑：1145 项 / 3 failed（上游 1.3.1 自带）/ 4 skipped
- [x] 本地 release 复测：arm64-v8a 32,129,892 字节、armeabi-v7a 31,939,220 字节，
  固化签名指纹一致，各自只含本架构 native 库
- [x] 重新发布 v0.2.0：标签移到 36dc395 并强推，Actions 重新出包替换旧资产

## 待完成（按顺序执行）

> 以下 1-6 步已在 2026-12-05 全部完成；第 7 步（打标签 + Actions 出包 + 发 Release）
> 也已完成过一次，但那次产物用的是 Android 调试密钥。签名修复后已把 v0.2.0 标签
> 移到 36dc395 并强推，由流水线重新出包替换资产。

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
& 'D:\AppData\DevEnv\Git\cmd\git.exe' -C 'D:\AppData\WorkBudy_Space\spaces\2026_11_27_15-55-43\projects\Halcyon_For_Car_src' -c http.version=HTTP/1.1 push origin main
```

### 7. 打标签并发布

```powershell
& 'D:\AppData\DevEnv\Git\cmd\git.exe' -C 'D:\AppData\WorkBudy_Space\spaces\2026_11_27_15-55-43\projects\Halcyon_For_Car_src' tag v0.2.0
& 'D:\AppData\DevEnv\Git\cmd\git.exe' -C 'D:\AppData\WorkBudy_Space\spaces\2026_11_27_15-55-43\projects\Halcyon_For_Car_src' -c http.version=HTTP/1.1 push origin v0.2.0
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
- **改了 Miuix 衍生文件必须同步来源哈希**：`docs/licenses/miuix-example-provenance.json` 里
  `adaptedSha256` 是「LF 归一化后的 sha256」。改了
  `ui/animation/DampedDragAnimation.kt`、`ui/animation/InteractiveHighlight.kt`、
  `ui/components/FloatingBottomBar.kt` 任意一个，都要重算并更新，否则发布流水线第一步
  `tools/check_licenses.py` 直接失败（2026-12-05 踩过）。重算脚本：
  `hashlib.sha256(path.read_bytes().replace(b'\r\n', b'\n')).hexdigest()`。
- **不要让定时续跑任务与主会话同时改同一个工作树**：2026-12-05 09:17 定时任务触发的新会话
  与主会话并发写 `Halcyon_For_Car_src`，互相覆盖对方的编辑，还留下一个临时诊断测试文件
  破坏整包编译。续跑前先确认没有别的会话正在改这个仓库；确认后立刻
  `session_interrupt` 那个会话，并给它发停止指令。
- **Robolectric 没有字体度量**：文本测高为 0，依赖文本高度的组件（如底栏）会塌成 0 高、
  触摸落不到目标上。测试里要显式给高度（`requiredHeight` / `Modifier.height`）；
  另外 `weight(1f)` 的兄弟节点会先吃光父容器空间，后面的兄弟节点只剩 0 高。
- **单元测试里的 `println` 不会进测试报告**（Robolectric 会吞掉 stdout），要看诊断输出就写文件。
- `DampedDragAnimation.targetValue` 已改为读同步的 `logicalTarget`（而不是
  `Animatable.targetValue`）：动画协程真正跑起来前 `Animatable.targetValue` 仍是旧值，
  拖拽增量会全部基于旧基准累加丢失，底栏高亮因此跟不上手指。
