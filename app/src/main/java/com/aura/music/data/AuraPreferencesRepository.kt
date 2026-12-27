package com.aura.music.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aura.audio.TransitionMode
import com.aura.automix.BackgroundAnalysisStrategy
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.plugin.LyricoSaveStrategy
import com.aura.taglib.SmartArtistSplitter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_prefs")

enum class AppLanguage(val code: String, val nativeName: String) {
  ZH_CN("zh", "简体中文"),
  EN("en", "English"),
  JA("ja", "日本語"),
}

enum class AccentChoice { BLUE, RED, ARTWORK, CUSTOM }

enum class AppearanceMode(val displayName: String, val subtitle: String) {
  OBSIDIAN_DARK("黑曜石深色玻璃", "深邃 OLED 暗场搭配高光折射边框"),
  FOLLOW_SYSTEM("跟随系统外观", "自动在深色与浅色液态玻璃间切换"),
  FROSTED_LIGHT("冰霜日光浅色", "通透浅色磨砂玻璃搭配深色高对比排版"),
}

enum class LyricoUiStyle(val displayName: String) {
  MIUIX("Miuix 圆润卡片风"),
  SALT_UI("SaltUI 极简列表风"),
}

enum class HalcyonCoverStyle(val displayName: String) {
  ROUNDED_SQUARE("经典圆角封面"),
  IMMERSIVE_LARGE("iOS 27 沉浸大图"),
}

enum class PreferredLyricFormat(val formatKey: String, val displayName: String, val subtitle: String) {
  TTML("ttml", "TTML 逐字歌词 (默认首选)", "优先检索 AMLL TTML 逐字精准时间轴，缺失时回退 YRC / LRC"),
  YRC_ELRC("yrc", "YRC / ELRC 逐字卡拉OK", "优先匹配网易云 YRC 或增强 ELRC 逐字歌词"),
  LRC("lrc", "标准 LRC 逐行歌词", "通用轻量逐行歌词，兼容性最高"),
  AUTO("auto", "插件智能自动排序", "按启用插件的默认顺序返回最佳歌词"),
}

enum class AiProtocol(val displayName: String) {
  OPENAI_COMPATIBLE("OpenAI 兼容协议 (/v1/chat/completions)"),
  ANTHROPIC("Anthropic Claude (/v1/messages)"),
  GEMINI("Google Gemini (/v1beta/models)"),
}

enum class AiPresetType(
  val id: String,
  val displayName: String,
  val defaultBaseUrl: String,
  val defaultModel: String,
  val protocol: AiProtocol,
) {
  OPENAI(
    id = "preset_openai",
    displayName = "OpenAI",
    defaultBaseUrl = "https://api.openai.com/v1",
    defaultModel = "gpt-4o-mini",
    protocol = AiProtocol.OPENAI_COMPATIBLE,
  ),
  CLAUDE(
    id = "preset_claude",
    displayName = "Claude",
    defaultBaseUrl = "https://api.anthropic.com/v1",
    defaultModel = "claude-3-5-haiku-latest",
    protocol = AiProtocol.ANTHROPIC,
  ),
  GEMINI(
    id = "preset_gemini",
    displayName = "Gemini",
    defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
    defaultModel = "gemini-2.5-flash",
    protocol = AiProtocol.GEMINI,
  ),
  DEEPSEEK(
    id = "preset_deepseek",
    displayName = "DeepSeek",
    defaultBaseUrl = "https://api.deepseek.com/v1",
    defaultModel = "deepseek-chat",
    protocol = AiProtocol.OPENAI_COMPATIBLE,
  ),
  CUSTOM(
    id = "preset_custom",
    displayName = "自定义 OpenAI 兼容",
    defaultBaseUrl = "https://api.openai.com/v1",
    defaultModel = "",
    protocol = AiProtocol.OPENAI_COMPATIBLE,
  ),
}

enum class TranslationStrategy(val displayName: String, val subtitle: String) {
  AI_FIRST_FALLBACK_LOCAL("AI 大模型优先 · 离线机翻兜底", "优先调用已配置 AI 接口精准意译，未配置或离线时自动切换本地离线翻译包"),
  LOCAL_ONLY("仅本地离线机翻", "完全离线运行已下载的端侧翻译包，不消耗 API 额度"),
}

