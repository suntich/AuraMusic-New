# 正在播放专项｜N0 证据基线（非视觉签收）

> 公开分发分支仅用自研渲染器。下文旧版私有模块与构建记录仅为历史证据。当前结论见文末 R7 复核。

仅评估；没有更改 UI、依赖、字体设置、数据库或播放器。序号是文件索引，不是系统版本的鉴定。1–8 为仓库历史参照，9–17 为本次工作区可读取的上传件；8、9 SHA-256 相同。不同应用、主题、机型或裁切不能合并成一组 Apple 像素令牌。优先级：同状态用户图 > 已核实的行为规格 > 提示词候选值。未提供同状态 Aura 截图时，不给相似度评分。

## 逐图观察

|图|页面状态|三项以上可见特征；用途/限制|
|---|---|---|
|1|图标，不是播放器|红粉底；白色音符外缘；左上暖色辉光。仅识别，不用作素材。|
|2|《情蛊》歌词，控制层显示|右上收藏/更多；亮字只覆盖句中一部分；临近上下行明显更暗；底部为播放三角。不能识别 TTML 或 YRC。|
|3|《情蛊》封面|画面上部铺满插画；标题块移到图下左侧；下一行显示艺人；底部进度与播放三键分行。|
|4|《情蛊》队列|顶端小封面；队列首项有底色；列表右侧有行把手；传输控制仍在底部。非半屏弹窗。|
|5|Karma 歌词间隙|顶部小封面；歌词区左侧三点；后方英文低对比；控制区三角播放键。不能量出呼吸周期。|
|6|Karma 封面|上部大片浅纸底；人像偏右而非居中方卡；下半向暗紫渐变；三角播放键。|
|7|Karma 队列|多行异色小封面；活动行红色浅底；每行右端把手；下方仍有进度/传输控制。|
|8|Karma 歌词，控制层收起|顶部仍留小封面和星标；当前英文两行亮白；过去/未来行暗且模糊；底部无传输键。不能证明自动触发。|
|9|与 8 同一图|相同顶栏、相同两行焦点、相同底部留白；不作为第二次测量。|
|10|《大鱼》歌词/音译参照|中文主行左对齐；下方小字拉丁音节；当前行局部发光；底部有进度与三键。非 12/17 同款设备基准。|
|11|《太聪明》封面播放态参照|上部人物居中；蓝色下缘过渡到暗紫；左标题右圆钮；中央为双竖线。|
|12|Loved By You，0:12 歌词|英文当前句断三行；紧贴下方灰色中文；头部小方图+两行信息；进度、传输、音量、工具分层。|
|13|主页推荐区（范围外）|横向卡片露下一张；最近播放为方形图；悬浮迷你播放器在导航上方。|
|14|thank u, next 专辑页（非播放页）|封面居中；粉色标题区；白色播放胶囊居中、左右圆钮。不能推导大封面暂停缩放。|
|15|资料库（范围外）|白底黑色大标题；左红图标、右箭头；最近添加为双列。不能据此指定歌词浅色态。|
|16|Horseback 大封面播放中|纸纹延展至两边；曲名与艺人左对齐；右侧星/更多圆钮；底部输出设备名。照片自身纸边不是 UI 分割线。|
|17|Loved By You，0:11 歌词|焦点英文两行；译文更小更暗；歌曲头右端两个圆钮；前一秒的句子与 12 不同。不是切歌。|

## N0.2 状态矩阵／补图

|状态族|有图或部分证据|缺失；不做设计判断|
|---|---|---|
|封面|播放中 16；3、6 中央三角是暂停态外观参照|同一曲同一设备播放/暂停成对图；长标题跑马灯全过程、无图、云端来源+音质/权限徽章。|
|歌词格式|2 有句内亮暗，12/17 有同曲换句；视觉不能鉴定源格式|注明 TTML、YRC、纯 LRC 各一份，空歌词页面、200 行以上长歌词滚动。|
|次行/声部|12/17 有翻译；10 有音译；5 有间奏点|翻译和音译同时显示、对唱、背景人声；间奏进出及时间轴。|
|控制|12/16/17 控件显示；8/9 底控隐藏但仍有顶栏；12/16/17 可见音量条|自动沉浸前后与触摸唤回、歌词更多菜单、长按行菜单、队列半高/拉满、音量按压或拖动态。4/7 不证明半屏。|
|切换|12/17 是相邻句；2–4、5–8 是不同终态|同一次切歌前中后、封面⇄歌词、下拉提交/取消的录屏（注明帧率），不能由不同裁切图反推速度。|
|版式|均为竖向手机（图标除外）；有深浅色调，但专辑图本身决定色彩|同曲明确标注的系统深/浅色、130%、减少动态/降低透明度；横屏、平板、折叠窗口。|

## N0.3 测量（原图 px，非 dp/sp）

像素原点左上，右/下边界不含。镜头留白、JPEG 噪声与字形抗锯齿均保留。先鉴别所有输入的尺寸、摘要与固定区采样，避免将缩略预览混作原图。最后一列是 x=[5%,95%)、y=[82%,86%) 的 RGB 通道均值，仅用于复查同一画布，并非背景色令牌。

|图|文件时间片|画布|SHA256 前10|固定区 RGB|
|---|---|---|---|---|
|1|图标|2048×2048|1095b76258|233,46,94|
|2|2026-12-14-18-03-59-56|1240×2772|52794fb7c0|59,44,44|
|3|2026-12-14-18-04-04-48|1240×2772|6d4bbe4788|43,40,36|
|4|2026-12-14-18-04-11-39|1240×2772|627a1592af|42,42,33|
|5|2026-12-16-04-05-15-70|1240×2772|ecf99911a9|61,51,62|
|6|2026-12-16-04-05-25-89|1240×2772|f2e4906e41|67,44,51|
|7|2026-12-16-04-05-32-11|1240×2772|5c15524d24|70,43,44|
|8|2026-12-16-04-06-21-68|1240×2617|dff31cecb3|88,64,66|
|9|2026-12-16-04-06-21-68|1240×2617|dff31cecb3|88,64,66|
|10|2026-12-16-05-03-07-21|1240×2772|e133b28328|67,75,58|
|11|2026-12-16-05-03-15-48|1240×2772|5ecab7c419|78,58,58|
|12|2026-12-19-19-41-06-83|614×1332|74520c2802|26,60,41|
|13|2026-12-19-19-56-45-06|887×1861|706d2c154e|194,194,194|
|14|2026-12-19-19-57-24-09|893×1863|cab41632d4|143,117,131|
|15|2026-12-19-19-58-17-72|892×1860|71c4874c0f|203,213,226|
|16|2026-12-19-20-00-07-14|869×1758|013ab9d246|123,118,111|
|17|2026-12-19-20-02-34-53|622×1325|8d7f97a43e|25,59,40|

### 可执行的目标几何与误差边界

- 17：高亮墨迹 bbox `(47,359,431,399)`、`(46,414,366,451)`；左缘约 **7.4% 屏宽**，首行顶约 **27.1% 屏高**；行顶差 55px，白墨之间空 15px。12：三行左缘 49–50px（8.0%），首行顶 364/1332=27.3%，行顶差 54/61px。这里是**屏幕**分母，不是排除顶栏和控制层后的歌词视口，不能拿 27% 取代引擎 alignPosition。17 末行右留白 256px 主要是换行结果，不是右侧 padding。词句不同，不能由此证明字体缩放倍率。
- 16：纸纹背景覆盖屏宽（约 1.0W，从顶边进入，顶部约 0px）；**独立 artwork 矩形的下界和标题间距不可分离**。曲名可见亮墨高约 33px（y949–981），艺人主要亮墨高约 32px（y1001–1032），行顶差约 52px；这不是字体标称字号。进度条在 x=78 的半峰亮度区为 y1114–1128，厚约 15px，中心约 63.8%H。
- 16：上一首/暂停/下一首可见白墨分别 84×47、64×85、84×47px；中心 x=204、434、664，中心距 **230/230px**。17：分别 55×30、42×55、55×30px；中心 x=152.5、306、458.5。12：55×30、43×56、55×30px。它们不是触控矩形，不能据此缩小 48dp 触区。
- 12/17：半透明进度轨不是纯白，阈值 220 会测空，不应当作厚度 0。17 在 x=55、y=[65%,69%) 的灰度局部半峰区 y877–886（10px）。标题墨迹、歌词亮行、译文、远行肉眼可区分；没有原始背景层，**字号比、渲染 alpha 与 blur 半径不可唯一反解**。需同句前后帧/原始未裁图，不用低对比像素硬推 alpha。
- 1、13–15 为非目标状态，播放器几何不适用。2–11 是历史/异机辅助材料：未作为 27 版主几何基线；其字号、进度、封面顶距等的跨版本可比性未确认。截图未提供 dpi、缩放、可用窗口 inset、透明图层、字号或时间曲线。未列出的尺寸均为**未确认**，不默认为零。

**复测脚本**（Python + Pillow；历史仓库目录与上传件目录同文件名排序；输出墨迹包围盒而非 UI 布局矩形）：

```python
from PIL import Image,ImageStat
from pathlib import Path
from itertools import groupby
import hashlib
files=sorted(Path('public/assets/aistudio').glob('*.jpg'))+sorted(Path('/tmp/arena-coding-uploads').glob('*.jpg'))
for i,p in enumerate(files,1):
 im=Image.open(p).convert('RGB');w,h=im.size
 band=im.crop((int(.05*w),int(.82*h),int(.95*w),int(.86*h)))
 print(f'|{i}|{p.name.split("_")[1] if i!=1 else "图标"}|{w}×{h}|{hashlib.sha256(p.read_bytes()).hexdigest()[:10]}|'+','.join(str(round(x)) for x in ImageStat.Stat(band).mean)+'|')
 if i in (12,16,17):
  def measure(label,box):
   x0,y0,x1,y1=[int(t*(w if j%2==0 else h)) for j,t in enumerate(box)]
   mask=im.crop((x0,y0,x1,y1)).convert('L').point(lambda v:255 if v>=220 else 0);rows=[y for y in range(mask.height) if sum(mask.crop((0,y,mask.width,y+1)).getdata())>=6*255];groups=[]
   for _,block in groupby(enumerate(rows),lambda t:t[1]-t[0]):
    ys=[y for _,y in block];b=mask.crop((0,ys[0],mask.width,ys[-1]+1)).getbbox();groups.append((x0+b[0],y0+ys[0],x0+b[2],y0+ys[-1]+1))
   print('MEASURE',i,label,box,groups)
  if i!=16:measure('高亮歌词',(.045,.24,.94,.4));measure('标题',(.25,.11,.74,.157))
  else:measure('曲名/艺人',(.06,.525,.58,.60))
  measure('进度亮段',(.05,.62 if i==16 else .653,.94,.65 if i==16 else .68))
  for l,a,b in [('前',.16,.36),('中',.43,.58),('后',.64,.86)]:measure('播放区'+l,(a,.72,b,.826))

```

## N0.1 源码审计与差异（路径以 b438bb7 为准）

|环节|证据与已有行为|差异/风险；下一阶段验证|
|---|---|---|
|来源→播放项→歌词|`app/.../AuraMusicViewModel.kt:564–571,1247–1283,1338–1347` 当前曲、下一首预取、手动锁定；`data/LyricSession.kt:8–20` ID+serial；`navigation/AuraNavGraph.kt:126–127,685–687` 过滤不同曲。`core/lyrics-ttml/.../model/LyricModels.kt` → `parser/{TtmlParser,LrcParser,AmllLyricOptimizer}.kt` → `resolver/LyricRepository.kt`。|不能诊断成「完全没有防串词」。N1 核查 A→B→A、超时/取消、ruby/音译时间无损、平台优先级。|
|时钟→渲染|`core/lyrics-ttml/.../ui/AppleMusicLyricsView.kt:234–250,345–369,623–718,751–834`：帧读取位置、自定义可见视口、主行 spring、单行 offset、分档 RenderEffect、声部与小字；有点按/长按/手动跟随。|不是单纯全列表平移，也不是没有模糊。当前非焦点 0.96、距离×45ms 上限 380ms 的偏移脉冲不等于按目标位置分行传播；量化模糊可达 12dp。倍速、buffer、显式 seek 与 draw 阶段分离未确认；N1/N2 独立测。现文件 1389 行，修改前按时钟、布局、行绘制拆分。|
|封面/转场|`app/.../ui/nowplaying/PlayerArtworkStage.kt:254–273,356–386`：沉浸层 .88 暂停缩放，Offscreen/DstIn 羽化；另一模式明确 18dp 圆角裁切。`NowPlayingScreen.kt:306–310,368,446,579,630`：横向双栏门槛、AnimatedContent、歌词 key。`ui/components/{AnimatedAlbumArtwork,PlayerArtworkTransition}.kt` 动图生命周期与 mini 转场。|已有羽化，不保证与标题**整页**无缝；非沉浸模式仍是独立卡片。mini→封面共享不等于封面→歌词小封面共享。横屏代码存在但没有目标横屏实拍。N4 同曲暂停/播放与 1px 边缘剖面验证。现入口 887 行，触及时先拆。|
|背景|`core/liquidglass/.../MeshGradientBackground.kt:322–354,378–424` 有动画门控、限帧、低分辨率缓冲；`NowPlayingScreen.kt:312–345` 背景记录在控件之下。|不是纯静态；当前基于 palette 的着色不能视作已做过 128² 封面纹理 Kawase。N3 分别测纯黑/白封面、暂停/省电/息屏、shader 失败和文字局部对比。|
|控件/手势|`NowPlayingScreen.kt:277–305` 触摸 Initial 与闲置；`PlayerTransportDeck.kt` 播放、进度、工具；`PlayerDismissGesture.kt` 区分松手和取消；`ImmersiveArtworkControls.kt` 系统栏；`PlayerQueueStage.kt` 全页队列；`NowPlayingSheets.kt` 菜单/睡眠/手选；`AudioSignalPathSheet.kt` 输出和音量；`TrackInfoSheet.kt` 信息。核心 `GlassSeekSlider.kt`、`LiquidGlassModifier.kt`、`app/.../ui/components/AuraCatalog.kt` 为材质和 sheet 入口。|存在真实玻璃不表示所有控制统一。16、17 有常驻音量条，现音量在输出面板；全页队列不是 5.6 半高。隐藏用条件组合不能证明弹簧淡入；预测返回、全菜单、玻璃观感未确认。N5 不替换搜词/分享/调偏移/Auto Mix 行为。|

**测量证据的下一步**：同曲、同状态、同宽高比并排记录参考与 Aura；按全屏归一化后另建歌词视口坐标，记录 inset/密度/字体缩放。没有运行时配对帧，本表是结构差异，不是视觉签收。回滚：本阶段只含文档，可逐提交回退，不触碰业务数据。

## N0.4 参数溯源及许可证门禁

锁定的参考提交见 `credits.md`。R2 core 相对路径前缀 `packages/core/src/lyric-player/`：`base/timeline.ts:6` 最小间奏间隙 7000ms；`base/index.ts:122,284` 对齐比例 .35、扫光宽度 .5；`dom/animation/mask/animator-web.ts:76` 宽度相对于字高，不是屏宽。`base/index.ts:967–995` 起始错峰间隔是 **50ms**（禁用时 0），经过焦点后乘 1/1.05，并非固定 35ms。固定提前 120ms 未在该段确认。`base/scroll.ts:26` 恢复对齐延迟 500ms；R1 `amll/src/main/java/dev/yaqmc/amll/ui/AMLLStyle.kt:63–66` 为 5000ms，不能把两者混作同一上游版本。

R1 同文件 22–28、41–45、54–73：SemiBold，主行 1/.97，背景行非活动 .75（排版本身另 .70），窄屏边距 20dp、宽屏 1em，字级渐变 1em，焦点中心 .35。R2 与目标设备静帧优先；这些不是 Apple 官方数值。5dp/400ms 模糊、120/35ms、500ms 无弹簧回退、截图所用单词遮罩/长音参数没有这组静帧的定量验证，不认定为验收基准。

