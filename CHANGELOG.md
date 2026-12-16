# 0.2.33

本版按车机横屏场景继续收敛：清理一批失效与低频入口，统一首页磁贴入口，并去掉图标上的多余装饰。

中文更新日志

### 变更

- **曲库搜索框**：去掉外层横向椭圆底色，与右侧排序按钮统一为无底色大命中区按钮。
- **播放队列**：移除队列面板右上角的收藏星标按钮，只保留「更多操作」。
- **音频工具下线**：播放页与列表页「更多操作」中的音频工具（格式转换 / 多音频流导出 / CUE 整轨分轨）整体裁剪，配套页面、资源、字符串与 FFmpegKit 依赖一并移除，安装包明显变小。
- **更多操作审计**：列表页「更多操作」中的「编辑标签」「歌词打轴」「评级」在车机版已无有效动作，连同其死参数一并清理。
- **分类网格列数**：移除设置项，专辑 / 流派 / 年份页固定 5 列；排序菜单样式固定为 BottomSheet（系统默认），不再提供切换。
- **首页磁贴**：移除与快捷按钮重复的「首页功能块」整条链（含功能块风格设置），首页只保留一排快捷按钮，全部磁贴（含「我喜欢」）在此统一展示，还原后不再丢失。
- **收藏改名**：收藏歌单显示名由「我喜欢的音乐」改为「我喜欢」，旧存档自动迁移。
- **首页顶栏动作根治**：删除「首页右上角操作显示与排序」设置项、数据键、渲染分支，以及随之失效的「每日随机」入口。
- **图标**：去除启动图标左侧的浅色弧线装饰，桌面 / 最近任务 / 关于页统一生效。

### 设置实测

- 在车机模拟器（car720p，1920×720 横屏）逐页核对全部设置分类：条目齐全、无失效/重复项；开关切换后偏好文件确实变化（非死控件）；0.2.33 的删除项（音频工具、分类网格列数、排序菜单样式、首页功能块、首页右上角操作）在真机均确已消失。
- 修复 4 处指向已删除功能的过时副标题文案：外观›播放页去掉"播放页样式"、外观›列表与搜索去掉"宫格列数"、外观与主页去掉"液态玻璃"、自定义分类"首页功能"改为"首页快捷按钮"。

### 回归验证

- 编译通过；全量单元测试零失败；未用字符串 0、未用资源 0、零引用访问器 0。

English changelog

### Changes

- **Library search box**: dropped the outer elliptical fill so it matches the borderless sort button on the same row.
- **Queue panel**: removed the favourite star in the queue sheet header; only the overflow menu remains.
- **Audio tools removed**: the audio tools entry (format conversion / multi-stream export / CUE split) is gone from both the player and list "more actions", together with its page, resources, strings and the FFmpegKit dependency, shrinking the APK noticeably.
- **More-actions audit**: "edit tags", "lyric timing" and "rating" in the list "more actions" no longer had any effect on the car build; they and their dead parameters were removed.
- **Category grid columns**: setting removed; album/genre/year pages are fixed at 5 columns. Sort menu style is fixed to BottomSheet (system default).
- **Home tiles**: removed the duplicate "home feature blocks" chain (including its style setting); Home keeps a single shortcut row and every tile (including "Liked") is shown there, so nothing disappears after a restore.
- **Favourites rename**: the favourites playlist display name changed from "我喜欢的音乐" to "我喜欢", with an automatic migration of old data.
- **Home top-bar actions root fix**: deleted the "home top-right actions" setting, its data keys and render branch, plus the now-dead daily-shuffle entry.
- **Icon**: removed the pale arc decoration on the left of the launcher icon; home screen, recents and About page all update.

### Settings audit

- Walked every settings category on the car emulator (car720p, 1920×720 landscape): all entries present, no dead or duplicate items; toggles write the preference file (not dead controls); every 0.2.33 removal (audio tools, category grid columns, sort menu style, home feature blocks, home top-right actions) is gone on-device.
- Fixed 4 stale sub-page subtitles that still named removed features: Appearance › Player page (drop "player style"), Appearance › Lists & search (drop "grid columns"), Appearance & home (drop "liquid glass"), Custom categories ("home features" → "home shortcuts").

### Regression

- Compile passes; full unit-test suite passes with zero failures; zero unused strings, zero unused resources, zero orphan accessors.

# 0.2.32

本版按车机专版定位做一次综合收敛，并重排 UI 与设置结构。

中文更新日志

### 变更

- **设置项合并**：播放页背景跟随主题模式，不再单独设置；背景效果固定 Apple Music；播放页样式固定 Apple Music。相关设置项与资源清理。
- **统一毛玻璃**：取消高版本专属渐进模糊/液态玻璃增强，所有 Android 版本同一套渲染。
- **收藏与喜欢**：播放页底部中间按钮改为心形收藏（空心/实心），收藏进入「喜欢」；首页新增「喜欢」磁贴，置于艺术家之前。
- **曲库筛选改搜索**：去掉曲库筛选，保留排序；排序仅歌曲名/艺术家/专辑/随机；侧边栏不再单列搜索，搜索入口移到曲库头部；搜索/排序按钮 UI 统一。
- **首页顶栏精简**：移除随机播放与设置按钮。
- **设置实查**：首页显示、列表与搜索设置逐项实证 Android 9 横屏有效性，无效项根治；未发现其它需清理项。

### 回归验证

- 编译通过；全量单元测试零失败；未用字符串 0。

English changelog

### Changes

- **Settings merged**: player background follows the theme mode; background effect and player style are fixed to Apple Music.
- **Unified glass**: removed high-API-only progressive/liquid-glass enhancements; one rendering for all Android versions.
- **Favourites**: the middle player button is now a heart (outlined/filled); favourites land in "Liked"; Home has a "Liked" tile before Artists.
- **Library filter replaced by search**: filtering removed; sorting limited to title/artist/album/random; the side-rail search entry is gone and a unified search chip sits in the library header.
- **Home top bar simplified**: removed shuffle and settings buttons.
- **Settings audit**: verified every item under Home Display and List & Search on Android 9 landscape; no further invalid items found.

### Regression

- Compile passes; full unit-test suite passes with zero failures; zero unused strings.

# 0.2.31

本版以 Android 9.0 为基底对齐视觉：修复 mini 播放器在旧系统上半透明、与背景难以区分的问题。

中文更新日志

### 修复

- **mini 播放器在 Android 9 不再透明**：此前浮条表面依赖 RenderEffect / RuntimeShader（Android 12+ 能力）绘制毛玻璃，Android 9 车机上该绘制路径失效，导致下层歌曲列表透上来、日夜间都难以与背景区分。现在车机 mini 表面改为不依赖任何高版本 API 的不透明实色（浅色纯白 / 深色蓝灰），配合原有柔和投影、描边与光晕，各 Android 版本视觉一致。
- 全量核查了其它 UI 的旧系统降级：顶栏、底部面板、导航栏歌词羽化、进度条光晕等均已有 API 判断与回退，以 Android 9 为基底对齐。

### 回归验证

- 编译通过；全量单元测试零失败；未用字符串 0。

English changelog

### Fix

- **Mini player is no longer transparent on Android 9**: its surface previously relied on RenderEffect/RuntimeShader (Android 12+) for frosted glass, which is a no-op on Android 9 car head units, letting the list bleed through in both themes. The car mini surface is now an opaque solid colour with no high-API dependency, keeping the same look on every Android version.
- Audited all other UI fallbacks for the Android 9 baseline; they already gate high-API effects correctly.

### Regression

- Compile passes; full unit-test suite passes with zero failures; zero unused strings.

# 0.2.30

本版收尾清理横屏屏蔽残留：移除死变量与过时的竖屏相关文案，让设置描述与横屏车机实际行为一致。

中文更新日志

### 变更

- **清理横屏屏蔽残留**：删除播放页样式设置中不再使用的横屏判定变量与导入；把「竖屏专属」等过时文案改为准确的横屏描述（播放页样式、横屏播放样式、封面长按预览）。设置内容与实际行为一致，无功能变化。

### 回归验证

- 编译通过；全量单元测试零失败；未用字符串 0。

English changelog

### Changes

- **Removed leftover portrait wording**: dropped the now-unused landscape guard in player-style settings and updated stale "portrait-only" strings to accurate landscape wording (player style, landscape playback style, cover long-press preview). No functional change.

### Regression

- Compile passes; full unit-test suite passes with zero failures; zero unused strings.

# 0.2.29

本版按「车机横屏专版」定位，彻底清理横屏下看不到、用不到的设置与播放页样式。

中文更新日志

### 变更

- **移除6种竖屏专属播放页样式**：沉浸歌词 / 黑胶唱片 / 扇形卡片 / 宽银幕 / 信号 / 杂志风——这些样式在横屏车机下从不渲染，连同设置项、常量、渲染分支与页面实现一并删除；播放页样式现在只有 RoadTune 与 Apple Music 两套横屏可用布局。
- **移除「平板歌曲网格列数」设置**：横屏车机曲库固定为横排三列布局，该列数设置的 UI 入口被条件屏蔽，看不到也改不了，属无效设置；列表使用的默认列数值保持不变，布局不受影响。

### 回归验证

- 编译通过；全量单元测试零失败；相关常量/字符串/页面实现复扫零残留。

English changelog

### Changes

- **Removed 6 portrait-only player styles** (immersive lyrics / vinyl / fan cards / cinemascope / signal / editorial): never rendered on landscape head units. Their settings, constants, render branches and page implementations are all gone. Only RoadTune and Apple Music layouts remain.
- **Removed the "tablet song grid columns" setting**: landscape car library is fixed to three columns and this setting was hidden and unreachable; the default column value used by the list is unchanged.

### Regression

- Compile passes; full unit-test suite passes with zero failures; no leftovers found in rescan.

# 0.2.28

本版为设置项全链路审查的实证修复：横屏车机不再允许使用错误的「车机竖屏」分辨率基准。

中文更新日志

### 修复

- **横屏车机忽略竖屏分辨率预设**：此前用户即使在横屏车机选择「车机竖屏」适配预设，仍会按 540×960 竖屏基准推导界面，导致布局比例错误。现在横屏恒定忽略该旧值、使用横屏基准，设置页也不再提供该无效选项。

### 审查结论

- 按实证驱动完成全部设置项的全链路审查（6 批、70+ 末级项）：除上述一项外，其余项均有效或已被横屏条件屏蔽，无需清理；台账见 build/settings-audit-ledger.html。

### 回归验证

- 编译通过；全量单元测试零失败。

English changelog

### Fix

