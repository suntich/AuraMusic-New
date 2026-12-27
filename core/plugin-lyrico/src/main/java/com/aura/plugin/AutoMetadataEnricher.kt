package com.aura.plugin

import android.content.Context
import android.net.Uri
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.model.withUnifiedLyricModel
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.resolver.LyricRepository
import com.aura.lyrics.resolver.LyricTrackQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

enum class LyricoSaveStrategy(val displayName: String, val subtitle: String) {
  WRITE_TO_AUDIO_TAG(
    "写回音频文件内嵌标签",
    "使用 TagLib 将匹配到的歌词与封面直接写入音频元数据",
  ),
  SAVE_SIDECAR_FILE(
    "保存同名外挂歌词 (.ttml / .lrc)",
    "在音乐文件夹同目录下生成与歌曲对应的歌词文件",
  ),
  APP_CACHE_ONLY(
    "仅保存至应用本地缓存",
    "不修改原音频文件，歌词与封面缓存在 AuraMusic 私有空间",
  ),
  MANUAL_ONLY(
    "仅手动触发匹配",
    "播放时仅读取本地歌词，仅在手动搜词或点击匹配时联网检索",
  ),
}

data class EnrichmentOutcome(
  val lyrics: ParsedLyrics? = null,
  val coverFilePath: String? = null,
  val matchedPluginName: String? = null,
  val wroteBackToTag: Boolean = false,
)

