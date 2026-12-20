# Now Playing 专项参考登记（N0；没有导入第三方实现或素材）

|资料|实际核查/识别范围|使用边界|
|---|---|---|
|[YAQMC/amll-android](https://github.com/YAQMC/amll-android/tree/1a3e2c413af96001b0e2c01684e60437ba1438c2)|README、ARCHITECTURE、docs/USAGE.zh-CN、LICENSE-NOTICE、Gradle 文件。独立渲染器；宿主负责歌词解析、播放和 seek。LICENSE-NOTICE:5–8 要求按 AGPL-3.0-only 处理，**此 revision 无根 LICENSE**。|仅核查行为，不作 A 已授权的结论。|
|[amll-dev/applemusic-like-lyrics](https://github.com/amll-dev/applemusic-like-lyrics/tree/4d8e0270e95c49cb061599de9d08ecf93c0147eb)|AGPL-3.0-only；GitHub 的 Steve-xmh 同名仓库是 fork，默认分支 main-xmh。核对 packages/core、packages/docs 的歌词/背景入口；mesh 与 pixi 是不同 renderer，不能将其参数直接套给 Android。|只提取规格，参数见 np-spec；不复制 TS、CSS 或 shader。|
|[@kawarp/core](https://www.npmjs.com/package/@kawarp/core) / [better-lyrics/kawarp](https://github.com/better-lyrics/kawarp)|registry latest 1.4.0，元数据 MIT；思想参照，不作为依赖。MetrolistGroup/Metrolist 的 GitHub license 为 GPL-3.0；具体移植 PR 与实现未确认。|N3 自行设计封面预处理、域扭曲；128² 是方案目标，不是此次测出的 Apple 参数。|
|[dokar3/amlv](https://github.com/dokar3/amlv/tree/f2d9f2774ef465ed2f653970521c1df3cca6d895)|LICENSE 为 Apache-2.0。|仅结构参考，不能替代逐字引擎。|
|[alexzhirkevich/KLyrics](https://github.com/alexzhirkevich/KLyrics/tree/7e0db90fac816833996eff0a7eddf6f536a731a2)|LICENSE 为 MIT。|仅功能对照，无源码复制。|
|Apple [Materials](https://developer.apple.com/design/human-interface-guidelines/materials)、[Sheets](https://developer.apple.com/design/human-interface-guidelines/sheets)、[Menus](https://developer.apple.com/design/human-interface-guidelines/menus)、WWDC25 [323](https://developer.apple.com/videos/play/wwdc2025/323/) / [284](https://developer.apple.com/videos/play/wwdc2025/284/)|分别强调控制层/内容分离、限定上下文任务、上下文命令；323 是 SwiftUI、284 是 UIKit，均讨论 iOS **26** 框架设计而非 27 播放器几何。Android 7.0 具体构建和 iOS 27 横屏的同状态官方像素样本未确认。|不推断半屏高度或旋转转场；只以用户同状态图作为视觉基准，不提取字体、图标或图片资产。|

N2：用户明确选择 A。仅私人 debug 可指定本机 R1 checkout；使用本仓库 Gradle 插件/BOM 构建独立模块，不执行上游发布脚本。参见 `docs/private-lyrics.md`。普通 APK 不含 R1 字节码。保留原始 notice，未将缺失的上游 LICENSE 描述为已存在。
