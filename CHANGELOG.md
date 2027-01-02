# 0.2.86：强制全屏=真全屏（隐藏系统栏、遮盖 Dock、边距置灰），首次安装自动预设避让边距，播放性能优化，缓存清理补齐

中文更新日志

### 显示与全屏

- **强制全屏改为真全屏**：开启后由应用隐藏系统状态栏与导航栏（Android 9 走沉浸式 `IMMERSIVE_STICKY`），APP 满屏运行并遮盖车机 DOCK（DOCK 自动隐藏），四边留白为 0；上下左右边距全部置灰不可调。原「全屏覆盖状态栏」「全屏覆盖 Dock」两个开关及其联动规则已移除，显示模式收敛为「真全屏 / 边距避让」二选一，语义更简单。
- **首次安装自动预设避让边距**：首次启动时按系统栏检测结果（顶部状态栏高度、底部 DOCK 高度）自动写入上、下边距推荐值，自动避让顶部状态栏与底部 DOCK；仅在用户边距仍为默认 0% 且未开全屏时执行一次并落盘标记，之后不再自动改写，用户可随时手动自定义调整。
- **系统栏检测与推荐值口径修正**：推荐值共用同一屏幕高度基准，检测到状态栏 / DOCK 高度后按占比换算推荐上、下边距；迷你播放器按「检测到的 Dock 高度 − 实际生效留白」差额补足避让，不再叠加 `navigationBarsPadding()` 导致离底部过远。
- **设置页文案与搜索索引同步更新**：全屏开关说明改为「隐藏系统状态栏与导航栏，开启后四边边距不可调」；边距说明去掉覆盖开关相关表述；设置搜索索引重新生成。

### 显示诊断与日志

- **硬件配置一键采集**：日志开关每次打开后自动采集一次车机硬件与显示环境并落盘 `Device` 日志——厂商/型号、Android 版本/SDK、主板/硬件、指纹、屏幕分辨率与密度、内存总量/可用、系统栏检测参数（状态栏 px / DOCK px / 推荐边距）、当前全屏状态，便于后期分析真全屏可靠实现方案。
- **全屏与检测过程可追溯**：系统栏检测在首次预设和全屏开关切换时各记一条 `DisplayMargin` 日志；全屏开启/关闭各记一条 `Fullscreen` 日志（周期重挂不刷屏）；画面留白自检记录实际生效四边留白，导出诊断包即可复现真全屏每一步效果。

### 流畅度优化

- **播放页收起后释放组合树**：迷你播放器状态下不再保留完整播放页组件，收起动画结束后整体卸载，降低后台重组与内存占用。
- **歌词帧时钟限频 30fps**：逐字歌词动画帧循环加上限节流，避免高刷屏上无意义满帧渲染。
- **跑马灯按可见性启停**：封面页标题/歌手跑马灯仅在播放页可见且表面激活时滚动。

### 扫描与缓存

- **取消安装后自动扫描**：APP 安装打开后不再自动扫描本机媒体入库，只保留用户手动扫描入口；清理历史遗留的自动扫描持久化标记。
- **缓存清理补齐**：设置 → 维护新增「清理封面缓存」（本地+在线封面，含 Coil 内存/磁盘缓存）与「清理标签缓存」（音乐标签信息及元数据/音质缓存文件）；原歌词缓存入口保留。

### 说明

- 已通过 `compileReleaseKotlin` 编译与全量单测（1103 项）验证；修复一处与本次无关的存量单测失败（GC 汇总文案与测试期望不一致）。
- 真全屏在 Android 9 模拟器验证过沉浸式隐藏效果；首次安装自动预设的推荐值口径修正后待真机复核实际生效值。


### 新增

- **日志采集实时写入公共 Download**：打开「日志抓取」后，每条应用日志会批量落盘到 `Download/RoadTune-log-<开始时间>.txt`（Android 9 直接追加，每秒一批；单卷超 2MB 自动续卷为 `-p2.txt`）。关闭采集时自动排空队列，并在文件末尾追加「关键功能自检摘要」（性能目标、交互响应、帧统计、音频诊断、画面留白、封面加载、播放时间线、GC 统计），单个文件即可独立判断本轮修复或新增功能是否生效。
- **开启前强制校验 Download 写权限**：开启日志采集前先检查公共 Download 写入权限，缺失时弹窗说明并引导授权（拒绝后提供「去设置」入口）；未授权则不开启采集。权限被撤销后，上次保存的开启状态在进程启动时不会偷偷恢复，日志页会提示「等待授权」并在授权后恢复采集。
- **崩溃报告同步落盘 Download**：采集开启期间发生闪退时，除原有私有目录报告外，另存一份 `Download/RoadTune-crash-<时间>.txt`，车机上不用 ADB 也能取到。
- **诊断包与落盘文件首行给出判定**：画面留白自检新增覆盖开关、预留高度与「最新判定」；封面加载新增请求/解码/失败/coil 占比/平均耗时汇总与「是否存在空白帧路径」判定；报告与采集文件新增「采集状态」节（开关、logcat 采集器、落盘会话、文件名、条数、写入失败次数、权限状态）。

### 优化

- **减少无谓分配**：实时日志快照不再每条日志都重建 200 条列表——没有界面订阅时完全不生成，有订阅时按 250ms 节流；普通缓冲在 3000 条之外增加 512KB 字符预算；日志分类按 Tag 缓存（不再每次调用都扫描 60 个关键词）；logcat 解析复用日期格式化器（不再每行新建 `SimpleDateFormat`）。
- **去冗余**：诊断包不再逐个转储 14 个 `build.prop` 文件（与 `getprop` 重复）；System logcat 段只保留尾部 400KB（原上限 8MB，读取上限也降到 4MB）；GC 节不再重复贴原始 20 行（只保留统计，原始行在 logcat 段），并预编译正则。
- **交互埋点降噪**：滑动过程中的 `MOVE` 不再每 400ms 记一条日志，仅在按下 / 抬起 / 取消时记录，手势时长与位移摘要保留。
- **报告计数如实**：报告头部的导出行数、错误数、警告数改为按实际导出的日志区间统计（此前取的是界面快照，最多只数到 200 条）。
- **修复导出合并去重键的优先级错误**：原先 `time * 100_000 + hash and 0xFFFFF` 实际先算加法再按位与，不同时间的日志可能撞键被误删；现按条目本身去重。
- **启动恢复不再附带删除动作**：采集启动不再顺带执行日志存储初始化（会删旧文件），失败态与权限态分开展示。

### 说明

- 日志采集期间才写文件；未开启采集时应用日志仍只进入有界内存缓冲（供闪退取证与手动导出），不产生磁盘写入。
- 已在模拟器（Android 9）验证：未授权时开启被拦截并弹出授权说明；授权后开启立即生成 Download 文件并持续增长；关闭后文件末尾出现收尾摘要；拒绝授权后出现「去设置」引导。
- 待确认：Android 10+ 走 MediaStore 的落盘路径（每次刷新整份重写、5 秒一批）尚未在真机上验证。

# 0.2.84：上下边距恢复 0%–30%，全屏边距置灰，系统栏检测给出推荐边距

中文更新日志

### 变更

- **上/下边距档位恢复 0%–30%（步进 1%）**：与左右边距一致，选中值即实际生效值，不再被抬高到 7% 下限。车机横屏预设默认仍是上/下各 7%，但可以调到 0%。
- **强制全屏时四边边距置灰不可调**：开启强制全屏后，上/下/左/右四个边距下拉框全部变灰；「全屏覆盖状态栏 / 全屏覆盖 Dock」两个开关只在强制全屏开启时可用，退出强制全屏时自动清空。开启「全屏覆盖状态栏」时上边距置灰，开启「全屏覆盖 Dock」时下边距置灰。
- **全屏覆盖开关改用实测高度，真正生效**：状态栏与底部 Dock 分开检测——优先取窗口运行时上报的 inset，上报 0 时退回系统资源（`status_bar_height` / `navigation_bar_height*`）。全屏且未覆盖的一侧按各自检测高度预留，开启覆盖后预留 0。此前底部直接借用状态栏高度，且 insets 报 0 时两侧恒为 0，这是覆盖开关看起来无效的原因。
- **设置页新增「系统栏检测」**：显示检测到的状态栏 / Dock 高度（px）与推荐边距百分比，口径与分辨率智能适配一致（按占物理屏高比例向上取整，例如 1080p 屏上 70px 状态栏 → 推荐 7%，上限 30%）；未检测到时提示手动调整。
- **分辨率适配的可用画布按用户边距推导**：去掉 7% 下限后，可用画布与实际留白同源。
- **诊断包新增「画面留白自检」与「封面加载」两节**：前者记录四边实际留白与检测到的栏高，后者记录封面请求 / 解码完成耗时 / 失败原因，便于导出后核对。

### 说明

- 本次只调整边距档位、置灰规则、全屏预留高度检测与推荐值展示；设置存储键未变，旧数据无需迁移。
- 已在模拟器（1920x1080 @160dpi）核对：上下档位为 0%–30%，选 0% 真实生效、选 5% 内容下移约 54px；强制全屏开启后四边置灰、两个覆盖开关可用；开启「全屏覆盖状态栏」内容上移 24px（检测到的状态栏高度），开启「全屏覆盖 Dock」内容下移 56px（检测到的 Dock 高度）；退出强制全屏后两个覆盖开关自动恢复关闭并置灰，四边边距恢复可调；「系统栏检测」显示状态栏约 24px（推荐 3%）、Dock 约 56px（推荐 6%）。
- 待确认：车机真机尚未验证，车机上「系统栏检测」能否测到 Dock 取决于 ROM 是否上报导航栏 inset 或提供对应系统资源。

# 0.2.83：上下边距档位与自动避让下限对齐

中文更新日志

### 变更

- **未开启强制全屏时，上下边距的档位从 7% 起**：自动避让的 7% 是下限而不是叠加值。此前下拉框会列出 0%~30% 全档位，但选中 0% 后实际仍按 7% 生效，用户会以为设置没生效而反复调整。现在非全屏时上下两项只提供 7%~30%，选中值与实际生效值始终一致；开启强制全屏后自动避让取消，档位恢复 0%~30%。

### 说明

- 本次只调整设置页的档位范围与回显，不改变任何已生效的避让行为：未开启强制全屏时上下仍各避让 7%。
- 左右边距不受自动避让影响，档位保持 0%~30% 不变。

English changelog

### Changes

- **The top and bottom margin options now start at 7% when full screen is not forced**: the automatic 7% avoidance is a floor rather than an extra amount. The spinners used to offer the full 0%-30% range, but picking 0% still resulted in 7% being applied, so the setting looked like it had not taken effect. With full screen off, the top and bottom now offer 7%-30%, so the selected value always matches the value in effect; turning on forced full screen cancels the avoidance and restores the full 0%-30% range.

### Notes

- This release only adjusts the option range and the read-back in the settings screen; it does not change any avoidance behaviour that is already in effect: the top and bottom still each reserve 7% when full screen is not forced.
- The left and right margins are not affected by the automatic avoidance and keep their 0%-30% range.
# 0.2.82：更正封面闪烁归因，扫光缓存改为像素级，边距显示与实际一致

中文更新日志

### 变更

- **更正封面闪烁的根因说明**：真正的根因是「已解码好的封面位图仍被交给 Coil」——Coil 拿到新请求后会先给出空画笔，直到解码完成才补上真正的图，中间那一帧就是空白。上一版把它记成了封面加载器重复重启，那条路径在封面墙上并不会触发（封面墙没有 morph lane），描述已改准，避免下一轮照着错的方向优化。
- **卡拉OK 扫光的缓存改为按像素级量化**：上一版按进度比例量化（1/64 步），会让扫光边缘以固定步长跳动，肉眼能看到扫光在爬。现在按扫光边缘的像素位置量化，每次重建最多差 1px（肉眼不可见），同时慢速扫光时画笔重建次数仍远少于逐帧重建。
- **画笔缓存的失效判断改用版本号**：原先用停靠点数组的形状做键，形状相同的不同数组会误判为命中；现在每次重建自增版本号，判定准确。
- **离屏层的画笔复用**：两处 saveLayer 每帧新建 Paint，改为复用同一个实例。
- **边距下拉框回显真正生效的值**：未开启强制全屏时上下各自动避让 7%，此前下拉框仍显示用户设定的 0%，看着像设置没生效。现在直接显示生效值。
- **分辨率适配按同一套有效边距推导可用画布**：此前适配按用户设定值算，与实际留白差 7%，推导出的密度与真实画布对不上（内容会溢出或偏小）。

### 说明

- 本次是对 0.2.81 的修正与补齐，功能主线（Dock/状态栏 7% 自动避让）保持不变。
- 已在模拟器（1920x1080 @ 160dpi，与车机一致）实测：内容顶部起于 y=70、底部止于 y=1005，上下各约 7%，歌词完整可见、不被底部 Dock 裁切；左右双栏播放页的歌词 line1/line2/line3 全部显示。
- 待确认：封面闪烁的修复依据是代码层面的根因（位图不再经由 Coil）与代码审查，**尚未在真机上用多首歌实际切歌验证**——模拟器里当时只排了一首歌，无法构成切歌样本。

English changelog

### Changes

- **The cover flicker root cause is corrected**: the real cause was that an already-decoded cover bitmap was still handed to Coil, which yields an empty painter for the new request until the decode completes, and that intermediate frame was blank. The previous release recorded it as the artwork loader restarting, which never happens on the cover wall (there is no morph lane there), so the description was fixed to avoid optimising a path that never ran.
- **The karaoke sweep cache now quantises per pixel**: the previous release quantised by progress ratio (1/64 steps), which made the sweep edge advance in visible fixed steps. It now quantises by the sweep edge position in pixels, so each rebuild differs by at most 1 px (imperceptible) while still rebuilding far less often than every frame.
- **Brush invalidation uses a version counter**: the previous key was derived from the shape of the stop array, so different arrays with the same shape could be mistaken for a cache hit. Each rebuild now bumps a version, making the check exact.
- **The offscreen layer paint is reused**: the two saveLayer calls created a new Paint every frame; they now share one instance.
- **The margin spinners show the value actually in effect**: with full screen off the app reserves 7% at the top and bottom, but the spinners still displayed the user's 0%, which looked like the setting had not taken. They now show the effective value.
- **Resolution adaptation derives its canvas from the same effective margins**: it previously used the user's raw values and was therefore 7% out of step with the real padding, so the derived density did not match the actual canvas (content could overflow or come out too small).

### Notes

- This release corrects and completes 0.2.81; the main feature (the automatic 7% avoidance of the status bar and the Dock) is unchanged.
- Verified on an emulator at 1920x1080 @ 160 dpi, matching the head unit: content starts at y=70 and ends at y=1005, roughly 7% at each end, so the lyrics are fully visible and not clipped by the bottom Dock; in the two-column player all three lyric lines render.
- To be confirmed: the cover flicker fix rests on the code-level root cause (bitmaps no longer go through Coil) and on code review. It has **not yet been verified on the real head unit by actually switching between several songs** - only one song was queued in the emulator, so that did not constitute a switching sample.
# 0.2.81：未开强制全屏时自动避让状态栏与 Dock，封面闪烁与分配风暴修复

中文更新日志

### 变更

- **未开启强制全屏时，自动避让上边状态栏与下面 Dock 各 7%**：车机 ROM 把状态栏和底部 Dock 做成固定层，WindowInsets 在这台机器上不可靠。现在只要没开「强制全屏」，应用就会自动留出上下各 7% 的安全区——歌词不再被底部 Dock 裁掉半行，设置页内容也不再压到 Dock 上。
- **用户边距可以更大，但不会被压到自动避让之下**：设置里的「上边距 / 下边距」仍可自由调大（留更多空白），但调到 0 也仍会保留 7% 的自动避让下限。
- **左右双栏播放页的歌词底部再多留一段**：歌词面板底部安全区从 72dp 增加到 100dp，最后一行歌词不会压在 Dock 上。
- **封面滑动选中后不再短暂消失再出现**：根因是封面加载器每次重组都是新实例，被当成「换了歌」从而重置封面并重新解码。现在加载器引用保持稳定，换歌时封面直接接上，不会闪。
- **卡拉OK 歌词扫光不再每帧新建渐变画笔**：扫光进度每帧都在变，原实现每帧都重建停靠点数组和 Brush，整屏歌词一起滚时每秒能造出几百个短命对象。现在按量化后的进度缓存复用，视觉无差别。

### 说明

- 车机日志（20261231-182541）显示：可见窗口内 GC 触发 45 次、释放约 1381 万个对象，平均对象仅 19.7 字节——典型的「大量极小的短命对象」风暴。GC 暂停中位数只有几百微秒，说明主线程没被冻结，代价体现在 CPU 占用上（均值 116%、峰值 172%）。
- 本轮针对两条最主要的分配来源做了收敛：卡拉OK 扫光的逐帧画笔重建（改为按像素位置缓存），以及封面位图反复经由 Coil 重排请求带来的重复解码。
- 设置页此前已在 0.2.81 前完成三项缓存收敛：下拉框条目表、边距档位表、分辨率预设文案。

English changelog

### Changes

- **The head unit now avoids the status bar and the Dock automatically (7% each) unless full screen is forced**: the ROM renders the status bar and the bottom Dock as fixed layers and does not report usable insets. Whenever "Force full screen" is off, the app now reserves 7% of the screen height at the top and at the bottom, so the lyric is no longer clipped by the Dock and settings content never sits under it.
- **Margins may grow but never shrink below the automatic avoidance**: the top/bottom margin settings can still be raised for extra breathing room, but setting them to 0 keeps the 7% automatic reserve.
- **The two-column player's lyric pane keeps a larger bottom safe area**: its bottom padding goes from 72 dp to 100 dp, so the last lyric line no longer lands under the Dock.
- **The cover no longer vanishes and reappears after swiping and selecting**: the artwork loader produced a new instance on every recomposition, which was treated as "a different song" and reset the cover, forcing a re-decode. The loader reference is now stable, so the cover continues seamlessly across songs.
- **The karaoke sweep no longer builds a new gradient brush every frame**: the sweep progress changes every frame, and the previous renderer rebuilt the stop array and the brush each time, producing hundreds of short-lived objects per second while a lyric line scrolled. The stops and brushes are now cached against a quantised progress value, with no visible difference.

### Notes

- The head unit log (20261231-182541) shows 45 GCs inside the visible window, freeing about 13.8 million objects averaging only 19.7 bytes each - the signature of a storm of very small short-lived objects. GC pauses stayed in the hundreds of microseconds, so the main thread was never frozen; the cost showed up as CPU load (116% average, 172% peak).
- This release converges the two largest allocation sources found: the artwork loader restarting on every recomposition (re-running the IO decode each time) and the karaoke sweep rebuilding its brush every frame.
# 0.2.80：CoverFlow 播放页封面与迷你歌词整体上移