宿主 `app/build.gradle.kts` minSdk 24、compile 37.2、Java 字节码 11；`gradle/libs.versions.toml` AGP 9.5.3、Kotlin 2.4.21、Compose BOM 2026.02.00，Backdrop 2.0.2；Gradle 9.9.3，CI JDK 21。R1 `build.gradle.kts:1–6`、`amll/build.gradle.kts:8–21,53–59`、wrapper：AGP 8.13.0、Kotlin 2.2.20、compile 36/min 26、Java/Kotlin 21、BOM 2026.06.00、Gradle 8.14.3。BOM 不等于 resolved artifact。A 的两种技术方案：独立源码模块套用宿主工具链 + CI 检查 dependencyInsight、ABI、API24/25 守卫（成本高但可控）；预编译 AAR（接入快，但 minSdk/元数据及传递版本风险，不能通过 overrideLibrary 强行绕开）。若 A，优先前者，保留 24/25 自有 renderer，许可和可编译性未证实前不集成。

**当前默认 B**：仅登记可观察行为，用自己的数据模型/Compose 代码，不移植实现表达。A 的私人本地运行一般不因运行而要求公布源码；一旦传递副本，应保留许可证、版权、修改声明，按 AGPL 为接收者提供对应版本完整可构建的源码、构建/安装脚本和适用的安装信息；同一结合作品的许可兼容性需要评估，不能只列链接或 NOTICE。修改版通过网络供远端用户交互时另有 §13 提供对应源码的义务。R1 缺完整根 LICENSE；NOTICE 不能证明作者掌握所有再许可权。若将来改变分发方式，先审查或继续 B。

## 仓库快照、遗留项与阶段门禁

分支 `arena/fe3d6faa-auramusic-new`。进入本轮前 10 次提交（新→旧）：
- `b438bb7` Release AuraMusic 1.5beta (versionCode 5) with verified, clearly labeled APKs
- `e2b3bd7` Merge pull request #3 from suntich/arena/fe3d6faa-auramusic-new
- `0ba9145` Verify inherited text pixels across appearance changes and retain font picker across document selection
- `5a41ddd` Propagate dark-surface ink and persist selectable device and licensed PingFang fonts
- `30e7910` 记录 P5/P6 回归、Auto Mix 与艺人规则验收边界
- `e9ac62f` Verify daily mix isolation, ICU search spellings and musical key edge cases
- `53a6bab` B5/B6: normalize musical keys conservatively and rebuild only paged artist columns
- `c9ec5e3` P5/P6 A14: play deterministic on-device daily mixes from local history and audio analysis
- `317dedf` P5: verify decoded cover pixels during an active library scroll and circular compact artwork
- `6a55b8c` P6 S4: index romanized metadata off the UI thread for search, sorting and library initials

未实现/未确认清单：本轮没有新增状态画廊（N0.5 不改 UI；N7 建立固定 fixtures）；未用新代码代替 R1；不会用历史 APK 或上游截图证明本阶段像素一致。关于页来源可定位 `SettingsScreen.kt:261`，本阶段未人工逐设备打开。后续同曲同时间用深浅色、130%、减少动态和降低透明度捕获同一窗口；真机开启设置→调试→帧率浮层，记录型号/刷新率/时间点，导出脱敏日志和录屏。没有这些证据不签收触感、玻璃、断网、旋转和 60/90fps。N1 与之后阶段尚未获准。

## T0 — 歌词页 1:1 与全局 UI 统一（P0 评估，仅文档，未改 UI）

范围：本文件是上一轮 Now Playing/N0 基线的延续。本轮只做 `T0.1–T0.6` 的只读评估；下列行号以本次追加时的磁盘源码（HEAD `e8529b1` 加未提交工作区）为准，不把旧记录的行号当作现况。

### T0.1 路线与许可证门禁

- 已向用户提问「这个 APK 是否会公开分发？」，用户选择 **A：仅自用，不公开分发**（本次会话确认）。
- 因此 P2 可按路线 A 将 `refs/amll-android` 作为独立模块 vendored；仍须保留其 `LICENSE` 与 NOTICE/归属，在「关于→开源许可」写明来源，并保持普通构建不受影响。不得把私用渲染器作为公开发行物。
- 当前 `refs/amll-android` checkout：`911b07ffde9b31d4024a80e93016a24230060645`，根目录有 `LICENSE`（AGPL-3.0-only，34521 字节），**没有** `LICENSE-NOTICE.md`（旧 N0 记录的是 revision `1a3e2c...`，已不适用于当前 checkout）。因此这里引用的是当前 checkout 的许可证事实，不能把旧 revision 的 notice 事实当作当前事实。
- 现有私有接入事实：`settings.gradle.kts:38` 仅在 `-PprivateAmllDir` 时加入 `:private-renderer`；`app/build.gradle.kts:19–20,28–29,79,104` 切换 source set、`minSdk` 与 `PRIVATE_AMLL`；`private-renderer/build.gradle.kts:4–5` 锁定旧 revision 并检查 `LICENSE-NOTICE.md` 与 `amll/src/main/java`。当前 checkout 缺该 notice 会让这条旧守卫失败，**未修改**它，留给许可/接入任务处理。
- 许可证路线 A 的边界：运行时/私人调试使用；保留版权与许可证文本；若将来向他人传递二进制或源码，先做 AGPL 对应源码、安装信息与同一结合作品许可审查；不把「仅自用」扩展为公开分发。
- 参考登记已在 `docs/credits.md` 追加本轮路线与 revision 说明；本轮未复制 AMLL 源码、Apple 字体、SF Symbols、图标或截图素材。

### T0.2 现有歌词页/正在播放页文件、状态流、手势

行数是当前磁盘行数（`wc -l`，只读；不是构建结果）。下表优先列本轮直接涉及的 UI 与渲染文件：

|文件|职责|行数|
|---|---|---:|
|`app/src/main/java/com/aura/music/ui/nowplaying/NowPlayingScreen.kt`|Now Playing 容器；竖屏/横屏分支、图层、封面/歌词/队列切换、闲置沉浸、更多弹窗入口|842|
|`app/src/main/java/com/aura/music/ui/nowplaying/PortraitLyricsPage.kt`|竖屏歌词页外壳；小封面头、固定控制区、两枚歌词工具键|91|
|`app/src/main/java/com/aura/music/ui/nowplaying/PlayerTransportDeck.kt`|标题/艺人信息条、进度条与时间、三键传输、底工具行、材质按钮|595|
|`app/src/main/java/com/aura/music/ui/nowplaying/PlayerArtworkStage.kt`|沉浸封面羽化/暂停缩放、圆角封面、封面点按/横滑手势区、顶部把手|399|
|`app/src/main/java/com/aura/music/ui/nowplaying/PlayerDismissGesture.kt`|下拉关闭距离/阈值/取消回滚|30|
|`app/src/main/java/com/aura/music/ui/nowplaying/LyricPlaybackRails.kt`|歌词页独立时间滑杆、音量滑杆与质量徽章|87|
|`app/src/main/java/com/aura/music/ui/nowplaying/PlayerQueueStage.kt`|全页 Playing Next 队列；非半高弹窗|195|
|`app/src/main/java/com/aura/music/ui/nowplaying/NowPlayingSheets.kt`|更多 Popover、手动搜词/本地文件稿、睡眠定时 Sheet、歌单 Sheet|1204|
|`app/src/main/java/com/aura/music/ui/nowplaying/AudioSignalPathSheet.kt`|输出/音质/音效/倍速 Sheet|312|
|`app/src/main/java/com/aura/music/ui/nowplaying/ImmersiveArtworkControls.kt`|系统栏沉浸开关（`ImmersiveBars`）与动态封面选择器|51|
|`app/src/main/java/com/aura/music/ui/nowplaying/TrackInfoSheet.kt`|歌曲来源/质量徽章辅助与信息 Sheet|41|
|`app/src/main/java/com/aura/music/ui/components/PlayerArtworkTransition.kt`|`SharedTransitionLayout` 范围与 `transitionCover` 修饰符|27|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/ui/AppleMusicLyricsView.kt`|普通构建的歌词视图；SubcomposeLayout、焦点动画、逐字绘制、选择/长按/手动滚动|763|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/ui/LyricTimeline.kt`|活跃行二分查找、模糊档位、`rememberLyricClock` 帧读取|127|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/ui/TimedLyricInk.kt`|逐字 `DstIn` 渐变遮罩绘制|93|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/ui/LyricRowDrawing.kt`|间奏三点、分享卡片预览、选择操作条|228|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/model/LyricModels.kt`|`LyricLine`/`LyricSyllable`/`RubyWord`/`ParsedLyrics`/默认配置|135|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/parser/LrcParser.kt`|LRC/ELRC 解析|312|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/parser/TtmlParser.kt`|TTML 解析|122|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/parser/AmllLyricOptimizer.kt`|行校准、声部约束、均衡换行单元|375|
|`core/lyrics-ttml/src/main/java/com/aura/lyrics/resolver/LyricRepository.kt`|本地/缓存/插件候选解析|243|
|`core/audio-engine/src/main/java/com/aura/audio/MediaTimeAnchor.kt`|单调时钟外推的 12 行锚点|12|
|`core/audio-engine/src/main/java/com/aura/audio/DualDeckPlayerManager.kt`|播放器状态、`liveMediaTimeMs`、MediaTimeAnchor 采样|1111|
|`app/src/main/java/com/aura/music/AuraMusicViewModel.kt`|歌词请求、下一首预取、状态过滤、手动选词/锁定/翻译|2447|
|`app/src/main/java/com/aura/music/data/LyricSession.kt`|按 trackId+serial 拒绝迟到回调的会话|21|
|`app/src/main/java/com/aura/music/ui/nowplaying/`（`app/src/privateAmll/java`）`PlayerLyricStage.kt`|路线 A/私用源码集的 AMLL Compose 包裹；当前只在私用构建使用|103|
|`app/src/main/java/com/aura/music/ui/nowplaying/`（`app/src/standardLyrics/java`）`PlayerLyricStage.kt`|普通构建的 LyricsView 包裹|15|

**主要状态流**：`DualDeckPlayerManager.state`/`liveMediaTimeMs` → `AuraMusicViewModel` 的 `playbackState` 和 `livePositionMs` → `NowPlayingScreen(positionProvider = stablePositionProvider)`；歌词从 `lyricState` 的 `ParsedLyrics` 来，`AuraNavGraph.kt:126–127,684–699` 以 `sameSong` 过滤不同曲；`PlayerLyricStage` 再将 `ParsedLyrics` 交给 AMLL 或 `AppleMusicLyricsView`。`LyricSession` 在 `begin()` 清空并递增请求，`publish()` 校验 trackId 与 serial。切歌采集见 `AuraMusicViewModel.kt:562–566,1272–1280`；已有用 `lyricLoad?.cancel()` 和请求校验，不能笼统称为「完全没有防串词」。不过预取只在 `positionMs >= duration/2` 时触发（`567–573`），下一首提前或切得很快时仍可能来不及预取。

**手势**：`NowPlayingScreen.kt:294–304` 用 `PointerEventPass.Initial` 读取触摸并重置闲置；`PlayerDismissGesture.kt:12–30` 为下拉关闭，阈值 72dp，取消/松手归零；`PlayerArtworkStage.kt:187–196,339–348` 点按封面播放/暂停、横滑 ±120px 上/下一首；`PortraitLyricsPage.kt:54` 小封面点回封面；`AppleMusicLyricsView.kt:367–416` 手动拖动/松手惯性、`581–602` 点行跳转和长按进入选择；`PlayerTransportDeck.kt:320–333` 进度条拖动/释放 seek；`LyricPlaybackRails.kt:46–82` 独立时间与系统音量滑杆。

### T0.3 「为什么现在不像 Apple Music」逐条诊断

|核查项|当前代码事实与根因|结论/下一步|
|---|---|---|
|歌词是否整体平移，还是逐行弹簧/错峰|**不是整体平移**。`AppleMusicLyricsView.kt:257,295–335,505–542,567–580` 有 `scrollOffsetAnim` 主滚动、每行 `alphaAnim/scaleAnim`、`graphicsLayer` 和 `cascadeOffsetAnim`；但主滚动是 `spring(dampingRatio=.80, stiffness=148)`（320 行），每行级联是「偏移 9dp + 距离×2.5px 的脉冲后归零，延迟 distance×45ms 最大 380ms」（527–538 行），不是目标位置逐行传播。私用 `PlayerLyricStage.kt:69–88` 直接使用上游 `AMLLPlayer`，但覆盖 `alignAnchor = Top`、`horizontalPadding=0dp`、`fontWeight=Bold`、关闭 word emphasis，并采用自己的 fixed style。|普通版需改为逐行目标偏移/弹簧和真实错峰；私用版要按截图重新标定 style，不能因存在上游就判为已对齐。|
|逐行模糊、缩放、透明度分级|**已有但非目标参数**。`LyricTimeline.kt:62–85` / `AppleMusicLyricsView.kt:219–234,483–524` 有距离 1–6 的量化 0/2/4/6/8/12dp RenderEffect，透明度 1/.56/.36/.22/.14，非焦点 .97；默认 `maxBlurDp=8.5`、`alignPosition=.33`、`syllableScaleBoost=1.03`、`syllableSpringDamping=.72`（`LyricModels.kt:84–86,110–114`）。|档位上限、缩放和焦点锚点需以上游源码及截图重新校准；普通版没有跟着静态截图测量。|
|逐字高亮是整行变色还是连续扫光|**普通版有真实连续扫光**：`TimedLyricInk.kt:59–91` 用 `Text` 塑形后按 `syllable` 时间对每个字形/路径做 `DstIn` 水平渐变遮罩，当前行才绘制；`LrcParser` 对无字级时间的行只产生整行 syllable，不能把纯 LRC 判成逐字。私用版由上游 `AMLLPlayer` 负责逐字遮罩。|行为存在，不等于截图宽度、字重、长音强调、ruby/音译已对齐；需把 `wordFadeWidth` 默认 .72 与上游默认 1em 的差异纳入 P2 参数校准。|
|背景是否静态|**现有背景不是静态**：`MeshGradientBackground.kt:276–285,294–323,337–359,361–391` 在播放、前台、省电检测允许时按目标 FPS 推进 `fluidTime`；API 33+ 用 `CoverField.kt:9–42` 128² 封面采样+对角采样+可分离 tent 软化，再在 `coverShader`（46–56）做 AGSL 域扭曲。API≤32 或无色封面退到径向色块兜底。但 `prepareCover` 的「颜色校正」只是每通道 clamp，未确认是否满足设计系统的饱和度/亮度限制；`CoverField.kt:21–29` 的对角叠加不是规范的 Kawase 多层 pass；`NowPlayingScreen.kt:317–329` 的 mesh 同时接收 palette 和 cover，路径需要继续核对。|不是「静态背景」缺陷，而是背景数值/素材/对比度/降级与目标未确认；P3 需要单独验收 128²、Kawase/域扭曲、限帧与省电。|
|封面硬矩形、暂停回缩后是否失去羽化、底部与标题是否割裂|默认封面是 `HalcyonCoverStyle.IMMERSIVE_LARGE`（`AuraPreferencesRepository.kt:194`）。`PlayerArtworkStage.kt:242–284` 的沉浸 hero 用 Offscreen + 纵横 DstIn 渐变，暂停缩放 .88（`254–255`），不是硬矩形；普通圆角封面 `311–386` 为 18dp 圆角、暂停 .88、阴影 30→4dp。`NowPlayingScreen.kt:317–345` 背景层和前景层是分开的，`PlayerTransportDeck.kt:111–178` 标题/艺人由 `showInfoBar` 在 deck 内绘制，`isImmersiveOverBlur` 仅给文字加 textShadow；没有看到封面底边与标题行之间可逐像素验证的合成层约束。截图 `20-00-07` 的封面/背景过渡是参考，当前实现是否无割裂未在设备上确认。|已有羽化和 .88 回缩，不应误报完全缺失；P4 仍需测量羽化段、检查半像素缝隙与整页合成层，并以真机截图验收。|
|切歌时歌词是否停留上一首|**有防护**：`LyricSession.kt:13–19` 的 serial+trackId 校验、`AuraMusicViewModel.kt:562–566,1272–1280` 的取消/重新加载、`AuraNavGraph.kt:126–127,684–699` 的 `sameSong` 过滤都已存在；快速连切时 `beginLyrics` 取消旧 job、递增请求并清空。不能把历史现象原样复述成当前必然缺陷。仍有两点未确认：`PlayerLyricStage` 以 `key(lyrics)` 组合时旧歌词对象/加载态切换的视觉瞬态，以及半程预取对快速连切的覆盖。|P1.2 要写竞态测试并验证真实视觉清空/加载态，不能只靠源码判断已修好。|
|横屏是否并排|**已有并排代码**：`NowPlayingScreen.kt:307–311` 判定 `isWideLandscape = maxWidth>=900dp || (maxWidth>=600dp && maxWidth>maxHeight)`；`349–468` 左封面/右歌词（0.46/0.54 权重），`469–486` 竖屏歌词用 `PortraitLyricsPage`。但状态栏/导航栏 padding、歌词右边距与截图未实测，横屏没有目标实拍。|不是完全没有横屏；P4.6 需在目标横屏实拍、旋转/Activity 重建下验证播放与歌词位置不丢。|
|整体观感未统一的额外事实|竖屏歌词壳在 `PortraitLyricsPage.kt:41–43` 硬编码四段深色渐变，而 `NowPlayingScreen.kt:317–329` 同时在底下绘 `MeshGradientBackground`，导致歌词页视觉可能被壳的硬渐变遮盖/叠层，无法证明「彩色只来自封面向下渐隐」；这也是需要 P3/P4 一起处理的证据。|后续先统一背景所有权，避免一边动态 mesh、一边硬编码渐变。|

