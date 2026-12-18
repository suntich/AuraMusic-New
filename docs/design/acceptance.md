# AuraMusic 设计系统验收记录

**结论：源码迁移可检查，视觉与运行验收未通过签收。** `public/assets/aistudio` 的七张截图展示播放、歌词和队列，不包含普通页面、迷你栏、菜单或设置。没有把这些图当作整套 Apple Music 7.0 参考图。Kyant 的核对版本是 AndroidLiquidGlass 1.0.6（README、LiquidBottomTabs、AdaptiveLuminanceGlassContent、lens/vibrancy 实现）；Apple HIG、WWDC 和 GitBook 原文未确认。

- [修改前逐行命中记录](color-brush-baseline.txt)：Kotlin Color 构造器/命名颜色、Brush、渐变，以及 Android XML 色值。它包含素材生成、测试、播放器遮罩，不代表每一行都是页面缺陷。
- [本次迁移的文件](color-migrations.txt)：差异里有颜色或画刷替换的完整路径。`com/aura/music/ui` 的页面不再有 `Color(0x…)`；命名色、alpha、播放器遮罩与 core 渲染器仍有未迁移项。

## 组件逐项核查

|组件|源码可见行为 / 与目标的已知差异|截图一致性|
|---|---|---|
|AuraTheme|纯底色、十档语义字阶、系统无衬线和 tnum；旧页面仍有显式字号|未确认|
|LargeTitleScaffold|主页、资料库、搜索、设置共用；标题随滚动淡入居中，状态栏边缘淡出；非连续字形变形|未确认|
|GlassTabBar|浮动胶囊；滚动进入紧凑状态，并非完全隐藏|未确认|
|GlassMiniPlayer|封面、进度、传输控件；仅跟随封面模式微染色|未确认|
|GlassCircleButton|48dp 圆形导航按钮；并非所有旧按钮都已接入|未确认|
|GlassCapsuleButton|复用胶囊控件；按压 spring 和触觉|未确认|
|PillButton|实心胶囊，最小高度 48dp|未确认|
|SongRow|资料库支持右滑收藏、左滑队列选项、长按上下文菜单；行最小 64dp，封面 48dp/8dp|未确认|
|AlbumCard|方形封面、连续圆角、标题/副标题；既有网格尚未全部迁移|未确认|
|ArtistCircle|圆形裁切、艺人名和点击回调|未确认|
|SectionHeader|标题和可点击的查看全部箭头|未确认|
|InsetGroupedList|不透明表面、连续圆角和分隔线|未确认|
|SettingsRow|设置页分组导航行；字体放大后的省略位置待检查|未确认|
|GlassSheet|独立 backdrop，半高内缩，展开为不透明；尚未替换每个业务弹窗|未确认|
|GlassMenu|锚定行的菜单；未实现由触发按钮轮廓流出的动画|未确认|
|EmptyState|标题、说明、无玻璃内容层|未确认|
|SkeletonShimmer|绘制阶段读取动画；降低效果时使用静态占位|未确认|
|Snackbar|沿用 Material SnackbarHost；未新增独立系统 Toast|未确认|
|ConfirmationDialog|使用当前主题和三语确认/取消文本|未确认|
|正在播放|保留原有布局、手势和播放逻辑，只迁移外观引用；无新渲染截图|未确认|

## 运行验收方法与结果

1. Debug → 设置 → 组件画廊：深/浅 × 0/0.5/1 × 100%/130%。画廊不写入真实偏好。实际显示、触控面积及截断：**未确认**。
2. 设置中选系统蓝/经典红/跟随封面/自定义，切换三种外观；滑杆拖至两端后重启。源码在手指释放时保存；持久化往返及全应用响应：**未确认**。
3. 分别在 API 30、31、32、33+ 打开同一背景上的玻璃控件，核对描边纯色、仅模糊、模糊+折射；开关降低透明度与减少动态效果。运行结果：**未确认**。
4. `GlassStyleTest` 针对端点、NaN、无穷和无障碍参数；`GlassSwitchTest` 在 50 次主题/材质变更间等待 UI 空闲。它不是设置页端到端测试。手动 workflow `Android design-system validation` 可在四档 API 上运行。均**未执行，未确认不闪退**。
5. 全应用文字对比度 ≥4.5:1、真实采样亮度自适应、详情头部封面渐隐、共享元素、预测性返回动画以及所有业务 I/O 异常路径：**未确认**；未对全部网络、数据库、插件或 AI 后端实施异常审计。
6. 本地构建入口在启动 Gradle 前因找不到 Java 而停止；无 adb/emulator。语法解析及 `git diff --check` 不是 Kotlin 类型检查、APK 构建或设备测试。

