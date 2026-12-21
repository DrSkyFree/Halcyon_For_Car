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
