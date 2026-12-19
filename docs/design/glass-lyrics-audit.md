# Phase 1 · Android 光学与歌词审计

基线：`8541d47`。以下为源码行为，不是截图或设备测量。

- Android 原生 Kotlin 2.4.21、AGP 9.1.1、Gradle Wrapper、Compose BOM 2026.02.00 / Material 3 + Rounded Icons、Navigation Compose 2.8.9、ViewModel + Flow、DataStore + Room、Media3 1.5.1。minSdk 24 / target 36 / compile 36.1。动画使用 Compose spring、graphicsLayer、RenderEffect/AGSL。不是浏览器、RN 或 SSR；登录 WebView 不承载播放器。
- `LiquidGlassModifier.liquidGlass` 已调用 Kyant drawBackdrop / vibrancy / lens，不是全站假玻璃。无采样源或旧系统有底色/边线降级。`GlassTabBar` 的 Row 内各项只独立 animateFloatAsState + background + gelPress；无共享移动坐标、速度估计或采样文字的透镜。`GlassSettingsSection` 实际调用平面 InsetGroupedList。
- TTML 已支持 sidecar/cache/embedded/plugin 文本与 XML 嗅探。TtmlParser 是 Pull/SAX，不是正则 XML，也没有 JS 返回对象误传。parseRawLyrics/插件 TTML 分支不要求转 LRC。`AmllLyricOptimizer` 会修整空格、校准重叠行与和声边界。TtmlParser 合成行 id、用 agent 顺序/字符串猜声部、单个 role 状态不足以表达嵌套注释。模型缺文档 metadata、timing、带语言的多译文、ruby、romanWord、obscene。
- `AppleMusicLyricsView` 有自定义 SubcomposeLayout、帧时钟、词级绘制、对唱对齐、间奏、景深和拖动回位。和声已有时间数据但只画括号 Text。逐行/逐字不能仅靠 syllables.size 判断。NowPlayingScreen 绑定 positionProvider、isPlaying、seekSerial 和 onSeekToMs；封面由 Coil/Media3 读取，浏览器 CORS 不适用；权限、网络及视频解码失败仍需测试。
- 已查 Kyant 2.0.2 发布标签、README、catalog 的 LiquidBottomTabs、drawBackdrop 和 Lens 签名；是材质库，不提供可直接 import 的成品 TabBar。AMLL npm 当前 core 0.7.2、ttml 1.0.1、lyric 1.1.0，均 AGPL-3.0-only。ttml 的 dist/amll-ttml.d.mts 明确 parseTTML 返回 AmllLyricResult。本项目走原生实现，不把这些 Web 依赖打入 APK。

## 配置与存档基线
普通 key 在 `aura_prefs`；字段名用于与源码逐项对照。含兼容位、派生项、运行时控制，不把它们冒充新开关。

