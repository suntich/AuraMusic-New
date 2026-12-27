package com.aura.music.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.aura.audio.AudioEqPreset
import com.aura.audio.PlaybackAudioQuality
import com.aura.audio.RepeatMode
import com.aura.audio.TransitionMode
import com.aura.automix.BackgroundAnalysisStrategy
import com.aura.lyrics.model.LyricCharsetMode
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.LyricTextOrder
import com.aura.music.data.AiProtocol
import com.aura.music.data.AnimationQualityTier
import com.aura.music.data.AppLanguage
import com.aura.music.data.AppearanceMode
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.data.LibrarySortOption
import com.aura.music.data.PreferredLyricFormat
import com.aura.music.data.TranslationStrategy
import com.aura.plugin.LyricoSaveStrategy

class NavigationStrings(
  // Navigation & Common
  val nextAction: String,
  val appendAction: String,
  val accentLabels: List<String>,
  val gallery: String,
  val glassLabel: String,
  val reduceTransparency: String,
  val reduceMotion: String,
  val displayOptions: String,
  val playbackGroup: String,
  val storageGroup: String,
  val aboutGroup: String,
  val editLabel: String,
  val removeLabel: String,
  val singlesLabel: String,
  val localTab: String,
  val cloudTab: String,
  val manageSources: String,
  val noSource: String,
  val recentAdded: String,
  val recentPlayed: String,
  val resumeMusic: String,
  val myFavorites: String,
  val historyTitle: String,
  val frequentArtists: String,
  val navHome: String,
  val navLibrary: String,
  val navSearch: String,
  val navMe: String,
  val back: String,
  val close: String,
  val done: String,
  val save: String,
  val cancel: String,
  val confirm: String,
  val clearFilter: String,
  val inUse: String,
  val defaultLabel: String,
  val selectedLabel: String,
  val clearLabel: String,
  val titleFieldLabel: String,
  val artistFieldLabel: String,
)

