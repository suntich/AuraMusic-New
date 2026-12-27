# AuraMusic iOS 27 重写计划

## 假设清单

- 分发选项留空，按公开分发处理。歌词渲染采用仓库内自研实现，不引入 `refs/amll-android` 的 AGPL 源码。
- Apple Music 开发者令牌按默认缺失处理。保留官方 MusicKit 的配置入口和安全提示，令牌缺失时不阻塞本地、插件和 QQ 音乐功能。
- `docs/ref-screens/` 当前没有截图。已有 `docs/np-spec.md` 中的历史截图测量仅作为参考，缺少同状态截图的项目标记为未确认。
- 工作区已有未提交改动。只整理与本需求直接相关的文件，保留现有数据键、数据库字段、QQ 音乐、插件和 Auto Mix 行为。

## 现状根因

- Now Playing 入口集中在 `app/src/main/java/com/aura/music/ui/nowplaying/NowPlayingScreen.kt`。页面已有横竖屏、封面、歌词、队列、沉浸和玻璃背景分层，玻璃参数、标题布局和页面级状态仍分散在多个文件。
- 歌词数据从 `AuraMusicViewModel` 经 `LyricSession`、`AuraNavGraph` 传到 `PlayerLyricStage` 和 `AppleMusicLyricsView`。模型转换、请求竞态、单调时钟、逐行滚动、逐字遮罩已有实现，缺少设备端和 CI 的完整验证。
- 底部导航和迷你播放器分布在主页、资料库、搜索与组件目录中。颜色和渐变仍有硬编码，需要令牌清单和集中替换。
- 设置入口覆盖多个子页面。`AuraPreferencesRepository` 是持久化边界，设置重排必须保持键名、默认值和迁移路径。
- 云端当前以 QQ 音乐、插件和若干在线来源为主。统一契约、诊断页和 Apple Music 官方 MusicKit 配置需要补齐，受限内容按权限结果降级。

## 依赖顺序

1. 建立分支、参考仓库和许可证边界，完成 `docs/PLAN.md`、`docs/hardcoded-colors.md`、`docs/settings-audit.md`、`docs/credits.md` 与 `NOTICE.md`。
2. 统一设计令牌、玻璃宿主、组件画廊和 CI 基线。先编译 `core:liquidglass` 与受影响的 app 源集。
3. 收敛导航、迷你播放器、主页、本地、云端、搜索、专辑、艺人、歌单和设置页到公共组件。
4. 保持自研歌词引擎，完善模型、播放时钟、切歌会话、渲染策略、背景降级、歌词菜单和状态画廊。
5. 统一插件与云端错误契约，先验证 QQ 音乐回归，再接入官方 MusicKit 配置骨架。受限内容显示明确原因并停止播放尝试。
6. 完成 Auto Mix 规划器、扫描、备份、崩溃日志、无障碍与回归测试。每个模块单独提交，受影响模块先编译。

## 风险与证据边界

- 本地 Android SDK 与 Gradle 可用性需要先验证。无法运行时以 CI 工作流和纯 JVM 测试作为证据。
- `refs/amll-android`、`applemusic-like-lyrics`、`amlv`、`KLyrics`、`AndroidLiquidGlass` 与 Orchard wiki 只读取文档和源码数值，不复制实现代码。
- 缺少目标截图时，视觉一致性、玻璃折射观感、手势阻尼、横屏排版和字体 130% 结果均记录为未确认。
- 所有异常路径采用取消、超时、空值和降级保护。未能验证的模块写入 `PROGRESS.md` 的已知问题与未实现清单。
