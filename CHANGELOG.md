# 0.2.34

本版按车机专版定位继续深度收敛：裁剪实验性与网络备份链路、精简日志页与一批低频设置，保留本地备份与全部有效的封面能力。

中文更新日志

### 变更

- **日志页**：删除日志级别 / 日志类型 / 搜索 / 运行日志统计 / 暂无日志占位；新增抓取时实时日志展示区（最近 60 条），全局左下角红字提示「日志正在抓取中」。
- **合并搜索到导航**：删除该设置项与入口，行为固定默认开启。
- **封面尺寸调整**：审查确认对曲库媒体无效，删除该设置项及其字符串；封面页其余 10 项（艺术家封面目录 / 图片缓存路径 / 艺术字目录 / 保存路径 / 自动缓存 / Last.fm 地区 / 图片来源优先级 / 动态封面 / 自定义动态封面文件夹 / 专辑盒效果）逐一验证真实生效，全部保留。
- **播放列表音质徽标**：队列、歌曲条目、专辑详情去除音质徽标；删除「播放列表显示音质」设置项及全链路数据键。
- **歌单页入口**：删除「歌单页显示喜欢和五星入口」「长按迷你播放条前往播放来源」两项及全链路残留，行为固定默认。
- **媒体通知按钮**：删除该设置项，通知按钮固定为默认两个。
- **实验性功能**：整页下线，含 crossfade 淡入淡出全链路（协调器、音频处理器链、设置键、测试）清理，无残留。
- **WebDAV 应用数据**：全链路裁剪（客户端、自动备份调度、恢复默认值、设置页、相关字符串与测试）；本地 ZIP/JSON 备份恢复完整保留。
- **设置搜索**：索引重生成，删除项不再出现在搜索结果。

### 回归验证

- 编译通过；全量单元测试零失败；未用字符串 0、未用资源 0、零引用访问器 0。

English changelog

### Changes

- **Log page**: removed log level / log type / search / runtime stats / empty-state placeholder; added a live log area during capture (latest 60 entries) and a global bottom-left red "log capture in progress" indicator.
- **Merge search into navigation**: setting and entry removed; behaviour is now fixed on by default.
- **Cover size adjustment**: audited and found ineffective for library media, so the setting and its strings were removed. The other 10 cover settings (artist cover folder / image cache path / wordmark folder / save path / auto cache / Last.fm region / image source priority / dynamic cover / custom dynamic-cover folders / album-case effect) were each verified to take real effect and kept.
- **Playlist quality badge**: removed from queue, song rows and album detail; the "show quality in playlists" setting and its data keys were removed end-to-end.
- **Playlist page entries**: removed "show liked & five-star entries on playlist page" and "long-press mini player to go to source", with behaviour fixed to defaults and all traces cleaned.
- **Media notification buttons**: setting removed; notification buttons are fixed to the default two.
- **Experimental features**: whole page retired, including a full crossfade removal (coordinator, audio-processor chain, settings keys, tests) with no leftovers.
- **WebDAV app data**: full-chain removal (client, auto-backup scheduler, restore defaults, settings page, strings and tests); local ZIP/JSON backup & restore stays intact.
- **Settings search**: index regenerated so removed items no longer appear.

### Regression

- Compile passes; full unit-test suite passes with zero failures; zero unused strings, zero unused resources, zero orphan accessors.

# 0.2.33