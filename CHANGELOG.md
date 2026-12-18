# 0.2.37

本版为歌词链路补齐全链路分段耗时埋点，配合「在线获取歌词」定位歌词卡在哪个环节。

中文更新日志

### 变更

- **歌词链路分段埋点**：歌词请求的每个环节都会记录耗时与命中情况，日志标签统一为 LyricTrace，包含：
  - 缓存命中（cache HIT 及耗时）
  - 本地来源链逐源结果（内嵌 TTML / 内嵌普通 / 外挂 TTML / 外挂普通，HIT/miss 与耗时）
  - 远程歌曲本地路径解析耗时（超过 200ms 单独告警，该步骤可能触发整段音频下载）
  - 在线各源搜索耗时与候选数、评分择优耗时与入选数、各源取词耗时与命中行数、LRCLIB 兜底耗时
  - 最终汇总（done local/online HIT、MISS 与总耗时）
- **阶段事件模型**：新增 LyricFetchEvent（纯 Kotlin，不依赖 Android），在线编排器通过事件回调把分段耗时交给宿主记录，编排器本身保持可在 JVM 环境单测。

### 实测结论

车机模拟器上实测一段本地无歌词的歌曲，埋点直接定位到卡点：本地链 4 个来源合计仅约 18ms，**耗时全部耗在在线源串行等待**——酷狗约 6.3s、网易约 4.5s、QQ 约 0.1s、LRCLIB 瞬时返回，整条在线链合计约 21.4s。此前只能看到「没歌词」，现在能精确看到每一步。

### 回归验证

- 编译通过；全量单元测试零失败（新增 LyricFetchEventTest 覆盖阶段事件上报与回调优先级）。
- 设备实测：LyricTrace 日志按预期逐条输出，可直接读出卡顿环节。

English changelog

### Changes

- **Segmented lyric-chain tracing**: every stage of a lyric request now records its duration and outcome under the LyricTrace tag: cache hit, each local source (embedded TTML / embedded plain / external TTML / external plain), remote local-path resolution (warns above 200ms because it may trigger a full audio download), per-source online search duration and candidate count, scoring duration and selected count, per-source fetch duration and returned lines, LRCLIB fallback, and a final summary (done local/online HIT, MISS, total).
- **Stage event model**: a new pure-Kotlin LyricFetchEvent lets the online orchestrator hand stage timings to the host for logging while the orchestrator stays unit-testable off-device.

### Measured result

On the car emulator, tracing a song with no local lyrics pinpointed the bottleneck: the four local sources took ~18ms in total, while the **whole time was spent waiting on online sources in sequence** — Kugou ~6.3s, NetEase ~4.5s, QQ ~0.1s, LRCLIB instant, ~21.4s for the whole online chain. Previously only "no lyrics" was visible; now each step is readable.

### Regression

- Compile passes; full unit-test suite passes (new LyricFetchEventTest covers stage-event reporting and callback precedence).
- On-device check: LyricTrace lines are emitted as expected and reveal the slow stage directly.

# 0.2.36