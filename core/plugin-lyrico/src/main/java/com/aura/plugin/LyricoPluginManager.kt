package com.aura.plugin

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipInputStream

@Serializable
data class PluginConfigField(
  val key: String,
  val name: String,
  val type: String = "string", // string, password, boolean, select
  val defaultValue: String = "",
  val description: String = "",
  val options: List<String> = emptyList(),
)

@Serializable
data class LyricoPluginManifest(
  val id: String,
  val name: String,
  val versionName: String = "1.0.0",
  val versionCode: Int = 1,
  val author: String = "Community",
  val apiVersion: Int = 5,
  val capabilities: List<String> = listOf("lyrics"), // lyrics, tag, cover
  val configSchema: List<PluginConfigField> = emptyList(),
)

@Serializable
data class InstalledLyricoPlugin(
  val manifest: LyricoPluginManifest,
  val sourceCode: String,
  val enabled: Boolean = true,
  val priority: Int = 0,
  val configValues: Map<String, String> = emptyMap(),
)

@Serializable
data class PluginSongMatch(
  val id: String = "",
  val title: String = "",
  val artist: String = "",
  val album: String = "",
  val durationMs: Long = 0L,
  val coverUrl: String? = null,
)

@Serializable
data class PluginLyricResult(
  val lyric: String? = null,
  val ttml: String? = null,
  val translation: String? = null,
  val coverUrl: String? = null,
)

/**
 * Manages Replica0110/Lyrico compatible JavaScript plugins:
 * - Import .js or .zip packages via SAF
 * - Persist priority order, enabled state, and configSchema user values
 * - Pre-bundle an optional LRCLIB open-API plugin for immediate zero-setup lyric matching
 */