- **Landscape head units ignore the portrait resolution preset**: selecting the car-portrait preset on a landscape device previously derived the UI from a 540x960 portrait baseline. Landscape now always ignores that stale value and uses the landscape baseline; the invalid option is removed from settings.

### Audit result

- Completed an evidence-driven full audit of all settings (6 batches, 70+ leaf items). Apart from the fix above, every item is either effective or already hidden on landscape; no further removals were needed.

### Regression

- Compile passes; full unit-test suite passes with zero failures.

# 0.2.27

本版按车机专版定位做进一步收敛：清理横屏无效设置、裁剪播放页冗余快捷功能、重做音乐库筛选与排序。

中文更新日志

### 变更

- **底栏入口改为左侧导航**：删除横屏车机下无效的「底栏预览 / 圆角 / 液态玻璃模糊·折射·色散」设置项，底栏样式固定为 HyperOS 4 悬浮（迷你播放器视觉不变）；保留有效的导航项排序、合并搜索、启动页、开机进入播放页。
- **裁剪播放页与更多菜单快捷功能**：移除「保持屏幕常亮 / 复制到音乐目录 / 全屏歌词 / 横屏播放 / 分享 / 定时关闭 / 变速变调」7 项，及其在快捷操作、更多菜单、设置页的入口与默认值，全仓 0 残留。
- **重做音乐库筛选与排序**：筛选改为「红心 + 歌手 + 专辑」三维组合，BottomSheet 面板带「重置 / 完成」且可随时退出，筛选态用高亮 chip 常驻显示可一键清除；排序保留列表头 + 顶栏双大按钮，支持升降序与随机。

### 回归验证

- 编译通过；全量单元测试零失败。

English changelog

### Changes

- **Bottom-bar entry becomes Left Navigation**: removed settings with no effect on a landscape head unit (dock preview / corner radius / liquid-glass blur·refraction·aberration); the mini-player style is fixed to HyperOS 4.
- **Retired 7 player shortcuts**: screen-always-on / copy to music folder / fullscreen lyrics / landscape playback / share / sleep timer / speed-pitch, with their menu, settings and default values removed.
- **Rebuilt library filter & sort**: filtering combines Favourites + Artist + Album in a dismissable BottomSheet with Reset / Done and an always-visible active chip; sorting keeps header + top-bar large buttons with direction and random.

### Regression

- Compile passes; full unit-test suite passes with zero failures.

# 0.2.26

本版精修 mini 播放器的歌词显示：三行歌词居中对齐、歌词区整体右移，并为超长歌词加入自动向左滚动适配。

中文更新日志

### 变更

- **mini 播放器歌词居中**：上一句 / 当前句 / 下一句三行歌词在歌词区内水平居中对齐，视觉更聚焦、更符合黄金比例。
- **歌词区右移**：歌词区整体向右侧移动（分界左移到 46%、右缘留白收窄），获得更多宽度容纳长歌词，给左侧曲目信息留出空间。
- **长歌词自动适配**：歌词超出歌词区宽度时自动向左滚动（marquee）露出后半句并平滑回位，确保完整可读；短歌词保持居中静止。

### 回归验证

- 编译通过；全量单元测试零失败。

English changelog

### Changes

- **Centred mini-player lyrics**: the previous / current / next lines are now horizontally centred within the lyric area for a tighter, more balanced look.
- **Lyric area shifted right**: the boundary moves to 46% and the right inset narrows, giving long lyrics more room while leaving space for track info on the left.
- **Auto-fit for long lyrics**: lyrics wider than the area scroll left (marquee) to reveal the tail and glide back, so every line stays fully readable; short lines remain centred and still.

### Regression

- Compile passes; full unit-test suite passes with zero failures.

# 0.2.25

本版聚焦车机横屏的视觉精修：修复 mini 播放器被撑成近全屏的问题，按黄金视觉比例重做浮条，并优化音乐库列表的尺寸与留白。

中文更新日志

### 修复

- **mini 播放器近全屏问题**：横屏下浮条曾被内部歌词撑到近整屏高。现固定 96dp 高度上限，做成贴底的横向浮条（宽高比约 10:1），按钮命中区上下各留约 14dp，不再溢出。
- **设置页不再显示 mini 播放器**：进入设置后浮条隐藏，避免遮挡设置项与开关。

### 变更

- **无歌词时右侧留白**：mini 播放器右侧歌词区自始至终只显示歌词，没有歌词时整块留白，不再用歌名与歌手填充。
- **歌词字号与光晕**：三行歌词从 13/17/13 调整为更协调的 14/16/14，当前行用主题色并叠加柔和光晕；日夜模式分别适配光晕强度。
- **磨砂柔边视觉**：浮条改为磨砂玻璃质感、实色不透明表面（浅色纯白 / 深色蓝灰），夜间描边亮度大幅降低、改为柔和内描边，平滑不刺眼；距底留白加大、多层柔和投影增强悬浮立体感。
- **音乐库列表更透气**：封面 56→48dp、歌名 19→17sp、副标题 15→13sp、行高 84→88dp，远距离依然清晰可辨，列表更宽松舒适。

### 回归验证

- 编译通过；单元测试失败数与既有基线一致。

English changelog

### Fixes

- **Mini player no longer fills the screen**: in landscape the floating bar was stretched to nearly full height by its lyric column. It is now capped at 96dp as a bottom-hugging horizontal pill (about 10:1), with ~14dp clearance around the 68dp touch targets.
- **No mini player on Settings**: the floating bar is hidden on settings pages so it never covers switches.

### Changes

- **Blank lyrics area when no lyrics**: the right side of the mini player only ever shows lyrics; it now stays blank instead of falling back to title/artist.
- **Lyrics sizing and glow**: the three lines move from 13/17/13 to a smoother 14/16/14; the current line uses the theme colour with a soft glow tuned separately for light and dark themes.
- **Frosted, soft-edge look**: frosted-glass surface, opaque colours (white / blue-grey), much softer edges (especially at night), a larger bottom gap and layered shadows for depth.
- **Roomier library list**: artwork 56->48dp, title 19->17sp, subtitle 15->13sp, row height 84->88dp - still legible at a distance, with a calmer list.

### Regression

- Compile passes; unit-test failures match the existing baseline.

# 0.2.24

本版是「车机专版」的又一次深度收敛：下线标签编辑器与桌面/外联模块，全面聚焦横屏车机，
并继续打磨 mini 播放器与列表交互，同时压缩安装包体积。

中文更新日志

### 变更

- **标签编辑器彻底下线**：内置标签编辑、自定义标签、批量标签编辑与「编辑歌曲标签信息」入口全部移除；
  评级相关的标签读取链路也整体删除，曲库不再解析内部评分标签。
- **桌面与外联模块裁减**：桌面小组件（紧凑/扩展）、自建桌面快捷方式、频谱可视化独立页、
  以及「接收其它应用分享/打开的音频文件直接播放」全部移除，清单、资源、字符串与依赖一并清理。
- **只面向横屏车机**：移除「使用设备」选择器，设备形态固定为车机横屏；竖屏专属布局、设置项、
  参数与资源继续清理。
- **底栏样式收敛**：默认「HyperOS 4 悬浮」底栏，裁掉「普通底栏」分支。
- **mini 播放器增强**：加强立体投影与柔和光晕、优化日夜对比，播放键加大更易点按；
  歌词改为「上一句 / 当前 / 下一句」三行左对齐上滚，整体左移更贴车机视线。
- **音乐库筛选与排序**：右上角图标入口 + 列表头带文字大按钮双入口，远距离也点得中。

### 优化

- **体积压缩**：发行包限定中英资源并精简打包元数据，剔除依赖库冗余语言与授权文件。
- **交互性能**：延续既有的列表离屏图层、手势稳定 key、后台排序等优化，滚动与切换更顺滑。

### 回归验证

- 编译与单元测试通过；单测失败仅为既有基线 2 例（与本次改动无关）。

English changelog

### Changes

- **Tag editor retired entirely**: built-in/custom tag editing, batch tag editing and the
  "edit song tag info" entry are gone; the rating tag-read chain is removed too.
- **Desktop & external modules trimmed**: home-screen widgets (compact/expanded), self-built
  desktop shortcuts, the standalone spectrum page and "open/share an audio file from another app"
  are all removed, with manifest, resources, strings and dependencies cleaned up.
- **Landscape-car only**: the device-profile selector is gone and the profile is fixed to car
  landscape; portrait-only layouts, settings, parameters and resources continue to be removed.
- **Bottom bar simplified**: the default is the HyperOS 4 floating bar; the plain bar is dropped.
- **Mini player polish**: stronger depth/shadow and soft glow, better day/night contrast, a larger
  play button; lyrics now use three left-aligned lines (previous / current / next) scrolling up,
  shifted left for the car viewing distance.
- **Library filter & sort**: both a top-bar icon and a large labelled list-header button.

### Optimization

- **Smaller package**: release build limited to Chinese/English resources with trimmed packaging
  metadata to drop redundant dependency locales and license files.
- **Interaction performance**: existing list off-screen layers, stable gesture keys and
  background sorting continue to keep scrolling smooth.

### Regression

- Compile and unit tests pass; only the 2 pre-existing baseline failures remain.

# 0.2.23

本版围绕「车机专版」定位收敛体验：修掉关于页闪退、去掉启动打扰、恢复音乐库筛选与排序，
并把评级功能整体下线。

中文更新日志

### 修复

- **关于页闪退已根治**：原页面用了 GPU 运行时着色器做磨砂玻璃、开页即联网检查更新、
  并长列表罗列开源许可。部分车机 GPU 不支持 RuntimeShader，联网在无网络时会抛异常，
  两者都会让关于页直接崩溃。现在关于页只保留三样东西：APP 名称、版本号、本机硬件信息
  （设备型号 / 系统版本 / 屏幕分辨率与密度 / 内存 / ABI），全部读自本机，不联网、
  不使用任何着色器。
- **启动不再弹窗**：移除了启动时「是否扫描本地歌单文件」与「授予所有文件访问权限」两个
  对话框及其触发逻辑。车机上车即用，不该被设置类弹窗拦住。

### 变更

- **音乐库筛选与排序归位**：右上角提供「红心筛选」与「排序」两个按钮。红心筛选点一下按
  收藏过滤、再点取消；排序保留完整的字段与升降序选择。左上角原来的评级筛选入口已移除。
- **评级功能整体下线**：播放页与列表页的「设置评分」菜单项、列表行内的星级显示、
  「评分显示为星星数」「歌单页显示星级筛选」「音乐库页显示星级筛选」三个设置项、
  五星歌曲歌单入口、评级筛选菜单与相关字符串资源全部清除。文件内的评级标签仍会被读取
  但不再有任何 UI 呈现，不影响已有曲库文件与旧备份。
