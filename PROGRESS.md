# 里程碑进度

## 已完成的代码改动（不代表验收通过）
- M1：歌词状态带媒体 ID 与请求序号；播放器、悬浮歌词和手动候选检查当前曲目。加入本地优先解析、插件搜索开关、半程下一首预取、预览及 Room 锁定表。
- 新增 `LyricSessionTest` 覆盖 A→B→A 迟到回调和停止播放。

## 未完成
- M1 构建、单测、升级旧库和设备验收；M2、M3 未开始。

## 已知问题／风险
- 深度读取的内嵌标签与首次解析可能竞争。非协作插件是否能在超时后释放引擎、旧插件封面和 QQ 回退是否保持均未确认。
- 播放、歌词、插件、Now Playing、设计系统、深浅色、130% 字体和离线回归均未确认。旧版本 APK 冷启动结果不能代表本次修改。

## 下一步
- 查看本提交 Actions 的编译、单测与启动结果；修复并补测锁定迁移、切歌、优先级和超时。在 M1 验收前不进入 M2。

## M2：Now Playing（用户已批准进入）
- 已改动：沉浸封面使用 1.3 倍模糊底图、同容器底色过渡、横纵向 DstIn 羽化与暂停 0.88 倍缩放；动态封面支持按专辑选择候选、预览、自动或静态，后台／省电／减少效果时不创建视频播放器。
- 已改动：歌词页默认闲置 10 秒隐藏控件，支持关闭、5、10、20 秒；可选隐藏系统栏。初始指针事件只观察不消费，长按和本页浮层暂停计时；计时不以媒体 ID 或歌词进度为键。
- 测试变更：在 Now Playing Robolectric 用例中检查 12 秒后歌词仍在、控件隐藏、真实触摸恢复。运行结果以本提交 Actions 为准。
- 未确认：真实在线匹配、离线缓存、视频兼容性、系统栏恢复、跨曲目闲置、暗浅色与 130% 字体、视觉无接缝和整套回归。模式切换沿用转场，不宣称封面共享元素已验收。预览选择目前存储流 URL，远端过期后可能退回静态图。
- M1 CI 更新：[原运行](https://github.com/suntich/AuraMusic-New/actions/runs/50385562396) 构建及两次启动成功，全模块单测失败，原因未确认。
- 下一步：核对 M2 构建、启动和单测；真机视觉、解码与交互验收后再决定是否进入 M3。

## M3：队列分析与三档混音
- **已实现**：`BeatEvidence` 对 PCM 起音测周期和置信度；MediaCodec 分别读取首尾窗口。无声、无解码证据及旧标签 BPM 不算可靠网格。`AutoMixPlanner` 独立决策 T1 乐句/低音交换、T2 辅助节拍/不变速、T3 等功率；半倍/双倍 BPM、±4% 上限、3–12 秒范围和尾部可用时长均参与约束。
- **已实现**：当前及后两首后台分析，SQLite 分析缓存（文件头摘要、标识、长度、时长；磁盘 256 条，内存 32 条），支持清除。两个 ExoPlayer 用预渲染立体声 WAV 桥段与入曲原流做交接；调度不等待渲染。暂停、seek、切歌、队列编辑和曲末睡眠作废待用桥段。总开关、智能/普通淡化、拉伸上限、时长范围与计划诊断已接线。
- **已确认**：本地 Kotlin/JVM 独立运行生产节拍测量和规划代码及测试方法，100/120/150 BPM 点击、无声/短/空/非有限样本、三档、单侧证据、半倍/双倍、4% 边界、省电和短剩余时间断言通过。该运行不含 Android、MediaCodec 或序列化。原 SQL 回归单测通过。不新增分发的库或模型，来源说明见 `NOTICE.md`。
- **未确认**：Android 全模块测试、设备端解码、听感、真实交接误差、发热/耗电、30 分钟播放/200 次切换压力、离线及 Now Playing/歌词/插件/设计系统/两色和 130% 字体回归。M2 上次 Actions 构建与两次启动通过，全模块单测失败，不能代替 M3 验证。
- **已知限制**：预渲染仅用于可寻址本地 URI、同采样率 32–48 kHz 双声道 PCM16 输出、原速且顺序已知的队列；不支持、超时、来不及时走双播放器等功率淡化。随机播放不预测下一首。文件指纹是快速失效键，不是全文件摘要；语义上的乐句/强拍准确性仍需试听。旧 JSON 分析结果不当成新证据，音乐库不迁移或删除。
- **下一步**：核对此提交 Actions；设备上用两首已知节拍、流媒体、坏文件分别试听，重叠时执行暂停、拖动、改队列和睡眠。验收前不发布正式 APK。
- 首次 [M3 CI](https://github.com/suntich/AuraMusic-New/actions/runs/50392878693) 在 Android 编译阶段定位到调度器比较表达式语法错误，未启动 APK。已将检查间隔拆为独立变量，重新启动 CI；没有放宽测试或启动门槛。
- **M3 CI 实际结果（代码 `637e0a9`）**：[构建、启动和全模块单测](https://github.com/suntich/AuraMusic-New/actions/runs/50393793673)。Debug APK 构建通过；API 35 模拟器两次冷启动到首屏通过；SQL 回归通过；全模块单测失败。[测试报告](https://github.com/suntich/AuraMusic-New/actions/runs/50393793673/artifacts/17268934374)已上传，当前环境下载失败，不能归因为旧测试，也不能据此确认混音可听效果。

## 总纲第 0 步：等待设计基准，不进入 P0
- `docs/PLAN.md` 独立提交 `64a1b36`。本次核对第 0 步、角色与流程、行为准则、固定流程、完成定义、P0～P6 和总验收；对照本文件 M1、M2、M3 的已知限制和测试记录。
- 基线：PR #1、#2 已合并。`git merge-base --is-ancestor ad69089 origin/main` 成功；`origin/main` 本次核对为 `9630500`。历史设计、曲库分离、歌词与 Lyrico 改动已进入主线，不等于通过本总纲验收。
- 已逐张查看 `public/assets/aistudio/` 的八个 JPG：一张音符图；12-14 三张依次为《情蛊》歌词、封面、队列；12-16 四张依次为 Karma 歌词间奏、封面、队列、沉浸歌词。未据图片推断系统版本、精确 dp 或动画时序。
- 缺主页、资料库、云端、搜索、我的、设置、标签栏展开/收起与迷你播放器、半高弹窗、艺人/专辑/歌单详情、横屏等设计基准。停在补图门槛；未改业务、令牌、签名或 CI，未启动本轮回归或生成 APK。P0.3 共存方案尚待选择。

## P0 进行中：0.1 依赖评估、0.2 Debug 门禁
- 重读 PLAN 的角色、行为准则、阶段流程、完成定义、参考资料、全局规则、P0 与总验收；重读 PROGRESS 的 M1/M2/M3 限制和第 0 步。新增六图见 `docs/design/ios27-reference-index.md`。下阶段开始前再重读，不因补图跳到 P1。
- 方案 A：保留已落地的 Kotlin 2.4.21、AGP 9.5.3、Gradle 9.9.3、Compose BOM 2026.02.00、Backdrop 2.0.2、shapes 1.2.1、compileSdk 37.2。GitHub latest release 为非预发布 2.0.2，tag e09a0cb；Maven Central 的 Backdrop POM 声明 Kotlin stdlib 2.4.21 和 Compose Multiplatform foundation 1.13.0。BOM 不等于最终解析的各构件版本。来源：https://github.com/Kyant0/AndroidLiquidGlass/releases/tag/2.0.2 、https://central.sonatype.com/artifact/io.github.kyant0/backdrop 。
- 不选 B（1.0.6）：需要回移 catalog API 和验证替代着色器，现有 CI 没有依赖升级阻塞。风险是后续更改 BOM/SDK 引起 AAR 或行为回归；保持锁定版本，若新改动失败先还原该改动，不关 lint 或移除折射。基线 ad69089：Debug 工作流 50404453314 success；50404453217 release/lint success、gestures failure；不是本次运行。
- 现状：debug-apk 原有 JDK21、SDK、APK 与测试报告上传，但独立 push 的 lint 仅在另一个 workflow 匹配部分路径时运行。debug-apk 增加独立 lint job 和报告上传，不依赖模拟器是否启动。额外 CI 耗时可通过缓存缓解，回滚仅需还原该 job。未改变 release 签名或业务代码。
- 停在 0.3 决策：旧 CI 每次生成不同证书，新固定证书不能覆盖已有异签 APK；保留包名也不能保证旧数据沿用。确认是否使用 .debug 后再改包名与签名。0.4–0.6、关于页标识与阶段回归未验收。

## P0.3：选择 B（同包名，不共存）
- 保持 com.aistudio.auramusic.xkmqzp，不加 suffix。debug 使用根目录公开的测试专用 PKCS12，显式关闭 R8；正式签名保持独立。证书 SHA-256：fed9626f03e0e6ea239d526badd0bacfd7bc3bd4010a9ab164663ae874570fe3。
- 移除三个工作流临时生成 debug keystore 的步骤；Debug APK 上传前由 apksigner 校验证书。旧 CI 临时签名无法用新证书覆盖，不能以卸载作为无损迁移；先备份。之后更新还须满足 Android 版本号等安装条件。固定密钥是公开测试材料，绝不可用于发布或作为可信身份。
- 重读 PLAN 的 P0、通用完成定义及 PROGRESS 的 P0 评估。当前阶段未完成，P0.4 起仍待实施。真机跨版本保留数据未确认。

## P0.4–0.7：诊断链路与验收
- 根因：Application 没有保存未捕获异常；JankStats 以前只输出 logcat；关于页缺构建标识。现有入口、DataStore 键、数据库及 release 签名不改。回滚范围限于 diagnostics、启动安装点、调试设置/资源、构建字段与测试。
- `Diagnostics` 保留旧崩溃处理器，独立 IO 线程有界等待后必定转交系统；私有 noBackupFilesDir 存原子报告与提示标记，仅手动导出，经受限 FileProvider 分享。日志使用枚举事件和最近 200 条环形语义，不接收自由文本；堆栈保留异常类型、方法与行号，不导出可能含口令/路径的 message 或源文件名。不捕获 native tombstone、ANR 或系统强杀。
- 调试目录：日志等级、搜索、确认清除、导出；实验开关默认关，分别控制慢帧采样与不接收手势的 FPS/JankStats 浮层（每秒刷新，不宣称为硬件 dropped-buffer 计数）。帧率 badge 有 Preview 与 gallery 条目。上次异常提示可直接分享；关于页展示版本、revision、UTC、CI run。未重排非调试页面。
- `DiagnosticsTest` 验证容量/清除/嵌套异常脱敏；`DiagnosticStorageTest` 验证写入/确认/ZIP/清除及开关隔离。CI 启动脚本额外验证同签 APK 重装后私有探针文件仍存在，不以此声称异签 APK 可覆盖。真机分享目标、字体放大后完整布局、低存储与厂商系统杀进程未确认。
- P0 构建门禁通过（95c672b）：https://github.com/suntich/AuraMusic-New/actions/runs/50487119103 ，APK artifact 17309123422、单测 17309019954、lint 17309675885。实际 APK 签名、同签覆盖后的私有文件、API35 两次首屏、全模块单测和 lint 通过。独立 https://github.com/suntich/AuraMusic-New/actions/runs/50487119098 release/lint 通过，既有 gestures 失败，没有据此确认真机视觉。曾修复 Gradle java 名称冲突和品牌名翻译 lint；签名验证改为 Build Tools ApkVerifier 验证实际 APK，再取唯一证书 DER 的 SHA-256 比对，不依赖 CLI 文本。

## P1 已进入：1.1 根因与 1.2 根采样边界
- 用户指示 P0 后进入 P1。已重读 PLAN P1 和通用验收、PROGRESS P0 记录。七项诊断、文件定位、风险及回滚见 `docs/design/p1-glass-audit.md`。
- `LiquidGlassHost` 提供独立场景层与同级控件，禁止录制中的场景读取自身源；根 dock 迁入，仍保留页面与弹窗迁移边界。`GlassHostTest` 检查无自引用及重组时源身份稳定，不是 GPU 像素测试。完整 P1、真机视觉和性能未验收。

## P1 续：弹窗采样与材质端点
- 重读 PLAN P1、全局令牌、验收与 PROGRESS P0/P1。`GlassSheet` 原先记录纯底色，替换为仅跨独立窗口使用的场景源；半高层采样宿主，自己的已绘制内容另录一层供其子菜单使用，禁止行内回读。菜单/确认框继承窗口源。保持展开 sheet 的实底阅读模式、Kit 目录原件和 Modal 的返回/焦点行为。可独立回退本提交；跨 Window 坐标在特殊设备仍需实测。
- 共用 liquidGlass 材质改为 .04–.55 着色、2–24dp 模糊、有界非零透镜端点；有源且 API33+ 折射，31–32 blur，低版本/无源/降低效果走降级。通用 effects 构造被驱动拒绝时清除失效 RenderEffect 后尝试 blur。GlassStyleTest 添加六档 SDK、无源和端点断言，不替代 GPU 观感测试。Kyant catalog 原件未修改，不宣称其内置参数全部受 Aura 滑杆控制。

## P2 续：独立搜索与迷你播放器交互
- 重读 PLAN P2、P1 审计与 PROGRESS。根因：展开态将含 search 的全数组传给光学栏；迷你播放器只暴露点按，先前设备测试还把 search 当横拖终点。四标签与搜索现在分开；搜索选中时不错误高亮主页，左右滑释放触发前/后曲，新增独立偏好（默认开启，不改旧键）。上拉由指针距离驱动整个真实 Now Playing 层的 graphicsLayer，松开提交或回弹；原下拉关闭与播放按钮保留。减少效果时不做跟手拉伸。
- 手势和播放设置改动与 P1 材质独立提交，可按提交回滚。设备验证改为直接安装两个 APK 后跑 instrumentation，以便在卸载前取截图并上传原始结果。GlassSamplingTest 用不可直接看见的记录层切换红/蓝来区分真正采样与表面纯色；BrowseDockTest 保留横拖、30 次收展和 50 次目的地点击。该测试不等价于全部导航栈/真实手感验收。封面共享元素、目录控件滑杆一致性、10000 首帧耗仍需专项验证。
- P2.3 点按展开/收起时用 Compose SharedTransitionLayout + sharedElement 按 track ID 配对真实的 mini 和 cover hero；跟手拖动与降低动效不叠加共享动画。P1 资料库分类改为独立记录文字轨道、移动透镜采样该轨道的 GlassSegmentedControl，支持点按、拖动、Role.Tab、RTL 与大字体横向容器，并加入 gallery。未改变库过滤/排序键。
- 设备运行 50489013850（8ea1c30）已通过真实隐藏层采样、底栏基础操作和歌词截屏；该次底栏压力测试没有创建 host，不能误报为 catalog 透镜实测。新增第二条有 host 的 API35 测试专测官方透镜。跨标签边界被动观察触点且不消费事件；应用级触觉总开关默认开、独立持久化。
- 个人页顶部齿轮移到 LargeTitleScaffold 的同级 toolbarAction，读取真正的滚动列表而不是纯色 pageMaterial；画廊新增 toggle、slider 与可拖动分段。导航不再在根 Composable 读取每个滚动像素仅为了变换边缘高光；滞回方向触发改变后才更新。选择当前目的地不重复压栈。其余 inline 控件不可直接指向记录它们的父层。
- 参考上游 2.0.2 AdaptiveLuminanceGlassContent 的 onDrawBackdrop 方法，mini 只下采样当前控件背后 5×5 像素，已录制场景复用，读回限频并随组合取消；加入黑白背景翻转测试。播放进度/外观共用 GlassSlider，预览手势只在释放时提交，真实采样独立轨道。新增 10000 行窗口化渲染夹具导出 FrameMetrics p95/慢帧数量，不把模拟器帧耗当成真机零掉帧。
- `bdf2494` 验证：Actions 50490575423（APK 17310956274、单测 17311450932、lint 17310064451、固定签名与两次启动）；50490575384（release、lint、API 35 gestures，证据 17310514431）；50490574201（API 30/31/32/33 材质切换与 Dock 用例）全部绿色。制品内容本轮未能下载复核，未报告 p95 数字。仍未确认：跨标签多层栈进程重建、共享封面拖动取消/禁用、跨窗口菜单与半屏坐标、全画廊高对比与减弱效果、真机触感和复杂专辑图解码负载。