## 基线数字（修改前 8d90cb3，不是迁移进度）

- **109**：仅 `app/src/main/java` 的 Kotlin 文件，以 `Color(0x` 为大小写敏感的固定字符串，按匹配行计数。可复算：`git grep -nF 'Color(0x' 8d90cb3 -- 'app/src/main/java/**/*.kt' | wc -l`。
- **282**：在同一基线上，`app/src` 和 `core` 下 `.kt` 按 `Color\s*\(|Color\.[A-Z]|Brush\.|[Gg]radient\s*\(` 检索得 274 行；`app/src/main/res` 下 `.xml` 按 `#[a-fA-F0-9]{6,8}|<gradient` 得 8 行。合计 282，含测试、模板、动态颜色构造、艺术图生成及遮罩，不是 282 个独立色值。同一行多次命中只记一次。109 是窄口径子集，不能用两数相减推算待迁移数。

## 未迁移业务弹层（业务 UI 中直接使用旧容器的调用点）

|文件与行号|弹层|
|---|---|
|AiPlaylistCreatorSheet.kt:83|AI / 手动歌单创建|
|QqMusicSheet.kt:123、425|QQ 音乐面板、网页登录对话框|
|AudioSignalPathSheet.kt:95|音频信号路径|
|NowPlayingSheets.kt:220、791、879、1088|更多上下文菜单（旧 popover）、添加到歌单、手动歌词搜索、睡眠定时器|
|NowPlayingScreen.kt:870|歌词分享卡片|
|SongCommentsChatScreen.kt:244、960|AI 聊天隐私确认、评论手动匹配|
|SettingsScreen.kt:596|评论调试日志|
|AiSettingsScreen.kt:448|添加自定义 AI 配置|
|PluginManagerScreen.kt:571、614|从 URL 导入插件、插件搜索测试|

共 6 个 ModalBottomSheet、7 个 AlertDialog、1 个 Dialog、1 个旧 popover。更换内部颜色不算容器迁移；不含系统文件选择器、权限窗口、组件画廊和新基础组件自身。

## 本轮四个上传位置（3 个不同文件）

1. `05-03-07-21…`：《大鱼》中文歌词与拼音、进度及传输控件；仅作歌词态控件参考。
2. `04-06-21-68…`：Karma 英文歌词聚焦，只有页头与歌词，未显示传输区；仅作歌词层级参考。
3. `05-03-07-21…`：重复第 1 张，不作为第二份独立证据。
4. `05-03-15-48…`：《太聪明》大封面、收藏选中与暂停按钮；仅作封面播放态参考。

全部属于正在播放，没有普通页面（首页、资料库、设置、浮动标签栏与迷你播放器同屏）。没有用这些图片修改产品功能，也没有用它们签收普通页面。

## Actions 回填（不同源码版本不得混用）

- 设计系统 `51103f4`：[run 50377904099](https://github.com/suntich/AuraMusic-New/actions/runs/50377904099)。JDK 17、SDK 36.1、debug APK 构建及上传成功；全模块 debug 单元测试步骤失败。
- 上述业务弹窗清单是**页面重做前**的基线。后续 AI 歌单和 QQ 面板改为 GlassSheet，设置/插件/AI 配置与评论对话框改用 GlassDialog。正在播放内弹层及 QQ 网页登录保留。
- 页面重做 `86a384a`：[run 50379127309](https://github.com/suntich/AuraMusic-New/actions/runs/50379127309)。来源隔离测试、APK 构建及上传成功；单元测试步骤失败。可取 [APK](https://github.com/suntich/AuraMusic-New/actions/runs/50379127309/artifacts/17262932498) 与 [单测报告](https://github.com/suntich/AuraMusic-New/actions/runs/50379127309/artifacts/17263112427)。当前环境读取详细日志的跳转返回 EOF；具体失败用例未确认。
- SQLite 测试使用生产 SELECT 及 10,003 首测试曲目，覆盖同专辑跨来源、混合歌单成员和分来源计数、空歌单；**不是滑动帧率测试**。
- 源码有底栏 30 次收展、50 次选择的设备测试，但这不是 NavHost 端到端测试。运行、旋转、130% 字体、断网、主题/滑杆实测、播放/歌词/插件/Auto Mix/评论/AI 回归：**未确认**。
- 主页、本地、云端、搜索、我的、专辑、艺人、歌单、引导和工具页的普通页面参照图均不可见，逐页视觉一致性：**未确认**。已知差异：艺人页未区分单曲/EP，搜索分类使用主题按钮而非分类色块；来源管理复用插件页，无在线 provider 实现；歌单排序仅影响当前显示顺序。