// Keep constructor calls below the JVM and DEX argument-slot limit (255).
class AuraStrings(
  val lang: AppLanguage,
  private val navigation: NavigationStrings,
  // Home
  val homeSubtitle: String,
  val nowPlayingBadge: String,
  val pausedBadge: String,
  val animatedCachedTag: String,
  val animatedStreamTag: String,
  val oneTapPlayLocal: String,
  val scanLocalMusicTitle: String,
  val scanLocalMusicDesc: String,
  val scanLocalBtn: String,
  val chooseFolderBtn: String,
  val seedDemoBtn: String,
  val harmonicAutoMixBtn: String,
  val scanNewTracksBtn: String,
  val playLocalTracksHeading: String,
  val analyzeBpmKeyBtn: String,
  val animatedBadge: String,
  val cachedBadge: String,

  // Library
  val libraryTitle: String,
  val librarySearchHint: String,
  val catAll: String,
  val catAlbums: String,
  val catArtists: String,
  val catGenres: String,
  val catPlaylists: String,
  val catFolders: String,
  val albumDetailTitle: String,
  val playAlbumBtn: String,
  val detectAnimatedCoverBtn: String,
  val importMp4CoverBtn: String,
  val createPlaylistBtn: String,
  val aiGeneratedBadge: String,

  // Search
  val searchTitle: String,
  val searchSubtitle: String,
  val searchHint: String,
  val chipAll: String,
  val chipLossless: String,
  val chipAnimated: String,
  val chipBpm: String,
  val searchEmptyTracks: String,
  val searchNoResult: String,

  // Settings
  val settingsTitle: String,
  val settingsSubtitle: String,
  val statTracks: String,
  val statAlbums: String,
  val statAnimatedCovers: String,
  val statAutoMix: String,
  val languageSectionTitle: String,
  val aiHubTitle: String,
  val lyricCustomTitle: String,
  val lyricCustomSubtitle: String,
  val pluginMgrTitle: String,
  val autoMixTitle: String,
  val animatedArtworkSection: String,
  val autoDetectAnimatedTitle: String,
  val autoDetectAnimatedDesc: String,
  val dynamicThemeTitle: String,
  val dynamicThemeDesc: String,
  val batchDetectCoversBtn: String,
  val appearanceSection: String,
  val coverStyleLabel: String,
  val lyricoSaveSection: String,
  val musicSourceSection: String,
  val oneTapScanMediaStore: String,
  val noSafFoldersHint: String,
  val deletePackBtn: String,
  val addFolderBtn: String,
  val fullRefreshBtn: String,
  val artistRuleSection: String,
  val delimitersFieldLabel: String,
  val whitelistFieldLabel: String,
  val saveApplyRulesBtn: String,

  // Plugin Manager
  val pluginMgrHeaderSub: String,
  val importPluginBtn: String,
  val resetBuiltinPluginsBtn: String,
  val globalMatchSection: String,
  val preferredFormatTitle: String,
  val autoFetchCoverTitle: String,
  val autoFetchCoverDesc: String,
  val minConfidenceHint: String,
  val testSearchBtn: String,
  val pluginConfigTitle: String,
  val runningQuickJsLabel: String,

  // AutoMix
  val transitionRulesSection: String,
  val sameAlbumGaplessTitle: String,
  val sameAlbumGaplessDesc: String,
  val bgStrategySection: String,
  val libraryAnalysisSection: String,
  val analyzingBtn: String,
  val analyzeNowBtn: String,
  val verifyingSha: String,
  val pauseDownloadBtn: String,

  // Lyric Customization
  val lyricSourcePriority: String,
  val lyricSourcePriorityHint: String,
  val sidecarMatchingTitle: String,
  val charsetEncoding: String,
  val typographyPhysicsTitle: String,
  val importFontBtn: String,
  val replaceFontBtn: String,
  val bgBreathingLabel: String,
  val translationRomanTitle: String,
  val showTranslationLabel: String,
  val showTranslitLabel: String,
  val systemExtTitle: String,
  val floatingLyricsLabel: String,
  val lockFloatingLabel: String,
  val statusBarLyricsLabel: String,
  val filenameTemplatesLabel: String,

  // Now Playing & Sheets & Lyrics
  val moreOptionsTitle: String,
  val selectTrackTitle: String,
  val playingNextHeader: String,
  val shuffleLabel: String,
  val repeatLabel: String,
  val favoriteLabel: String,
  val favoritedLabel: String,
  val transitionModeMenu: String,
  val lyricsTabLabel: String,
  val translateLyricsAction: String,
  val audioPathTabLabel: String,
  val queueTabLabel: String,
  val losslessBadge: String,
  val manualLyricSearchMenu: String,
  val lyricOffsetMenu: String,
  val lyricCustomizationMenu: String,
  val aiTranslateMenu: String,
  val refreshAnimatedCoverMenu: String,
  val importAnimatedMp4Menu: String,
  val coverStyleMenu: String,
  val signalPathSpeedMenu: String,
  val sleepTimerMenu: String,
  val openAlbumMenu: String,
  val tempApplyBtn: String,
  val sleepEndOfTrackLabel: String,
  val sleepOffLabel: String,
  val lyricCardTitle: String,
  val noLyricsTitle: String,
  val manualTempSearchBtn: String,
  val autoMatchLyricsBtn: String,
  val backToCurrentLyricBtn: String,
  val shareLyricCardBtn: String,
  val offsetFineTuneBtn: String,
  val offsetResetBtn: String,
  val cancelSelectionDesc: String,
  val lyricMenuCopy: String,
  val lyricMenuCalibrate: String,
  val lyricMenuSelect: String,
  val lyricScrollUpAction: String,
  val lyricScrollDownAction: String,
  val signalPathTitle: String,
  val signalPathLosslessSub: String,
  val signalPathNormalSub: String,
  val signalStageSource: String,
  val signalStageDecoder: String,
  val signalStageReplayGain: String,
  val signalStageDsp: String,
  val signalStageOutput: String,
  val playbackSpeedTitle: String,

  // AI Settings & Playlist Creator
  val aiPresetsSectionTitle: String,
  val addCustomProviderBtn: String,
  val aiBaseUrlLabel: String,
  val aiApiKeyLabel: String,
  val aiSelectedModelLabel: String,
  val aiFetchModelsBtn: String,
  val aiFetchingModelsBtn: String,
  val aiFetchedModelsHint: String,
  val aiSaveProviderBtn: String,
  val aiDeleteCustomBtn: String,
  val aiCustomDialogTitle: String,
  val aiProviderNameLabel: String,
  val aiProtocolLabel: String,
  val translationSectionTitle: String,
  val translationTargetLangLabel: String,
  val offlinePackSectionTitle: String,
  val offlinePackSectionDesc: String,
  val offlinePackDownloaded: String,
  val offlinePackNotDownloaded: String,
  val offlinePackDownloadBtn: String,
  val offlinePackDownloadingBtn: String,
  val offlinePackRefreshBtn: String,
  val playlistCreatorTitle: String,
  val playlistTabAi: String,
  val playlistTabManual: String,
  val playlistAiReadyBadge: String,
  val playlistAiFallbackHint: String,
  val playlistPromptLabel: String,
  val playlistPromptPlaceholder: String,
  val playlistCountLabel: String,
  val playlistGenerateBtn: String,
  val playlistGeneratingBtn: String,
  val playlistNameLabel: String,
  val playlistSelectTracksHint: String,
  val playlistCreateManualBtn: String,
  val playlistSuggestedPrompts: List<String>,

  // QQ Music Halcyon Source Plugin
  val qqSectionTitle: String,
  val qqPluginTitle: String,
  val qqConnectedSub: String,
  val qqDisconnectedSub: String,
  val qqManageBtn: String,
  val qqQrLoginBtn: String,
  val qqRefreshQrBtn: String,
  val qqQrScanHint: String,
  val qqQrWaiting: String,
  val qqQrScannedConfirm: String,
  val qqQrExpired: String,
  val qqQrSuccess: String,
  val qqManualCookieTitle: String,
  val qqManualCookieHint: String,
  val qqImportCookieBtn: String,
  val qqWebLoginBtn: String,
  val qqWebLoginTitle: String,
  val qqWebLoginConfirmBtn: String,
  val qqWebLoginHint: String,
  val qqLogoutBtn: String,
  val qqQualityTitle: String,
  val qqMyPlaylistsBtn: String,
  val qqImportPlaylistBtn: String,
  val qqSearchOnlineTab: String,
  val qqSearchOnlineBtn: String,
  val qqStreamTag: String,

  // Onboarding
  val onboardingSkip: String,
  val onboardingWelcome: String,
  val onboardingStep1Sub: String,
  val onboardingLangLabel: String,
  val onboardingNext: String,
  val onboardingFinish: String,
) {
  val autoLyrics get() = when(lang) { AppLanguage.EN -> "Automatically find and apply lyrics"; AppLanguage.JA -> "歌詞を自動検索して適用"; else -> "自动搜索并应用歌词" }
  val lyricLoading get() = when(lang) { AppLanguage.EN -> "Loading lyrics…"; AppLanguage.JA -> "歌詞を読み込み中…"; else -> "正在加载歌词…" }
  val lyricSaveError get() = when(lang) { AppLanguage.EN -> "Could not save lyric selection"; AppLanguage.JA -> "歌詞の選択を保存できませんでした"; else -> "歌词选择保存失败" }
  val mixOn get() = when(lang) { AppLanguage.EN -> "Enable transitions"; AppLanguage.JA -> "曲間ミックスを有効にする"; else -> "曲间混音总开关" }
  val mixStretchLabel get() = when(lang) { AppLanguage.EN -> "Maximum stretch"; AppLanguage.JA -> "最大伸縮率"; else -> "最大变速幅度" }
  val mixRails get() = when(lang) { AppLanguage.EN -> "Smart overlap range"; AppLanguage.JA -> "ミックス時間範囲"; else -> "智能重叠时长范围" }
  val mixClear get() = when(lang) { AppLanguage.EN -> "Clear beat analysis cache"; AppLanguage.JA -> "解析キャッシュを消去"; else -> "清除节拍分析缓存" }
  fun mixReason(reason:String) = when (reason) {
    "Uncertain grid or stretch limit" -> when(lang) { AppLanguage.EN -> reason; AppLanguage.JA -> "拍の信頼度または伸縮率の制限"; else -> "节拍证据不足或超过变速上限" }
    "Insufficient beat evidence" -> when(lang) { AppLanguage.EN -> reason; AppLanguage.JA -> "拍の根拠不足"; else -> "缺少可用节拍" }
    "Power budget" -> when(lang) { AppLanguage.EN -> reason; AppLanguage.JA -> "省電力"; else -> "低电量或省电模式" }
    "Render unavailable" -> when(lang) { AppLanguage.EN -> reason; AppLanguage.JA -> "事前レンダリングなし"; else -> "未能预渲染" }
    else -> reason
  }
  val nextMix get() = when(lang) { AppLanguage.EN -> "Next transition"; AppLanguage.JA -> "次の曲間ミックス"; else -> "下一次混音计划" }
  val openLyricFile get() = when(lang) { AppLanguage.EN -> "Open TTML or LRC file"; AppLanguage.JA -> "TTML・LRC ファイルを開く"; else -> "打开 TTML 或 LRC 文件" }
  val lyricOptics get() = when(lang) {
    AppLanguage.EN -> listOf("Word fade width","Focus position","Spring scroll","Hide passed lines","Interlude dots","Background FPS","Render scale","Flow speed","Static background")
    AppLanguage.JA -> listOf("文字の光幅","注目行の位置","ばねスクロール","過去の行を隠す","間奏ドット","背景FPS","描画倍率","流速","静止背景")
    else -> listOf("逐字扫光宽度","焦点位置","弹簧滚动","隐藏已唱行","间奏圆点","背景帧率上限","渲染比例","流体速度","静态背景")
  }
  val idleLyrics get() = when(lang) { AppLanguage.EN -> "Hide lyric controls after inactivity"; AppLanguage.JA -> "操作がないとき歌詞の操作部を隠す"; else -> "歌词页闲置后隐藏控件" }
  val idleBars get() = when(lang) { AppLanguage.EN -> "Also hide system bars"; AppLanguage.JA -> "システムバーも隠す"; else -> "同时隐藏系统栏" }
  val staticArt get() = when(lang) { AppLanguage.EN -> "Static artwork"; AppLanguage.JA -> "静止画"; else -> "仅静态封面" }
  val autoArt get() = when(lang) { AppLanguage.EN -> "Automatic artwork"; AppLanguage.JA -> "自動選択"; else -> "自动选择封面" }
  val noArt get() = when(lang) { AppLanguage.EN -> "No animated matches"; AppLanguage.JA -> "候補がありません"; else -> "没有匹配的动态封面" }
  val previewLyrics get() = when(lang) { AppLanguage.EN -> "Preview lyrics"; AppLanguage.JA -> "歌詞をプレビュー"; else -> "预览歌词" }
  val restoreLyrics get() = when(lang) { AppLanguage.EN -> "Restore automatic lyrics"; AppLanguage.JA -> "自動選択に戻す"; else -> "恢复自动选词" }
  val nextAction: String get() = navigation.nextAction
  val appendAction: String get() = navigation.appendAction
  val accentLabels: List<String> get() = navigation.accentLabels
  val gallery: String get() = navigation.gallery
  val glassLabel: String get() = navigation.glassLabel
  val reduceTransparency: String get() = navigation.reduceTransparency
  val reduceMotion: String get() = navigation.reduceMotion
  val displayOptions: String get() = navigation.displayOptions
  val playbackGroup: String get() = navigation.playbackGroup
  val storageGroup: String get() = navigation.storageGroup
  val aboutGroup: String get() = navigation.aboutGroup
  val editLabel: String get() = navigation.editLabel
  val removeLabel: String get() = navigation.removeLabel
  val singlesLabel: String get() = navigation.singlesLabel
  val localTab: String get() = navigation.localTab
  val cloudTab: String get() = navigation.cloudTab
  val manageSources: String get() = navigation.manageSources
  val noSource: String get() = navigation.noSource
  val recentAdded: String get() = navigation.recentAdded
  val recentPlayed: String get() = navigation.recentPlayed
  val resumeMusic: String get() = navigation.resumeMusic
  val myFavorites: String get() = navigation.myFavorites
  val historyTitle: String get() = navigation.historyTitle
  val frequentArtists: String get() = navigation.frequentArtists
  val navHome: String get() = navigation.navHome
  val navLibrary: String get() = navigation.navLibrary
  val navSearch: String get() = navigation.navSearch
  val navMe: String get() = navigation.navMe
  val back: String get() = navigation.back
  val close: String get() = navigation.close
  val done: String get() = navigation.done
  val save: String get() = navigation.save
  val cancel: String get() = navigation.cancel
  val confirm: String get() = navigation.confirm
  val clearFilter: String get() = navigation.clearFilter
  val inUse: String get() = navigation.inUse
  val defaultLabel: String get() = navigation.defaultLabel
  val selectedLabel: String get() = navigation.selectedLabel
  val clearLabel: String get() = navigation.clearLabel
  val titleFieldLabel: String get() = navigation.titleFieldLabel
  val artistFieldLabel: String get() = navigation.artistFieldLabel

  val aiSettingsTitle: String get() = aiHubTitle

  val currentLyricSourceMenu: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "当前词源"
        AppLanguage.EN -> "Lyric Source"
        AppLanguage.JA -> "現在の歌詞ソース"
      }

  val eqSectionTitle: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "音效预设 (EQ)"
        AppLanguage.EN -> "EQ Presets"
        AppLanguage.JA -> "イコライザー (EQ)"
      }

  val audioQualitySectionTitle: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "音质与空间音频"
        AppLanguage.EN -> "Audio Quality & Spatial"
        AppLanguage.JA -> "音質・空間オーディオ"
      }

  val playbackSpeedLabel: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "倍速"
        AppLanguage.EN -> "Speed"
        AppLanguage.JA -> "再生速度"
      }

  val showTranslationSwitch: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "显示翻译歌词"
        AppLanguage.EN -> "Show Translation"
        AppLanguage.JA -> "翻訳を表示"
      }

  val showTranslitSwitch: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "显示音译 / 罗马音"
        AppLanguage.EN -> "Show Romanization"
        AppLanguage.JA -> "ルビ・ローマ字を表示"
      }

  val addToPlaylistMenu: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "添加到歌单"
        AppLanguage.EN -> "Add to Playlist"
        AppLanguage.JA -> "プレイリストに追加"
      }

  val shareSongMenu: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "分享歌曲"
        AppLanguage.EN -> "Share Song"
        AppLanguage.JA -> "曲を共有"
      }

  val choosePlaylistTitle: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "选择要加入的歌单"
        AppLanguage.EN -> "Select Playlist"
        AppLanguage.JA -> "プレイリストを選択"
      }

  val noPlaylistsHint: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "暂无歌单，请先在资料库创建"
        AppLanguage.EN -> "No playlists yet — create one in Library"
        AppLanguage.JA -> "プレイリストがありません。ライブラリで作成してください"
      }

  val lyricsSectionLabel: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "歌词与翻译"
        AppLanguage.EN -> "Lyrics & Translation"
        AppLanguage.JA -> "歌詞・翻訳設定"
      }

  val audioSectionLabel: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "音质、音效与播放"
        AppLanguage.EN -> "Audio, EQ & Speed"
        AppLanguage.JA -> "音質・EQ・再生設定"
      }

  val trackActionsLabel: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "歌曲与封面操作"
        AppLanguage.EN -> "Track & Cover Actions"
        AppLanguage.JA -> "曲とアートワーク"
      }

  val airPlayOutputTitle: String
    get() =
      when (lang) {
        AppLanguage.ZH_CN -> "音频输出与 DSP 路由"
        AppLanguage.EN -> "Audio Output & DSP Path"
        AppLanguage.JA -> "オーディオ出力・DSP経路"
      }

  fun aiHubSubtitle(name: String, model: String): String =
    when (lang) {
      AppLanguage.ZH_CN -> "当前：$name${if (model.isNotBlank()) " · $model" else ""} · 支持四家预设 + 自定义与离线包"
      AppLanguage.EN -> "Active: $name${if (model.isNotBlank()) " · $model" else ""} · Presets, Custom & Offline Packs"
      AppLanguage.JA -> "現在: $name${if (model.isNotBlank()) " · $model" else ""} · プリセット・カスタム・オフライン対応"
    }

  fun pluginMgrSubtitle(count: Int, minScore: Int, fmt: String): String =
    when (lang) {
      AppLanguage.ZH_CN -> "已启用 $count 个插件 · 首选 $fmt · 阈值 $minScore%"
      AppLanguage.EN -> "$count plugins active · Prefer $fmt · Min score $minScore%"
      AppLanguage.JA -> "${count}個有効 · 優先 $fmt · しきい値 $minScore%"
    }

  fun autoMixSubtitle(stratName: String, count: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "策略：$stratName · 已分析 $count 首节拍与调性"
      AppLanguage.EN -> "Strategy: $stratName · $count tracks analyzed"
      AppLanguage.JA -> "戦略: $stratName · ${count}曲解析済み"
    }

  fun clearCacheBtn(mb: Float): String =
    when (lang) {
      AppLanguage.ZH_CN -> "清理动态封面 (${"%.1f".format(mb)} MB)"
      AppLanguage.EN -> "Clear Motion Cache (${"%.1f".format(mb)} MB)"
      AppLanguage.JA -> "キャッシュ削除 (${"%.1f".format(mb)} MB)"
    }

  fun minConfidenceLabel(score: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "最低匹配置信度阈值：$score%"
      AppLanguage.EN -> "Minimum Match Confidence: $score%"
      AppLanguage.JA -> "最小一致スコアしきい値: $score%"
    }

  fun crossfadeDurationLabel(sec: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "固定交叉淡入淡出时长：${sec} 秒"
      AppLanguage.EN -> "Crossfade Duration: ${sec}s"
      AppLanguage.JA -> "クロスフェード時間: ${sec}秒"
    }

  fun modelReadyBtn(kb: Long): String =
    when (lang) {
      AppLanguage.ZH_CN -> "模型就绪 (${kb} KB)"
      AppLanguage.EN -> "Model Ready (${kb} KB)"
      AppLanguage.JA -> "準備完了 (${kb} KB)"
    }

  fun downloadModelBtn(mb: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "下载 ONNX 模型 (~${mb} MB)"
      AppLanguage.EN -> "Download ONNX (~${mb} MB)"
      AppLanguage.JA -> "ONNX ダウンロード (~${mb} MB)"
    }

  fun addExtraLyricFolder(count: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "添加外挂歌词目录 ($count)"
      AppLanguage.EN -> "Add Sidecar Lyric Folder ($count)"
      AppLanguage.JA -> "外部歌詞フォルダ追加 ($count)"
    }

  fun fontSizeLabel(sp: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "正文字号：${sp} sp"
      AppLanguage.EN -> "Lyric Font Size: ${sp} sp"
      AppLanguage.JA -> "歌詞文字サイズ: ${sp} sp"
    }

  fun fontWeightLabel(w: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "字体字重：$w"
      AppLanguage.EN -> "Font Weight: $w"
      AppLanguage.JA -> "フォントウェイト: $w"
    }

  fun lineSpacingLabel(dp: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "歌词行间距：${dp} dp"
      AppLanguage.EN -> "Line Spacing: ${dp} dp"
      AppLanguage.JA -> "行間スペース: ${dp} dp"
    }

  fun inactiveBlurLabel(dp: Float): String =
    when (lang) {
      AppLanguage.ZH_CN -> "景深模糊强度：${"%.1f".format(dp)} dp"
      AppLanguage.EN -> "Inactive Depth Blur: ${"%.1f".format(dp)} dp"
      AppLanguage.JA -> "被写界深度ぼかし: ${"%.1f".format(dp)} dp"
    }

  fun springDampingLabel(d: Float): String =
    when (lang) {
      AppLanguage.ZH_CN -> "弹簧阻尼系数：${"%.2f".format(d)}"
      AppLanguage.EN -> "Spring Damping: ${"%.2f".format(d)}"
      AppLanguage.JA -> "スプリング減衰: ${"%.2f".format(d)}"
    }

  fun activeScaleLabel(s: Float): String =
    when (lang) {
      AppLanguage.ZH_CN -> "激活行放大倍数：${"%.2f".format(s)}x"
      AppLanguage.EN -> "Active Line Scale: ${"%.2f".format(s)}x"
      AppLanguage.JA -> "アクティブ行拡大: ${"%.2f".format(s)}x"
    }

  fun subLineScaleLabel(pct: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "副行字号比例：$pct%"
      AppLanguage.EN -> "Sub-line Scale: $pct%"
      AppLanguage.JA -> "サブ行サイズ比率: $pct%"
    }

  fun playlistTracksCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "$n 首曲目"
      AppLanguage.EN -> "$n tracks"
      AppLanguage.JA -> "${n}曲"
    }

  fun albumPackagesCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "专辑库包 ($n)"
      AppLanguage.EN -> "Albums ($n)"
      AppLanguage.JA -> "アルバム ($n)"
    }

  fun animatedCoversCachedCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "已缓存动态封面 $n 张"
      AppLanguage.EN -> "$n animated cached"
      AppLanguage.JA -> "動的カバー${n}枚キャッシュ済"
    }

  fun libraryStats(tracks: Int, albums: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "共 $tracks 首曲目 · $albums 张专辑"
      AppLanguage.EN -> "$tracks tracks · $albums albums"
      AppLanguage.JA -> "全${tracks}曲 · ${albums}アルバム"
    }

  fun selectedLinesCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "已选 $n 行"
      AppLanguage.EN -> "$n lines selected"
      AppLanguage.JA -> "${n}行選択中"
    }

  fun sleepRemainingLabel(sec: Long): String {
    val time = "${sec / 60}:${"%02d".format(sec % 60)}"
    return when (lang) {
      AppLanguage.ZH_CN -> "剩余 $time 后自动暂停"
      AppLanguage.EN -> "Pausing in $time"
      AppLanguage.JA -> "あと $time で一時停止"
    }
  }

  fun autoMixAnalyzedCountLabel(count: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "已分析 $count 首曲目的 BPM 与 Camelot 调性"
      AppLanguage.EN -> "$count tracks analyzed for BPM & Camelot Key"
      AppLanguage.JA -> "${count}曲のBPM・Camelotキー解析済み"
    }

  fun downloadProgressText(pct: Int, kb: Long): String =
    when (lang) {
      AppLanguage.ZH_CN -> "下载中 $pct% ($kb KB)"
      AppLanguage.EN -> "Downloading $pct% ($kb KB)"
      AppLanguage.JA -> "ダウンロード中 $pct% ($kb KB)"
    }

  // Task 1: Library source separation & sorting
  fun segmentLocalCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "本地 ($n)"
      AppLanguage.EN -> "Local ($n)"
      AppLanguage.JA -> "ローカル ($n)"
    }

  fun segmentOnlineCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "在线 ($n)"
      AppLanguage.EN -> "Online ($n)"
      AppLanguage.JA -> "オンライン ($n)"
    }

  fun segmentAllCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "全部 ($n)"
      AppLanguage.EN -> "All ($n)"
      AppLanguage.JA -> "すべて ($n)"
    }

  val sourceBadgeLocal: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "本地"
      AppLanguage.EN -> "Local"
      AppLanguage.JA -> "ローカル"
    }

  val sourceBadgeOnline: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "在线"
      AppLanguage.EN -> "Online"
      AppLanguage.JA -> "オンライン"
    }

  val sourceBadgeDual: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "本地+在线"
      AppLanguage.EN -> "Local + Online"
      AppLanguage.JA -> "両方"
    }

  val emptyOnlineTabHint: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "暂无在线曲目，前往 QQ 音乐数据源同步歌单或搜索在线歌曲"
      AppLanguage.EN -> "No online tracks yet. Connect QQ Music or import an online playlist."
      AppLanguage.JA -> "オンライン曲がありません。QQ音楽に接続して曲を取り込んでください。"
    }

  val emptyLocalTabHint: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "暂无本地曲目，请扫描设备音乐库或添加 SAF 文件夹"
      AppLanguage.EN -> "No local tracks yet. Scan MediaStore or add an SAF folder."
      AppLanguage.JA -> "ローカル曲がありません。端末をスキャンまたはフォルダを追加してください。"
    }

  val sortLabel: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "排序"
      AppLanguage.EN -> "Sort"
      AppLanguage.JA -> "並び替え"
    }

  // Task 2: Animation Quality
  val animQualitySectionTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "动画与渲染质量"
      AppLanguage.EN -> "Animation & Render Quality"
      AppLanguage.JA -> "アニメーション品質"
    }

  val animQualityDesc: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "调整歌词景深模糊与流光背景分辨率，降低功耗与发热"
      AppLanguage.EN -> "Balance depth blur & AGSL background resolution for smoothness or battery"
      AppLanguage.JA -> "歌詞のぼかしと背景解像度を調整して滑らかさと消費電力を最適化します"
    }

  // Task 3: Comments & Streaming AI Chat
  val commentsMenuTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "评论区"
      AppLanguage.EN -> "Comments & AI Chat"
      AppLanguage.JA -> "コメント・AIチャット"
    }

  val commentsTabTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "评论"
      AppLanguage.EN -> "Comments"
      AppLanguage.JA -> "コメント"
    }

  val aiChatTabTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "AI 聊天"
      AppLanguage.EN -> "AI Chat"
      AppLanguage.JA -> "AI チャット"
    }

  val commentSourceNetease: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "网易云"
      AppLanguage.EN -> "NetEase"
      AppLanguage.JA -> "NetEase"
    }

  val commentSourceQq: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "QQ 音乐"
      AppLanguage.EN -> "QQ Music"
      AppLanguage.JA -> "QQ音楽"
    }

  val commentSortHot: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "热门"
      AppLanguage.EN -> "Hot"
      AppLanguage.JA -> "人気"
    }

  val commentSortLatest: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "最新"
      AppLanguage.EN -> "Latest"
      AppLanguage.JA -> "最新"
    }

  val matchUncertainBadge: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "匹配不确定"
      AppLanguage.EN -> "Uncertain Match"
      AppLanguage.JA -> "一致不確実"
    }

  val manualMatchBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "手动匹配"
      AppLanguage.EN -> "Manual Match"
      AppLanguage.JA -> "手動一致"
    }

  val manualMatchDialogTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "选择匹配的线上曲目"
      AppLanguage.EN -> "Pick Matching Online Track"
      AppLanguage.JA -> "一致する曲を選択"
    }

  val manualMatchSearchHint: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "输入歌名或歌手关键词搜索..."
      AppLanguage.EN -> "Search song title or artist..."
      AppLanguage.JA -> "曲名・アーティストを検索..."
    }

  val commentExpandBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "展开"
      AppLanguage.EN -> "More"
      AppLanguage.JA -> "続きを読む"
    }

  val commentCollapseBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "收起"
      AppLanguage.EN -> "Less"
      AppLanguage.JA -> "閉じる"
    }

  fun commentRepliesCount(n: Int): String =
    when (lang) {
      AppLanguage.ZH_CN -> "查看 $n 条回复"
      AppLanguage.EN -> "View $n replies"
      AppLanguage.JA -> "${n}件の返信を見る"
    }

  val commentHideReplies: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "收起回复"
      AppLanguage.EN -> "Hide replies"
      AppLanguage.JA -> "返信を隠す"
    }

  val commentEmptyHint: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "暂无评论，可切换另一音源或点击下方手动匹配曲目"
      AppLanguage.EN -> "No comments found. Switch provider or pick a match manually."
      AppLanguage.JA -> "コメントがありません。ソース切替または手動一致をお試しください。"
    }

  val commentLoadMore: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "正在加载更多评论..."
      AppLanguage.EN -> "Loading more comments..."
      AppLanguage.JA -> "さらに読み込み中..."
    }

  val commentRetry: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "重试"
      AppLanguage.EN -> "Retry"
      AppLanguage.JA -> "再試行"
    }

  val commentOfflineBanner: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "离线内容 · 显示本地缓存的评论"
      AppLanguage.EN -> "Offline content · Showing cached comments"
      AppLanguage.JA -> "オフライン · キャッシュ済みコメントを表示中"
    }

  val commentAttributionNetease: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "评论数据来自 网易云音乐"
      AppLanguage.EN -> "Comments from NetEase Cloud Music"
      AppLanguage.JA -> "コメント提供: NetEase Cloud Music"
    }

  val commentAttributionQq: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "评论数据来自 QQ 音乐"
      AppLanguage.EN -> "Comments from QQ Music"
      AppLanguage.JA -> "コメント提供: QQ Music"
    }

  fun formatLikeCount(count: Int): String {
    if (count < 0) return "0"
    return when {
      lang == AppLanguage.EN ->
        when {
          count >= 10_000 -> "${"%.1f".format(count / 1000.0)}k"
          count >= 1_000 -> "${"%.1f".format(count / 1000.0)}k"
          else -> count.toString()
        }
      else ->
        when {
          count >= 10_000 -> "${"%.1f".format(count / 10_000.0)}万"
          else -> count.toString()
        }
    }
  }

  fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when (lang) {
      AppLanguage.ZH_CN -> when {
        mins < 1L -> "刚刚"
        mins < 60L -> "${mins}分钟前"
        hours < 24L -> "${hours}小时前"
        days < 30L -> "${days}天前"
        else -> "${days / 30}个月前"
      }
      AppLanguage.EN -> when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m ago"
        hours < 24L -> "${hours}h ago"
        days < 30L -> "${days}d ago"
        else -> "${days / 30}mo ago"
      }
      AppLanguage.JA -> when {
        mins < 1L -> "たった今"
        mins < 60L -> "${mins}分前"
        hours < 24L -> "${hours}時間前"
        days < 30L -> "${days}日前"
        else -> "${days / 30}ヶ月前"
      }
    }
  }

  val commentSourcesSectionTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "评论源与隐私 Cookie"
      AppLanguage.EN -> "Comment Sources & Cookies"
      AppLanguage.JA -> "コメントソースとCookie設定"
    }

  val commentSourcesSectionDesc: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "可选填入网易云 / QQ 音乐 Cookie（Android Keystore 加密存储，绝不记录到日志）"
      AppLanguage.EN -> "Optional NetEase / QQ cookies encrypted with Android Keystore (never logged)"
      AppLanguage.JA -> "任意のNetEase/QQ Cookie（Keystore暗号化保存・ログ出力なし）"
    }

  val neteaseCookieLabel: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "网易云音乐 Cookie (可选)"
      AppLanguage.EN -> "NetEase Cookie (Optional)"
      AppLanguage.JA -> "NetEase Cookie（任意）"
    }

  val qqCommentCookieLabel: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "QQ 音乐评论 Cookie (可选)"
      AppLanguage.EN -> "QQ Music Comment Cookie (Optional)"
      AppLanguage.JA -> "QQ音楽コメントCookie（任意）"
    }

  val saveCookiesBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "加密保存 Cookie"
      AppLanguage.EN -> "Save Encrypted Cookies"
      AppLanguage.JA -> "暗号化して保存"
    }

  val clearCommentCacheBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "清除评论缓存"
      AppLanguage.EN -> "Clear Comment Cache"
      AppLanguage.JA -> "コメントキャッシュを削除"
    }

  val commentDebugViewerBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "测试与调试 · 脱敏请求日志"
      AppLanguage.EN -> "Testing & Debug · Redacted Logs"
      AppLanguage.JA -> "テスト・デバッグログ"
    }

  val commentDebugToggleLabel: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "记录评论请求状态与耗时 (Cookie 已脱敏)"
      AppLanguage.EN -> "Capture redacted comment request diagnostics"
      AppLanguage.JA -> "コメント通信診断ログを記録（Cookie伏字）"
    }

  val noDebugLogsHint: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "暂无调试日志记录"
      AppLanguage.EN -> "No diagnostic logs captured yet"
      AppLanguage.JA -> "診断ログはまだありません"
    }

  val aiChatPlaceholder: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "围绕这首歌向 AI 提问..."
      AppLanguage.EN -> "Ask AI anything about this song..."
      AppLanguage.JA -> "この曲についてAIに質問..."
    }

  val aiChatSend: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "发送"
      AppLanguage.EN -> "Send"
      AppLanguage.JA -> "送信"
    }

  val aiChatStop: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "停止生成"
      AppLanguage.EN -> "Stop"
      AppLanguage.JA -> "停止"
    }

  val aiChatRegenerate: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "重新生成"
      AppLanguage.EN -> "Regenerate"
      AppLanguage.JA -> "再生成"
    }

  val aiChatCopy: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "复制"
      AppLanguage.EN -> "Copy"
      AppLanguage.JA -> "コピー"
    }

  val aiChatClearSong: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "清空本首对话"
      AppLanguage.EN -> "Clear Song Chat"
      AppLanguage.JA -> "この曲の履歴を削除"
    }

  val aiChatEmptyHint: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "已自动注入曲目信息、歌词与热门评论上下文，点击下方快捷问题或自由提问"
      AppLanguage.EN -> "Track metadata, lyrics, and top comments are ready as context. Tap a quick prompt or ask anything."
      AppLanguage.JA -> "曲情報・歌詞・人気コメントをコンテキストとして準備済みです。下の候補から選択するか自由にご質問ください。"
    }

  val aiChatPrivacyTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "隐私提示"
      AppLanguage.EN -> "Privacy Notice"
      AppLanguage.JA -> "プライバシー確認"
    }

  val aiChatPrivacyBody: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "发送对话时，AuraMusic 会将当前歌曲的标题、艺人、部分歌词及热门评论片段发送至你所选定的 AI 服务商。继续即表示你同意发起外部请求。"
      AppLanguage.EN -> "To answer your question, AuraMusic sends the current song metadata, lyric excerpt, and top comments to your selected AI provider. Continue?"
      AppLanguage.JA -> "回答を生成するため、曲名・アーティスト・歌詞・人気コメントの一部を選択したAIプロバイダへ送信します。続行しますか？"
    }

  val aiChatPrivacyAgree: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "同意并发送"
      AppLanguage.EN -> "Agree & Send"
      AppLanguage.JA -> "同意して送信"
    }

  val aiChatQuickPrompts: List<String>
    get() = when (lang) {
      AppLanguage.ZH_CN -> listOf("这首歌讲了什么", "歌词赏析", "创作背景", "总结热门评论", "推荐类似的歌")
      AppLanguage.EN -> listOf("What is this song about?", "Lyric appreciation", "Song background", "Summarize hot comments", "Recommend similar songs")
      AppLanguage.JA -> listOf("この曲のテーマは？", "歌詞の鑑賞ポイント", "制作背景", "人気コメント要約", "似た雰囲気の曲")
    }

  val aiChatUnconfiguredTitle: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "尚未配置 AI API Key"
      AppLanguage.EN -> "AI API Key Not Configured"
      AppLanguage.JA -> "AI APIキー未設定"
    }

  val aiChatUnconfiguredDesc: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "请先在「AI 设置」填入 OpenAI / Claude / Gemini / DeepSeek 或兼容接口密钥后再使用单曲流式聊天。"
      AppLanguage.EN -> "Add an API key in AI Settings (OpenAI, Claude, Gemini, DeepSeek, or custom) to start streaming song chat."
      AppLanguage.JA -> "AI設定でOpenAI / Claude / Gemini / DeepSeekのAPIキーを設定してからご利用ください。"
    }

  val aiChatOpenSettingsBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "前往 AI 设置"
      AppLanguage.EN -> "Open AI Settings"
      AppLanguage.JA -> "AI設定を開く"
    }

  val aiChatSwitchModelBtn: String
    get() = when (lang) {
      AppLanguage.ZH_CN -> "切换模型"
      AppLanguage.EN -> "Switch Model"
      AppLanguage.JA -> "モデル切替"
    }
}

