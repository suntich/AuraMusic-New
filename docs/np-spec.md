# 正在播放专项｜N0 证据基线（非视觉签收）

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
