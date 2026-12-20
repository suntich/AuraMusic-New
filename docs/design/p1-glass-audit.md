# P1.1 采样审计（基线 95c672b）

本轮重读 PLAN 第 0 步、阶段固定流程、全局设计、P1.1–1.8、总验收，以及 PROGRESS 的 P0 验证与限制。对照 Kyant0/AndroidLiquidGlass 标签 2.0.2 `LayerBackdropModifier.kt` 的 `ContentDrawScope.draw`：记录的是打标节点绘制的内容，不是整个 Window 的屏幕截图。不能把 `drawBackdrop` 的存在作为效果证据。

|核查|定位与结论|
|---|---|
|① 根采样源|`AuraNavGraph.kt:277–286,601`：dock 的 appBackdrop 录到 NavHost；页内 pageMaterial 只录一个纯背景 Box。后者即使走 shader 也没有图文可折射。不能把 appBackdrop 提供回其自身正在录制的子树。|
|② 内容下延|`AuraNavGraph.kt:283–296` 的 contentWindowInsets 为零，无 Scaffold bottomBar；`LargeTitleScaffold.kt` 将额外尾距交给 LazyColumn contentPadding。源码没有为全屏内容减去 dock 高度；逐页尾项可达性未实测。|
|③ 避免自采样|`LiquidMergingBottomDock` 与录制容器是兄弟；原 root 以手写嵌套维护此约束。P1.2 提取专用 host；子页面需要自身真实内容＋同级控制，不能借父导航层闭环。|
|④ 光学路径|`LiquidGlassModifier.kt:128–195`：有 backdrop、非 reduced、形状受支持时 31+ blur；33+ vibrancy、lens、色散；默认 level=0.5 的旧 tintAlpha=.58、blur=13dp，level=1 时完全不透明。这是实采样也可能看不见的第二个原因。catalog 底栏有自己的参数，不能声称统一受滑杆控制。|
|⑤ 嵌套|`AuraCatalog.kt:91–105`：GlassSheet 单建层并在子内容清空 Local，阻止同一材质递归；但它录的是自己的纯底色。不同 Window 的 sheet 实采样仍需专项验证，不能直接把外层 display list 当截图。|
|⑥ 降级与假玻璃|`LiquidGlassModifier.kt:198–210` 无源/旧 API/降低效果时走 tint+border；这是降级，不是折射。页内纯色采样与这种有意降级要分别处理。|
|⑦ 高光/按压|`LiquidGlassModifier.kt:154–176,194–201` 有边缘高光、阴影、可选 pressProgress。上游 LiquidBottomTabs 有拖拽专用效果；不能由一个按钮推断所有菜单与滑块都有一致反馈。|

## P1 首个改动边界
仅提取 `core/liquidglass/LiquidGlassHost.kt`、替换 `AuraNavGraph` 中 dock 的录制边界、增加 host 隔离测试。不修改 Kyant 源码、页面业务、导航目的地、签名或播放。风险是同级控制对齐或重复录制；可单独 revert 此提交恢复原 root。保留页内已有独立材质，后续按页迁移；弹窗跨 Window、录制开销、动态亮度、无障碍与 1 万首压力不能靠代码扫描验收。