private val ZhStrings =
  AuraStrings(
    lang = AppLanguage.ZH_CN,
    navigation = NavigationStrings(
      nextAction = "下一首播放", appendAction = "加入队列",
      accentLabels = listOf("系统蓝", "经典红", "跟随封面", "自定义"), gallery = "组件画廊",
      glassLabel = "液态玻璃", reduceTransparency = "降低透明度", reduceMotion = "减少动态效果",
      displayOptions = "显示音频规格",
      playbackGroup = "播放",
      storageGroup = "存储与缓存",
      aboutGroup = "关于",
      editLabel = "编辑",
      removeLabel = "删除",
      singlesLabel = "单曲与 EP",
      localTab = "本地",
      cloudTab = "云端",
      manageSources = "来源管理",
      noSource = "尚未配置在线来源",
      recentAdded = "最近添加",
      recentPlayed = "最近播放",
      resumeMusic = "继续播放",
      myFavorites = "我的收藏",
      historyTitle = "搜索历史",
      frequentArtists = "常听艺人",
      navHome = "主页",
      navLibrary = "音乐库",
      navSearch = "搜索",
      navMe = "我的",
      back = "返回",
      close = "关闭",
      done = "完成",
      save = "保存",
      cancel = "取消",
      confirm = "确定",
      clearFilter = "清除筛选",
      inUse = "使用中",
      defaultLabel = "默认",
      selectedLabel = "已选",
      clearLabel = "清空",
      titleFieldLabel = "歌曲标题",
      artistFieldLabel = "歌手 / 艺人",
    ),
    homeSubtitle = "Liquid Glass Hi-Res · iOS 27 Apple Music 播放体验",
    nowPlayingBadge = "正在播放",
    pausedBadge = "已暂停",
    animatedCachedTag = "· 动态封面已缓存",
    animatedStreamTag = "· 动态流媒体封面",
    oneTapPlayLocal = "一键直放本机高清曲库",
    scanLocalMusicTitle = "导入本机或 QQ 音乐曲库",
    scanLocalMusicDesc = "支持高速扫描本机 FLAC/ALAC/MP3，也支持在插件中心扫码登录 QQ 音乐拉取歌单与无损音质",
    scanLocalBtn = "扫描本机音乐",
    chooseFolderBtn = "添加 SAF 文件夹",
    seedDemoBtn = "体验无损演示音轨",
    harmonicAutoMixBtn = "谐波 Auto Mix 混音",
    scanNewTracksBtn = "扫描新歌",
    playLocalTracksHeading = "本机与音源曲库",
    analyzeBpmKeyBtn = "分析 BPM/调性",
    animatedBadge = "动态",
    cachedBadge = "已缓存",
    libraryTitle = "音乐库",
    librarySearchHint = "搜索歌名、歌手、专辑或流派...",
    catAll = "全部歌曲",
    catAlbums = "专辑库包",
    catArtists = "艺人",
    catGenres = "流派",
    catPlaylists = "播放列表",
    catFolders = "文件夹",
    albumDetailTitle = "专辑库包详情",
    playAlbumBtn = "全部播放",
    detectAnimatedCoverBtn = "检测动态封面",
    importMp4CoverBtn = "导入本地 .mp4 动态封面",
    createPlaylistBtn = "创建歌单（手动 / AI 智能生成）",
    aiGeneratedBadge = "AI 精选",
    searchTitle = "搜索",
    searchSubtitle = "秒级检索本机音乐、专辑与已连接的 QQ 音乐在线曲库",
    searchHint = "输入歌名、艺人、专辑或风格...",
    chipAll = "全部",
    chipLossless = "无损 Hi-Res",
    chipAnimated = "动态封面",
    chipBpm = "已分析 BPM",
    searchEmptyTracks = "曲库为空，请先扫描本机音乐或前往 QQ 音乐数据源登录",
    searchNoResult = "未找到匹配结果",
    settingsTitle = "设置与控制台",
    settingsSubtitle = "全功能本机持久化存储 · 无需账号登录",
    statTracks = "曲目",
    statAlbums = "专辑",
    statAnimatedCovers = "动态封面",
    statAutoMix = "已分析",
    languageSectionTitle = "界面语言 / Language / 言語",
    aiHubTitle = "AI 模型与歌词翻译引擎",
    lyricCustomTitle = "AMLL 歌词排版与动效定制",
    lyricCustomSubtitle = "逐字光学渐变渲染、自定义字体、外挂扫描与悬浮歌词",
    pluginMgrTitle = "Lyrico 与音源插件中心",
    autoMixTitle = "Auto Mix 与 ONNX 混音引擎",
    animatedArtworkSection = "专辑库包与沉浸动态封面",
    autoDetectAnimatedTitle = "自动联网检测动态封面",
    autoDetectAnimatedDesc = "播放时自动检索并缓存 Apple Music 动态封面到本地",
    dynamicThemeTitle = "专辑封面动态流光取色",
    dynamicThemeDesc = "根据当前播放封面的色彩实时驱动全界面液态玻璃色调",
    batchDetectCoversBtn = "批量检测动态封面",
    appearanceSection = "液态玻璃外观与播放页封面样式",
    coverStyleLabel = "iOS 27 播放页封面样式",
    lyricoSaveSection = "Lyrico 歌词写回策略",
    musicSourceSection = "本机音乐源与 SAF 目录",
    oneTapScanMediaStore = "一键扫描设备媒体库",
    noSafFoldersHint = "尚未挂载额外 SAF 音乐文件夹",
    deletePackBtn = "删除",
    addFolderBtn = "添加文件夹",
    fullRefreshBtn = "全量刷新",
    artistRuleSection = "智能艺人分割规则",
    delimitersFieldLabel = "分隔符 (逗号分隔)",
    whitelistFieldLabel = "组合艺人白名单 (每行一个)",
    saveApplyRulesBtn = "保存并重新索引艺人",
    pluginMgrHeaderSub = "遵循 Lyrico 规范 · 默认首选 TTML，支持自定义 JS/ZIP 插件与 QQ 音乐源码",
    importPluginBtn = "导入插件 (.js/.zip)",
    resetBuiltinPluginsBtn = "恢复内置源",
    globalMatchSection = "Lyrico 全局格式与匹配策略",
    preferredFormatTitle = "最先抓取歌词格式",
    autoFetchCoverTitle = "匹配歌词时自动补全高清封面",
    autoFetchCoverDesc = "当本地音频内嵌封面缺失时，优先从插件抓回高清专辑图",
    minConfidenceHint = "低于该相似度分数的候选歌词将不会自动应用，避免张冠李戴",
    testSearchBtn = "测试搜索",
    pluginConfigTitle = "插件参数配置",
    runningQuickJsLabel = "正在沙盒内执行 QuickJS-ng 插件...",
    transitionRulesSection = "曲目过渡与节拍同步策略",
    sameAlbumGaplessTitle = "同专辑连续曲目保持 Gapless",
    sameAlbumGaplessDesc = "播放同一张专辑时不插入 Crossfade，保留原始连曲体验",
    bgStrategySection = "后台音频分析调度策略",
    libraryAnalysisSection = "队列 BPM / Camelot 调性分析",
    analyzingBtn = "后台分析运行中...",
    analyzeNowBtn = "分析当前队列",
    verifyingSha = "正在校验 SHA-256 签名...",
    pauseDownloadBtn = "暂停下载",
    lyricSourcePriority = "歌词来源优先级顺序",
    lyricSourcePriorityHint = "播放时按以下从高到低顺序依次尝试加载并解析",
    sidecarMatchingTitle = "外挂同目录与模板匹配",
    charsetEncoding = "文本编码识别模式",
    typographyPhysicsTitle = "AMLL 字体排版与逐字物理动效",
    importFontBtn = "导入本地自定义字体 (.ttf/.otf)",
    replaceFontBtn = "更换自定义字体 (.ttf/.otf)",
    bgBreathingLabel = "背景光晕随音频节拍呼吸律动",
    translationRomanTitle = "双语翻译、罗马音与排布顺序",
    showTranslationLabel = "显示歌词翻译行",
    showTranslitLabel = "显示罗马音 / 音译注音行",
    systemExtTitle = "系统级扩展与悬浮歌词",
    floatingLyricsLabel = "桌面悬浮窗歌词",
    lockFloatingLabel = "锁定悬浮窗位置防误触",
    statusBarLyricsLabel = "状态栏歌词广播 (支持兼容系统)",
    filenameTemplatesLabel = "歌词文件名匹配模板",
    moreOptionsTitle = "更多选项",
    selectTrackTitle = "选择一首曲目开始播放",
    playingNextHeader = "待播清单",
    shuffleLabel = "随机播放",
    repeatLabel = "循环模式",
    favoriteLabel = "喜欢",
    favoritedLabel = "已喜欢",
    transitionModeMenu = "过渡混音模式",
    lyricsTabLabel = "歌词",
    translateLyricsAction = "翻译歌词",
    audioPathTabLabel = "无损信号通路",
    queueTabLabel = "待播清单",
    losslessBadge = "Lossless",
    manualLyricSearchMenu = "选择歌词",
    lyricOffsetMenu = "歌词时间轴微调",
    lyricCustomizationMenu = "AMLL 歌词排版与动效",
    aiTranslateMenu = "AI 翻译引擎与离线包",
    refreshAnimatedCoverMenu = "检测 / 刷新动态封面",
    importAnimatedMp4Menu = "导入本地 .mp4 动态封面",
    coverStyleMenu = "切换沉浸大图 / 经典封面",
    signalPathSpeedMenu = "无损信号通路与倍速",
    sleepTimerMenu = "睡眠定时关闭",
    openAlbumMenu = "前往专辑详情",
    tempApplyBtn = "临时应用",
    sleepEndOfTrackLabel = "本曲播放结束后暂停",
    sleepOffLabel = "未开启定时",
    lyricCardTitle = "AMLL 歌词分享卡片",
    noLyricsTitle = "暂无匹配歌词",
    manualTempSearchBtn = "选择歌词",
    autoMatchLyricsBtn = "自动重新匹配",
    backToCurrentLyricBtn = "回到当前歌词",
    shareLyricCardBtn = "生成歌词卡片",
    offsetFineTuneBtn = "微调",
    offsetResetBtn = "归零",
    cancelSelectionDesc = "取消选择",
    lyricMenuCopy = "复制歌词",
    lyricMenuCalibrate = "校准时间",
    lyricMenuSelect = "选择歌词",
    lyricScrollUpAction = "向上滚动歌词",
    lyricScrollDownAction = "向下滚动歌词",
    signalPathTitle = "无损音频信号通路",
    signalPathLosslessSub = "Hi-Res 位透明直通管线已激活",
    signalPathNormalSub = "高保真 32-bit 浮点混合管线",
    signalStageSource = "原始音频流",
    signalStageDecoder = "硬件 / PCM 解码器",
    signalStageReplayGain = "ReplayGain 响度均衡",
    signalStageDsp = "DSP 与 Auto Mix 引擎",
    signalStageOutput = "音频输出设备",
    playbackSpeedTitle = "全局倍速调节",
    aiPresetsSectionTitle = "预设 AI 大模型与自定义兼容提供商",
    addCustomProviderBtn = "添加 OpenAI 兼容模型",
    aiBaseUrlLabel = "API 接口地址 (Base URL)",
    aiApiKeyLabel = "API 密钥 (仅本机加密保存)",
    aiSelectedModelLabel = "当前选用模型 ID",
    aiFetchModelsBtn = "获取模型",
    aiFetchingModelsBtn = "正在获取模型...",
    aiFetchedModelsHint = "点击下方模型标签直接选用：",
    aiSaveProviderBtn = "保存并设为当前模型",
    aiDeleteCustomBtn = "删除此自定义配置",
    aiCustomDialogTitle = "新增自定义 OpenAI 兼容接口",
    aiProviderNameLabel = "提供商名称（如 SiliconFlow / Ollama）",
    aiProtocolLabel = "通信协议",
    translationSectionTitle = "iOS 27 歌词翻译策略与目标语言",
    translationTargetLangLabel = "目标译文语言",
    offlinePackSectionTitle = "端侧本地离线机翻语言包 (ML Kit)",
    offlinePackSectionDesc = "未配置 API 密钥或离线状态下点按播放页「翻译」按钮时，将自动调用已下载的本地机翻包。",
    offlinePackDownloaded = "已就绪 · 可完全离线运行",
    offlinePackNotDownloaded = "未下载（约 30 MB）",
    offlinePackDownloadBtn = "下载",
    offlinePackDownloadingBtn = "下载中...",
    offlinePackRefreshBtn = "刷新状态",
    playlistCreatorTitle = "创建播放列表",
    playlistTabAi = "AI 智能生成歌单",
    playlistTabManual = "手动挑选歌曲",
    playlistAiReadyBadge = "当前可用大模型：",
    playlistAiFallbackHint = "未填入 API 密钥时，将启用本机智能曲风/BPM 匹配引擎生成",
    playlistPromptLabel = "描述你想要的歌单氛围、场景或风格",
    playlistPromptPlaceholder = "例如：深夜驾车适合的迷幻氛围与电子碎拍，节奏在 100-125 BPM",
    playlistCountLabel = "目标曲目数量",
    playlistGenerateBtn = "立即让 AI 生成歌单",
    playlistGeneratingBtn = "AI 正在策划精选曲序...",
    playlistNameLabel = "歌单名称",
    playlistSelectTracksHint = "点选要收入歌单的曲目：",
    playlistCreateManualBtn = "创建歌单",
    playlistSuggestedPrompts =
      listOf("深夜车载迷幻氛围", "高能运动节拍混音", "安静工作专注纯音乐", "华语经典怀旧时光"),
    qqSectionTitle = "Halcyon QQ 音乐数据源插件",
    qqPluginTitle = "QQ 音乐在线曲库与歌单",
    qqConnectedSub = "已连接 QQ 音乐 · 支持个人歌单、在线搜歌与多音质流媒体",
    qqDisconnectedSub = "参考 Halcyon 项目 · 支持官方二维码扫码登录与音质切换",
    qqManageBtn = "扫码登录 / 管理音质",
    qqQrLoginBtn = "获取 QQ 音乐登录二维码",
    qqRefreshQrBtn = "刷新二维码",
    qqQrScanHint = "请使用手机 QQ 扫描上方二维码并确认授权（Cookie 仅存本机）",
    qqQrWaiting = "等待手机 QQ 扫码...",
    qqQrScannedConfirm = "已扫码，请在手机 QQ 上点击确认登录",
    qqQrExpired = "二维码已过期，请点击刷新",
    qqQrSuccess = "QQ 音乐登录成功！",
    qqManualCookieTitle = "高级：手动导入 Cookie（可选备选）",
    qqManualCookieHint = "若扫码环境受限，可粘贴含 uin 与 qm_keyst 的 QQ 音乐 Cookie",
    qqImportCookieBtn = "保存 Cookie",
    qqWebLoginBtn = "内置网页登录 QQ 音乐（推荐兜底）",
    qqWebLoginTitle = "QQ 音乐官方网页登录",
    qqWebLoginConfirmBtn = "已完成登录 · 读取凭证",
    qqWebLoginHint = "请在下方页面登录 QQ 音乐，登录后将自动提取 Cookie 与用户信息",
    qqLogoutBtn = "退出 QQ 音乐登录",
    qqQualityTitle = "流媒体音质偏好（无损会自动降级适配）",
    qqMyPlaylistsBtn = "同步我的 QQ 音乐歌单与喜欢",
    qqImportPlaylistBtn = "导入歌单到曲库",
    qqSearchOnlineTab = "QQ 音乐在线检索",
    qqSearchOnlineBtn = "搜 QQ 音乐",
    qqStreamTag = "QQ 音源",
    onboardingSkip = "跳过",
    onboardingWelcome = "欢迎来到 AuraMusic",
    onboardingStep1Sub = "选择首选语言与液态玻璃外观，所有数据仅存本机",
    onboardingLangLabel = "应用语言 / Language / 言語",
    onboardingNext = "下一步",
    onboardingFinish = "开始音乐之旅",
  )

