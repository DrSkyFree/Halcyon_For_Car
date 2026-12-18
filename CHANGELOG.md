# 0.2.36

本版把 Car-Music 的 core-lrc-fetcher 歌词技术完整嫁接到车机版：本地取词链固定为默认并新增「在线获取歌词」总开关，彻底替换原来的「歌词来源优先级」可拖拽排序项。

中文更新日志

### 变更

- **歌词来源优先级彻底移除**：设置「歌词」页不再提供可拖拽排序的来源优先级项。本地取词链（内嵌 TTML → 内嵌普通 → 外挂 TTML → 外挂普通 + SAF 兜底）固定为默认顺序，直接生效。
- **新增「在线获取歌词」总开关**（默认关闭）：关闭时本地未命中即返回无歌词，零网络请求；打开后本地（含本地混存）没有歌词时，自动依次从网易云、QQ 音乐、酷狗、LRCLIB 公益库获取，命中即停。
- **多级关键词解析**：优先用「歌名 + 歌手」精确匹配，再降级为仅歌名；无标签时按文件名拆分（剥离轨号、「 - 」分段、括注版式信息）构造关键词。
- **候选评分择优**：移植 LDDC 评分算法（歌名/歌手/专辑相似度 + 版式 tag 对齐 + 时长差硬过滤），在三大源候选中择优命中，不再出现「评完分又重新搜索」导致评分结果被丢弃的问题。
- **逐字与翻译支持**：支持 SPL 行内逐字时间轴、网易/QQ 的翻译与罗马音，结果转换为 APP 播放页歌词模型，翻译与逐字可直接渲染。
- **来源标识**：在线取回的歌词按来源标记（netease / qqmusic / kugou / lrclib），便于排查。

### 验证

- 编译通过；全量单元测试零失败（新增 12 个在线歌词单测，覆盖 LRC/SPL 解析、关键词解析、评分、模型转换、逐源门控与命中即停）。
- **真实网络验证**：在「在线获取歌词」打开状态下，完整编排器（网易 → QQ → 酷狗 → LRCLIB）真实取回《Imagine》30 行同步歌词（来源 lrclib），链路可用。
- **设备实测**：车机模拟器上确认「歌词来源优先级」已消失、「在线获取歌词」开关就位且写库生效；本地无歌词时在线链路按预期触发并发出三大源请求（无匹配歌名时返回 0 候选，属正确行为）。
- 未用字符串/资源零残留；设置搜索索引已重生成。

English changelog

### Changes

- **Lyric source priority removed**: the drag-to-reorder source priority item is gone from the Lyrics settings page. The local chain (embedded TTML → embedded plain → external TTML → external plain + SAF fallback) is now fixed as the default order.
- **New "Online lyrics" master switch** (off by default): when off, a local miss returns "no lyrics" with zero network requests; when on, the app fetches from NetEase, QQ Music, Kugou and LRCLIB in turn after the local chain misses, stopping at the first hit.
- **Multi-level query resolution**: exact "title + artist" first, then title-only fallback; for untagged files the filename is split (track number, " - " segments, bracketed version tags).
- **Candidate scoring**: LDDC scoring (title/artist/album similarity + version-tag alignment + hard duration filter) picks the best candidate across the three sources; the previous defect where a scored candidate was re-searched and its score discarded is fixed.
- **Word-level and translation support**: SPL inline word timing plus NetEase/QQ translation and romanisation are parsed and converted into the app's player lyric model.
- **Source tagging**: online lyrics are tagged by source (netease / qqmusic / kugou / lrclib) for easier diagnostics.

### Verification

- Compile passes; full unit-test suite passes (12 new online-lyric tests covering LRC/SPL parsing, query resolution, scoring, model conversion, per-source gating and stop-on-hit).
- **Live network check**: with online lyrics enabled, the full orchestrator (NetEase → QQ → Kugou → LRCLIB) actually returned 30 synced lines for "Imagine" (source: lrclib), confirming the chain works.
- **On-device check**: on the car emulator the "lyric source priority" item is gone, the "online lyrics" switch is present and persists to the preference store, and the online chain is triggered as expected when the local chain misses (0 candidates for a non-existent title is correct behaviour).
- No unused strings/resources; the settings search index was regenerated.

# 0.2.35