- **下拉刷新改为只扫 U 盘**：在音乐库下拉刷新时，只重扫当前已挂载的 U 盘 / SD 卡；
  未插 U 盘时退回一次本地曲库增量核对。这贴合车机「插上 U 盘 → 下拉 → 立刻能播」的实际
  用法，也避免每次刷新都整机重扫。
- **启动不再自动扫描**：裁剪「冷启动自动扫描新增歌曲」与「自动扫描本地歌单文件」两个
  开关及配套确认弹窗。应用启动只从缓存载入曲库，扫描由下拉刷新或 U 盘插拔触发。
- **换形态或开智能适配时字体回到 100%**：切换「车机（横屏）/ 车机（竖屏）」或开启
  「分辨率智能适配」都会重算基准尺寸，此时字体大小自动重置为 100%，避免旧的放大比例
  叠在新基准上把界面撑出屏。
- **播放页背景默认跟随系统**：「播放页背景」的默认值从「深色」改为「跟随系统」，
  新安装与恢复出厂设置后不再强制深色。
- **日志功能补全**：日志页新增「日志抓取」开关与实时状态（抓取中 / 正在启动 / 已停止），
  开关状态持久化，开机自动恢复；开启时主界面左下角常驻一行小字「日志抓取中」，
  提醒用户当前 logcat 正被读取。日志页不再因为只是「进去看看」就常驻拉起采集进程。
- **竖屏专属标注**：播放页样式下拉的说明标注了「竖屏专属」——横屏车机只有 RoadTune 与
  Apple Music 两套布局真正生效，其余样式在横屏选了也看不到变化。
- **回归验证**：单元测试失败数与既有基线完全一致；字符串 1858 条、资源、accessors、
  setters 复扫全部零未引用；设置搜索索引重新生成（256 项）。720p 车机 AVD 实测启动无弹窗、
  logcat 无 FATAL 异常记录。

English changelog

### Fixes

- **About page crash fixed at the root**: the old screen drew a GPU runtime-shader frosted
  glass, fetched the latest release over the network on open, and listed every open-source
  license. Some head-unit GPUs do not support RuntimeShader, and the network call throws when
  the car has no connectivity — either one crashed the screen. The page now shows only the app
  name, the version and this device's hardware facts (model / Android version / resolution and
  density / RAM / ABI), all read locally with no network and no shaders.
- **No launch dialogs**: the "scan local playlist files?" and "grant all-files access" prompts
  and their triggers are gone. A car app should be usable the moment it starts.

### Changes

- **Library filter and sort restored**: the top-right corner now offers a heart filter (tap to
  show favourites, tap again to clear) and a sort menu with the full field and direction
  selection. The rating filter that used to sit at the top left is removed.
- **Rating feature retired**: the "set rating" menu entries in the player and lists, the star
  indicator inside list rows, the three rating-related settings, the five-star playlist entry,
  the rating filter menu and its strings are all gone. Rating tags inside files are still read
  but no longer surface anywhere in the UI, so existing libraries and old backups are unaffected.
- **Pull-to-refresh rescans only the USB drive**: pulling down in the library rescans just the
  mounted USB / SD volumes, falling back to an incremental local check when no drive is present.
  That matches the "plug in a drive, pull down, play" flow and avoids a full device scan.
- **No automatic scan at startup**: the "scan new songs on cold start" and "auto-scan local
  playlist files" switches and their confirmation dialog are removed. Startup only restores the
  cached library; scanning is triggered by pull-to-refresh or a USB mount.
- **Font scale resets to 100% when the profile or smart adaptation changes**: switching between
  car landscape / portrait or enabling resolution adaptation recomputes the base metrics, so the
  font scale returns to 100% instead of stacking an old zoom on the new baseline.
- **Player background now follows the system by default**: the default changed from dark to
  follow-system, so a fresh install or factory reset no longer forces the dark player page.
- **Logging completed**: the log screen gained a capture switch with a live state readout
  (capturing / starting / stopped). The switch persists and is restored on boot; while it is on,
  a small "logging" line stays in the bottom-left corner of the main UI. Opening the log screen
  no longer starts a resident collector by itself.
- **Portrait-only annotation**: the player layout picker now says it is portrait-only — in a
  landscape head unit only RoadTune and Apple Music actually render.
- **Regression status**: unit test failures match the existing baseline; string (1858 entries),
  resource, accessor and setter scans report zero unused entries; the settings search index was
  regenerated (256 destinations). On the 720p car AVD the app starts with no dialog and logcat
  records no FATAL exception.
# 0.2.22

本版做一次**滑动与手势性能优化**：逐项定位「滑动卡顿、手势不顺畅」的根因并根治，
同时降低列表滚动途中的内存占用与 CPU 调用量。

中文更新日志

### 变更

- **消除每帧的整列表双遍渲染**：曲库每一行都挂了三个「布局变形」图层（封面 / 标题 / 副标题），
  而图层的离屏录制在非捏合切换时也会执行，等于整个可见列表每帧渲染两遍。现在只在捏合
  过渡期间录制离屏图层，平时直接绘制，等效视觉下省掉一半绘制量。
- **消除滚动时的整表重组**：变形图层登记表原本是快照状态表，歌曲行进出视口时的增删会让
  整个曲库页面的组合作用域失效。改为普通表 + 版本号，组合期只在捏合过渡期间读取，
  滚动时不再触发全表重组。
- **切断封面缓存清空的全局广播**：每次应用回到前台都会清空封面缓存，而每个可见行都订阅了
  这个全局计数器，导致清缓存后全列表重组并**重新解码所有可见封面**。现在列表行不再订阅
  该计数器：已显示的封面保持不变，新进入视口的行自行重新解析。
- **每行只做一次元数据读取**：原先每行有两个独立协程分别读音质与评分，合并为一次；
  并新增并发限流，避免滑动时几十个文件读取同时争抢磁盘。列表只显示音质标签，
  因此不再计算 ReplayGain（那是播放页才需要的）。
- **跑马灯改为有限循环**：标题与副标题的滚动动画此前是无限循环，每一行都常驻一个动画，
  即使列表静止也在逐帧重绘。现改为 20 次后停止。
- **手势不再被重组打断**：五处手势把回调 lambda 当作 pointerInput 的 key，回调每次重组都是
  新对象，导致手势在重组瞬间被重启——双击、长按、歌词点按与拖动因此经常失灵。
  改为稳定 key + `rememberUpdatedState`。
- **选择模式不再与列表滚动抢手势**：进入多选后列表滚动与拖选同时开启，两者互相抢占，
  拖动时列表会顿挫。现在多选期间关闭列表滚动，与最近播放页的行为保持一致。
- **减少每帧的字符串分配**：曲库身份键每次调用都会新建一个字符串，每行要调用五到六次，
  滚动时每帧都在分配。现在整张表只解析一次，每行复用。
- **降低缓存锁竞争与状态通知**：封面内存缓存去掉了一层多余同步；变形图层的边界改为普通字段，
  避免每次布局变化都发出状态通知。
- **顺带清理一处横屏无效设置**：车机横屏形态下曲库固定为横排三列，「平板歌曲网格列数」
  永远不生效，现按形态隐藏（与播放页样式的处理一致）。
- **回归验证**：单元测试失败数与既有基线完全一致；accessors / setters / 字符串 / 资源复扫
  零未引用。720p 车机 AVD 上以相同流程交替测量两个版本：卡顿帧 374 → 221（−41%），
  UI 线程慢帧 23 → 16（−30%），高延迟输入 350 → 222（−37%），帧耗时 50 分位 22ms → 19ms。

English changelog

### Changes

- **Removed the per-frame double render of the whole list**: every library row carried three
  layout-morph layers (cover / title / subtitle), and the offscreen recording ran even when no
  pinch transition was active, so the entire visible list was rendered twice per frame. The
  layer is now only recorded during a pinch transition; otherwise the row draws straight to
  the canvas, halving the rendering work for an identical result.
- **Removed the full-list recomposition while scrolling**: the morph layer registry was a
  snapshot-state map, so adding or removing a row as it entered or left the viewport
  invalidated the whole library screen. It is now a plain map plus a version counter, and the
  screen only reads it while a pinch transition is running.
- **Cut the global broadcast from the artwork cache clear**: returning to the app clears the
  artwork cache, and every visible row subscribed to that counter, so the clear recomposed the
  whole library and **re-decoded every visible cover**. Rows no longer subscribe: the cover
  already on screen stays put, and rows that scroll in later resolve on their own.
- **One metadata read per row**: the quality info and the rating were loaded by two separate
  coroutines; they are now a single read with a concurrency limit, so scrolling no longer
  starts dozens of file reads at once. The list only shows the quality tag, so it no longer
  computes ReplayGain (the player page is what needs that).
- **Bounded marquee**: the title and subtitle scroll animations looped forever, keeping a
  per-row animation alive and repainting every frame even when the list was idle. They now
  stop after 20 loops.
- **Gestures are no longer cancelled by recomposition**: five gesture sites keyed their
  `pointerInput` on a callback lambda, which is a new object on every recomposition, so the
  gesture restarted the moment anything recomposed — double taps, long presses, lyric taps and
  drags were frequently dropped. The key is now stable and the newest callback is delivered
  through `rememberUpdatedState`.
- **Selection no longer competes with scrolling**: with multi-select enabled, list scrolling and
  drag-select were both live and fought over the pointer, making dragging stutter. Scrolling is
  now disabled while selecting, matching the recent-playback screen.
- **Fewer allocations per frame**: the playlist identity key built a fresh string on every call
  and each row called it five or six times, so scrolling allocated constantly. It is now
  resolved once for the whole list and reused per row.
- **Less lock contention and state churn**: the artwork memory cache lost a redundant lock layer,
  and the morph layer bounds became a plain field so a layout change no longer emits a state
  notification.
- **Removed a setting that could never apply**: the landscape car profile fixes the library to
  three columns, so the cover-grid column count had no effect there; it is now hidden in that
  profile, matching how the player layouts are handled.
- **Regression status**: unit test failures match the existing baseline exactly; accessor /
  setter / string / resource scans report zero unused entries. On the 720p car AVD both
  versions were measured with the same flow in alternation: janky frames 374 → 221 (−41%),
  slow UI-thread frames 23 → 16 (−30%), high input latency 350 → 222 (−37%), and the 50th
  percentile frame time dropped from 22ms to 19ms.
# 0.2.21