### T0.4 状态矩阵与缺图

已找到的本地参考图（均只读，未复制到仓库）：`/sdcard/Pictures/Screenshots/` 内 `12`（19-41-06，0:12 三行歌词）、`17`（20-02-34，0:11 两行歌词）、`16`（20-00-07，沉浸封面/Horseback）、`10`（05-03-07，大鱼歌词/音译）、`11`（05-03-15，太聪明封面）、`13`（19-56-45，主页推荐/底栏）、`14`（19-57-24，thank u,next 专辑）、`15`（19-58-17，资料库）。仓库 `public/assets/aistudio/` 还有 `2–8`（2026-12-14/16，历史 Aura 画面对照）。这些不是每个目标状态的同设备同时间成对截图。

|状态族|已有证据|仍缺、P0 不做设计判断|
|---|---|---|
|封面模式|16（沉浸封面播放态）、11（封面/暂停视觉参照）、3/6（历史）|同曲同设备播放/暂停成对图；长标题跑马灯、无封面、无网络/解码失败；封底到标题的局部剖面|
|歌词模式|12/17（两种英文焦点行，有翻译）；10/5/2/8（历史或异机）|纯 LRC 逐行、无歌词、逐字 TTML、音译与翻译同时、ruby、对唱、背景人声、间奏进/出、长歌词 200+ 行、歌词解析失败|
|控件与沉浸|12/17 控件显示；8/9 控件隐藏的历史图|自动沉浸前后同曲同时间、触摸唤回、拖进度条/菜单打开时不隐藏|
|菜单/弹层|无目标截图|歌词「•••」菜单、手动搜词面板、队列半高弹窗、睡眠/歌单/输出面板、选择态操作条|
|切换|12 与 17 只证明换句前后，不能证明滚动曲线|切歌前/中/后、封面⇄歌词共享转场、横屏⇄竖屏、下拉关闭提交/取消|
|版式与可访问性|无|横屏并排、深浅色同状态、字体 130%、减少动态、降低透明度、TalkBack/TTK、状态画廊|

### T0.5 截图实测（Python PIL；原图 px，不是 dp/sp）

脚本：`scripts/measure_lyrics_reference.py`，可复现命令见文件头；输入为 `/sdcard/Pictures/Screenshots/` 的 12/16/17。阈值法测量的是墨迹 bbox（含 JPEG 抗锯齿），不是标称字号、触控框、dp 或动画参数；不可唯一反解的内容明确写「未确认」。

- **图 12**：614×1332。活跃行行组 y=(363,396)、(418,454)、(478,519)；活跃歌词左墨迹 x=49–50，左内边距约 **7.6%–8.1% 屏宽**（不是屏高）；焦点行中心约 y=369/1332=**27.7%**（整个截图高度，不是歌词视口）。活跃行墨迹高 33–41px；相邻行顶差 55、60px。翻译行 bbox `(48,536,500,563)`（受背景亮度影响，边界为候选）。小封面高对比彩色包络 `(46,129,154,235)`，宽约 108px = **17.6% 屏宽**，顶部 y≈129 = **9.7% 屏高**（暗部不可分离，这是下界近似）。标题墨迹高约 22px、艺人高约 16px。进度条轨道 y=886–894、厚约 9px，中心 y≈890=**66.8% 屏高**；已播放段约 43px 宽。三键墨迹 bbox：左 `(129,1025,185,1057)`、中 `(290,1013,333,1069)`、右 `(438,1025,493,1057)`；中心 x 157/311.5/465.5，中心距约 154px。
- **图 17**：622×1325。活跃行行组 y=(359,400)、(413,455)；活跃歌词左墨迹 x=46，左内边距约 **7.4% 屏宽**；焦点行中心 y≈379/1325=**28.6% 全图**。相邻行顶差 54px。翻译行 bbox `(44,474,284,499)`。小封面彩色包络 `(42,126,150,232)`，宽约 108px = **17.4% 屏宽**，顶部约 9.5% 屏高（暗部近似）。标题墨迹高约 22px、艺人约 17px。进度轨道 y=877–886、厚约 9px，中心 y≈881.5=**66.5% 屏高**；已播放段约 41px。三键中心 x 152.5/305.5/458.5，中心距约 153px。
- **图 16**：869×1758。封面在浅色背景上从顶边铺满（x=1 起，屏幕两侧约 1–2px 黑边是素材/裁切；下方封面内容渐隐进背景，无法从墨迹唯一分离封面实际矩形底边，故「封面底部到标题间距」为**未确认**）。标题墨迹 bbox `(73,950,284,981)`（亮墨，高约 31px）；艺人 bbox `(72,1001,340,1040)`（高约 39px；含下行/抗锯齿）；标题顶到艺人顶差约 51px。进度条轨道 bbox/行 `(y=1114–1128)`，厚约 **15px**，中心 y≈1121.5=**63.8% 屏高**；已播放白段 x≈70–213。三键墨迹 bbox：左 `(162,1307,246,1354)`、中 `(402,1288,466,1373)`、右 `(622,1306,706,1354)`；中心 x≈204/434/664，中心距约 230/230px。
- **不可从这些静帧唯一确定的项**：标题/艺人标称 sp、行距的标注值、封面圆角/羽化半径、焦点行占歌词视口高度（只测到全图比例）、深浅色令牌、滚动弹簧/错峰参数、模糊半径、背景饱和度和对比度。全部在 `docs/np-spec.md` 的 P0 追加段保留「未确认」，P2 需读上游源码后补出处。

### T0.6 依赖评估

- 宿主（当前 `gradle/libs.versions.toml:2,11–12,53`、`gradle/wrapper/gradle-wrapper.properties:3`、`app/build.gradle.kts:24–35,75–79,104`）：Kotlin **2.4.21**，AGP **9.5.3**，Compose BOM **2026.02.00**，Gradle **9.9.3**，compileSdk 37.2，targetSdk 36，minSdk 24（私用 `-PprivateAmllDir` 时 26），app Java 11，现有 Kyant Backdrop 2.0.2 / shapes 1.2.1。
- 上游 amll-android（当前 `refs/amll-android/README.md:21–30`、`build.gradle.kts:1–6`、`amll/build.gradle.kts:8–22`）：compileSdk 36，minSdk 26，AGP 8.13.0，Kotlin/Compose compiler 2.2.20，Compose BOM 2026.06.00，Gradle 8.14.3，Java/Kotlin JVM target 21。
- 结论：宿主的 Kotlin/AGP/Gradle 版本均**高于**上游基线；不能直接假定不同基线源码可被宿主 Gradle 编译。路线 A 的后续操作应先保持现有工具链，以独立模块源码集/兼容 wrapper 或 CI 验证；若必须降级/升级工具链，先按规格问用户，不能暗改。当前已有的 `:private-renderer` 接入使用宿主 AGP/Kotlin/BOM，且锁定旧 revision，需在 P2 前单独核对与当前 refs checkout 的差异。
- 本地环境：`java` 不在 PATH；`JAVA_HOME` 未设置；系统有 `/usr/lib/jvm/java-17-openjdk-arm64`，但无 Android SDK/`sdkmanager` 可用环境。用 JDK17 调用 `./gradlew --version` 只触发 Gradle 9.9.3 下载并在 TLS truststore 处失败（非项目编译失败）。因此本轮未跑 Gradle、未构建 APK、未宣称单测通过；按铁律交给 GitHub Actions。
- 现有测试事实（未运行）：`app/src/test` 有 17 个测试文件，包括 `LyricSessionTest`、`LyricClockBoundaryTest`、`NativeTtmlTest`、`TimedGlyphTest`、`LyricTranslationChoiceTest`；`core/lyrics-ttml` 无单独 test 文件。它们是既有基线，不是本次 P0 新测试或通过证据。


## P2 — 歌词渲染数值与来源（T2.1 起始，进行中）

本节只记录已读到的上游源码依据；未运行设备/CI 前不声称视觉一致。

### 上游 AMLL 数值（refs/amll-android，当前 checkout `911b07ffde9b31d4024a80e93016a24230060645`）

|项目|值|来源（行号）|备注|
|---|---|---|---|
|焦点视口锚点|0.35（Center）|`amll/src/main/java/dev/yaqmc/amll/ui/AMLLStyle.kt:72-74`|任务中的“约 35%”有上游依据；截图 12/17 只测到全图 27.7%/28.6%，不是同一坐标定义。|
|主行缩放|active 1.0 / inactive 0.97|`AMLLStyle.kt:26-30`|`enableScale=false` 时停用主行 non-active 0.97。|
|背景人声缩放|active 1.0 / inactive 0.75；排版 ~0.70em|`AMLLStyle.kt:41-45`；`LineScaleSpring.kt:38-45`|背景行同时有基础排版缩放，不能混为一个参数。|
|主行缩放弹簧|mass=2, damping=25, stiffness=100（Compose k=50, ζ=25/(2√200)）|`LineScaleSpring.kt:19-29`|物理量转 Compose 参数。|
|背景行缩放弹簧|mass=1, damping=20, stiffness=50（Compose k=50, ζ=20/(2√50)）|`LineScaleSpring.kt:31-39`|同上。|
|焦点位置弹簧（自动对齐）|isSeeking/间奏/未知间隔：k=90, c=15；曲末 k=140, c=22；普通按 interval 100–800ms 在 170–220 插值，c=2.2√k；mass=0.9|`FocusSpringPolicy.kt:11-57`|Compose 下由 `toComposeSpec()` 转换；不得用任务文本中的未证实数字替代。|
|弹簧关闭回退|500ms ease（CSS transform 0.5s ease）|`PositionStagger.kt:205-215`；`USAGE.zh-CN.md:348`|`AppleMusicLyricsView` 已改为 500ms tween 回退。|
|错峰延迟|50ms 起始，过焦点组后每项 ×1/1.05；间奏点 0 延迟|`PositionStagger.kt:17-18,42-66`；`USAGE.zh-CN.md:381`|任务文本给的 120ms/35ms 在这组 R1 源码未找到；R1 现有值为 50ms 与衰减 1/1.05，P2 代码按上游源码实现，任务文本值待向用户确认是否覆盖。|
|逐行模糊上限|5dp|`LyricVisualEffects.kt:6-30`|窄屏额外按距离 ×0.8，并 clamp；并非固定 12dp。|
|模糊过渡|400ms ease；禁弹簧 250ms|`LyricGroupBlurAnimation.kt:9-15`|只做 0..5 档量化后由 RenderEffect API 31+ 承担。|
|字重|600 / SemiBold|`AMLLStyle.kt:21-23`|普通版主行已改 SemiBold；旧配置 fontWeightValue 仍保留兼容。|
|横向内边距|视口 ≤500dp 用 20dp，否则约 1em|`HorizontalPadding.kt:3-24`；`USAGE.zh-CN.md:350-351`|当前普通版仍由外容器 padding 控制，需后续在容器测量中接入。|
|扫光宽度|1em（AMLL 默认/Android-like），0.5em 为另一平台风格|`AMLLStyle.kt:61-64`；`USAGE.zh-CN.md:353`|当前配置默认 `.72f`，需用户截图/上游确认后再定，不擅自宣称 0.5/1 已定稿。|
|间奏最小间隙|R1 为 4000ms（`MIN_INTERLUDE_GAP_MS`）；R2 timeline 记录为 7000ms|`InterludeTimeline.kt:10`；`docs/np-spec.md` N0.4|任务文本写 ≥7 秒；普通渲染器仍用 7000ms，P2.7 以任务/截图进一步确认，不改常量前记录冲突。|
|主行字体默认|34sp；子行 17sp（0.5em）|`AMLLStyle.kt:19-25`|截图无 dpi/标称字号，不能反推用户设备 sp。|

### T2 已完成的最小改动（仅普通渲染器路径）

- `core/lyrics-ttml/.../AppleMusicLyricsView.kt`：非焦点行缩放保持 0.97，背景人声非焦点 0.75；模糊上限从 12dp 收紧到 5dp，保留 0..5 tier 表并用 `lyricBlurDpForTier` clamp；透明度 alpha 改为 400ms tween；主行字重改为 SemiBold；弹簧关闭时改为 500ms tween 回退；显式 seek 的错峰抑制延续 P1 的 `lastExplicitSeekSerial` 判定。
- `core/lyrics-ttml/.../LyricTimeline.kt`：补充纯 JVM 的 alpha/scale/blur/stagger 策略函数；stagger 按 R1 的 50ms + 1/1.05 衰减实现（不是固定 35ms）。
- `core/lyrics-ttml/src/test/.../LyricRenderConstantsTest.kt`：纯 JVM 策略测试 3 项，已在本地 Kotlin 1.9.23 编译并 JUnitCore 通过（3 tests）。
- `core/lyrics-ttml/.../LyricVisualTokens.kt` + `LyricVisualTokensTest`：把焦点缩放、模糊上限/过渡、50ms+1/1.05 错峰、500ms 回退、20dp/500dp 断点、1em 扫光默认、7s 间奏常量集中成令牌；本地编译通过、`LyricVisualTokensTest` 1 项通过。`AppleMusicLyricsView` 已改用其中模糊、缩放、间奏、响应式 padding（窄屏 20dp/宽屏字号 dp）与字重/透明过渡令牌；`TimedLyricInk` 仍沿用现有 `SyllableProgressLine`（未伪称已实现长音符/ruby 共用遮罩）。
- 未完成/未确认：T2.1 路线 A 的私用 `private-renderer` 仍因旧 revision/`LICENSE-NOTICE.md` 守卫与当前 refs checkout 不一致不能本地构建；T2.3 的 120ms/35ms 与 T2.7 的 7s/4s 冲突待用户确认或按目标覆盖；T2.5 长音符、ruby/逐字音译共用遮罩仍沿用现有普通版 SyllableProgressLine；T2.6–T2.10 未在本轮设备验证。


### T2.1 路线 A vendoring（进行中）