|编号|当前分组|设置名称（代码标识）|Key / 持久化|控件类型|默认值|引用文件|
|---:|---|---|---|---|---|---|
|1|引导|onboardingCompleted|onboarding_completed|开关|false|AuraNavGraph|
|2|语言|appLanguage|app_language|选择/编辑|AppLanguage.ZH_CN|SettingsScreen|
|3|外观|appearanceMode|appearance_mode|选择/编辑|AppearanceMode.OBSIDIAN_DARK|Theme / SettingsScreen|
|4|曲库|musicFolderUris|folder_uris_json|选择/编辑|emptyList()|AuraMusicViewModel|
|5|曲库|artistDelimiters|artist_delimiters_json|选择/编辑|SmartArtistSplitter.defaultDelimiters|AuraMusicViewModel|
|6|曲库|artistWhitelist|artist_whitelist_json|选择/编辑|SmartArtistSplitter.defaultWhitelist.toList()|AuraMusicViewModel|
|7|词源|lyricoSaveStrategy|lyrico_save_strategy|选择/编辑|LyricoSaveStrategy.WRITE_TO_AUDIO_TAG|PluginManagerScreen / AutoMetadataEnricher|
|8|词源|lyricoPreferredFormat|lyrico_preferred_format|选择/编辑|PreferredLyricFormat.TTML|PluginManagerScreen / AutoMetadataEnricher|
|9|词源|lyricoAutoFetchCover|lyrico_auto_cover|开关|true|PluginManagerScreen / AutoMetadataEnricher|
|10|词源|lyricoMinMatchScore|lyrico_min_score|滑块|45|PluginManagerScreen / AutoMetadataEnricher|
|11|词源|lyricoUiStyle|lyrico_ui_style|选择/编辑|LyricoUiStyle.MIUIX|PluginManagerScreen / AutoMetadataEnricher|
|12|播放|transitionMode|transition_mode|选择/编辑|TransitionMode.AUTO_MIX|AutoMixModelScreen / DualDeckPlayerManager|
|13|播放|mixEnabled|mix_on|开关|true|AutoMixModelScreen / DualDeckPlayerManager|
|14|播放|mixStretch|mix_stretch|滑块|4|AutoMixModelScreen / DualDeckPlayerManager|
|15|播放|mixMin|mix_min|滑块|3|AutoMixModelScreen / DualDeckPlayerManager|
|16|播放|mixMax|mix_max|滑块|12|AutoMixModelScreen / DualDeckPlayerManager|
|17|播放|crossfadeSeconds|crossfade_seconds|滑块|6|AutoMixModelScreen / DualDeckPlayerManager|
|18|播放|protectSameAlbumGapless|protect_same_album|开关|true|AutoMixModelScreen / DualDeckPlayerManager|
|19|播放|backgroundAnalysisStrategy|background_analysis_strategy|选择/编辑|BackgroundAnalysisStrategy.QUEUE_PRIORITY|AutoMixModelScreen / LibraryAnalysisScheduler|
|20|外观|coverStyle|halcyon_cover_style|选择/编辑|HalcyonCoverStyle.IMMERSIVE_LARGE|Theme / SettingsScreen|
|21|正在播放|artworkChoices|album_artwork_choices|选择/编辑|emptyMap()|Theme / SettingsScreen|
|22|存储|autoAnimatedArtwork|auto_animated_artwork|开关|true|Theme / SettingsScreen|
|23|外观|accentChoice|accent_choice|选择/编辑|AccentChoice.BLUE|Theme / SettingsScreen|
|24|外观|customRgb|custom_rgb|选择/编辑|0x007AFF|Theme / SettingsScreen|
|25|外观|glassLevel|glass_level|滑块|0.5f|Theme / SettingsScreen|
|26|外观|reduceTransparency|reduce_transparency|开关|false|Theme / SettingsScreen|
|27|外观|reduceMotion|reduce_motion|开关|false|Theme / SettingsScreen|
|28|外观|dynamicAlbumTheme|dynamic_album_theme|开关|false|Theme / SettingsScreen|
|29|歌词|lyricConfig|lyric_config_json|选择/编辑|LyricCustomizationConfig()|LyricCustomizationScreen|
|30|AI|aiProfiles|ai_profiles_json|选择/编辑|DefaultAiPresets.createDefaultProfiles()|AiSettingsScreen / AuraMusicViewModel|
|31|AI|activeAiProfileId|active_ai_profile_id|选择/编辑|AiPresetType.DEEPSEEK.id|AiSettingsScreen / AuraMusicViewModel|
|32|AI|translationStrategy|translation_strategy|选择/编辑|TranslationStrategy.AI_FIRST_FALLBACK_LOCAL|AiSettingsScreen / AuraMusicViewModel|
|33|AI|translationTargetLanguage|translation_target_lang|选择/编辑|AppLanguage.ZH_CN|AiSettingsScreen / AuraMusicViewModel|
|34|播放|audioEqPreset|audio_eq_preset|选择/编辑|com.aura.audio.AudioEqPreset.DEFAULT|AutoMixModelScreen / DualDeckPlayerManager|
|35|播放|playbackAudioQuality|playback_audio_quality|选择/编辑|com.aura.audio.PlaybackAudioQuality.LOSSLESS_ALAC|AutoMixModelScreen / DualDeckPlayerManager|
|36|外观|animationQualityTier|animation_quality_tier|选择/编辑|AnimationQualityTier.AUTO|SettingsScreen|
|37|AI|aiChatPrivacyConfirmed|ai_chat_privacy_confirmed|开关|false|AiSettingsScreen / AuraMusicViewModel|
|38|诊断|commentDebugLogging|comment_debug_logging|开关|false|SettingsScreen|
|39|曲库|lastMediaStoreGen|last_mediastore_gen|内部扫描游标|0L|AuraMusicViewModel|
|40|曲库|lastMediaStoreScanSec|last_mediastore_scan_sec|内部扫描游标|0L|AuraMusicViewModel|
|41|歌词定制|immersiveIdleSeconds|lyric_config_json.immersiveIdleSeconds|选择/编辑|10|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|42|歌词定制|immersiveSystemBars|lyric_config_json.immersiveSystemBars|开关|false|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|43|歌词定制|autoSearchAndApply|lyric_config_json.autoSearchAndApply|开关|true|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|44|歌词定制|sourcePriority|lyric_config_json.sourcePriority|选择/编辑|listOf( LyricSourceType.SIDECAR_TTML, LyricSourceType.SIDECAR_LRC, LyricSourceType.EMBEDDED_TAG, LyricSourceType.LYRICO_PLUGIN, )|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|45|歌词定制|extraLyricFolderUris|lyric_config_json.extraLyricFolderUris|选择/编辑|emptyList()|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|46|歌词定制|filenameTemplates|lyric_config_json.filenameTemplates|选择/编辑|listOf("{artist} - {title}", "{title} ({album})", "{title}")|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|47|歌词定制|charsetMode|lyric_config_json.charsetMode|选择/编辑|LyricCharsetMode.AUTO|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|48|歌词定制|customFontPath|lyric_config_json.customFontPath|选择/编辑|null|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|49|歌词定制|fontSizeSp|lyric_config_json.fontSizeSp|滑块|28f|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|50|歌词定制|fontWeightValue|lyric_config_json.fontWeightValue|滑块|700|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|51|歌词定制|lineSpacingDp|lyric_config_json.lineSpacingDp|滑块|24f|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|52|歌词定制|maxBlurDp|lyric_config_json.maxBlurDp|滑块|8.5f|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|53|歌词定制|syllableSpringDamping|lyric_config_json.syllableSpringDamping|滑块|0.72f|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|54|歌词定制|syllableScaleBoost|lyric_config_json.syllableScaleBoost|滑块|1.03f|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|55|歌词定制|backgroundBreathingSync|lyric_config_json.backgroundBreathingSync|开关|true|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|56|歌词定制|showTranslation|lyric_config_json.showTranslation|开关|true|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|57|歌词定制|showTransliteration|lyric_config_json.showTransliteration|开关|true|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|58|歌词定制|subLineScale|lyric_config_json.subLineScale|滑块|0.60f|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|59|歌词定制|textOrder|lyric_config_json.textOrder|选择/编辑|LyricTextOrder.ORIGINAL_TRANSLIT_TRANSLATION|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|60|歌词定制|floatingLyricsEnabled|lyric_config_json.floatingLyricsEnabled|开关|false|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|61|歌词定制|floatingLyricsLocked|lyric_config_json.floatingLyricsLocked|开关|false|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|62|歌词定制|statusBarLyricsEnabled|lyric_config_json.statusBarLyricsEnabled|开关|true|LyricCustomizationScreen / AppleMusicLyricsView / LyricRepository|
|63|AI 服务|name|ai_profiles_json[].name|资料编辑/派生|按预设|AiSettingsScreen / AuraAiEngine|
|64|AI 服务|baseUrl|ai_profiles_json[].baseUrl|资料编辑/派生|按预设|AiSettingsScreen / AuraAiEngine|
|65|AI 服务|protocol|ai_profiles_json[].protocol|资料编辑/派生|OPENAI_COMPATIBLE|AiSettingsScreen / AuraAiEngine|
|66|AI 服务|apiKey|ai_profiles_json[].apiKey|资料编辑/派生|空|AiSettingsScreen / AuraAiEngine|
|67|AI 服务|selectedModel|ai_profiles_json[].selectedModel|资料编辑/派生|按预设|AiSettingsScreen / AuraAiEngine|
|68|AI 服务|presetType|ai_profiles_json[].presetType|资料编辑/派生|CUSTOM|AiSettingsScreen / AuraAiEngine|
|69|AI 服务|id|ai_profiles_json[].id|资料编辑/派生|预设或生成|AiSettingsScreen / AuraAiEngine|
|70|AI 服务|fetchedModels|ai_profiles_json[].fetchedModels|资料编辑/派生|空列表|AiSettingsScreen / AuraAiEngine|
|71|评论|网易云 Cookie|aura_encrypted_cookies.netease_cookie|文本|空|EncryptedCookieStore|
|72|评论|QQ 评论 Cookie|aura_encrypted_cookies.qq_comment_cookie|文本|空|EncryptedCookieStore|
|73|账号|QQ 会话|aura_qq_prefs.qq_session_json|登录/退出|未登录|QqMusicManager|
|74|账号|QQ 音质|qq_session_json.preferredQuality|选择|HQ_320|QqMusicSheet|
|75|插件|启用|lyrico_plugins_registry.json[].enabled|开关|true|LyricoPluginManager|
|76|插件|优先级|同文件 priority|排序|0（安装时分配）|LyricoPluginManager|
|77|插件|插件声明的任意配置字段|同文件 configValues[key]|按 manifest 动态生成|按插件声明|PluginManagerScreen|
|78|播放|歌词微调|Room TrackEntity.lyricOffsetMs|增减/重置|0 ms|AppleMusicLyricsView|
|79|播放|锁定词源|Room lyric_locks|预览确认/恢复|无锁|AuraMusicViewModel|
|80|播放|倍速|PlayerPlaybackState.playbackSpeed|选择|1.0|DualDeckPlayerManager|
|81|播放|随机|PlayerPlaybackState.isShuffleEnabled|按钮|false|DualDeckPlayerManager|
|82|播放|循环|PlayerPlaybackState.repeatMode|按钮|ALL|DualDeckPlayerManager|
|83|播放|睡眠|AuraMusicViewModel 内存|时长/曲末|关闭|NowPlayingSheets|

