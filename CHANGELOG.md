# 0.2.10

车机版接入分辨率智能适配，裁剪首次安装向导、音乐库刮削分区与首页海报墙，
并对全应用做了一次残留与失效清理。

中文更新日志

### 变更

- **新增「外观 → 分辨率适配」**：接入 Car-Music 的 `core-density-adapter` 模块，
  按车机屏幕的物理像素重算基准密度，元素大小随车机屏幕自动匹配。
  页面提供开关（默认关闭，升级后观感不变）、四套预设（默认 / 车机横屏 / 车机竖屏 /
  高密度屏）以及当前屏幕画像（档位、方向、像素与等效逻辑画布）。
  安全区只扣硬件挖孔，不含系统栏——系统栏由 Halcyon 自己的系统栏设置负责，
  两边都扣就是双重扣除；「界面缩放 / 字体大小」仍然只在外观页施加一次，
  不与密度重算互相叠乘。
- **去掉首次安装的设置向导全流程**：删除引导页、向导状态持久化键、
  导航路由与「设置 → 维护 → 设置向导」入口。
  只保留「授予文件访问」请求，并拆掉原先挂在向导完成标记上的门控——
  该请求现在在音乐库缓存就绪后独立触发，不再依赖向导走完。
- **裁剪「音乐库与扫描」里的「音乐标签刮削」分区**：整个分区及其下的
  三个外部应用选择器（元数据编辑软件 / 歌词打轴软件 / 查看频谱软件）删除。
  该分区本就是历史误名，App 里并不存在在线刮削管线；
  真正的解析设置在扫描设置页，不在本次裁剪范围；
  标签读写链路与播放器快捷设置里的这三个选项全部保留。
- **首页海报墙下线**：海报墙整簇删除——首页磁贴、路由、持久化键、
  备份恢复项与 17 个源码/测试文件一并清掉。
  播放器的「歌词剧场」场景属于播放器自身呈现，完整保留；
  仍写着"海报墙"的命名（图标、设置键、字符串资源）统一收敛为"歌词剧场"，
  老用户已选的歌词样式通过旧键迁移，不会被重置。
  老存档里的 `poster_wall` 磁贴不会再回到首页。
- **全应用残留清理**：设置内搜索目录按改动后的页面重新生成，
  海报墙 / 向导 / 刮削相关的入口、索引条目与跳转目标全部对齐，
  没有留下指向已下线页面的死链接。

English changelog

### Changes

- **New "Appearance > Resolution adaptation"**: the `core-density-adapter` module from
  Car-Music is integrated and the base density is recomputed from the physical pixels of the
  car screen, so element sizes follow the head unit automatically. The page offers a switch
  (off by default, so upgrades keep the current look), four presets (default / car
  landscape / car portrait / high density) and the profile of the current screen (tier,
  orientation, pixels and equivalent logical canvas). Only the hardware cutout is deducted
  from the safe area; the system bars are handled by Halcyon's own system bar settings, and
  deducting them twice would double-count. "Interface scale / Font size" is still applied
  exactly once, so it never multiplies with the density recomputation.
- **The first-run setup wizard is gone**: the wizard pages, its persisted flag, its
  navigation route and the "Settings > Maintenance > Setup wizard" entry are all removed.
  Only the "Grant file access" request is kept, and the gate that used to hang off the
  wizard's completion flag was detached — the request now fires on its own once the
  library cache is ready.
- **The "Music tag scraping" section of "Library and scan" is cut**: the section and the
  three external app pickers under it (metadata editor / lyrics timing editor / spectrum
  viewer) are removed. The section was a historical misnomer — the app has no online
  scraping pipeline at all; the real parsing settings live on the scan settings page and
  are out of scope, and the tag read/write chain plus the three options in the player
  quick settings are all kept.
- **The home poster wall is gone**: the whole wall cluster is removed — the home tile, the
  route, the persisted keys, the backup entries and 17 source/test files. The player's
  "lyric theater" scene is a presentation of the player itself and is kept in full; the
  names that still said "poster wall" (icon, preference key, string resources) are
  converged on "lyric theater", and a previously chosen lyric style migrates from the old
  key instead of being reset. A `poster_wall` tile in an old archive no longer comes back
  to the home screen.
- **Residue sweep**: the settings search catalog was regenerated against the trimmed
  pages, and every entry, index item and jump target pointing at a poster wall, wizard or
  scraping surface was realigned, leaving no dead links behind.

