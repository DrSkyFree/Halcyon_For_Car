# 0.2.41

本版调整车机 mini 播放器：整体加高更舒适优雅，右侧歌词改为不再向上滚动的单句展示，长句自适应两行。

中文更新日志

### 变更

- **mini 播放器加高**：浮条高度上限由 96dp 提升到 128dp、上下留白加大，圆形封面同步放大（56/62dp 到 68/76dp），不再只是刚好包住封面，视觉更舒展。
- **右侧歌词去掉向上滚动**：取消原「上一句/当前句/下一句」三行整体上滚的切换方式，改为只显示当前一句、静态居中，切换用淡入淡出（无位移）。
- **长句自适应两行**：歌词字体 18sp、最多两行自动换行；超出两行仍放不下才省略号截断，保证始终显示得下。

### 回归验证

- 编译通过；全量单元测试零失败。

English changelog

### Changes

- **Taller mini player**: raised the floating bar height cap from 96dp to 128dp with larger vertical padding, and enlarged the circular cover (56/62dp to 68/76dp) for a more comfortable, elegant look.
- **No more scrolling lyrics**: replaced the three-line up-scrolling lyric transition with a single static current line, centered, switching via fade only (no movement).
- **Two-line adaptive lyrics**: 18sp font, wraps to at most two lines; ellipsis only if still overflowing, so long lyrics always fit.

### Regression

- Build passes; full unit test suite passes.
# 0.2.40

本版把 core-lrc-fetcher 深度整合的歌词技术嫁接进车机版，并一并修复在线歌词「切歌取消被误判为搜不到、空结果永久锁死、时长硬过滤误伤 Live 版、标题含歌手名污染评分」四个问题。

中文更新日志

### 变更

- **歌词取词技术嫁接（来自 core-lrc-fetcher 深度整合）**
  - 取消安全：新增 `LyricFetchSupport`，在线取词一律「只吞业务异常、透传切歌取消」，取消不再被误标为 no source hit。
  - 空结果短 TTL：在线未命中改为 3 秒短缓存，超时后允许重试，不再出现「cache HIT lines=0 从此不再联网」的死锁。
  - 请求代次校验：每次在线取词带 seq，切歌/重载后旧请求结果不写入当前曲目缓存，避免串台。
  - 时长分层软惩罚：4 秒内不扣分、30 秒内线性软惩罚、超过 60 秒才硬淘汰，Live/Remix 版不再被误杀。
  - 标题清洗：剥除「可不可以-张紫豪」式标题尾部的歌手名后再算曲名分，避免歌手名污染主体相似度。
  - 链路埋点细化：在线阶段追加 query 事件，取消/失败独立埋点（cancel / failed），全部带 seq，便于按一次请求过滤完整时序。
  - AMLL 静态兜底源：新增零密钥 / 零登录 / 零风控的 AMLL TTML DB 源，与三大源并行参与搜索；`LyricHttp` 增加原始文本 GET 能力。

### 回归验证

- 编译通过；新增 `LyricFetchSupportTest` 12 个离线用例（取消透传、时长分层、标题清洗、AMLL 索引解析）通过。

English changelog

### Changes

- **Grafted core-lrc-fetcher lyric improvements into the car build**
  - Cancellation safety: added LyricFetchSupport; online fetch now swallows only business errors and propagates track-switch cancellation, no longer mislabeled as no source hit.
  - Empty result short TTL: online misses cached for 3s only, then retried; no more permanent cache HIT lines=0 deadlock.
  - Request generation seq: each online fetch carries a seq; stale results never pollute the current song cache.
  - Tiered duration soft penalty: no penalty within 4s, linear up to 30s, hard reject only beyond 60s; Live/Remix versions no longer rejected.
  - Title cleaning: strip trailing artist name from titles like "song-artist" before scoring to avoid similarity pollution.
  - Finer tracing: added query stage event, separate cancel/failed events with seq for filtering a single request timeline.
  - AMLL static fallback source: keyless/login-free/risk-free AMLL TTML DB source joined the parallel search; LyricHttp gained raw text GET.

### Regression

- Build passes; 12 new offline LyricFetchSupportTest cases pass (cancellation, duration tiers, title cleaning, AMLL index).
# 0.2.39

