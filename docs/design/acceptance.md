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
