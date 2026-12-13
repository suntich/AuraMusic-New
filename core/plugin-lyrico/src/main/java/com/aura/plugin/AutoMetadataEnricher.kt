package com.aura.plugin

import android.content.Context
import android.net.Uri
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.resolver.LyricRepository
import com.aura.lyrics.resolver.LyricTrackQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

enum class LyricoSaveStrategy(val displayName: String, val subtitle: String) {
  WRITE_TO_AUDIO_TAG(
    "Write Back to Audio Tag",
    "Uses TagLib to embed fetched lyrics & cover directly inside the audio file",
  ),
  SAVE_SIDECAR_FILE(
    "Save Sidecar File (.ttml / .lrc)",
    "Writes matching lyric file next to the audio track in the music folder",
  ),
  APP_CACHE_ONLY(
    "App Cache Only",
    "Stores matched lyrics & artwork inside AuraMusic private cache",
  ),
  MANUAL_ONLY(
    "Manual Fetch Only",
    "Only query Lyrico plugins when you explicitly tap Auto-Match",
  ),
}

data class EnrichmentOutcome(
  val lyrics: ParsedLyrics? = null,
  val coverFilePath: String? = null,
  val matchedPluginName: String? = null,
  val wroteBackToTag: Boolean = false,
)

/**
 * Triggered automatically when a track starts playing:
 * Checks local lyric/cover availability and, if missing, queries enabled Lyrico plugins
 * in user-defined priority order and executes the configured save strategy.
 */
class AutoMetadataEnricher(
  private val context: Context,
  private val pluginManager: LyricoPluginManager,
  private val lyricRepository: LyricRepository,
  private val okHttpClient: OkHttpClient = OkHttpClient(),
) {
  private val coverCacheDir: File
    get() = File(context.filesDir, "cover_cache").apply { if (!exists()) mkdirs() }

  suspend fun resolveOrEnrichOnPlay(
    query: LyricTrackQuery,
    hasLocalCover: Boolean,
    lyricConfig: LyricCustomizationConfig,
    saveStrategy: LyricoSaveStrategy,
    forcePluginFetch: Boolean = false,
  ): EnrichmentOutcome =
    withContext(Dispatchers.IO) {
      if (!forcePluginFetch) {
        val localLyrics = lyricRepository.resolveLocalLyrics(query, lyricConfig)
        if (localLyrics != null && localLyrics.lines.isNotEmpty()) {
          return@withContext EnrichmentOutcome(lyrics = localLyrics)
        }
      }

      if (saveStrategy == LyricoSaveStrategy.MANUAL_ONLY && !forcePluginFetch) {
        return@withContext EnrichmentOutcome()
      }

      val activePlugins = pluginManager.plugins.value.filter { it.enabled }.sortedBy { it.priority }
      var matchedLyrics: ParsedLyrics? = null
      var matchedRaw: String? = null
      var matchedPluginName: String? = null
      var fetchedCoverBytes: ByteArray? = null
      var coverPath: String? = null

      for (plugin in activePlugins) {
        if (matchedLyrics == null && plugin.manifest.capabilities.contains("lyrics")) {
          val songs = pluginManager.searchSongs(plugin, query.title, query.artist, query.album)
          val best = pickBestMatch(songs, query.title, query.artist)
          if (best != null) {
            val lyricRes = pluginManager.fetchLyrics(plugin, best, query.title, query.artist, query.album)
            val raw = lyricRes?.ttml?.takeIf { it.isNotBlank() } ?: lyricRes?.lyric?.takeIf { it.isNotBlank() }
            if (raw != null) {
              val parsed = lyricRepository.parseRawLyrics(raw, LyricSourceType.LYRICO_PLUGIN)
              if (parsed.lines.isNotEmpty()) {
                matchedLyrics = parsed
                matchedRaw = raw
                matchedPluginName = plugin.manifest.name
              }
            }
            if (!hasLocalCover && fetchedCoverBytes == null && !lyricRes?.coverUrl.isNullOrBlank()) {
              fetchedCoverBytes = downloadBytes(lyricRes?.coverUrl!!)
            }
          }
        }

        if (!hasLocalCover && fetchedCoverBytes == null && plugin.manifest.capabilities.contains("cover")) {
          val coverUrl = pluginManager.fetchCoverUrl(plugin, query.title, query.artist, query.album)
          if (!coverUrl.isNullOrBlank()) {
            fetchedCoverBytes = downloadBytes(coverUrl)
          }
        }

        if (matchedLyrics != null && (hasLocalCover || fetchedCoverBytes != null)) {
          break
        }
      }

      if (fetchedCoverBytes != null) {
        val safeId = query.trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(coverCacheDir, "$safeId.jpg")
        runCatching {
          file.writeBytes(fetchedCoverBytes!!)
          coverPath = file.absolutePath
        }
      }

      var wroteTag = false
      if (matchedRaw != null) {
        // Always warm cache for instant subsequent display
        lyricRepository.saveToCache(query.trackId, matchedRaw)
        val uri = runCatching { Uri.parse(query.uriString) }.getOrNull()

        when (saveStrategy) {
          LyricoSaveStrategy.WRITE_TO_AUDIO_TAG -> {
            if (uri != null && uri.scheme == "content") {
              wroteTag =
                com.aura.taglib.TagLibHelper.writeMetadataBack(
                  context = context,
                  uri = uri,
                  lyrics = matchedRaw,
                  coverBytes = fetchedCoverBytes,
                )
            }
          }
          LyricoSaveStrategy.SAVE_SIDECAR_FILE -> {
            val treeUri = query.folderTreeUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            if (treeUri != null) {
              lyricRepository.saveAsSidecar(
                folderTreeUri = treeUri,
                query = query,
                rawLyrics = matchedRaw,
                template = lyricConfig.filenameTemplates.firstOrNull() ?: "{artist} - {title}",
              )
            }
          }
          LyricoSaveStrategy.APP_CACHE_ONLY, LyricoSaveStrategy.MANUAL_ONLY -> Unit
        }
      }

      EnrichmentOutcome(
        lyrics = matchedLyrics,
        coverFilePath = coverPath,
        matchedPluginName = matchedPluginName,
        wroteBackToTag = wroteTag,
      )
    }

  private fun pickBestMatch(
    candidates: List<PluginSongMatch>,
    title: String,
    artist: String,
  ): PluginSongMatch? {
    if (candidates.isEmpty()) return null
    return candidates.maxByOrNull { c ->
      var score = 0
      if (c.title.equals(title, ignoreCase = true)) score += 50
      else if (c.title.contains(title, ignoreCase = true)) score += 25
      if (c.artist.equals(artist, ignoreCase = true)) score += 40
      else if (c.artist.contains(artist.substringBefore(" "), ignoreCase = true)) score += 20
      score
    }
  }

  private fun downloadBytes(url: String): ByteArray? =
    runCatching {
      val req = Request.Builder().url(url).build()
      okHttpClient.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) resp.body?.bytes() else null
      }
    }.getOrNull()
}