无配置键的操作也须保留：扫描设备／添加或删除目录／增量或完整重扫；动态封面批量检测、手选导入与清缓存；评论缓存和调试日志清理；插件本地/URL 导入、测试、删除、重置内置；模型下载、暂停、导入、删除；队列分析、清分析缓存；AI 提供方导入编辑、模型刷新及测试；QQ 登录、刷新和导入歌单；统计、版本及 debug Gallery。历史记录 browser_recent_plays、browser_search_log 不属于偏好开关，不得清除。

## 旧项 → 新位置（源码映射，不代表设备迁移测试）

|编号|旧项|新位置／归属|
|---|---|---|
|1|onboardingCompleted|首次启动|
|2|appLanguage|语言|
|3|appearanceMode|外观与材质|
|4|musicFolderUris|曲库与存储|
|5|artistDelimiters|曲库与存储|
|6|artistWhitelist|曲库与存储|
|7|lyricoSaveStrategy|插件 / 词源|
|8|lyricoPreferredFormat|插件 / 词源|
|9|lyricoAutoFetchCover|插件 / 词源|
|10|lyricoMinMatchScore|插件 / 词源|
|11|lyricoUiStyle|插件 / 词源|
|12|transitionMode|播放与音频|
|13|mixEnabled|播放与音频|
|14|mixStretch|播放与音频|
|15|mixMin|播放与音频|
|16|mixMax|播放与音频|
|17|crossfadeSeconds|播放与音频|
|18|protectSameAlbumGapless|播放与音频|
|19|backgroundAnalysisStrategy|播放与音频|
|20|coverStyle|外观与材质|
|21|artworkChoices|正在播放 → 封面|
|22|autoAnimatedArtwork|外观 → 动态封面|
|23|accentChoice|外观与材质|
|24|customRgb|外观与材质|
|25|glassLevel|外观与材质|
|26|reduceTransparency|外观与材质|
|27|reduceMotion|外观与材质|
|28|dynamicAlbumTheme|外观与材质|
|29|lyricConfig|歌词|
|30|aiProfiles|AI 服务|
|31|activeAiProfileId|AI 服务|
|32|translationStrategy|AI 服务|
|33|translationTargetLanguage|AI 服务|
|34|audioEqPreset|播放与音频|
|35|playbackAudioQuality|播放与音频|
|36|animationQualityTier|外观与材质|
|37|aiChatPrivacyConfirmed|AI 服务|
|38|commentDebugLogging|评论来源|
|39|lastMediaStoreGen|曲库与存储|
|40|lastMediaStoreScanSec|曲库与存储|
|41|immersiveIdleSeconds|歌词 → 定制|
|42|immersiveSystemBars|歌词 → 定制|
|43|autoSearchAndApply|歌词 → 定制|
|44|sourcePriority|歌词 → 定制|
|45|extraLyricFolderUris|歌词 → 定制|
|46|filenameTemplates|歌词 → 定制|
|47|charsetMode|歌词 → 定制|
|48|customFontPath|歌词 → 定制|
|49|fontSizeSp|歌词 → 定制|
|50|fontWeightValue|歌词 → 定制|
|51|lineSpacingDp|歌词 → 定制|
|52|maxBlurDp|歌词 → 定制|
|53|syllableSpringDamping|歌词 → 定制|
|54|syllableScaleBoost|歌词 → 定制|
|55|backgroundBreathingSync|歌词 → 定制|
|56|showTranslation|歌词 → 定制|
|57|showTransliteration|歌词 → 定制|
|58|subLineScale|歌词 → 定制|
|59|textOrder|歌词 → 定制|
|60|floatingLyricsEnabled|歌词 → 定制|
|61|floatingLyricsLocked|歌词 → 定制|
|62|statusBarLyricsEnabled|歌词 → 定制|
|63|name|AI 服务 → 提供方|
|64|baseUrl|AI 服务 → 提供方|
|65|protocol|AI 服务 → 提供方|
|66|apiKey|AI 服务 → 提供方|
|67|selectedModel|AI 服务 → 提供方|
|68|presetType|AI 服务 → 提供方|
|69|id|AI 服务 → 提供方|
|70|fetchedModels|AI 服务 → 提供方|
|71|网易云 Cookie|评论来源|
|72|QQ 评论 Cookie|评论来源|
|73|QQ 会话|音源 → QQ|
|74|QQ 音质|音源 → QQ|
|75|启用|音源 → 插件|
|76|优先级|音源 → 插件|
|77|插件声明的任意配置字段|音源 → 插件|
|78|歌词微调|播放与音频|
|79|锁定词源|播放与音频|
|80|倍速|播放与音频|
|81|随机|播放与音频|
|82|循环|播放与音频|
|83|睡眠|播放与音频|
