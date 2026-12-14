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
  val type: String = "string", // string, password, boolean, select, number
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
  val description: String = "",
  val homepage: String = "",
  val capabilities: List<String> = listOf("lyrics"), // lyrics, tag, cover
  val supportedFormats: List<String> = listOf("ttml", "yrc", "elrc", "lrc"),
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
  val romanization: String? = null,
  val coverUrl: String? = null,
)

data class PluginCandidateMatch(
  val pluginId: String,
  val pluginName: String,
  val match: PluginSongMatch,
  val score: Int,
)

/**
 * Manages Replica0110/Lyrico compatible JavaScript plugins:
 * - Import .js or .zip packages via SAF
 * - Persist priority order, enabled state, and configSchema user values
 * - Bundles AMLL TTML (word-by-word TTML first!), NetEase YRC/TTML, and LRCLIB plugins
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

  private val httpClient: okhttp3.OkHttpClient =
    okhttp3.OkHttpClient.Builder()
      .connectTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
      .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
      .build()

  private fun createBuiltinList(): List<InstalledLyricoPlugin> =
    listOf(
      createBuiltinAmllTtmlPlugin(),
      createBuiltinNeteasePlugin(),
      createBuiltinQqLyricsPlugin(),
      createBuiltinLrclibPlugin(),
    )

  suspend fun initialize() =
    withContext(Dispatchers.IO) {
      val builtins = createBuiltinList()
      val existing =
        if (pluginsFile.exists()) {
          runCatching {
            json.decodeFromString<List<InstalledLyricoPlugin>>(pluginsFile.readText())
          }.getOrDefault(emptyList())
        } else {
          emptyList()
        }

      val merged =
        if (existing.isEmpty()) {
          builtins
        } else {
          val builtinMap = builtins.associateBy { it.manifest.id }
          val updatedExisting =
            existing.map { plugin ->
              val latest = builtinMap[plugin.manifest.id]
              if (latest != null) {
                val mergedConfig = latest.configValues + plugin.configValues
                plugin.copy(
                  manifest = latest.manifest,
                  sourceCode = latest.sourceCode,
                  configValues = mergedConfig,
                )
              } else {
                plugin
              }
            }.toMutableList()

          val existingIds = updatedExisting.map { it.manifest.id }.toSet()
          val newBuiltins = builtins.filterNot { it.manifest.id in existingIds }
          val combined =
            if (newBuiltins.any { it.manifest.id == "org.amll.ttml.lyrico.builtin" }) {
              newBuiltins + updatedExisting
            } else {
              updatedExisting + newBuiltins
            }
          combined.mapIndexed { idx, p -> p.copy(priority = idx) }
        }

      savePlugins(merged)
      _plugins.value = merged.sortedBy { it.priority }
    }

  suspend fun resetBuiltinPlugins() =
    withContext(Dispatchers.IO) {
      val builtins = createBuiltinList()
      val builtinIds = builtins.map { it.manifest.id }.toSet()
      val customOnly = _plugins.value.filterNot { it.manifest.id in builtinIds }
      val next = (builtins + customOnly).mapIndexed { idx, p -> p.copy(priority = idx) }
      savePlugins(next)
      _plugins.value = next
    }

  suspend fun importFromUri(uri: Uri): Result<InstalledLyricoPlugin> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes =
          context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected plugin file")
        val fallbackName =
          uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Custom Plugin"
        installFromBytes(bytes, fallbackName)
      }
    }

  suspend fun importFromUrl(url: String): Result<InstalledLyricoPlugin> =
    withContext(Dispatchers.IO) {
      runCatching {
        val trimmed = url.trim()
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) { "Invalid plugin URL" }
        val req = okhttp3.Request.Builder().url(trimmed).get().build()
        val bytes =
          httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
            resp.body?.bytes() ?: error("Empty plugin response")
          }
        val fallbackName =
          trimmed.substringBefore('?').substringAfterLast('/').substringBeforeLast('.').ifBlank { "URL Plugin" }
        installFromBytes(bytes, fallbackName)
      }
    }

  private fun installFromBytes(bytes: ByteArray, fallbackName: String): InstalledLyricoPlugin {
    var manifestJson: String? = null
    var sourceJs: String? = null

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
        parseManifestJson(manifestJson!!, fallbackName)
      } else {
        LyricoPluginManifest(
          id = "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
          name = fallbackName,
          description = "Replica0110/Lyrico compatible JS plugin",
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
    return installed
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
    preferredFormat: String = "ttml",
  ): List<PluginSongMatch> {
    val payload =
      buildRequestPayload(
        mapOf(
          "keyword" to "$title $artist".trim(),
          "title" to title,
          "artist" to artist,
          "album" to album,
          "preferredFormat" to preferredFormat,
        ),
        plugin.configValues,
      )
    val res = hostEngine.executePluginFunction(plugin.sourceCode, "searchSongs", payload).getOrNull()
      ?: return emptyList()
    return runCatching { json.decodeFromString<List<PluginSongMatch>>(res) }.getOrDefault(emptyList())
  }

  suspend fun searchAllEnabledPlugins(
    title: String,
    artist: String,
    album: String,
    onlyPluginId: String? = null,
    preferredFormat: String = "ttml",
  ): List<PluginCandidateMatch> =
    withContext(Dispatchers.IO) {
      val targets =
        _plugins.value
          .filter { (onlyPluginId != null && it.manifest.id == onlyPluginId) || (onlyPluginId == null && it.enabled) }
          .filter { it.manifest.capabilities.contains("lyrics") }
          .sortedBy { it.priority }

      val out = mutableListOf<PluginCandidateMatch>()
      for (plugin in targets) {
        val matches = searchSongs(plugin, title, artist, album, preferredFormat)
        matches.forEach { song ->
          val sc = scoreMatch(song, title, artist)
          out.add(
            PluginCandidateMatch(
              pluginId = plugin.manifest.id,
              pluginName = plugin.manifest.name,
              match = song,
              score = sc,
            )
          )
        }
      }
      out.sortedByDescending { it.score }
    }

  suspend fun testPluginSearch(
    pluginId: String,
    title: String,
    artist: String,
    preferredFormat: String = "ttml",
  ): Result<Pair<List<PluginSongMatch>, PluginLyricResult?>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val plugin =
          _plugins.value.firstOrNull { it.manifest.id == pluginId }
            ?: error("找不到插件 $pluginId")
        val matches = searchSongs(plugin, title, artist, "", preferredFormat)
        val firstLyric =
          matches.firstOrNull()?.let { m ->
            fetchLyrics(
              plugin = plugin,
              match = m,
              title = m.title.ifBlank { title },
              artist = m.artist.ifBlank { artist },
              album = m.album,
              preferredFormat = preferredFormat,
            )
          }
        matches to firstLyric
      }
    }

  suspend fun fetchLyrics(
    plugin: InstalledLyricoPlugin,
    match: PluginSongMatch,
    title: String,
    artist: String,
    album: String,
    preferredFormat: String = "ttml",
  ): PluginLyricResult? {
    val payload =
      buildRequestPayload(
        mapOf(
          "songId" to match.id,
          "id" to match.id,
          "title" to title,
          "artist" to artist,
          "album" to album,
          "preferredFormat" to preferredFormat,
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

  fun scoreMatch(
    candidate: PluginSongMatch,
    title: String,
    artist: String,
  ): Int {
    val cleanTitle = title.trim()
    val cleanArtist = artist.trim()
    var score = 0
    if (cleanTitle.isNotEmpty()) {
      if (candidate.title.equals(cleanTitle, ignoreCase = true)) score += 55
      else if (candidate.title.contains(cleanTitle, ignoreCase = true) || cleanTitle.contains(candidate.title, ignoreCase = true)) score += 30
    }
    if (cleanArtist.isNotEmpty()) {
      val primaryArtist = cleanArtist.split("/", ",", "&", "feat.", "ft.").firstOrNull()?.trim().orEmpty()
      if (candidate.artist.equals(cleanArtist, ignoreCase = true)) score += 45
      else if (primaryArtist.isNotEmpty() && candidate.artist.contains(primaryArtist, ignoreCase = true)) score += 25
    }
    return score.coerceIn(0, 100)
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

  private fun createBuiltinAmllTtmlPlugin(): InstalledLyricoPlugin {
    val manifest =
      LyricoPluginManifest(
        id = "org.amll.ttml.lyrico.builtin",
        name = "AMLL TTML 逐字歌词库",
        versionName = "1.0.0",
        versionCode = 1,
        author = "amll-dev / Lyrico Spec",
        apiVersion = 5,
        description = "最先检索 AMLL 社区精准 TTML 逐字双语和声时间轴（支持 jsDelivr / GitHub Raw），缺失时自动回退网易云 YRC / LRC",
        homepage = "https://github.com/amll-dev/amll-ttml-db",
        capabilities = listOf("lyrics", "cover"),
        supportedFormats = listOf("ttml", "yrc", "lrc"),
        configSchema =
          listOf(
            PluginConfigField(
              key = "ttmlMirrorBase",
              name = "AMLL TTML 镜像根地址",
              type = "string",
              defaultValue = "https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics",
              description = "默认使用 jsDelivr CDN，可切换 raw.githubusercontent.com",
            ),
            PluginConfigField(
              key = "enableFallbackMirror",
              name = "主镜像缺失时回退 GitHub Raw",
              type = "boolean",
              defaultValue = "true",
              description = "若 CDN 尚未命中该曲目，继续查询 GitHub Raw 与网易云 YRC",
            ),
            PluginConfigField(
              key = "searchLimit",
              name = "搜索候选数量",
              type = "select",
              defaultValue = "8",
              options = listOf("5", "8", "12"),
              description = "解析曲目 ID 的最大候选数量",
            ),
          ),
      )

    val source =
      """
      function searchSongs(request) {
        try {
          const limit = parseInt((request.config && request.config.searchLimit) || "8", 10) || 8;
          const kw = encodeURIComponent(request.keyword || ((request.title || "") + " " + (request.artist || "")));
          const url = "https://music.163.com/api/cloudsearch/pc?s=" + kw + "&type=1&offset=0&limit=" + limit;
          const resp = Platform.http.get(url, { "Referer": "https://music.163.com/" });
          if (!resp.ok || !resp.body) return [];
          const data = JSON.parse(resp.body);
          const songs = (data && data.result && data.result.songs) || [];
          return songs.map(function(s) {
            const arList = Array.isArray(s.ar) ? s.ar : (Array.isArray(s.artists) ? s.artists : []);
            const artistNames = arList.map(function(a) { return a.name || ""; }).filter(Boolean).join(" / ");
            const alObj = s.al || s.album || {};
            return {
              id: String(s.id || ""),
              title: String(s.name || ""),
              artist: artistNames,
              album: String(alObj.name || ""),
              durationMs: Number(s.dt || s.duration || 0),
              coverUrl: alObj.picUrl ? String(alObj.picUrl) : null
            };
          });
        } catch (e) {
          return [];
        }
      }

      function fetchAmllTtml(songId, config) {
        const base = ((config && config.ttmlMirrorBase) || "https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics").replace(/\/+$/, "");
        const urls = [base + "/" + encodeURIComponent(songId) + ".ttml"];
        if (!config || config.enableFallbackMirror !== "false") {
          const rawUrl = "https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/ncm-lyrics/" + encodeURIComponent(songId) + ".ttml";
          if (urls.indexOf(rawUrl) === -1) urls.push(rawUrl);
        }
        for (var i = 0; i < urls.length; i++) {
          const resp = Platform.http.get(urls[i]);
          if (resp.ok && resp.body && resp.body.indexOf("<tt") !== -1) {
            return resp.body;
          }
        }
        return null;
      }

      function getLyrics(request) {
        try {
          if (!request.songId) return { lyric: "" };
          const fmt = (request.preferredFormat || "ttml").toLowerCase();
          var ttmlBody = null;
          if (fmt === "ttml" || fmt === "auto") {
            ttmlBody = fetchAmllTtml(request.songId, request.config || {});
          }
          // Also fetch auxiliary translation / YRC fallback from NetEase
          const url = "https://music.163.com/api/song/lyric?id=" + encodeURIComponent(request.songId) +
            "&lv=-1&kv=-1&tv=-1&rv=-1&yv=-1&ytv=-1&yrv=-1";
          const resp = Platform.http.get(url, { "Referer": "https://music.163.com/" });
          var mainLyric = "";
          var trans = null;
          var roma = null;
          if (resp.ok && resp.body) {
            const data = JSON.parse(resp.body);
            const yrcText = (data.yrc && data.yrc.lyric) ? String(data.yrc.lyric) : "";
            const lrcText = (data.lrc && data.lrc.lyric) ? String(data.lrc.lyric) : "";
            mainLyric = (fmt === "lrc") ? (lrcText || yrcText) : (yrcText || lrcText);
            trans = (data.ytlrc && data.ytlrc.lyric) || (data.tlyric && data.tlyric.lyric) || null;
            roma = (data.yromalrc && data.yromalrc.lyric) || (data.romalrc && data.romalrc.lyric) || null;
          }
          return {
            ttml: ttmlBody,
            lyric: mainLyric,
            translation: trans,
            romanization: roma
          };
        } catch (e) {
          return { lyric: "" };
        }
      }

      function searchCovers(request) {
        return searchSongs(request);
      }
      """.trimIndent()

    return InstalledLyricoPlugin(
      manifest = manifest,
      sourceCode = source,
      enabled = true,
      priority = 0,
      configValues =
        mapOf(
          "ttmlMirrorBase" to "https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics",
          "enableFallbackMirror" to "true",
          "searchLimit" to "8",
        ),
    )
  }

  private fun createBuiltinLrclibPlugin(): InstalledLyricoPlugin {
    val manifest =
      LyricoPluginManifest(
        id = "org.lrclib.lyrico.builtin",
        name = "LRCLIB Open Lyrics",
        versionName = "1.3.0",
        versionCode = 3,
        author = "AuraMusic · Lyrico Bridge",
        apiVersion = 5,
        description = "免鉴权开源逐行/同步 LRC 曲库，欧美与日韩独立曲目覆盖极佳",
        homepage = "https://lrclib.net",
        capabilities = listOf("lyrics", "tag"),
        supportedFormats = listOf("lrc", "txt"),
        configSchema =
          listOf(
            PluginConfigField(
              key = "endpoint",
              name = "LRCLIB API 地址",
              type = "string",
              defaultValue = "https://lrclib.net/api",
              description = "可替换为自建 LRCLIB 镜像节点",
            ),
            PluginConfigField(
              key = "preferSynced",
              name = "优先返回带时间轴歌词",
              type = "boolean",
              defaultValue = "true",
              description = "开启后优先使用 syncedLyrics，缺失时回退纯文本",
            ),
            PluginConfigField(
              key = "useExactFallback",
              name = "启用曲名+艺人+专辑精准回退",
              type = "boolean",
              defaultValue = "true",
              description = "当 ID 获取失败时调用 /get 精确匹配",
            ),
            PluginConfigField(
              key = "searchLimit",
              name = "单次搜索候选数",
              type = "select",
              defaultValue = "8",
              options = listOf("5", "8", "12", "20"),
              description = "手动搜词与自动匹配返回的最多候选条数",
            ),
          ),
      )

    val source =
      """
      function searchSongs(request) {
        try {
          const base = (request.config && request.config.endpoint) || "https://lrclib.net/api";
          const limit = parseInt((request.config && request.config.searchLimit) || "8", 10) || 8;
          const q = encodeURIComponent(request.keyword || ((request.title || "") + " " + (request.artist || "")));
          const resp = Platform.http.get(base + "/search?q=" + q);
          if (!resp.ok || !resp.body) return [];
          const items = JSON.parse(resp.body);
          if (!Array.isArray(items)) return [];
          return items.slice(0, limit).map(function(item) {
            return {
              id: String(item.id || ""),
              title: String(item.trackName || item.name || ""),
              artist: String(item.artistName || ""),
              album: String(item.albumName || ""),
              durationMs: Math.round((item.duration || 0) * 1000)
            };
          });
        } catch (e) {
          return [];
        }
      }

      function getLyrics(request) {
        try {
          const base = (request.config && request.config.endpoint) || "https://lrclib.net/api";
          const preferSynced = !request.config || request.config.preferSynced !== "false";
          const exactFallback = !request.config || request.config.useExactFallback !== "false";
          if (request.songId) {
            const resp = Platform.http.get(base + "/get/" + encodeURIComponent(request.songId));
            if (resp.ok && resp.body) {
              const item = JSON.parse(resp.body);
              const chosen = (preferSynced && item.syncedLyrics) ? item.syncedLyrics : (item.plainLyrics || item.syncedLyrics || "");
              return { lyric: chosen };
            }
          }
          if (exactFallback) {
            const url = base + "/get?artist_name=" + encodeURIComponent(request.artist || "") +
              "&track_name=" + encodeURIComponent(request.title || "") +
              "&album_name=" + encodeURIComponent(request.album || "");
            const fallback = Platform.http.get(url);
            if (fallback.ok && fallback.body) {
              const item = JSON.parse(fallback.body);
              const chosen = (preferSynced && item.syncedLyrics) ? item.syncedLyrics : (item.plainLyrics || item.syncedLyrics || "");
              return { lyric: chosen };
            }
          }
        } catch (e) {}
        return { lyric: "" };
      }
      """.trimIndent()

    return InstalledLyricoPlugin(
      manifest = manifest,
      sourceCode = source,
      enabled = true,
      priority = 2,
      configValues =
        mapOf(
          "endpoint" to "https://lrclib.net/api",
          "preferSynced" to "true",
          "useExactFallback" to "true",
          "searchLimit" to "8",
        ),
    )
  }

  private fun createBuiltinNeteasePlugin(): InstalledLyricoPlugin {
    val manifest =
      LyricoPluginManifest(
        id = "org.netease.lyrico.builtin",
        name = "网易云多格式歌词 (TTML 优先 + YRC + 译文)",
        versionName = "1.2.0",
        versionCode = 2,
        author = "Replica0110/Lyrico Spec",
        apiVersion = 5,
        description = "遵循 Replica0110/Lyrico 格式规范：默认最先检索 TTML 逐字歌词，其次回退 YRC 逐字与 LRC 译文/罗马音，并支持抓取专辑封面",
        homepage = "https://github.com/Replica0110/Lyrico",
        capabilities = listOf("lyrics", "cover", "tag"),
        supportedFormats = listOf("ttml", "yrc", "lrc"),
        configSchema =
          listOf(
            PluginConfigField(
              key = "apiBase",
              name = "音乐接口域名",
              type = "string",
              defaultValue = "https://music.163.com",
              description = "默认直连官方公开只读接口，也可配置反代地址",
            ),
            PluginConfigField(
              key = "tryTtmlFirst",
              name = "最先尝试 AMLL TTML 逐字格式",
              type = "boolean",
              defaultValue = "true",
              description = "开启后按歌曲 ID 优先匹配 TTML 逐字文件",
            ),
            PluginConfigField(
              key = "preferWordByWord",
              name = "回退时优先使用 YRC 逐字歌词",
              type = "boolean",
              defaultValue = "true",
              description = "未命中 TTML 时优先返回 YRC 逐字卡拉OK时间轴",
            ),
            PluginConfigField(
              key = "includeTranslation",
              name = "附加翻译歌词 (tlyric)",
              type = "boolean",
              defaultValue = "true",
              description = "自动将双语翻译合并至主歌词下方",
            ),
            PluginConfigField(
              key = "includeRomanization",
              name = "附加罗马音/粤拼 (romalrc)",
              type = "boolean",
              defaultValue = "true",
              description = "为日韩或外语曲目附加音译行",
            ),
            PluginConfigField(
              key = "searchLimit",
              name = "候选返回数量",
              type = "select",
              defaultValue = "10",
              options = listOf("5", "10", "15"),
              description = "手动搜词展示的最大结果条数",
            ),
          ),
      )

    val source =
      """
      function searchSongs(request) {
        try {
          const base = (request.config && request.config.apiBase) || "https://music.163.com";
          const limit = parseInt((request.config && request.config.searchLimit) || "10", 10) || 10;
          const kw = encodeURIComponent(request.keyword || ((request.title || "") + " " + (request.artist || "")));
          const url = base + "/api/cloudsearch/pc?s=" + kw + "&type=1&offset=0&limit=" + limit;
          const resp = Platform.http.get(url, { "Referer": "https://music.163.com/" });
          if (!resp.ok || !resp.body) return [];
          const data = JSON.parse(resp.body);
          const songs = (data && data.result && data.result.songs) || [];
          return songs.map(function(s) {
            const arList = Array.isArray(s.ar) ? s.ar : (Array.isArray(s.artists) ? s.artists : []);
            const artistNames = arList.map(function(a) { return a.name || ""; }).filter(Boolean).join(" / ");
            const alObj = s.al || s.album || {};
            return {
              id: String(s.id || ""),
              title: String(s.name || ""),
              artist: artistNames,
              album: String(alObj.name || ""),
              durationMs: Number(s.dt || s.duration || 0),
              coverUrl: alObj.picUrl ? String(alObj.picUrl) : null
            };
          });
        } catch (e) {
          return [];
        }
      }

      function getLyrics(request) {
        try {
          const base = (request.config && request.config.apiBase) || "https://music.163.com";
          const fmt = (request.preferredFormat || "ttml").toLowerCase();
          const tryTtml = (fmt === "ttml" || fmt === "auto") && (!request.config || request.config.tryTtmlFirst !== "false");
          const preferYrc = fmt === "yrc" || (fmt !== "lrc" && (!request.config || request.config.preferWordByWord !== "false"));
          const withTrans = !request.config || request.config.includeTranslation !== "false";
          const withRoma = !request.config || request.config.includeRomanization !== "false";
          if (!request.songId) return { lyric: "" };

          var ttmlText = null;
          if (tryTtml) {
            const cdnResp = Platform.http.get("https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics/" + encodeURIComponent(request.songId) + ".ttml");
            if (cdnResp.ok && cdnResp.body && cdnResp.body.indexOf("<tt") !== -1) {
              ttmlText = cdnResp.body;
            }
          }

          const url = base + "/api/song/lyric?id=" + encodeURIComponent(request.songId) +
            "&lv=-1&kv=-1&tv=-1&rv=-1&yv=-1&ytv=-1&yrv=-1";
          const resp = Platform.http.get(url, { "Referer": "https://music.163.com/" });
          var mainLyric = "";
          var trans = null;
          var roma = null;
          if (resp.ok && resp.body) {
            const data = JSON.parse(resp.body);
            const yrcText = (data.yrc && data.yrc.lyric) ? String(data.yrc.lyric) : "";
            const lrcText = (data.lrc && data.lrc.lyric) ? String(data.lrc.lyric) : "";
            mainLyric = (preferYrc && yrcText.length > 0) ? yrcText : (lrcText || yrcText || "");
            trans = withTrans ? ((data.ytlrc && data.ytlrc.lyric) || (data.tlyric && data.tlyric.lyric) || null) : null;
            roma = withRoma ? ((data.yromalrc && data.yromalrc.lyric) || (data.romalrc && data.romalrc.lyric) || null) : null;
          }
          return {
            ttml: ttmlText,
            lyric: mainLyric,
            translation: trans,
            romanization: roma
          };
        } catch (e) {
          return { lyric: "" };
        }
      }

      function searchCovers(request) {
        return searchSongs(request);
      }
      """.trimIndent()

    return InstalledLyricoPlugin(
      manifest = manifest,
      sourceCode = source,
      enabled = true,
      priority = 1,
      configValues =
        mapOf(
          "apiBase" to "https://music.163.com",
          "tryTtmlFirst" to "true",
          "preferWordByWord" to "true",
          "includeTranslation" to "true",
          "includeRomanization" to "true",
          "searchLimit" to "10",
        ),
    )
  }

  private fun createBuiltinQqLyricsPlugin(): InstalledLyricoPlugin {
    val manifest =
      LyricoPluginManifest(
        id = "org.qqmusic.lyrico.builtin",
        name = "QQ 音乐歌词源 (QRC 逐字 / LRC + 译文)",
        versionName = "1.1.0",
        versionCode = 1,
        author = "Replica0110/Lyrico-Plugins",
        apiVersion = 5,
        description = "兼容 Replica0110/Lyrico-Plugins 规范：检索 QQ 音乐官方曲库，优先提取 LRC/译文及高清专辑封面",
        homepage = "https://github.com/Replica0110/Lyrico-Plugins",
        capabilities = listOf("lyrics", "cover", "tag"),
        supportedFormats = listOf("lrc", "qrc"),
        configSchema =
          listOf(
            PluginConfigField(
              key = "includeTranslation",
              name = "合并官方双语译文",
              type = "boolean",
              defaultValue = "true",
              description = "自动附带 QQ 音乐官方中文译文",
            ),
            PluginConfigField(
              key = "searchLimit",
              name = "候选曲目数量",
              type = "select",
              defaultValue = "8",
              options = listOf("5", "8", "12"),
              description = "单次关键词搜索返回的最多结果数量",
            ),
          ),
      )

    val source =
      """
      function searchSongs(request) {
        try {
          const limit = parseInt((request.config && request.config.searchLimit) || "8", 10) || 8;
          const kw = request.keyword || ((request.title || "") + " " + (request.artist || "")).trim();
          const payload = {
            comm: { ct: "19", cv: "1859" },
            req: {
              module: "music.search.SearchCgiService",
              method: "DoSearchForQQMusicDesktop",
              param: { num_per_page: limit, page_num: 1, query: kw, search_type: 0 }
            }
          };
          const resp = Platform.http.post(
            "https://u.y.qq.com/cgi-bin/musicu.fcg",
            JSON.stringify(payload),
            { "Referer": "https://y.qq.com/", "Content-Type": "application/json; charset=utf-8" }
          );
          if (!resp.ok || !resp.body) return [];
          const root = JSON.parse(resp.body);
          const list = (root.req && root.req.data && root.req.data.body && root.req.data.body.song && root.req.data.body.song.list) || [];
          return list.map(function(s) {
            const ar = Array.isArray(s.singer) ? s.singer.map(function(a) { return a.name || ""; }).filter(Boolean).join(" / ") : "";
            const al = s.album || {};
            const albMid = al.mid || "";
            return {
              id: String(s.mid || s.songmid || ""),
              title: String(s.name || s.songname || ""),
              artist: ar,
              album: String(al.name || ""),
              durationMs: Number((s.interval || 0) * 1000),
              coverUrl: albMid ? ("https://y.gtimg.cn/music/photo_new/T002R500x500M000" + albMid + ".jpg") : null
            };
          });
        } catch (e) {
          return [];
        }
      }

      function getLyrics(request) {
        try {
          const songMid = request.songId || request.id || "";
          if (!songMid) return { lyric: "" };
          const withTrans = !request.config || request.config.includeTranslation !== "false";
          const url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=" +
            encodeURIComponent(songMid) + "&format=json&nobase64=1";
          const resp = Platform.http.get(url, { "Referer": "https://y.qq.com/" });
          if (!resp.ok || !resp.body) return { lyric: "" };
          const data = JSON.parse(resp.body);
          return {
            lyric: String(data.lyric || ""),
            translation: withTrans ? (data.trans || null) : null
          };
        } catch (e) {
          return { lyric: "" };
        }
      }

      function searchCovers(request) {
        return searchSongs(request);
      }
      """.trimIndent()

    return InstalledLyricoPlugin(
      manifest = manifest,
      sourceCode = source,
      enabled = true,
      priority = 2,
      configValues =
        mapOf(
          "includeTranslation" to "true",
          "searchLimit" to "8",
        ),
    )
  }

  companion object {
    private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Parses both AuraMusic native manifests and upstream Replica0110/Lyrico `manifest.json`
     * (`fields`, `label`, `hint`, `version`, `capabilities`, `formats`).
     */
    fun parseManifestJson(rawJson: String, fallbackName: String = "Custom Plugin"): LyricoPluginManifest {
      val direct = runCatching { lenientJson.decodeFromString<LyricoPluginManifest>(rawJson) }.getOrNull()
      val root = runCatching { lenientJson.parseToJsonElement(rawJson) }.getOrNull() as? kotlinx.serialization.json.JsonObject
      if (root == null) {
        return direct ?: LyricoPluginManifest(
          id = "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
          name = fallbackName,
        )
      }

      fun str(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { k ->
          (root[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        }

      fun strList(vararg keys: String): List<String>? =
        keys.firstNotNullOfOrNull { k ->
          val arr = root[k] as? kotlinx.serialization.json.JsonArray ?: return@firstNotNullOfOrNull null
          arr.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { s -> s.isNotBlank() } }
        }

      val fieldsArr =
        (root["configSchema"] as? kotlinx.serialization.json.JsonArray)
          ?: (root["fields"] as? kotlinx.serialization.json.JsonArray)

      val parsedSchema =
        fieldsArr?.mapNotNull { elem ->
          val obj = elem as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
          val key = (obj["key"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapNotNull null
          val label =
            (obj["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content
              ?: (obj["label"] as? kotlinx.serialization.json.JsonPrimitive)?.content
              ?: key
          val type = (obj["type"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "string"
          val defVal =
            (obj["defaultValue"] as? kotlinx.serialization.json.JsonPrimitive)?.content
              ?: (obj["default"] as? kotlinx.serialization.json.JsonPrimitive)?.content
              ?: ""
          val desc =
            (obj["description"] as? kotlinx.serialization.json.JsonPrimitive)?.content
              ?: (obj["hint"] as? kotlinx.serialization.json.JsonPrimitive)?.content
              ?: ""
          val opts =
            (obj["options"] as? kotlinx.serialization.json.JsonArray)
              ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
              .orEmpty()
          PluginConfigField(
            key = key,
            name = label,
            type = type,
            defaultValue = defVal,
            description = desc,
            options = opts,
          )
        } ?: direct?.configSchema.orEmpty()

      val id = str("id") ?: direct?.id ?: "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
      val name = str("name", "label") ?: direct?.name ?: fallbackName
      val verName = str("versionName", "version") ?: direct?.versionName ?: "1.0.0"
      val verCode =
        (root["versionCode"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
          ?: direct?.versionCode
          ?: 1
      val apiVer =
        (root["apiVersion"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
          ?: direct?.apiVersion
          ?: 5

      return LyricoPluginManifest(
        id = id,
        name = name,
        versionName = verName,
        versionCode = verCode,
        author = str("author") ?: direct?.author ?: "Replica0110/Lyrico",
        apiVersion = apiVer,
        description = str("description", "hint") ?: direct?.description.orEmpty(),
        homepage = str("homepage", "url") ?: direct?.homepage.orEmpty(),
        capabilities = strList("capabilities") ?: direct?.capabilities ?: listOf("lyrics"),
        supportedFormats = strList("supportedFormats", "formats") ?: direct?.supportedFormats ?: listOf("ttml", "lrc"),
        configSchema = parsedSchema,
      )
    }
  }
}
