package com.aura.lyrics.resolver

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.aura.lyrics.model.LyricCharsetMode
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.parser.TtmlParser
import com.aura.taglib.TagLibHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

data class LyricTrackQuery(
  val trackId: String,
  val uriString: String,
  val folderTreeUriString: String? = null,
  val title: String,
  val artist: String,
  val album: String,
  val embeddedLyrics: String? = null,
)

class LyricRepository(private val context: Context) {

  private val cacheDir: File
    get() = File(context.filesDir, "lyrics_cache").apply { if (!exists()) mkdirs() }

  suspend fun resolveLocalLyrics(
    query: LyricTrackQuery,
    config: LyricCustomizationConfig,
  ): ParsedLyrics? =
    withContext(Dispatchers.IO) {
      // Check app cache first if no local files override, or follow priority
      for (source in config.sourcePriority) {
        val found =
          when (source) {
            LyricSourceType.SIDECAR_TTML -> findSidecar(query, config, ext = "ttml", LyricSourceType.SIDECAR_TTML)
            LyricSourceType.SIDECAR_LRC -> findSidecar(query, config, ext = "lrc", LyricSourceType.SIDECAR_LRC)
            LyricSourceType.EMBEDDED_TAG -> parseEmbedded(query)
            LyricSourceType.LYRICO_PLUGIN -> readFromCache(query.trackId)
            LyricSourceType.APP_CACHE -> readFromCache(query.trackId)
            LyricSourceType.BUILTIN_DEMO -> null
          }
        if (found != null && found.lines.isNotEmpty()) {
          return@withContext found
        }
      }
      // Fallback to cache even if plugin priority skipped
      readFromCache(query.trackId)?.takeIf { it.lines.isNotEmpty() }
    }

  fun parseRawLyrics(rawContent: String, sourceType: LyricSourceType): ParsedLyrics {
    val parsed =
      if (TtmlParser.looksLikeTtml(rawContent)) {
        TtmlParser.parse(rawContent, sourceType)
      } else {
        com.aura.lyrics.parser.LrcParser.parse(rawContent, sourceType)
      }
    return parsed.copy(lines = com.aura.lyrics.parser.AmllLyricOptimizer.optimizeLyricLines(parsed.lines))
  }