- 用户路线 A（仅自用）。已将 `/root/workspace/refs/amll-android` revision `911b07ffde9b31d4024a80e93016a24230060645` 的 `amll/src/main/java`（41 文件）和 `amll/src/main/AndroidManifest.xml` 以逐字一致方式 vendored 至 `private-renderer/src/main/`；`diff -qr` 返回 0（上游源码与 vendored 源码无文件差异）。
- 许可证 `LICENSE` 原样复制到 `private-renderer/LICENSE-refs/amll-android/LICENSE`，sha256 `67432cfd365e739b78deb5c723c9d4500eacc632e2a8207c5128ec6d6d4ff7df`，与 refs 一致；原 checkout 无 `LICENSE-NOTICE.md`，未伪造该文件。
- `settings.gradle.kts:41-43` 与 `app/build.gradle.kts:19-22` 设置 `-PprivateAmll=true`（并兼容旧 `-PprivateAmllDir` 仅作开关）；`app/build.gradle.kts:107` 仅私用构建链接 `:private-renderer`；`private-renderer/build.gradle.kts:6-25` 改用仓库内源码、minSdk 26、宿主 Compose BOM/工具链，并显式声明 foundation/animation/ui/material3 依赖。普通构建保持 API24+ 与原生渲染器。
- `private-renderer/VENDORED_SOURCE.md` 记录来源；`docs/private-lyrics.md` 与 `.github/workflows/private-lyrics-check.yml` 更新为仓库内 vendored 构建，工作流不再 clone 旧 revision 或上传 APK；关于页来源标签更新为 `911b07f`。
- 未确认：本机没有可用 Android SDK / Gradle 9.9.3 完整发行版，无法执行 `:private-renderer` 或私用 APK 编译；上游源码使用 compileSdk 36、Java 21 基线，宿主为 compileSdk 37.2、Java 11 字节码，需由 GitHub Actions `private-lyrics-check.yml` 验证依赖/ABI/最低 API 并报告是否冲突。只有 CI 成功后才可标记 T2.1 路线接入完成。


### T2.2 聚焦、缩放与弹簧（进行中）

|项目|实现值|来源|
|---|---|---|
|焦点行锚点|Center：`targetTop = viewportHeight * alignPosition - targetHeight / 2`；配置默认仍为 0.33，规格推荐约 0.35，用户可调|`private-renderer/.../FocusAnchor.kt:23-35`；`AMLLStyle.kt:72-74`|
|焦点滚动弹簧|mass=0.9；seek/间奏/未知间隔：k=90 c=15；曲末 k=140 c=22；普通 100..800ms 插值 k=170..220，ratio=(1-(t-100)/700)^0.2，c=2.2√k；Compose k=物理k/mass，ζ=c/(2√(k·mass))|`FocusSpringPolicy.kt:11-66`；`AMLLPlayer.kt:144-151`|
|主行缩放弹簧|mass=2, damping=25, stiffness=100|`LineScaleSpring.kt:19-29`|
|背景人声缩放弹簧|mass=1, damping=20, stiffness=50|`LineScaleSpring.kt:31-39`|
|弹簧关闭回退|500ms，`CubicBezierEasing(0.25,0.1,0.25,1)`|`TransformAnimationPolicy.kt:8-9,36`|
|缩放目标|主行 active 1.0 / inactive 0.97；背景 active 1.0 / inactive 0.75；暂停时回到 1.0|`AMLLStyle.kt:26-31,41-45`|
|焦点间隔|当前行与前一行的开始时间差；首行或越界为 null（慢弹簧）|`AMLLPlayer.kt:144-151`|
|曲末判定|媒体时间 >= 所有行最大 endMs（按主行，不因背景行延长）|`LyricTimelineEnd.kt`|
|显式跳转|`seekSerial` 变化设置 `pendingSeekScroll`，下一次自动对齐使用慢弹簧并消费标记，不重放错峰|本地实现；与 P1 seek 判定一致|

本轮已改：`LyricTimeline.kt` 增加 `lyricFocusSpringSpec`/`lyricFocusRowTopPx` 纯函数；`AppleMusicLyricsView.kt` 改用 Center 锚点、上游弹簧选择与 500ms CSS ease 回退、显式 seek 标记、主/背景缩放弹簧；`PortraitLyricsPage.kt` 移除旧的 `alignPosition - 0.12` 顶部锚点补偿；`LyricRenderConstantsTest` 增加弹簧/锚点用例，本地 Kotlin 1.9.23 + JUnitCore 运行 4 项通过。

未完成/未确认：仍以全局 `scrollOffsetAnim` 驱动滚动，尚未改为“每个可见行各自 Animatable 偏移”的完整方案；`cascadeOffsetAnim` 仍是距离脉冲，真正按行错峰的波浪滚动留待 T2.3；顶部/底部 padding 尚未扩展到足够容纳首末行 Center 锚点，首末行会被 clamp 到 0；未运行 Android/Compose Gradle 编译、未做真机/CI 验证。


### T2.3 错峰滚动（进行中）

|项目|实现值|来源|
|---|---|---|
|行起点|可见窗口内最上方行 delay=0，其余行累计延迟|`private-renderer/.../PositionStagger.kt:48-70`|
|基础步进|50ms（`AMLL_STAGGER_BASE_DELAY_MS`）|`PositionStagger.kt:17`|
|焦点后衰减|每经过焦点组一步乘 `1/1.05`（`AMLL_STAGGER_DECAY`）|`PositionStagger.kt:18,65`|
|离屏行|`offsetPx + sizePx < 0` 的行不推进延迟累计|`PositionStagger.kt:63`|
|间奏|间奏项 delay=0，不推进累计|`PositionStagger.kt:59`|
|运动曲线|弹簧使用 T2.2 `FocusSpringPolicy` 参数；禁弹簧时 500ms CSS ease（`CubicBezierEasing(0.25,0.1,0.25,1)`）|`FocusSpringPolicy.kt:30-66`；`TransformAnimationPolicy.kt:8-9,36`|
|驱动方式|共享帧时钟推进滚动与各行 residual；每行 residual 通过 `graphicsLayer.translationY` 绘制，帧更新用 `staggerFrameTick` 触发 layer 失效而不是逐帧重组|`private-renderer/.../AMLLPlayer.kt:530-573`；本地 `LyricStaggerState`|
|显式跳转|`seekSerial` 或点击行标记 `pendingSeekScroll`，不启用错峰，只做单次慢弹簧对齐|本地实现（P1 seek 语义延伸）|

本轮新增 `LyricStagger.kt`（纯 Kotlin/JVM：延迟累计、弹簧/缓动采样、token 防旧任务写入）并接入 `AppleMusicLyricsView`：移除旧的每行距离脉冲 `cascadeOffsetAnim`，改为每行 `offsetFor` 的 residual 偏移，自动推进时用 `withFrameNanos` 同步滚动和各行 residual；点击行/显式 seek 不走错峰。`LyricStaggerTest` 4 项在本地 Kotlin 1.9.23 + JUnitCore 通过（staggerStartsAtZeroAndDecaysAfterFocus、interludeDoesNotAdvanceTheWaveAndOffscreenLinesDoNotCount、perLineResidualStartsAfterItsDelayAndSettles、staleRunCannotApplyOrClearTheNewerRun）。

未完成/未确认：没有完整 Compose/Android 编译、没有真机或截图帧率证据；`LyricStaggerState` 未接入上游 `PositionStaggerState` 的跨运行速度延续（`DeferredMotion`/连续采样），只实现每次运行从零速度起算的纯策略；`staggerFrameTick` 在 `graphicsLayer` 内读取，是否会带来每帧 layer 更新但零重组需在设备/基准验证；任务文本 120ms/35ms 与源码 50ms/1/1.05 的差异仍未由用户裁决。


### T2.4 逐行模糊与透明度（进行中）

|项目|实现值|来源|
|---|---|---|
|距离模糊公式|非焦点行 `level = 1 + distance`；窄视口再乘 0.8；上限 5dp；>6 行不启用 GPU 模糊|`private-renderer/.../LyricVisualEffects.kt:6-30`|
|模糊过渡|弹簧开 400ms、关 250ms；`CubicBezierEasing(0.25,0.1,0.25,1)`；只在 `graphicsLayer` 读动画值|`LyricGroupBlurAnimation.kt:9-33`；`TransformAnimationPolicy.kt:8-9`|
|RenderEffect 量化|0.5dp 步进、0..5dp 共 11 个缓存项，`Build.VERSION.SDK_INT >= S` 才创建；动画值只在 layer 内量化索引|本地实现，上限/API 依据同上|
|透明度规则|焦点 1.0；距离 1/2/3..6/>6 = 0.56/0.36/0.22/0.14；播放中且 hidePassedLines 时已播放行 0；交互/选中/非同步时恢复 1.0|`LyricModels.kt` 配置；本轮沿用旧视觉 alpha 梯度（没有上游距离 alpha，AMLLStyle.kt:35-37 明确 v21 不做距离淡出，故仅作为本地兼容值，不冒称上游）|
|透明度过渡|400ms CSS ease，只在 layer 读值|`LyricGroupOpacityAnimation.kt:7-21`|
|已播放隐藏|`config.hidePassedLines`，手动浏览时显示；不再与 `!isSynced` 误联动|`AMLLPlayer.kt:433-442`；`AMLLStyle.kt:38-40`|
|质量降级|`enableDepthBlur=false` 时不创建 RenderEffect；API<31 直接无 blur，保留 alpha/scale|`AMLLPlayer.kt:638-642`；本地实现|

本轮已改 `LyricTimeline.kt` 增加 `lyricBlurRadiusDp`（纯 JVM 距离规则 + 0.5dp 量化）；`AppleMusicLyricsView.kt` 使用 11 项 RenderEffect 缓存和 `blurAnim`（400/250ms CSS ease），`renderEffect` 只在 `graphicsLayer` 内读取，交互时恢复 alpha 1.0；`LyricRenderConstantsTest` 增加模糊半径规则用例，本地 Kotlin 1.9.23 + JUnitCore 5 项通过。

未完成/未确认：当前普通渲染器的距离 alpha 梯度是旧值（AMLL 原生 R1 不做距离淡出，规格要求分档变淡），需用户决定保留分档还是改回 AMLL 的统一 alpha；没有 Android/Compose 编译、没有 API 31 真机 RenderEffect/性能验证；模糊过渡用 `Animatable` 量化索引，是否能完全避免帧重建需设备 profiling。


### T2.5 逐字高亮、长音符与 ruby/音译遮罩（进行中）

|项目|实现值|来源|
|---|---|---|
|扫光宽度|默认 1em（可调 0.2..1.4em）；渐变宽 = 字高 × fadeWidth|`private-renderer/.../AMLLStyle.kt:61-64`；`WordMaskGradient.kt:57-135`|
|连续遮罩|每词的中心 = `clamp(left + progress*width, left-halfFade..right+halfFade)`，亮→暗单向水平渐变；遮罩在绘制阶段按媒体时间采样|`WordMaskGradient.kt:40-135`；`KaraokeText.kt:680-690`|
|ruby 时间推进|有 ruby 时按各 ruby 片段 UTF-16 字符数占整词比例推进；片段间隙保持，片段窗口 clamp 到词边界|`WordMaskGradient.kt:60-99`；`KaraokeText.kt:66-68`|
|ruby/roman 共用遮罩|同词坐标的 `mask.startX/endX` 直接用于 base、ruby、roman；ruby 居中于 base 上方，roman 居中于 base 下方并含 0.3em 末尾 padding|`WordAnnotations.kt:85-117,124-175`；`AnnotationBoxLayout.kt:18-80`|
|字形尺寸|word box width = max(baseWidth, romanWidth+0.3em, rubyWidth)；ruby 宽度 = 各段宽之和|`AnnotationBoxLayout.kt:18-42`|
|长音资格|时长 ≥1000ms 且（文本含 CJK 或非 CJK 文本长度 2..7）|`WordMotion.kt:30-38`|
|长音参数|duration=max(1000,实际时长)；amount=duration/2000（>1 时 √，否则 ^3）*0.6；blur=duration/3000（>1 时 √，否则 ^3）*0.5；末词 amount×1.6、blur×1.5、duration×1.2；amount clamp 1.2、blur clamp 0.8|`WordMotion.kt:251-273`|
|长音符逐字符运动|起始延迟 = duration/2.5/anchorCount*index（anchorCount 优先 ruby 字符数）；float 进度窗口 duration×1.4，sin(xπ)*0.05+x*0.05；水平推 -emphasis*0.03*amount*(total/2-index)；抬升 -emphasis*0.025*amount；缩放 1+emphasis*0.1*amount；光晕 alpha=emphasis*blur，radius=min(0.3em, blur*0.3em)|`WordMotion.kt:93-145`；`CharacterTextShadow.kt`|
|普通词浮动|非强调词在 active 时按 cubic-bezier(0,0,0.58,1) 做 `-0.05em` 上浮（背景×2）|`WordMotion.kt:44-57`|
|高光 easing|前半 cubic-bezier(0.2,0.4,0.58,1)，后半 1-cubic-bezier(0.3,0,0.58,1)|`WordMotion.kt:276-282`|

本轮实现：新增纯 JVM `LyricGlyphMotion.kt`（长音资格/参数/逐字符运动、ruby 驱动进度、遮罩渐变、ruby/roman 盒宽与居中左缘、字形逆变换映射）；重写 `TimedLyricInk.kt` 的 `SyllableProgressLine` 为基于统一 `LyricLine.words` 的 `TextMeasurer`+`Canvas` 逐词/逐字形绘制，ruby 与逐字 roman 共用同一遮罩坐标并参与盒宽，长音强调逐字符抬升/缩放/光晕（质量或暂停时禁用）；`AppleMusicLyricsView` 对非焦点有字级时间的行也绘制共用遮罩，并将 emphasis 门控为 `isActive && enableDepthBlur && isPlaying`；`LyricCustomizationConfig.wordFadeWidth` 默认改为 1f（保留已持久化用户值）。`LyricGlyphMotionTest` 5 项在本地 Kotlin 1.9.23 + JUnitCore 通过。

未完成/未确认：未进行 Compose/Android 编译与截图对比；长音逐字形以 `TextMeasurer` 单独测量并复用路径，换行时仅单行词启用逐字强调，跨行长词不逐字强调（保持整词绘制）；`TimedLyricInk.kt` 的 `Canvas` 高度依赖测量合计，尚未验证 130% 字体或复杂 mixed-script 的行高；背景人声 `active` 传入语义需 T2.6 一并核对。


### T2.6 版式、对唱与背景人声（进行中）

|项目|实现值|来源|
|---|---|---|
|行布局度量|groupVerticalPadding=0.4em；groupContentGap=0.3em；subLine=0.5em（行高 0.75em）；背景文字约 0.70em；最小字号 10dp|`private-renderer/.../LineLayout.kt:7-54`|
|对唱侧向占位|检测到对唱行时内容宽度 = 视口宽度 × 0.85；普通行右侧留 15% 占位，对唱行左对齐侧留 15% 占位；行内文字 `TextAlign.End`/`Alignment.End`|`LineLayout.kt:11,38-39`；`LineLayoutModifier.kt:13-38`|
|背景人声排版|背景文字约 0.70em，非活动缩放 0.75，透明度 0.40，作为主行下方内容参与布局|`AMLLStyle.kt:41-45`；`BackgroundVocalRenderer.kt:65-145`|
|背景展开几何|slide 范围 [-80,80]；progress=1-abs(slide)/80；scale=0.8+progress*0.2；translationY=slide/100×背景高度；后置背景隐藏时占用高度 0、显示时高度+0.3em gap|`BackgroundVocalMotion.kt:8-76`|
|背景透明度包络|显示时 wrapper alpha 1，隐藏时 0，300ms CSS ease|`BackgroundVocalRenderer.kt:65-73`|
|背景隐藏/动效门控|暂停时保持显示；spring 关闭时直接显示（减少动态回退）|`BackgroundVocalRenderer.kt:45,50`；本地 reduce-motion 门控|
|均衡换行|对词框宽度做 DP：溢出 ×1000，slack²，标点边界 -0.6W²，空格边界 -0.4W²，CJK 边界 +0.15W²，普通词边界 +0.5W²|`private-renderer/.../BalancedLineLayout.kt:32-103`|
|响应式边距|≤500dp 用 20dp，否则主字号 1em|`HorizontalPadding.kt:3-24`|
|字重|SemiBold 600|`AMLLStyle.kt:21-23`|
|翻译/音译|次要小字（translation 用 subLineScale，transliteration 约 0.47em），始终跟随 textOrder 与开关|本地既有规则；用户可调 subLineScale|