private val EnStrings =
  AuraStrings(
    lang = AppLanguage.EN,
    navigation = NavigationStrings(
      nextAction = "Play next", appendAction = "Add to queue",
      accentLabels = listOf("System blue", "Classic red", "Follow artwork", "Custom"), gallery = "Component gallery",
      glassLabel = "Liquid Glass", reduceTransparency = "Reduce transparency", reduceMotion = "Reduce motion",
      displayOptions = "Show audio details",
      playbackGroup = "Playback",
      storageGroup = "Storage and cache",
      aboutGroup = "About",
      editLabel = "Edit",
      removeLabel = "Delete",
      singlesLabel = "Singles and EPs",
      localTab = "Local",
      cloudTab = "Cloud",
      manageSources = "Manage sources",
      noSource = "No online source configured",
      recentAdded = "Recently added",
      recentPlayed = "Recently played",
      resumeMusic = "Continue listening",
      myFavorites = "Favorites",
      historyTitle = "Search history",
      frequentArtists = "Frequently played artists",
      navHome = "Home",
      navLibrary = "Library",
      navSearch = "Search",
      navMe = "Settings",
      back = "Back",
      close = "Close",
      done = "Done",
      save = "Save",
      cancel = "Cancel",
      confirm = "Confirm",
      clearFilter = "Clear Filter",
      inUse = "Active",
      defaultLabel = "Default",
      selectedLabel = "Selected",
      clearLabel = "Clear",
      titleFieldLabel = "Title",
      artistFieldLabel = "Artist",
    ),
    homeSubtitle = "Liquid Glass Hi-Res · iOS 27 Apple Music Experience",
    nowPlayingBadge = "NOW PLAYING",
    pausedBadge = "PAUSED",
    animatedCachedTag = "· Motion Cached",
    animatedStreamTag = "· Motion Stream",
    oneTapPlayLocal = "Instant Play Local Hi-Res Library",
    scanLocalMusicTitle = "Import Local or QQ Music Library",
    scanLocalMusicDesc = "Scan local FLAC/ALAC/MP3 files or sign into QQ Music via QR code for lossless streaming",
    scanLocalBtn = "Scan Local Music",
    chooseFolderBtn = "Add SAF Folder",
    seedDemoBtn = "Load Hi-Res Demo Tracks",
    harmonicAutoMixBtn = "Harmonic Auto Mix",
    scanNewTracksBtn = "Rescan",
    playLocalTracksHeading = "Library Tracks",
    analyzeBpmKeyBtn = "Analyze BPM/Key",
    animatedBadge = "Motion",
    cachedBadge = "Cached",
    libraryTitle = "Library",
    librarySearchHint = "Search tracks, artists, albums, or genres...",
    catAll = "All Songs",
    catAlbums = "Albums",
    catArtists = "Artists",
    catGenres = "Genres",
    catPlaylists = "Playlists",
    catFolders = "Folders",
    albumDetailTitle = "Album Details",
    playAlbumBtn = "Play All",
    detectAnimatedCoverBtn = "Detect Motion Cover",
    importMp4CoverBtn = "Import Local .mp4 Motion Cover",
    createPlaylistBtn = "Create Playlist (Manual / AI Curated)",
    aiGeneratedBadge = "AI Curated",
    searchTitle = "Search",
    searchSubtitle = "Instant local library & connected QQ Music catalog search",
    searchHint = "Search title, artist, album, or genre...",
    chipAll = "All",
    chipLossless = "Lossless",
    chipAnimated = "Motion Art",
    chipBpm = "BPM Analyzed",
    searchEmptyTracks = "Library is empty. Scan local music or sign in to QQ Music.",
    searchNoResult = "No matching results",
    settingsTitle = "Settings",
    settingsSubtitle = "Strictly stored locally on-device · Zero sign-in required",
    statTracks = "Tracks",
    statAlbums = "Albums",
    statAnimatedCovers = "Motion",
    statAutoMix = "Analyzed",
    languageSectionTitle = "App Language / 语言 / 言語",
    aiHubTitle = "AI Models & Lyric Translation",
    lyricCustomTitle = "AMLL Lyrics & Physics Customization",
    lyricCustomSubtitle = "Syllable gradient sweep, custom fonts, sidecar paths & floating lyrics",
    pluginMgrTitle = "Lyrico & Music Source Plugins",
    autoMixTitle = "Auto Mix & ONNX Engine",
    animatedArtworkSection = "Album Packages & Animated Artwork",
    autoDetectAnimatedTitle = "Auto-Detect Animated Covers",
    autoDetectAnimatedDesc = "Automatically fetch & cache Apple Music motion covers locally",
    dynamicThemeTitle = "Dynamic Album Mesh Theme",
    dynamicThemeDesc = "Extract 4-tone palette from current artwork to tint Liquid Glass",
    batchDetectCoversBtn = "Batch Detect Motion",
    appearanceSection = "Liquid Glass Theme & Cover Style",
    coverStyleLabel = "iOS 27 Now Playing Cover Style",
    lyricoSaveSection = "Lyrico Lyric Save Strategy",
    musicSourceSection = "Local Music Sources & SAF Folders",
    oneTapScanMediaStore = "Scan Device MediaStore",
    noSafFoldersHint = "No extra SAF folders mounted yet",
    deletePackBtn = "Delete",
    addFolderBtn = "Add Folder",
    fullRefreshBtn = "Full Refresh",
    artistRuleSection = "Smart Artist Splitting Rules",
    delimitersFieldLabel = "Delimiters (comma-separated)",
    whitelistFieldLabel = "Artist Whitelist (one per line)",
    saveApplyRulesBtn = "Save & Re-index Artists",
    pluginMgrHeaderSub = "Lyrico compatible · TTML prioritized by default, JS/ZIP plugins & QQ Music source",
    importPluginBtn = "Import Plugin (.js/.zip)",
    resetBuiltinPluginsBtn = "Reset Built-ins",
    globalMatchSection = "Lyrico Format & Match Strategy",
    preferredFormatTitle = "Preferred Lyric Format (First Fetch)",
    autoFetchCoverTitle = "Auto-Fetch Hi-Res Cover",
    autoFetchCoverDesc = "Fetch album cover from plugins if embedded artwork is missing",
    minConfidenceHint = "Candidates scoring below this threshold are skipped during auto-match",
    testSearchBtn = "Test Search",
    pluginConfigTitle = "Plugin Configuration",
    runningQuickJsLabel = "Running QuickJS-ng sandbox...",
    transitionRulesSection = "Transition & Beat-Sync Rules",
    sameAlbumGaplessTitle = "Protect Same-Album Gapless",
    sameAlbumGaplessDesc = "Keep gapless transitions for consecutive tracks on the same album",
    bgStrategySection = "Background Analysis Strategy",
    libraryAnalysisSection = "Queue BPM / Camelot Analysis",
    analyzingBtn = "Analyzing in background...",
    analyzeNowBtn = "Analyze Current Queue",
    verifyingSha = "Verifying SHA-256 signature...",
    pauseDownloadBtn = "Pause Download",
    lyricSourcePriority = "Lyric Source Priority",
    lyricSourcePriorityHint = "Checked from top to bottom on playback start",
    sidecarMatchingTitle = "Sidecar Folders & Templates",
    charsetEncoding = "Text Charset Detection",
    typographyPhysicsTitle = "AMLL Typography & Spring Physics",
    importFontBtn = "Import Custom Font (.ttf/.otf)",
    replaceFontBtn = "Replace Custom Font (.ttf/.otf)",
    bgBreathingLabel = "Background Breathing Sync with Audio",
    translationRomanTitle = "Translation, Romaji & Line Order",
    showTranslationLabel = "Show Lyric Translation",
    showTranslitLabel = "Show Transliteration / Romaji",
    systemExtTitle = "System Extensions",
    floatingLyricsLabel = "Floating Overlay Lyrics",
    lockFloatingLabel = "Lock Floating Window Position",
    statusBarLyricsLabel = "Status Bar Lyric Broadcast",
    filenameTemplatesLabel = "Filename Templates",
    moreOptionsTitle = "More Options",
    selectTrackTitle = "Select a track to play",
    playingNextHeader = "Playing Next",
    shuffleLabel = "Shuffle",
    repeatLabel = "Repeat",
    favoriteLabel = "Favorite",
    favoritedLabel = "Favorited",
    transitionModeMenu = "Transition / AutoMix",
    lyricsTabLabel = "Lyrics",
    translateLyricsAction = "Translate Lyrics",
    audioPathTabLabel = "Audio Signal Path",
    queueTabLabel = "Playing Next",
    losslessBadge = "Lossless",
    manualLyricSearchMenu = "Manual Lyric Search",
    lyricOffsetMenu = "Lyric Timing Offset",
    lyricCustomizationMenu = "AMLL Lyric Customization",
    aiTranslateMenu = "AI Translation & Offline Packs",
    refreshAnimatedCoverMenu = "Detect / Refresh Motion Cover",
    importAnimatedMp4Menu = "Import Local .mp4 Motion Cover",
    coverStyleMenu = "Toggle Immersive / Classic Cover",
    signalPathSpeedMenu = "Signal Path & Speed",
    sleepTimerMenu = "Sleep Timer",
    openAlbumMenu = "Go to Album",
    tempApplyBtn = "Apply Once",
    sleepEndOfTrackLabel = "End of Current Track",
    sleepOffLabel = "Off",
    lyricCardTitle = "Lyric Share Card",
    noLyricsTitle = "No Matching Lyrics",
    manualTempSearchBtn = "Manual Search",
    autoMatchLyricsBtn = "Auto Match",
    backToCurrentLyricBtn = "Back to Current Line",
    shareLyricCardBtn = "Share Card",
    offsetFineTuneBtn = "Timing",
    offsetResetBtn = "Reset",
    cancelSelectionDesc = "Cancel Selection",
    lyricMenuCopy = "Copy Lyric",
    lyricMenuCalibrate = "Calibrate Timing",
    lyricMenuSelect = "Select Lyric",
    lyricScrollUpAction = "Scroll lyrics up",
    lyricScrollDownAction = "Scroll lyrics down",
    signalPathTitle = "Audio Signal Path",
    signalPathLosslessSub = "Hi-Res Bit-Transparent Pipeline Active",
    signalPathNormalSub = "High-Fidelity 32-bit Float Pipeline",
    signalStageSource = "Source Stream",
    signalStageDecoder = "Hardware / PCM Decoder",
    signalStageReplayGain = "ReplayGain Normalization",
    signalStageDsp = "DSP & Auto Mix Engine",
    signalStageOutput = "Output Device",
    playbackSpeedTitle = "Playback Speed",
    aiPresetsSectionTitle = "AI Model Presets & Custom Providers",
    addCustomProviderBtn = "Add OpenAI-Compatible Provider",
    aiBaseUrlLabel = "API Base URL",
    aiApiKeyLabel = "API Key (stored locally)",
    aiSelectedModelLabel = "Selected Model ID",
    aiFetchModelsBtn = "Fetch Models",
    aiFetchingModelsBtn = "Fetching...",
    aiFetchedModelsHint = "Tap a fetched model below to select:",
    aiSaveProviderBtn = "Save & Activate Provider",
    aiDeleteCustomBtn = "Delete Custom Provider",
    aiCustomDialogTitle = "Add Custom OpenAI-Compatible API",
    aiProviderNameLabel = "Provider Name (e.g. SiliconFlow / Ollama)",
    aiProtocolLabel = "Protocol",
    translationSectionTitle = "iOS 27 Lyric Translation Strategy",
    translationTargetLangLabel = "Target Translation Language",
    offlinePackSectionTitle = "On-Device Offline Packs (ML Kit)",
    offlinePackSectionDesc = "When no API key is set or you are offline, tapping Translate automatically uses downloaded local models.",
    offlinePackDownloaded = "Ready · Works 100% offline",
    offlinePackNotDownloaded = "Not downloaded (~30 MB)",
    offlinePackDownloadBtn = "Download",
    offlinePackDownloadingBtn = "Downloading...",
    offlinePackRefreshBtn = "Refresh",
    playlistCreatorTitle = "Create Playlist",
    playlistTabAi = "AI Playlist Generator",
    playlistTabManual = "Manual Selection",
    playlistAiReadyBadge = "Active AI Engine: ",
    playlistAiFallbackHint = "Without an API key, Aura builds playlists via smart local mood/BPM matching",
    playlistPromptLabel = "Describe mood, vibe, tempo, or theme",
    playlistPromptPlaceholder = "e.g. Late night ambient electronic & chillwave around 100-120 BPM",
    playlistCountLabel = "Target Track Count",
    playlistGenerateBtn = "Generate Playlist with AI",
    playlistGeneratingBtn = "Curating playlist...",
    playlistNameLabel = "Playlist Name",
    playlistSelectTracksHint = "Select tracks to include:",
    playlistCreateManualBtn = "Create Playlist",
    playlistSuggestedPrompts =
      listOf("Late Night Drive Ambient", "High Energy Workout Mix", "Deep Focus Instrumental", "Acoustic & Chill Classics"),
    qqSectionTitle = "Halcyon QQ Music Source Plugin",
    qqPluginTitle = "QQ Music Cloud & Playlists",
    qqConnectedSub = "Connected · Personal playlists, online search & lossless streaming ready",
    qqDisconnectedSub = "Halcyon-inspired · QR login & selectable MP3/FLAC/Hi-Res quality",
    qqManageBtn = "QR Login & Quality",
    qqQrLoginBtn = "Generate QQ Login QR Code",
    qqRefreshQrBtn = "Refresh QR",
    qqQrScanHint = "Scan with QQ mobile app and confirm authorization (stored locally only)",
    qqQrWaiting = "Waiting for QQ scan...",
    qqQrScannedConfirm = "QR scanned! Confirm login in QQ app",
    qqQrExpired = "QR code expired, tap Refresh",
    qqQrSuccess = "QQ Music connected!",
    qqManualCookieTitle = "Advanced: Import Cookie Manually",
    qqManualCookieHint = "Paste QQ Music cookie string containing uin & qm_keyst if QR is blocked",
    qqImportCookieBtn = "Save Cookie",
    qqWebLoginBtn = "WebView Login (Recommended Fallback)",
    qqWebLoginTitle = "QQ Music Official Web Login",
    qqWebLoginConfirmBtn = "Capture Login Cookie",
    qqWebLoginHint = "Sign in to QQ Music below; session & profile will be captured automatically",
    qqLogoutBtn = "Sign Out QQ Music",
    qqQualityTitle = "Streaming Audio Quality (auto-downgrades if unavailable)",
    qqMyPlaylistsBtn = "Sync My QQ Playlists & Favorites",
    qqImportPlaylistBtn = "Import to Library",
    qqSearchOnlineTab = "QQ Music Online",
    qqSearchOnlineBtn = "Search QQ",
    qqStreamTag = "QQ Stream",
    onboardingSkip = "Skip",
    onboardingWelcome = "Welcome to AuraMusic",
    onboardingStep1Sub = "Pick your language & Liquid Glass look — everything stays local",
    onboardingLangLabel = "App Language / 语言 / 言語",
    onboardingNext = "Next",
    onboardingFinish = "Start Listening",
  )

