# P3 设置与状态保留清单

对应 AuraPreferencesRepository 的持久化读取契约。旧入口 → 当前归属为功能域，不表示行级 UI 已验收；本轮未改任何存储键，也没有执行数据迁移或全库重置。

| DataStore 键 | 存储类型 | 缺省读取值 | 旧→新功能域 | 迁移 |
|---|---|---|---|---|
| `onboarding_completed` | boolean | `false` | 引导 → 保留 | 原键 |
| `app_language` | string | `AppLanguage.ZH_CN` | 语言 → 保留 | 原键 |
| `appearance_mode` | string | `AppearanceMode.OBSIDIAN_DARK` | 外观 → 保留 | 原键 |
| `folder_uris_json` | string | `emptyList()` | 媒体库 → 保留 | 原键 |
| `artist_delimiters_json` | string | `SmartArtistSplitter.defaultDelimiters` | 媒体库 → 保留 | 原键 |
| `artist_whitelist_json` | string | `SmartArtistSplitter.defaultWhitelist.toList()` | 媒体库 → 保留 | 原键 |
| `lyrico_save_strategy` | string | `LyricoSaveStrategy.WRITE_TO_AUDIO_TAG` | 歌词 → 保留 | 原键 |
| `lyrico_preferred_format` | string | `PreferredLyricFormat.TTML` | 插件 → 保留 | 原键 |
| `lyrico_auto_cover` | boolean | `true` | 插件 → 保留 | 原键 |
| `lyrico_min_score` | int | `45` | 插件 → 保留 | 原键 |
| `lyrico_ui_style` | string | `LyricoUiStyle.MIUIX` | 插件 → 保留 | 原键 |
| `transition_mode` | string | `TransitionMode.AUTO_MIX` | 播放 → 保留 | 原键 |
| `mix_on` | boolean | `true` | AutoMix → 保留 | 原键 |
| `mix_stretch` | int | `4` | AutoMix → 保留 | 原键 |
| `mix_min` | int | `3` | AutoMix → 保留 | 原键 |
| `mix_max` | int | `12` | AutoMix → 保留 | 原键 |
| `crossfade_seconds` | int | `6` | 播放 → 保留 | 原键 |
| `protect_same_album` | boolean | `true` | AutoMix → 保留 | 原键 |
| `background_analysis_strategy` | string | `BackgroundAnalysisStrategy.QUEUE_PRIORITY` | AutoMix → 保留 | 原键 |
| `halcyon_cover_style` | string | `HalcyonCoverStyle.IMMERSIVE_LARGE` | 正在播放 → 保留 | 原键 |
| `album_artwork_choices` | string | `emptyMap()` | 专辑封面 → 保留 | 原键 |
| `auto_animated_artwork` | boolean | `true` | 外观 → 保留 | 原键 |
| `accent_choice` | string | `旧 dynamic_album_theme 为 true 时 ARTWORK，否则 BLUE` | 外观 → 保留 | 原键 |
| `custom_rgb` | int | `0x007AFF` | 外观 → 保留 | 原键 |
| `glass_level` | float | `0.5f` | 外观 → 保留 | 原键 |
| `reduce_transparency` | boolean | `false` | 外观 → 保留 | 原键 |
| `ui_haptics_enabled` | boolean | `true` | 外观 → 保留 | 原键 |
| `mini_player_track_swipe` | boolean | `true` | 播放 → 保留 | 原键 |
| `reduce_motion` | boolean | `false` | 外观 → 保留 | 原键 |
| `dynamic_album_theme` | boolean | `false` | 外观 → 保留 | 原键 |
| `lyric_config_json` | string | `LyricCustomizationConfig()` | 歌词定制 → 保留 | 原键 |
| `ai_profiles_json` | string | `DefaultAiPresets.createDefaultProfiles()` | AI → 保留 | 原键 |
| `active_ai_profile_id` | string | `AiPresetType.DEEPSEEK.id` | AI → 保留 | 原键 |
| `translation_strategy` | string | `TranslationStrategy.AI_FIRST_FALLBACK_LOCAL` | AI → 保留 | 原键 |
| `translation_target_lang` | string | `当前应用语言` | AI → 保留 | 原键 |
| `audio_eq_preset` | string | `com.aura.audio.AudioEqPreset.DEFAULT` | 播放 → 保留 | 原键 |
| `playback_audio_quality` | string | `com.aura.audio.PlaybackAudioQuality.LOSSLESS_ALAC` | 播放 → 保留 | 原键 |
| `animation_quality_tier` | string | `AnimationQualityTier.AUTO` | 外观 → 保留 | 原键 |
| `ai_chat_privacy_confirmed` | boolean | `false` | 评论隐私 → 保留 | 原键 |
| `comment_debug_logging` | boolean | `false` | 评论源 → 保留 | 原键 |
| `last_mediastore_gen` | long | `0L` | 扫描游标 → 保留 | 原键 |
| `last_mediastore_scan_sec` | long | `0L` | 扫描游标 → 保留 | 原键 |
| `browser_search_log` | string | `[]` | 搜索历史 → 保留 | 原键 |
| `browser_recent_plays` | string | `[]` | 播放历史 → 保留 | 原键 |
| `FRAME_OVERLAY` | boolean | `false` | 调试 → 保留 | 原键 |
| `RECORD_JANK` | boolean | `false` | 调试 → 保留 | 原键 |
| `qq_session_json` | string | `无会话` | 账号 → 保留 | 原键 |

评论 Cookie、云端歌单链接使用独立存储；插件配置、歌词 JSON 子字段、队列、歌单和 SAF 授权不能通过清空 aura_prefs 重置。

尚未完成逐行审计：每项入口可达性、子页面内部选项、受保护的凭据与插件配置，以及分组恢复默认的白名单。暂不提供会误删用户数据的全局重置。

外观、语言、歌词现已接入 `ResettablePanel` 显式键白名单，每次确认后仅执行一次 DataStore edit。外观不清除逐专辑封面选择；歌词不清除逐曲偏移或手动锁定；语言不重置翻译目标。无通用清库回退路径。

`artist_aliases_json`（aura_prefs / string / 缺省空映射）：设置→存储→艺人规则。新键，不更名旧键。更新派生的 `splitArtistsPipe`，不重写原始 `artist` 标签、收藏或歌词。

`app_font_family`（aura_prefs / string / 缺省 `system`）：设置→外观→应用字体，跟随外观组恢复默认。Android 10+ 使用公开 SystemFonts API 枚举当前设备可见字面，旧版列出系统命名字族；不访问其他应用的私有字体。不附带苹果字体，仅使用设备已有或用户授权导入的简体苹方粗体字面，不据文件名断言 iOS 发行版本。

设置目录按聆听体验、个性化、曲库与服务、应用信息分组。外观详情拆分主题与字体、交互与辅助功能、动态封面、渲染质量；播放详情拆分常用操作、过渡模式、音质、定时器。搜索仍跳转到对应功能（含插件/AI 外部目的地），宽屏保持双栏。只更改界面和排列，原面板 ID、持久化键、回调和重置范围不变。动态背景使用固定的封面预处理柔化，不增加设置项。

1.99beta：设置→语言新增全局译文语言入口，复用 AI 面板既有 translationTargetLanguage 与策略，不更改界面语言。离线翻译改用应用内 HTTPS 下载的专用 Bergamot 双语翻译包；非英语语言之间经英语中转，不再触发系统下载。设置→播放→AutoMix 模型中心提供可选 UVR 伴奏导出（本地 44.1kHz 双声道 PCM16 WAV，不处理受保护的流）。网页账号与平台授权仍然分离。