本版做一次**车机无用功能的全链路审查与根治**：逐项判定「在车机上是否真的生效」，
把无效的选项、链路与资源一并清除，不留残留。同时对全局做了一次设置项与菜单项的
完整盘点，确认没有同类问题。

中文更新日志

### 变更

- **投屏（DLNA 投放设备）整链清除**：车机自己就是最终播放设备，把音频投到局域网
  另一台设备对车机毫无意义。删除投放设备页（`CastingDeviceActivity`）、DLNA 设备
  发现与投放（`DlnaCastManager`）、本地媒体服务器（`LocalCastMediaServer`）及其
  单测；连带删除只服务于 DLNA 的 `ACCESS_LOCAL_NETWORK` 与
  `CHANGE_WIFI_MULTICAST_STATE` 权限、首启的本地网络权限申请流程与对应存储键。
  播放页与封面页的该入口改为直接调起系统音频输出切换器（蓝牙 / 米播），
  这项车机仍然需要的能力完整保留。
- **播放页样式按车机形态过滤**：八种播放页布局里只有 RoadTune 与 Apple Music 在
  横屏宽屏下有对应实现，其余六种（沉浸歌词 / 黑胶唱机 / 卡片扇形 / 胶卷 / 电波 /
  杂志）在横屏车机上选了也看不到任何变化。设置页改为按当前车机形态提供选项：
  横屏只列出真正生效的两项，竖屏仍保留全部八项，竖屏有效功能不受影响。
- **横屏播放样式只留两项**：「默认横屏播放样式」删除「经典分栏」与「封面时钟」，
  保留「平板/大屏自适应播放页」与「CoverFlow 封面墙」。连同两个样式的实现文件、
  渲染分支、设置项、存储键与只服务于封面时钟的电量图标一并清除。
- **时钟页面取色清除**：该设置只被封面时钟消费，随封面时钟下线后成为死设置，
  连同存储键、归一化函数、数据访问接口、设置行与搜索索引条目一并删除。
- **两个点了没反应的菜单项清除**：「网络播放音质」（远程曲库已下线）与
  「在线匹配歌词」（在线歌词投递已下线）在播放页没有渲染分支，设置页却仍能选入，
  选中后不显示任何内容。连同常量、设置目录、图标映射与快捷栏特殊放行一并删除。
- **下载菜单文案对齐实际行为**：该操作是把歌曲复制到音乐目录，文案从「下载歌曲到本地」
  改为「复制到音乐目录」。
- **全局盘点**：330 个设置键逐一核对，全部有真实消费端；播放页 25 项与列表页 15 项
  菜单逐一核对，除上述两项外全部有渲染分支。字符串与资源复扫零未引用。
- **回归验证**：单元测试失败数与既有基线完全一致；720p 车机 AVD 实测：横屏形态下
  播放页样式只剩两项、横屏播放样式只剩两项、时钟页面取色已消失，竖屏形态下
  播放页样式仍为完整八项。

English changelog

### Changes

- **Casting (DLNA) removed end to end**: a head unit is already the final playback
  device, so pushing audio to another device on the LAN is meaningless in a car. The
  cast-device page (`CastingDeviceActivity`), DLNA discovery and playback
  (`DlnaCastManager`), the local media server (`LocalCastMediaServer`) and its test
  are gone, together with the DLNA-only `ACCESS_LOCAL_NETWORK` and
  `CHANGE_WIFI_MULTICAST_STATE` permissions, the first-launch local-network permission
  flow and its stored key. The player and cover page entry now opens the system audio
  output switcher (Bluetooth / car audio) directly, so that capability — which a car
  does need — is fully preserved.
- **Player layouts filtered by car profile**: of the eight player layouts only RoadTune
  and Apple Music have an implementation in the wide landscape layout; the other six
  (immersive lyrics, vinyl turntable, fan cards, film strip, radio wave, editorial)
  produce no visible change in a landscape head unit. The settings page now offers
  what actually works: two entries in landscape, all eight in portrait, so the
  working portrait layouts are not taken away.
- **Landscape player styles reduced to two**: "Classic split" and "Cover clock" were
  removed from the landscape style picker, keeping "tablet / wide-screen adaptive" and
  "CoverFlow". Their implementation files, render branches, settings entry, storage
  keys and the battery icons that only served the cover clock are all gone.
- **Clock color picking removed**: it was consumed only by the cover clock, so it became
  a dead setting once that layout was dropped. The storage key, normalizer, data
  access API, settings row and search index entry were removed with it.
- **Two menu entries that did nothing removed**: "Network playback quality" (the
  remote library is gone) and "Match lyrics online" (online lyric delivery is gone)
  had no render branch in the player yet were still selectable from the settings, so
  choosing them showed nothing. Their ids, catalog entries, icon mappings and shortcut
  special case are gone.
- **Download menu wording matches the behavior**: the action copies the song into the
  music folder, so the label changed from "download song locally" to "copy to music
  folder".
- **Full sweep**: all 330 setting keys were checked and every one has a real consumer;
  all 25 player and 15 list menu entries have a render branch apart from the two above.
  String and resource scans report zero unused entries.
- **Regression status**: unit test failures match the existing baseline exactly. On the
  720p car AVD the landscape profile shows only two player layouts and two landscape
  styles with the clock color option gone, while the portrait profile keeps all eight
  player layouts.
# 0.2.20

本版把应用更名为 **RoadTune** 并换上全新图标：teal 渐变背景 + 金色音符的 adaptive icon。
同时把「应用图标变体」机制整体拆除，桌面只保留唯一入口；并对全 APP 做了一轮功能链
审查，清理掉已经失效或无入口的死代码。

中文更新日志

### 变更

- **应用更名 RoadTune**：`app_name` 与关于页 `about_app_name` 均改为 RoadTune；
  通知 ticker、任务卡片等动态取 `R.string.app_name` 的位置自动跟随。
- **全新默认图标**：新增 `ic_launcher_background`（teal 线性渐变）与
  `ic_launcher_foreground`（金色音符）矢量，`mipmap-anydpi` 与 `mipmap-anydpi-v26`
  的 `ic_launcher` / `ic_launcher_round` 统一改指新前后景；删除旧的用户自选图标资源
  （`ic_launcher_user_foreground`、`launcher_user_icon` 日夜两份）。
- **拆除图标变体机制**：删除 Anime / Loli / Traditional 三个桌面 alias 与对应 mipmap、
  drawable、webp、png 资源（含 `ic_launcher_bg_*` 六份备选背景与孤儿 `monochrome.png`）；
  `AppIconManager` 精简为通知小图标 + 任务图标两个职责，`selectedIconRes`、
  `apply()` 等切换逻辑删除；`SettingsManager` 删除 `KEY_APP_ICON_STYLE` 与三个样式常量
  （历史备份里的旧值经 `normalize` 一律归一为 default，恢复链不中断）；
  设置页「应用图标」选择器与搜索索引条目整体移除。
- **保留升级桥**：`DefaultLauncherAlias` 为唯一桌面入口；`BlackHairLauncherAlias`
  继续以禁用状态留在 Manifest 中，让老版本的桌面快捷方式在升级后仍可解析到默认图标。
- **全 APP 功能链审查与清理**：对导航跳转、设置项语义、UI 按钮功能链与残留命名
四个方向做了逐项审查，并实测评级链路的写入与筛选，清理掉以下失效项：
  - **曲库来源设置锁死**：`normalizeLibrarySource` 恒归一为「本地」，写入端的
    `setLibrarySource` 永不可能生效；读取端此前不归一化，旧备份里的 netease 等旧来源值
    恢复后会真的激活已下线的分支。现在读取时一并归一化，历史值不再复活死分支；
    随之删除 7 个已下线来源常量、5 处永假的 netease 判断分支、设置页已无入口的
    「音乐来源」搜索索引条目，以及首页长按标题弹出的单选项来源菜单。
  - **死路由**：`Screen.LibraryAnalysisBucket`（`library_analysis_bucket/{kind}/{label}`）
    全工程零入口，桶明细实际走页内状态，路由对象、NavHost 注册与两处匹配分支一并删除。
  - **遗留 intent-filter**：Manifest 中 `com.halcyon.action.SHORTCUT` 无任何生产者或
    action 判断（自建快捷方式走 `ACTION_VIEW` + extra），删除该 filter；
    `halcyon` VIEW filter 中只写 scheme 不带 host 的冗余 `<data>` 一并移除。
  - **歌词字体导入项无法重新选中**：导入的字体项 `onClick` 为空壳，切到其他字体后
    永远无法再选中它；补上 `applyFont` 调用与选中态回显。
  - **无锚点的高亮键**：`monet_color` / `widget_safe` / `desktop_shortcuts`
    三个搜索高亮键全工程无对应设置项，删除。
  - **RoadTune 文案收尾**：12 处用户可见的「Halcyon」文案（扫描提示、日志分享、关于页、
    均衡器、标签编辑器、播放页样式名等）统一改为 RoadTune；关于页与更新页的硬编码标题
    同步更新；README 双语自称改为 RoadTune（指向上游仓库与致谢的上游名称保留）。
    磁盘导出目录（`Music/Halcyon`、`Pictures/Halcyon`）保持原样，避免与代码实际
    写入路径不符、也让老用户已导出的文件继续可见。
- **回归验证**：单元测试失败数与既有基线完全一致（卡拉 OK 渲染菜单 2 项、频谱选择器 1 项）；
accessors / setters / 字符串 / 资源复扫零未引用；
720p 车机 AVD 实测：桌面应用列表显示 RoadTune 名称与新图标、唯一入口，
设置页外观各子页无「应用图标」项，升级提示弹窗、主界面、外观设置均正常；
设置搜索「EQ」可命中并跳转均衡器页，评级筛选菜单七项齐全，曲库统计页入口与桶明细正常。

English changelog

### Changes

- **Renamed the app to RoadTune**: `app_name` and the About page's `about_app_name` now read
  RoadTune; every dynamic consumer of `R.string.app_name` (notification ticker, task cards)
  follows automatically.
- **New default icon**: added the `ic_launcher_background` (teal linear gradient) and
  `ic_launcher_foreground` (golden music note) vectors; `ic_launcher` / `ic_launcher_round`
  in both `mipmap-anydpi` and `mipmap-anydpi-v26` now reference them. The old user-picked icon
  resources (`ic_launcher_user_foreground`, both `launcher_user_icon` values) are removed.