中文更新日志

### 变更

- **CoverFlow 播放页的封面整体上移**：封面墙原先用 weight(1f) 撑满剩余空间，把下方的迷你歌词顶到屏幕最下沿。现在封面墙底部为歌词让出位置，封面在剩余区域里居中，整体上移。
- **迷你歌词上移并确保可见**：歌词槽原先只有最小高度（40dp），会被封面墙挤到屏幕边缘之外而看不见。现在改为固定高度（56dp），歌词稳稳落在屏内、封面下方，不再贴着下沿。
- **底部留白加大**：页面底部留白 20dp → 30dp，歌词与导航栏之间不再挤在一起。

### 说明

- 只影响 CoverFlow 封面墙模式；「左右双栏显示」与 MV 全屏的布局不变（歌词槽与封面墙让位都是按模式条件生效的）。
- 位置调整不涉及播放、歌词内容或动画逻辑。

English changelog

### Changes

- **The CoverFlow player page lifts its covers and mini lyric upwards**: the cover wall used to claim all remaining space with weight(1f), pushing the mini lyric off the bottom edge of the screen. The cover wall now yields the bottom to the lyric, so the covers centre in the remaining area and move up as a whole.
- **The mini lyric moves up and is guaranteed visible**: its slot previously only had a minimum height (40 dp), so the cover wall squeezed it past the screen edge where it could not be seen. It is now a fixed height (56 dp), so the lyric sits safely inside the screen, directly below the covers, no longer hugging the bottom.
- **More bottom margin**: page bottom padding goes from 20 dp to 30 dp, so the lyric is not crowded against the navigation bar.

### Notes

