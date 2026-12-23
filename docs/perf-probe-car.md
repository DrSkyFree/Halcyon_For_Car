# 车机性能取证清单（0.2.52+）

用于回答「可视化各样式动效 + 整个 APP 的滑动/UI/手势是否掉帧、缓慢、卡顿、不跟手」。
车机型号 `spm8666p1_64_car`（MT8666 8 核 / 5.67G 内存 / 虚拟内存 1024M / APP 堆约 50MB）。

## 一、不需要 adb 的做法（最省事）

1. 装上要测的版本，正常播放 2–3 分钟，期间在播放页与音乐库里各滑动/翻页几次；
2. 在 APP 内「设置 → 关于 → 导出诊断信息」，把生成的 `RoadTune-log-*.txt` 发回来。

诊断信息里我重点看三段：

- `== App log ==`：交互埋点、歌词解析耗时、切歌时的守卫日志；
- `== System logcat ==` 中的 `Background concurrent copying GC freed ...`：
  **GC 次数与每次回收量**。0.2.50 在同一台机上出现过「每 0.6 秒回收 7–8MB、并发 GC 占 160–190ms」的
  GC 风暴，那正是卡顿与断续的根因；本版应当明显下降。
- 同一段时间里是否有 `Skipped \d+ frames` / `Choreographer` 之类的掉帧提示。

## 二、有 adb 时的精确采集

### 一键脚本（推荐）

	ools/car-perf-probe.ps1 一键采集一轮基线：帧统计、GC、CPU、内存、应用自身的 UiPerf（含 visFps）。
输出到时间戳目录，方便版本间对比。

`powershell
# 车机或模拟器已连接时
pwsh -File tools/car-perf-probe.ps1 -Serial emulator-5554

# 不指定设备号（自动选第一个在线设备），采样 30 秒
pwsh -File tools/car-perf-probe.ps1 -DurationSeconds 30
`

脚本采样期间请在车机上播放音乐、滑动曲库、进播放页，才能看出真实数据。
脚本带中文，已用 UTF-8 BOM 保存（PowerShell 5.1 需要）。

```bash
PKG=com.ella.music.car

# 1) 帧统计：先重置，再操作 20 秒，然后读取
adb shell dumpsys gfxinfo $PKG reset
#    （播放 / 滑动音乐库 / 播放页左右滑封面，各做 20 秒）
adb shell dumpsys gfxinfo $PKG | grep -E 'Total frames|Janky frames|percentile'

# 2) 掉帧明细（超过 16ms 的帧）
adb shell dumpsys gfxinfo $PKG framestats > framestats.txt

# 3) GC 频率与回收量
adb logcat -c
sleep 30
adb logcat -d | grep 'GC freed' | grep $(adb shell pidof $PKG)

# 4) 进程 CPU 占用（前台 / 后台各采一次）
adb shell top -n 1 -p $(adb shell pidof $PKG)

# 5) 内存与堆
adb shell dumpsys meminfo $PKG | head -n 30
```

## 三、对照测法（判断改动是否有效）

### 0.2.55 新增的可观测项

- 可视化帧率（visFps）现在会单独告警：可视化开启、页面可见且正在播放时，
  若 visFps < 45 则记一条警告（旧版只看 fps，可视化慢半拍看不出来）。
  可视化未开或暂停时不会该报警，不会满屏打印。
- 连续报警内容里的 isFps= 就是可视化实际帧率，用来判断“画面跟不上音乐”。

### 0.2.55 做了什么（用来对照的中间件）

- 扫描并发从 6 降到 2：车机 8 核上并发过高会把界面帧率拖到 30fps。
- 扫描结束后的曲库分析预热延迟 3 秒，且新扫描开始就放弃。
- 滚动与扫描期间推迟列表封面解码（最长等 3 秒，到时必然解码），播放页封面不排队。
- 进播放页是覆盖层开启动画（320ms → 240ms）；路由过渡从整页滑动改为淡入 + 轻微缩放。
- 频谱帧率从约 16fps 提到约 43fps：以前工作线程固定等 60ms，把帧率锁低了；
  现在按采样率算出“恰好够一窗”的时间。
- 频谱映射不再每帧新建数组（车机堆只有约 50MB）。

| 场景 | 操作 | 期望 |
|---|---|---|
| 可视化开启 vs 关闭 | 同一首歌、同样时长 | 关闭时 CPU 与 GC 应明显更低（0.2.52 起可视化按需工作） |
| 播放页 vs 音乐库 | 各自滑动 20 秒 | Janky frames 占比不升高 |
| 前台 vs 后台 | 切到别的应用再回来看 | 后台期间 CPU 应接近 0（可视化停算、只保留播放） |

## 四、已知结论（0.2.52 之前排查过）

- 车机日志里的 GC 风暴来自「每帧新建对象」：可视化频谱探针每帧在音频线程上分配数组、彩虹渐变每帧重建、
  柱状模式一帧建 64 个 Brush、频谱曲线每帧新建 Path。0.2.51 已把频谱计算移出音频线程并清掉大部分每帧分配，
  0.2.52 再把「可视化模糊」改成自绘柔化（同样不再依赖每帧新建对象）。
- 模拟器（x86_64、软件渲染）复现不了车机的 GC 风暴，绝对帧率也不代表车机，因此**以车机上的诊断信息为准**。