/**
 * Triggered when a track starts playing or via manual search:
 * - Resolves local TTML / LRC / Embedded lyrics first
 * - Queries enabled Lyrico plugins in priority order respecting preferredFormat (TTML first by default),
 *   minMatchScore & autoFetchCover
 * - Supports temporary in-session application vs persistent save strategy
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
    autoFetchCover: Boolean = true,
    minMatchScore: Int = 45,
    preferredFormat: String = "ttml",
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

      val wantCover = autoFetchCover && !hasLocalCover

      for (plugin in activePlugins) {
        if (matchedLyrics == null && plugin.manifest.supportsLyricsSearch()) {
          runCatching {
            val songs = pluginManager.searchSongs(plugin, query.title, query.artist, query.album, preferredFormat)
            val best = pickBestMatch(songs, query.title, query.artist, minMatchScore)
            if (best != null) {
              val lyricRes =
                pluginManager.fetchLyrics(
                  plugin = plugin,
                  match = best,
                  title = query.title,
                  artist = query.artist,
                  album = query.album,
                  preferredFormat = preferredFormat,
                )
              val parsedAndRaw = parsePluginLyricResult(lyricRes, preferredFormat)
              if (parsedAndRaw != null) {
                matchedLyrics = parsedAndRaw.first
                matchedRaw = parsedAndRaw.second
                matchedPluginName = plugin.manifest.name
              }
              val coverUrl = lyricRes?.coverUrl?.takeIf { it.isNotBlank() } ?: best.coverUrl
              if (wantCover && fetchedCoverBytes == null && !coverUrl.isNullOrBlank()) {
                fetchedCoverBytes = downloadBytes(coverUrl)
              }
            }
          }
        }

        if (wantCover && fetchedCoverBytes == null && plugin.manifest.supportsCoverSearch()) {
          runCatching {
            val coverUrl = pluginManager.fetchCoverUrl(plugin, query.title, query.artist, query.album)
            if (!coverUrl.isNullOrBlank()) {
              fetchedCoverBytes = downloadBytes(coverUrl)
            }
          }
        }

        if (matchedLyrics != null && (!wantCover || fetchedCoverBytes != null)) {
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

      val wroteTag =
        if (matchedRaw != null) {
          persistMatchedLyrics(
            query = query,
            rawLyrics = matchedRaw!!,
            fetchedCoverBytes = fetchedCoverBytes,
            saveStrategy = saveStrategy,
            lyricConfig = lyricConfig,
          )
        } else {
          false
        }

      EnrichmentOutcome(
        lyrics = matchedLyrics,
        coverFilePath = coverPath,
        matchedPluginName = matchedPluginName,
        wroteBackToTag = wroteTag,
      )
    }

  suspend fun searchManualCandidates(
    title: String,
    artist: String,
    album: String,
    onlyPluginId: String? = null,
    preferredFormat: String = "ttml",
  ): List<PluginCandidateMatch> =
    pluginManager.searchAllEnabledPlugins(
      title = title,
      artist = artist,
      album = album,
      onlyPluginId = onlyPluginId,
      preferredFormat = preferredFormat,
    )

  suspend fun searchManualCandidatesDetailed(
    title: String,
    artist: String,
    album: String,
    onlyPluginId: String? = null,
    preferredFormat: String = "ttml",
  ): PluginSearchReport =
    pluginManager.searchAllEnabledPluginsDetailed(
      title = title,
      artist = artist,
      album = album,
      onlyPluginId = onlyPluginId,
      preferredFormat = preferredFormat,
    )

  suspend fun applyManualCandidate(
    query: LyricTrackQuery,
    candidate: PluginCandidateMatch,
    lyricConfig: LyricCustomizationConfig,
    saveStrategy: LyricoSaveStrategy,
    persistToLibrary: Boolean,
    autoFetchCover: Boolean = true,
    hasLocalCover: Boolean = true,
    preferredFormat: String = "ttml",
  ): EnrichmentOutcome =
    withContext(Dispatchers.IO) {
      val plugin =
        pluginManager.plugins.value.firstOrNull { it.manifest.id == candidate.pluginId }
          ?: return@withContext EnrichmentOutcome()

      val lyricRes =
        pluginManager.fetchLyrics(
          plugin = plugin,
          match = candidate.match,
          title = candidate.match.title.ifBlank { query.title },
          artist = candidate.match.artist.ifBlank { query.artist },
          album = candidate.match.album.ifBlank { query.album },
          preferredFormat = preferredFormat,
        ) ?: return@withContext EnrichmentOutcome()

      val (parsed, raw) = parsePluginLyricResult(lyricRes, preferredFormat) ?: return@withContext EnrichmentOutcome()

      if (!persistToLibrary) {
        return@withContext EnrichmentOutcome(
          lyrics = parsed,
          matchedPluginName = candidate.pluginName,
          wroteBackToTag = false,
        )
      }

      var coverBytes: ByteArray? = null
      var coverPath: String? = null
      if (autoFetchCover && !hasLocalCover) {
        val coverUrl = lyricRes.coverUrl?.takeIf { it.isNotBlank() } ?: candidate.match.coverUrl
        if (!coverUrl.isNullOrBlank()) {
          coverBytes = downloadBytes(coverUrl)
          if (coverBytes != null) {
            val safeId = query.trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(coverCacheDir, "$safeId.jpg")
            runCatching {
              file.writeBytes(coverBytes)
              coverPath = file.absolutePath
            }
          }
        }
      }

      val effectiveStrategy =
        if (saveStrategy == LyricoSaveStrategy.MANUAL_ONLY) LyricoSaveStrategy.APP_CACHE_ONLY
        else saveStrategy

      val wroteTag =
        persistMatchedLyrics(
          query = query,
          rawLyrics = raw,
          fetchedCoverBytes = coverBytes,
          saveStrategy = effectiveStrategy,
          lyricConfig = lyricConfig,
        )

      EnrichmentOutcome(
        lyrics = parsed,
        coverFilePath = coverPath,
        matchedPluginName = candidate.pluginName,
        wroteBackToTag = wroteTag,
      )
    }

  fun parsePluginLyricResult(
    lyricRes: PluginLyricResult?,
    preferredFormat: String,
  ): Pair<ParsedLyrics, String>? {
    if (lyricRes == null) return null
    val preferTtmlFirst = preferredFormat.equals("ttml", ignoreCase = true) || preferredFormat.equals("auto", ignoreCase = true)

    fun tryTtml(): Pair<ParsedLyrics, String>? {
      val rawTtml = lyricRes.ttml?.takeIf { it.isNotBlank() } ?: return null
      var parsed = lyricRepository.parseRawLyrics(rawTtml, LyricSourceType.LYRICO_PLUGIN)
      if (parsed.lines.isEmpty()) return null
      val needsTrans = parsed.lines.none { !it.translation.isNullOrBlank() } && !lyricRes.translation.isNullOrBlank()
      val needsRoma = parsed.lines.none { !it.transliteration.isNullOrBlank() } && !lyricRes.romanization.isNullOrBlank()
      if (needsTrans || needsRoma) {
        parsed =
          LrcParser.mergeWithAuxLyrics(
            parsed = parsed,
            translationLrc = if (needsTrans) lyricRes.translation else null,
            romanizationLrc = if (needsRoma) lyricRes.romanization else null,
          )
      }
      return parsed.withUnifiedLyricModel() to rawTtml
    }

    fun tryLrcOrYrc(): Pair<ParsedLyrics, String>? {
      val rawLrc = lyricRes.lyric?.takeIf { it.isNotBlank() } ?: return null
      var parsed = lyricRepository.parseRawLyrics(rawLrc, LyricSourceType.LYRICO_PLUGIN)
      if (parsed.lines.isEmpty()) return null
      if (!lyricRes.translation.isNullOrBlank() || !lyricRes.romanization.isNullOrBlank()) {
        parsed = LrcParser.mergeWithAuxLyrics(parsed, lyricRes.translation, lyricRes.romanization)
      }
      val persistableRaw =
        if (parsed.rawFormat == "LRC" && parsed.lines.any { !it.translation.isNullOrBlank() }) {
          buildDualTimestampLrc(parsed)
        } else {
          rawLrc
        }
      return parsed.withUnifiedLyricModel() to persistableRaw
    }

    return if (preferTtmlFirst) {
      tryTtml() ?: tryLrcOrYrc()
    } else {
      tryLrcOrYrc() ?: tryTtml()
    }
  }

  private fun buildDualTimestampLrc(parsed: ParsedLyrics): String {
    val sb = StringBuilder()
    if (parsed.offsetMs != 0L) {
      sb.append("[offset:").append(parsed.offsetMs).append("]\n")
    }
    for (line in parsed.lines) {
      val ts = formatLrcTimestamp(line.startMs)
      sb.append(ts).append(line.text).append('\n')
      val trans = line.translation
      if (!trans.isNullOrBlank()) {
        sb.append(ts).append(trans).append('\n')
      }
    }
    return sb.toString().trimEnd()
  }

  private fun formatLrcTimestamp(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val min = clamped / 60_000L
    val sec = (clamped % 60_000L) / 1000L
    val cs = (clamped % 1000L) / 10L
    return "[%02d:%02d.%02d]".format(min, sec, cs)
  }

  suspend fun persistMatchedLyrics(
    query: LyricTrackQuery,
    rawLyrics: String,
    fetchedCoverBytes: ByteArray?,
    saveStrategy: LyricoSaveStrategy,
    lyricConfig: LyricCustomizationConfig,
  ): Boolean {
    lyricRepository.saveToCache(query.trackId, rawLyrics)
    val uri = runCatching { Uri.parse(query.uriString) }.getOrNull()
    return when (saveStrategy) {
      LyricoSaveStrategy.WRITE_TO_AUDIO_TAG -> {
        if (uri != null && uri.scheme == "content") {
          com.aura.taglib.TagLibHelper.writeMetadataBack(
            context = context,
            uri = uri,
            lyrics = rawLyrics,
            coverBytes = fetchedCoverBytes,
          )
        } else {
          false
        }
      }
      LyricoSaveStrategy.SAVE_SIDECAR_FILE -> {
        val treeUri = query.folderTreeUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (treeUri != null) {
          lyricRepository.saveAsSidecar(
            folderTreeUri = treeUri,
            query = query,
            rawLyrics = rawLyrics,
            template = lyricConfig.filenameTemplates.firstOrNull() ?: "{artist} - {title}",
          )
        }
        false
      }
      LyricoSaveStrategy.APP_CACHE_ONLY, LyricoSaveStrategy.MANUAL_ONLY -> false
    }
  }

  private fun pickBestMatch(
    candidates: List<PluginSongMatch>,
    title: String,
    artist: String,
    minMatchScore: Int,
  ): PluginSongMatch? {
    if (candidates.isEmpty()) return null
    val scored =
      candidates.map { c -> c to pluginManager.scoreMatch(c, title, artist) }
        .maxByOrNull { it.second } ?: return null
    return if (scored.second >= minMatchScore) scored.first else null
  }

  private fun downloadBytes(url: String): ByteArray? =
    runCatching {
      val req = Request.Builder().url(url).build()
      okHttpClient.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) resp.body?.bytes() else null
      }
    }.getOrNull()
}