- **Removed the icon-variant mechanism**: deleted the Anime / Loli / Traditional launcher
  aliases together with their mipmap, drawable, webp and png resources (including the six
  `ic_launcher_bg_*` spare backgrounds and the orphaned `monochrome.png`). `AppIconManager`
  is reduced to its notification-icon and task-icon duties; `selectedIconRes`, `apply()` and
  the switching logic are gone. `SettingsManager` drops `KEY_APP_ICON_STYLE` and the three
  style constants — legacy values in old backups are normalized to `default` so the restore
  chain stays intact. The settings-page icon picker and its search-index entry are removed.
- **Upgrade bridge kept**: `DefaultLauncherAlias` is the single launcher entry;
  `BlackHairLauncherAlias` stays disabled in the manifest so shortcuts pinned by older
  releases still resolve to the default icon after an upgrade.
- **Full-app feature-chain audit and cleanup**: navigation/routing, setting semantics, UI button
  chains and residual naming were audited item by item, and the rating write/read/filter chain
  was verified end to end on a device. The dead parts found and removed:
  - **Library-source setting was permanently locked**: `normalizeLibrarySource` always returns
    "local", so the write-side `setLibrarySource` could never take effect; the read side did
    not normalize either, so legacy backup values such as netease could revive the already
    removed branches after a restore. Reads now normalize as well, so old values no longer
    resurrect dead code. Along with that: 7 retired source constants, 5 always-false netease
    branches, the "music source" search-index entry that no longer had a UI row, and the
    single-option library-source popup on the home screen title.
  - **Dead route**: `Screen.LibraryAnalysisBucket` (`library_analysis_bucket/{kind}/{label}`)
    had zero entry points; bucket details render through in-page state, so the route object,
    its NavHost registration and two matching branches are gone.
  - **Legacy intent-filter**: the manifest's `com.halcyon.action.SHORTCUT` filter had no
    producer and no action check (in-app shortcuts use `ACTION_VIEW` plus an extra), so it
    was removed, together with the redundant scheme-only `<data>` line in the `halcyon`
    VIEW filter.
  - **Imported lyric fonts could not be re-selected**: their `onClick` was an empty shell,
    so after switching to another font the imported one could never be picked again; it now
    calls `applyFont` and reflects the selected state.
  - **Highlight keys without anchors**: `monet_color`, `widget_safe` and `desktop_shortcuts`
    had no matching settings anywhere and were removed.
  - **RoadTune copy cleanup**: 12 user-visible "Halcyon" strings (scan prompt, log sharing,
    about page, equalizer, tag editor, player page style name, ...) now read RoadTune; the
    hardcoded titles on the about and update pages were updated too, and both READMEs now
    call the app RoadTune (upstream repository and attribution names are kept). The on-disk
    export folders (`Music/Halcyon`, `Pictures/Halcyon`) stay as they are so the copy keeps
    matching the real write paths and previously exported files remain reachable.
- **Regression status**: unit test failures match the existing baseline exactly (2 karaoke
  rendering menu cases, 1 spectrum picker case). Accessor / setter / string / resource scans
  report zero unused entries. On the 720p car AVD the app list shows the RoadTune name and
  the new icon as the single entry, no "app icon" row remains in any appearance sub-page,
  and the upgrade notice, home screen and appearance settings all work; searching "EQ" in
  settings still matches and jumps to the equalizer, the rating filter menu keeps all seven
  entries, and the library analytics page and its bucket detail still open correctly.

# 0.2.19

本版把「手机形态」从代码里整体摘除：车机版从不运行在手机上，手机专属的布局分支、参数表、
设置项与文案只会在测试和静态分析里制造假分支。设备形态从此只有「车机（竖屏）」与
「车机（横屏）」两档，竖屏车机的底栏布局原样保留。

中文更新日志

### 变更

- **设备形态摘除「手机」档**：`DeviceProfile` 枚举只剩 `CAR_PORTRAIT` / `CAR_LANDSCAPE`，
  参数表、预设解析、兼容性回退与显示框架默认值同步收敛；旧安装若持久化过 `display_device=phone`，
  启动时自动回退到「车机（竖屏）」。设置页「使用设备」选择器从此只有两项，
  「手机」条目与对应文案一并删除。
- **全量清理 isCar 分支**：19 个文件里的 `if (isCar)` 双分支按「恒为车机」化简为单一车机值——
  索引条贴左缘、列表尾部留白 44dp、抓取区 40dp 贴右缘等车机行为成为唯一路径；
  曲库网格列数固定走 tablet 档（5～8 列），删除手机列数存储键 `KEY_LIBRARY_SONG_GRID_COLUMNS_PHONE`、
  对应设置 UI 与文案；`EllaAppScreen` 不再判定「平板设备」，导航栏恒走 `useNavigationRail(tablet = true)`。
- **mini 播放器歌词第二行内容**：浮条中线右侧的两行歌词区第二行改为显示「下一句歌词」，
  无下一句时该行留空；如需改回翻译显示，只需调整一行取值来源。
- **顺手清理**：删除唯一未引用字符串 `settings_library_song_grid_columns_phone` 与 4 个
  无引用的星形评分图标（`ic_kid_star`、`ic_rating_star_fill/half/outline`）和遗留的 `ic_fullscreen`；
  设置搜索索引重新生成，字符串与资源复扫均为零未引用。
- **修复 ScrollIndicatorInteractionTest**：设备形态恒为车机后，滚动条抓取区固定 40dp 贴右缘，
  测试用例的行尾留白同步改用车机值 44dp，拖动滑块到底后尾部按钮可点击的断言恢复通过。
- **回归验证**：1080 个单元测试中 3 个失败，与 0.2.18 发版前基线完全一致
  （卡拉 OK 渲染菜单 2 项、频谱选择器 1 项，均为 DataStore 多实例隔离类的既有环境性失败），
  与本次改动无关。720p 车机 AVD 实测横屏（左侧导航栏 + 曲库 + mini 播放器新布局）与
  竖屏（底部大按钮导航 + 曲库列表 + 竖屏播放页）均正常。

English changelog

### Changes

- **Removed the "Phone" device profile**: `DeviceProfile` now only contains `CAR_PORTRAIT` and
  `CAR_LANDSCAPE`; the metrics table, preset resolution, compatibility fallback and display-frame
  defaults follow. Installations that persisted `display_device=phone` fall back to
  "Car (portrait)" on startup. The "Using device" picker now offers exactly two entries and the
  phone entry plus its copy are gone.
- **Collapsed every isCar branch across 19 files** to the single car value: index bar on the left
  edge, 44dp list-end padding, 40dp edge-hugging scroll grip and the other car behaviors are now
  the only path. The library grid columns always use the tablet range (5–8); the phone column key
  `KEY_LIBRARY_SONG_GRID_COLUMNS_PHONE`, its settings UI and copy are removed. `EllaAppScreen` no
  longer detects a "tablet device" and always uses `useNavigationRail(tablet = true)`.
- **Mini player second lyric line**: the area right of the floating bar's midline now shows the
  next lyric line on its second row; it stays empty when there is no next line. Switching back to
  the translation is a one-line change of the value source.
- **Housekeeping**: deleted the only unused string `settings_library_song_grid_columns_phone`,
  four unreferenced star rating icons (`ic_kid_star`, `ic_rating_star_fill/half/outline`) and the
  leftover `ic_fullscreen`; the settings search index was regenerated and both the string and the
  resource scans report zero unused entries.
- **Fixed ScrollIndicatorInteractionTest**: with the car profile as the only profile the scroll
  grip is a fixed 40dp strip on the right edge, so the test's row-end padding now uses the car
  value 44dp and the trailing-button-clickable assertion passes again.
- **Regression status**: 3 of 1080 unit tests fail, identical to the pre-0.2.18 baseline
  (2 karaoke rendering menu cases, 1 spectrum picker case — all pre-existing DataStore isolation
  environment failures, unrelated to this change). On the 720p car AVD, landscape (left navigation
  rail + library + new mini player layout) and portrait (bottom large-button navigation + library
  list + portrait player page) all render correctly.

# 0.2.18

车机版继续做「无效入口清理」：把「底栏入口」「底栏样式」两个页面逐项复核了一遍，
裁掉音乐库右上角的「音质与格式筛选」，并把首页右上角的「音乐与回忆」整条功能链连根拔除——
不留入口、不留死代码、不留失效的设置项与字符串资源。

中文更新日志

### 变更

- **「底栏入口」逐项复核，裁掉唯一无条件失效的「搜索范围」**：该下拉只有「本地」一个选项，
  读出来之后从未被任何代码使用，属于纯粹摆设。设置项、读取器、存储键、备份恢复项与文案一并移除；
  同页其余项目（导航栏预览、底栏圆角、液态玻璃参数、底栏启动项、启动时直接打开播放页、
  合并搜索、底栏入口条目选择）在竖屏底栏与 mini 播放器上都真实生效，全部保留。
- **「底栏样式」逐项复核，确认四种样式均有实效**：横屏车机始终使用左侧导航栏、底栏根本不渲染；
  但在竖屏车机与 mini 播放器上，「普通底栏」「iOS 悬浮（高斯模糊）」「iOS 悬浮（液态玻璃）」
  「HyperOS 4 悬浮」四种样式渲染结果各不相同，液态玻璃参数在 Android 12 及以上才会走 RenderEffect，
  Android 9 车机统一降级为高斯模糊。据此保留全部样式与参数，不做裁剪。
- **裁掉音乐库右上角「音质与格式筛选」**：整块筛选面板（重复歌曲开关、音质筹码、格式筹码）移除，
  筛选管线收敛为「音乐评级筛选 + 搜索」两项；相关模型、图标、四个测试文件一并删除。
- **首页右上角「音乐与回忆」整链下线**：顶栏入口、回忆总览页、排行榜页、概览与历史卡片全部移除；
  顺着依赖继续清掉了没有任何入口的「听歌日历」孤儿页面，以及月度播放报告、品味画像、
  排行榜时间范围与条数设置——连带 analytics_card_config 存储键与备份恢复项一并清理。
  「音乐库分析」与「最近播放」各有独立入口，属于另外的功能，原样保留。
- **深度清理，不留残留**：删除 36 个已无引用方的顶层声明、6 个失效测试、84 条字符串资源与
  18 个无引用图标；设置搜索索引已重新生成，字符串资源复扫为零未引用。
- **全量失效审查，六个维度逐项扫过并清干净**：设置项（存储键 ↔ 访问器 ↔ 备份恢复项）、
  导航路由（37 条路由逐条验证可达）、设置搜索索引（66 个跳转锚点逐个验证有落点）、
  清单组件与桌面快捷方式、操作菜单 ID（65 个菜单项逐个验证既有渲染也有处理）、
  文件级与类成员级零引用代码。审查结论：路由、搜索锚点、操作菜单、快捷方式全部有效，
  真正失效的只有 7 处界面（分类详情项、通用卡片、网易歌手选择器、歌单搜索区 ×2、
  备份格式对话框、玻璃下拉偏好）、3 个存储键（下载位置、文件夹歌单、文件夹歌单排序）、
  2 个设置访问器、2 个公开方法（播放历史删除的两层重复实现）以及 12 条随之失效的文案，一并清空。