本轮实现：新增纯 JVM `LyricLayoutPolicy.kt`（AMLL 行布局度量、对唱 0.85 内容占比、背景 slide/scale/高度/透明度规则、均衡换行 DP）并加 `LyricLayoutPolicyTest` 3 项本地通过；`TimedLyricInk.layoutWords` 改用均衡换行 DP 计算行分段；`AppleMusicLyricsView` 对含对唱曲目按 15% 侧向内容占比收窄行容器，主行保持左对齐/对唱右对齐；背景人声改为实测高度的 `Layout`，在 layout 阶段读取 slide Animatable，按 AMLL [-80,80] frame 做展开/折叠、0.75–1.0 缩放和 0.40 alpha，300ms alpha；减少动态（弹簧关闭）时直接显示。

未完成/未确认：纯 JVM 未编译 Compose/Android 代码；普通纯 LRC 行仍由 Compose `Text` 自动换行，只有带字级时间行使用均衡 DP 换行；对唱占位用 `maxWidth × 0.15` 不是上游整行 0.15em 的精确 Layout modifier，但保持同样 85% 内容宽度语义；未做 130% 字体/横竖屏/真实截图对比；背景人声宽度与对齐在居中/对唱组合下还需截图验证。


### T2.7 间奏三点呼吸指示（进行中）

|项目|实现值|来源|
|---|---|---|
|普通渲染器最小间奏间隙|7000ms（任务/规格 T2.7）；上游 R1 实际常量 4000ms，单独以 `AMLL_INTERLUDE_MIN_GAP_MS=4000` 记录，不改写为 7s|`private-renderer/.../InterludeTimeline.kt:10`（4s）；`LyricVisualTokens.kt` 7s 为任务值|
|呼吸目标周期|`totalMs / ceil(totalMs / 4500ms)`，至少 1 个周期|`InterludeTimeline.kt:11,90-95`|
|入场缩放|前 2000ms：`1 - 2^(-10t)`（easeOutExpo）；前 500ms 全局 alpha 0，500..1000ms 线性淡入|`InterludeTimeline.kt:98-106,141-142`|
|呼吸幅度|`sin(1.5π - current/breatheDuration*2π)/20 + 1`，即约 ±5%|`InterludeTimeline.kt:93-95`|
|退场|最后 750ms：`1 - easeInOutBack(x)`（c1=1.70158, c2=c1*1.525）；最后 375ms 线性全局淡出；最终 scale 再乘 0.7|`InterludeTimeline.kt:108-151`|
|点亮度|总长减 750ms 后按 thirds 推进：`(((current-delay)*3)/dotsDuration)*0.75`，clamp [0.25,1]；三枚 dot 延迟 0, dotsDuration/3, 2*dotsDuration/3；最终全局 alpha 再乘|`InterludeTimeline.kt:117-128,133-137`|
|点尺寸/间距/项高|10dp / 8dp / 56dp|`AMLLStyle.kt:68-71`；`InterludeDots.kt:18-57`|
|绘制 | 媒体时间驱动，读值只在 `graphicsLayer`（scale/global alpha/dot alpha），无无限 transition；无效/空区间返回透明|本地 `LyricInterlude.kt`；`InterludeDots.kt`|

本轮已改：新增纯 JVM `LyricInterlude.kt`（`lyricInterludeGapEligible`、`lyricInterludeVisualAt`、4s/7s 双常量），并加 `LyricInterludeTest` 4 项（7s/4s 常量、淡入淡出窗口、三点 alpha 分段、无效区间）；`InterludeBreathingDots` 改为显式 startMs/endMs/positionProvider，去掉旧恒速无限 transition，读值置于 `graphicsLayer`；`AppleMusicLyricsView` 两处调用改为真实间奏区间（片头 0..firstLineStart、句中 line.endMs..next.startMs）。

未完成/未确认：未运行 Compose/Android 编译或截图帧对比；7s 是任务文本值、上游 R1 是 4s，差异仍保留在 `docs/np-spec.md` 与 PROGRESS.md 的待裁决项；纯 LRC 无字级时间的片段间奏与 intro 间奏尚未单独生成回归截图。


### T2.8 手动滚动、点击跳转与长按菜单（进行中）

|项目|实现值|来源/边界|
|---|---|---|
|手动拖动暂停自动跟随|`isUserTouchingOrDragging` / `isUserBrowsingLyrics` 为真时不执行 activeIndex 自动滚动；拖动以 1:1 扣减/增加 `scrollOffsetAnim`|`AppleMusicLyricsView.kt` 现有手势与 LaunchedEffect；P0 已确认行为|
|停止后延时回当前行|停止拖动/操作后 3s 自动清除 browsing 并回当前行；“回到当前歌词”胶囊可手动立即返回|本地既有 `delay(3_000L)`；上游 `AMLLStyle.kt` 的 5s autoAlignResumeDelayMs 与当前实现不同，不冒称一致|
|点击行跳转|点击行启动 `onSeekToMs(line.startMs - trackOffsetMs)`，标记 `pendingSeekScroll` + `seekSerial`，不触发错峰|`AppleMusicLyricsView.kt` combinedClickable；`LyricTimeline` seek 判定|
|长按菜单|长按行打开 `DropdownMenu`，含复制歌词（主行+可选译文到剪贴板）、生成歌词卡片（选中该行进入现有 selection/share 流程）、校准时间（-0.5/-0.1/+0.1/+0.5s 与归零）、微调/归零|本地实现；复用 `onShareSelectedLyrics`、`onAdjustOffsetMs`、`onResetOffsetMs`|
|无障碍滚动|根节点提供 liveRegion=Polite 和 `customActions` 向上/向下滚动半屏；触发后进入 browsing 并暂停自动跟随|本地实现 `AppleMusicLyricsView`|
|本地化文案|中文/English/日本語 新增复制、校准、选择、无障碍上/下滚动；NowPlayingScreen 注入 `LyricsUiLabels`|`AuraStrings.kt`；`NowPlayingScreen.kt`|

本轮实现：`LyricsUiLabels` 新增 `menuCopy/menuCalibrate/menuSelect/scrollUp/scrollDown`；`AppleMusicLyricsView` 长按改为打开行菜单（复制、卡片、校准弹窗、微调/归零），保留点击跳转与原有选择分享流程；根节点增加自定义无障碍滚动动作与 liveRegion；`NowPlayingScreen`/`AuraStrings` 加入 中/英/日 文案；标准/私用 `PlayerLyricStage` 透传 `onAdjustOffsetMs`/`onResetOffsetMs`，本次无新增单测（UI 行为需设备/Compose 测试）。

未完成/未确认：未进行 Android/Compose 编译、Robolectric/instrumentation 或真机交互验证；3s 恢复到当前行与上游 5s 参数差异保持记录；私用 `AMLLPlayer` 长按菜单未单独实现（标准渲染器已实现，私用版仍只有行点击与底部选词按钮）；手势拖拽期间的 `pointerInput` 与 `combinedClickable` 在真机上的冲突、软键盘/剪贴板权限、无障碍实际朗读顺序需设备验证。


### T2.9 性能与画质档位（进行中）

|项目|实现值|来源/依据|
|---|---|---|
|可见行窗口|SubcomposeLayout 仅对 `overscanPx` 窗口内行 `subcompose`，并把当前行纳入；overscan 由 `lyricOverscanRowBudget(240dp, estimatedRowHeight)` 限制为 2..8 行，低端机不因 200+ 行全部排版|本地实现；`AppleMusicLyricsView.kt` `SubcomposeLayout` 循环；预算函数 `LyricPerformancePolicy.kt`|
|行高/排版缓存|每行高度在 `lineHeightsPx` 复用；`TimedLyricInk` 以 `remember(id, words, textStyle, width, enableEmphasis)` 缓存 TextMeasurer 词/字形布局，`placedWords` 按宽高缓存|`TimedLyricInk.kt` 现有记忆化；本地实现|
|动画质量 HIGH|深度模糊仅在硬件/API 支持时开；长音强调开；背景缩放/展开开；弹簧滚动和扫光开|`AnimationQualityResolver` HIGH（qualityTierScale 1.0）；`LyricPerformancePolicy.kt`|
|动画质量 MEDIUM|关闭逐行深度模糊与长音光晕/强调；背景缩放/展开保留；扫光保留|`AnimationQualityResolver` MEDIUM（0.75）；规格 T2.9|
|动画质量 LOW|关闭深度模糊、长音强调、背景动画（含背景非活动 0.75 缩放与展开）；保留弹簧滚动与字级扫光|`AnimationQualityResolver` LOW（0.45）；`LyricRenderQualityProfile`|
|AUTO|省电→LOW；低内存/无硬件模糊→MEDIUM（此时 enableDepthBlur=false）；其余按 AUTO 能力|既有 `AnimationQualityResolver.resolve` 自动降级|
|200 行性能基准|本地只验证策略函数边界，不声称 200 行真机帧率；需真机/基准测试|未确认|

本轮实现：新增纯 JVM `LyricPerformancePolicy.kt`（`resolveLyricRenderQuality`、`lyricOverscanRowBudget`）及 `LyricPerformancePolicyTest` 3 项本地 JUnit 通过；`AnimationQualityResolver` 显式输出长音/背景动画开关（HIGH/MEDIUM/LOW 与 AUTO 能力降级）；标准 `AppleMusicLyricsView` 以质量 profile 驱动深度模糊、长音强调、背景动画/背景非活动缩放和受限 overscan；私用 `PlayerLyricStage` 传 `enableWordEmphasis`、`enableBlur`、`backgroundInactiveScale` 给 vendored `AMLLStyle`；保留既有 `lineHeightsPx` 与 `TimedLyricInk` 记忆化缓存。

未完成/未确认：没有 Android/Compose 编译或真机 200+ 行基准/帧率测量；`overscanRowBudget` 只限制估算窗口，实际可见窗口仍按像素 `visTop/visBottom`；低档背景动画关闭通过直接恢复 alpha 1/scale 1 与不展开实现，尚未截图确认与 AMLL 低动态表现一致；`AnimationQualityHelper.kt` 原本为未跟踪文件，已纳入本任务修改但需由 CI 验证与 `AuraPreferencesRepository`/设置页兼容。


### T2.10 旧歌词页功能清单回归（进行中）

对照旧 NowPlaying/歌词实现（`git show a726623` 与当前调用链）逐项检查：

|旧功能|当前证据/位置|结论|
|---|---|---|
|歌词来源优先级（TTML/LRC/ELRC/YRC/内嵌标签/插件/缓存）|`LyricCustomizationConfig.sourcePriority`、`LyricRepository` 解析与本地/插件候选路径、`LyricSourceType` 未改；ViewModel `resolveForTrack` 仍按配置 resolve；P1 对插件/云端返回统一 normalize|保留，未发现删减；未进行真实多来源端到端测试|
|自动搜词 / 自动匹配开关|`LyricCustomizationConfig.autoSearchAndApply`；`LyricCustomizationScreen` 开关；ViewModel `resolveForTrack` 在关闭时不自动插件搜索，仍本地解析|保留|
|手动搜词/锁定|`NowPlayingScreen` 的 `ManualLyricSearchSheet`（第 802 行附近）、ViewModel `searchLyricsManually`/`applyManualLyricCandidate`/`lockSelectedLyrics`/`restoreAutomaticLyrics`；`LyricsUiLabels.manualTempSearch`|保留|
|歌词偏移/微调/归零|`NowPlayingScreen` 的 `onAdjustLyricOffset`/`onResetLyricOffset` 透传到 `PlayerLyricStage`；`NowPlayingSheets` 保留偏移面板；新增行菜单校准弹窗复用同一回调|保留，且新增入口；校准弹窗参数为本任务本地策略，未声称等于旧界面尺寸|
|字体大小与字重/间距/字重滑杆|`fontSizeSp`、`lineSpacingDp`、`subLineScale`、`fontWeightValue` 在 `LyricCustomizationScreen` 仍可调；本轮 T2.10 将 `fontWeightValue` 默认改为 600 且在标准/私用渲染器重新使用该值，避免丢失旧圣手调字重能力|保留并修复默认对齐；未核对旧 DataStore 已存值的迁移影响（对象 JSON 中字段仍同名）|
|翻译/音译显示与顺序|`showTranslation`/`showTransliteration`/`textOrder` 仍在 `AppleMusicLyricsView` 各分支渲染；`LyricCustomizationScreen` 可调；`hasTranslationFor`/翻译面板保留|保留；纯 LRC/TTML 实际显示需真机验证|
|逐字/逐行/对唱/背景人声/ruby|P1 模型含 `words`/`backingWords`/`romanText`/`ruby`/`isDuet`/`isBackground`；T2.5/T2.6 标准渲染器与私用 AMLLRows 映射均保留；纯 LRC 无字级时间仍只整行绘制|保留；长音强调有质量/播放门控，纯 LRC 不误判逐字|
|间奏三点|`showInterludes` 开关；T2.7 `LyricInterlude` 7s 阈值和媒体驱动动画；旧 `LyricCustomizationScreen` 仍有开关|保留并重做动画；7s/4s 差异待用户裁决|
|分享歌词卡片/选择分享|`onShareSelectedLyrics` + `SelectionActions` + `LyricShareCardPreview`；NowPlaying `shareLines` 对话框、`NowPlayingSheets`/ViewModel `share` 链路未删|保留；本轮长按菜单仅将单行送入既有分享选择态|
|歌词卡片/自定义字体/额外歌词文件夹/文件名模板/字符集|`LyricCustomizationConfig` 字段、`LyricCustomizationScreen` 控件、ViewModel `importCustomLyricFont`/`updateLyricConfig`、`LyricRepository` 读源路径均在|保留|
|悬浮歌词/状态栏歌词|`floatingLyricsEnabled`/`floatingLyricsLocked`/`statusBarLyricsEnabled` 在设置页和 ViewModel 广播/悬浮窗口逻辑仍在；`NowPlayingScreen`/`PortraitLyricsPage` 未删除入口|保留；本任务未改其实现，未做真机悬浮窗权限/后台验证|
|动态封面/Auto Mix/插件|`NowPlayingScreen` 仍调用 `PlayerArtworkStage`/`AnimatedAlbumArtwork`、`onFetchLyricsWithLyrico`、插件设置入口、Auto Mix 设置与播放链路；P2 只改歌词 UI/核心渲染策略|保留；本任务未做动态封面/Auto Mix 完整回归|
|自动沉浸与触摸唤回|`NowPlayingScreen` 的 `idle = immersiveIdleSeconds`、`lastInteractionTime`/`touching`/`overlay`/`focused` 仍在（行 280-294 附近），歌词页 `PlayerLyricStage` 仍随 `activeTab`/focused 状态渲染；`ImmersiveBars` 仍在|保留代码路径；P2 改动未改变沉浸计时，未做真机触控回归|
|点击/长按/无障碍|P2 T2.8 保留点击 seek、长按新增菜单、3s 手动回当前行，新增 liveRegion/customActions；旧选择分享仍可从菜单进入|保留并新增；实际触摸/无障碍朗读未确认|
|性能/动画质量|旧 `wordFadeWidth/alignPosition/springScroll/hidePassedLines/fluidFps/renderScale/flowSpeed/staticMode/backgroundBreathingSync` 等设置仍在；T2.9 质量档位作用于模糊/强调/背景动画，弹簧+扫光保留|保留并扩展；200 行/真机帧率未确认|

