# Now Playing 专项参考登记（N0；没有导入第三方实现或素材）

|资料|实际核查/识别范围|使用边界|
|---|---|---|
|[YAQMC/amll-android](https://github.com/YAQMC/amll-android/tree/1a3e2c413af96001b0e2c01684e60437ba1438c2)|README、ARCHITECTURE、docs/USAGE.zh-CN、LICENSE-NOTICE、Gradle 文件。独立渲染器；宿主负责歌词解析、播放和 seek。LICENSE-NOTICE:5–8 要求按 AGPL-3.0-only 处理，**此 revision 无根 LICENSE**。|仅核查行为，不作 A 已授权的结论。|
|[amll-dev/applemusic-like-lyrics](https://github.com/amll-dev/applemusic-like-lyrics/tree/4d8e0270e95c49cb061599de9d08ecf93c0147eb)|AGPL-3.0-only；GitHub 的 Steve-xmh 同名仓库是 fork，默认分支 main-xmh。核对 packages/core、packages/docs 的歌词/背景入口；mesh 与 pixi 是不同 renderer，不能将其参数直接套给 Android。|只提取规格，参数见 np-spec；不复制 TS、CSS 或 shader。|
|[@kawarp/core](https://www.npmjs.com/package/@kawarp/core) / [better-lyrics/kawarp](https://github.com/better-lyrics/kawarp)|registry latest 1.4.0，元数据 MIT；思想参照，不作为依赖。MetrolistGroup/Metrolist 的 GitHub license 为 GPL-3.0；具体移植 PR 与实现未确认。|N3 自行设计封面预处理、域扭曲；128² 是方案目标，不是此次测出的 Apple 参数。|
|[dokar3/amlv](https://github.com/dokar3/amlv/tree/f2d9f2774ef465ed2f653970521c1df3cca6d895)|LICENSE 为 Apache-2.0。|仅结构参考，不能替代逐字引擎。|
|[alexzhirkevich/KLyrics](https://github.com/alexzhirkevich/KLyrics/tree/7e0db90fac816833996eff0a7eddf6f536a731a2)|LICENSE 为 MIT。|仅功能对照，无源码复制。|
|Apple [Materials](https://developer.apple.com/design/human-interface-guidelines/materials)、[Sheets](https://developer.apple.com/design/human-interface-guidelines/sheets)、[Menus](https://developer.apple.com/design/human-interface-guidelines/menus)、WWDC25 [323](https://developer.apple.com/videos/play/wwdc2025/323/) / [284](https://developer.apple.com/videos/play/wwdc2025/284/)|分别强调控制层/内容分离、限定上下文任务、上下文命令；323 是 SwiftUI、284 是 UIKit，均讨论 iOS **26** 框架设计而非 27 播放器几何。Android 7.0 具体构建和 iOS 27 横屏的同状态官方像素样本未确认。|不推断半屏高度或旋转转场；只以用户同状态图作为视觉基准，不提取字体、图标或图片资产。|

N2：历史记录曾选择路线 A。当前会话的分发选项留空，按公开分发处理。`docs/private-lyrics.md` 记录当前公共路线，仓库构建不链接 `refs/amll-android` 的源码。

## 2026-12-22：歌词页 P0 路线 A 追加记录（历史记录）

- 本次会话 T0.1 用户明确：**仅自用/不公开分发**。后续路线 A 只把 AMLL Android 作为本地私用模块评估/接入；不得公开分发含其源码或二进制的 APK。保留 `LICENSE`、版权与来源声明；「关于→开源许可」记录来源。
- 当前实际 checkout `/root/workspace/refs/amll-android` 的 HEAD 为 `911b07ffde9b31d4024a80e93016a24230060645`，根目录有 AGPL-3.0-only `LICENSE`；当前 checkout **无** `LICENSE-NOTICE.md`。旧记录中的 `1a3e2c413af96001b0e2c01684e60437ba1438c2` 是历史锁定 revision，不能把旧 notice 描述为当前存在的文件。
- 本轮只读评估，不 vendoring、不改构建；现有 `private-renderer/build.gradle.kts:4–5` 仍锁旧 revision 并要求 `LICENSE-NOTICE.md`，已如实记入 `docs/np-spec.md`，留给后续 P2 许可/接入任务处理。
- T2.1 后续已将 `refs/amll-android` 当前 revision `911b07ffde9b31d4024a80e93016a24230060645` 的 41 个 Java/Kotlin 源文件与 `AndroidManifest.xml` vendored 到仓库内 `private-renderer/src/main`，并原样复制 AGPL-3.0-only `LICENSE` 到 `private-renderer/LICENSE-refs/amll-android/LICENSE`（sha256 `67432cfd…`）。来源说明见 `private-renderer/VENDORED_SOURCE.md`；仅 `-PprivateAmll=true` 私用 debug 构建可包含该模块，普通构建不链接；关于页来源标签更新到 `911b07f`。这是路线 A 的私人本地接入，不改变 AGPL 义务边界。
- 合规边界（路线 A，私人本地）：AGPL-3.0-only 允许私人运行；若复制、修改或以其他方式传递给他人，必须按 AGPL 保留许可证/版权/修改声明并提供对应完整可构建源码、构建/安装脚本及适用安装信息（§6/§7/§13 视行为而定）。本结论不是法律意见；公开分发前必须另做完整许可审查。普通 APK 仍不链接私用渲染器。
- 参考项目边界不变：R2 `applemusic-like-lyrics`（AGPL-3.0-only）只提取行为/数值规格；R3 @kawarp/core 仅思想参照；R4 amlv（Apache-2.0）与 R5 KLyrics（MIT）仅结构/功能参考，未复制其源码或素材。不得使用 Apple 字体、SF Symbols、图标或参考截图素材。

## 2026-12-27：公开分发路线纠正

- 本次用户选择留空，按公开分发默认处理。已移除仓库内 `private-renderer` 与 `app/src/privateAmll`，并删除私有渲染器构建工作流。
- AMLL、AMLV、KLyrics、AndroidLiquidGlass 和 Orchard wiki 继续作为行为、数值或架构参考。当前构建仅使用 AuraMusic 自研歌词渲染器，不包含 AGPL 歌词引擎源码。