- **评级链路补上关联测试，确认真的通**：新增 SongRatingTagRoundTripTest，5 个用例把
  「写入标签 → 读回星级 → 库筛选消费」三段联立验证：写 1～5 星分别落成 RATING=20/40/60/80/100，
  读回仍是 1～5 星，清零写 0 读回即「未评级」，第三方写入的 0-5、0-100、POPM 三种形态
  也能归一到同一星级区间，读回值正好就是库筛选 matches() 消费的值。为此把读侧的星级换算
  从内联代码抽成 lyrico-audiotag 的公共 AudioTagRating，写读两侧共用同一份规则，杜绝再次跑偏。
- **音乐评级筛选复核后确认有效，予以保留**：评级筛选有完整的档位模型与独立菜单组件，
  真实作用于音乐库列表，播放列表详情页复用同一套逻辑，评分数据落在歌曲标签上并有读写通路与单元测试，
  音乐库里还配有独立开关——不存在失效问题，因此不做裁剪。
- **mini 播放器车机形态重排**：删除浮条最左侧的「打开播放页」全屏按钮（打开播放页仍可上滑手势与
  点击封面进入），圆形封面移到浮条最左；歌名与歌手两行左对齐、紧贴传输按钮；浮条中线右侧改为
  两行歌词区，右对齐并随歌词滚动，无歌词时回退显示歌手。随之清理失效的 ic_fullscreen 图标与
  「打开播放页」文案。
- **回归验证**：1058 个单元测试中 3 个失败，均为本次改动前就已存在的失败
  （卡拉 OK 渲染菜单 2 项、频谱选择器 1 项），已用改动前的基线提交逐一比对确认与本次改动无关。

English changelog

### Changes

- **Audited "Bottom bar entries" and removed its only unconditionally dead option, "Search scope"**:
  the dropdown offered a single "Local" entry that nothing ever read. The setting, its accessor, the
  storage key, the backup restore entry and the copy are all gone. Every other entry on that page
  (navigation preview, corner radius, liquid-glass parameters, launch items, open the player on
  startup, merge search, bottom-bar entry order) really takes effect on the portrait bottom bar and
  the mini player, so all of them stay.
- **Audited "Bottom bar style" and confirmed all four styles are meaningful**: a landscape car screen
  always uses the left navigation rail and the bottom bar is never rendered there; but on a portrait
  car screen and inside the mini player the four styles (plain, iOS floating blur, iOS floating liquid
  glass and HyperOS 4 floating) render differently. The liquid-glass parameters only reach RenderEffect
  on Android 12+, and Android 9 car head units fall back to the blur. Everything is therefore kept.
- **Removed the "Quality and format" filter from the top-right of the music library**: the whole filter
  panel (duplicate-songs switch, quality chips and format chips) is removed and the filter pipeline is
  narrowed down to "rating filter + search". The model, the icon and four test files go with it.
- **Removed the whole "Music and memories" chain from the top-right of the home screen**: the top-bar
  entry, the memories overview, the ranking page and the overview/history cards are gone. Following the
  dependencies, the orphan "listening calendar" screen that had no entry point at all is removed too,
  together with the monthly listening report, the taste profile, the ranking range and row-count
  settings, and the analytics_card_config storage key with its backup restore entry. "Library analysis"
  and "Recently played" have their own entries and stay untouched.
- **Deep cleanup with nothing left behind**: 36 top-level declarations without any reader, 6 dead
  tests, 84 string resources and 18 unreferenced icons are removed; the settings search index is
  regenerated and a rescan finds zero unused strings.
- **Full dead-feature audit across six dimensions, with everything found removed**: preference keys
  (storage key ↔ accessor ↔ backup restore entry), navigation routes (all 37 routes checked for
  reachability), the settings search index (all 66 jump anchors checked for a landing spot), manifest
  components and launcher shortcuts, action-menu ids (all 65 items checked for both rendering and
  handling) and zero-reference code at file and class-member level. Verdict: routes, search anchors,
  action menus and shortcuts are all sound. What was genuinely dead: 7 UI pieces (the category detail
  row, the generic surface card, the NetEase artist picker, two playlist search sections, the backup
  format dialog and the glass dropdown preference), 3 storage keys (download location, folder
  playlists, folder playlist order), 2 preference accessors, 2 public methods (two layered copies of
  the playback-history delete) and the 12 strings that went dead with them.
- **The rating chain now has an association test that proves it really works**: the new
  SongRatingTagRoundTripTest links the three stages — write the tag, read the stars back, and feed
  the result to the library filter. Writing 1-5 stars lands as RATING=20/40/60/80/100 and reads back
  as 1-5 stars, clearing writes 0 and reads back as unrated, and the 0-5, 0-100 and POPM shapes other
  taggers use all normalise into the same star range; the value read back is exactly the value the
  library filter consumes. To make that possible the read-side star conversion was pulled out of its
  inline code into a shared public AudioTagRating in lyrico-audiotag, so writer and reader now obey one
  single rule and cannot drift apart again.
- **The music rating filter was verified to work and is kept**: it has a complete rating-bucket model
  and its own menu component, it really filters the library list, the playlist detail screen reuses the
  same logic, the rating lives in the song tags with a working read/write path and unit tests, and the
  music library even ships a dedicated switch — so it is not dead and is not removed.
- **Car-profile mini player relayout**: the "open player" fullscreen button at the far left of the
  capsule is removed (the player page still opens via the swipe-up gesture and by tapping the cover),
  the round cover moves to the far left; song title and artist sit in two left-aligned lines right
  next to the transport buttons; the right half beyond the capsule's midline becomes a two-line lyric
  area, right-aligned and scrolling with the lyrics, falling back to the artist when no lyrics exist.
  The now-dead ic_fullscreen icon and the "open player" string are removed with it.
- **Regression check**: 3 of the 1058 unit tests fail, and all three already failed before this batch
  (two karaoke render-menu cases, one spectrum picker case). Each was re-run against the pre-change
  baseline commit to confirm they are unrelated to this work.

# 0.2.17

车机版做了一次彻底的「设置瘦身」：下线四组已经没有价值的设置项，并对全部设置项做了逐条
失效分析——凡是「设了也不会生效」的，要么接回真正的实现，要么连同代码、存储键、备份项、
字符串资源一起清理干净。

中文更新日志

### 变更

- **裁减「系统栏与启动动画 → 开屏海报」**：设置项、启动海报状态与遮罩、焦点调度、存储键、
  备份恢复项、搜索条目与相关文案一并移除，启动流程回到直接进入首页。
- **裁减「背景与效果 → 流光效果 / 播放页自定义背景」**：关于页的流光渲染（着色器、配色与
  版本探测）整体下线，「流光效果」设置项一并移除；播放页自定义背景组件、裁剪入口、播放器层
  对应参数、存储键与备份项同样移除。
- **裁减「播放页 → HI-Res 封面标识 / 点击媒体通知进入播放页」**：HI-Res 标识徽标、判定逻辑、
  位图资源，以及媒体通知的「点击进入播放页」开关与对应 Intent 通路一并移除；媒体通知点击
  现在固定为只打开应用。
- **裁减「首页自定义 → 首页展示图片」**：首页壁纸卡片与相关状态、存储键、备份项一并移除。
- **设置项全量失效分析**：逐条核对全部设置项的读取方，识别出 22 个「零读取方」的死访问器，
  以及「无缝播放」（底层播放器无对应开关）、「歌词字体斜体」（被强制复位）、「字体应用到桌面歌词」
  （桌面悬浮歌词已下线）等设了也不生效的开关，能修的接回实现，不能修的全部清理。
- **裁掉 31 项「车机版没有入口」的设置，连功能一起下线**：逐项复核后发现一批设置在车机界面里没有对应入口，
  用户既改不到、也不该留着一段死代码。这些项连同专属实现一起移除：桌面小组件安全布局、
  最近任务图标跟随系统主题、播放页封面圆角、顶栏模糊、首页磁贴自定义、文件夹歌单排序、
  桌面快捷方式的自定义顺序与标签、低音增强与环绕声 DSP、U 盘目录的批量写入入口、
  底栏毛玻璃那处从不生效的写入方法。
- **AI 解读与 AI 对话整体下线**：供应商配置、歌曲解读、库内对话助手、AI 聊天界面与对应的备份载荷全部移除；
  操作菜单里的「AI 解读歌曲」与首页右上角的「Ella 听歌助手」入口一并清掉，不再留下点了没反应的按钮。
- **ColorOS / OPPO 锁屏歌词整体下线**：锁屏歌词载荷、发布策略与翻译动作策略一并移除。
- **WebDAV 作为音乐库来源下线**：服务器地址、账号与自定义请求头配置移除；WebDAV 自动备份改用
  自己独立的凭据，备份功能不受影响。
- **深度清理，不留残留**：复扫全部设置项的访问器与写入方法，做到零个零引用访问器、零个从未被调用的
  写入方法、零条未引用字符串；历史迁移仍然需要的键（如首页磁贴顺序）保留声明与备份恢复项，
  旧备份里的旧键名继续按各自的历史类型归类——已下线的 AI 键仍归在「AI 配置及对话」，
  不会被混进个性化设置。
- **冗余代码清理**：删除已无调用方的启动器图标存储模块、自定义图片持久化工具与外观图片选择器；
  备份归档不再打包自定义启动器图标；移除随裁剪失效的存储键、恢复项与 40 余条字符串资源，
  现有字符串资源已做到零未引用。
- **旧备份与旧数据兼容**：已下线功能的键名仍保留在备份归类表中，旧备份文件继续按「壁纸与图片
  素材」正常分类展示；旧安装残留的失效键不再被读取，但不额外做数据迁移。

English changelog

### Changes

- **Removed "Startup poster" from "System bars and animations"**: the setting, the poster state
  and overlay, the focus hand-off, the storage key, the backup restore entry, the search entry and
  the related copy all go away, and startup goes straight back to the home screen.
- **Removed the flow effect and the custom player background from "Background and effects"**: the
  flow rendering on the about page (shader, palettes and version detection) is gone together with the
  "Flow effect" entry; the custom player background component, its crop entry, the matching player
  parameters, the storage keys and the backup entries are all removed.