private val JaStrings =
  AuraStrings(
    lang = AppLanguage.JA,
    navigation = NavigationStrings(
      nextAction = "次に再生", appendAction = "キューに追加",
      accentLabels = listOf("システムブルー", "クラシックレッド", "アートワークに合わせる", "カスタム"), gallery = "コンポーネントギャラリー",
      glassLabel = "リキッドガラス", reduceTransparency = "透明度を下げる", reduceMotion = "視差効果を減らす",
      displayOptions = "オーディオ情報を表示",
      playbackGroup = "再生",
      storageGroup = "ストレージとキャッシュ",
      aboutGroup = "情報",
      editLabel = "編集",
      removeLabel = "削除",
      singlesLabel = "シングルとEP",
      localTab = "ローカル",
      cloudTab = "クラウド",
      manageSources = "ソース管理",
      noSource = "オンラインソースが設定されていません",
      recentAdded = "最近追加した項目",
      recentPlayed = "最近再生した項目",
      resumeMusic = "再生を続ける",
      myFavorites = "お気に入り",
      historyTitle = "検索履歴",
      frequentArtists = "よく聴くアーティスト",
      navHome = "ホーム",
      navLibrary = "ライブラリ",
      navSearch = "検索",
      navMe = "設定",
      back = "戻る",
      close = "閉じる",
      done = "完了",
      save = "保存",
      cancel = "キャンセル",
      confirm = "確認",
      clearFilter = "解除",
      inUse = "使用中",
      defaultLabel = "標準",
      selectedLabel = "選択済",
      clearLabel = "クリア",
      titleFieldLabel = "曲名",
      artistFieldLabel = "アーティスト",
    ),
    homeSubtitle = "Liquid Glass Hi-Res · iOS 27 Apple Music スタイル",
    nowPlayingBadge = "再生中",
    pausedBadge = "一時停止",
    animatedCachedTag = "· 動的カバー保存済",
    animatedStreamTag = "· 動的ストリーミング",
    oneTapPlayLocal = "ローカルハイレゾ曲をすぐ再生",
    scanLocalMusicTitle = "ローカル曲・QQ音楽を取り込む",
    scanLocalMusicDesc = "端末内のFLAC/ALAC/MP3スキャンや、QQ音楽のQRログイン＆ロスレス再生に対応",
    scanLocalBtn = "端末をスキャン",
    chooseFolderBtn = "SAFフォルダ追加",
    seedDemoBtn = "ハイレゾデモを試聴",
    harmonicAutoMixBtn = "ハーモニック Auto Mix",
    scanNewTracksBtn = "新規スキャン",
    playLocalTracksHeading = "ライブラリ楽曲",
    analyzeBpmKeyBtn = "BPM/キー解析",
    animatedBadge = "動的",
    cachedBadge = "保存済",
    libraryTitle = "ライブラリ",
    librarySearchHint = "曲名・アーティスト・アルバムを検索...",
    catAll = "すべての曲",
    catAlbums = "アルバム",
    catArtists = "アーティスト",
    catGenres = "ジャンル",
    catPlaylists = "プレイリスト",
    catFolders = "フォルダ",
    albumDetailTitle = "アルバム詳細",
    playAlbumBtn = "すべて再生",
    detectAnimatedCoverBtn = "動的カバー検索",
    importMp4CoverBtn = "ローカル .mp4 動画カバー読込",
    createPlaylistBtn = "プレイリスト作成（手動 / AI生成）",
    aiGeneratedBadge = "AI厳選",
    searchTitle = "検索",
    searchSubtitle = "ローカル曲・アルバム・QQ音楽オンライン検索に対応",
    searchHint = "曲名、アーティスト、アルバムを入力...",
    chipAll = "すべて",
    chipLossless = "ロスレス",
    chipAnimated = "動的カバー",
    chipBpm = "BPM解析済",
    searchEmptyTracks = "曲がありません。スキャンまたはQQ音楽にログインしてください",
    searchNoResult = "一致する結果がありません",
    settingsTitle = "設定",
    settingsSubtitle = "すべての設定・APIキーは端末内にのみ保存",
    statTracks = "楽曲",
    statAlbums = "アルバム",
    statAnimatedCovers = "動的カバー",
    statAutoMix = "解析済",
    languageSectionTitle = "表示言語 / Language / 语言",
    aiHubTitle = "AIモデル・歌詞翻訳エンジン",
    lyricCustomTitle = "AMLL 歌詞デザイン・物理演算",
    lyricCustomSubtitle = "カラオケ光学グラデーション、フォント、外部検索、フローティング歌詞",
    pluginMgrTitle = "Lyrico・音源プラグイン管理",
    autoMixTitle = "Auto Mix・ONNX ミキシング",
    animatedArtworkSection = "アルバムと没入型アニメーションカバー",
    autoDetectAnimatedTitle = "動的カバーの自動検出",
    autoDetectAnimatedDesc = "再生時にApple Musicのモーションカバーを自動取得・保存",
    dynamicThemeTitle = "カバー連動ダイナミックカラー",
    dynamicThemeDesc = "再生中のアートワークから4色を抽出しUI全体を演出",
    batchDetectCoversBtn = "一括カバー検出",
    appearanceSection = "Liquid Glass 外観と再生画面カバー",
    coverStyleLabel = "iOS 27 再生画面カバースタイル",
    lyricoSaveSection = "Lyrico 歌詞保存方式",
    musicSourceSection = "ローカル音源とSAFフォルダ",
    oneTapScanMediaStore = "端末メディアをスキャン",
    noSafFoldersHint = "追加のSAFフォルダはありません",
    deletePackBtn = "削除",
    addFolderBtn = "フォルダ追加",
    fullRefreshBtn = "全曲再スキャン",
    artistRuleSection = "アーティスト分割ルール",
    delimitersFieldLabel = "区切り文字 (カンマ区切り)",
    whitelistFieldLabel = "ホワイトリスト (1行1件)",
    saveApplyRulesBtn = "保存して再インデックス",
    pluginMgrHeaderSub = "Lyrico準拠 · TTML最優先取得、JS/ZIPプラグイン＆QQ音楽ソース対応",
    importPluginBtn = "プラグイン読込 (.js/.zip)",
    resetBuiltinPluginsBtn = "標準ソース復元",
    globalMatchSection = "Lyrico 取得フォーマットと一致設定",
    preferredFormatTitle = "最優先で取得する歌詞形式",
    autoFetchCoverTitle = "高画質カバーアートを自動補完",
    autoFetchCoverDesc = "埋め込みカバーがない場合にプラグインから自動取得します",
    minConfidenceHint = "このスコア未満の候補は自動適用されません",
    testSearchBtn = "テスト検索",
    pluginConfigTitle = "プラグイン設定",
    runningQuickJsLabel = "QuickJS-ng サンドボックス実行中...",
    transitionRulesSection = "トランジション・拍同期ルール",
    sameAlbumGaplessTitle = "同一アルバムをギャップレス維持",
    sameAlbumGaplessDesc = "同じアルバムの連続再生時はクロスフェードを挟みません",
    bgStrategySection = "バックグラウンド解析戦略",
    libraryAnalysisSection = "キュー BPM / Camelot 解析",
    analyzingBtn = "解析中...",
    analyzeNowBtn = "再生キューを解析",
    verifyingSha = "SHA-256 署名を検証中...",
    pauseDownloadBtn = "一時停止",
    lyricSourcePriority = "歌詞ソースの優先順位",
    lyricSourcePriorityHint = "上から順に自動探索・読み込みを行います",
    sidecarMatchingTitle = "外部歌詞フォルダとテンプレート",
    charsetEncoding = "文字コード自動判別",
    typographyPhysicsTitle = "AMLL タイポグラフィとスプリング物理",
    importFontBtn = "カスタムフォント読込 (.ttf/.otf)",
    replaceFontBtn = "フォントを変更 (.ttf/.otf)",
    bgBreathingLabel = "ビートに連動した背景呼吸エフェクト",
    translationRomanTitle = "翻訳・ルビ表示と並び順",
    showTranslationLabel = "歌詞の翻訳を表示",
    showTranslitLabel = "ローマ字・発音表記を表示",
    systemExtTitle = "システム拡張機能",
    floatingLyricsLabel = "デスクトップフローティング歌詞",
    lockFloatingLabel = "フローティングウィンドウを固定",
    statusBarLyricsLabel = "ステータスバー歌詞ブロードキャスト",
    filenameTemplatesLabel = "ファイル名一致テンプレート",
    moreOptionsTitle = "詳細メニュー",
    selectTrackTitle = "再生する曲を選択",
    playingNextHeader = "再生待ちリスト",
    shuffleLabel = "シャッフル",
    repeatLabel = "リピート",
    favoriteLabel = "お気に入り",
    favoritedLabel = "お気に入り済",
    transitionModeMenu = "トランジション切替",
    lyricsTabLabel = "歌詞",
    translateLyricsAction = "歌詞を翻訳",
    audioPathTabLabel = "音声シグナルパス",
    queueTabLabel = "再生キュー",
    losslessBadge = "ロスレス",
    manualLyricSearchMenu = "手動歌詞検索・ソース選択",
    lyricOffsetMenu = "歌詞タイミング微調整",
    lyricCustomizationMenu = "AMLL 歌詞スタイル設定",
    aiTranslateMenu = "AI 翻訳とオフラインパック",
    refreshAnimatedCoverMenu = "動的カバーを検出 / 更新",
    importAnimatedMp4Menu = "ローカル .mp4 カバー読込",
    coverStyleMenu = "没入型 / クラシック切替",
    signalPathSpeedMenu = "シグナルパス・再生速度",
    sleepTimerMenu = "スリープタイマー",
    openAlbumMenu = "アルバムへ移動",
    tempApplyBtn = "今回のみ適用",
    sleepEndOfTrackLabel = "この曲の再生終了後",
    sleepOffLabel = "オフ",
    lyricCardTitle = "歌詞シェアカード",
    noLyricsTitle = "一致する歌詞がありません",
    manualTempSearchBtn = "手動で歌詞検索",
    autoMatchLyricsBtn = "自動再取得",
    backToCurrentLyricBtn = "現在の行へ戻る",
    shareLyricCardBtn = "カード作成",
    offsetFineTuneBtn = "微調整",
    offsetResetBtn = "リセット",
    cancelSelectionDesc = "選択解除",
    lyricMenuCopy = "歌詞をコピー",
    lyricMenuCalibrate = "タイミング調整",
    lyricMenuSelect = "歌詞を選択",
    lyricScrollUpAction = "歌詞を上へスクロール",
    lyricScrollDownAction = "歌詞を下へスクロール",
    signalPathTitle = "ハイレゾ音声シグナルパス",
    signalPathLosslessSub = "ロスレス・ビットパーフェクト出力中",
    signalPathNormalSub = "高品位 32-bit フロート処理中",
    signalStageSource = "オリジナル音源",
    signalStageDecoder = "ハードウェア / PCM デコーダ",
    signalStageReplayGain = "ReplayGain 音量正規化",
    signalStageDsp = "DSP・Auto Mix エンジン",
    signalStageOutput = "出力オーディオデバイス",
    playbackSpeedTitle = "再生速度",
    aiPresetsSectionTitle = "AI プリセットとカスタムプロバイダ",
    addCustomProviderBtn = "OpenAI 互換モデルを追加",
    aiBaseUrlLabel = "API Base URL",
    aiApiKeyLabel = "API キー（端末内保存）",
    aiSelectedModelLabel = "使用中のモデル ID",
    aiFetchModelsBtn = "モデル取得",
    aiFetchingModelsBtn = "取得中...",
    aiFetchedModelsHint = "取得済みモデルをタップして選択:",
    aiSaveProviderBtn = "保存して有効化",
    aiDeleteCustomBtn = "カスタム設定を削除",
    aiCustomDialogTitle = "OpenAI 互換APIを追加",
    aiProviderNameLabel = "プロバイダ名（例: Ollama / SiliconFlow）",
    aiProtocolLabel = "プロトコル",
    translationSectionTitle = "iOS 27 歌詞翻訳ルール",
    translationTargetLangLabel = "翻訳先の言語",
    offlinePackSectionTitle = "ローカル機械翻訳パック (ML Kit)",
    offlinePackSectionDesc = "APIキー未設定またはオフライン時、再生画面の翻訳ボタンでローカルパックを自動利用します。",
    offlinePackDownloaded = "準備完了 · 完全オフライン動作",
    offlinePackNotDownloaded = "未ダウンロード (約30 MB)",
    offlinePackDownloadBtn = "入手",
    offlinePackDownloadingBtn = "取得中...",
    offlinePackRefreshBtn = "更新",
    playlistCreatorTitle = "プレイリストを作成",
    playlistTabAi = "AI スマート生成",
    playlistTabManual = "手動で曲を選択",
    playlistAiReadyBadge = "現在のAIエンジン: ",
    playlistAiFallbackHint = "APIキー未設定時はローカルの雰囲気/BPM判定エンジンで生成します",
    playlistPromptLabel = "雰囲気、シーン、テンポなどを入力",
    playlistPromptPlaceholder = "例: 深夜のドライブに合うチルで浮遊感のある曲 (100-120 BPM)",
    playlistCountLabel = "曲数の目安",
    playlistGenerateBtn = "AI でプレイリスト生成",
    playlistGeneratingBtn = "選曲中...",
    playlistNameLabel = "プレイリスト名",
    playlistSelectTracksHint = "含める曲を選択:",
    playlistCreateManualBtn = "作成する",
    playlistSuggestedPrompts =
      listOf("深夜ドライブのチルミックス", "ワークアウト向け高揚ビート", "集中できるインストゥルメンタル", "懐かしの名曲コレクション"),
    qqSectionTitle = "Halcyon QQ 音楽ソースプラグイン",
    qqPluginTitle = "QQ 音楽オンライン・マイリスト",
    qqConnectedSub = "接続済み · マイリスト取得、オンライン検索、音質選択が可能",
    qqDisconnectedSub = "Halcyon 準拠 · QRコードログインと音質切替 (MP3/FLAC/Hi-Res)",
    qqManageBtn = "QRログイン / 音質設定",
    qqQrLoginBtn = "QQ 音楽ログインQR生成",
    qqRefreshQrBtn = "QR更新",
    qqQrScanHint = "スマホ版 QQ アプリでスキャンして承認してください（端末内保存）",
    qqQrWaiting = "QQ スキャン待機中...",
    qqQrScannedConfirm = "スキャン済、スマホのQQで承認してください",
    qqQrExpired = "QRの有効期限切れ、更新してください",
    qqQrSuccess = "QQ 音楽に接続しました！",
    qqManualCookieTitle = "詳細: Cookie 手動インポート",
    qqManualCookieHint = "uin と qm_keyst を含む Cookie 文字列を貼り付けられます",
    qqImportCookieBtn = "Cookie 保存",
    qqWebLoginBtn = "アプリ内Webログイン（推奨代替）",
    qqWebLoginTitle = "QQ 音楽 公式Webログイン",
    qqWebLoginConfirmBtn = "ログイン完了・認証取得",
    qqWebLoginHint = "下のページでログインすると Cookie とプロフィールが自動保存されます",
    qqLogoutBtn = "QQ 音楽からログアウト",
    qqQualityTitle = "ストリーミング音質（非対応曲は自動フォールバック）",
    qqMyPlaylistsBtn = "QQ 音楽のプレイリストを同期",
    qqImportPlaylistBtn = "ライブラリへ取り込む",
    qqSearchOnlineTab = "QQ 音楽検索",
    qqSearchOnlineBtn = "QQ検索",
    qqStreamTag = "QQ 音源",
    onboardingSkip = "スキップ",
    onboardingWelcome = "AuraMusic へようこそ",
    onboardingStep1Sub = "言語と Liquid Glass の外観を選択（データは端末内のみ）",
    onboardingLangLabel = "アプリ言語 / Language / 语言",
    onboardingNext = "次へ",
    onboardingFinish = "音楽を始める",
  )