本版补齐 U 盘「挂载 → 扫描 → 读取 → 识别」全链路日志埋点，解决 Android 9 车机上导出诊断报告取不全链路、无法分析的问题。

中文更新日志

### 变更

- **U 盘扫描链路埋点补齐**
  - 新增结构化链路埋点 `UsbScanTrace`，统一写入应用自身日志缓冲（诊断报告的权威来源），车机 logcat 读不到时也能还原完整时序；同时仍回写 logcat。
  - 覆盖全链路各阶段：`trigger`（扫描触发来源：U 盘插拔 / 下拉刷新）、`mount`（挂载 / 拔出 / 内容变化及来源）、`roots`（系统卷表 + 挂载点兜底枚举明细）、`channel`（直读 / SAF 各通道耗时、条目数、失败原因）、`merged`（跨通道去重统计）、`enumerate`（枚举汇总）、`stage1`/`stage2`（两阶段扫描耗时与缓存命中）、`library`（曲库入库各阶段）、`complete`（整体完成汇总）、`failed`（失败阶段与原因，WARNING 级避免被高频日志挤掉）。
  - 每条消息为 `阶段 key=value` 格式，便于在导出报告里按 `UsbScanTrace` 关键字过滤出一条完整时序并解析数值。
  - 关键埋点纳入关键缓冲白名单，熄火 / 崩溃前取证也不会被高频日志覆盖。

### 回归验证

- 编译通过；全量单元测试通过，新增 `UsbScanTraceTest` 3 个离线用例验证所有阶段都落入主动缓冲、失败埋点为 WARNING 级、详情为空时不输出多余字段。
- 未用字符串 2 个（历史遗留）、未用资源 0、零引用访问器 0。

English changelog

### Changes

- **USB mount-to-scan pipeline tracing completed**
  - Added structured `UsbScanTrace` instrumentation writing into the app log buffer (authoritative for diagnostic reports); full timeline is reconstructable even when car ROM logcat is unreadable, still mirrored to logcat.
  - Covers every stage: trigger (USB event / pull-to-refresh), mount (mount/eject/content-changed with source), roots (StorageManager + mount-dir fallback), channel (direct/SAF time, counts, failure reason), merged (cross-channel dedup), enumerate (summary), stage1/stage2 (timings and cache hits), library (publish phases), complete (overall), failed (phase + reason, WARNING level).
  - Each message uses a stage key=value format, filterable by the UsbScanTrace tag in an exported report and parseable numerically.
  - Key traces are on the critical-buffer whitelist so they survive pre-shutdown / pre-crash evidence capture.

### Regression

- Build passes; full unit suite passes, with 3 new offline UsbScanTraceTest cases verifying all stages land in the active buffer, failure traces are WARNING level, blank details emit no extra field.
- 2 unused strings (pre-existing), 0 unused resources, 0 zero-reference accessors.
# 0.2.38

本版修掉两件事：设置「维护」页按车机版场景重做，以及根治在线歌词「成功率低、匹配差、等待久」的问题。

中文更新日志

### 变更

- **维护页重做**
  - 裁掉「界面性能检测」（连同性能诊断页与悬浮帧率工具条整块移除）。
  - 新增「清除歌词缓存」：清空已解析的歌词与格式缓存，下次播放重新读取。
  - 新增「清理其他缓存」：清理临时文件、波形/元数据/音质/分析等可再生成的缓存；**不动**远程音源缓存（远程音乐库播放依赖）、艺术家图片缓存、音乐库快照与用户数据；显示当前可清理体积并在清理后刷新。
  - 其余选项复核后保留：图片缓存与乐库快照在车机版仍有对应功能，「恢复默认配置」仅重置设置不动歌曲与歌单。