- **Removed the HI-Res cover badge and "open the player from the media notification" from the
  player page**: the badge, its track detection, the bitmap asset, the switch and the matching
  intent path are removed; tapping the media notification now always just opens the app.
- **Removed "Home image" from the home customisation section**: the home wallpaper card, its state,
  the storage key and the backup entry are removed.
- **Full audit of every setting**: each setting was traced to its readers, which surfaced 22
  accessors that nothing read any more, plus switches that could never take effect ("Gapless
  playback" has no counterpart in the underlying player, "lyric font italic" is force-reset, "apply
  the font to the desktop lyric" targets a feature that is already gone). Settings that could be
  repaired were wired back up; the rest were cleaned out.
- **Cut the 31 settings that had no entry point on the car build, function and all**: a second pass
  over every setting found entries the car UI never exposed, so users could not reach them while
  the code behind them was dead weight. The entries and their dedicated implementations are gone
  together: desktop widget safe layout, recents icon following the system theme, player cover
  corner radius, top bar blur, home tile customisation, folder playlist sorting, the desktop
  shortcut order and labels, the bass boost and surround DSP, the USB folder batch writer and the
  write path for the bottom bar glass effect that never took effect.
- **AI interpretation and AI chat are gone**: the provider configuration, the song interpreter, the
  library chat assistant, the AI chat screens and the matching backup payload are all removed; the
  "AI interpret song" entry in the action menus and the "Ella assistant" button in the home top bar
  are gone as well, so no button is left that does nothing.
- **ColorOS / OPPO lock-screen lyrics are gone**: the lock-screen lyric payload, the publish policy
  and the translation action policy are removed together.
- **WebDAV as a music library source is gone**: the server address, the account and the custom
  headers are removed; WebDAV auto backup now uses its own dedicated credentials and is unaffected.
- **Deep cleanup with nothing left behind**: every accessor and writer was re-scanned, leaving zero
  accessors that nobody reads, zero writers that are never called and zero unreferenced strings; the
  keys that history still needs (such as the home tile order) keep their declaration and their
  backup restore entry, and old backups keep classifying the retired key names under
  their own legacy category (the retired AI keys still land in "AI configuration and chat"
  instead of being mixed into the personalisation settings).
- **Redundancy cleanup**: removed the launcher-icon store, the custom-image persistence helpers and
  the appearance image picker, all of which had no callers; backups no longer pack custom launcher
  icons; the storage keys, restore entries and 40+ string resources that the cuts invalidated are
  gone, and no string resource is left unreferenced.
- **Old backups and existing installs keep working**: the key names of the removed features stay in
  the backup category table so old backup files still show up under "Wallpapers and images";
  leftover keys from an existing install are simply no longer read, without an extra data migration.

# 0.2.16

车机版把「外观与主页」下的设置重新分层，并把「使用设备 / 屏幕缩放与边距调整 / 分辨率适配」
三项调整的叠乘收敛为有界总量：三项同时开启时，界面既不会异常偏大，也不会异常偏小。

中文更新日志

### 变更

- **设置结构重组：新增「屏幕显示与字体」**：字体大小、字体设置、使用设备、屏幕缩放与边距调整、
  分辨率适配统一收进这一页；「外观与主页」只保留页面级入口，字号与显示相关的项不再散落。
- **「主题与显示」更名为「主题与界面」**：并把「系统栏与动画」「底栏入口」移入该页，
  主题、界面与系统栏三类内容归到一处。
- **「界面缩放」移入「屏幕缩放与边距调整」**：界面缩放与封面尺寸、四边边距同属屏幕缩放，
  在同一页调整更直观；页面内新增「当前生效缩放」，回显被收敛后的真实倍率。
- **功能跳转与设置内搜索同步**：新增「屏幕显示与字体」页面路由，搜索命中「字体大小」「使用设备」
  「界面缩放」「分辨率适配」时直达对应页面并高亮该条目；每个条目只保留一处入口。
- **三项显示调整相互兼容（核心修复）**：
  - 总密度倍率有界：界面缩放与分辨率适配的叠乘总量收敛在设备允许的密度区间内，
    超出部分自动回落，不再出现「放大后内容溢出屏幕」或「缩小后字小到看不清」；
  - 边距参与基准推导：分辨率适配按扣掉四边边距后的可用画布推导密度，
    加大边距不会把内容挤成一团；
  - 排版按最终画布推导：缩放后画布变窄时列宽与栏位重新计算，不再沿用旧画布的布局；
  - 形态决定基准预设：未手动选择适配预设时，设备形态自动决定基准（车机横屏 / 车机竖屏）；
  - 字号不与界面缩放叠乘过头：总文本倍率上限 175%，超出部分按比例回落到字号项上。

English changelog

### Changes

- **Settings regrouped: a new "Screen display and fonts" page**: font size, font settings, the
  device profile, screen scaling and margins, and the resolution adapter now live on one page;
  "Appearance and home" only keeps page-level entries instead of scattering font and display
  items across the tree.
- **"Theme and display" is now "Theme and interface"**, and it takes over "System bars and
  animations" and "Bottom dock entries" so theme, interface and system-bar settings sit together.
- **"Interface zoom" moved into "Screen scaling and margins"**: interface zoom belongs with the
  cover size and the screen margins, and the page now shows the effective zoom that is really
  applied after the compatibility bounds are applied.
- **Navigation and in-app search follow the new structure**: the new page has its own route, and
  searching for "font size", "device profile", "interface zoom" or "resolution" now opens the
  owning page and highlights that row; every entry keeps exactly one place to live.
- **The three display adjustments now cooperate (core fix)**:
  - the total density multiplier is bounded by the device band, so zooming in can no longer
    overflow the screen and zooming out can no longer shrink the text into unreadability;
  - the screen margins take part in the density baseline, so larger margins no longer squeeze
    the content;
  - the layout is derived from the final canvas, so a narrower canvas after zooming recomputes
    column widths and panes instead of reusing the old ones;
  - the device profile picks the matching adaptation baseline unless a preset was chosen
    manually;
  - font size and interface zoom no longer stack without a limit: the total text multiplier is
    capped at 175% and the overflow falls back onto the font size setting.

# 0.2.15

车机版把发行流水线彻底从原生工具链里解放出来：三个模块的原生库全部改为预编译随仓库分发，
发行构建不再下载 1.3 GB 的 NDK/CMake，也不再现场编译；顺带安装包又小了几十 KB。

中文更新日志

### 变更

- **发行流水线不再需要 NDK 与 CMake**：TagLib、FFmpeg JNI 桥、应用自身的 Oboe 通道
  之前还会现场编译，发行流水线因此要额外下载约 1.3 GB 的 NDK 与 CMake
  （实测 18~26 秒，网络一抖就是好几分钟）。现在这四个原生库都随仓库分发，
  构建时不再触发任何 CMake 任务。
- **预编译产物增加来源校验**：预编译的代价是「源码改了、产物没改」会静默通过，
  旧二进制一路带到用户设备上。新增 `gradle/native-prebuilt.json` 与
  `tools/verify_native_prebuilts.py`，每次构建前比对原生源码与预编译产物的哈希，
  对不上直接中止并提示如何重编；发行流水线里也会在构建前先查一遍，失败得更快。
- **Oboe 原生库一并入库**：Oboe 是 prefab-only 包，它的原生库只由「应用有原生构建」
  这条路径打进 APK。应用不再现场编译后若不同步入库，运行时的音频通道会直接加载失败。
- **安装包再小一点**：APK 里的 `libc++_shared.so` 换成 FFmpegKit AAR 自带的裁剪版，
  并逐个核对了应用与 Oboe 需要的 55 个 STL 符号全部命中；
  arm64 安装包减少 95.6 KB，armeabi-v7a 减少 114.6 KB。

English changelog

### Changes

- **The release pipeline no longer needs the NDK or CMake**: TagLib, the FFmpeg JNI bridge
  and the app's own Oboe channel were still compiled from source, so the release pipeline
  had to download about 1.3 GB of NDK and CMake on top of the build (18-26 seconds on a
  good network, several minutes when the network stalls). All four native libraries are
  now distributed with the repository and no CMake task runs during a release build.
- **Prebuilt libraries are now checked against their sources**: the price of prebuilt
  binaries is that "the source changed but the binary did not" passes silently and the
  stale binary ships to the device. `gradle/native-prebuilt.json` and
  `tools/verify_native_prebuilts.py` compare the hashes of the native sources and the
  prebuilt artifacts before every build and abort with instructions when they diverge;
  the release pipeline runs the same check up front so failures show up faster.
- **Oboe's native library is shipped as well**: Oboe is a prefab-only package whose
  native library only reaches the APK through a native build in the app. Without adding
  it to the repository, the audio path would fail to load at runtime.
- **A slightly smaller package**: `libc++_shared.so` in the APK is now the stripped copy
  shipped by the FFmpegKit AAR, and all 55 STL symbols needed by the app and by Oboe
  were checked to be present. The arm64 package shrinks by 95.6 KB and armeabi-v7a by
  114.6 KB.
# 0.2.14

车机版修正了上一版引入的流水线回退：NDK / CMake 的缓存步骤实测是净负收益，已移除。
发行构建的墙钟时间因此回到上一版的水平。

中文更新日志

### 变更

- **移除 NDK / CMake 的流水线缓存**：上一版认为 NDK（约 1.2 GB）与 CMake（约 100 MB）
  是发行流水线最重的两次下载，于是按版本号做了缓存。实测下来这条缓存并不划算：
  未命中时 job 结束前要为约 1.5 GB 的缓存上传付出 320 秒，而 runner 直接用 sdkmanager
  安装只要 19~25 秒；命中时也仍要完整下载一遍。缓存既没省掉下载，还额外多付了一次
  上传（或一次等量的下载），因此这一版改回直接安装。
- **实测**：移除该步骤后，整条流水线从 805 秒降到 507 秒（-37%），
  剩下的耗时几乎全在 Kotlin 编译与 R8 上。
- **记录构建耗时方差的实测结论**：上一版 `:app:assembleRelease` 从 317 秒涨到 413 秒，
  按任务粒度拆开是 Kotlin 编译 73 → 107 秒、R8 混淆 92 → 174 秒。两次运行用的是同一套
  runner 镜像与同一档规格，而那一版的改动只会让 R8 的输入变小（移除了 bcprov 与
  material-icons-extended），产物 APK 也确实小了 654 KB——输入更少却更慢，只能是
  GitHub 托管 runner 宿主机在高峰期的性能波动，不是代码问题。
- **补充体积与构建分析文档**：新增「流水线耗时构成」一节，逐项列出两次运行的
  分步耗时、缓存步骤的收益核算，以及该结论的复现方式。

English changelog

### Changes

- **The NDK / CMake pipeline cache is gone**: the previous release cached the NDK
  (about 1.2 GB) and CMake (about 100 MB) by version, assuming they were the heaviest
  downloads of the release pipeline. Measurement showed the cache never pays off: on a
  miss the job has to upload roughly 1.5 GB before it can finish, which cost 320
  seconds, while installing them straight from sdkmanager takes 19 to 25 seconds; on a
  hit they still have to be downloaded in full. The cache saved no download and added
  an upload (or an equally sized download), so this release installs them directly.
- **Measured**: with the step gone the whole pipeline went from 805 seconds down to
  507 seconds (-37%); what is left is almost entirely Kotlin compilation and R8.
- **The build-time variance is now documented**: the previous release's
  `:app:assembleRelease` went from 317 to 413 seconds. Broken down per task, the
  Kotlin compilation took 73 -> 107 seconds and the R8 shrinking 92 -> 174 seconds.
  Both runs used the same runner image and the same machine size, while that release's
  changes could only make R8's input smaller (bcprov and material-icons-extended were
  dropped) and the resulting APK really was 654 KB smaller. Less input but slower means
  the GitHub-hosted runner host was contended; it is not a code regression.