fun stringsFor(language: AppLanguage): AuraStrings =
  when (language) {
    AppLanguage.ZH_CN -> ZhStrings
    AppLanguage.EN -> EnStrings
    AppLanguage.JA -> JaStrings
  }

val LocalAuraStrings = staticCompositionLocalOf<AuraStrings> { ZhStrings }

// Localized enum helpers so all screens reflect AppLanguage immediately
fun AppearanceMode.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        AppearanceMode.OBSIDIAN_DARK -> "Obsidian Dark Glass"
        AppearanceMode.FOLLOW_SYSTEM -> "Follow System"
        AppearanceMode.FROSTED_LIGHT -> "Frosted Daylight"
      }
    AppLanguage.JA ->
      when (this) {
        AppearanceMode.OBSIDIAN_DARK -> "オブシディアン・ダークガラス"
        AppearanceMode.FOLLOW_SYSTEM -> "システム外観に合わせる"
        AppearanceMode.FROSTED_LIGHT -> "フロステッド・ライト"
      }
  }

fun AppearanceMode.localizedSub(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> subtitle
    AppLanguage.EN ->
      when (this) {
        AppearanceMode.OBSIDIAN_DARK -> "Deep OLED dark stage with specular refractive borders"
        AppearanceMode.FOLLOW_SYSTEM -> "Automatically adapts to Android dark/light mode"
        AppearanceMode.FROSTED_LIGHT -> "Translucent frosted light glass with high-contrast ink"
      }
    AppLanguage.JA ->
      when (this) {
        AppearanceMode.OBSIDIAN_DARK -> "深いOLED暗場に高光沢ガラスの屈折エッジを融合"
        AppearanceMode.FOLLOW_SYSTEM -> "Androidのダーク/ライトモードに自動追従"
        AppearanceMode.FROSTED_LIGHT -> "透き通るすりガラス調ライトモード"
      }
  }

