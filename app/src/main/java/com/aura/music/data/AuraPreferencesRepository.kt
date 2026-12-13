package com.aura.music.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aura.audio.TransitionMode
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.plugin.LyricoSaveStrategy
import com.aura.taglib.SmartArtistSplitter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_prefs")

enum class AppearanceMode(val displayName: String, val subtitle: String) {
  OBSIDIAN_DARK("黑曜石深色玻璃", "深邃 OLED 暗场搭配高光折射边框"),
  FOLLOW_SYSTEM("跟随系统外观", "自动在深色与浅色液态玻璃间切换"),
  FROSTED_LIGHT("冰霜日光浅色", "通透浅色磨砂玻璃搭配深色高对比排版"),
}

@Serializable
data class AuraSettingsState(
  val onboardingCompleted: Boolean = false,
  val appearanceMode: AppearanceMode = AppearanceMode.OBSIDIAN_DARK,
  val musicFolderUris: List<String> = emptyList(),
  val artistDelimiters: List<String> = SmartArtistSplitter.defaultDelimiters,
  val artistWhitelist: List<String> = SmartArtistSplitter.defaultWhitelist.toList(),
  val lyricoSaveStrategy: LyricoSaveStrategy = LyricoSaveStrategy.WRITE_TO_AUDIO_TAG,
  val transitionMode: TransitionMode = TransitionMode.AUTO_MIX,
  val crossfadeSeconds: Int = 6,
  val protectSameAlbumGapless: Boolean = true,
  val autoAnimatedArtwork: Boolean = true,
  val dynamicAlbumTheme: Boolean = true,
  val lyricConfig: LyricCustomizationConfig = LyricCustomizationConfig(),
)

class AuraPreferencesRepository(private val context: Context) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  private object Keys {
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
    val FOLDER_URIS_JSON = stringPreferencesKey("folder_uris_json")
    val ARTIST_DELIMITERS_JSON = stringPreferencesKey("artist_delimiters_json")
    val ARTIST_WHITELIST_JSON = stringPreferencesKey("artist_whitelist_json")
    val LYRICO_SAVE_STRATEGY = stringPreferencesKey("lyrico_save_strategy")
    val TRANSITION_MODE = stringPreferencesKey("transition_mode")
    val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
    val PROTECT_SAME_ALBUM = booleanPreferencesKey("protect_same_album")
    val AUTO_ANIMATED_ARTWORK = booleanPreferencesKey("auto_animated_artwork")
    val DYNAMIC_ALBUM_THEME = booleanPreferencesKey("dynamic_album_theme")
    val LYRIC_CONFIG_JSON = stringPreferencesKey("lyric_config_json")
  }

  val settingsFlow: Flow<AuraSettingsState> =
    context.auraDataStore.data.map { prefs ->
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

      val transitionMode =
        runCatching {
          TransitionMode.valueOf(prefs[Keys.TRANSITION_MODE] ?: TransitionMode.AUTO_MIX.name)
        }.getOrDefault(TransitionMode.AUTO_MIX)

      val lyricConfig =
        prefs[Keys.LYRIC_CONFIG_JSON]?.let {
          runCatching { json.decodeFromString<LyricCustomizationConfig>(it) }.getOrNull()
        } ?: LyricCustomizationConfig()

      AuraSettingsState(
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        appearanceMode = appearance,
        musicFolderUris = folders,
        artistDelimiters = delims,
        artistWhitelist = whitelist,
        lyricoSaveStrategy = saveStrategy,
        transitionMode = transitionMode,
        crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 6,
        protectSameAlbumGapless = prefs[Keys.PROTECT_SAME_ALBUM] ?: true,
        autoAnimatedArtwork = prefs[Keys.AUTO_ANIMATED_ARTWORK] ?: true,
        dynamicAlbumTheme = prefs[Keys.DYNAMIC_ALBUM_THEME] ?: true,
        lyricConfig = lyricConfig,
      )
    }

  suspend fun completeOnboarding(
    appearanceMode: AppearanceMode,
    saveStrategy: LyricoSaveStrategy,
    transitionMode: TransitionMode,
  ) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.APPEARANCE_MODE] = appearanceMode.name
      prefs[Keys.LYRICO_SAVE_STRATEGY] = saveStrategy.name
      prefs[Keys.TRANSITION_MODE] = transitionMode.name
      prefs[Keys.ONBOARDING_COMPLETED] = true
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

  suspend fun updateArtistRules(delimiters: List<String>, whitelist: List<String>) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.ARTIST_DELIMITERS_JSON] = json.encodeToString(delimiters)
      prefs[Keys.ARTIST_WHITELIST_JSON] = json.encodeToString(whitelist)
    }
  }

  suspend fun setLyricoSaveStrategy(strategy: LyricoSaveStrategy) {
    context.auraDataStore.edit { it[Keys.LYRICO_SAVE_STRATEGY] = strategy.name }
  }

  suspend fun setTransitionSettings(mode: TransitionMode, crossfadeSeconds: Int, protectSameAlbum: Boolean) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.TRANSITION_MODE] = mode.name
      prefs[Keys.CROSSFADE_SECONDS] = crossfadeSeconds.coerceIn(1, 12)
      prefs[Keys.PROTECT_SAME_ALBUM] = protectSameAlbum
    }
  }

  suspend fun updateLyricConfig(config: LyricCustomizationConfig) {
    context.auraDataStore.edit { prefs ->
      prefs[Keys.LYRIC_CONFIG_JSON] = json.encodeToString(config)
    }
  }

  suspend fun setAutoAnimatedArtwork(enabled: Boolean) {
    context.auraDataStore.edit { it[Keys.AUTO_ANIMATED_ARTWORK] = enabled }
  }

  suspend fun setDynamicAlbumTheme(enabled: Boolean) {
    context.auraDataStore.edit { it[Keys.DYNAMIC_ALBUM_THEME] = enabled }
  }
}