- **The size and build analysis document grew a pipeline section**: it now lists the
  per-step timings of both runs, the cost/benefit accounting of the cache step, and how
  to reproduce the numbers.

# 0.2.13

车机版做了一轮安装包体积与发行流水线优化：arm64 安装包再减 654 KB，
发行构建不再现场编译 TagLib。

中文更新日志

### 变更

- **内置歌词字体子集化**：内置的 Inter Bold 原本带完整的拉丁 / 希腊 / 西里尔字形（410 KB），
  实际只用来渲染歌词里的拉丁字母与数字。现在只保留真正用得到的字符集，
  字体文件缩到 59 KB，OFL 许可证文件保留。
- **启动图标与 Hi-Res 徽标改用 WebP**：这三张图原本是明显超采样的 PNG / JPG
  （loli 启动图标 1254²、Hi-Res 徽标 1153²），改成按实际显示尺寸降采样并转 WebP，
  合计从 618 KB 降到 103 KB。资源名不变，设置页与启动器上的引用完全不受影响。
- **应用与启动器图标矢量精简**：关于页插图与默认启动器前景是同一份 562 条路径，
  坐标按整数取整后重排（视口 1536，取整误差在 432 px 图标下不足 0.3 px，
  与原路径逐像素一致），路径数据从 234 KB 降到 122 KB。
- **移除 BouncyCastle 残留依赖**：车机版早已下线 SMB / FTP / SFTP 远程曲库
  与 opencc4j 繁简转换，但 `bcprov` 依赖、以及当初给 jsch / smbj / opencc4j 写的
  混淆保留规则还留着，属于纯残留，一并清掉。
- **发行构建不再现场编译 TagLib**：两个车机架构的 TagLib 产物改为随仓库分发，
  构建时直接使用。实测本地双架构源码编译要 74 秒，CI 的 runner 更慢。
- **流水线缓存 NDK 与 CMake**：NDK 约 1.2 GB、CMake 约 100 MB，版本固定，
  按版本号缓存后命中即跳过下载。
- **新增体积与构建分析文档**：`docs/车机版体积与构建优化.md` 记录每个数字的来源
  与测量方法，并给出 FFmpegKit 替换方案的量化评估（预计还能再减 5~6 MB，
  但需要重编 FFmpeg 并自研 JNI 桥接层，属独立工程）。

English changelog

### Changes

- **The bundled lyric font is subsetted**: Inter Bold shipped the full Latin/Greek/Cyrillic
  glyph set (410 KB) although it is only used to render Latin letters and digits inside
  lyrics. Only the characters that can actually appear are kept now, bringing the file
  down to 59 KB; the OFL licence file is kept.
- **Launcher icons and the Hi-Res badge switch to WebP**: three of them were clearly
  oversized PNG/JPG files (the loli launcher icon was 1254², the Hi-Res badge 1153²).
  They are now downsampled to their real display size and encoded as WebP, from 618 KB
  down to 103 KB in total. Resource names are unchanged, so nothing in the settings or
  on the launcher needs to be touched.
- **Vector artwork is slimmed down**: the About hero and the default launcher foreground
  are the same 562-path drawing. Its coordinates are now rounded to integers and the path
  data re-laid out (viewport 1536, so the rounding error stays below 0.3 px on a 432 px
  icon and the result is pixel-identical to the original), halving the path data from
  234 KB to 122 KB.
- **The leftover BouncyCastle dependency is gone**: the car build already dropped the
  SMB/FTP/SFTP remote libraries and the opencc4j Chinese conversion, but the bcprov
  dependency and the keep rules written for jsch/smbj/opencc4j were still around.
  They were pure leftovers and are removed as well.
- **The release build no longer compiles TagLib from source**: the TagLib binaries for
  both car architectures are now distributed with the repository and used as-is.
  Compiling them locally took 74 seconds for both ABIs, and CI runners are slower.
- **The pipeline caches the NDK and CMake**: the NDK is about 1.2 GB and CMake about
  100 MB. Both are version-pinned, so caching them by version skips the download.
- **New size and build analysis document**: docs/车机版体积与构建优化.md records where
  every number comes from, how to measure it, and gives a quantified evaluation of
  replacing FFmpegKit (another 5-6 MB, but it needs a rebuilt FFmpeg and a hand-written
  JNI bridge, so it stays a separate project).

# 0.2.12

车机版接入 Car-Music 的音乐模式音频焦点方案：导航播报与语音助手播报不再打断音乐，
来电临时暂停、挂断自动续播。

中文更新日志

### 变更

- **接入车机音频焦点方案（音乐模式）**：新增 `core-audio-focus` 模块，
  由它统一申请与释放系统音频焦点，并感知焦点回调、来电状态、系统活跃播放流三类事件。
  Media3 自带的焦点处理同步关闭，避免两个焦点客户端互相抢占、播放被随机打断。
- **导航播报与语音助手播报只压低音量，不再打断播放**：
  车机的语音助手根本不走 Android 音频焦点，导航播报又常用"允许 duck"的方式抢焦点，
  被 duck 的一方收不到任何焦点事件——这些场景过去只能靠猜。
  新方案改为直接看系统活跃播放流的 usage，
  命中语音助手（usage=ASSISTANT）与导航播报（usage=ASSISTANCE_NAVIGATION_GUIDANCE）时
  把音乐压低到 30%，播报结束后再还原；多个来源同时压低时会逐一配对释放。
- **来电临时暂停、挂断自动续播**：焦点被临时抢占时先压低音量，
  3 秒内拿不回来才升级为暂停；焦点永久丢失则暂停且不自动恢复。
  用户自己按下的暂停不会被焦点事件重新拉起。
- **焦点只在播放时占用**：开始播放才申请焦点，停止播放立即释放，
  不再常驻占用焦点去影响导航、电话等车机系统应用。
- **「关闭音频焦点」开关实时生效**：该开关现在直接门控新模块的申请与事件消费，
  切换后立即生效，不再需要重启播放服务。

English changelog

### Changes

- **Car audio focus handling (music mode) is now in place**: a new `core-audio-focus` module
  owns requesting and releasing the system audio focus and senses three kinds of external
  events — focus callbacks, call state, and the system's active playback streams. Media3's
  built-in focus handling is switched off accordingly, so the two focus clients no longer
  fight each other and interrupt playback at random.
- **Navigation guidance and voice-assistant announcements duck the music instead of
  interrupting it**: a car voice assistant does not go through the Android audio focus API at
  all, and navigation guidance usually grabs focus in a "duck is allowed" way that leaves the
  ducked app completely blind. Those cases used to be guesswork. The new module watches the
  usage of the system's active playback streams instead and ducks the music to 30% when it
  sees assistant TTS (usage=ASSISTANT) or navigation guidance
  (usage=ASSISTANCE_NAVIGATION_GUIDANCE), restoring the level once the announcement ends.
  Several simultaneous sources are tracked and released one by one.
- **Incoming calls pause temporarily and resume afterwards**: a transient focus loss ducks
  first and only escalates to a pause if the focus is not back within 3 seconds; a permanent
  focus loss pauses without auto-resuming. A pause the user triggered themselves is never
  undone by a focus event.
- **The focus is held only while music plays**: it is requested when playback starts and
  released as soon as playback stops, instead of being held permanently and getting in the way
  of navigation or phone apps on the head unit.
- **The "disable audio focus" switch now takes effect immediately**: it gates the new module's
  focus requests and event consumption directly and no longer needs the playback service to
  restart.

# 0.2.11

车机版下线 USB DAC 独占模式，并取消听歌统计两项阈值的手动调整入口。

中文更新日志

### 变更

- **USB DAC 独占模式整体下线**：设置里的「USB DAC 独占模式」开关删除，
  随之清掉的是整条独占链路——USB 设备路由控制器、AAudio Exclusive 会话与状态、
  渲染层的独占开流分支，以及原生 Oboe 层里"请求 Exclusive + 绑定设备 +
  禁止重采样"的那套参数（JNI 签名同步收窄为共享模式）。
  音频输出后端（系统 / AAudio / OpenSL ES）、位深与采样率设置全部保留，
  车机常用的这些能力不受影响。
- **听歌统计的「播放比例」与「播放时长」不再可调**：「音频」页里这两个滑杆删除，
  对应的持久化键与备份恢复项一并移除。
  计入判定逻辑本身不变——仍是"达到 50% 或达到 3 分钟，满足其一即计入一次"，
  只是不再让用户手动改这两个数。

English changelog

### Changes

- **The USB DAC exclusive mode is gone**: the "USB DAC exclusive mode" switch is removed from
  the audio settings, and with it the whole exclusive chain — the USB device routing
  controller, the AAudio exclusive session and its status, the exclusive branch of the
  renderer's open path, and the native Oboe layer's "request Exclusive + pin the device +
  forbid resampling" parameters (the JNI signature is narrowed to shared mode accordingly).
  The audio output backend (system / AAudio / OpenSL ES), bit depth and sample rate
  settings are all kept, so what a head unit actually uses is unaffected.
- **The listening-stats "play ratio" and "play duration" are no longer adjustable**: both
  sliders are removed from the audio page, together with their persisted keys and their
  backup/restore entries. The counting rule itself is unchanged — a play still counts
  once it reaches 50% or 3 minutes, whichever comes first — users just cannot change
  those two numbers anymore.