fun HalcyonCoverStyle.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        HalcyonCoverStyle.ROUNDED_SQUARE -> "Classic Rounded Art"
        HalcyonCoverStyle.IMMERSIVE_LARGE -> "iOS 27 Immersive Art"
      }
    AppLanguage.JA ->
      when (this) {
        HalcyonCoverStyle.ROUNDED_SQUARE -> "クラシック角丸カバー"
        HalcyonCoverStyle.IMMERSIVE_LARGE -> "iOS 27 没入フルカバー"
      }
  }

fun PreferredLyricFormat.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        PreferredLyricFormat.TTML -> "TTML Word-Sync (Default First)"
        PreferredLyricFormat.YRC_ELRC -> "YRC / ELRC Karaoke"
        PreferredLyricFormat.LRC -> "Standard LRC"
        PreferredLyricFormat.AUTO -> "Plugin Auto Order"
      }
    AppLanguage.JA ->
      when (this) {
        PreferredLyricFormat.TTML -> "TTML 逐語歌詞 (デフォルト優先)"
        PreferredLyricFormat.YRC_ELRC -> "YRC / ELRC カラオケ"
        PreferredLyricFormat.LRC -> "標準 LRC 行歌詞"
        PreferredLyricFormat.AUTO -> "プラグイン自動順序"
      }
  }

fun PreferredLyricFormat.localizedSub(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> subtitle
    AppLanguage.EN ->
      when (this) {
        PreferredLyricFormat.TTML -> "Prioritizes AMLL TTML syllable timing, falls back to YRC/LRC"
        PreferredLyricFormat.YRC_ELRC -> "Prioritizes NetEase YRC or enhanced ELRC syllable timing"
        PreferredLyricFormat.LRC -> "Lightweight universal line-by-line LRC format"
        PreferredLyricFormat.AUTO -> "Uses enabled plugin priority order as-is"
      }
    AppLanguage.JA ->
      when (this) {
        PreferredLyricFormat.TTML -> "AMLL TTMLの逐語タイミングを最優先し、無い場合はYRC/LRCへフォールバック"
        PreferredLyricFormat.YRC_ELRC -> "NetEase YRCまたは拡張ELRCカラオケ歌詞を優先"
        PreferredLyricFormat.LRC -> "軽量で汎用性の高い行単位LRC形式"
        PreferredLyricFormat.AUTO -> "有効なプラグイン順に従って自動選択"
      }
  }

fun AiProtocol.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        AiProtocol.OPENAI_COMPATIBLE -> "OpenAI Compatible (/v1/chat/completions)"
        AiProtocol.ANTHROPIC -> "Anthropic Claude (/v1/messages)"
        AiProtocol.GEMINI -> "Google Gemini (/v1beta/models)"
      }
    AppLanguage.JA ->
      when (this) {
        AiProtocol.OPENAI_COMPATIBLE -> "OpenAI 互換 (/v1/chat/completions)"
        AiProtocol.ANTHROPIC -> "Anthropic Claude (/v1/messages)"
        AiProtocol.GEMINI -> "Google Gemini (/v1beta/models)"
      }
  }

fun TranslationStrategy.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        TranslationStrategy.AI_FIRST_FALLBACK_LOCAL -> "AI Model First · Local Offline Fallback"
        TranslationStrategy.LOCAL_ONLY -> "Local Offline Pack Only"
      }
    AppLanguage.JA ->
      when (this) {
        TranslationStrategy.AI_FIRST_FALLBACK_LOCAL -> "AIモデル優先・オフライン翻訳フォールバック"
        TranslationStrategy.LOCAL_ONLY -> "オフライン翻訳パックのみ"
      }
  }

fun TranslationStrategy.localizedSub(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> subtitle
    AppLanguage.EN ->
      when (this) {
        TranslationStrategy.AI_FIRST_FALLBACK_LOCAL -> "Calls configured AI API for poetic translation; falls back to ML Kit offline pack if unconfigured or offline"
        TranslationStrategy.LOCAL_ONLY -> "Runs entirely on-device using downloaded ML Kit language models with zero API usage"
      }
    AppLanguage.JA ->
      when (this) {
        TranslationStrategy.AI_FIRST_FALLBACK_LOCAL -> "設定済みAIで意訳し、未設定やオフライン時はML Kitパックに自動切替します"
        TranslationStrategy.LOCAL_ONLY -> "ダウンロード済み端末内モデルのみを使用しAPI通信を行いません"
      }
  }

fun LyricoSaveStrategy.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        LyricoSaveStrategy.WRITE_TO_AUDIO_TAG -> "Embed into Audio Tags (Recommended)"
        LyricoSaveStrategy.SAVE_SIDECAR_FILE -> "Save Sidecar .ttml / .lrc File"
        LyricoSaveStrategy.APP_CACHE_ONLY -> "App Internal Cache Only"
        LyricoSaveStrategy.MANUAL_ONLY -> "Manual Match Only"
      }
    AppLanguage.JA ->
      when (this) {
        LyricoSaveStrategy.WRITE_TO_AUDIO_TAG -> "音声タグへ書き込む（推奨）"
        LyricoSaveStrategy.SAVE_SIDECAR_FILE -> "同ディレクトリに .ttml / .lrc 保存"
        LyricoSaveStrategy.APP_CACHE_ONLY -> "アプリ内部キャッシュのみ"
        LyricoSaveStrategy.MANUAL_ONLY -> "手動一致のみ"
      }
  }