@Serializable
data class AiProviderProfile(
  val id: String,
  val name: String,
  val presetType: AiPresetType = AiPresetType.CUSTOM,
  val protocol: AiProtocol = AiProtocol.OPENAI_COMPATIBLE,
  val baseUrl: String,
  val apiKey: String = "",
  val selectedModel: String = "",
  val fetchedModels: List<String> = emptyList(),
)

object DefaultAiPresets {
  fun createDefaultProfiles(): List<AiProviderProfile> =
    listOf(
      AiProviderProfile(
        id = AiPresetType.OPENAI.id,
        name = "OpenAI",
        presetType = AiPresetType.OPENAI,
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = AiPresetType.OPENAI.defaultBaseUrl,
        selectedModel = AiPresetType.OPENAI.defaultModel,
        fetchedModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini"),
      ),
      AiProviderProfile(
        id = AiPresetType.CLAUDE.id,
        name = "Claude (Anthropic)",
        presetType = AiPresetType.CLAUDE,
        protocol = AiProtocol.ANTHROPIC,
        baseUrl = AiPresetType.CLAUDE.defaultBaseUrl,
        selectedModel = AiPresetType.CLAUDE.defaultModel,
        fetchedModels = listOf("claude-3-5-haiku-latest", "claude-sonnet-4-20250514", "claude-3-7-sonnet-latest"),
      ),
      AiProviderProfile(
        id = AiPresetType.GEMINI.id,
        name = "Gemini",
        presetType = AiPresetType.GEMINI,
        protocol = AiProtocol.GEMINI,
        baseUrl = AiPresetType.GEMINI.defaultBaseUrl,
        selectedModel = AiPresetType.GEMINI.defaultModel,
        fetchedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash"),
      ),
      AiProviderProfile(
        id = AiPresetType.DEEPSEEK.id,
        name = "DeepSeek",
        presetType = AiPresetType.DEEPSEEK,
        protocol = AiProtocol.OPENAI_COMPATIBLE,
        baseUrl = AiPresetType.DEEPSEEK.defaultBaseUrl,
        selectedModel = AiPresetType.DEEPSEEK.defaultModel,
        fetchedModels = listOf("deepseek-chat", "deepseek-reasoner"),
      ),
    )
}

enum class AnimationQualityTier {
  AUTO,
  HIGH,
  MEDIUM,
  LOW,
}

@Serializable
data class AuraSettingsState(
  val onboardingCompleted: Boolean = false,
  val appLanguage: AppLanguage = AppLanguage.ZH_CN,
  val appearanceMode: AppearanceMode = AppearanceMode.OBSIDIAN_DARK,
  val musicFolderUris: List<String> = emptyList(),
  val artistDelimiters: List<String> = SmartArtistSplitter.defaultDelimiters,
  val artistAliases: Map<String,String> = emptyMap(),
  val artistWhitelist: List<String> = SmartArtistSplitter.defaultWhitelist.toList(),
  val lyricoSaveStrategy: LyricoSaveStrategy = LyricoSaveStrategy.WRITE_TO_AUDIO_TAG,
  val lyricoPreferredFormat: PreferredLyricFormat = PreferredLyricFormat.TTML,
  val lyricoAutoFetchCover: Boolean = true,
  val lyricoMinMatchScore: Int = 45,
  val lyricoUiStyle: LyricoUiStyle = LyricoUiStyle.MIUIX,
  val transitionMode: TransitionMode = TransitionMode.AUTO_MIX,
  val mixEnabled:Boolean = true,
  val mixStretch:Int = 4,
  val mixMin:Int = 3,
  val mixMax:Int = 12,
  val crossfadeSeconds: Int = 6,
  val protectSameAlbumGapless: Boolean = true,
  val backgroundAnalysisStrategy: BackgroundAnalysisStrategy = BackgroundAnalysisStrategy.QUEUE_PRIORITY,
  val coverStyle: HalcyonCoverStyle = HalcyonCoverStyle.IMMERSIVE_LARGE,
  val artworkChoices: Map<String,String> = emptyMap(),
  val autoAnimatedArtwork: Boolean = true,
  val accentChoice: AccentChoice = AccentChoice.BLUE,
  val customRgb: Int = 0x007AFF,
  val appFont: String = "system",
  val glassLevel: Float = 0.5f,
  val reduceTransparency: Boolean = false,
  val reduceMotion: Boolean = false,
  val swipeMiniTracks: Boolean = true,
  val doubleTapFavoriteEnabled: Boolean = true,
  val hapticsEnabled:Boolean = true,
  val dynamicAlbumTheme: Boolean = false,
  val lyricConfig: LyricCustomizationConfig = LyricCustomizationConfig(),
  val aiProfiles: List<AiProviderProfile> = DefaultAiPresets.createDefaultProfiles(),
  val activeAiProfileId: String = AiPresetType.DEEPSEEK.id,
  val translationStrategy: TranslationStrategy = TranslationStrategy.AI_FIRST_FALLBACK_LOCAL,
  val translationTargetLanguage: AppLanguage = AppLanguage.ZH_CN,
  val audioEqPreset: com.aura.audio.AudioEqPreset = com.aura.audio.AudioEqPreset.DEFAULT,
  val playbackAudioQuality: com.aura.audio.PlaybackAudioQuality = com.aura.audio.PlaybackAudioQuality.LOSSLESS_ALAC,
  val animationQualityTier: AnimationQualityTier = AnimationQualityTier.AUTO,
  val aiChatPrivacyConfirmed: Boolean = false,
  val commentDebugLogging: Boolean = false,
  val lastMediaStoreGen: Long = 0L,
  val lastMediaStoreScanSec: Long = 0L,
) {
  val activeAiProfile: AiProviderProfile?
    get() = aiProfiles.firstOrNull { it.id == activeAiProfileId } ?: aiProfiles.firstOrNull()
}