本轮修复回归点：`LyricCustomizationConfig.fontWeightValue` 默认由 700 改为 600（AMLL SemiBold/规格 T2.6），但标准 `AppleMusicLyricsView` 与私用 `PlayerLyricStage` 改为实际读取该配置（clamp 400..900），保留用户原有字重滑杆效果；`AppleMusicLyricsView` 主行 timed/plain 分支不再硬编码 SemiBold。代码路径检查结果：NowPlaying 的手动搜词、自动搜词、歌词偏移/归零、翻译/重译、分享卡片、自定义字体、额外歌词文件夹、模板、字符集、悬浮歌词、状态栏歌词、动态封面/Auto Mix/插件入口均仍在源码中；本轮未删除任何上述入口。未进行 Android/Compose Gradle 编译、Robolectric/instrumentation、真机端到端或旧/新 APK 对比；此外 `AmllLyricOptimizer.kt` 与 `LyricPlaybackRails.kt` 在当前工作区仍是未跟踪文件，但 HEAD 的 `LyricRepository`/`PortraitLyricsPage` 已引用它们，提交前需由仓库状态核对/CI 验证，不能把源码存在说成已编译通过。


### T3.1 流体背景 Android 13+ 管线（进行中）

|项目|实现值|依据/边界|
|---|---|---|
|封面输入|`prepareCover` 解码时按 `inSampleSize` 约束到长边 ≤256，再缩放为 128×128 ARGB 位图|`CoverField.kt:9-19`；Worker/IO 线程调用 `MeshGradientBackground.kt` `Dispatchers.IO`|
|颜色校正|逐像素限制饱和度/亮度并避免纯黑纯白裁切；全彩色封面无可用种子时保留默认调色板|`BackgroundColorPolicy.correctCoverPixel`；`BackgroundColorPolicyTest` 通过 4 项|
|Kawase 模糊|对 128² 字段执行一次 4 对角 tap 的等权 Kawase pass，在后台线程每封面一次|`BackgroundColorPolicy.kawaseBlurOnce` 被 `prepareCover` 调用；不再使用旧的可分离 tent 两通道软化|
|每帧着色器|API 33+ 且硬件加速时每帧仅绑定/运行一个 `coverShader`，做域扭曲采样；不额外叠加第二个 AGSL 着色器|`CoverField.kt:coverShader`、`MeshGradientBackground.kt` 的 `ShaderBrush(warp)`；`getRuntimeShader` 异常捕获为空后走 Canvas 兜底|
|换封面交叉淡入|保留 `previous` 位图与 800ms `Animatable`；先绘制旧图再以 `mix.value` alpha 绘制新图|`MeshGradientBackground.kt`；注意旧图为未扭曲直绘，属近似交叉淡入，未声称逐像素等同|
|分辨率与限帧|着色器输出分辨率比例 clamp 到 0.5..1.0；FPS clamp 10..60，`withFrameNanos` 按帧间隔推进 `fluidTime`|`MeshGradientBackground.kt` scaleFactor/safeFps；调用方 `NowPlayingScreen.kt` 传 `animQuality` 与 `lyricConfig.fluidFps`|
|生命周期|沿用 `isPlaying`、`isVisible`、`Lifecycle ON_RESUME/ON_PAUSE/ON_STOP`、`PowerManager.isPowerSaveMode` 暂停 ticker；`staticGradientFallbackOnly` 来自 reducedMotion/staticMode/quality|`MeshGradientBackground.kt`；`NowPlayingScreen.kt:322-333`；息屏走 ON_STOP，未做真机验证|

本轮改动：`BackgroundColorPolicy.kt`（新增纯 JVM 配色/对比度/Kawase 策略）、`CoverField.kt`（128² 输入约束、颜色校正和一次 Kawase pass）、`MeshGradientBackground.kt`（0.5x 分辨率下限、基础对比度蒙层/纯色兜底）、`BackgroundColorPolicyTest.kt`（4 项本地 JUnit 通过）。T3.1 的 AGSL 每帧执行与生命周期只做源码接线与纯 JVM 逻辑验证；未在 Android 13+ 真机验证着色器编译、域扭曲视觉、交叉淡入观感、帧率或耗电。


### T3.2 Android 12 及以下 Canvas 降级（进行中）

|项目|实现值|依据/边界|
|---|---|---|
|输入|`prepareCover` 在 IO 线程生成两张 128² 字段：Kawase（API33+）与可分离高斯（API≤32）；两者都先做颜色校正|`CoverField.kt` `PreparedCover`|
|高斯模糊|`BackgroundColorPolicy.gaussianBlurOnce` 为可分离二维高斯（sigma 默认 3.2，kernel 半径 clamps 1..16），一次 worker 计算；Canvas 端将 128² 封面以 `FILTER_BITMAP_FLAG` 放大铺满|`BackgroundColorPolicy.kt`；`MeshGradientBackground.kt` `offscreenPaint` 双线性；`GaussianFallbackPolicyTest` 2 项通过|
|缓慢漂移色块|API≤32 或 AGSL `RuntimeShader` 创建失败时，Canvas 绘制 3 个径向渐变圆形（`for (i in 0..2)`），相位由 `fluidTime*.2f` 驱动，速度受 `targetFps`/`flowSpeed`/`shouldAnimate` 控制|`MeshGradientBackground.kt` else 分支；不使用 `GLSurfaceView`（全项目无 RuntimeShader 之外的 GLSurfaceView 引用）|
|API 31-32 软化路径|`prepareCover` 仍为 API≤32 准备 `gaussianBlurOnce` 的 128² 位图；Canvas 路径用双线性放大该软化位图 + 3 个漂移径向色块，不再尝试平台 `RenderEffect` saveLayer（当前 compileSdk 37.2 的 `android.graphics.Paint` 未暴露 `renderEffect`/`setRenderEffect`，Kotlin 编译失败后已移除该分支；`MeshGradientBackground.kt` Canvas 分支注释已同步）|`MeshGradientBackground.kt` Canvas 分支；`CoverField.kt`|
|无封面兜底|仍为 4 个径向色块 + 底部竖向渐变 + 对比度 scrim/纯色兜底，不创建 GLSurfaceView|`MeshGradientBackground.kt` no-image Canvas 分支|
|输入异常|decode 失败/空路径返回 null 触发无封面 fallback；Kawase/Gaussian buffer 非法时抛 `IllegalArgumentException`（内部调用始终传 128²）|`CoverField.kt`；`GaussianFallbackPolicyTest`|

本轮改动：`BackgroundColorPolicy.kt` 新增 `gaussianBlurOnce`；`CoverField.kt` 改为 `PreparedCover(kawase, gaussian)` 并在 IO 线程各生成一次；`MeshGradientBackground.kt` 区分 API33+ AGSL 与 API≤32（或编译失败）Canvas 路径，Canvas 退化路径使用软化封面双线性放大、3 个漂移色块与对比度 scrim。`GaussianFallbackPolicyTest` 2 项本地 JUnit 通过（与 T3.1 4 项共 6 项）。未验证 Android 12 真机、内存/帧率或颜色观感。

第 12 轮编译修正：本机安装 Android SDK（platform 37.2 / build-tools 36.0.0、37.0.0）与 Gradle 9.9.3 后首次实际编译 `:core:liquidglass`，暴露并修复 `ACTION_POWER_SAVE_MODE_CHANGED` 误用 `Intent` 常量（应为 `PowerManager` 常量）、`c0.value.toArgb()` 错误（`c0` 已是 `Color`）、以及 Canvas `saveLayer` 的 `Paint.renderEffect` 在 compileSdk 37.2 不存在（该 API31/32 RenderEffect 分支已删除，退回「128² 软化位图放大 + 3 色块」降级，保留 `gaussianBlurOnce` 位图路径）。


### T3.3 取色与对比度（进行中）

|项目|实现值|依据/边界|
|---|---|---|
|设计系统色限|生成 mesh 节点时每个色节点经 `BackgroundColorPolicy.constrainAccentColor`：饱和度 ≤0.6、深色亮度 ≤0.55（浅色上限 0.80）、8-bit 量化后再次钳制；封面采样每像素限制饱和度并避免 0/1 极端亮度|`MeshGradientBackground.kt:purifyHslColor` 使用 `constrainAccentColor`；`CoverField.kt` `correctCoverPixel`；`BackgroundColorPolicyTest.paletteConstraintsRespectDesignSystemLimits`|
|叠加强度|对比度 scrim 的迭代上限 35%，超过仍不足 4.5:1 时改为纯色兜底（深色 `#000000`/浅色 `#FFFFFF`）|`BackgroundColorPolicy.chooseContrastScrim`；`ScrimDecision`|
|文字对比度 ≥4.5:1|对代表色（由当前主题/主色计算亮度）迭代寻找最小 scrim；有封面分支与无封面兜底分支都绘制该 scrim 或纯色；文字仍由页面现有 `auroraPalette(isDarkTheme).ink` 绘制|`MeshGradientBackground.kt` 两处 `chooseContrastScrim`；`BackgroundColorPolicyTest.contrastScrimMeetsFourPointFiveToOneOrFallsBackToSolid`|
|纯黑纯白封面|`correctCoverPixel` 将全黑/全白采样亮度拉到 0.10..0.88，避免裁切；全封面无可用彩色种子时 `seedHsls.isEmpty()` 使用默认主题调色板（非空白）|`BackgroundColorPolicy.kt`；`MeshGradientBackground.kt` defaultPalette|
|叠层边界|scrim 叠在背景绘制层，不改变前景文字和控件颜色；当前未对封面上的每个像素读取亮度，而是用主色代表值决定整体 scrim，属于近似保证|未做真机取样/逐像素 4.5:1 验证|

本轮改动：`MeshGradientBackground.kt` 的 `purifyHslColor` 接入色限，生成节点全部经过 policy；`BackgroundColorPolicyTest` 现有 4+2 项本地 JUnit 通过。未运行 Android 渲染/截图对比，未验证所有封面在真实设备上都能逐像素达到 ≥4.5:1（尤其多色封面或高对比渐变区域）。


### T3.4 生命周期与降级（进行中）

|项目|实现值|依据/边界|
|---|---|---|
|暂停|`shouldAnimate = isPlaying && isVisible && isForegroundActive && isScreenOn && !isPowerSaveMode && !staticGradientFallbackOnly`；`fluidTime` ticker 在 `LaunchedEffect(shouldAnimate...)` 中停止推进|`MeshGradientBackground.kt`；`NowPlayingScreen.kt` 传 `isPlaying = playbackState.isPlaying`|
|页面不可见|Lifecycle `ON_PAUSE/ON_STOP` 置 `isForegroundActive=false`，`ON_RESUME` 恢复|`DisposableEffect` observer|
|息屏|`PowerManager.isInteractive` 初值与 `ACTION_SCREEN_OFF/ON` 广播更新 `isScreenOn`；`ACTION_POWER_SAVE_MODE_CHANGED` 更新 `isPowerSaveMode`；广播接收器在 dispose 注销|`MeshGradientBackground.kt`；未做真机锁屏/解锁验证|
|省电模式|`PowerManager.isPowerSaveMode` + 广播更新；省电时 `shouldAnimate=false`|同上；`NowPlayingScreen` 同时传 `animQuality` 的 LOW/static 降级|
|减少动态效果|调用方 `staticGradientFallbackOnly = reducedEffects || lyricConfig.staticMode || animQuality.staticGradientFallbackOnly`；此时 ticker 不推进、AGSL phase 固定 0.4、Canvas 色块 t 固定 0.4，换封面不做 800ms 淡入|`NowPlayingScreen.kt:332`；`MeshGradientBackground.kt`|
|AGSL 编译/运行失败降级|`runCatching { coverShader(field) }.getOrNull()` 失败时 `warp=null`，绘图条件降级到 Canvas 分支；API<33 直接不走 AGSL；Canvas 分支不创建 GLSurfaceView|`MeshGradientBackground.kt:407-417,428+`；T3.2 的 128²软化+Gaussian+3色块路径|
|CSP/资源释放|dispose 注销 lifecycle observer 与 broadcast receiver|`MeshGradientBackground.kt`；未做内存/泄漏 profiler|

本轮：`purifyHslColor` 接入 T3.3 限制；`MeshGradientBackground` 增加 screen-off/power-save 广播与 `isScreenOn` 门控，减少动态效果固定渲染相位，保留 shader 失败到 Canvas 的自动降级；`BackgroundColorPolicyTest`/`GaussianFallbackPolicyTest` 共 6 项本地 JUnit 通过（仅纯 JVM policy，非 Android/Compose 编译）。未做真机息屏、省电切换、减少动态效果/着色器失败注入或帧率测量。


### T4.1–T4.6 封面模式、结构与共享转场（进行中）

|任务|实现/现状|证据与边界|
|---|---|---|
|T4.1 版式尺寸表|顶部 `TopGrabberPill` 30dp 高、宽 38dp/高 5dp 把手；竖屏 page 内容水平 padding 24dp、`widthIn(max=540dp)`；歌词页 gutter≈7.3% 宽、小封面 16.6% 宽（48–72dp）；进度轨使用 `GelProgressSlider` + 时间行 12sp；transport 3 键：prev/next 42dp 图标/64dp 按钮，play 54dp 图标/74dp 按钮；底部 3 按钮 48dp 触控/42x36dp 背景；每屏文字/图标均为已实现尺寸而非像素签收|`NowPlayingScreen.kt`、`PortraitLyricsPage.kt`、`PlayerTransportDeck.kt`；**已新增** `LyricVolumeRail` 到封面 deck（`now_playing_volume_slider`），60fps scrubber/歌词预览拖动仍为 T5.2 范围；T0.5 图 12/17 已记录：小封面宽约 17.4–17.6% 屏宽、进度轨 y≈66.5–66.8% 屏高、三键中心距约 153–154px；当前尺寸是 dp 实现，不是真机像素验收|
|T4.2 沉浸式封面|`ImmersiveBlurredCoverHero` 保留全幅背景模糊层（API31+ 40dp blur 1.3x、alpha .42），封面主体宽取 min(maxWidth,560dp,maxHeight*.68*ratio)，暂停弹簧缩放 .88、播放 1.0；保留边缘 DstIn 渐变羽化|`PlayerArtworkStage.kt:242–303`；无目标暂停/播放真机截图，不能宣称阴影/羽化半径一致|
|T4.3 割裂线修复|沉浸 hero 根层加 `CompositingStrategy.Offscreen` + `clip=false`，封面层继续以垂直 DstIn 从 65% 到 100% 渐隐、左右边缘渐隐；顶部 status 渐变保留|`PlayerArtworkStage.kt:258–288`；仅源码/静态检查，未做设备逐像素半透明缝隙验证；此前「背景与控件分层」仍保留，是否整页同层需截图确认|
|T4.4 动态封面|`AnimatedAlbumArtwork` 使用静音 ExoPlayer（volume=0）、REPEAT_MODE_ONE、暂停/不可见/省电停止，解码错误 `decoderFailed` 回退静态；自动检测/手动选择入口仍在 `ArtworkChooser` 与 NowPlaying `animatedPath/animatedUrl/chooser`|`AnimatedAlbumArtwork.kt:133–255`、`PlayerArtworkStage.kt`、`ImmersiveArtworkControls.kt`；静态封面/动态封面均为已有实现，未在本轮改动解码核心；无真机播放/失败注入验证|
|T4.5 封面⇄歌词转场|`PlayerArtworkTransition` 扩展 `transitionCoverTitle/transitionCoverArtist`；封面主/圆角封面、歌词页小封面及标题/艺人使用同一 `track.id` sharedElement key；封面⇄歌词使用 `AnimatedContent` 同位转场，减少动态效果由调用方控制|`PlayerArtworkTransition.kt`、`PlayerTransportDeck.kt:121/136`、`NowPlayingScreen.kt:531/540/549`、`PortraitLyricsPage.kt:60–85`、`PlayerArtworkStage.kt:275/394`；仅静态接线，未验证 sharedElement 在 AnimatedContent/NavHost 的运行时效果与截图参数|
|T4.6 横屏/大屏|已存在 `isWideLandscape = maxWidth>=900dp || (maxWidth>=600dp && maxWidth>maxHeight)` 双栏布局，左封面/队列，右歌词；`key(track.id)` 保留 lyrics 与播放状态，导航层已有 `reduceNavigationMotion` 与 `draggingPlayer` 处理|`NowPlayingScreen.kt:312–474`、`AuraNavGraph.kt:657–740`；未做旋转/Activity重建真机测试；横屏实际像素/布局高度仍需设备验证|