class LyricoPluginManager(
  private val context: Context,
  private val hostEngine: QuickJsHostEngine = QuickJsHostEngine(),
) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }
  private val pluginsFile: File
    get() = File(context.filesDir, "lyrico_plugins_registry.json")

  private val _plugins = MutableStateFlow<List<InstalledLyricoPlugin>>(emptyList())
  val plugins: StateFlow<List<InstalledLyricoPlugin>> = _plugins.asStateFlow()

  suspend fun initialize() =
    withContext(Dispatchers.IO) {
      val loaded =
        if (pluginsFile.exists()) {
          runCatching {
            json.decodeFromString<List<InstalledLyricoPlugin>>(pluginsFile.readText())
          }.getOrDefault(emptyList())
        } else {
          listOf(createBuiltinLrclibPlugin()).also { savePlugins(it) }
        }
      _plugins.value = loaded.sortedBy { it.priority }
    }

  suspend fun importFromUri(uri: Uri): Result<InstalledLyricoPlugin> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes =
          context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected plugin file")

        var manifestJson: String? = null
        var sourceJs: String? = null

        // Check ZIP signature (PK\x03\x04)
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
          ZipInputStream(bytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
              val name = entry.name.substringAfterLast('/')
              when {
                name.equals("manifest.json", ignoreCase = true) -> {
                  manifestJson = zis.readBytes().toString(Charsets.UTF_8)
                }
                name.endsWith(".js", ignoreCase = true) && sourceJs == null -> {
                  sourceJs = zis.readBytes().toString(Charsets.UTF_8)
                }
              }
              zis.closeEntry()
              entry = zis.nextEntry
            }
          }
        } else {
          val text = bytes.toString(Charsets.UTF_8)
          sourceJs = text
          manifestJson = extractEmbeddedManifest(text)
        }

        val finalJs = sourceJs?.takeIf { it.isNotBlank() } ?: error("No JavaScript plugin source found")
        val manifest =
          if (!manifestJson.isNullOrBlank()) {
            json.decodeFromString<LyricoPluginManifest>(manifestJson!!)
          } else {
            val fallbackName =
              uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Custom Plugin"
            LyricoPluginManifest(
              id = "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
              name = fallbackName,
              capabilities = listOf("lyrics", "tag", "cover"),
            )
          }

        val defaults = manifest.configSchema.associate { it.key to it.defaultValue }
        val current = _plugins.value.filterNot { it.manifest.id == manifest.id }.toMutableList()
        val installed =
          InstalledLyricoPlugin(
            manifest = manifest,
            sourceCode = finalJs,
            enabled = true,
            priority = current.size,
            configValues = defaults,
          )
        current.add(installed)
        val normalized = current.mapIndexed { idx, p -> p.copy(priority = idx) }
        savePlugins(normalized)
        _plugins.value = normalized
        installed
      }
    }

  suspend fun setPluginEnabled(pluginId: String, enabled: Boolean) =
    updateRegistry { list ->
      list.map { if (it.manifest.id == pluginId) it.copy(enabled = enabled) else it }
    }

  suspend fun movePlugin(fromIndex: Int, toIndex: Int) =
    updateRegistry { list ->
      if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
        return@updateRegistry list
      }
      val mutable = list.toMutableList()
      val moved = mutable.removeAt(fromIndex)
      mutable.add(toIndex, moved)
      mutable.mapIndexed { idx, p -> p.copy(priority = idx) }
    }

  suspend fun updateConfigValue(pluginId: String, key: String, value: String) =
    updateRegistry { list ->
      list.map { plugin ->
        if (plugin.manifest.id == pluginId) {
          plugin.copy(configValues = plugin.configValues + (key to value))
        } else {
          plugin
        }
      }
    }

  suspend fun removePlugin(pluginId: String) =
    updateRegistry { list ->
      list.filterNot { it.manifest.id == pluginId }.mapIndexed { idx, p -> p.copy(priority = idx) }
    }

  suspend fun searchSongs(
    plugin: InstalledLyricoPlugin,
    title: String,
    artist: String,
    album: String,
  ): List<PluginSongMatch> {
    val payload =
      buildRequestPayload(
        mapOf(
          "keyword" to "$artist $title".trim(),
          "title" to title,
          "artist" to artist,
          "album" to album,
        ),
        plugin.configValues,
      )
    val res = hostEngine.executePluginFunction(plugin.sourceCode, "searchSongs", payload).getOrNull()
      ?: return emptyList()
    return runCatching { json.decodeFromString<List<PluginSongMatch>>(res) }.getOrDefault(emptyList())
  }

  suspend fun fetchLyrics(
    plugin: InstalledLyricoPlugin,
    match: PluginSongMatch,
    title: String,
    artist: String,
    album: String,
  ): PluginLyricResult? {
    val payload =
      buildRequestPayload(
        mapOf(
          "songId" to match.id,
          "id" to match.id,
          "title" to title,
          "artist" to artist,
          "album" to album,
        ),
        plugin.configValues,
      )
    val res = hostEngine.executePluginFunction(plugin.sourceCode, "getLyrics", payload).getOrNull()
      ?: return null
    return runCatching { json.decodeFromString<PluginLyricResult>(res) }.getOrNull()
  }

  suspend fun fetchCoverUrl(
    plugin: InstalledLyricoPlugin,
    title: String,
    artist: String,
    album: String,
  ): String? {
    val payload =
      buildRequestPayload(
        mapOf("keyword" to "$artist $album $title".trim(), "title" to title, "artist" to artist, "album" to album),
        plugin.configValues,
      )
    val res = hostEngine.executePluginFunction(plugin.sourceCode, "searchCovers", payload).getOrNull()
      ?: return null
    if (res.contains("\"__missing\":true")) return null
    val matches = runCatching { json.decodeFromString<List<PluginSongMatch>>(res) }.getOrNull()
    return matches?.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
  }

  private fun buildRequestPayload(fields: Map<String, String>, config: Map<String, String>): String {
    val configJson = json.encodeToString(config)
    val fieldsEntries =
      fields.entries.joinToString(",") { (k, v) ->
        "${json.encodeToString(k)}:${json.encodeToString(v)}"
      }
    return "{$fieldsEntries,\"config\":$configJson}"
  }

  private fun extractEmbeddedManifest(jsSource: String): String? {
    val regex = Regex("""/\*\*\s*@manifest\s*(\{[\s\S]*?\})\s*\*/""")
    return regex.find(jsSource)?.groupValues?.getOrNull(1)
  }

  private suspend fun updateRegistry(transform: (List<InstalledLyricoPlugin>) -> List<InstalledLyricoPlugin>) =
    withContext(Dispatchers.IO) {
      val next = transform(_plugins.value).sortedBy { it.priority }
      savePlugins(next)
      _plugins.value = next
    }

  private fun savePlugins(list: List<InstalledLyricoPlugin>) {
    runCatching { pluginsFile.writeText(json.encodeToString(list)) }
  }

  private fun createBuiltinLrclibPlugin(): InstalledLyricoPlugin {
    val manifest =
      LyricoPluginManifest(
        id = "org.lrclib.lyrico.builtin",
        name = "LRCLIB Open Lyrics",
        versionName = "1.2.0",
        versionCode = 2,
        author = "AuraMusic / Lyrico Bridge",
        apiVersion = 5,
        capabilities = listOf("lyrics", "tag"),
        configSchema =
          listOf(
            PluginConfigField(
              key = "endpoint",
              name = "LRCLIB Endpoint",
              type = "string",
              defaultValue = "https://lrclib.net/api",
              description = "Base API URL for synced & plain LRC queries",
            ),
            PluginConfigField(
              key = "preferSynced",
              name = "Prefer Synced LRC",
              type = "boolean",
              defaultValue = "true",
              description = "Prioritize timestamped lyrics over plain text",
            ),
          ),
      )

    val source =
      """
      function searchSongs(request) {
        const base = (request.config && request.config.endpoint) || "https://lrclib.net/api";
        const q = encodeURIComponent(request.keyword || (request.artist + " " + request.title));
        const resp = Platform.http.get(base + "/search?q=" + q);
        if (!resp.ok || !resp.body) return [];
        const items = JSON.parse(resp.body);
        if (!Array.isArray(items)) return [];
        return items.slice(0, 8).map(function(item) {
          return {
            id: String(item.id || ""),
            title: String(item.trackName || item.name || ""),
            artist: String(item.artistName || ""),
            album: String(item.albumName || ""),
            durationMs: Math.round((item.duration || 0) * 1000)
          };
        });
      }

      function getLyrics(request) {
        const base = (request.config && request.config.endpoint) || "https://lrclib.net/api";
        const preferSynced = !request.config || request.config.preferSynced !== "false";
        if (request.songId) {
          const resp = Platform.http.get(base + "/get/" + encodeURIComponent(request.songId));
          if (resp.ok && resp.body) {
            const item = JSON.parse(resp.body);
            const chosen = (preferSynced && item.syncedLyrics) ? item.syncedLyrics : (item.plainLyrics || item.syncedLyrics || "");
            return { lyric: chosen };
          }
        }
        const url = base + "/get?artist_name=" + encodeURIComponent(request.artist || "") +
          "&track_name=" + encodeURIComponent(request.title || "") +
          "&album_name=" + encodeURIComponent(request.album || "");
        const fallback = Platform.http.get(url);
        if (fallback.ok && fallback.body) {
          const item = JSON.parse(fallback.body);
          const chosen = (preferSynced && item.syncedLyrics) ? item.syncedLyrics : (item.plainLyrics || item.syncedLyrics || "");
          return { lyric: chosen };
        }
        return { lyric: "" };
      }
      """.trimIndent()

    return InstalledLyricoPlugin(
      manifest = manifest,
      sourceCode = source,
      enabled = true,
      priority = 0,
      configValues = mapOf("endpoint" to "https://lrclib.net/api", "preferSynced" to "true"),
    )
  }
}