- **在线歌词取词根治**
  - **日志导出修复**：部分车机 ROM（如 Android 9 的 MTK 定制系统）不支持 logcat 的 `--uid/--pid`，且只打印用法说明而不报错，导致导出的日志里是 usage 文本、没有任何真实记录。现在会自动识别用法输出并依次回退（uid → pid → 不带过滤），实时采集同样修复；导出内容改为**以应用自身日志缓冲为权威**，系统 logcat 仅作补充。
  - **搜索端点修复**：酷狗搜索接口 `songsearch.kugou.com/song/search/v2` 已下线（404），改用 `msearch.kugou.com/api/v3/search/song`。
  - **并发取词**：三大源与 LRCLIB 改为并发竞赛、总耗时由最慢的一个决定（原先串行累加）。LRCLIB（无需鉴权、最稳定）作为主力与三大源同时发起，先命中先用；三大源保留以补充逐字歌词、翻译与罗马音。
  - **匹配算法修正**：相似度由最长公共子序列改为公共子串匹配块口径（更接近 difflib），对「主体相同、前后带修饰词」的候选不再误杀；时长差由 4 秒硬淘汰改为 12 秒上限 + 软扣分（车机本地标签时长常不准确，硬过滤会误杀正确候选）。
  - **查询策略扩展**：由 2 级扩展为 4 级（歌名+歌手 → 歌手+歌名 → 仅歌名 → 仅歌手），每级准备多组搜索关键词（`歌名 歌手` / `歌手 歌名` / `歌手 - 歌名`），逐个尝试、首个有候选即停。

### 实测

同一首《Imagine》：修改前 **21421ms 且完全取不到歌词**；修改后 **1475ms 成功取回 30 行同步歌词**，提速约 14.5 倍。

### 回归验证

- 编译通过；全量单元测试零失败（新增 AppCacheCleanerTest 覆盖缓存清理的安全边界：远程音源/图片/快照/用户数据均不被清理）。
- 车机模拟器实测：维护页「界面性能检测」已消失，新增两项就位，「清理其他缓存」执行后 cache 目录清空且统计同步刷新，无崩溃。

English changelog

### Changes

- **Maintenance page rebuilt**
  - Removed "Performance diagnostics" together with the diagnostics screen and the floating frame-rate toolbar.
  - Added "Clear lyric cache" (parsed lyrics and format availability caches).
  - Added "Clean other caches": removes temporary files and regenerable waveform/metadata/quality/analysis caches; it deliberately leaves remote-audio caches (remote library playback depends on them), artist image caches, library snapshots and user data alone, shows the reclaimable size and refreshes it after cleaning.
  - The remaining entries were reviewed and kept: image and library snapshot caches still back real features, and "restore defaults" only resets settings.
- **Online lyrics fixed**
  - **Log export fixed**: some car ROMs (e.g. Android 9 MTK builds) do not support logcat `--uid/--pid` and only print the usage text without failing, so exported logs contained usage text and no real records. The collector now detects usage output and falls back (uid → pid → unfiltered), live capture included; exports now use the app's own log buffer as the authoritative source with system logcat as a supplement.
  - **Search endpoint fixed**: Kugou's `songsearch.kugou.com/song/search/v2` is gone (404); switched to `msearch.kugou.com/api/v3/search/song`.
  - **Concurrent fetching**: the three music sources and LRCLIB now race concurrently, so total time is the slowest one instead of the sum. LRCLIB (no auth, most stable) races as the primary source and first hit wins; the three music sources remain for word-level lyrics, translation and romanisation.
  - **Matching fixed**: similarity now uses a common-substring block measure (closer to difflib) instead of longest-common-subsequence, so "same title with extra decoration" candidates are no longer wrongly rejected; the duration gap became a 12s ceiling plus a soft penalty instead of a hard 4s cutoff (car-side tag durations are often imprecise and were killing correct candidates).
  - **Query strategy widened**: 2 levels to 4 (title+artist → artist+title → title only → artist only), each with several keyword forms (`title artist` / `artist title` / `artist - title`), stopping at the first one that returns candidates.

### Measured

For the same track ("Imagine"): before **21421ms with no lyrics at all**; after **1475ms returning 30 synced lines** — roughly 14.5x faster.

### Regression

- Compile passes; full unit-test suite passes (new AppCacheCleanerTest locks the safety boundary: remote audio, images, snapshots and user data are never cleaned).
- Car emulator check: performance diagnostics is gone, both new entries are present, "clean other caches" empties the cache directory and refreshes the reported size, with no crash.

# 0.2.37