本轮实际编辑：`PlayerArtworkTransition.kt`（新增 title/artist shared transition 修饰器）、`NowPlayingScreen.kt`（歌词/队列小封面、标题、艺人接入 sharedElement）、`PortraitLyricsPage.kt`（小封面/标题/艺人接入同一 key）、`PlayerTransportDeck.kt`（封面 deck 增加共享音量条 `LyricVolumeRail`，复用 AudioManager 声音流/观察者）、`LyricPlaybackRails.kt`（音量条支持主题色和 tag）、`PlayerArtworkStage.kt`（沉浸 hero 显式 Offscreen 合成层与 clip=false，保留 65%→100% DstIn 羽化）。本轮未新增可执行测试；原有 Robolectric/Compose 测试未运行（本机无 Android/Gradle）。未确认项：真机截图逐像素对比、共享元素运行行为、动态封面解码失败、横屏旋转/Activity 重建、音量为 0/不可调设备的 UI 表现。


### T5.1–T5.6 控制层与交互（进行中）

|任务|实现/证据|未确认|
|---|---|---|
|T5.1 玻璃只用于控制层|新增 `GlassControlStyles` 集中 `squircle/microChip/circular` 参数（圆角/模糊14dp/10dp、折射10/6px），`PlayerArtworkStage` 的翻译/选词按钮、`PlayerTransportDeck` 的音质微标与圆形按钮改为调用该工厂；`LiquidGlassComponents` 的按钮/胶囊/分段控件也改用该工厂。背景/内容层保持主题 surface/纯色，不透出玻璃套玻璃。`LiquidGlassStyle` 的全局 glass level/reduced transparency/motion 仍从 `LocalGlassStyle` 读取|`LiquidGlassStyle` 在内容组件的其他直接构造仍在（如菜单容器/popover），需后续 T5.1 统一审计；本机无 Compose 编译，不能宣称全部玻璃参数一致|
|T5.2 进度条|`GlassSeekSlider` 拖动态轨道高度由 6dp 增至 8dp、thumb 压力缩放 1.16；`PlayerTransportDeck.NowPlayingScrubberSection` 增加 `onSeekPreviewMs(Long?)`，拖动开始/移动/结束/取消发出 preview/null；`NowPlayingScreen` 用 `seekPreviewMs ?: positionProvider()` 给横屏/竖屏歌词渲染器提供预览时间，并阻止此时自动沉浸；切歌清空 preview|尚未实现独立的“拖动时显示目标时间浮层”（时间行显示 derived displayedMs）；未做真机触感/布局验证|
|T5.3 自动沉浸|`NowPlayingScreen` 在 `PointerEventPass.Initial` 只读不消费地监听 down，任意触摸/滑动/点击刷新 `lastInteractionTime`；`LaunchedEffect` 在 `activeTab==LYRICS && idle in 0/5/10/20 && !overlay && !touching && seekPreviewMs==null` 时延时设置 focused，触摸立即取消；菜单/分享/搜索/音质等 overlay 阻止计时。`ImmersiveBars` 仍按配置隐藏系统栏。`LyricCustomizationScreen` 已有 idle 选项（0/5/10/20）|自动滚动本身不产生 pointer down，因此不重置计时；控件淡入/淡出仍是 `AnimatedContent` 条件切换/既有逻辑，未做真机 10s/5s 触控与系统栏验证；`idle=0` 表示关闭，不能被旧 `takeIf` 误判为 10 的边界需设备测试|
|T5.4 手势|封面 immersive/rounded 增加 `gesturesEnabled` 与 `onDoubleTapFavorite`，horizontal swipe 可关闭，`combinedClickable` 双击关注；transport 的 prev/next `combinedClickable` 长按触发 ±10s seek。Navigator 的 `SettingsScreen` 增加 `double_tap_favorite` 开关（新 key，旧 key 不重命名），现有 `swipeMiniTracks` 也控制 NowPlaying 左右滑；迷你播放器既有 `ui_haptics_enabled`/`mini_player_track_swipe` 仍生效。下拉关闭复用 `playerDismissDrag`（阈值 72dp，取消回滚）|未实现 Android Predictive Back 的 `PredictiveBackHandler` 级手势预览；长按快退/快进为固定 ±10s，无长按持续加速/实时预览；`combinedClickable` 双击与单击可能产生手势竞争，需真机验证|
|T5.5 歌词菜单|`NowPlayingMorePopover` 新增字体大小 ± 控件（`menu_lyric_font_size`，14..64sp，结果经 `onSetLyricFontSize` 写入现有 `LyricCustomizationConfig.fontSizeSp`）、分享歌词卡片（`menu_share_lyric_card`，取当前前4行交给 `shareLines` 预览对话框）、选择歌词（`menu_select_lyrics`，切到歌词页并递增 `lyricSelectionSerial`）；标准 `AppleMusicLyricsView` 和私用 `PlayerLyricStage` 均监听 selectionRequestSerial 进入选择态/清空选择；原有翻译/音译开关、偏移微调/归零、手动搜词、重译/切换歌词、自定义入口保持|分享卡片入口当前取前4行而非先进入选择后分享；私用渲染器的选择态取消/分享仍走底部既有按钮；`LyricsUiLabels`/菜单文案中 `menuSelect` 已有，真实 Compose 交互未编译/未真机验证|
|T5.6 触觉|全局 `AuraNavGraph` 已用 `LocalHapticFeedback provides appHaptics` 包装平台反馈并读取 `settings.hapticsEnabled`，`SettingsScreen` 已有 `ui_touch_feedback` 开关；本轮 transport/封面新增/沿用的触觉都经 `LocalHapticFeedback`（不绕过全局开关）|尚未对 `performHapticFeedback` 进一步抽取统一常量（仍是 `TextHandleMove`/`LongPress` 直接使用），且 Android 触觉 API 的实际强度/设备支持未验证|

本轮实际改动：新增 `GlassControlStyles.kt`；`GlassSeekSlider.kt`（拖动态加粗）；`PlayerTransportDeck.kt`（重采样 preview、音量条、transport 长按、共享玻璃样式）；`PlayerArtworkStage.kt`（双击/可关滑动手势、共享玻璃样式）；`NowPlayingSheets.kt`（字体大小/分享卡片/选择歌词菜单项）；`NowPlayingScreen.kt`（seek preview/自动沉浸门控、手势开关/长按/双击接线、字体与选择请求状态）；`AuraPreferencesRepository.kt`/`AuraMusicViewModel.kt`/`SettingsScreen.kt`/`AuraNavGraph.kt`（`double_tap_favorite` 新持久化 key 与开关、字体大小写回既有 lyricConfig）；三语资源 `dock.xml`/`np_renderer.xml`；标准/私用 `PlayerLyricStage.kt` 与 `AppleMusicLyricsView.kt`（选择请求 serial）。仅源码静态接线与格式检查；本机无 Android/Compose/Gradle，未运行新增 UI 行为测试、未做真机验证。


### T6.1–T6.7 全局 UI 统一（进行中）

先给出审计：页面层待处理/已存在的共享件及写死色清点（扫描 `app/src/main/java/com/aura/music/ui/**/*.kt` 的 `Color(...)`/`Brush`/`Color.White|Black` 51 处命中，包含表达色 token 的 Theme、播放器遮罩与少量渐变；新 `AuraCatalog/LargeTitleScaffold/SongRow` 已是共享组件）。

|任务|本轮实现/现状|证据与边界|
|---|---|---|
|T6.1 写死颜色+令牌|`Theme.kt` 增加 `AuraColorTokens`（overlay/scrim/rail/guide/scrim/settings tier 色等）和 `UiLayoutTokens`（34/28/22/20/17/16/15/13/12 sp、16dp page/24dp section/64dp row/48dp artwork/8dp artwork radius/12dp grid/24dp card/34dp sheet/48dp touch）；`SearchScreen` hairline/placeholder、`LibraryScreen` 字母索引 rail、`PluginManagerScreen` selected 字色、`QqMusicSheet` 二维码白底、`NowPlayingScreen` rim、`NowPlayingSheets` scrim 改用 token；`SettingsDirectory` 的 10 个 icon fallback 色改用 token。|`Theme.kt`、`UiLayoutTokens.kt`、`SearchScreen.kt`、`LibraryScreen.kt`、`PluginManagerScreen.kt`、`QqMusicSheet.kt`、`NowPlayingScreen.kt`、`NowPlayingSheets.kt`、`SettingsDirectory.kt`；尚未全部替换（仍扫描到约 51→67 处含 gradient/comp Color，说明本轮又加入了部分 token 内部常量定义）；不宣称零写死颜色|
|T6.2 悬浮玻璃标签栏|已有 `LiquidMergingBottomDock`：4 tabs（home/library/cloud/me）+独立 search 圆形按钮；API33+ 走 vendored `LiquidBottomTabs` 拖动选中、按住折射/放大、松手 spring 落位；`GlassTabBar` fallback 也有 draggable 选中、`tabFeedback` 跨标签触觉。本轮给 search 按钮加 selected semantics，保留 48dp 触控目标与 `nav_search` tag。|`LiquidGlassComponents.kt:207–240,344–455`；`TabFeedback.kt`；`AuraNavGraph.kt:271–279,624–654`；未做真机拖拽/折射观察，未把四个 tab 的视觉效果宣称与截图一致|
|T6.3 迷你播放器/滚动收起|`LiquidMergingBottomDock` 现在始终在导航栏上方绘制 `GlassMiniPlayer`（位于 16dp 水平 padding 的主列），滚动 `isScrolledDown` 时通过 `GlassTabBar(... isScrolledDown=compact ...)` 收缩为图标紧凑栏，同时保留迷你播放器；滚动收起逻辑由 `AuraNavGraph` nested-scroll 阈值 32dp 触发。**兼容约束：保留 `nav_search`/tabs 可点击，原有 `BrowseDockTest`/`DockFrameTest` 预期不被破坏**|`LiquidGlassComponents.kt:212–237`；`AuraNavGraph.kt:235–280,624–654`；未运行 instrumented 测试/真实滚动帧率，compact 时仍保留紧凑 tab 图标而不是完全隐藏|
|T6.4 设置页|已有 `SettingsDirectory` 分组圆角列表（18dp surface、搜索过滤、10 个项目/分组、值摘要、分组导航），`SettingsScreen` 已使用 `LargeTitleScaffold`、`SettingsGroup`、`GlassSettingsSection`；本轮把目录行最小高度 54dp 提为 64dp，保留所有 DataStore key/入口；`docs/settings-audit.md` 记录所有原键零改名。|`SettingsDirectory.kt`、`SettingsScreen.kt:180–240`、`docs/settings-audit.md`；未重新做全部 AuraSettings 字段与设置 group 的逐项行级映射审计；T6.4 尚未达到全 iOS 视觉截图签收|
|T6.5 页面|主页 `HomeScreen` 使用 LargeTitleScaffold+InsetGroupedList hero+独立大标题；本地 `LibraryScreen` 已有 LargeTitle、内容/分类/歌单/字母索引/搜索；云端 `BrowsePages.CloudPage`、个人 `PersonalPages.PersonalPage`、搜索 `SearchScreen`、专辑/艺人详情 `BrowseDetail` 已存在并使用共享 `LargeTitleScaffold`/`AlbumCard`/`TrackArtworkBox`；`BrowseDetail` 已有封面取色 header 背景、play/shuffle pill、artist 页面圆形 cover、playlist more menu。|`HomeScreen.kt:161+`、`LibraryScreen.kt:409+`、`BrowsePages.kt:58–172`、`PersonalPages.kt:46+`、`SearchScreen.kt:141+`；大部分为原有实现/前轮未提交改动，本轮只改少量 token 与目录行高；无 T6.5 目标的真机截图逐页验收，列表/网格密度/大标题收缩需实机 |
|T6.6 弹窗/空状态/骨架|已有共享 `GlassSheet`（半高 `ModalBottomSheet` top 34dp、透明容器、recording 独立 layer，API33+ glass；expanded/无 backdrop 退回 surface）、`GlassMenu`（玻璃 floating popover）、`GlassDialog`、`EmptyState`、`SkeletonShimmer`（reduced motion static），并接入歌曲行菜单/多页 sheet。|`AuraCatalog.kt:63–126`、`SongRow.kt:46–53`、`LibraryScreen.kt`/`QqMusicSheet.kt`/`TrackInfoSheet.kt`/`AiPlaylistCreatorSheet.kt`；未把所有 AlertDialog/旧 ModalBottomSheet 全量替换，T6.6 仍需逐弹窗审计|
|T6.7 歌曲行|已有 `SongRow`：左滑下一首/入队菜单、右滑切换收藏、长按菜单（`GlassMenu`），并暴露 `CustomAccessibilityAction`；`LibraryScreen` 已调用 SongRow。**当前手势方向按源码：offset>=threshold 右滑收藏、左滑 menu；注释与代码保持既有实现，未改变平台语义**。|`SongRow.kt:19–53`；`LibraryScreen.kt:1100`；未做真机滑动手势/触觉/长按菜单截图验证|

降级：`GlassStyle` + `LocalGlassStyle` 已在根 `CompositionLocalProvider` 按 `reduceTransparency/reduceMotion` 处理；API33+ LENS、API31–32 BLUR/无 lens、较旧 SOLID；`LiquidGlassModifier` 捕获 RuntimeShader 失败后降为 blur/纯色。未做逐 API 设备验证。

本轮只做 T6.1/T6.2/T6.4/T6.6/T6.7 的静态增量审计与少量接线修复，不能把已有前轮代码当作本轮重新完成的 P6 全量实现。未运行 Android/Compose/Robolectric/Instrumentation 测试，也无 T6.5/T6.7 真机截图验收。


### T7.1–T7.4 验收与差异表（进行中）

**T7.1 调试版状态画廊**：`app/src/debug/java/com/aura/music/ui/settings/GalleryEntry.kt` 已替换原组件 gallery 入口为**固定假数据的歌词状态画廊**：左侧 8 个状态（逐字/逐行/无歌词/翻译/音译/对唱与背景/间奏/长歌词），可切深/浅色、100%/130% 字体、位置 ±1s；阶段显示 `AppleMusicLyricsView`，所有 fixture 不读取/写入真实播放状态和偏好；`lyric_gallery_entry`/`lyric_gallery_state_*`/`lyric_gallery_dialog`/`lyric_gallery_stage` testTag 供设备测试。release 仍为空实现。仅源码实现；未编译、未运行、未做截图。

**T7.2 稳定性自测清单（未执行）**：快速连切歌 100 次、反复进出歌词页 50 次、旋转、字体 130%、省电模式、息屏再亮屏、断网、歌词解析失败均未在真机/CI 跑；本轮无 Android SDK/Gradle，无法给出通过结论。已有降级代码：歌词解析失败由返回空/异常保护回退，背景 shader 失败->Canvas，动态封面解码失败->静态，主线程无磁盘/网络解码（静态检查）。

**T7.3 无障碍**：`AppleMusicLyricsView` 根 semantics 增加 `liveRegion=Polite` 与 `contentDescription=当前行（+译文）`，当前行变化由 `findActiveLyricIndex` 驱动；保留上下半屏 customActions。`AnimatedWaveformBars` 在 `LocalGlassStyle.reduced` 时停止动画并固定低电平；`LargeTitleScaffold` 的 blur 和背景/歌词 reduced-motion 分支保持。未运行 TalkBack/无障碍服务或真机 130% 字体；当前行描述无翻译时的朗读/语言切换和所有节点语义合并未验证。

**T7.4 与截图差异表（未签收）**：