enum class ResettablePanel(val id:String) { APPEARANCE("appearance"), LANGUAGE("language"), LYRICS("lyrics") }

class AuraPreferencesRepository(private val context: Context) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  private val playLogKey = stringPreferencesKey("browser_recent_plays")
  private fun decodeIds(raw: String?): List<String> = runCatching {
    json.decodeFromString<List<String>>(raw ?: "[]").take(200)
  }.getOrDefault(emptyList())
  private val searchKey = stringPreferencesKey("browser_search_log")
  val searchLog = context.auraDataStore.data.map { decodeIds(it[searchKey]).take(12) }
  suspend fun recordSearch(term:String) {
    if(term.isBlank()) return
    context.auraDataStore.edit { it[searchKey] = json.encodeToString((listOf(term.trim().take(200))+decodeIds(it[searchKey])).distinct().take(12)) }
  }
  val playLog: Flow<List<String>> = context.auraDataStore.data.map { decodeIds(it[playLogKey]) }
  suspend fun recordPlay(id: String) {
    context.auraDataStore.edit { it[playLogKey] = json.encodeToString((listOf(id) + decodeIds(it[playLogKey])).take(200)) }
  }

  private object Keys {
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
    val FOLDER_URIS_JSON = stringPreferencesKey("folder_uris_json")
    val ARTIST_DELIMITERS_JSON = stringPreferencesKey("artist_delimiters_json")
    val ARTIST_ALIASES_JSON = stringPreferencesKey("artist_aliases_json")
    val ARTIST_WHITELIST_JSON = stringPreferencesKey("artist_whitelist_json")
    val LYRICO_SAVE_STRATEGY = stringPreferencesKey("lyrico_save_strategy")
    val LYRICO_PREFERRED_FORMAT = stringPreferencesKey("lyrico_preferred_format")
    val LYRICO_AUTO_COVER = booleanPreferencesKey("lyrico_auto_cover")
    val LYRICO_MIN_SCORE = intPreferencesKey("lyrico_min_score")
    val LYRICO_UI_STYLE = stringPreferencesKey("lyrico_ui_style")
    val TRANSITION_MODE = stringPreferencesKey("transition_mode")
    val MIX_ENABLED=booleanPreferencesKey("mix_on")
    val MIX_STRETCH=intPreferencesKey("mix_stretch")
    val MIX_MIN=intPreferencesKey("mix_min")
    val MIX_MAX=intPreferencesKey("mix_max")
    val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
    val PROTECT_SAME_ALBUM = booleanPreferencesKey("protect_same_album")
    val ANALYSIS_STRATEGY = stringPreferencesKey("background_analysis_strategy")
    val COVER_STYLE = stringPreferencesKey("halcyon_cover_style")
    val ARTWORK_CHOICES = stringPreferencesKey("album_artwork_choices")
    val AUTO_ANIMATED_ARTWORK = booleanPreferencesKey("auto_animated_artwork")
    val ACCENT = stringPreferencesKey("accent_choice")
    val CUSTOM_RGB = intPreferencesKey("custom_rgb")
    val APP_FONT = stringPreferencesKey("app_font_family")
    val GLASS = androidx.datastore.preferences.core.floatPreferencesKey("glass_level")
    val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
    val HAPTICS = booleanPreferencesKey("ui_haptics_enabled")
    val MINI_SWIPE = booleanPreferencesKey("mini_player_track_swipe")
    val DOUBLE_TAP_FAVORITE = booleanPreferencesKey("double_tap_favorite")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    val DYNAMIC_ALBUM_THEME = booleanPreferencesKey("dynamic_album_theme")
    val LYRIC_CONFIG_JSON = stringPreferencesKey("lyric_config_json")
    val AI_PROFILES_JSON = stringPreferencesKey("ai_profiles_json")
    val ACTIVE_AI_PROFILE_ID = stringPreferencesKey("active_ai_profile_id")
    val TRANSLATION_STRATEGY = stringPreferencesKey("translation_strategy")
    val TRANSLATION_TARGET_LANG = stringPreferencesKey("translation_target_lang")
    val AUDIO_EQ_PRESET = stringPreferencesKey("audio_eq_preset")
    val PLAYBACK_AUDIO_QUALITY = stringPreferencesKey("playback_audio_quality")
    val ANIMATION_QUALITY_TIER = stringPreferencesKey("animation_quality_tier")
    val AI_CHAT_PRIVACY_CONFIRMED = booleanPreferencesKey("ai_chat_privacy_confirmed")
    val COMMENT_DEBUG_LOGGING = booleanPreferencesKey("comment_debug_logging")
    val LAST_MEDIASTORE_GEN = longPreferencesKey("last_mediastore_gen")
    val LAST_MEDIASTORE_SCAN_SEC = longPreferencesKey("last_mediastore_scan_sec")
  }

  /** Remove only defaults owned by this panel. Never clear credentials, per-track overrides or library state. */
  suspend fun resetPanel(panel:ResettablePanel) {
    val keys:List<Preferences.Key<*>> = when(panel) {
      ResettablePanel.APPEARANCE -> listOf(Keys.APP_FONT,Keys.APPEARANCE_MODE,Keys.ACCENT,Keys.CUSTOM_RGB,Keys.DYNAMIC_ALBUM_THEME,
        Keys.GLASS,Keys.REDUCE_TRANSPARENCY,Keys.REDUCE_MOTION,Keys.HAPTICS,Keys.ANIMATION_QUALITY_TIER,Keys.COVER_STYLE,Keys.AUTO_ANIMATED_ARTWORK)
      ResettablePanel.LANGUAGE -> listOf(Keys.APP_LANGUAGE)
      ResettablePanel.LYRICS -> listOf(Keys.LYRIC_CONFIG_JSON, Keys.LYRICO_SAVE_STRATEGY)
    }
    context.auraDataStore.edit { prefs -> keys.forEach { prefs.remove(it) } }
  }

  val settingsFlow: Flow<AuraSettingsState> =
    context.auraDataStore.data.map { prefs ->
      val appLanguage =
        runCatching {
          AppLanguage.valueOf(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.ZH_CN.name)
        }.getOrDefault(AppLanguage.ZH_CN)

      val appearance =
        runCatching {
          AppearanceMode.valueOf(prefs[Keys.APPEARANCE_MODE] ?: AppearanceMode.OBSIDIAN_DARK.name)
        }.getOrDefault(AppearanceMode.OBSIDIAN_DARK)

      val folders =
        prefs[Keys.FOLDER_URIS_JSON]?.let {
          runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: emptyList()

      val delims =
        prefs[Keys.ARTIST_DELIMITERS_JSON]?.let {
          runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: SmartArtistSplitter.defaultDelimiters

      val whitelist =
        prefs[Keys.ARTIST_WHITELIST_JSON]?.let {
          runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: SmartArtistSplitter.defaultWhitelist.toList()

      val saveStrategy =
        runCatching {
          LyricoSaveStrategy.valueOf(
            prefs[Keys.LYRICO_SAVE_STRATEGY] ?: LyricoSaveStrategy.WRITE_TO_AUDIO_TAG.name
          )
        }.getOrDefault(LyricoSaveStrategy.WRITE_TO_AUDIO_TAG)

      val preferredFormat =
        runCatching {
          PreferredLyricFormat.valueOf(
            prefs[Keys.LYRICO_PREFERRED_FORMAT] ?: PreferredLyricFormat.TTML.name
          )
        }.getOrDefault(PreferredLyricFormat.TTML)

      val transitionMode =
        runCatching {
          TransitionMode.valueOf(prefs[Keys.TRANSITION_MODE] ?: TransitionMode.AUTO_MIX.name)
        }.getOrDefault(TransitionMode.AUTO_MIX)

      val analysisStrategy =
        runCatching {
          BackgroundAnalysisStrategy.valueOf(
            prefs[Keys.ANALYSIS_STRATEGY] ?: BackgroundAnalysisStrategy.QUEUE_PRIORITY.name
          )
        }.getOrDefault(BackgroundAnalysisStrategy.QUEUE_PRIORITY)

      val coverStyle =
        runCatching {
          HalcyonCoverStyle.valueOf(prefs[Keys.COVER_STYLE] ?: HalcyonCoverStyle.IMMERSIVE_LARGE.name)
        }.getOrDefault(HalcyonCoverStyle.IMMERSIVE_LARGE)

      val lyricConfig =
        prefs[Keys.LYRIC_CONFIG_JSON]?.let {
          runCatching { json.decodeFromString<LyricCustomizationConfig>(it) }.getOrNull()
        } ?: LyricCustomizationConfig()

      val storedProfiles =
        prefs[Keys.AI_PROFILES_JSON]?.let {
          runCatching { json.decodeFromString<List<AiProviderProfile>>(it) }.getOrNull()
        }
      val aiProfiles =
        if (storedProfiles.isNullOrEmpty()) {
          DefaultAiPresets.createDefaultProfiles()
        } else {
          // Ensure all 4 built-in presets always exist while keeping user edits and custom profiles
          val existingIds = storedProfiles.map { it.id }.toSet()
          val defaults = DefaultAiPresets.createDefaultProfiles().filterNot { it.id in existingIds }
          storedProfiles + defaults
        }

      val activeAiId = prefs[Keys.ACTIVE_AI_PROFILE_ID] ?: AiPresetType.DEEPSEEK.id

      val translationStrategy =
        runCatching {
          TranslationStrategy.valueOf(
            prefs[Keys.TRANSLATION_STRATEGY] ?: TranslationStrategy.AI_FIRST_FALLBACK_LOCAL.name
          )
        }.getOrDefault(TranslationStrategy.AI_FIRST_FALLBACK_LOCAL)

      val translationTarget =
        runCatching {
          AppLanguage.valueOf(prefs[Keys.TRANSLATION_TARGET_LANG] ?: appLanguage.name)
        }.getOrDefault(appLanguage)

      val lyricoUiStyle =
        runCatching {
          LyricoUiStyle.valueOf(prefs[Keys.LYRICO_UI_STYLE] ?: LyricoUiStyle.MIUIX.name)
        }.getOrDefault(LyricoUiStyle.MIUIX)

      val eqPreset =
        runCatching {
          com.aura.audio.AudioEqPreset.valueOf(prefs[Keys.AUDIO_EQ_PRESET] ?: com.aura.audio.AudioEqPreset.DEFAULT.name)
        }.getOrDefault(com.aura.audio.AudioEqPreset.DEFAULT)

      val playbackQuality =
        runCatching {
          com.aura.audio.PlaybackAudioQuality.valueOf(prefs[Keys.PLAYBACK_AUDIO_QUALITY] ?: com.aura.audio.PlaybackAudioQuality.LOSSLESS_ALAC.name)
        }.getOrDefault(com.aura.audio.PlaybackAudioQuality.LOSSLESS_ALAC)

      val animationQualityTier =
        runCatching {
          AnimationQualityTier.valueOf(prefs[Keys.ANIMATION_QUALITY_TIER] ?: AnimationQualityTier.AUTO.name)
        }.getOrDefault(AnimationQualityTier.AUTO)

      AuraSettingsState(
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        appLanguage = appLanguage,
        appearanceMode = appearance,
        musicFolderUris = folders,
        artistDelimiters = delims,
        artistWhitelist = whitelist,
        artistAliases = prefs[Keys.ARTIST_ALIASES_JSON]?.let { runCatching { json.decodeFromString<Map<String,String>>(it) }.getOrNull() }.orEmpty(),
        lyricoSaveStrategy = saveStrategy,
        lyricoPreferredFormat = preferredFormat,
        lyricoAutoFetchCover = prefs[Keys.LYRICO_AUTO_COVER] ?: true,
        lyricoMinMatchScore = prefs[Keys.LYRICO_MIN_SCORE] ?: 45,
        lyricoUiStyle = lyricoUiStyle,
        transitionMode = transitionMode,
        mixEnabled=prefs[Keys.MIX_ENABLED] ?: true,
        mixStretch=(prefs[Keys.MIX_STRETCH] ?: 4).coerceIn(0,4),
        mixMin=(prefs[Keys.MIX_MIN] ?: 3).coerceIn(3,12),
        mixMax=(prefs[Keys.MIX_MAX] ?: 12).coerceIn(3,12),
        crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 6,
        protectSameAlbumGapless = prefs[Keys.PROTECT_SAME_ALBUM] ?: true,
        backgroundAnalysisStrategy = analysisStrategy,
        coverStyle = coverStyle,
        artworkChoices = decodeChoices(prefs[Keys.ARTWORK_CHOICES]),
        autoAnimatedArtwork = prefs[Keys.AUTO_ANIMATED_ARTWORK] ?: true,
        accentChoice = AccentChoice.entries.firstOrNull { it.name == prefs[Keys.ACCENT] }
          ?: if (prefs[Keys.DYNAMIC_ALBUM_THEME] == true) AccentChoice.ARTWORK else AccentChoice.BLUE,
        customRgb = (prefs[Keys.CUSTOM_RGB] ?: 0x007AFF) and 0xffffff,
        appFont = prefs[Keys.APP_FONT] ?: "system",
        glassLevel = com.aura.liquidglass.glassLevel(prefs[Keys.GLASS] ?: 0.5f),
        reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
        hapticsEnabled=prefs[Keys.HAPTICS] ?: true,
        swipeMiniTracks = prefs[Keys.MINI_SWIPE] ?: true,
        doubleTapFavoriteEnabled = prefs[Keys.DOUBLE_TAP_FAVORITE] ?: true,
        reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
        dynamicAlbumTheme = prefs[Keys.DYNAMIC_ALBUM_THEME] ?: false,
        lyricConfig = lyricConfig,
        aiProfiles = aiProfiles,
        activeAiProfileId = activeAiId,
        translationStrategy = translationStrategy,
        translationTargetLanguage = translationTarget,
        audioEqPreset = eqPreset,
        playbackAudioQuality = playbackQuality,
        animationQualityTier = animationQualityTier,
        aiChatPrivacyConfirmed = prefs[Keys.AI_CHAT_PRIVACY_CONFIRMED] ?: false,
        commentDebugLogging = prefs[Keys.COMMENT_DEBUG_LOGGING] ?: false,
        lastMediaStoreGen = prefs[Keys.LAST_MEDIASTORE_GEN] ?: 0L,
        lastMediaStoreScanSec = prefs[Keys.LAST_MEDIASTORE_SCAN_SEC] ?: 0L,
      )
    }

  suspend fun completeOnboarding(
    appearanceMode: AppearanceMode,
    saveStrategy: LyricoSaveStrategy,
    transitionMode: TransitionMode,
    appLanguage: AppLanguage = AppLanguage.ZH_CN,
  ) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.APP_LANGUAGE] = appLanguage.name
      prefs[Keys.TRANSLATION_TARGET_LANG] = appLanguage.name
      prefs[Keys.APPEARANCE_MODE] = appearanceMode.name
      prefs[Keys.LYRICO_SAVE_STRATEGY] = saveStrategy.name
      prefs[Keys.TRANSITION_MODE] = transitionMode.name
      prefs[Keys.ONBOARDING_COMPLETED] = true
    }
  }

  suspend fun setAppLanguage(language: AppLanguage) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.APP_LANGUAGE] = language.name
      prefs[Keys.TRANSLATION_TARGET_LANG] = language.name
    }
  }

  suspend fun setAppearanceMode(mode: AppearanceMode) {
    context.auraDataStore.edit { it[Keys.APPEARANCE_MODE] = mode.name }
  }

  suspend fun addFolderUri(uriString: String) {
    context.auraDataStore.edit { prefs ->
      val current =
        prefs[Keys.FOLDER_URIS_JSON]?.let {
          runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: emptyList()
      if (!current.contains(uriString)) {
        prefs[Keys.FOLDER_URIS_JSON] = json.encodeToString(current + uriString)
      }
    }
  }

  suspend fun removeFolderUri(uriString: String) {
    context.auraDataStore.edit { prefs ->
      val current =
        prefs[Keys.FOLDER_URIS_JSON]?.let {
          runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        } ?: emptyList()
      prefs[Keys.FOLDER_URIS_JSON] = json.encodeToString(current.filterNot { it == uriString })
    }
  }

  suspend fun updateArtistRules(delimiters: List<String>, whitelist: List<String>, aliases: Map<String,String>) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.ARTIST_ALIASES_JSON] = json.encodeToString(aliases)
      prefs[Keys.ARTIST_DELIMITERS_JSON] = json.encodeToString(delimiters)
      prefs[Keys.ARTIST_WHITELIST_JSON] = json.encodeToString(whitelist)
    }
  }

  suspend fun setLyricoSaveStrategy(strategy: LyricoSaveStrategy) {
    context.auraDataStore.edit { it[Keys.LYRICO_SAVE_STRATEGY] = strategy.name }
  }

  suspend fun setPreferredLyricFormat(format: PreferredLyricFormat) {
    context.auraDataStore.edit { it[Keys.LYRICO_PREFERRED_FORMAT] = format.name }
  }

  suspend fun setLyricoMatchPreferences(autoFetchCover: Boolean, minMatchScore: Int) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.LYRICO_AUTO_COVER] = autoFetchCover
      prefs[Keys.LYRICO_MIN_SCORE] = minMatchScore.coerceIn(0, 90)
    }
  }

  suspend fun setLyricoUiStyle(style: LyricoUiStyle) {
    context.auraDataStore.edit { it[Keys.LYRICO_UI_STYLE] = style.name }
  }

  suspend fun setAudioEqPreset(preset: com.aura.audio.AudioEqPreset) {
    context.auraDataStore.edit { it[Keys.AUDIO_EQ_PRESET] = preset.name }
  }

  suspend fun setPlaybackAudioQuality(quality: com.aura.audio.PlaybackAudioQuality) {
    context.auraDataStore.edit { it[Keys.PLAYBACK_AUDIO_QUALITY] = quality.name }
  }

  suspend fun setMixLimits(enabled:Boolean,stretch:Int,min:Int,max:Int) {
    context.auraDataStore.edit { it[Keys.MIX_ENABLED]=enabled; it[Keys.MIX_STRETCH]=stretch.coerceIn(0,4)
      it[Keys.MIX_MIN]=min.coerceIn(3,12); it[Keys.MIX_MAX]=max.coerceIn(min.coerceIn(3,12),12) }
  }
  suspend fun setTransitionSettings(mode: TransitionMode, crossfadeSeconds: Int, protectSameAlbum: Boolean) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.TRANSITION_MODE] = mode.name
      prefs[Keys.CROSSFADE_SECONDS] = crossfadeSeconds.coerceIn(1, 12)
      prefs[Keys.PROTECT_SAME_ALBUM] = protectSameAlbum
    }
  }

  suspend fun setBackgroundAnalysisStrategy(strategy: BackgroundAnalysisStrategy) {
    context.auraDataStore.edit { it[Keys.ANALYSIS_STRATEGY] = strategy.name }
  }

  suspend fun setCoverStyle(style: HalcyonCoverStyle) {
    context.auraDataStore.edit { it[Keys.COVER_STYLE] = style.name }
  }

  suspend fun updateLyricConfig(config: LyricCustomizationConfig) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.LYRIC_CONFIG_JSON] = json.encodeToString(config)
    }
  }

  private fun decodeChoices(raw: String?): Map<String,String> = runCatching {
    kotlinx.serialization.json.Json.decodeFromString<Map<String,String>>(raw ?: "{}")
  }.getOrDefault(emptyMap())

  suspend fun chooseArtwork(albumKey: String, choice: String?) {
    require(choice == null || choice == "static" || (choice.startsWith("https://") && choice.length <= 8192))
    context.auraDataStore.edit { prefs ->
      val choices = decodeChoices(prefs[Keys.ARTWORK_CHOICES]).toMutableMap()
      if (choice == null) choices.remove(albumKey) else choices[albumKey] = choice
      prefs[Keys.ARTWORK_CHOICES] = kotlinx.serialization.json.Json.encodeToString(choices.toMap())
    }
  }

  suspend fun setAutoAnimatedArtwork(enabled: Boolean) {
    context.auraDataStore.edit { it[Keys.AUTO_ANIMATED_ARTWORK] = enabled }
  }

  suspend fun setAccent(choice: AccentChoice) {
    context.auraDataStore.edit { it[Keys.ACCENT] = choice.name; it[Keys.DYNAMIC_ALBUM_THEME] = choice == AccentChoice.ARTWORK }
  }
  suspend fun setCustomRgb(rgb: Int) { context.auraDataStore.edit { it[Keys.CUSTOM_RGB] = rgb and 0xffffff } }
  suspend fun setAppFont(id:String) { if(id.length in 1..1024) context.auraDataStore.edit { it[Keys.APP_FONT]=id } }
  suspend fun setGlassLevel(level: Float) { context.auraDataStore.edit { it[Keys.GLASS] = com.aura.liquidglass.glassLevel(level) } }
  suspend fun setReduceTransparency(value: Boolean) { context.auraDataStore.edit { it[Keys.REDUCE_TRANSPARENCY] = value } }
  suspend fun setHaptics(value:Boolean){context.auraDataStore.edit { it[Keys.HAPTICS]=value }}
  suspend fun setMiniSwipe(value:Boolean) { context.auraDataStore.edit { it[Keys.MINI_SWIPE]=value } }
  suspend fun setDoubleTapFavorite(value:Boolean) { context.auraDataStore.edit { it[Keys.DOUBLE_TAP_FAVORITE]=value } }
  suspend fun setReduceMotion(value: Boolean) { context.auraDataStore.edit { it[Keys.REDUCE_MOTION] = value } }

  suspend fun setDynamicAlbumTheme(enabled: Boolean) {
    context.auraDataStore.edit { it[Keys.DYNAMIC_ALBUM_THEME] = enabled }
  }

  suspend fun upsertAiProfile(profile: AiProviderProfile, setActive: Boolean = true) {
    context.auraDataStore.edit { prefs ->
      val current =
        prefs[Keys.AI_PROFILES_JSON]?.let {
          runCatching { json.decodeFromString<List<AiProviderProfile>>(it) }.getOrNull()
        } ?: DefaultAiPresets.createDefaultProfiles()
      val next =
        if (current.any { it.id == profile.id }) {
          current.map { if (it.id == profile.id) profile else it }
        } else {
          current + profile
        }
      prefs[Keys.AI_PROFILES_JSON] = json.encodeToString(next)
      if (setActive) {
        prefs[Keys.ACTIVE_AI_PROFILE_ID] = profile.id
      }
    }
  }

  suspend fun setActiveAiProfile(profileId: String) {
    context.auraDataStore.edit { it[Keys.ACTIVE_AI_PROFILE_ID] = profileId }
  }

  suspend fun deleteCustomAiProfile(profileId: String) {
    context.auraDataStore.edit { prefs ->
      val current =
        prefs[Keys.AI_PROFILES_JSON]?.let {
          runCatching { json.decodeFromString<List<AiProviderProfile>>(it) }.getOrNull()
        } ?: DefaultAiPresets.createDefaultProfiles()
      val next = current.filterNot { it.id == profileId && it.presetType == AiPresetType.CUSTOM }
      prefs[Keys.AI_PROFILES_JSON] = json.encodeToString(next)
      if (prefs[Keys.ACTIVE_AI_PROFILE_ID] == profileId) {
        prefs[Keys.ACTIVE_AI_PROFILE_ID] = next.firstOrNull()?.id ?: AiPresetType.DEEPSEEK.id
      }
    }
  }

  suspend fun setTranslationPreferences(strategy: TranslationStrategy, targetLanguage: AppLanguage) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.TRANSLATION_STRATEGY] = strategy.name
      prefs[Keys.TRANSLATION_TARGET_LANG] = targetLanguage.name
    }
  }

  suspend fun setAnimationQualityTier(tier: AnimationQualityTier) {
    context.auraDataStore.edit { it[Keys.ANIMATION_QUALITY_TIER] = tier.name }
  }

  suspend fun setAiChatPrivacyConfirmed(confirmed: Boolean) {
    context.auraDataStore.edit { it[Keys.AI_CHAT_PRIVACY_CONFIRMED] = confirmed }
  }

  suspend fun setCommentDebugLogging(enabled: Boolean) {
    context.auraDataStore.edit { it[Keys.COMMENT_DEBUG_LOGGING] = enabled }
  }

  suspend fun updateMediaStoreWatermark(generation: Long, scanTimestampSec: Long) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.LAST_MEDIASTORE_GEN] = generation.coerceAtLeast(0L)
      prefs[Keys.LAST_MEDIASTORE_SCAN_SEC] = scanTimestampSec.coerceAtLeast(0L)
    }
  }
}
