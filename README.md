# Aura Music (Aura 音乐)

[![Android SDK](https://img.shields.io/badge/Android-SDK%2036-blue.svg)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-brightgreen.svg)](https://developer.android.com/jetpack/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

[English](#english) | [简体中文](#简体中文)

---

## 简体中文

**Aura Music** 是一款专为 Android 打造的高端原生无损音乐播放器。它完美融合了 **iOS 27 Apple Music (Liquid Glass)** 视觉美学、**AMLL (applemusic-like-lyrics)** 60fps 逐字卡拉OK歌词引擎、**Halcyon QQ 音乐插件化数据源**、**Lyrico 插件系统 (Miuix / SaltUI 双风格)**、大模型 AI 歌词翻译（支持 OpenAI、Claude、Gemini、DeepSeek 及 ML Kit 离线机翻）以及专业级 **Auto Mix DSP** 音频处理器。

---

### ✨ 核心特性 (Key Features)

1. **1:1 iOS 27 Liquid Glass 动态播放页**
   - 严格锁定三段式无滚动视口（沉浸式动态封面、60fps 逐字歌词、播放队列）。
   - 全局基于当前专辑封面动态取色的实时 **Mesh 渐变流光背景**（带暂停流速平滑衰减与静态 128×128 胶片颗粒）。
   - iOS 27 风格的 `•••` **毛玻璃浮动 Popover 菜单**：一触唤醒音质切换（无损 ALAC、杜比全景声、Hi-Res）、EQ 预设、倍速、睡眠定时、歌词翻译及封面操作。
   - 底部严格白名单三按钮工具栏（歌词、AirPlay/输出路由、播放队列）。

2. **60fps AMLL 逐字卡拉OK歌词引擎**
   - 独立高频时间轴时钟（`positionMsFlow`），主 UI 树零高频重组，保证逐字扫光丝滑流畅。
   - 支持 AMLL TTML 逐字时间轴、网易云 YRC、QQ 音乐 QRC 及标准 LRC 歌词。
   - 智能呼吸式间奏点（`•••`）与距离景深模糊（DoF Blur）。

3. **Halcyon QQ 音乐扫码登录与流媒体解析**
   - 支持手机 QQ 官方二维码扫码登录及高级 Cookie 导入（零服务后端，所有凭证仅存本机）。
   - 完美同步个人歌单、喜欢音乐，并支持从 QQ 音乐服务器拉取高码率流媒体与无损音频。

4. **Lyrico 插件化歌词与封面生态**
   - 兼容 CommonJS / ESM 脚本沙箱（通过 QuickJS-ng 运行）。
   - 内置 **AMLL TTML 库**、**网易云多格式**、**QQ 音乐源**与 **LRCLIB** 四大主流插件。
   - 提供 Miuix（圆润卡片）与 SaltUI（极简线条）双重设置面板风格。

5. **AI 智能大模型与本地离线机翻**
   - 内置 OpenAI、Claude、Gemini、DeepSeek 四家主流 AI 大模型预设 API 接口。
   - 当无双语歌词时，支持一键调用 AI 诗意翻译，并在无网时自动降级到端侧 **ML Kit** 离线语言包。

6. **Auto Mix DSP 节拍混音与音效引擎**
   - 支持节拍相位同步、Camelot 调性检测、250Hz 高通低音置换。
   - 内置多段 Biquad EQ 预设（深夜模式、人声增强、低音增强）与等响度交叉淡入淡出。

---

### 🛠️ 技术栈与架构 (Tech Stack & Architecture)
- **UI 框架**: Jetpack Compose + Material Design 3 (M3) + Liquid Glass AGSL Shaders.
- **音频引擎**: Media3 ExoPlayer (Dual-Deck 架构) + 自研 AutoMixAudioProcessor.
- **本地持久化**: Room Database + DataStore Preferences.
- **脚本沙箱**: QuickJS-ng (CommonJS 插件宿主引擎).
- **网络与序列化**: OkHttp + kotlinx.serialization.

---

### 🙏 致谢与开源引用 (Acknowledgments & Third-Party Code)
本项目在开发过程中借鉴和吸取了以下优秀开源项目的核心设计与代码：
- [Steve-xmh/applemusic-like-lyrics](https://github.com/Steve-xmh/applemusic-like-lyrics) (AMLL 逐字歌词渲染规范与 TTML 时间轴解析)
- [Replica0110/Lyrico](https://github.com/Replica0110/Lyrico) (Lyrico 插件清单规范与 CommonJS 脚本宿主)
- [Halcyon](https://github.com/halcyon-project) (QQ 音乐扫码登录协议与流媒体 Vkey 鉴权思路)
- [amll-dev/amll-ttml-db](https://github.com/amll-dev/amll-ttml-db) (社区精选逐字双语 TTML 歌词数据库)

---

### 📄 开源协议许可 (License)
本项目采用 [MIT License](LICENSE) 开源协议进行许可。您可以自由地分发、修改和衍生使用本软件。

---

<a name="english"></a>
## English

**Aura Music** is a high-end native Android lossless music player built with Kotlin and Jetpack Compose. It harmonizes the **iOS 27 Apple Music (Liquid Glass)** visual aesthetic, the **AMLL (applemusic-like-lyrics)** 60fps syllable karaoke engine, **Halcyon QQ Music Halcyon-style cloud sources**, the **Lyrico plugin manager (Miuix & SaltUI)**, LLM AI lyric translation (OpenAI, Claude, Gemini, DeepSeek & ML Kit offline fallback), and professional **Auto Mix DSP** audio processing.

---

### ✨ Key Features

1. **1:1 iOS 27 Liquid Glass Fullscreen Now Playing**
   - Strict 3-section locked viewport: Immersive cover stage, 60fps AMLL lyrics, and playback queue.
   - Real-time **Mesh Gradient Background** extracted from album artwork with velocity damping and film grain.
   - iOS 27 frosted **Popover Menu (`•••`)**: Quick access to audio quality (Lossless ALAC, Dolby Atmos, Hi-Res), EQ presets, playback speed, sleep timer, and track actions.
   - Clean 3-button bottom utility dock (Lyrics, AirPlay/Audio Output, Queue).

2. **60fps AMLL Syllable Karaoke Engine**
   - Isolated high-frequency clock (`positionMsFlow`) prevents main UI recomposition churn.
   - Supports AMLL TTML syllable timing, NetEase YRC, QQ Music QRC, and standard LRC.
   - Breathing interlude dots (`•••`) and DoF optical blur tiers.

3. **Halcyon QQ Music Integration**
   - Official QR code login and manual Cookie support (local-only storage, zero backend required).
   - Syncs personal playlists, favorites, and high-bitrate streaming tracks directly from QQ Music servers.

4. **Lyrico Plugin Ecosystem**
   - CommonJS / ESM script sandbox powered by QuickJS-ng.
   - Built-in AMLL TTML, NetEase, QQ Music, and LRCLIB plugins.
   - Dual-style settings UI supporting Miuix (rounded cards) and SaltUI (minimalist hairlines).

5. **AI & On-Device Offline Lyric Translation**
   - Built-in presets for OpenAI, Claude, Gemini, and DeepSeek.
   - Translates lyrics instantly via LLM, automatically falling back to **ML Kit** on-device offline language packs when offline.

6. **Auto Mix DSP & Audio Equalizer**
   - Beat phase synchronization, Camelot wheel key detection, and bass swapping.
   - Biquad EQ presets (Late Night, Vocal Boost, Bass Boost) and equal-power crossfade.

---

### 🛠️ Tech Stack
- **UI**: Jetpack Compose, Material 3, Liquid Glass AGSL Shaders.
- **Audio**: Media3 ExoPlayer (Dual-Deck architecture) + Custom AutoMixAudioProcessor.
- **Persistence**: Room Database & DataStore.
- **Scripting**: QuickJS-ng.
- **Networking**: OkHttp & kotlinx.serialization.

---

### 🙏 Acknowledgments & Third-Party References
Aura Music stands on the shoulders of these remarkable open-source projects:
- [Steve-xmh/applemusic-like-lyrics](https://github.com/Steve-xmh/applemusic-like-lyrics) (AMLL syllable karaoke rendering & TTML parser)
- [Replica0110/Lyrico](https://github.com/Replica0110/Lyrico) (Lyrico plugin manifest & CommonJS host)
- [Halcyon](https://github.com/halcyon-project) (QQ Music QR login protocol & Vkey auth logic)
- [amll-dev/amll-ttml-db](https://github.com/amll-dev/amll-ttml-db) (Community syllable TTML lyric database)

---

### 📄 License
Aura Music is open-sourced under the [MIT License](LICENSE).