|状态/元素|参考（T0.5）|当前源码|结论/原因/下一步|
|---|---|---|---|
|歌词逐字焦点|图 12/17：左内缘约 7.4–8.1% 屏宽，焦点全图 y≈27.1–28.6%，进度轨 y≈66.5–66.8%|标准渲染器 Cener 0.35、窄屏 padding 20dp、外层歌词 gutter≈7.3%；进度/传输仍由现在页面布局决定|**未一致签收**：存在近似比例与多个独立来源，缺少同曲同帧配对；需真机配对截图测量|
|逐行/无歌词/翻译/音译/对唱/和声/间奏/长歌词|仅有部分参考图，无完整状态截图|画廊固定 fixture 可一键选择；源码分支均已存在|**未确认**：未截图设备运行，不能宣称视觉一致|
|封面/背景|图 16/20-00-07 等近似封面态参考|已有 Offscreen+DstIn 约 65%→100% 渐隐、暂停 .88、动态封面静音循环/降级|**未确认**：仍需逐像素半透明边缘/状态截图，没有承诺一模一样|
|控件/菜单/弹窗/队列|图 12/16/17 仅控制态；无普通页面/菜单截图|共享 GlassSheet/GlassMenu/SettingsGroup/SongRow 已存在，部分业务弹层仍用旧容器（见 `docs/design/acceptance.md` 清单）|**差异/待办**：未全部替换容器，导航玻璃视觉/对话框实际表现未验证|
|横屏/大屏|无可用目标实拍|源码双栏/缩窄/旋转状态保留，但无设备验证|**未确认**|
|深浅色/字体 130%/减少动态/降低透明度|截图有限、无完整矩阵|根 theme/GlassStyle/画廊支持切换，源码分支存在|**未确认**：无设备矩阵/无 TalkBack/无省电/息屏测试|

**验收边界**：本轮仅完成 T7.1 画廊源码与 T7.3 的少量语义/动画门控、记录差异表；所有 T7.2/T7.4 运行验收、截图比较、性能/耗电/稳定性均未执行，不得写成通过。


### P7 第 8 轮补充：固定夹具共享与验收边界

- `LyricGalleryState`/`lyricGalleryFixture` 已从 debug 画廊提取到 `core/lyrics-ttml/.../model/LyricGalleryFixtures.kt`，画廊与纯 JVM 测试共用同一固定数据源；覆盖 8 状态、220 行长歌词、对唱/背景声部与 7 秒间奏。
- `AppleMusicLyricsView` 当前行无障碍描述改为基于 `activeIndex` 的 `derivedStateOf`，在根 semantics 以 `LiveRegionMode.Polite` 播报当前行（含译文），修复了早先可能以首次位置计算后不随播放更新的问题。
- T7.1 画廊源码与 T7.3 语义门控有静态实现；T7.2 稳定性矩阵、T7.4 真机/截图差异签收仍缺证据，未宣称完成。


### P7 第 8 轮补充：纯 JVM 重复稳定性检查

本轮新增 `LyricStabilityTest`（纯 JVM，3 项通过）：100 次混合异常/正常歌词解析不抛异常且输出行数有界、100 次切歌模型归一化幂等且时间不倒序、220 行长歌词的均衡换行覆盖所有词且 100 次错峰运行不越界并保持旧 token 无效。该检查不连接 Android、不执行 Compose/播放器/着色器/解码器，不等价于 T7.2 的 100 次真机切歌、50 次歌词页进出、旋转/省电/息屏/断网稳定性验收；T7.2 运行项仍标未确认。


### T6.1 颜色令牌收尾（增量）

本轮将播放器/歌词/共享组件中剩余命名颜色（`Color.White`/`Color.Black`/`Color.Transparent`/`Color(...)`）迁移到 `AuraColorTokens`：`NowPlayingSheets` PopoverChip selected ink、`LyricPlaybackRails` rail/ink 默认值、`PlayerArtworkStage` 遮罩/rim/DstIn、`PlayerQueueStage` 选中 rim、`PlayerTransportDeck` 阴影/收藏 rim、`PortraitLyricsPage` 歌词 scrim/选中态、`AuraDesignPrimitives`/`AuraCatalog`/`SongRow`/`SettingsDirectory`/`AiSettingsScreen`/`PluginManagerScreen` 的透明背景。`Theme.kt` 中仍保留主题定义自身颜色，页面目录与播放器 UI 目录不再有 `Color(0x...)`/命名 `Color.White|Black` 字面量；剩余 `Brush.*` 仅用于动态主题渐变（SkeletonShimmer、LargeTitle fade、封面 DstIn/Dynamic mesh、BrowseDetail 取色 header）而非写死颜色。未做 Compose 编译/截图验收。


### P7/T7.3 无障碍文本提取（增量）

`AppleMusicLyricsView` 的当前行播报文本已提取为纯函数 `lyricAccessibilityLineText(lines, activeIndex, emptyLabel)`（`core/lyrics-ttml/src/main/java/com/aura/lyrics/ui/LyricAccessibility.kt`），由视图仍以 `derivedStateOf(activeIndex)` 驱动 Polite liveRegion。`LyricAccessibilityTest` 2 项本地纯 JVM 通过（当前行+译文、空列表/越界/空译文兜底）。未运行 TalkBack 或 Compose 编译。


### T5.1/T6.6 玻璃控制样式收尾（增量）

本轮将剩余 `LiquidGlassStyle(...)` 直接构造统一改为 `GlassControlStyles` 工厂：`AuraCatalog` 的圆形按钮/玻璃弹窗/菜单、`OnboardingWizardScreen` 选项卡、`BrowsePages` 搜索框、`LiquidGlassComponents` 的玻璃菜单容器、`GlassSegmentedControl` 的选中胶囊。`LiquidGlassModifier.kt` 中的默认 `LiquidGlassStyle()` 与 `GlassControlStyles` 自身工厂为允许的定义入口；其余业务 UI 不再各自写模糊/折射参数。未做 Android/Compose 编译或截图验证，控制层玻璃视觉一致性仍待设备确认。


### P6/T6.6 弹层容器收尾（增量）

本轮将业务弹层中剩余旧容器改为共享玻璃容器：
- `NowPlayingSheets.kt` 的添加歌单、手动歌词搜索、睡眠定时器由 `ModalBottomSheet` 改为 `GlassSheet`（保留各自业务状态和回调）。
- `AudioSignalPathSheet.kt` 由 `ModalBottomSheet` 改为 `GlassSheet`。
- `ImmersiveArtworkControls.kt` 的动态封面选择、`NowPlayingScreen.kt` 的歌词分享卡片、`SettingsScreen.kt` 的文件夹移除/面板重置/缓存清理确认、`AppFontSetting.kt` 的字体选择、`PersonalPages.kt` 的在线歌单输入由 `AlertDialog` 改为共享 `GlassDialog`。
- 源码中业务 UI 的旧 `AlertDialog`/`ModalBottomSheet` 直接调用已清零；`AuraCatalog.kt` 自身是 `GlassSheet` 的实现载体，允许直接使用 `ModalBottomSheet`。未做 Android/Compose 编译或设备弹窗布局/展开收起验证；旧 `NowPlayingMorePopover` 仍保留其自定义定位 popover，不在本轮强改。


### P7/T7.1 画廊补充：播放/沉浸开关

`GalleryEntry.kt` 增加固定状态下的 Play/Pause 与 Immersive/Controls 切换（仅改 fixture 的 `isPlaying`、`LyricCustomizationConfig.staticMode/immersiveIdleSeconds`），不写真实偏好。仍为 debug-only 歌词状态画廊；封面模式、队列半高、菜单、转场、横屏矩阵尚未纳入该画廊，T7.4 仍需真机截图签收。


### P7/T7.2 Robolectric 稳定性测试源码（未本地执行）

新增 `app/src/test/java/com/example/LyricPageStabilityTest.kt`：50 次歌词视图进入/退出循环、100 次曲目 fixture 切换（逐字 ↔ 220 行长歌词）并等待 Compose idle，验证不保留上一首对象。该文件只作为 Robolectric 测试源码提交，当前环境无 Android SDK/Gradle，未编译未执行；不等价于真机旋转/130%/省电/息屏/断网矩阵。


### P7/T7.1 画廊全页矩阵（增量）

`GalleryEntry.kt` 新增 Full/Lyrics 模式及 Cover/Queue/Lyrics 三个固定 tab：Full 模式用固定 `PlayableTrack`/`PlayerPlaybackState` 渲染真实 `NowPlayingScreen`（不启动播放器、不写偏好），可在封面、队列、歌词之间一键切换，并可叠加固定 Play/Pause、Immersive/Controls、深/浅色与 100%/130% 字体缩放；Lyrics 模式继续使用纯 `AppleMusicLyricsView` 固定状态（逐字/逐行/无歌词/翻译/音译/对唱/和声/间奏/长歌词）。封面长标题用固定长标题 fixture 覆盖截断；未纳入更多菜单/半高弹层/共享转场动画的独立状态按钮，T7.4 仍需设备截图签收。


### 第 13 轮：liquidglass 模块真实单测

`core/liquidglass/build.gradle.kts` 补 `testImplementation(libs.junit)` 后，`:core:liquidglass:testDebugUnitTest` 在 JDK 21 + Gradle 9.9.3 + compileSdk 37.2 下真实编译并运行，`BackgroundColorPolicyTest` 4 项与 `GaussianFallbackPolicyTest` 2 项共 6 项通过；此前该模块测试源无 junit 依赖，从未进入编译。真机背景观感/帧率/省电行为仍未确认。


### 第 14 轮：真实单测修复 hasWordTiming 与时钟用例

真实 Gradle 单测暴露并修复：`LyricLine.hasWordTiming` 因 Elvis 与 `||` 优先级错误，在 `timedWords=false` 时仍被 `syllables.size>1` 判为 true（TTML `itunes:timing="Line"` 会误走逐字渲染），已加括号修正；`LyricClockBoundaryTest` 的 `durationMs=1800` 断言与实现钳制语义冲突，已改为 durationMs=3000 校验 1.5x 外推、另用 `copy(durationMs=1800)` 校验钳制。复跑 `:core:lyrics-ttml:testDebugUnitTest` 40 项、`:app` 纯 JVM 30 项全部通过；Robolectric 类在 Linux aarch64 无原生运行时，仍由 x86_64 CI/设备验证。


### 第 14 轮补充：debug APK 构建证据

本机 JDK 21 + Gradle 9.9.3 + Android SDK（platform 37.2 / build-tools 36.0.0、37.0.0）执行 `:app:assembleDebug` 成功（5m44s，148 tasks），生成 `app/build/outputs/apk/debug/app-debug.apk`；证明本轮所有 Kotlin/资源/Manifest 改动可完整编译打包。真机安装运行、Compose 截图、TalkBack、稳定性与性能仍未执行。


### 第 17 轮：私有 AMLL 变体构建修复

`app/src/privateAmll/.../PlayerLyricStage.kt` 的 `return@key` 在 Kotlin 2.4 下生成非局部返回合成类，D8 9.5.29 拒绝其 dex 格式（`PlayerLyricStageKt.class` 的 `$$$$$NON_LOCAL_RETURN$$$$$`）；改为 `if/else`。`:app:assembleDebug -PprivateAmll=true` 真实构建成功（2m12s，166 tasks），`:private-renderer` 模块与私有源集完成编译与打包；设备运行与画面仍未验证。


### 第 18 轮：画廊菜单与半高弹层固定状态

`GalleryEntry.kt` 新增 Stage/Menu/Playlist/Search/Sleep overlay 切换（testTag `lyric_gallery_overlay_*`），分别渲染真实 `NowPlayingMorePopover`、`AddToPlaylistSheet`、`ManualLyricSearchSheet`、`SleepTimerSheet`，全部使用固定 fixture、回调为空、不写偏好；补齐 T7.1 对 T0.4「菜单/弹层」缺图状态的源码覆盖。`:app:compileDebugKotlin` 通过；设备截图、半高展开/收起、键盘遮挡仍待验收。


### 第 18 轮：T7.3 减少动态效果接入

`NowPlayingScreen` 的 `reducedEffects` 此前只到 `PlayerLyricStage`，标准源集未继续下传；本轮补 `AppleMusicLyricsView(reduceMotion=)` 与 `resolveLyricRenderQuality(..., reduceMotion=true)`，true 时：滚动 `snapTo`（无弹簧/错峰/500ms ease）、模糊与缩放过渡 0ms、背景人声不滑入、长音强调与间奏呼吸点关闭、`wordWipeEnabled` 保留。`LyricPerformancePolicyTest` 新增用例，`:core:lyrics-ttml:testDebugUnitTest` 41 项通过；`:app:compileDebugKotlin` 与 androidTest 编译通过。设备端减少动态/系统动画关闭的实际观感与 TalkBack 实读仍未确认。

## R7 公开版复核（基线 2af60b2，工作区重新计数）

|文件|职责与证据|复核时行数|
|---|---|---:|
|NowPlayingScreen.kt|切页、沉浸、预览与宽屏布局，306–347、385–527|902|
|PortraitLyricsPage.kt|手机歌词页外边距、小封面与两组控件，44–105|119|
|PlayerTransportDeck.kt|播放和长按快进快退，218–242|617|
|PlayerArtworkStage.kt|封面、横滑与羽化，173–206、248–325、333–428|428|
|PlayerDismissGesture.kt|72dp 下拉关闭，取消归零，12–30|30|
|LyricPlaybackRails.kt|竖屏歌词进度与媒体音量，55–109|109|
|PlayerQueueStage.kt|队列列表与循环模式，46–145|195|
|NowPlayingSheets.kt|更多、搜索与选择，428–589|1266|
|AppleMusicLyricsView.kt|自研视口、逐行动效、手势，357–482、580–630、689–875|1248|
|LyricTimeline.kt|时间轴、对齐、帧读取，138–246、299–341|341|
|TimedLyricInk.kt|字级遮罩，261、434|499|
|AuraMusicViewModel.kt|取消、预取与发布，563–578、1278–1299|2463|
|LyricSession.kt|歌曲标识和请求序号，22–49|51|
|DualDeckPlayerManager.kt|播放器时钟、队列与跳转，127–131、357–371、438–446、699|1111|

- 切歌经播放器状态、ViewModel.beginLyrics、LyricSession.beginTrack 清空，publish 拒收迟到回调，AuraNavGraph.kt 126–127、685–688 还过滤不同歌曲。画面残留需区分歌词数据和页面级菜单、分享选区等临时状态。
- scrollActiveLineWithSpring 用主偏移叠加逐行延迟位移。graphicsLayer 内有距离模糊、透明度、缩放。TimedLyricInk 有连续遮罩。单一 activeIndex 排除了重叠声部。竖屏父级 7.3% 留白叠加歌词内部响应式边距，会使墨迹额外右移。
- MeshGradientBackground.kt 429–443 有动态着色与 Canvas 路径。PortraitLyricsPage 在其上再叠加渐变。沉浸封面和圆角封面是两个分支，前者有 DstIn，后者保留圆角边缘。暂停羽化和底部缝隙的实拍结果未确认。宽屏按 900dp 或横向至少 600dp 启用双栏。
- 本轮 docs/ref-screens 缺图，复测脚本不再读取手机目录。沿用历史状态矩阵作补图清单。封面与歌词的原图几何、字号、视口比例、切换曲线和所有逐像素差异未确认。
- AMLL Web c8766ba 的 packages/core/src/lyric-player/base/index.ts 120、279、893–919 对齐比例 0.35、遮罩 0.5em、错峰从 50ms 起并在焦点后除以 1.05，timeline.ts 4、582 的间奏门槛为 7000ms。固定提前 120ms 未确认。Android 911b07f 的 AMLLStyle.kt 27–28、43–45、63–65、73–74 给出 1/0.97、0.75、1em、5s 和居中 0.35。旧记录 private-renderer 的源文件名对应 refs/amll-android/amll/src/main/java/dev/yaqmc/amll/ui/。不把两种遮罩宽度混成同一版本。