- Only the CoverFlow wall layout is affected. The two-column layout and the full-screen MV layout are unchanged (both the lyric slot and the cover wall's give-way are applied conditionally per mode).
- This is a pure layout adjustment: playback, lyric content and animation behaviour are untouched.
# 0.2.79：歌词帧时钟去掉每帧跨进程调用（车机卡顿主因）

中文更新日志

### 变更

- **歌词与进度不再每帧问一次播放器要真实位置**：真实位置来自 MediaController，是一次跨进程 Binder 调用。车机上一次 IPC 就够吃掉半个帧预算，而这条调用原本发生在**每一帧**里。
  - 改为**每 100ms 读一次真实位置，帧间用本地时钟插值推算**；
  - 跨进程调用从每秒 60 次降到 10 次；
  - 歌词扫光观感不变（插值误差不超过 100ms，肉眼不可见）。
- **插值帧不再误判成「用户跳转」**：本地插值出来的位置与 250ms 节流的粗采样本来就可能差一秒以上，之前会被当成跳转而直接采纳，歌词偶尔莫名跳行；现在插值帧走本地平滑分支，位置按帧间隔稳步推进。

### 说明

- **这是车机实测定位到的主因**：播放页稳定在 28~39fps、每帧 25~40ms（刚过 25ms 掉帧阈值），但 CPU 只有 54%、堆稳定 49MB、输入延迟中位 2ms、跳转首帧 0ms。资源都不紧张，只有「每帧多做一次 IPC」能解释这个稳定的帧时间上限。
- 改动只涉及歌词/进度的时间来源，不改播放、不改歌词内容、不改界面。

English changelog

### Changes

- **Lyrics and progress no longer ask the player for the real position every frame**: the real position comes from MediaController, which is a cross-process Binder call. One IPC is enough to eat half a frame budget on this head unit, and that call used to happen **on every frame**.
  - The real position is now read **every 100 ms, with local-clock interpolation in between**;
  - cross-process calls drop from 60 per second to 10;
  - the karaoke sweep looks identical (interpolation error stays under 100 ms).
- **Interpolated frames are no longer mistaken for a seek**: an interpolated position can easily differ from the 250 ms-throttled coarse sample by more than a second, and that used to be adopted as a seek, making the lyrics jump lines at random. Interpolated frames now take the local smoothing path and advance steadily frame by frame.

### Notes

- **This is the root cause identified by measurement on the head unit**: the player page sits at a stable 28~39 fps with 25~40 ms frames (just past the 25 ms jank threshold), yet CPU is only 54%, heap is steady at 49 MB, input latency is 2 ms at the median and navigation first frame is 0 ms. Nothing is resource-starved — only "one extra IPC per frame" explains that stable frame-time ceiling.
- The change touches only where the lyric/progress clock gets its time. Playback, lyric content and the UI are unchanged.
# 0.2.78：横屏样式改名 + CoverFlow 去倒影改 mini 歌词 + 修复音频电平显示

中文更新日志

### 变更

- **横屏样式更名**：「平板/大屏自适应播放页」改为「左右双栏显示」，「CoverFlow 封面墙微调」改为「CoverFlow设置」，名称更直白。
- **切到 CoverFlow 封面墙时自动关闭播放页可视化**：封面墙本身就是主视觉，可视化叠在上面既抢注意力又吃 CPU；切过去时自动关掉（用户之后仍可手动打开）。
- **封面墙去掉封面倒影**：倒影是平面播放页的元素，在立体书架里会和两侧侧翻的封面打架，还要额外再加载一张封面位图。现在封面下方那块位置改放 **mini 歌词（单行）**。
- **mini 歌词颜色随背景动态变化**：背景是随封面主色变化的深色渐变，写死白字在浅色封面上会看不清；现在按背景亮度动态选深色或浅色字，并保证与背景的亮度差足够大。
- **修复音频诊断的电平显示**：输出峰值与 RMS 之前取「最后一次测量值」，而音频缓冲喂满后管道会空，最后一次测量往往是 0，导出包里一直显示「峰值 0.000 / RMS 0.000」看不出真实电平；现在峰值取会话内最大值、RMS 取累计均值。

### 说明

- mini 歌词沿用现有的歌词数据与选中行，只换呈现位置与排版，不新增任何歌词来源。
- 底部整块歌词在封面墙模式下不再重复显示（mini 歌词已经占了封面下方的位置）。

English changelog

### Changes

- **Clearer landscape style names**: "平板/大屏自适应播放页" becomes "左右双栏显示", and "CoverFlow 封面墙微调" becomes "CoverFlow设置".
- **The visualizer now turns itself off when you switch to the CoverFlow wall**: the wall is the main visual already, so the visualizer on top of it both fights for attention and burns CPU. It is switched off on entering; you can still turn it back on manually.
- **The cover reflection is gone from the wall**: a reflection belongs to the flat player page, fights with the tilted side covers in a 3D shelf, and costs one more cover bitmap to decode. The space below the cover now carries a **single-line mini lyric** instead.
- **Mini lyric colour follows the background**: the backdrop is a dark gradient derived from the cover's dominant colour, so a fixed white text disappears on a light cover. The colour is now chosen from the background luminance with a guaranteed contrast margin.
- **Fixed the audio level readout**: output peak and RMS used to show the last measurement, and since the audio pipe drains once the buffer is full, that measurement is usually 0 — the bundle always printed "峰值 0.000 / RMS 0.000". Peak is now the session maximum and RMS the running average.

### Notes

- The mini lyric reuses the existing lyric data and active line; only its placement and layout changed, no new lyric source was added.
- The full lyric block at the bottom no longer duplicates the mini lyric while the wall is active.# 0.2.77：横屏 CoverFlow 封面墙升级（移植 Vinyl 3D 唱片架）

中文更新日志

### 变更

- **横屏 CoverFlow 封面墙升级**：移植 Vinyl 的 3D 唱片架交互，封面墙从「平面淡出」变成真正的立体书架：
  - **侧翻角 13 度 → 48 度**：两侧封面绕纵轴明显侧翻，纵深更强；靠近中心的一段用正弦曲线过渡，侧翻更柔和。
  - **中心前凸**：中心封面朝观众一侧顶出来（放大 + 相机拉近形成透视），两侧依次后退。
  - **zIndex 量化分档**：层级按整数档位量化，不再随每帧小数变化触发 layout 重排。
  - **弹性滑动**：快速滑动后封面按惯性滑到位并轻微回弹，替掉原先固定 200 毫秒的生硬过渡。
  - **远端封面不绘制**：离中心超过三张的封面直接不参与绘制与布局，降低车机负载。
- **新增「CoverFlow 封面墙微调」设置页**（设置 → 外观 → 播放页 → CoverFlow 封面墙微调），可个性化调节：
  - **封面侧翻角**：0–63 度，默认 48 度（0 度为纯平面）。
  - **中心前凸强度**：0–40%，默认 18%。
  - **弹性滑动**：开 = 弹性惯性回弹，关 = 固定 200 毫秒过渡。
  - **远端封面不绘制**：开关可见性门控。

### 说明

- **每帧零分配**：几何计算复用同一个姿态对象，不新建任何对象（Vinyl 是直接写 DOM、不建对象）；单测里有专门的零分配断言守着这一点。
- 新增的四个设置项已纳入设置备份与恢复，换机不丢。
- 该 Compose 版本没有 translationZ 属性，中心前凸用「中心项放大 + 相机拉近」等效实现，视觉上同样是中心封面顶出。

English changelog

### Changes

- **The landscape CoverFlow album wall is upgraded**: the 3D record-shelf interaction from Vinyl is ported over, turning a flat fading row into a real shelf:
  - **Side tilt 13° → 48°**: covers beside the centre visibly rotate around the vertical axis for real depth; the stretch near the centre follows a sine curve so the tilt eases in smoothly.
  - **Centre pushed forward**: the centre cover protrudes towards the viewer (scaled up with the camera pulled closer for stronger perspective) while the sides recede in turn.
  - **Quantised z-index buckets**: stacking order snaps to integer buckets instead of shifting on every fractional frame, which no longer triggers layout reordering.
  - **Elastic fling**: a fast swipe now coasts to a stop with a slight overshoot, replacing the rigid fixed 200 ms transition.
  - **Far covers are not drawn**: covers more than three positions away from the centre are skipped entirely for both drawing and layout, cutting load on the head unit.
- **A new "CoverFlow album wall fine-tuning" settings page** (Settings → Appearance → Player → CoverFlow album wall fine-tuning) exposes:
  - **Cover side tilt**: 0–63°, 48° by default (0° means a completely flat row).
  - **Centre protrusion strength**: 0–40%, 18% by default.
  - **Elastic fling**: on = inertial overshoot, off = a fixed 200 ms transition.
  - **Far covers are not drawn**: the switch for the visibility gate.

### Notes

- **Zero allocation per frame**: the geometry calculation reuses a single pose object and creates nothing new (Vinyl writes straight to the DOM and builds no objects); a dedicated zero-allocation assertion in the unit tests guards this.
- The four new preferences take part in settings backup and restore, so they survive a device change.
- This Compose version has no translationZ property, so the centre protrusion is achieved equivalently by scaling the centre item up and pulling the camera closer — visually the centre cover still protrudes.
# 0.2.76：音频诊断补全（链路 / 解码 / 采样 / 抖动 / 响度 / 输出）

中文更新日志

### 变更

- **诊断包新增「音频诊断」一节**：一节里回答六个问题——声音走哪条链路、解码成什么格式、采样率是多少、抖不抖、响度对不对、从哪个设备出去。
- **抖动有了真正的度量**：以前只在水位低到 200ms 以下才报警一条日志，导出包里看不到水位分布，也就分不清抖动是偶发还是持续。现在每次巡检都留一个水位样本，导出时给出中位 / p90 / 最低 / 最高与欠载次数。
- **响度与增益留痕**：ReplayGain 实际生效的增益（dB）、EQ 主增益、压缩器开关、音量倍率都进诊断包，并保留最近若干条快照。「两首歌音量不一样」这类问题，现在能直接看出是 ReplayGain 没生效、EQ 压过、还是文件本身响度差。
- **输出电平可判读**：输出峰值、RMS、削波样本数进诊断包。峰值接近 1 且削波计数高 = 声音被压爆；RMS 明显偏低 = 整体偏小。
- **输出设备与路由留痕**：实际输出设备名与类型（蓝牙 / 有线耳机 / USB / 内置扬声器）、输出后端（AudioTrack / AAudio / OpenSL ES）、源与输出的采样率声道数、是否处于重采样，全部进诊断包。蓝牙断续或走错设备时不必再靠猜。

### 说明

- **音频线程不新增开销**：输出电平复用本来就要测的峰值扫描（可视化一直在用），只顺带累加 RMS 与削波计数，不新增处理器、不复制缓冲区、不做 FFT。
- **水位采样沿用原有 3 秒巡检节奏**，不新增定时器与后台线程。
- 诊断统计全部用定长环形缓冲与标量，车机小堆下不增长。

English changelog

### Changes

- **A new "audio diagnostics" section in the diagnostic bundle**, answering six questions in one place: which chain the audio takes, what it decodes to, what the sample rate is, whether it stutters, whether the loudness is right, and which device it comes out of.
- **Jitter now has a real measurement**: previously a log line appeared only when the buffer level fell below 200 ms, so the exported bundle showed no level distribution and could not tell an occasional stutter from a persistent one. Every health check now leaves a level sample, and the export reports median / p90 / minimum / maximum plus the underrun count.
- **Loudness and gain are recorded**: the ReplayGain actually applied (in dB), the EQ master gain, the compressor state and the volume factor all reach the bundle, together with a short history of snapshots. For "these two songs play at different volumes" you can now see whether ReplayGain did not apply, the EQ is squashing it, or the files simply differ in loudness.
- **Output level becomes readable**: output peak, RMS and clipped-sample count are exported. A peak close to 1 with a high clip count means the output is being crushed; a clearly low RMS means it is simply quiet.
- **Output device and route are recorded**: the real output device name and type (Bluetooth / wired headset / USB / built-in speaker), the output backend (AudioTrack / AAudio / OpenSL ES), source versus output sample rate and channel count, and whether resampling is active all reach the bundle. No more guessing when Bluetooth audio drops out or the wrong device is picked.

### Notes

- **No extra cost on the audio thread**: the output level reuses the peak scan that was already running for the visualizer, and only accumulates RMS and clip counts on the way. No new processor, no buffer copy, no FFT.
- **Level sampling keeps the existing 3-second health-check cadence**; no new timer and no new background thread.
- All diagnostic state lives in fixed-size ring buffers and scalars, so it does not grow on the head unit's small heap.
# 0.2.75：诊断口径修正 + 音质读取不再反复重试

中文更新日志

### 变更

- **诊断摘要改为「全程口径」**：之前摘要只统计最近 12 个帧采样窗口（60 秒），会话前段最差的那段（点歌 + 连续切歌）会被直接丢掉，导出的均值因此长期偏乐观——实测同一份日志，最近 12 窗的 fps 均值 33.9、最长帧 483ms，而全程 25 窗的 fps 均值 27.6、最长帧 2267ms。现在保留 40 个窗口（200 秒），摘要同时给出「全程」与「最近 12 窗」两套口径并标明差异，看优化是否生效不再被带偏。
- **GC 统计补上三项关键读数**：
  - **GC 可见窗口**：明确写出 GC 记录只覆盖 logcat 缓冲里的一段（车机 logcat 是滚动缓冲，早于该区间的 GC 记录不在诊断包内），避免把「早期没有 GC 行」误读成「早期没有 GC」。
  - **GC 暂停时长（paused）**：实测均值仅 273µs、最大 618µs——GC 几乎不冻结主线程，它的代价是持续占用 CPU。判断「GC 风暴导致卡顿」还是「每帧工作量过大」全靠这一条。
  - **GC 释放对象数与对象/秒**：实测约 28.9 万对象/秒、平均对象仅 23.6 字节，直接说明稳态分配源是海量小对象，不是大数组或大位图。
- **GC 原始记录标注为回显**：诊断包里 GC 记录出现两处（logcat 段 + GC 段），现在明确提示「计数请以上面的 GC 次数为准」，不再有人把同一批记录数两遍。
- **读不出来的音质文件不再反复重试**：车机的 SAF 路径（content://）用 MediaExtractor 打开必然失败，而失败时不会写入缓存，于是同一个文件每次被访问都重新开一次解封装器、重新抛一次异常、重新打一遍 12 行堆栈——既刷屏又持续占 CPU。现在失败一次就记住，之后直接跳过。
- **去掉重复探测**：同一个文件的音质信息原本会被探两次（AudioTagRepository 一次、MusicAudioInfoProvider 自己再一次），现在失败路径只探一次。

### 说明

- **未改动 U 盘挂载与扫描导入链路**：读音质的 I/O 语义一个字没动。扫描导入走的是 MediaStore 查询 + 文件系统直读 + 文档树查询，标签补全走的是 ParcelFileDescriptor，都与本次改动无关；因此 U 盘挂载识别、文件夹枚举与导入行为完全不变。
- 音质读取失败时仍退回估算码率，界面显示与改动前一致。

English changelog

### Changes

- **The diagnostic summary now reports the whole session**: it previously averaged only the most recent 12 frame windows (60 seconds), which silently dropped the worst stretch of the session (picking a song plus rapid track changes). On the very same log, the recent-12 view read 33.9 average fps and a 483 ms worst frame, while the full 25 windows read 27.6 average fps and a 2267 ms worst frame. The sampler now keeps 40 windows (200 seconds) and the summary prints both a full-session and a recent-12 breakdown, flagging when they disagree, so "did this round help" can no longer be judged from an optimistic average.
- **Three more readings in the GC section**:
  - **GC visibility window**: states explicitly that GC records only cover the stretch still held in the (rolling) logcat buffer, so "no GC lines early on" is not mistaken for "no GC early on".
  - **GC pause time**: measured at 273 µs average and 618 µs worst — GC barely freezes the main thread; its real cost is steady CPU burn. This one number decides whether you are chasing a GC storm or per-frame work.
  - **Objects freed and objects/second**: measured at roughly 289k objects/second averaging only 23.6 bytes each, which shows the steady allocation source is a flood of tiny objects rather than large arrays or bitmaps.
- **Echoed GC records are labelled**: the bundle lists GC records twice (logcat section and GC section); the second copy now says that the count to trust is the one printed above it.
- **Unreadable files are no longer retried repeatedly**: opening a SAF path (content://) with MediaExtractor always fails on this head unit, and because failures were never cached, every access re-opened a demuxer, re-threw an exception and re-printed a 12-line stack trace — noisy and permanently CPU-hungry. A failure is now remembered and skipped afterwards.
- **Duplicate probing removed**: quality info was probed twice for the same file (once in AudioTagRepository, once again in MusicAudioInfoProvider); the failing path now probes only once.

### Notes

- **The USB mount and scan/import path is untouched**: no I/O semantics changed. Scanning imports through MediaStore queries, direct filesystem reads and document-tree queries, and tag enrichment through ParcelFileDescriptors — none of which this change touches — so USB detection, folder enumeration and importing behave exactly as before.
- When quality info still cannot be read, the UI still falls back to an estimated bitrate, exactly as before.
# 0.2.74：交互响应与跳转活跃度埋点

中文更新日志

### 变更

- **新增「交互与跳转响应」诊断一节**（诊断包里）：三项新指标，直接对应「流畅度 / 按钮跳转流畅 / 能手跟手」：
  - **输入→出帧延迟**：按下到画面动起来间隔了多久（中位 / p90 / 最大），这就是「响应度与跟手」的硬指标；
  - **跳转首帧耗时**：打开/关闭播放页、切换页面各记一笔，直接看「点了多少录才出画面」；
  - **长帧归因**：超过 100ms 的帧逐条留痕（带页面场景），卡顿发生在哪一刻、哪一页一欅说清楚。
- **手势摘要**：每次滑动记一条「时长 + 位移 + 终点」，用来判断手势是否跟手（与坐标的节流无关，手势本身不受节流影响）。

### 说明

- 输入与跳转的计时与帧探针绑定，与日志抓取开关无关，始终采集。

English changelog

### Changes

- **A new "interaction and navigation response" section in the diagnostic bundle**, with three numbers that map directly onto smoothness, button-to-screen latency and gesture follow-through:
  - **input-to-frame latency**: how long it takes from the press to the screen actually moving (median / p90 / max). This is the hard number for responsiveness and follow-through.
  - **navigation first-frame cost**: one line each for opening/closing the player and switching pages, so you can see directly how long a tap took to produce a frame.
  - **long-frame attribution**: every frame over 100 ms is recorded individually with the page it happened on, so stalls are traceable to a moment and a screen.
- **Gesture summary**: each swipe now records its duration and distance plus the end point, which is what tells you whether a gesture keeps up with the finger.

### Notes

- Input and navigation timing is bound to the frame probe, so it is collected whether or not log capture is switched on.

# 0.2.73：夜间光晕再收窄 + mini 浮条胶形化 + 搜索标签数据化裁剪

中文更新日志

### 变更

- **夜间光晕继续收窄**：半径 13dp→9dp，光晕贴跟浮条边缘，清亮干净、不臂胅。日间模式保持不变。
- **mini 浮条胶形化**：浮条高度 96dp→104dp（圆形封面直径 87dp），圆角 20dp↑48dp，圆角弧度接近圆形封面的半径，整条浮条是一个更光滑的胶囊。
- **搜索页标签全量审查，无效的裁掉**：分类标签（作曲家 / 编曲家 / 作词家 / 制作人 / 流派 / 年份）是否能出结果，取决于曲库里真的有没有这类标签。现在只显示「曲库里真有数据」且「设置里没关掉」的分类；实车曲库里没有作曲家这类角色标签，就不再摆出来点了空的筛选条。当前分类不可用时，会自动回到「所有」，不留隐形筛选。「重复歌曲 / 无歌词 / TTML歌词」这三个内容过滤器与分类无关，保留。

### 说明

- 分类标签的显示是数据驱动的：曲库里确实有这类标签，标签就会出现；没有就不出现。

English changelog

### Changes

- **The night halo tightens further**: the radius goes from 13 dp to 9 dp, so the glow hugs the floating bar instead of blooming out of it - clean rather than bloated. The day look is unchanged.
- **The mini bar becomes a capsule**: the height goes from 96 dp to 104 dp (the circular cover is 87 dp across) and the corner radius from 20 dp to 48 dp, close to the radius of the circular cover, so the whole bar reads as one smooth capsule.
- **The search filters are audited and the dead ones are cut**: whether a category filter (composer / arranger / lyricist / producer / genre / year) returns anything depends on whether the library really carries those tags. Only categories that have data and are not switched off in the settings are shown now; a car library without composer tags no longer offers a filter that comes up empty. If the current filter stops being available it falls back to "All" on its own, so no invisible filter can strand the results. The three content filters (duplicates / no lyrics / TTML lyrics) are unrelated to categories and stay.
- The category chips are data driven: if the library really carries those tags, they show up.

# 0.2.72：玻璃光晕烘成位图 + 动效图层隔离 + 流光降到 20fps

中文更新日志

### 变更

- **光晕烘成位图，不再每帧重新模糊**：API 28 上的平台阴幕是软件模糊，浮条每帧重绘都要重新模糊一遍（十几 dp 半径、整条浮条那么大），一帧就能吃掉几十毫秒。现在只在尺寸变化时算一次模糊并烘成位图，每帧只剩一次贴图。
- **动效图层隔离**：流光与彩虹环各自独立成层。之前它们每帧变化都会拉着整条浮条（封面、按钮、标题、文字）一起重画，现在只重绘那个小环。
- **流光明暗过渡更锐**：亮部收敛成头部一小段，往外快速化开，不再浆成一整块钝色。
- **流光头部粗细与进度条一致**：流光的头部原来比环身粗，像戴了个套；现在头部与进度条同粗，往尾部再逐渐收细。
- **面板上下缘的硬线去掉**：顶棱高光与底缘暗边原来是整宽的实线，在大屏上就是两条硬边；现在改成渐变，高光化开、徕度也化开。
- **流光降到 20fps、段数 18→12**：流光本身很慢（一圈约 8 秒），20fps 完全足够；段数减少后精度不体感，但每帧的绘制与分配弑了三分之一。
- **边缘光晕透明度提高一档**：模糊烘成位图后能量被摊开，强度需要补回来；日间 42% / 夜间 40%。
- **夜间光晕收窄**：夜间光晕半径 22dp→13dp，白天的深色背景上太宽的光晕会显得臂胀，收窄后干净一些仍然是真模糊，不会出现硬边；日间模式不动。

### 说明

- 本轮依据车机实测（GC 64.5 次/分钟、堆峰值 85.5→63.4MB、最长帧 666→483ms已达标）继续收敛每帧开销，不动任何功能与动效设计。

English changelog

### Changes

- **The glass halo is baked into a bitmap instead of being re-blurred every frame**: on API 28 the platform shadow is a software blur, so the bar re-blurred itself every frame (tens of dp radius over the whole bar) and a single frame could cost tens of milliseconds. The blur is now computed once per size change and cached as a bitmap; each frame only draws that bitmap.
- **The animated layers are isolated**: the flow light and the rainbow ring each live in their own layer. Previously any change to them repainted the entire bar (cover, buttons, title, text); now only the small ring is redrawn.
- **The flow light falls off more sharply**: the bright part is concentrated in a short stretch near the head and dissolves quickly outward, instead of smearing into one blunt block of colour.
- **The flow light head matches the ring's thickness**: it used to be wider than the progress bar, which looked like a cap stuck on it. The head is now exactly as thick as the ring and tapers toward the tail.
- **The hard lines along the top and bottom of the panel are gone**: the top highlight and the bottom shade used to be full-width solid lines, which read as two hard edges on a large screen. Both are now short gradients, so the sheen dissolves and the edge is soft.
- **The flow light runs at 20 fps with 12 segments**: the light circles the ring in about 8 seconds, so 20 fps is plenty; fewer segments cost less per frame while looking just as smooth.
- **The halo is a bit stronger**: baking the blur into a bitmap spreads the energy out, so the alpha was raised to compensate (42% by day, 40% at night).
- **The night halo is tighter**: its radius goes from 22 dp to 13 dp - a wide halo on the dark night background reads as bloated. It is still a real blur (no hard edges), and the day look is untouched.

### Notes

- This round keeps converging the per-frame cost based on the car measurements (64.5 GCs per minute, peak heap 85.5 -> 63.4 MB, longest frame 666 -> 483 ms, now within target). No feature or animation design was changed.

# 0.2.71：边缘改真模糊玻璃光晕，日间透明度收一点

中文更新日志

### 变更

- **边缘不再有毛刺：以前的边缘是九层羽化 + 十四层光晕拼出来的，每层各带一条抗锯齿边，叠在一起就长出了毛刺，并且样本上只能“化开”而没有玻璃质感。现在改成一次真模糊（平台级软件遮罩，API 28 上可用）画出的玻璃光晕：一次成型，边缘干净、通透，不再有拓受。
- **日间播放键回到莫兰轹蓝**：日间的播放键与队列图标用回之前的莫兰轹蓝（#3C6AD8），夜间保留现在的莫兰轹绿（#8FA795），日夜各用一套。
- **日间透明度收一点**：日间面板从 86% 收到 92%，底下的列表不再透上来干扰；夜间保持 80% 的通透。光晕攴成一圈真模糊（夜间中性灰白，日间偏冷的玻璃色），白底上也读得出透通感。

### 说明

- 日间主题下的玻璃边由暗色投影负责，夜间由光晕负责；两者叠在一起才是玻璃质感。

English changelog

### Changes

- **No more jagged edges**: the edge used to be nine feather layers plus fourteen glow layers stacked together, and each layer carries its own antialiased boundary - stacked up they grew visible fuzz, and the result softened rather than reading as glass. The edge is now a single real blur (a platform-level software mask, available on API 28) that produces the glass halo in one pass: clean, translucent, no fuzz.
- **The daylight play key is back to Morandi blue**: the daylight play key and queue icon use the earlier Morandi blue (#3C6AD8) again, while night keeps the Morandi green (#8FA795) - one palette per theme.
- **Slightly less transparent in daylight**: the daylight panel goes from 86% to 92% so the list underneath no longer bleeds through and distracts; night keeps 80% and stays airy. The halo became a real blur (neutral grey-white at night, a cooler glass tone by day) so it still reads as translucent on a white page.

### Notes

- By day the glassy edge is carried by the dark shadow, at night by the light halo; it is the two together that make it read as glass.

# 0.2.70：高频进度不再拖垮整棵界面树 + 队列构造分块让出 + 分配速率可量化

中文更新日志

### 变更

- **播放进度不再拖着整棵界面树重组**：进度是高频流，以前在 AppScreen 顶层直接读数值，每 250ms 就把整个 AppScreen 作用域拖进一次重组——主界面、曲库列表、侧栏全部跟着重画，是持续 CPU 与 GC 压力的最大单一来源。现在顶层只建状态对象，数值由真正需要它的组件（底部 dock / mini 播放器）自己读，上层作用域不再被高频进度牵连。
- **队列构造分块让出线程**：整条曲库一千多首的 MediaItem 构造要 700ms 以上，后台线程不���出就会把一颗核占满，主线程首帧被挤成长帧（车机实测点歌时 1133ms 的超长帧）。现在每 64 首让出一次线程，后台构造不再抢主线程的 CPU。
- **诊断包可直接读出分配速率**：新增 ART 累计分配对象数（art.gc.objects-allocated），两次导出之间相减就是这段时间真正分配出去的对象总数，直接给出「对象/秒」。GC 记录只说回收了多少，这一项才说得清到底谁在分配。

### 说明

- 本轮依据车机实测（GC 71.5 次/分钟、估算分配 610MB/分钟、堆 75MB 只剩 7% 空闲、App CPU 165%~190%）定位并治理；剩余的稳态分配来源已可量化，下一轮按新指标继续收敛。

English changelog

### Changes

- **The playback position no longer drags the whole UI tree into recomposition**: the position is a high-frequency stream and used to be read as a plain value at the top of AppScreen, so every 250ms the entire AppScreen scope recomposed - home page, library list and rail all repainted. That was the single biggest source of sustained CPU and GC pressure. The top level now only creates a state object; the components that actually need the number (the bottom dock and the mini player) read it themselves, and the upper scopes stay untouched.
- **The queue is built in chunks that yield**: constructing the MediaItems for a thousand-plus song queue takes over 700ms, and a background thread that never yields occupies a whole core and squeezes the UI thread's first frame into a long frame (the 1133ms long frame measured when starting a song on the car). The build now yields every 64 songs.
- **The diagnostic bundle can now state the allocation rate**: it reports the ART cumulative allocated-object count, and the difference between two exports is exactly how many objects were allocated in between, printed as objects per second. GC records only say how much was reclaimed; this says who is allocating.

### Notes

- This round was driven by the car measurements (71.5 GCs per minute, ~610 MB/min allocated, 75MB heap with only 7% free, App CPU 165-190%). The remaining steady-state allocation is now measurable, and the next round can converge on it with data.

# 0.2.69：进度环真彩虹 + 流光变慢取环色 + 播放键去硬描边 + 浮条更通透

中文更新日志

### 变更

- **进度环改成真彩虹多色**：先按封面主色算出整圈彩虹，但跳过封面主色所在的那段色相（±42°），其余 276° 铺满整圈——于是色带是多色连续的，又永远不会落在封面自己的颜色上，怎么换歌都跳得出来。颜色按环上的绝对角度取，因此色带连续，不会被截成几截色阶。
- **流光更慢、颜色取自进度条**：亮光绕环一圈约 8 秒（原先约 2.4 秒），慢下来才看得出是「流」而不是闪；光头的颜色直接取自进度条在该角度上的颜色，光环带着环的色一起走，视觉上就是同一条彩虹在流动。
- **进度端点不再突兀**：原来端点比环身粗一截，小圆环上像粘了个疙瘩。现在端点与环身同粗，只比弧面色亮一点点，末端像「被光扫到」而不是「被加粗」。
- **播放键去掉硬描边**：球体外面那一圈实线白边像贴了张纸，改成外侧两圈极淡的柔光，按键与面板之间是化开的。
- **浮条更通透**：面板透明度再提（日间 86%、夜间 78%），磨砂颗粒 13%–15%，玻璃感更明显。
- **边缘多层羽化**：面板自己的颜色向外散开 9 层渐隐，每层都用同样的竖向渐变，边界温润地化进背景里，不再是一条硬边。
- **柔边但仍悬浮**：投影同时加强（贴身 32dp、下移 8dp，环境光晕也提高一档），边界化开的同时浮条的悬浮感还在。
- **诊断包增加目标核对**：导出日志新增「性能目标核对」一节，逐项给出 fps / jank / CPU / 堆 / 最长帧 与目标的结论，并按页面（主界面 / 播放页）拆开最差窗口。车机没有 ADB，诊断包是唯一证据，这一节就是用来回答「这轮优化到底有没有达到目标」。GC 一节新增频率（次/分钟）与估算分配速率（MB/分钟），分配风暴压没压住一眼可见。

### 说明

- 彩虹与流光都是纯色逐段插值，全程不新建画刷，逐帧只重画。

- **Multi-layer edge feathering**: the panel's own colour now bleeds outward in 9 fading layers, each using the same vertical gradient, so the boundary melts into the background instead of ending on a hard line.
- **Soft edge, still floating**: the shadow is strengthened at the same time (32 dp contact, 8 dp offset, a stronger ambient halo), so the bar keeps its sense of depth while its edge dissolves.
- **The diagnostic bundle now checks against the goals**: a new "performance goal check" section gives a per-item verdict for fps / jank / CPU / heap / longest frame and breaks the worst window down by page (home vs player). On a head unit the exported bundle is the only evidence, and this section is what answers "did this round actually hit the target". The GC section adds the GC rate (per minute) and an estimated allocation rate (MB per minute).
English changelog

### Changes

- **The progress ring is a real multi-colour rainbow**: the whole spectrum is computed from the cover's dominant hue, but the band around that hue (±42°) is skipped and the remaining 276° fills the circle. The result is genuinely multi-coloured and continuous, yet it never lands on the cover's own colour, so the ring stands out whatever is playing. Colours are sampled by absolute angle on the ring, which keeps the band continuous instead of clipping it into blocks.
- **The flow light is slower and takes its colours from the ring**: one lap now takes about 8 seconds (was ~2.4), slow enough to read as flow rather than flicker, and the head takes the colour the ring itself has at that angle - the light carries the ring's colours with it.
- **The progress tip no longer sticks out**: it used to be thicker than the ring, which on a small ring looked like a lump. It now matches the ring width and is only slightly brighter than the arc.
- **The play key lost its hard outline**: the solid white ring around the sphere looked pasted on; it is now two very faint glow rings.
- **The bar is more translucent**: panel opacity raised (86% by day, 78% at night) with 13-15% grain for a clearer glass feel.

### Notes

- Both the rainbow and the flow light interpolate plain colours, so no brush is allocated and every frame is a redraw only.

# 0.2.68：进度环改流光溢彩 + 莫兰迪绿播放键 + 夜间质朴灰 + 裁掉系统通知

中文更新日志

### 变更

- **进度环改成柔美的「流光溢彩」**：不再做彩虹进度条。已播弧整条一个颜色，均匀连贯；配色由封面主色推算——取它的近互补色相（+165°）再把饱和度与亮度顶到最高，封面是蓝是绿是黑、是亮是暗，进度环都跳得出来。
- **流光是连续渐细的一条光**：用 18 段连续弧插值出粗细与明暗的过渡——头部最亮最粗，越往尾部越细越淡，色调也随之平滑过渡。没有白头、没有硬边、没有色阶断层，看上去是一条柔美的流光而不是几截拼起来的色块。头部不再额外加光斑（深色封面上会糊成脏色），也不新建任何画刷。
- **播放键改莫兰迪绿**：低饱和的灰绿，夜里用更柔更暗的一档（#8FA795），不刺眼；日间更深一点（#6F8F78），白天也抓得住眼。队列图标随之换成同族的绿。
- **夜间浮条改质朴灰**：面板换成中性灰（上 0x3E3E40 / 下 0x2B2B2D），次级键图标、边缘柔光都是中性灰白，整条浮条是沉下来的哑光质感，不再是蓝调。
- **磨砂透明质感加强**：面板更透（日间 92%、夜间 88%），磨砂颗粒从 8.5%–9.5% 提到 11%–13%，颗粒更明显，浮条像一块磨过的玻璃。
- **裁掉系统通知**：车机没有系统通知栏，通知一律无效。已移除通知权限（POST_NOTIFICATIONS / POST_PROMOTED_NOTIFICATIONS）的声明与运行时申请、相关设置键（notification_permission_prompt_handled，连同导出白名单一并清理）以及手机向的提示文案（原文提到 vivo / iQOO 与桌面歌词）。

### 说明

- **播放用的媒体前台通知保留**：Android 规定前台服务必须挂一条通知，删掉会导致后台播放被系统直接杀掉。它不出现在车机的下拉栏里，不影响使用。
- 曲库页的下拉刷新没有裁剪（它仍是有效的刷新入口）；如果也要一并去掉，说一声。

English changelog

### Changes

- **The progress ring is now a soft, flowing light**: no more rainbow. The played arc is one uniform colour, and the colour itself is derived from the cover - a near-complementary hue (165 degrees away) pushed to high saturation and brightness, so the ring jumps out of any cover.
- **The flow light is continuous and tapers**: 18 interpolated arc segments produce a smooth falloff in thickness and brightness - brightest and widest at the head, thinning and fading toward the tail, with the hue easing along with it. No white head, no hard edges, no banding: one graceful streak instead of a few glued-together blocks. The head carries no extra glow blob (it smudges on dark covers), and no brush is allocated.
- **The play key is Morandi green**: a low-saturation grey-green, softer and darker at night (#8FA795) so it never glares, a little deeper by day (#6F8F78) so it still reads in daylight. The queue icon moved to the same green family.
- **The night bar is plain grey**: neutral grey panel (0x3E3E40 top / 0x2B2B3D bottom) with neutral grey-white secondary icons and edge glow - a matte, quiet slab instead of a blue one.
- **Frost strengthened**: the panel is more transparent (92% by day, 88% at night) and the grain went from 8.5-9.5% to 11-13%, so the bar reads as frosted glass.
- **System notifications removed**: a head unit has no notification shade, so notifications are pointless here. The POST_NOTIFICATIONS / POST_PROMOTED_NOTIFICATIONS declarations and the runtime request are gone, along with the related setting key (including its export whitelist entry) and the phone-oriented hint text.

### Notes

- **The media foreground-service notification stays**: Android requires a foreground service to carry a notification, and removing it makes the system kill background playback. It never appears in a car notification shade.
- The library pull-to-refresh was left alone (it still works as a refresh entry point); say the word if that should go too.

# 0.2.67：在线歌词简体优先（繁简判定 + 取词择优）

中文更新日志

### 变更

- **在线取词改为简体优先**：各大歌词站同一首歌常常同时挂着简繁两个版本，自动取词不再「拿到第一条就用」。现在取到歌词后先判断繁简：繁体的不直接采用，先留作兜底，继续往后取下一个候选，直到拿到简体为止；最多往后探测 4 个，避免拖慢歌词出现的速度。
- **候选排序也按繁简分出先后**：同一首歌的简繁两个版本分数接近时（LDDC 并列带内），简体标题的那条排在前面——简体标题配的歌词通常也是简体。本地文件本身就是繁体歌名时不做任何干预。
- **LRCLIB 兜底同样参与繁简竞争**：若三大源只拿到繁体、LRCLIB 拿到简体，则采用 LRCLIB 的那一份。
- **新增繁简判定**：用应用内置的繁→简对照表（3972 字 + 216 词组）判断歌词正文，繁体字至少 2 个且占汉字 2% 以上才判为繁体；只看正文，不看翻译与罗马音行。

### 说明

- 不做「把繁体歌词转成简体」的兜底：逐字歌词的时间轴按字符对齐，繁简转换会改变字数、破坏卡拉 OK 对齐，因此只挑版本、不改内容。
- 歌词缓存是内存缓存（重启即清），升级后第一次取词即按新规则择优。

English changelog

### Changes

- **Online lyrics now prefer simplified Chinese**: the lyric sites usually host both a simplified and a traditional version of the same song, and the fetcher no longer takes whatever comes first. Every fetched lyric is now checked for script - a traditional one is kept only as a fallback while the fetcher moves on to the next candidate, until a simplified one turns up. At most 4 extra candidates are probed, so the lyrics still show up promptly.
- **Candidates are ordered by script too**: when the simplified and traditional versions of a song score closely (inside the LDDC tie band), the simplified-titled candidate comes first - a simplified title usually comes with simplified lyrics. Nothing is reordered when the local file itself carries a traditional title.
- **LRCLIB takes part in the same contest**: if the three main sources only offer traditional lyrics while LRCLIB has a simplified one, LRCLIB's version is used.
- **New script detection**: it uses the app's built-in traditional-to-simplified table (3972 characters plus 216 phrases). A lyric counts as traditional when it has at least 2 traditional characters and they make up 2% or more of the Chinese characters. Only the body is inspected - translation and romanisation lines are ignored.

### Notes

- Traditional lyrics are not converted into simplified ones as a last resort: word-level lyrics are timed per character, so a conversion would change the character count and break the karaoke alignment. The app picks a version instead of rewriting one.
- The lyric cache lives in memory and is cleared on restart, so the first fetch after the upgrade already follows the new rule.

# 0.2.66：进度环动态配色 + 播放页行距收紧 + 单次滑动不再回桌面 + 逐帧分配治理

中文更新日志

### 变更

- **进度环不再和封面撞色**：以前进度环是以封面主色为中心展开的彩虹，蓝封面配蓝环等于看不见。现在先分析封面主色的色相与明度，把彩虹整体旋转到与封面相差约 165°（近互补）的位置：蓝封面配橙紫、绿封面配品红、暖色封面配青蓝；饱和度与亮度也随封面明暗自动调整，深封面配亮环、浅封面配稍沉的饱和环，环永远是画面里最跳的那个元素。
- **播放页行距收紧，方形封面更大**：封面下方的固定占位让出约 18dp 给方形封面（封面区按权重自适应，会自动长大）；进度条、频谱与控制区的固定高度一个没动，各种样式的进度条不会被压住或截断。
- **单次右滑不再回桌面**：车机上从右边缘滑一次会被系统带回桌面，与「连续滑两次完全退出」的约定打架。现在根节点用最低优先级的返回拦截兜住系统返回：主界面收到返回只提示「连续滑动两次将退出软件」，不再退出；内层页面自己的返回处理优先级更高，完全不受影响；真正退出仍然只认右边缘连续滑两次。
- **逐帧分配治理**：车机日志显示播放页每秒制造约 30 万个短命对象、18 秒触发 16 次 GC。已修掉最明确的几个源头：
  - 歌名/歌手跑马灯：滚动位移原本每帧都要重新排版两遍文字（Paragraph / TextLayoutResult 全新分配），现在只挪绘制变换（graphicsLayer），测量结果保持不变，文字不再逐帧重排；
  - 跑马灯的 AnnotatedString 之前每次重组都新建，计时被反复重置，现在固定住实例；
  - 心形图标每帧新建 Path，现在复用同一个对象；
  - 中心频谱与 mini 唱片旋转改为 30fps 推进（频谱数据源本身就是 20ms 一帧，逐 vsync 只是白烧 CPU），频谱预期帧率的诊断同步改成 30，避免误报「可视化拖后腿」。

### 说明

- 本轮按「只做已知优化」执行，没有加新的分配归因埋点；剩余的分配来源留给下一版按数据继续收敛。
- 歌词查找本来就在 IO 线程（日志里的 87~108ms 是 IO 墙钟耗时），主线程的歌词后处理搬到后台留到下一版。

English changelog

### Changes

- **The progress ring no longer collides with the cover art**: the ring used to be a rainbow built around the cover's dominant hue, so a blue cover meant an invisible blue ring. The ring now reads the cover's hue and brightness first and rotates the whole rainbow roughly 165 degrees away (near-complementary): blue covers get warm orange-violet, green covers get magenta, warm covers get cyan. Saturation and brightness follow the cover too - bright rings on dark covers, deeper saturated rings on light ones - so the ring is always the most eye-catching element on screen.
- **Tighter row spacing, a bigger square cover**: about 18 dp of fixed padding below the cover is handed back to the artwork (the cover box is weight-based, so it grows on its own). The fixed heights of the progress bar, the spectrum and the transport controls are untouched, so no progress style gets squashed or clipped.
- **A single swipe no longer returns to the desktop**: on a head unit one swipe from the right edge was taken by the system back to the launcher, which fought with the "swipe twice to exit" rule. A lowest-priority back handler at the app root now absorbs the system back: on the main screen it only shows "swipe twice to exit" and stays put, inner pages keep their own higher-priority back handling, and a real exit still requires two consecutive right-edge swipes.
- **Per-frame allocation cleanup**: the car log showed the player page creating roughly 300,000 short-lived objects per second and running 16 GCs in 18 seconds. The clearest sources are fixed:
  - the title/artist marquee used to re-layout both texts every frame (fresh Paragraph / TextLayoutResult objects); it now only moves a draw transform (graphicsLayer) and keeps the measurement, so the text is never re-shaped per frame;
  - the marquee's AnnotatedString was rebuilt on every recomposition, resetting its timer; it is now remembered;
  - the heart icon built a new Path every frame; it now reuses one;
  - the centered spectrum and the mini record rotation advance at 30 fps instead of every vsync (the spectrum data itself arrives every 20 ms, so the extra frames only burned CPU), and the expected-frame diagnostic was moved to 30 as well so it stops reporting a false lag.

### Notes

- This round follows "known optimizations only": no new allocation-attribution instrumentation was added, and the remaining allocation sources are left for the next round once there is data to act on.
- The lyric lookup was already on the IO thread (the 87-108 ms in the log is IO wall time); moving the remaining main-thread lyric post-processing to a background dispatcher is deferred to the next release.

# 0.2.65： mini 播放器拟物质感升级（柔化光晕 + 通透磨砂 + 日夜按钮配色 + 流动彩虹环）

中文更新日志

### 变更

- **外层过渡柔化成分层光晕**：原来边缘是一圈硬边加一条投影。现在外侧叠 12 层、内侧叠 6 层递减的半透明描边，宽度向外递增、透明度按平方衰减，边缘因此是慢慢化开的一团光晕，而不是「切出来」的线。
- **阴影终于露在面板之外**：顺带修掉一个隐藏问题——Modifier.clip 原本排在 dropShadow 之前，阴影与光晕其实全被面板形状裁掉了，等于没画。投影整体下移 6dp，浮条从「贴在页面上」变成「压在页面上方」。
- **磨砂更通透**：面板留 5% 透明度，底下的页面隐约透上来；再叠一层高对比度的细噪声颗粒（日间 8.5%、夜间 9.5%），实色面板不再是死色，玻璃的错觉才立得住。
- **按钮按日夜分别配色**：日间用更深更饱和的品牌蓝（#3C6AD8）、近黑冷灰的次级键图标（#1E2333）、纯白播放图标与更深的玫红收藏色，白天一眼认得出又不突兀；夜间换成柔蓝（#7FA4EC）、冷灰图标（#CFD6E4）、柔白图标与柔和玫红，夜里看得清但不刺眼。
- **进度环是流动的彩虹**：环形进度由 9 段色相组成，中段最实、两端渐隐；头部再叠 5 段缓慢明灭并轮换色相的彩虹色带，一个来回约 2.4 秒，随播放进度慢慢推进，走满一圈正好是一个完整的彩虹环。

### 说明

- Android 9 没有 RenderEffect，真正的模糊做不出来，因此光晕用十几层描边叠出一条衰减曲线；绘制全部走纯色，不逐帧新建画刷。
- 彩虹微光单独一层绘制，约 30fps 更新一次相位，不塞进进度环的缓存层，避免彩虹渐变画刷每帧重建。
- 上述增强只作用于车机 mini 浮条，手机底栏等其它调用点观感不变。

English changelog

### Changes

- **The outer edge fades into a layered halo**: the bar used to end in a hard line plus a shadow. It now stacks 12 layers outside and 6 inside, each wider and fainter than the last, so the edge dissolves into a soft glow instead of being cut out.
- **The shadow is finally visible**: a hidden bug is fixed along the way - Modifier.clip used to come before dropShadow, so every shadow and glow was clipped away and never drawn at all. The contact shadow is now offset 6dp down, so the bar presses on top of the page instead of sitting on it.
- **Frosted and more translucent**: the panel keeps 5% transparency so the page underneath faintly shows through, and a high-contrast fine grain is laid on top (8.5% by day, 9.5% at night) so a solid panel no longer looks dead and the glass illusion holds up.
- **Buttons get their own day/night palette**: by day a deeper, more saturated brand blue (#3C6AD8), near-black cool grey secondary icons (#1E2333), a pure white play glyph and a deeper rose favourite; at night a soft blue (#7FA4EC), cool grey icons (#CFD6E4), a soft white glyph and a muted rose - legible after dark without glaring.
- **The progress ring is a flowing rainbow**: it is built from 9 hues that are strongest in the middle and fade at both ends, and the head carries 5 slowly shimmering bands whose hues rotate - one cycle takes about 2.4 seconds, and the head advances with playback until the ring is complete.

### Notes

- Android 9 has no RenderEffect, so real blur is not available and the halo is faked with a dozen stacked strokes that approximate a falloff curve. Everything is drawn with solid colours, so no brush is allocated per frame.
- The rainbow shimmer lives on its own layer and updates its phase about 30 times per second, outside the ring's cache, so the gradient brushes are never rebuilt every frame.
- All of this applies to the car mini bar only; the phone bottom bar and other call sites keep their current look.

# 0.2.64：右边缘连续滑两次完全退出应用

中文更新日志

### 变更

- **新增右边缘双滑退出**：在任意界面从屏幕最右侧向内连续滑动两次，即可完全退出应用。
  车机系统不像手机会回收后台进程，退到后台后解码器、频谱采集与日志采集仍在占资源，
  所以这次是真正"停服务 + 结束 Activity + 结束进程"，而不是退到后台。
- **手势为最高优先级**：在事件初始阶段（PointerEventPass.Initial）接管，先于页面内的滚动与翻页拿到手势；
  一旦越过滑动阈值就吃掉后续移动事件，页面不会再跟着滚。
- **首次滑动给出提示**：第一次有效滑动后浮出「连续滑动两次将退出软件」，避免用户不知道还能再滑一次。
- **触发区只占最右侧一条窄边**（默认 56dp），不与右侧内容面板的按钮抢触摸；边缘轻点照常生效。
- 两次滑动的间隔上限 700ms（第一次滑完到第二次起手）：车机上一次滑动本身要 200~400ms，
  双击类手势窗口是 300~400ms，滑动更慢故放宽；既能自然连滑两次，又不会把两次无关操作误判成退出。

### 说明

- 一次有效滑动 = 从右边缘起手、向左位移超过 120dp，或甩动速度超过 600dp/s。
- 退出时会先停播放服务再结束进程，媒体会话随之释放。

English changelog

### Changes

- **New double-swipe-to-exit from the right edge**: from any screen, two consecutive inward swipes from the far right fully exit the app. Car head units do not reap background processes the way phones do, so the decoder, the spectrum tap and the logcat child keep holding resources; this really stops the playback service, finishes the activity and ends the process instead of just going to the background.
- **Highest priority gesture**: the events are taken in the initial pass (PointerEventPass.Initial), ahead of in-page scrolling and paging; once the swipe passes the slop the moves are consumed so the page stops scrolling underneath.
- **The first swipe explains itself**: a "swipe twice in a row to exit" hint appears after the first valid swipe.
- The trigger zone is only a narrow strip at the far right (56 dp by default) so it does not fight the buttons of the right-hand panel, and a plain tap in that strip still works.
- The two swipes must start within 700 ms of each other (first swipe end to second swipe start): a swipe takes 200-400 ms on a head unit and double-tap windows are 300-400 ms, so it is relaxed for swipes - natural double swipes trigger it while two unrelated gestures do not.

### Notes

- A valid swipe starts at the right edge and moves left more than 120 dp, or flicks faster than 600 dp/s.
- The playback service is stopped before the process ends, so the media session is released as well.

# 0.2.63：导出/恢复重新适配 + 日志抓取状态与权限修复

中文更新日志

### 变更

- **导出应用数据默认落到公共 Download**：不再强制走系统另存为。Android 9（车机）直接写公共目录，
  Android 10 及以上走 MediaStore；导出前自动检查写权限，没有就弹窗引导授权（可去系统权限页），
  公共目录确实写不进去时才回落到系统另存为，保证数据不会导不出去。
- **补齐导出覆盖面**：车机显示设置（设备档位 / 四边边距 / 强制全屏 / 系统栏覆盖）此前完全不在备份里，
  而且四条边距是 Float，旧导出只处理布尔/整数/字符串，连导出都丢——现在可导出也可恢复。
- **播放状态纳入备份**：播放状态与队列来源、分类续播（上次听到哪）、升级标记、车机熄屏门闩
  这些存放在 SharedPreferences 的用户状态并入同一套导出/恢复，恢复后不必重新找歌接着听。
- **日志抓取的开关与实际状态不再脱节**：关闭时先停采集器再落盘；任何路径改开关都会同步采集器；
  抓取关闭后日志列表冻结在关闭那一刻，不再出现「开关已关、日志还在动」。
- **日志抓取开启前先检查写权限**：缺权限先弹窗引导授权，保证抓完能顺利导出到公共 Download。
- **抓取起不来时如实提示**：本机 logcat 不可用时显示「抓取启动失败」，不再一直显示「正在启动…」。

### 说明

- 两种留存可视化样式各自的参数（高度/彩虹/透明度/模糊）此前只导出不恢复，换机后用户的可视化定制值会丢，现在可恢复；被裁掉样式在旧设备上留下的死键不再带进备份包
- 曲库快照、排序键、搜索快照、元数据缓存、歌词缓存这些**派生缓存仍然不备份**：它们能由曲库重新派生，
  备份只会让包变大并带回过期数据。播放队列快照与最近播放信息随播放状态一起备份。
- 公共 Download 的写入在 Android 10+ 走 MediaStore 作用域存储，不再需要任何存储权限；
  Android 9 需要 WRITE_EXTERNAL_STORAGE 运行时权限，弹窗引导一次即可。

English changelog

### Changes

- **Exporting app data now lands in the public Download folder by default** instead of forcing the system "save as" dialog. Android 9 (the head unit) writes the public directory directly, Android 10+ goes through MediaStore; the write permission is checked before exporting and a dialog guides the user to grant it, falling back to the system picker only if the public directory really cannot be written.
- **Backup coverage completed**: the car display settings (device profile, margins, forced fullscreen, system bar overrides) were not part of the backup at all, and the four Float margins were dropped by the exporter itself - they now export and restore.
- **Playback state is now backed up**: playback state and queue source, per-category resume position, upgrade marker and the car screen-off latch move into the same export/restore path, so a restore no longer loses "where you left off".
- **The log-capture switch and the collector can no longer drift**: turning it off stops the collector first and persists afterwards, every path that flips the switch syncs the collector, and with capture off the log list freezes at that moment instead of still scrolling.
- **Turning log capture on checks the write permission first**, so the captured log can always be exported to the public Download afterwards.
- **A collector that cannot start now says so**: on ROMs without a usable logcat the page reports "capture failed to start" instead of showing "starting..." forever.

### Notes

- Derived caches (library snapshot, sort keys, search snapshot, metadata cache, lyrics cache) are still not backed up: they are rebuilt from the library, so backing them up only makes the archive bigger and carries stale data. The playback queue snapshot and recent-playback info now travel with the playback state.
- On Android 10+ the public Download write goes through MediaStore and needs no storage permission; Android 9 needs the WRITE_EXTERNAL_STORAGE runtime permission, which the new dialog requests once.

# 0.2.62：当前播放列表去掉行尾排序手柄，删除键挪到行尾

中文更新日志

### 变更

- **当前播放列表（队列面板）行尾的排序手柄裁掉**：每一行右侧不再显示排序/拖拽手柄。
- **删除键挪到行尾**：原来每行行首的删除键移到行尾原手柄的位置，行首留给封面与标题，
  滑动列表时不容易误触删除。
- 随排序手柄一起移除的拖拽手势代码一并清理，不留死代码。

### 说明

- 队列顺序仍可通过顶部的随机播放按钮打乱；本次只去掉逐行拖拽排序的入口。
- 逐行拖拽排序的单测改为断言新契约：行内不存在排序手柄、删除键位于行尾。

English changelog

### Changes

- **The per-row sort handle is gone from the current playing list**: the right side of each row no longer shows the sort/drag handle.
- **The remove button moved to the row end**: the delete button that used to sit at the start of each row now sits where the handle was, leaving the start of the row for the artwork and the title so a swipe does not hit delete by accident.
- The drag gesture code that only existed for that handle is removed as well, so nothing dead is left behind.

### Notes

- The queue order can still be shuffled with the randomize button in the header; only the per-row drag-to-reorder entry point is gone.
- The per-row reorder test now asserts the new contract: no sort handle inside a row and the remove button at the row end.

# 0.2.61：让导出的诊断包在没有 ADB 的车机上直接说明 GC 与长帧

中文更新日志

### 变更

- **导出的诊断包新增「GC / 卡顿」一节**：车机上没有 ADB，导出的日志包是唯一能拿到 GC 证据的渠道。现在这一节会直接数出应用进程最近的 GC 次数、累计耗时、最长单次耗时，以及单次≥100ms 的回收次数，并附上最后 20 条 GC 记录——不用 adb 就能判断 GC 风暴还在不在。
- **两处修复各加计时埋点**：队列媒体项在后台构造完成时记录「mediaItems built off main thread in Nms for size=M」；解码器切换时记录服务拆除实际等待毫秒数「service teardown waited Nms」。这两条直接出现在应用日志里，车机复测一眼就能对比。

### 说明

- 车机复测流程：设置 → 日志页打开实时采集 → 复现操作（点歌、切歌、切解码器）→ 导出日志发回；GC 一节与 UiPerf 的 fps/jank/longest/visFps/heap/cpu 就是判断依据。
- 日志缓冲是环形缓冲：若 GC 发生在很久以前，可能已被滚动掉，这时该节会明确写「没有 GC 记录」而不是假装正常。

English changelog

### Changes

- **The exported diagnostic bundle now has a GC / stutter section**: there is no ADB on the head unit, so the exported log file is the only way to get GC evidence. The new section counts the app process's recent GC runs, their total and longest duration, and how many took 100 ms or more, and appends the last 20 GC lines - enough to tell whether the GC storm is gone without adb.
- **Both fixes now log their own timing**: the queue media-item build reports "mediaItems built off main thread in Nms for size=M", and a decoder switch reports the real service teardown wait "service teardown waited Nms". Both land in the app log, so a head-unit re-test can compare them at a glance.

### Notes

- Head-unit test flow: open Settings -> Log page and start the live capture, reproduce the actions (start a track, skip, switch decoder), then export the log and send it back; the GC section together with UiPerf's fps/jank/longest/visFps/heap/cpu is the evidence.
- The log buffer is a ring buffer: GC lines from a long time ago may already have scrolled out, in which case the section says so explicitly instead of pretending everything is fine.

# 0.2.60：切换解码器不再空等，拆服务前先把播放器停干净

中文更新日志

### 变更

- **解码器切换不再固定空等 650ms**：以前切换解码器要重建播放服务，代码固定等 650ms 再连回去，服务其实早就能销毁。现在等服务真的发出销毁回调就继续（外层留 800ms 超时兜底），切换更快也更准。
- **消除切歌时的 EBADF 噪声**：车机日志里切歌时系统解码器抛 read failed: EBADF（被当成文件结束，表现为曲目提前结束或反复缓冲）。原因是服务被销毁时正在读的 extractor 被硬生生打断。现在拆服务前先把播放器停到 IDLE，等读取干净收尾再拆。

### 说明

- 这两条都作用在解码器切换这条低频但体感很强的路径上；点歌卡顿的主因（整队媒体项在主线程构造）已在 0.2.59 修掉。
- 车机实测收益需装包复测：重点看切解码器时的等待时间与切歌是否还出现 EBADF。

English changelog

### Changes

- **Switching the decoder no longer waits blindly**: changing the decoder rebuilds the playback service and the code used to sleep a fixed 650 ms before reconnecting, even though the service was gone much earlier. The rebuild now continues as soon as the service reports it is destroyed (with an 800 ms timeout as a fallback).
- **The EBADF noise on track changes is gone**: the head-unit log shows the system decoder throwing read failed: EBADF on track changes (treated as end of input, which ends the track early or stalls into buffering) because the extractor was cut off mid-read while the service was destroyed. The player is now stopped to IDLE before the service is torn down, so the read can finish cleanly.

### Notes

- Both changes target the low-frequency but very visible decoder-switch path; the main cause of the tap-to-play freeze (building the whole queue's media items on the main thread) was fixed in 0.2.59.
- The head-unit benefit needs a re-test with the new package: watch the decoder-switch wait and whether EBADF still shows up on track changes.

# 0.2.59：整条曲库的媒体项构造移出主线程

中文更新日志

### 变更

- **点歌时的秒级冻结修掉**：整条曲库（车机实测 1169 首）的 MediaItem 构造（含每首的 JSON 序列化）原先在主线程完成，要 1-2 秒，车机日志里点一次歌就出现 2183ms 的长帧，界面直接冻住。现在构造在后台线程完成，主线程只负责把结果装载给控制器；用代次号保证飞行中的旧队列不会覆盖用户刚选的新队列。
- **队列增删改与装载的先后**：装载还在后台构造时，追加/插播改为整队重装（代次号会作废飞行中的那次），避免增量命令被随后的整队装载覆盖。

### 说明

- 播放起播的时序保持不变：应用侧队列状态与乐观曲目照旧同步更新，只是控制器的装载晚到几十到几百毫秒。
- 车机实测收益需装包复测：重点看 UiPerf 的 longest 与 App CPU。

English changelog

### Changes

- **The multi-second freeze when starting a track is fixed**: building the MediaItems for a whole library (1169 songs on the head unit), including the per-song JSON serialization, used to happen on the main thread and took 1-2 s - the captured log shows a 2183 ms frame right after tapping a song. The items are now built on a background thread and the main thread only hands them to the controller; a generation counter makes sure an in-flight old queue cannot overwrite the queue the user just picked.
- **Ordering between queue edits and the pending load**: while a load is still being prepared, append/insert now re-apply the whole queue (invalidating the in-flight one) instead of issuing an incremental command that the later full load would overwrite.

### Notes

- Playback start ordering is unchanged: the app-side queue state and the optimistic song are still updated synchronously; only the controller hand-off arrives a little later.
- The head-unit benefit needs a re-test with the new package: watch the longest frame and the app CPU in UiPerf.

# 0.2.58

按车机实测日志（0.2.57，13:36 导出，1169 首曲库）诊断并修掉卡顿主因，同时把播放页歌词按钮的可用性改成「本地或在线任一开启即可用」。

中文更新日志

### 变更

- **修掉 GC 风暴：播放页队列面板的快照键改为零分配**。以前每次重组都要给整条队列（车机实测 1169 首）算一遍快照键，而每首的身份键都是现拼的字符串、Long 还要装箱：一次重组约 1.2 万个短命对象，几十次重组就是每秒几十万个。实测后果是 GC 每 0.9 秒一次、每次回收 4–17MB、耗时 250–580ms，帧率掉到 12–33、最长帧 833ms、应用 CPU 占满 130–212%（两核）。现在快照键只做哈希不建字符串，同一次重组也只算一次（原先队列页算两遍）。
- **播放页歌词按钮：本地歌词搜索或在线歌词搜索任一开启即可用**。以前只看「本地歌词搜索」，关掉它就把歌词按钮置灰，连「在线获取歌词」开着也一样用不了；现在两者任一开启歌词按钮就可用，两者都关闭才置灰、右侧固定队列面板。

### 车机日志诊断结论

- **GC 风暴（已修）**：23 秒内 26 次 GC，每次 250–580ms，活对象常驻 60–80MB，每次并发复制 GC 都要拷贝一遍 → 帧率 12–33、最长帧 833ms。根因是队列面板每次重组重建上千个身份字符串。
- **解码器切换会重建整个播放服务**：日志里两次「Recreate playback service for decoder change」，1169 个 MediaItem 在主线程构造并通过 Binder 下发，是剩余的长帧（2183ms）来源；需要把队列构造移出主线程，属于下一步施工。
- **系统解码器读文件报 EBADF**：切歌时 MediaExtractor 抛「read failed: EBADF」并被当成文件结束，会让曲目提前结束或进入缓冲状态；需要单独排查文件句柄生命周期。
- **扫描后刷新卡顿**：一次 media_library 扫描 1169 首后整库重绘；GC 风暴修掉后应明显改善，仍需车机复测。
- **ANR**：设备上有 3 份 12-23 的 ANR 记录（12:14 / 17:45 / 23:04），需要 adb 才能读内容。

### 回归验证

- 编译通过；全量单元测试零失败（app 1034 项，4 项跳过），新增歌词可用性与队列快照键用例。
- 车机模拟器（car1080p，1920x1080，Android 9.0）验收：见提交说明。

English changelog

### Changes

- **GC storm fixed: the player queue panel's snapshot key is now allocation-free**. It used to hash the whole queue (1169 songs on the head unit) on every recomposition, and each song's identity was a freshly built string with boxed Longs - about 12k short-lived objects per recomposition, hundreds of thousands per second. The captured log shows the damage: a GC every 0.9 s reclaiming 4-17 MB and taking 250-580 ms, fps down to 12-33, longest frame 833 ms and the app burning 130-212% CPU (two cores). The snapshot key now hashes without building strings, and a single recomposition computes it once instead of twice.
- **The player page lyrics button is usable when either lyric switch is on**. It used to look at "Local lyric search" only, so turning that off greyed the button even with "Fetch lyrics online" enabled; now either switch enables the lyrics button, and only both being off greys it and pins the right pane to the queue.

### Head-unit log findings

- **GC storm (fixed)**: 26 GCs in 23 s, 250-580 ms each, 60-80 MB live objects copied every cycle - fps 12-33, longest frame 833 ms. Root cause: the queue panel rebuilt a thousand identity strings per recomposition.
- **Switching the decoder recreates the whole playback service**: two "Recreate playback service for decoder change" events in the log; building 1169 MediaItems on the main thread and shipping them over Binder is the remaining source of long frames (2183 ms) and needs the queue construction moved off the main thread.
- **The system decoder reports EBADF while reading files**: on track changes MediaExtractor throws "read failed: EBADF" and treats it as end of input, which can end a track early or stall into buffering; the file descriptor lifetime needs a separate look.
- **Refresh after a scan**: a media_library scan of 1169 songs repaints the whole library; with the GC storm gone this should be much smoother but still needs a head-unit re-check.
- **ANRs**: three ANR traces from 12-23 (12:14 / 17:45 / 23:04) exist on the device and need adb to read.

### Verification

- Build passes; the full unit test suite is green (app 1034 tests, 4 skipped), including new cases for the lyrics availability rule and the queue snapshot key.
- Emulator (car1080p, 1920x1080, Android 9.0): see the release notes.

# 0.2.57

可视化只保留两种样式：流光曲线与镜像频谱。原来的律动粒子、共鸣琴弦、经典柱状、律动水波、封面覆盖全部下线（渲染代码、设置项、字符串与旧设备残留数据一并清除），并把留下的两种样式在响应性与帧率上做了一轮改造。

中文更新日志

### 变更

- **可视化样式裁剪到两种**：设置 → 可视化样式只剩「流光曲线」「镜像频谱」。被裁的五种样式连同渲染实现、观感预设、参数记录与字符串一并删除；旧设备上选过这些样式的，升级后自动落到流光曲线，切换样式时会把它们留在设置里的参数记录一并清掉。
- **镜像频谱帧率 15 → 约 50**：以前画面由 50ms 的采集节拍驱动，只有 15fps，在 1080p 车机大屏上比界面慢半拍。现在取帧节拍与频谱发布节奏对齐（约 50 帧/秒），画面与界面同步；同时补上「快起慢落」平滑，柱子不再逐帧跳动。
- **流光曲线更跟手**：上升曲线从约 110ms 提到约 58ms 到达 63%，回落保持柔；切歌时立刻清零重画，不再拖着上一首的形状退场。
- **切歌响应**：当前曲目 id 传进可视化，检测到切歌后下一帧（≤16ms）就是新歌的画面；FFT 窗长从 1024 点降到 512 点，端到端延迟再省约 10ms。
- **每帧分配清零**：镜像频谱的柱体渐变与柔化描边对象改为常驻复用，不再每帧新建。
- **帧循环收敛**：每种样式只剩一个帧计数写入源，重绘不再被两条循环各触发一次。

### 说明

- 频谱发布节奏与 FFT 窗长解耦：窗长变短后发布仍保持约 50 帧/秒，保证消费端不漏帧——漏掉的帧不会归还字节池，1KB 数组就会退化成每帧新建。
- 柔化描边在模糊开启时逐层加宽，层数 = min(6, 1+模糊dp/7)；关模糊时不再画描边层，绘制量保持最低。
- 被裁样式的「每个样式各记一套参数」机制保留：流光曲线与镜像频谱仍各自记住高度、彩虹、透明度与模糊的手动值。

### 回归验证

- 编译通过；全量单元测试零失败（新增流光曲线上升速度、镜像频谱帧率无关平滑、发布节奏闸门、样式迁移用例）。
- 车机模拟器（car1080p，1920x1080，Android 9.0）验收：见提交说明。

English changelog

### Changes

- **Visualizer trimmed to two styles**: Settings → Visualizer style now only offers "Flow curve" and "Mirror spectrum". The five removed styles (particles, strings, classic bars, water ripple, cover overlay) are gone together with their renderers, presets, per-style parameter records and strings; devices that had picked one of them fall back to the flow curve, and their leftover parameter records are cleared the next time the style is switched.
- **Mirror spectrum frame rate 15 → ~50**: the picture used to be driven by a 50 ms capture tick (15 fps), which lagged half a beat behind the UI on a 1080p head unit. Capture and publish cadences are now aligned (~50 fps), and a fast-attack / slow-release smoothing keeps the columns from flickering.
- **Flow curve feels tighter**: the rise curve reaches 63% in ~58 ms instead of ~110 ms (release stays soft), and a track change resets the shape immediately instead of trailing the previous song.
- **Track-change response**: the current track id is handed to the visualizer, so the new song's picture appears within one frame (≤16 ms); the FFT window shrank from 1024 to 512 points, saving another ~10 ms of end-to-end latency.
- **Zero per-frame allocation**: the mirror spectrum's column gradient and the soft-blur stroke objects are built once and reused instead of per frame.
- **One frame counter per style**: each style now has a single writer for the frame counter, so the canvas is no longer invalidated twice per frame.

### Notes

- The publish cadence is decoupled from the FFT window size: with a shorter window publishing still stays at ~50 fps so the consumer never misses a frame - a missed frame is never returned to the byte pool and the 1 KB array would degrade into a per-frame allocation.
- With blur enabled the halo is drawn in widening layers (min(6, 1 + blur dp / 7) layers); with blur off no stroke layer is drawn at all.
- The per-style parameter records stay: flow curve and mirror spectrum each keep their own height, rainbow, opacity and blur values.

### Verification

- Build passes; the full unit test suite is green, with new cases for the flow curve rise speed, frame-rate-independent smoothing, the publish cadence gate and the style migration.
- Emulator (car1080p, 1920x1080, Android 9.0): see the release notes.

# 0.2.56

本版按车机日志（1169 首曲库实测）处理两个卡顿根源：封面位图内存与整库歌词扫描。可视化本身已不背锅——0.2.55 之后 visFps 与界面帧率完全同步。

中文更新日志

### 变更

- **列表封面内存降为约 1/32**：以前列表缩略图先解码 512px 全彩主图（约 1MB/张）再缩放，滑动曲库时缓存里堆满 1MB 主图（实测堆冲到 126MB、GC 每 1-2 秒回收 18MB、每次 450ms）。现在列表小图按 128px 直接解码（约 32KB/张），专辑网格与播放页仍用高清主图。
- **封面错峰解码**：滑动停止后封面按全局最小间隔逐张放行（每 40ms 一张），不再几十张同时解码制造 GC 尖峰。
- **整库歌词搜索改为后台限速执行**：以前在主线程逐首探测 4 个歌词来源，1169 首一次性打出 4600+ 次探测（日志实测 60 秒内 2421 次）、CPU 顶到 150%+、最长帧 2.2 秒。现在移到后台线程，每首之间让出线程（可随时取消），命中结果每 5 首才刷新一次列表。
- **新增「本地歌词搜索」开关**（设置 → 歌词）：关闭后搜索不再扫描歌词内容，同时播放页的歌词按钮置灰、点击无效，右侧固定显示队列面板；打开后恢复歌词搜索与歌词面板。默认开启。
- **歌词日志聚合**：以前每首歌的歌词探测打 4-5 行日志（整库扫描一次 2421 行，占导出日志 92%），现在每首一行且保留各来源耗时明细。

### 说明

- 车机堆实测为 512MB（`dalvik.vm.heapsize=512m`），卡顿根源是 CPU 与 GC 而不是内存不足；本版从内存侧（封面位图）与 CPU 侧（歌词扫描）两头堵。
- 完整标签搜索（设置 → 音乐库与扫描）打开时，普通搜索的兜底歌词扫描同样受「本地歌词搜索」开关与限速控制。

### 回归验证

- 编译通过；全量单元测试零失败（app 1032 项，4 项跳过），新增封面闸门错峰放行用例。
- 车机模拟器（car1080p，1920x1080，Android 9.0）验收：见提交说明。

English changelog

### Changes

- **List cover memory cut to ~1/32**: list thumbnails used to decode a 512px full-color master bitmap (~1 MB each) first and then scale it down. Scrolling the library piled 1 MB masters into the cache (heap measured at 126 MB, GC reclaiming 18 MB every 1-2 s at 450 ms each). List thumbs now decode directly at 128 px (~32 KB each); the album grid and player keep the high-res master.
- **Staggered cover decoding**: after a scroll stops, covers are released one at a time at a global minimum interval (one per 40 ms) instead of dozens decoding at once.
- **Full-library lyric search now runs throttled in the background**: it used to probe 4 lyric sources per song on the main thread - 1169 songs meant 4600+ probes (2421 in 60 s in the captured log), 150%+ CPU and 2.2 s frames. It now runs on a background thread, yields between songs (cancellable at any time) and refreshes the list every 5 hits.
- **New "Local lyric search" switch** (Settings → Lyrics): when off, search no longer scans lyric content, the player page lyric button is grayed out and disabled, and the right pane stays on the queue; when on, lyric search and the lyrics panel work as before. On by default.
- **Aggregated lyric logs**: lyric probes used to log 4-5 lines per song (2421 lines in one library scan, 92% of the exported log); now one line per song with per-source timing kept inline.

### Notes

- The head unit heap is actually 512 MB (`dalvik.vm.heapsize=512m`); the stutter source is CPU and GC, not raw memory. This release closes both sides: memory (cover bitmaps) and CPU (lyric scanning).
- With "Full tag search" enabled, the fallback lyric scan of regular searches is subject to the same "Local lyric search" switch and throttling.

### Verification

- Build passes; the full unit test suite is green (app 1032 tests, 4 skipped), including a new staggered-release case for the cover gate.
- Emulator (car1080p, 1920x1080, Android 9.0): see the release notes.

# 0.2.55

本版针对车机上实测出的三个问题：扫描抢 CPU、进播放页卡顿、可视化慢半拍。
所有改动都带一个可量化的侧面：扫描并发上限、解码闸门、频谱帧率。

中文更新日志

### 变更

- **扫描并发从 6 降到 2**：车机 8 核上一次全量扫描会把 App CPU 拉到 140%+ 并拖漆界面帧率。元数据解析以 IO 为主，2 个并发已经能喂饱扫描速度。
- **扫描结束后的曲库分析预热延迟 3 秒**：之前扫描一结束就在 IO 线程上遍历整库解析标签，与刚刚落地的界面拉互、进播放页动画抢同一核相。现在放到 3 秒之后再做；期间若有新扫描开始，直接放弃这次预热。
- **滚动与扫描期间推迟列表封面解码**：封面解码会读文件并解码，与界面抢 CPU。现在滚动（包括惯性滚动）与扫描期间先不解码，滑动停下再补上。等待最长 3 秒，到时必然解码，封面不会永久空着。播放页与小小播放器的封面不排队，永远立即出现。
- **进播放页开启动画变快**（240ms）：进播放页是覆盖层开启动画，这段时间内要重画整个封面与布局。
- **路由过渡不再整页滑动**：改为淡入 + 轻微缩放（200ms）。整页滑动需要每帧重新布局整页，车机上代价很大。
- **频谱帧率从约 16fps 提到约 43fps**：以前频谱工作线程固定等 60ms 才算一帧，把帧率锁低了。现在按采样率算出「恰好够一窗」的时间，图画才能跟上音乐。
- **可视化更跟着音乐**：中心频谱的上升曲线改得更利落，旧的约 208ms 时常让画面觉得慢半拍。
- **频谱不再每帧新建数组**：车机堆只有约 50MB，频率提高后每帧的临时数组会持续制造垃圾。映射结果写进复用的缓冲，频谱字节数组也在消费方读完后释放回去复用。
- **visFps 单独告警**：可视化开启、页面可见且正在播放时，若可视化帧率低于 45 则记一条警告。之前只看界面帧率，可视化慢半拍看不出来。未开或暂停时不会该报警。

### 新增

- **车机性能基线脚本** `tools/car-perf-probe.ps1`：一键采集帧统计、GC、CPU、内存与应用自身的帧统计，输出到时间戳目录侾于版本间对比。

### 回归验证

- 编译通过；全量单元测试零失败（app 1031 项，4 项跳过），新增「封面解码闸门」用例。
- 模拟器（car1080p，1920x1080，Android 9.0）验收：曲库滚动、进播放页与封面展示正常。

English changelog

### Changes

- **Scan concurrency reduced from 6 to 2**: one full scan on the 8-core head unit pushed the app above 140% CPU and dragged the UI down. Metadata parsing is IO-bound, so 2 workers already keep the scan fed.
- **Library analysis prewarm delayed by 3 s after a scan**: it used to walk the whole library and parse tags on an IO thread the moment the scan ended, competing with the UI that had just landed. It now runs 3 seconds later, and is skipped entirely if a new scan starts in the meantime.
- **List cover decoding deferred while scrolling or scanning**: decoding a cover reads files and burns CPU that the UI needs. New rows are decoded after the scroll stops instead (fling included). The wait is bounded at 3 s so a cover is never left blank forever. Player and mini-player covers never queue behind the gate.
- **Faster player open animation (240 ms)**: the player opens as an overlay, and that animation has to redraw the whole cover and layout every frame.
- **Route transitions no longer slide the whole page**: they now cross-fade with a slight scale (200 ms). Sliding a whole page relayouts it on every frame, which is expensive on a head unit.
- **Spectrum frame rate raised from ~16 fps to ~43 fps**: the spectrum worker used to wait a fixed 60 ms per frame, which capped the frame rate. It now waits exactly long enough for the next window, so the picture can actually keep up with the music.
- **The spectrum follows the music more closely**: the centred spectrum rises faster (the old ~208 ms time constant made it look half a beat behind).
- **No more per-frame arrays in the spectrum**: the head unit heap is only ~50 MB, and the higher frame rate would have multiplied that garbage. The mapping results now go into reused buffers, and the spectrum byte array is handed back for reuse once the UI has read it.
- **visFps is now reported on its own**: when the visualizer is on, the page is visible and audio is playing, a visualizer frame rate below 45 is logged as a warning. Previously only the UI frame rate was watched, so a half-beat-late visualizer went unnoticed. Nothing is logged when the visualizer is off or paused.

### Added

- **Head unit performance baseline script** `tools/car-perf-probe.ps1`: collects frame stats, GC, CPU, memory and the app
s own frame counters in one run, into a timestamped folder for version-to-version comparison.

### Verification

- Build passes; the full unit test suite is green (app 1031 tests, 4 skipped), including new coverage for the cover-decode gate.
- Emulator (car1080p, 1920x1080, Android 9.0): library scrolling, the player page and cover rendering behave as expected.

# 0.2.54

本版按车机日志的实测数据收敛后台扫描：默认关闭「曲库下拉自动扫描」「进曲库自动刷新」「U 盘插拔自动扫描」，并新增「增量扫描」按钮；车机上的 CPU 占用与掉帧是曲库滑动与进播放页卡顿的主因。

中文更新日志

### 变更

- **默认关闭自动扫描**：曲库下拉不再自动扫描文件夹，「每次进曲库自动刷新」与「插入 U 盘/SD 卡自动扫描」也改为默认关闭。车机 8 核、内存紧张，一次全量扫描会把 App CPU 拉到 140% 以上、界面帧率掉到 30fps，最长单帧超过 900ms（并伴随 ANR）。
- **新增「音乐库下拉自动刷新曲库」开关**：设置→音乐库与扫描→扫描。关闭时下拉只刷新列表数据、不碰文件系统；打开后恢复原来「下拉即扫描」的行为。
- **新增「U 盘插入自动扫描」开关**：设置→音乐库与扫描→扫描。关闭时插盘不再自动扫描，需要手动触发。
- **新增「增量扫描」按钮**：设置→音乐库与扫描→扫描，紧挨「强制重扫」。增量扫描只解析新增或变更过的文件、已有歌曲复用缓存，比全量扫描快得多；「强制重扫」仍保留为全量重解析。
- **下拉刷新提示**：开关关闭时下拉只刷新列表，界面会明确提示「未扫描文件，可在设置中开启」，避免用户以为下拉没反应。
- **播放页右侧面板切换更顺畅**：队列面板与歌词面板之间改为淡入淡出 + 轻微位移与缩放（进入 280ms、退出 170ms），不再像两块内容硬切。右侧布局仍然只保留这两种：进播放页默认展开队列面板，关闭队列自动切到歌词面板，左侧进度条下的「队列」「歌词」两个按钮手动切换。

### 回归验证

- 编译通过；全量单元测试零失败（app 1020 项 + core-density-adapter 61 项，4 项跳过），新增「自动扫描默认关闭」用例。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：设置页出现三个新项且默认关闭；下拉刷新不触发文件系统扫描；增量扫描按钮可用并给出扫描结果摘要。

English changelog

### Changes

- **Automatic scanning off by default**: pulling down in the library no longer scans folders, and both the per-entry library refresh and the USB/SD-card mount scan are now off by default. On the 8-core head unit one full scan pushed the app above 140% CPU and dropped the UI to 30 fps with frames longer than 900 ms (and ANRs).
- **New "Music library pull-to-refresh scan" switch**: under Settings → Library & Scan → Scan. With it off, pulling down only refreshes the list data without touching the filesystem; turning it on restores the previous "pull to scan" behaviour.
- **New "USB mount auto-scan" switch**: under Settings → Library & Scan → Scan. With it off, plugging in a USB drive no longer triggers a scan and you scan manually.
- **New "Incremental scan" button**: under Settings → Library & Scan → Scan, next to "Force rescan". Incremental scan only parses new or changed files and reuses the cached metadata for everything else, which is much faster than a full scan; "Force rescan" stays as the full re-parse path.
- **Pull-to-refresh feedback**: with the switch off, pulling down only refreshes the list and the UI explicitly says that no files were scanned and where to enable it.
- **Smoother right-hand panel switch in the player page**: switching between the queue panel and the lyrics panel now cross-fades with a slight slide and scale (280ms in, 170ms out) instead of a hard cut. The right side still keeps only these two layouts: the queue panel is expanded by default, closing it switches to the lyrics panel, and the two buttons below the progress bar toggle between them.

### Regression

- Build passes; full unit tests pass with zero failures (app 1020 + core-density-adapter 61, 4 skipped), including a new case asserting the automatic-scan defaults are off.
- Verified on the car1080p emulator (1920x1080, Android 9.0): the three new items appear in the scan settings with the expected defaults; pulling down does not trigger a filesystem scan; the incremental scan button works and reports a scan summary.
# 0.2.53

本版修掉可视化波峰被裁切的问题、把剩余的每帧分配清零，并把日志补到能真正定位问题：播放链路快照、滑动/可视化帧率、音频播放流健康度。

中文更新日志

### 变更

- **可视化峰值自适应**：频谱画布有高度上限，但波峰会顶到甚至超出画布上沿被裁成平头。现在整条频谱按当前峰值自动缩放（留 4% 余量给描边与柔化），柱状、粒子也一并夹回画布内，波峰不再被切。
- **每帧分配清零**：频谱电平改用复用数组（原先每帧新建 64 个装箱 Float 的 List，并触发整段重组）、水波样式复用 Path、mini 播放器播放三角复用 Path、可视化状态不再每帧写 Compose 状态。
- **播放链路排因快照**：每次切歌、缓冲、报错都会留一行结构化快照——会话与曲目 ID、decoder、采样率与声道、音频会话 ID、播放位置与缓冲水位、播放状态与错误码——不再只有「切歌了」这种标题级记录。
- **滑动与可视化帧率采样**：根界面按 5 秒窗口统计界面帧率、掉帧数、最长帧、堆占用与进程 CPU，只在越阈值时记 WARNING；可视化自己的渲染帧率单独统计，可区分「可视化慢」与「界面慢」。
- **音频播放流健康度**：播放中每 3 秒检查一次缓冲水位，连续过低即判定欠载并告警，直接回答「声音卡不卡、流正不正常」。
- **诊断导出增强**：新增 Frame stats（滑动/动画帧率）、Audio pipeline（播放流状态时间线）、Memory & CPU 分节，应用日志支持 30 分钟时间窗导出，避免 logcat 过大。

### 回归验证

- 编译通过；全量单元测试零失败（app 1019 项 + core-density-adapter 61 项，4 项跳过），新增快照格式、欠载判定、峰值自适应与帧采样用例。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：波峰不再被裁切；7 种样式播放期间应用级 GC 仍为 0；导出诊断信息可见新的帧统计与播放流时间线分节。

English changelog

### Changes

- **Visualizer peaks adapt to the box**: the spectrum canvas has a height limit, but the crests reached or exceeded its top edge and were clipped flat. The whole spectrum is now scaled to the current peak (keeping 4% headroom for the stroke and the softening), and the bars and particles are clamped back into the box as well, so peaks are no longer cut.
- **Per-frame allocations removed**: the spectrum levels now use a reused array (they used to build a 64-element boxed List every frame and triggered a recomposition), the ripple style reuses its Path, the mini player reuses the play-triangle Path, and the visualizer no longer writes Compose state every frame.
- **Playback pipeline snapshots for root-cause work**: every track change, buffering episode and error now leaves a structured snapshot line - session and track id, decoder, sample rate and channels, audio session id, position and buffered position, playback state and error code - instead of only a title-level "track changed".
- **Scroll and visualizer frame-rate sampling**: a root-level probe samples the UI frame rate, jank count, longest frame, heap usage and process CPU every 5 seconds and only logs a WARNING when a threshold is crossed; the visualizer's own render rate is counted separately so "the visualizer is slow" and "the UI is slow" can be told apart.
- **Audio pipeline health**: while playing, the buffer level is checked every 3 seconds and a persistent low level is reported as an underrun, answering directly whether the stream is healthy.
- **Richer diagnostics export**: new Frame stats (scroll/animation frame rate), Audio pipeline (playback state timeline) and Memory & CPU sections, and the app log can be exported with a 30-minute time window so the logcat dump stays manageable.

### Regression

- Build passes; full unit tests pass with zero failures (app 1019 + core-density-adapter 61, 4 skipped), including new cases for the snapshot format, underrun detection, peak adaptation and frame sampling.
- Verified on the car1080p emulator (1920x1080, Android 9.0): the spectrum peaks are no longer clipped; application GC stays at 0 while all 7 styles play; the diagnostics export now contains the new frame statistics and playback timeline sections.
# 0.2.52

本版让「可视化模糊程度」在安卓 9 车机上真正生效，并让可视化彻底按需工作：关闭或不可见时不占用任何 CPU。

中文更新日志

### 变更

- **可视化模糊程度在安卓 9 真正生效**：之前用的是 Compose 的 `Modifier.blur`，它依赖 Android 12+ 的 RenderEffect，**在安卓 9 上是空操作**，设置项改了画面却毫无变化。现改为自绘柔化：频谱曲线、粒子、琴弦、柱状、水波与封面叠加样式都按模糊值叠加多层「更宽更淡」的同形状描边，视觉上就是糊了一层。只多画几条路径，不做离屏位图、不引入第三方库，车机小堆扛得住。
- **可视化按需工作**：新增「有无界面在看频谱」的标志。可视化关闭、暂停或播放页不可见（进后台 / 收起播放页）时，音频线程只做透传、连采样都不再拷贝，后台线程也不再计算 FFT，这个功能在后台与关闭状态下占用约 0 CPU，车机切到其它应用不会被拖累。
- **其它界面的安卓 9 模糊适配**：底部玻璃栏等已按 RenderEffect 能力降级为静态半透明（既有策略保持），本次新增的柔化组件统一放在 `SoftBlur`，后续任何需要模糊的界面都可以直接复用而不必依赖 API 31。

### 回归验证

- 编译通过；全量单元测试零失败（app 1011 项 + core-density-adapter 61 项，4 项跳过）。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：模糊 0 dp 与 20 dp 的画面差异明显，柔化生效；可视化关闭后频谱不再计算。

English changelog

### Changes

- **"Visualizer blur" now works on Android 9**: it used Compose's `Modifier.blur`, which relies on Android 12+ RenderEffect and is therefore a no-op on Android 9, so changing the setting had no effect at all. The visualizer now draws its own softening: the spectrum curve, particles, strings, bars, ripple and cover-overlay styles all stack a few wider, fainter copies of the same shape according to the blur value, which reads as a blurred layer. It only draws a few extra paths — no offscreen bitmap, no third-party library — so the small heap on the head unit copes.
- **The visualizer works only when it is needed**: a new flag tells the pipeline whether any screen is consuming the spectrum. With the visualizer off, paused, or the player page hidden (backgrounded / collapsed), the audio thread just passes the audio through and the worker thread stops computing the FFT, so the feature costs roughly zero CPU in the background and never slows down other apps on the head unit.
- **Android 9 blur fallback for the other screens**: the glass bottom bar already degrades to a static translucent surface when RenderEffect is unavailable (existing behaviour kept). The new softening helper lives in `SoftBlur` so any future screen that needs blur can reuse it without depending on API 31.

### Regression

- Build passes; full unit tests pass with zero failures (app 1011 + core-density-adapter 61, 4 skipped).
- Verified on the car1080p emulator (1920x1080, Android 9.0): the picture clearly differs between 0 dp and 20 dp of blur, so the softening takes effect; with the visualizer off the spectrum is no longer computed.
# 0.2.51

本版修掉 0.2.50 在车机上出现的播放断续/卡顿，并把播放页右侧锁死为「队列面板 / 歌词面板」两种形态。

中文更新日志

### 变更

- **播放卡顿修复（音频线程零分配）**：可视化频谱探针改为在音频线程上只把解码后的 PCM 写入预分配环形缓冲，不再做 FFT、也不再每帧新建数组；FFT 与频谱发布移到后台专用线程。GC 暂停再频繁也不会挂起音频线程，播放不再出现断续。
- **绘制层去掉每帧分配**：彩虹渐变 Brush 改为全局复用（原先每帧重建），柱状模式 64 根柱子共用一个渐变（原先每帧建 64 个），频谱曲线复用 Path 与渐变。
- **播放页右侧只有两种形态**：右侧固定为「队列面板」或「歌词面板」二选一，进入播放页默认展开队列面板；关闭队列自动切到歌词面板，两个按钮在两种形态间手动切换，切换用淡入加横向滑动做平滑过渡；原先「右侧留白」的第三种布局已删除。
- **可视化保持左右全宽贯通**：无论右侧是队列面板还是歌词面板，底部波形始终铺满整行，不随右侧面板收窄；需要压暗可用「可视化透明度」与「可视化模糊程度」调节。
- **每个样式记住自己的手动值**：首次切到某个样式时套用它的最佳观感预设（流光曲线 150%/彩虹/85%、镜像频谱 130%/彩虹/90%、律动粒子 120%/彩虹/80%、共鸣琴弦 140%/彩虹/85%、经典柱状 110%/单色/90%、律动水波 130%/彩虹/85%、封面覆盖 100%/单色/90%）；之后你手动调过的高度、彩虹、透明度、模糊会记在该样式名下，来回切换样式互不覆盖，也不会因为打开设置就被冲掉。

### 回归验证

- 编译通过；全量单元测试零失败（app 1011 项 + core-density-adapter 61 项，4 项跳过），频谱用例改为等待后台线程发布帧。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：进入播放页右侧默认展开队列面板，点队列按钮即切到歌词面板、点歌词按钮切回；两种面板下底部波形都保持左右全宽贯通；手动调整过的高度在切换样式再切回来后仍然保留；播放全程无断续。
- 说明：模拟器上应用级 GC 事件为 0（模拟器硬件与堆都强于车机，无法复现车机上的 GC 风暴），因此卡顿改善的量化指标以车机诊断日志中的 GC 行频次为准，需要在车机上复测。

English changelog

### Changes

- **Playback stutter fixed (allocation-free audio thread)**: the visualizer spectrum tap now only writes decoded PCM into a pre-allocated ring buffer on the audio thread; it no longer runs the FFT there and no longer allocates per frame. The transform and the spectrum publishing moved to a dedicated worker thread, so GC pauses can no longer stall the audio thread and playback no longer breaks up.
- **No more per-frame drawing allocations**: the rainbow brush is reused globally (it used to be rebuilt every frame), the 64 spectrum bars share a single gradient (they used to create 64 per frame), and the spectrum curve reuses its Path and gradient.
- **The player page has exactly two right-hand layouts**: the right side is either the queue panel or the lyrics panel, and the queue panel is expanded by default when the page opens; closing the queue switches to the lyrics panel, the two buttons toggle between them with a smooth fade and slide, and the former "empty right side" layout is gone.
- **The visualizer keeps spanning the full width**: whether the right side shows the queue panel or the lyrics panel, the bottom waveform always spans the whole row; use "Visualizer opacity" and "Visualizer blur" when you want to soften it.
- **Every style remembers its own custom values**: the first time you switch to a style its best-looking preset is applied (Flowing curves 150%/rainbow/85%, Mirrored spectrum 130%/rainbow/90%, Rhythmic particles 120%/rainbow/80%, Resonant strings 140%/rainbow/85%, Classic bars 110%/single colour/90%, Rhythmic ripples 130%/rainbow/85%, Cover overlay 100%/single colour/90%); afterwards the height, rainbow, opacity and blur you tune are stored under that style, so switching back and forth never overwrites them and opening the settings no longer resets them.

### Regression

- Build passes; full unit tests pass with zero failures (app 1011 + core-density-adapter 61, 4 skipped); the spectrum tests now wait for the worker thread to publish a frame.
- Verified on the car1080p emulator (1920x1080, Android 9.0): the queue panel is expanded by default when entering the player page, the queue button switches to the lyrics panel and the lyrics button switches back; in the lyrics panel the bottom waveform only occupies the left column; playback runs without break-ups.
- Note: the emulator reports zero application GC events (it is faster and has a larger heap than the car head unit, so it cannot reproduce the GC storm seen there). The quantitative measure for the stutter fix is therefore the GC line frequency in the on-car diagnostic log, which needs a re-test on the device.
# 0.2.50

本版收尾播放页的三个细节：右侧「继续播放」队列面板恢复默认展开、最小化按钮遮罩收敛、7 种可视化样式各自带一套最佳观感默认参数。

中文更新日志

### 变更

- **播放页队列面板默认展开**：每次重启或重新打开 APP 后进入播放页，右侧「继续播放」面板（歌曲列表 + 删除/随机/循环工具条）默认展开；点队列按钮可手动收起，本次会话保持收起；重启或重新打开 APP 后再次默认展开。底部「当前播放列表」弹层不再自动弹出。
- **最小化按钮遮罩收敛**：播放页左上角的收起按钮，可见白色圆底由 48dp 收到 36dp，不再在深色播放页上像一大块白斑；箭头改为自绘的加粗向下箭头（描边 3.2dp 圆头），触摸命中区仍保持 48dp，车机照样好按；位置与点击行为不变。
- **mini 播放器「播放列表」按钮换图标**：底部浮条最左侧原来的白色向上箭头换成「播放三角 + 三条横线」的播放列表图标，用品牌强调蓝着色（夜间亮蓝、白天深蓝，随日夜自动切换），描边加粗且不套任何遮罩底板，一眼能认出是播放列表；点击行为不变，仍弹出《当前播放列表》。
- **7 种可视化样式各带最佳默认参数**：流光曲线 / 镜像频谱 / 律动粒子 / 共鸣琴弦 / 经典柱状 / 律动水波 / 封面覆盖 各配一套观感最好的高度、彩虹、透明度与模糊预设（经典柱状与封面覆盖默认单色，其余为彩虹）；切换样式时自动套用该样式的预设，套用后仍可像以前一样手动微调，手动值保留到下一次切换样式。

### 回归验证

- 编译通过；全量单元测试零失败（app 1011 项 + core-density-adapter 61 项，4 项跳过）。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：冷启动进入播放页右侧队列面板默认展开，点队列按钮手动收起后本次会话保持收起，强制停止并重启 APP 后恢复默认展开；最小化按钮圆底变小、箭头变粗、点击仍能收起播放页；7 种样式逐一切换截图确认高度/彩虹/透明度自动套用预设，手动拖动高度后切样式重新套用预设；设备静音且音乐音量为 0 时可视化仍持续动画（两帧差异 53274 像素）；mini 播放器播放列表按钮在夜间与白天主题下分别为亮蓝与深蓝强调色、无遮罩底板、描边加粗，点击仍能弹出《当前播放列表》。

English changelog

### Changes

- **Player queue panel expanded by default**: after a restart or relaunch, opening the player page expands the right-hand "Up Next" panel (song list plus delete/shuffle/repeat actions) right away; the queue button still closes it manually and it stays closed for the rest of the session, expanding again after a restart. The bottom "Now playing list" sheet no longer pops up on its own.
- **Tighter minimize button**: the visible white plate of the collapse button in the top-left of the player page shrinks from 48dp to 36dp, so it no longer looks like a big white blob on a dark page; the arrow is now a hand-drawn thicker chevron (3.2dp round-cap stroke) while the touch target stays at 48dp, so it remains easy to hit; position and tap behaviour are unchanged.
- **New mini player queue icon**: the white up-arrow at the far left of the floating mini bar is replaced by a "play triangle + three lines" playlist glyph, tinted with the brand accent blue (brighter at night, deeper by day, following the day/night theme), drawn with a thicker stroke and without any mask plate so its purpose is obvious at a glance; the tap behaviour is unchanged and still opens the "Now playing list".
- **Best default parameters per visualizer style**: Flowing curves / Mirrored spectrum / Rhythmic particles / Resonant strings / Classic bars / Rhythmic ripples / Cover overlay each ship with a preset for height, rainbow, opacity and blur that suits them best (Classic bars and Cover overlay default to a single colour, the rest use rainbow). Switching a style applies that style's preset automatically, and you can still fine-tune the values by hand afterwards; manual values are kept until the next style switch.

### Regression

- Build passes; full unit tests pass with zero failures (app 1011 + core-density-adapter 61, 4 skipped).
- Verified on the car1080p emulator (1920x1080, Android 9.0): after a cold start the right-hand queue panel is expanded, closing it with the queue button keeps it closed for the session, and a force-stop plus relaunch restores the default; the minimize button shows a smaller plate with a thicker arrow and still collapses the player page; all 7 styles were switched one by one and the height/rainbow/opacity presets are applied automatically, with a manual height change overridden again on the next style switch; with the device muted and the music volume at 0 the visualizer keeps animating (53274 changed pixels between two frames).
# 0.2.49

本版解决车机播放页的两个体验问题：音乐可视化改为直接读取本机解码出来的音频频谱，设备静音或音量调低时同样有画面；播放页的播放队列恢复为默认展开。

中文更新日志

### 变更

- **可视化脱离设备音量**：音乐可视化不再使用系统 `Visualizer`。官方文档写明其采集模式 `SCALING_MODE_AS_PLAYED` 下「播放音量会影响采集数据的范围」，静音时采集到的是全零信号，因此画面会随音量消失。改为在 Media3 播放管线中挂载自研 `AudioProcessor`，直接对解码后的 PCM 做 1024 点 Hann 窗 FFT，画面跟随音乐本身，与设备音量和静音状态无关。
- **不再需要麦克风权限**：可视化数据全部来自应用自身的解码音频，因此移除 `RECORD_AUDIO` 权限声明与整套授权流程；设置页与「更多操作 → 可视化设置」的开关直接生效，不再弹出系统录音授权框。
- **频谱按内容归一**：频谱以实时峰值为基准归一并保留短时衰减，弱奏段落同样有稳定画面；同时不再受不同机型 `Visualizer` 归一化差异影响，各车机表现一致。
- **7 种可视化样式全部可用**：流光曲线 / 镜像频谱 / 律动粒子 / 共鸣琴弦 / 经典柱状 / 律动水波 / 封面覆盖逐个实测，均随音乐实时变化，并在播放页底部左右连贯全宽显示、不被播放控制区遮挡。
- **播放页队列默认展开**：每次重启或重新打开 APP 后进入播放页，右侧播放队列默认展开；手动收起后本次会话保持收起状态，重启后重新展开。

### 回归验证

- 编译通过；全量单元测试零失败（app 1011 项 + core-density-adapter 61 项，4 项跳过），其中新增频谱 FFT 与静音场景单测 4 项。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：音乐音量设为 0 且系统标记 Muted 时，播放页可视化仍持续动画（两帧差异 173586 像素）；7 种样式逐一截图确认正常渲染；可视化设置弹层中「可视化模糊程度」「可视化透明度」两行完整可见、不被底部裁切；开关关闭/开启不再弹出录音授权框，且清单中已无录音权限声明；冷启动进入播放页队列默认展开，手动收起后本次会话保持收起。

English changelog

### Changes

- **Visualizer decoupled from the device volume**: the player no longer uses the platform `Visualizer`. Its capture mode `SCALING_MODE_AS_PLAYED` scales the captured range with the playback volume, so a muted device yields an all-zero signal and the picture fades away. Halcyon now taps the decoded PCM inside the Media3 pipeline and runs a 1024-point Hann-windowed FFT on it, so the picture follows the music itself and stays alive at any volume, muted included.
- **No microphone permission any more**: every sample comes from the app's own decoded audio, so the `RECORD_AUDIO` permission and its whole authorization flow were removed; the switch in the settings and in "More actions → Visualizer settings" applies immediately and no longer shows a system recording dialog.
- **Content-normalized spectrum**: the spectrum is normalized against the running peak with a short decay, so quiet passages still show a stable picture, and the result no longer depends on the per-device normalization of the platform Visualizer.
- **All 7 visualizer styles work**: Flowing curves / Mirrored spectrum / Rhythmic particles / Resonant strings / Classic bars / Rhythmic ripples / Cover overlay were verified one by one; all react to the music and span the player page seamlessly at the bottom without being covered by the transport controls.
- **Player queue expanded by default**: opening the player page after a restart or relaunch expands the right-hand play queue again; closing it manually keeps it closed for the rest of the session and it expands again after a restart.

### Regression

- Build passes; full unit tests pass with zero failures (app 1011 + core-density-adapter 61, 4 skipped), including 4 new spectrum FFT and muted-playback tests.
- Verified on the car1080p emulator (1920x1080, Android 9.0): with the music volume at 0 and the system reporting Muted, the player visualizer keeps animating (173586 changed pixels between two frames); all 7 styles render correctly; "Visualizer blur" and "Visualizer opacity" are fully visible in the visualizer sheet without bottom clipping; toggling the switch shows no recording permission dialog and the manifest no longer declares the recording permission; the queue starts expanded after a cold start and stays closed after a manual close within the session.

# 0.2.48

本版围绕车机安卓 9.0 / 14 寸 1080P 横屏做深度适配与全量审计：移植分辨率智能适配与屏幕缩放/边距算法，清理不再调用的歌词翻译与死代码，移除安卓 9.0 不兼容的歌词特效，修正播放页最小化箭头、默认队列展开和进度条样式选项，并收尾修复播放页可视化（模糊/透明度设置、7 种样式、全宽显示与权限链路）。

中文更新日志

### 变更

- **分辨率智能适配**：移植 Car-Music core-car-display 的 CarScreenProfile / CarScalePolicy 与容错路径到 core-density-adapter，新增「真实车机（物理安全带）」预设并默认开启；1080P 横屏下屏幕缩放、边距与界面密度推导统一生效。
- **屏幕显示与字体设置**：移除封面缩放系数；新增「全屏覆盖状态栏」「全屏覆盖 Dock」两个开关，可控制全屏时内容是否延伸到系统栏区域。
- **安卓 9.0 不兼容全链路清理**：移除非当前歌词模糊、歌词 HDR 高亮与亮度、BeautifulLyrics 流光动态背景（含设置项、播放页/更多操作入口、渲染路径、字符串与测试）；「可视化模糊程度」按要求保留（Android 9.0 上为无操作，不崩溃）。
- **进度条样式恢复 3 项**：流光 / 波形 / 分段刻度，默认流光；流光进度条去掉 HDR 增强，安卓 9.0 使用圆角回退渲染不崩溃。
- **播放页可视化收尾修复**：保留「可视化模糊程度」与「可视化透明度」两个滑块，并修复更多操作中可视化弹层底部被裁切、两项设置完整可见；7 种可视化样式（流光曲线 / 镜像频谱 / 律动粒子 / 共鸣琴弦 / 经典柱状 / 律动水波 / 封面覆盖）切换即生效；修正 Visualizer 采样率单位（milliHz 换算为 Hz），恢复采集失败自动重试与样式切换时的状态重置；恢复可视化在播放页底部左右连贯的全宽显示且不被底部播放控制区遮挡；修复可视化开关无录音权限时的状态显示，以及允许/拒绝授权后的回写链路。
- **播放页队列默认收起**：重启或重新打开 APP 后进入播放页不再自动展开右侧播放队列，队列按钮可手动开/关。
- **播放页左上角最小化按钮**：箭头方向修正为向下，点击收起播放页回到主界面，播放继续。
- **全量审计裁剪**：裁剪歌词翻译全链路（蓝牙歌词、通知歌词 patch、ticker、空转翻译动作），清理死变量、死符号与冗余字符串资源，删除不再调用的代码与测试。

### 回归验证

- 编译通过；全量单元测试零失败（app 1007 项 + core-density-adapter 61 项，4 项跳过）。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：可视化设置含「可视化模糊程度」与「可视化透明度」两个滑块；更多操作中的可视化弹层两项滑块完整可见不被裁切；7 种可视化样式逐一播放《Imagine》验证均正常渲染，底部全宽连贯显示且不被控制区遮挡；撤销录音权限后可视化开关显示关闭、点击弹出系统授权框，允许后开关自动变为开启；进度条样式 3 项（流光/波形/分段刻度）正常；设置→歌词/歌词样式与播放页更多操作无 HDR 残留，可视化设置保留「可视化模糊程度」；播放页最小化箭头向下；冷启动进入播放页队列默认收起，手动开关正常。

English changelog

### Changes

- **Smart resolution adaptation**: ported Car-Music core-car-display CarScreenProfile / CarScalePolicy with the guard path into core-density-adapter, added the "Real car (physical seat belt)" preset and enabled it by default; screen scaling, margins and UI density derivation now work uniformly on 1080P landscape.
- **Display & fonts settings**: removed the cover scale factor; added "Fullscreen overlay status bar" and "Fullscreen overlay dock" switches so fullscreen content can extend into or reserve the system bar areas.
- **Android 9.0 incompatibility cleanup**: removed non-current lyric blur, lyric HDR highlight and brightness, and the BeautifulLyrics dynamic glow background across settings, player/more-actions entries, rendering paths, string resources and tests; "Visualizer blur" is kept as requested (a no-op on Android 9.0 that does not crash).
- **Three progress bar styles restored**: Glow / Waveform / Segmented ticks, defaulting to Glow; the glow bar drops the HDR boost and falls back to a rounded bar on Android 9.0 without crashing.
- **Player visualizer finishing fixes**: kept both the "Visualizer blur" and "Visualizer opacity" sliders, and fixed the visualizer sheet in more actions being clipped at the bottom so both settings are fully visible; all 7 visualizer styles (Flowing curves / Mirrored spectrum / Rhythmic particles / Resonant strings / Classic bars / Rhythmic ripples / Cover overlay) now apply as soon as they are selected; corrected the Visualizer sampling-rate unit (milliHz to Hz) and restored automatic capture retry plus state reset on style changes; restored the visualizer to a seamless full-width display at the bottom of the player page, clear of the bottom playback controls; fixed the visualizer switch state without RECORD_AUDIO and the post-permission write-back for both allow and deny.
- **Player queue collapsed by default**: opening the player page after a restart or relaunch no longer expands the right-side queue automatically, while the queue button still toggles it manually.
- **Top-left minimize button**: corrected to a downward arrow; tapping collapses the player back to the main screen while playback continues.
- **Full audit cleanup**: removed the lyric translation chain (Bluetooth lyrics, notification lyric patch, ticker, idle translation actions), dead variables/symbols and redundant string resources, and deleted unused code and tests.

### Regression

- Build passes; full unit tests pass with zero failures (app 1007 + core-density-adapter 61, 4 skipped).
- Verified on the car1080p emulator (1920x1080, Android 9.0): visualizer settings contain both "Visualizer blur" and "Visualizer opacity" sliders; the visualizer sheet in more actions shows both sliders fully without clipping; all 7 visualizer styles were checked one by one while playing Imagine and render normally, seamlessly across the full width at the bottom without being covered by the controls; after revoking RECORD_AUDIO the visualizer switch shows off and tapping it opens the system permission dialog, turning the switch on once allowed; the three progress bar styles (Glow / Waveform / Segmented ticks) work; lyrics settings/style and player more-actions contain no HDR/blur leftovers; the minimize arrow points down; the queue starts collapsed after a cold start and toggles normally.

# 0.2.47

本版重做车机横屏 mini 播放器的拟物质感：浮条加长、按键改为浅凹键井与微凸球面键、封面改为玻璃唱片窗，并收敛投影强度与图标配色。

中文更新日志

### 变更

- **mini 播放器拟物重做**：新增 MiniBarMaterial 材质令牌，次级按键改为「浅凹键井」，播放键改为唯一的「微凸球面实体键」作为视觉焦点，心形收藏键同步使用拟物键面。
- **玻璃唱片窗**：圆形封面外加一圈沟槽与粗进度弧，播放进度只由封面环表达，不再叠加细环；封面放大到 79dp、唱片窗 87dp。
- **浮条加长**：横向宽度由 66% 屏宽提升到 78%，控件与歌名信息不再挤在中段，整体更舒展。
- **拟物强度克制**：侧栏与右侧列表为扁平 MIUIX 风格，浮条只做「略微浮起」——投影收敛为柔和双层（贴身 24dp 强度 0.18 / 0.46，外加一层很淡的环境光晕），描边 0.40 / 0.16，避免浮条变成与整页割裂的实体浮雕。
- **面板拟物材质**：浮条不再是死白一块，改为上亮下暗的垂直渐变 + 顶棱高光 + 底缘暗边，呈现实体「上盖」的厚度感。
- **心形两态同色相**：未收藏为空心红 #E05268，已收藏为实心红 #F2536B，切换时颜色不跳变。
- **图标配色降饱和**：次级键 #3A3F4B（日）/ #C6CBD6（夜），品牌蓝柔化为 #5A84DE，长时间观看不刺眼。
- **歌名字号微调**：歌名 17→19sp、歌手 14→15sp；歌名与封面之间加入浅刻隔断分区。
- **Android 9.0 兼容**：拟物效果只用基础绘制、渐变与 Canvas 实现，避开 API 31+ 的 RenderEffect / RuntimeShader / BlurModifier。

### 回归验证

- 编译通过；全量单元测试零失败（1022 个）。
- 车机模拟器（car1080p，1920x1080，Android 9.0）实测：拟物按键、玻璃唱片窗、加长浮条与收敛后的投影均正常渲染。

English changelog

### Changes

- **Mini player skeuomorphic rework**: a new MiniBarMaterial token set drives the bar; secondary keys became shallow recessed wells, the play key became the single raised spherical key acting as the visual focus, and the heart key uses the same key treatment.
- **Glass record window**: the circular cover now sits in a grooved disc with a thick progress arc, so playback progress is expressed only by the cover ring instead of a second thin ring; the cover grew to 79dp inside an 87dp disc.
- **Longer bar**: the horizontal width grew from 66% to 78% of the screen so controls and song info no longer bunch up in the middle.
- **Restrained depth**: the sidebar and lists are flat MIUIX surfaces, so the bar only sits slightly raised — the shadow is restrained to a soft pair (a 24dp contact layer at 0.18 / 0.46 plus a very light ambient halo) with 0.40 / 0.16 edges, avoiding a relief that would break the page apart.
- **Panel material**: the bar is no longer a flat white slab — it now uses a top-lit vertical gradient with a bright top edge and a shaded bottom edge for real thickness.
- **Same-hue heart**: the unfavourited state is an outline red (#E05268) and the favourited state a filled red (#F2536B), so toggling does not jump colour.
- **Desaturated icons**: secondary keys use #3A3F4B (day) / #C6CBD6 (night) and the brand blue is softened to #5A84DE, which is easier on the eyes over long drives.
- **Slightly larger title**: song title 17→19sp and artist 14→15sp, with a shallow engraved divider between the title and the cover.
- **Android 9.0 compatible**: the skeuomorphic rendering uses only basic drawing, gradients and Canvas, avoiding API 31+ RenderEffect / RuntimeShader / BlurModifier.

### Regression

- Build passes; full unit test suite passes (1022 tests).
- Verified on the car1080p emulator (1920x1080, Android 9.0): the skeuomorphic keys, glass record window, longer bar and the restrained shadow all render correctly.

# 0.2.46

本版去掉「外观与主页 → 播放页」里重复的「可视化设置」入口，只保留「外观与主页」下的唯一入口。

中文更新日志

### 变更

- **去掉重复的可视化设置入口**：「可视化设置」现在只在「外观与主页」下出现一次；「播放页」子页里的同名入口已移除，避免两处入口指向同一页面。

### 回归验证

- 编译通过；全量单元测试零失败（1022 个）。
- 车机模拟器（car1080p，1920x1080，Android 9）实测：外观与主页下「可视化设置」入口唯一，播放页子页不再重复显示。

English changelog

### Changes

- **Removed the duplicate visualizer entry**: "Visualizer settings" now appears only once under Appearance and Home; the same entry in the player page was removed so both did not point at the same page.

### Regression

- Build passes; full unit test suite passes (1022 tests).
- Verified on the car1080p emulator (1920x1080, Android 9): the "Visualizer settings" entry under Appearance and Home is unique and no longer duplicated in the player page.

# 0.2.45

本版重新设计 mini 播放器的按钮与文字排布并强化立体质感，播放页默认开启播放队列，并把可视化设置收进设置页。

中文更新日志

### 变更

- **mini 播放器重新设计**：按钮从左到右依次为上一曲、播放（暂停）、下一曲、心形收藏，歌名（歌手）紧贴右侧圆形封面并右对齐显示。
- **mini 按钮放大**：切歌按钮由 56dp 放大到 68dp、心形按钮放大到 56dp，图标同步放大，播放键加圆形按钮面与投影，更适合车机触摸。
- **歌名右对齐**：歌名与歌手改为右对齐并贴近圆形封面；长歌名自动向左延伸显示，不会压到心形收藏按钮，仍放不下时自动换行（最多两行）。
- **mini 竖向居中**：浮条内容撑满高度，按钮、文字与圆形封面全部竖向居中，不再出现图标偏上。
- **播放页默认开启播放队列**：进入播放页时默认展开播放队列，可手动收起；新增「播放页默认显示播放队列」设置项可整体关闭该行为。
- **新增「可视化设置」设置页**：设置 → 外观与主页 → 可视化设置，集中提供音乐可视化开关、彩虹色、可视化样式、进度条样式、可视化高度、模糊程度与透明度等全部选项，与「更多操作 → 可视化设置」弹窗一致。
- **播放页移除「可视化高度」**：该选项统一迁移到新的「可视化设置」页面。

### 回归验证

- 编译通过；全量单元测试零失败（1022 个）。
- 车机模拟器（car1080p，1920x1080，Android 9）实测：mini 播放器新排布、放大按钮与竖向居中正常；外观与主页下「可视化设置」入口与子页各项可用；播放页「可视化高度」已移除，「播放页默认显示播放队列」开关可用。

English changelog

### Changes

- **Mini player redesigned**: from left to right the bar now reads previous, play/pause, next and the heart favourite, with the song title (artist) right-aligned next to the circular cover.
- **Bigger mini buttons**: the transport buttons grew from 56dp to 68dp and the heart button to 56dp with larger icons; the play button gained a round face and a shadow for easier car touch.
- **Right-aligned title**: the title and artist are right-aligned against the circular cover; long titles extend to the left without running under the heart button and wrap to two lines when they still do not fit.
- **Vertically centred mini bar**: the bar content now fills the height so buttons, text and the circular cover are all vertically centred instead of sitting high.
- **Queue open by default on the player**: entering the player now expands the play queue by default and it can be dismissed manually; a new "show play queue by default on the player page" switch turns the behaviour off entirely.
- **New visualizer settings page**: Settings → Appearance and Home → Visualizer settings gathers the music visualizer switch, rainbow colour, visualizer style, progress bar style, height, blur and opacity, matching the "More actions → Visualizer settings" sheet.
- **"Visualizer height" removed from the player page**: the option moved to the new visualizer settings page.

### Regression

- Build passes; full unit test suite passes (1022 tests).
- Verified on the car1080p emulator (1920x1080, Android 9): the new mini bar layout, bigger buttons and vertical centring render correctly; the "Visualizer settings" entry and page work under Appearance and Home; "Visualizer height" is gone from the player page and the new queue switch is present.

# 0.2.44

本版集中裁剪一批设置项与功能入口，并重新设计 mini 播放器的按钮排布与质感。

中文更新日志

### 变更

- **列表操作菜单去掉「下一首播放」**：长按歌曲弹出的列表操作菜单不再提供该项。
- **歌曲信息只保留 7 项**：歌曲、艺术家、专辑、格式、比特率、大小、文件名；其余元数据条目（专辑艺术家、流派、年份、作曲、编曲、作词、版权、语言、自定义字段、注释、网易云 key、时长、播放次数、收听时长、最后播放时间、修改/添加时间、路径、目录、媒体信息）整体下线。
- **播放页设置项裁减**：「使用 Apple 的收藏按钮」「音质标签轮廓」「进度条下显示信息」「长按切换进度条信息」「播放页显示歌曲注释」「长按封面查看原图」六项不再出现在设置中。
- **进度条下不再显示任何信息**：音质标签、音频信息、输出设备、ReplayGain 一律不显示，进度条下保持干净。
- **播放页不显示歌曲注释**：默认不展示任何注释信息。
- **长按封面查看原图下线**：功能与设置项一并移除。
- **「更多操作」菜单收敛为 10 项**：播放页封面旁三点与播放队列右上角三点统一只保留均衡器、添加到歌单、添加到队列、歌曲信息、实时音频输出、歌词显示、迷你歌词样式、可视化设置、歌词偏移、永久删除。
- **首页显示去掉「自定义分类」**：自定义分类入口与首页磁贴中的自定义分类项一并下线。
- **「继续播放」功能条默认不显示**：音乐库页与各分类详情页的两项「继续播放」设置移除，功能条也不再出现。
- **播放页移除星形收藏按钮**：标题旁的星形与歌词页的星形都去掉，播放页只保留底部的心形收藏。
- **播放队列去掉顶部当前播放信息框**：队列面板顶部的当前歌曲信息框整体移除，下方「继续播放」与队列列表直接上移占据该区域。
- **mini 播放器重新设计**：从左到右依次为上一曲、播放（暂停）、下一曲、心形收藏、歌名（歌手），圆形封面固定在最右侧。
- **mini 播放器高度与质感**：浮条高度提升到 96dp（大于 76dp 的圆形封面直径），上下留出呼吸空间；表面色与页面画布拉开色差（浅色纯白、夜间蓝灰），并叠加宽幅环境投影形成柔和的悬浮立体感。

### 回归验证

- 编译通过；全量单元测试零失败（1020 个）。
- 车机模拟器（car1080p，1920x1080，Android 9）实测：列表菜单无「下一首播放」、歌曲信息恰为 7 项、更多操作恰为 10 项、播放页无星形收藏且进度条下无信息、队列顶部信息框消失、mini 播放器新排布与投影在日夜间均正常。

English changelog

### Changes

- **"Play next" removed from the list action menu**: the menu opened by long-pressing a song no longer offers it.
- **Song info trimmed to seven rows**: song, artist, album, format, bitrate, size and file name. All other metadata rows (album artist, genre, year, composer, arranger, lyricist, copyright, language, custom fields, comment, NetEase key, duration, play count, listened time, last played, modified/added time, path, directory, media info) are removed.
- **Player settings trimmed**: "Use Apple favourite button", "quality chip outline", "info under the progress bar", "long-press to cycle progress bar info", "show song annotation on the player" and "long-press the cover for the original image" no longer appear in settings.
- **Nothing is shown under the progress bar**: quality chip, audio info, output device and ReplayGain are all hidden.
- **No song annotation on the player page**: annotation information is never displayed.
- **Long-press cover preview removed**: the feature and its setting are both gone.
- **"More actions" reduced to ten items**: the three-dot menu next to the player cover and the one at the top-right of the queue now only keep equalizer, add to playlist, add to queue, song info, real-time audio output, lyrics display, mini lyrics style, visualizer settings, lyric offset and delete permanently.
- **"Custom categories" removed from home display**: the custom category entry and its home tiles are gone.
- **"Continue playing" bar hidden by default**: both continue-playing switches are removed and the bar no longer appears on the library or category detail pages.
- **Star favourite button removed from the player page**: the header star and the lyrics-page star are gone, leaving only the heart button at the bottom.
- **Current-song box removed from the queue panel**: the header song info box is dropped so the "continue playing" section and the queue list move up into that space.
- **Mini player redesigned**: from left to right it now reads previous, play/pause, next, heart favourite and the song title (artist), with the circular cover pinned to the far right.
- **Mini player height and depth**: the bar is now 96dp tall (larger than the 76dp cover) with breathing room above and below; its surface colour contrasts with the page canvas (white in day mode, blue-grey at night) and a broad ambient shadow gives it a soft, floating look.

### Regression

- Build passes; full unit test suite passes (1020 tests).
- Verified on the car1080p emulator (1920x1080, Android 9): the list menu has no "play next", song info shows exactly seven rows, "more actions" shows exactly ten items, the player page has no star favourite and shows nothing under the progress bar, the queue header box is gone, and the new mini player layout and shadows render correctly in both day and night modes.

# 0.2.43

本版彻底移除 mini 播放器歌词并全链路清理相关设置，重排 mini 播放器布局、修复暂停态收藏、放大字母索引为两排，并增加拟物悬浮投影。

中文更新日志

### 变更

- **移除 mini 播放器歌词**：彻底裁剪 mini 播放条（含折叠态）的歌词显示，歌名/歌手常驻显示；同步下线「迷你播放条显示歌词」「迷你播放条副行内容」两项设置及其搜索索引、字符串与底层存储字段。播放页封面下方的迷你歌词样式不受影响。
- **mini 播放器布局重排**：圆形封面移至浮条最右侧，歌名/歌手固定在左侧，收藏、上一曲、播放/暂停、下一曲四个按钮分散居中排在封面左侧。
- **修复暂停态收藏**：心形收藏改为直接对 mini 播放器中显示的曲目生效，不再依赖播放器内部当前曲目状态；暂停或停止但有曲目显示时也能正常收藏/取消收藏，实心/空心状态随之切换。
- **字母索引改两排**：曲库左侧 A-Z 快速检索由单排改为竖向两排（左 A-M、右 N-Z），避免单排溢出页面；列表首列同步让出更宽的留白，不再压住内容。
- **拟物立体悬浮**：mini 浮条在原有贴身投影之外叠加一层宽幅环境投影，并加强描边高光，形成更明显的悬浮立体感与底层淡投影，日夜间均适用。

### 回归验证

- 编译通过；全量单元测试零失败（1020 个）。
- 车机模拟器（1920x720）实测：mini 浮条无歌词、封面贴右、四按钮居中、暂停态收藏生效（我喜欢数量与心形状态同步）、字母索引两排不溢出、浮条投影立体感明显。

English changelog

### Changes

- **Mini-player lyrics removed**: lyrics on the mini bar (including its compact form) are fully removed; the song title/artist stay visible. The "show lyrics on mini bar" and "mini bar secondary line" settings, their search entries, strings and backing preferences were also removed. Mini lyrics under the full player cover are unaffected.
- **Mini-player layout reordered**: the circular cover moved to the far right, song title/artist sit on the left, and the four controls (favourite, previous, play/pause, next) are grouped centred to the left of the cover.
- **Favourite works while paused**: the heart now toggles the song displayed in the mini player directly instead of relying on the player's internal current-song state, so it works even when playback is paused/stopped with a song shown; filled/outline state updates accordingly.
- **Two-row fast index**: the A-Z side index on the library page is now two vertical columns (A-M / N-Z) instead of one, so it no longer overflows the screen; the list leading inset was widened so rows are not covered.
- **Neumorphic floating bar**: the mini bar now layers a broad ambient shadow over its tight contact shadow with stronger edge highlights, giving a clearer floating, three-dimensional look with a soft cast shadow in both day and night modes.

### Regression

- Build passes; full unit test suite passes (1020 tests).
- Verified on the 1920x720 car emulator: no lyrics on the bar, cover on the right, four centred controls, favourite works while paused (count and heart state in sync), two-row index fits the screen, and the floating shadow reads clearly.

# 0.2.42

本版裁掉封面页四个目录类设置项，并按反馈调整 mini 播放器与音乐库列表的观感。

中文更新日志

### 变更

- **封面页裁减**：「艺术家封面目录」「艺术家图片缓存路径」「艺术家艺术字目录」「图片保存位置」四项目录类设置整体下线（含各自的移除项与确认弹窗），封面页只保留「自动缓存艺术家图片」「Last.fm 地区」「艺术家图片来源优先级」。底层图片缓存逻辑保留，仅不再暴露路径入口。
- **mini 播放器收窄**：横屏浮条宽度收至原来的 2/3 并在整行内居中，避免过长显得松垮。
- **mini 播放器圆角**：浮条圆角上限由 32dp 放宽到 38dp，与内部直径 76dp 的圆形封面弧度一致，两段圆弧视觉连成一体。
- **mini 播放器心形收藏**：在圆形封面与上一曲之间新增心形按钮，与播放页同一套图标（实心=已收藏、空心=未收藏），收藏色沿用粉红；其余按钮与歌名、歌手随之右移。
- **mini 播放器彩虹歌词**：歌词改为彩虹渐变并带淡淡光晕；日间用较深的彩虹色保证浅底可读，夜间改用更亮的彩虹色并加强光晕，两种模式都清晰。
- **字母快速检索放大**：曲库左侧 A-Z 索引格子上限由 20dp 提到 26dp、字号由 6/9/10sp 提到 10/13/15sp，车机触摸更易点按。
- **曲库歌名字号缩小**：曲库歌名由 17sp 调整为 15sp，一屏信息密度更合理。

### 回归验证

- 编译通过；全量单元测试零失败（1020 个）。
- 车机模拟器（1920x720）实测：封面页四项已裁减；mini 播放器收窄、圆角、心形按钮、彩虹歌词（日间与夜间两种模式）均正常；字母索引与曲库歌名字号调整生效。

English changelog

### Changes

- **Cover page trimmed**: the four directory-style settings (artist cover folder, artist image cache path, artist wordmark folder, image save location) were removed together with their remove entries and confirmation dialogs; only auto-cache, Last.fm region and image source priority remain. The underlying caching logic is kept, only the path entries are no longer exposed.
- **Narrower mini player**: the landscape floating bar is now two thirds of its former width and centered in the row.
- **Matching corner radius**: the bar corner cap was raised from 32dp to 38dp so it matches the 76dp circular cover.
- **Heart favourite button**: a heart button was added between the circular cover and the previous-track button, using the same icons as the playback page (filled = favourited, outline = not), with the same pink accent; the remaining buttons, title and artist shift right accordingly.
- **Rainbow lyrics**: mini player lyrics now use a rainbow gradient with a soft glow; deeper colours for legibility on light backgrounds in day mode, brighter colours with a stronger glow at night.
- **Larger fast-index letters**: the A-Z index cell cap went from 20dp to 26dp and the font from 6/9/10sp to 10/13/15sp, easier to touch on a car head unit.
- **Smaller library titles**: library song titles reduced from 17sp to 15sp for better information density.

### Regression

- Build passes; full unit test suite passes (1020 tests).
- Verified on the 1920x720 car emulator: cover page trimmed, narrower mini player, matching corners, heart button and rainbow lyrics (day and night) all correct; fast-index letters and library title sizes adjusted as intended.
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