fun LyricoSaveStrategy.localizedSub(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> subtitle
    AppLanguage.EN ->
      when (this) {
        LyricoSaveStrategy.WRITE_TO_AUDIO_TAG -> "Writes matched lyrics & artwork directly into FLAC/MP3/M4A metadata"
        LyricoSaveStrategy.SAVE_SIDECAR_FILE -> "Saves beside the audio file without modifying original audio bytes"
        LyricoSaveStrategy.APP_CACHE_ONLY -> "Leaves local music folder untouched; keeps cache inside Aura"
        LyricoSaveStrategy.MANUAL_ONLY -> "Reads local lyrics only on playback; fetches online only on manual request"
      }
    AppLanguage.JA ->
      when (this) {
        LyricoSaveStrategy.WRITE_TO_AUDIO_TAG -> "一致した歌詞とカバーをFLAC/MP3/M4Aタグへ直接書き込みます"
        LyricoSaveStrategy.SAVE_SIDECAR_FILE -> "音声ファイルを変更せず隣に外部ファイルとして保存します"
        LyricoSaveStrategy.APP_CACHE_ONLY -> "ローカル音楽フォルダを変更せず内部キャッシュに保持します"
        LyricoSaveStrategy.MANUAL_ONLY -> "再生時はローカルのみ参照し、手動検索時のみオンライン取得します"
      }
  }

fun TransitionMode.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        TransitionMode.AUTO_MIX -> "AI Auto Mix"
        TransitionMode.FIXED_CROSSFADE -> "Equal-Power Crossfade"
        TransitionMode.GAPLESS_CUT -> "Gapless Cut"
      }
    AppLanguage.JA ->
      when (this) {
        TransitionMode.AUTO_MIX -> "AI Auto Mix ミックス"
        TransitionMode.FIXED_CROSSFADE -> "等ラウドネスクロスフェード"
        TransitionMode.GAPLESS_CUT -> "ギャップレス再生"
      }
  }

fun TransitionMode.localizedDesc(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> description
    AppLanguage.EN ->
      when (this) {
        TransitionMode.AUTO_MIX -> "Beat phase sync, 250Hz HPF bass swap & smooth tempo recovery"
        TransitionMode.FIXED_CROSSFADE -> "Adjustable 1–12s equal-power smooth overlap transition"
        TransitionMode.GAPLESS_CUT -> "Bit-transparent seamless playback with zero overlap"
      }
    AppLanguage.JA ->
      when (this) {
        TransitionMode.AUTO_MIX -> "拍同期、250Hzバススワップ、自然なテンポ復帰を実行"
        TransitionMode.FIXED_CROSSFADE -> "1〜12秒で調整可能な滑らかなフェード切り替え"
        TransitionMode.GAPLESS_CUT -> "オーバーラップ無しのビットパーフェクト再生"
      }
  }

fun RepeatMode.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        RepeatMode.ALL -> "Repeat All"
        RepeatMode.ONE -> "Repeat One"
        RepeatMode.OFF -> "Sequential"
      }
    AppLanguage.JA ->
      when (this) {
        RepeatMode.ALL -> "全曲リピート"
        RepeatMode.ONE -> "1曲リピート"
        RepeatMode.OFF -> "順次再生"
      }
  }

fun BackgroundAnalysisStrategy.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        BackgroundAnalysisStrategy.QUEUE_PRIORITY -> "Queue Priority On-Demand"
        BackgroundAnalysisStrategy.CHARGING_ONLY -> "Queue While Charging"
        BackgroundAnalysisStrategy.MANUAL_ONLY -> "Manual Trigger Only"
      }
    AppLanguage.JA ->
      when (this) {
        BackgroundAnalysisStrategy.QUEUE_PRIORITY -> "再生キュー優先オンデマンド"
        BackgroundAnalysisStrategy.CHARGING_ONLY -> "充電中のみキューを解析"
        BackgroundAnalysisStrategy.MANUAL_ONLY -> "手動実行のみ"
      }
  }

fun BackgroundAnalysisStrategy.localizedSub(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> subtitle
    AppLanguage.EN ->
      when (this) {
        BackgroundAnalysisStrategy.QUEUE_PRIORITY -> "Analyzes only active and next 2 queued tracks to eliminate lag & battery drain"
        BackgroundAnalysisStrategy.CHARGING_ONLY -> "Analyzes the current track and next two while plugged in"
        BackgroundAnalysisStrategy.MANUAL_ONLY -> "Runs analysis only when you explicitly tap Analyze Now"
      }
    AppLanguage.JA ->
      when (this) {
        BackgroundAnalysisStrategy.QUEUE_PRIORITY -> "再生中と次の2曲のみを解析し負荷と発熱を抑えます"
        BackgroundAnalysisStrategy.CHARGING_ONLY -> "電源接続時のみ現在の曲と次の2曲を解析します"
        BackgroundAnalysisStrategy.MANUAL_ONLY -> "「今すぐ解析」を押した時のみ解析します"
      }
  }

fun LyricSourceType.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN ->
      when (this) {
        LyricSourceType.SIDECAR_TTML -> "外挂 .ttml"
        LyricSourceType.SIDECAR_LRC -> "外挂 .lrc / .elrc"
        LyricSourceType.EMBEDDED_TAG -> "音频内嵌标签"
        LyricSourceType.LYRICO_PLUGIN -> "Lyrico 插件匹配"
        LyricSourceType.APP_CACHE -> "本地缓存"
        LyricSourceType.BUILTIN_DEMO -> "内置歌词"
      }
    AppLanguage.EN ->
      when (this) {
        LyricSourceType.SIDECAR_TTML -> "Sidecar .ttml"
        LyricSourceType.SIDECAR_LRC -> "Sidecar .lrc / .elrc"
        LyricSourceType.EMBEDDED_TAG -> "Embedded Tag"
        LyricSourceType.LYRICO_PLUGIN -> "Lyrico Plugin"
        LyricSourceType.APP_CACHE -> "Local Cache"
        LyricSourceType.BUILTIN_DEMO -> "Built-in"
      }
    AppLanguage.JA ->
      when (this) {
        LyricSourceType.SIDECAR_TTML -> "外部 .ttml"
        LyricSourceType.SIDECAR_LRC -> "外部 .lrc / .elrc"
        LyricSourceType.EMBEDDED_TAG -> "埋込タグ"
        LyricSourceType.LYRICO_PLUGIN -> "Lyricoプラグイン"
        LyricSourceType.APP_CACHE -> "ローカルキャッシュ"
        LyricSourceType.BUILTIN_DEMO -> "内蔵"
      }
  }

fun LyricCharsetMode.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN ->
      when (this) {
        LyricCharsetMode.AUTO -> "自动识别 (UTF-8 / GB18030)"
        LyricCharsetMode.UTF_8 -> "强制 UTF-8"
        LyricCharsetMode.GB18030 -> "强制 GB18030"
        LyricCharsetMode.UTF_16 -> "强制 UTF-16"
      }
    AppLanguage.EN ->
      when (this) {
        LyricCharsetMode.AUTO -> "Auto Detect (UTF-8 / GB18030)"
        LyricCharsetMode.UTF_8 -> "Force UTF-8"
        LyricCharsetMode.GB18030 -> "Force GB18030"
        LyricCharsetMode.UTF_16 -> "Force UTF-16"
      }
    AppLanguage.JA ->
      when (this) {
        LyricCharsetMode.AUTO -> "自動検出 (UTF-8 / GB18030)"
        LyricCharsetMode.UTF_8 -> "UTF-8 固定"
        LyricCharsetMode.GB18030 -> "GB18030 固定"
        LyricCharsetMode.UTF_16 -> "UTF-16 固定"
      }
  }

fun LyricTextOrder.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN -> displayName
    AppLanguage.EN ->
      when (this) {
        LyricTextOrder.ORIGINAL_TRANSLIT_TRANSLATION -> "Original → Romaji → Translation"
        LyricTextOrder.ORIGINAL_TRANSLATION_TRANSLIT -> "Original → Translation → Romaji"
        LyricTextOrder.ORIGINAL_ONLY -> "Original Lyrics Only"
      }
    AppLanguage.JA ->
      when (this) {
        LyricTextOrder.ORIGINAL_TRANSLIT_TRANSLATION -> "原文 → ルビ/ローマ字 → 翻訳"
        LyricTextOrder.ORIGINAL_TRANSLATION_TRANSLIT -> "原文 → 翻訳 → ルビ/ローマ字"
        LyricTextOrder.ORIGINAL_ONLY -> "原文のみ表示"
      }
  }

fun AudioEqPreset.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN ->
      when (this) {
        AudioEqPreset.DEFAULT -> "默认"
        AudioEqPreset.LATE_NIGHT -> "深夜模式"
        AudioEqPreset.VOCAL_BOOST -> "人声增强"
        AudioEqPreset.BASS_BOOST -> "低音增强"
      }
    AppLanguage.EN ->
      when (this) {
        AudioEqPreset.DEFAULT -> "Default"
        AudioEqPreset.LATE_NIGHT -> "Late Night"
        AudioEqPreset.VOCAL_BOOST -> "Vocal Boost"
        AudioEqPreset.BASS_BOOST -> "Bass Boost"
      }
    AppLanguage.JA ->
      when (this) {
        AudioEqPreset.DEFAULT -> "標準"
        AudioEqPreset.LATE_NIGHT -> "深夜モード"
        AudioEqPreset.VOCAL_BOOST -> "ボーカル強調"
        AudioEqPreset.BASS_BOOST -> "低音強調"
      }
  }

fun PlaybackAudioQuality.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN ->
      when (this) {
        PlaybackAudioQuality.LOSSLESS_ALAC -> "无损 ALAC"
        PlaybackAudioQuality.DOLBY_ATMOS -> "空间音频"
        PlaybackAudioQuality.HIRES_LOSSLESS -> "高解析度无损"
      }
    AppLanguage.EN ->
      when (this) {
        PlaybackAudioQuality.LOSSLESS_ALAC -> "Lossless"
        PlaybackAudioQuality.DOLBY_ATMOS -> "Dolby Atmos"
        PlaybackAudioQuality.HIRES_LOSSLESS -> "Hi-Res Lossless"
      }
    AppLanguage.JA ->
      when (this) {
        PlaybackAudioQuality.LOSSLESS_ALAC -> "ロスレス"
        PlaybackAudioQuality.DOLBY_ATMOS -> "空間オーディオ"
        PlaybackAudioQuality.HIRES_LOSSLESS -> "ハイレゾロスレス"
      }
  }

fun LibrarySortOption.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN ->
      when (this) {
        LibrarySortOption.ADDED_AT_DESC -> "最近添加"
        LibrarySortOption.TITLE_ASC -> "歌名 A-Z"
        LibrarySortOption.ARTIST_ASC -> "艺人 A-Z"
        LibrarySortOption.ALBUM_ASC -> "专辑 A-Z"
        LibrarySortOption.DURATION_ASC -> "时长"
      }
    AppLanguage.EN ->
      when (this) {
        LibrarySortOption.ADDED_AT_DESC -> "Recent"
        LibrarySortOption.TITLE_ASC -> "Title A-Z"
        LibrarySortOption.ARTIST_ASC -> "Artist A-Z"
        LibrarySortOption.ALBUM_ASC -> "Album A-Z"
        LibrarySortOption.DURATION_ASC -> "Duration"
      }
    AppLanguage.JA ->
      when (this) {
        LibrarySortOption.ADDED_AT_DESC -> "追加順"
        LibrarySortOption.TITLE_ASC -> "曲名 A-Z"
        LibrarySortOption.ARTIST_ASC -> "アーティスト"
        LibrarySortOption.ALBUM_ASC -> "アルバム"
        LibrarySortOption.DURATION_ASC -> "再生時間"
      }
  }

fun AnimationQualityTier.localizedTitle(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN ->
      when (this) {
        AnimationQualityTier.AUTO -> "自动"
        AnimationQualityTier.HIGH -> "高画质"
        AnimationQualityTier.MEDIUM -> "均衡"
        AnimationQualityTier.LOW -> "省电流畅"
      }
    AppLanguage.EN ->
      when (this) {
        AnimationQualityTier.AUTO -> "Auto"
        AnimationQualityTier.HIGH -> "High"
        AnimationQualityTier.MEDIUM -> "Balanced"
        AnimationQualityTier.LOW -> "Battery Saver"
      }
    AppLanguage.JA ->
      when (this) {
        AnimationQualityTier.AUTO -> "自動"
        AnimationQualityTier.HIGH -> "高画質"
        AnimationQualityTier.MEDIUM -> "バランス"
        AnimationQualityTier.LOW -> "省電力"
      }
  }

fun AnimationQualityTier.localizedSub(s: AuraStrings): String =
  when (s.lang) {
    AppLanguage.ZH_CN ->
      when (this) {
        AnimationQualityTier.AUTO -> "根据设备性能与省电模式自动调节模糊与着色器分辨率"
        AnimationQualityTier.HIGH -> "完整歌词景深模糊与最高质量流光渲染"
        AnimationQualityTier.MEDIUM -> "适中模糊半径与降分辨率背景（推荐中端机）"
        AnimationQualityTier.LOW -> "关闭歌词动态模糊并降低流光帧率，极致流畅省电"
      }
    AppLanguage.EN ->
      when (this) {
        AnimationQualityTier.AUTO -> "Adapts blur depth & shader resolution to device & power mode"
        AnimationQualityTier.HIGH -> "Full lyric depth blur & crispest fluid shader quality"
        AnimationQualityTier.MEDIUM -> "Moderate blur depth & half-res mesh shader"
        AnimationQualityTier.LOW -> "Disables depth blur & reduces background shader load"
      }
    AppLanguage.JA ->
      when (this) {
        AnimationQualityTier.AUTO -> "端末性能と省電力モードに応じて品質を自動調整"
        AnimationQualityTier.HIGH -> "フル被写界深度ぼかし＆高品質シェーダー"
        AnimationQualityTier.MEDIUM -> "標準ぼかし＆軽量メッシュ解像度"
        AnimationQualityTier.LOW -> "動的ぼかしをオフにして消費電力を最小化"
      }
  }
