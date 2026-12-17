# 0.2.35

本版按车机版反馈做两项聚焦优化：移除动态封面整块能力，并根治日志分析页的实时展示、全链路埋点与导出体验。

中文更新日志

### 变更

- **动态封面全链路移除**：封面设置页删除「动态封面」开关、「自定义动态封面文件夹」「专辑盒效果」三项及整个分区；配套的本地视频封面解码/下载/WebView 渲染、专辑盒封面组件、权限申请、操作菜单入口、数据键与相关字符串一并清理，无残留。艺术家封面目录、艺术字目录、图片缓存路径、保存位置、自动缓存、Last.fm 地区与图片来源优先级等其余封面能力保持不变。
- **实时日志根治**：原「实时日志」只靠 logcat 子进程被动读取，车机上常读不到导致列表空白。改为应用内主动内存双缓冲埋点（普通 3000 + 关键 800 条），StateFlow 驱动 UI 真正动态刷新，不依赖 logcat 是否可读。
- **日志覆盖面扩展**：新增全局交互与性能埋点（界面点击、手势、掉帧监测），并与日志抓取开关联动；结合已有的播放/暂停/音频焦点/通知按钮、媒体扫描入库、闪退堆栈等埋点，覆盖界面点击、UI、按钮、音频播放全生命周期、媒体入库、闪退、掉帧与手势交互。设计借鉴 DrSkyFree/abts_car 的 LogCollector 双缓冲思路。
- **日志导出**：右上角导出按钮改为直接保存到车机 Android 9.0 系统的 Download 文件夹，成功提示「已保存成功」，不再弹出分享面板。
- **日志展示简化**：日志列表改为 abts_car 式纯文本连续滚屏（单行等宽文本、按级别着色），取代原来每条一张卡片的复杂展示。
- **左下角提示**：抓取中的重复提示合并，只保留红色一行并调小字号。

### 回归验证

- 编译通过；全量单元测试零失败；未用字符串/资源零残留；车机模拟器（car720p，1920×720 横屏）跑通。

English changelog

### Changes

- **Dynamic cover removed end-to-end**: the whole "Dynamic cover" section is gone from cover settings (toggle, custom folders, album-case effect), together with local video-cover decode/download/WebView rendering, album-case cover component, permission flow, action-menu entry, data keys and strings. All other cover capabilities (artist cover folder, wordmark folder, image cache/save paths, auto-cache, Last.fm region, image source priority) stay intact.
- **Live logs fixed**: live logs previously relied only on a logcat subprocess, which is often unreadable on car head units and left the list empty. Now every app log entry goes into an in-process dual buffer (3000 normal + 800 key) published via StateFlow, so the UI refreshes in real time regardless of logcat availability.
- **Broader log coverage**: added global interaction/performance logging (taps, gestures, dropped-frame monitoring) tied to the capture switch. Combined with existing playback/pause/audio-focus/notification, media-scan ingestion and crash logging, this covers UI taps and gestures, audio lifecycle, library ingestion, crashes and frame drops. Design inspired by DrSkyFree/abts_car's LogCollector.
- **Log export**: the export button now writes straight to the car's Android 9.0 Download folder and shows "saved successfully" instead of opening the share sheet.
- **Simpler log display**: the log list is now a plain continuous text stream (monospace single lines, colour-coded by severity) like abts_car, replacing the per-entry cards.
- **Bottom-left indicator**: the duplicate capture indicators are merged into a single smaller red line.

### Regression

- Compile passes; full unit-test suite passes; no unused strings/resources; verified on the car emulator (car720p, 1920×720 landscape).

# 0.2.34