  suspend fun saveToCache(trackId: String, rawLyrics: String): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
        val ext = if (TtmlParser.looksLikeTtml(rawLyrics)) "ttml" else "lrc"
        val safeId = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        File(cacheDir, "$safeId.$ext").writeText(rawLyrics, Charsets.UTF_8)
        true
      }.getOrDefault(false)
    }

  suspend fun saveAsSidecar(
    folderTreeUri: Uri,
    query: LyricTrackQuery,
    rawLyrics: String,
    template: String = "{artist} - {title}",
  ): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
        val folder = DocumentFile.fromTreeUri(context, folderTreeUri) ?: return@runCatching false
        val ext = if (TtmlParser.looksLikeTtml(rawLyrics)) "ttml" else "lrc"
        val mime = if (ext == "ttml") "application/ttml+xml" else "text/plain"
        val baseName = sanitizeFilename(renderTemplate(template, query))
        val targetName = "$baseName.$ext"
        folder.findFile(targetName)?.delete()
        val created = folder.createFile(mime, targetName) ?: return@runCatching false
        context.contentResolver.openOutputStream(created.uri)?.use { os ->
          os.write(rawLyrics.toByteArray(Charsets.UTF_8))
        }
        true
      }.getOrDefault(false)
    }

  suspend fun writeLyricsBackToAudioTag(
    trackUri: Uri,
    rawLyrics: String,
  ): Boolean =
    TagLibHelper.writeMetadataBack(
      context = context,
      uri = trackUri,
      lyrics = rawLyrics,
    )

  private suspend fun parseEmbedded(query: LyricTrackQuery): ParsedLyrics? {
    val inline = query.embeddedLyrics?.takeIf { it.isNotBlank() }
    if (inline != null) {
      return parseRawLyrics(inline, LyricSourceType.EMBEDDED_TAG)
    }
    val uri = runCatching { Uri.parse(query.uriString) }.getOrNull() ?: return null
    if (uri.scheme != "content" && uri.scheme != "file") return null
    val meta = TagLibHelper.readMetadata(context, uri) ?: return null
    val embedded = meta.embeddedLyrics?.takeIf { it.isNotBlank() } ?: return null
    return parseRawLyrics(embedded, LyricSourceType.EMBEDDED_TAG)
  }

  private fun readFromCache(trackId: String): ParsedLyrics? {
    val safeId = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    val ttmlFile = File(cacheDir, "$safeId.ttml")
    if (ttmlFile.exists()) {
      return parseRawLyrics(ttmlFile.readText(Charsets.UTF_8), LyricSourceType.APP_CACHE)
    }
    val lrcFile = File(cacheDir, "$safeId.lrc")
    if (lrcFile.exists()) {
      return parseRawLyrics(lrcFile.readText(Charsets.UTF_8), LyricSourceType.APP_CACHE)
    }
    return null
  }

  private fun findSidecar(
    query: LyricTrackQuery,
    config: LyricCustomizationConfig,
    ext: String,
    sourceType: LyricSourceType,
  ): ParsedLyrics? {
    val searchTrees =
      buildList {
        if (!query.folderTreeUriString.isNullOrBlank()) {
          add(query.folderTreeUriString)
        }
        addAll(config.extraLyricFolderUris)
      }.distinct()

    if (searchTrees.isEmpty()) return null

    val candidateNames =
      config.filenameTemplates.map { tpl -> "${sanitizeFilename(renderTemplate(tpl, query))}.$ext" }

    for (treeStr in searchTrees) {
      val treeUri = runCatching { Uri.parse(treeStr) }.getOrNull() ?: continue
      val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: continue
      for (name in candidateNames) {
        val doc = rootDoc.findFile(name) ?: continue
        val bytes =
          runCatching {
            context.contentResolver.openInputStream(doc.uri)?.use { it.readBytes() }
          }.getOrNull() ?: continue
        val decoded = decodeBytes(bytes, config.charsetMode)
        if (decoded.isNotBlank()) {
          return parseRawLyrics(decoded, sourceType)
        }
      }
    }
    return null
  }

  private fun renderTemplate(template: String, query: LyricTrackQuery): String =
    template
      .replace("{title}", query.title)
      .replace("{artist}", query.artist)
      .replace("{album}", query.album)

  private fun sanitizeFilename(name: String): String =
    name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()

  private fun decodeBytes(bytes: ByteArray, mode: LyricCharsetMode): String {
    if (bytes.isEmpty()) return ""
    val charset: Charset =
      when (mode) {
        LyricCharsetMode.UTF_8 -> Charsets.UTF_8
        LyricCharsetMode.UTF_16 -> Charsets.UTF_16
        LyricCharsetMode.GB18030 -> runCatching { Charset.forName("GB18030") }.getOrDefault(Charsets.UTF_8)
        LyricCharsetMode.AUTO -> detectCharset(bytes)
      }
    return String(bytes, charset).removePrefix("\uFEFF")
  }

  private fun detectCharset(bytes: ByteArray): Charset {
    if (bytes.size >= 2) {
      if ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) ||
        (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
      ) {
        return Charsets.UTF_16
      }
    }
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
      return Charsets.UTF_8
    }
    val utf8Candidate = String(bytes, Charsets.UTF_8)
    // Replacement character heuristic: if UTF-8 decoding yields U+FFFD, try GB18030
    return if (utf8Candidate.contains('\uFFFD')) {
      runCatching { Charset.forName("GB18030") }.getOrDefault(Charsets.UTF_8)
    } else {
      Charsets.UTF_8
    }
  }
}
