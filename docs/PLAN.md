# AuraMusic · iOS 27 改造计划

基线 `2af60b2`。工作分支 `feature/ios27-rewrite`。按公开分发、无 Apple Music 开发者令牌执行。沿用应用包名、固定公开测试签名和存储键；异签旧 APK 不可覆盖。参考资料存入忽略的 `refs/`；只读版本与边界见 [来源登记](credits.md)。现有历史计划保留在 Git。最新截图目录当前缺失，采用仓库历史素材做有限比对；不以其替代同状态目标图。

## 现状与根因

|模块|当前代码与缺口|
|---|---|
|工程|[debug-apk.yml](../.github/workflows/debug-apk.yml) 已安装 JDK 21、SDK 37.2，有独立 lint 与固定签名、启动、单测。公开主线运行 50673815482 成功。私用工作流仍可构建 AGPL 适配器，公开分发路线要明确隔离。本机缺 Java/SDK，共享存储为 noexec。推送预检要求交互身份，分支 CI 暂未建立。|
|令牌与玻璃|[Theme.kt](../app/src/main/java/com/aura/music/ui/theme/Theme.kt) 有配色与字体基线。`LiquidGlassHost` 已录制一份导航场景，`LiquidMergingBottomDock` 在同级；导航无 dock inset 裁切。通用材质启用 blur、vibrancy、lens、描边及加压效果，但展开 dock 的 catalog 控件使用局部参数；部分页内控件无可采样的图文，只有色面降级。弹窗有独立来源边界，跨 Window 坐标仍需实测。Backdrop 2.0.2 已是最新稳定版本。|
|浏览与设置|`AuraDatabase` 已按 `sourceType` 查询，仍需查路由、详情、收藏和历史的来源穿透。`BrowsePages`、`SongRow`、`SettingsDirectory` 有部分需求，搜索有些只定位小节；显示样式、空态与全部设置开关仍须逐项查验。|
|播放器与歌词|`NowPlayingScreen`、`PortraitLyricsPage` 与 `PlayerArtworkStage` 已有沉浸、羽化和横屏分支；`AppleMusicLyricsView` 已有逐行位移及模糊；`TimedLyricInk` 已绘制逐词扫光。仍需按固定上游复核参数与重叠、显式跳转、暂停行为。 `AuraMusicViewModel.beginLyrics`、`LyricSession` 已有取消和请求标识，需核查迟到写入及候选的故障隔离。|
|插件、混音与云端|`LyricoPluginManager.parsePluginPackageBytes` 和 `QuickJsHostEngine` 已实现部分导入、API 5 与 Promise 处理，验证契约和失败路径。`AutoMixPlanner.plan`、`DualDeckPlayerManager` 已实现三档路径，需用计划、分析和设备证据分别验证。QQ 现有可用路径须保留；Apple 已有官方资料读取客户端；无账号证据不推断其他服务失效原因。|

## 实施顺序与验收

1. **R13** · 复跑本地最小构建，保留 CI 门禁、APK 名与签名。公开构建禁止引入 AGPL。检查诊断脱敏、关于页和 Debug 画廊。
2. **R1–R3** · 核对令牌和裸色清单，统一玻璃样式和降级，保持同级采样；检查触控、收展、滑动与背板，补可运行的回归。
3. **R4–R6** · 验证来源隔离与关联页面；更新设置清单、依赖与搜索，保留旧键和行为；优先解决能证明的具体差异。
4. **R7–R8** · 固定截图和 AMLL 规格；先校正时间轴和切歌，再改渲染细节。所有 APK 使用 Aura 自有引擎。用播放、暂停、拖动、重叠、错峰及异常歌词夹具验证。
5. **R9** · 在保留既有 API 5 行为的前提下验证 API 1–4。检验导入、安全边界、配置、版本与异步契约。凭据及日志遵循脱敏要求。
6. **R10–R12** · 验证与补齐三档自动混音。云端先记录 QQ 与官方能力，再做可实测且守红线的接入。备份、扫描、恢复优先，其他功能按风险与时间取舍。
7. 每模块审查差异，运行对应编译和测试后提交，保留证据及未确认项。推送后复跑 assembleDebug、testDebugUnitTest、lintDebug；仅引用对应提交的绿色结果。最终列全 R1–R13 和真机复测步骤。

主要风险：缺目标截图与真机导致视觉不可签收；共享存储限制本地工具链；旧签名和用户设置不可破坏；远程服务能力需账号和官方文档证实；跨窗口玻璃、解析超时和音频桥段需分别测试。未经证实的视觉参数、API 和设备行为写入报告，不默认完成。
