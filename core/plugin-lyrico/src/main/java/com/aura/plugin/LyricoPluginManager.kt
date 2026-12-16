package com.aura.plugin

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.zip.ZipInputStream

@Serializable
data class PluginConfigField(
  val key: String,
  val name: String,
  val type: String = "string", // string, password, boolean, switch, select, dropdown, number
  val defaultValue: String = "",
  val description: String = "",
  val options: List<String> = emptyList(),
  val optionLabels: Map<String, String> = emptyMap(),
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
  val capabilities: List<String> = listOf("lyrics"), // supports both legacy lyrics/tag/cover and v5 searchSongs/getLyrics/searchCovers
  val supportedFormats: List<String> = listOf("ttml", "yrc", "elrc", "lrc"),
  val configSchema: List<PluginConfigField> = emptyList(),
  val includeDirs: List<String> = emptyList(),
  val entry: String = "source.js",
  val minHostApiVersion: Int = 1,
  val scriptType: String = "script",
) {
  fun supportsLyricsSearch(): Boolean =
    capabilities.isEmpty() ||
      capabilities.any {
        it.equals("lyrics", ignoreCase = true) ||
          it.equals("lyric", ignoreCase = true) ||
          it.equals("searchSongs", ignoreCase = true) ||
          it.equals("getLyrics", ignoreCase = true)
      }

  fun supportsCoverSearch(): Boolean =
    capabilities.any {
      it.equals("cover", ignoreCase = true) ||
        it.equals("covers", ignoreCase = true) ||
        it.equals("searchCovers", ignoreCase = true)
    }
}

@Serializable
data class InstalledLyricoPlugin(
  val manifest: LyricoPluginManifest,
  val sourceCode: String,
  val enabled: Boolean = true,
  val priority: Int = 0,
  val configValues: Map<String, String> = emptyMap(),
  val scriptParts: List<PluginScriptPart> = emptyList(),
  val i18nCatalogs: Map<String, Map<String, String>> = emptyMap(),
  val defaultLocale: String = "en",
) {
  fun effectiveScriptParts(): List<PluginScriptPart> =
    if (scriptParts.isNotEmpty()) {
      scriptParts
    } else {
      listOf(PluginScriptPart(manifest.entry.ifBlank { "source.js" }, sourceCode))
    }

  fun toRuntimeConfig(preferredLocales: List<String> = listOf("zh-Hans", "zh", "en")): PluginRuntimeConfig =
    PluginRuntimeConfig(
      pluginId = manifest.id,
      pluginName = manifest.name,
      scriptParts = effectiveScriptParts(),
      i18nCatalogs = i18nCatalogs,
      defaultLocale = defaultLocale,
      preferredLocales = preferredLocales,
    )
}

@Serializable
data class PluginSongMatch(
  val id: String = "",
  val title: String = "",
  val artist: String = "",
  val album: String = "",
  val durationMs: Long = 0L,
  val coverUrl: String? = null,
  val date: String = "",
  val trackNumber: String = "",
  val discNumber: String = "",
  val fields: Map<String, String> = emptyMap(),
  val internal: Map<String, String> = emptyMap(),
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

data class PluginSearchReport(
  val candidates: List<PluginCandidateMatch>,
  val errors: Map<String, String> = emptyMap(),
)

/**
 * Manages Replica0110/Lyrico compatible JavaScript plugins (API v1–v5):
 * - Import .js or multi-file .zip packages (`manifest.json`, `includeDirs`, `entry`, `locales/`) via SAF or URL
 * - Persist priority order, enabled state, and dynamic manifest config values
 * - Bundles AMLL TTML (word-by-word TTML first!), NetEase YRC/TTML, QQ Music, and LRCLIB plugins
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
                  scriptParts = latest.scriptParts,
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

  fun installFromBytes(
    bytes: ByteArray,
    fallbackName: String,
    preferredLocales: List<String> = listOf("zh-Hans", "zh", "en"),
  ): InstalledLyricoPlugin {
    val parsedPackage = parsePluginPackageBytes(bytes, fallbackName, preferredLocales)
    val manifest = parsedPackage.manifest
    val defaults = manifest.configSchema.associate { it.key to it.defaultValue }
    val current = _plugins.value.filterNot { it.manifest.id == manifest.id }.toMutableList()
    val installed =
      InstalledLyricoPlugin(
        manifest = manifest,
        sourceCode = parsedPackage.combinedSource,
        enabled = true,
        priority = current.size,
        configValues = defaults,
        scriptParts = parsedPackage.scriptParts,
        i18nCatalogs = parsedPackage.i18nCatalogs,
        defaultLocale = parsedPackage.defaultLocale,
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
  ): List<PluginSongMatch> =
    searchSongsDetailed(plugin, title, artist, album, preferredFormat).getOrDefault(emptyList())

  suspend fun searchSongsDetailed(
    plugin: InstalledLyricoPlugin,
    title: String,
    artist: String,
    album: String,
    preferredFormat: String = "ttml",
  ): Result<List<PluginSongMatch>> =
    withContext(Dispatchers.IO) {
      val payload =
        buildSearchRequestPayload(
          keyword = "$title $artist".trim(),
          title = title,
          artist = artist,
          album = album,
          preferredFormat = preferredFormat,
          config = plugin.configValues,
        )
      val outcome =
        hostEngine.executePluginBundle(
          bundle = plugin.toRuntimeConfig(),
          functionName = "searchSongs",
          requestJson = payload,
        ).getOrElse { err ->
          return@withContext Result.failure(err)
        }
      val raw = outcome.rawJson
      if (raw.contains("\"__missing\":true")) {
        return@withContext Result.failure(IllegalStateException("插件未定义 searchSongs 函数"))
      }
      val parsed = parseSongResults(raw)
      if (parsed.isFailure) {
        return@withContext Result.failure(
          parsed.exceptionOrNull() ?: IllegalStateException("searchSongs 返回格式无法解析"),
        )
      }
      val list = parsed.getOrDefault(emptyList())
      if (list.isEmpty()) {
        val fatalLog = outcome.logs.lastOrNull { it.startsWith("[ERROR]") || it.startsWith("[WARN]") }
        if (fatalLog != null && raw.trim() == "[]") {
          runCatching { Log.d("LyricoPluginMgr", "${plugin.manifest.name} empty search with log: $fatalLog") }
        }
      }
      Result.success(list)
    }

  suspend fun searchAllEnabledPlugins(
    title: String,
    artist: String,
    album: String,
    onlyPluginId: String? = null,
    preferredFormat: String = "ttml",
  ): List<PluginCandidateMatch> =
    searchAllEnabledPluginsDetailed(title, artist, album, onlyPluginId, preferredFormat).candidates

  suspend fun searchAllEnabledPluginsDetailed(
    title: String,
    artist: String,
    album: String,
    onlyPluginId: String? = null,
    preferredFormat: String = "ttml",
  ): PluginSearchReport =
    withContext(Dispatchers.IO) {
      val targets =
        _plugins.value
          .filter { (onlyPluginId != null && it.manifest.id == onlyPluginId) || (onlyPluginId == null && it.enabled) }
          .filter { it.manifest.supportsLyricsSearch() }
          .sortedBy { it.priority }

      val out = mutableListOf<PluginCandidateMatch>()
      val errors = LinkedHashMap<String, String>()
      for (plugin in targets) {
        val res = searchSongsDetailed(plugin, title, artist, album, preferredFormat)
        res.onSuccess { matches ->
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
        }.onFailure { err ->
          val msg = err.message ?: err.javaClass.simpleName
          errors[plugin.manifest.name] = msg
          runCatching { Log.w("LyricoPluginMgr", "Plugin ${plugin.manifest.id} search failed: $msg", err) }
        }
      }
      PluginSearchReport(
        candidates = out.sortedByDescending { it.score },
        errors = errors,
      )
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
        val matches =
          searchSongsDetailed(plugin, title, artist, "", preferredFormat)
            .getOrThrow()
        val firstLyric =
          matches.firstOrNull()?.let { m ->
            fetchLyricsDetailed(
              plugin = plugin,
              match = m,
              title = m.title.ifBlank { title },
              artist = m.artist.ifBlank { artist },
              album = m.album,
              preferredFormat = preferredFormat,
            ).getOrThrow()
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
  ): PluginLyricResult? =
    fetchLyricsDetailed(plugin, match, title, artist, album, preferredFormat).getOrNull()

  suspend fun fetchLyricsDetailed(
    plugin: InstalledLyricoPlugin,
    match: PluginSongMatch,
    title: String,
    artist: String,
    album: String,
    preferredFormat: String = "ttml",
  ): Result<PluginLyricResult?> =
    withContext(Dispatchers.IO) {
      val payload =
        buildLyricsRequestPayload(
          match = match,
          title = title,
          artist = artist,
          album = album,
          preferredFormat = preferredFormat,
          config = plugin.configValues,
        )
      val outcome =
        hostEngine.executePluginBundle(
          bundle = plugin.toRuntimeConfig(),
          functionName = "getLyrics",
          requestJson = payload,
        ).getOrElse { err ->
          return@withContext Result.failure(err)
        }
      val raw = outcome.rawJson
      if (raw.contains("\"__missing\":true")) {
        return@withContext Result.failure(IllegalStateException("插件未定义 getLyrics 函数"))
      }
      parseLyricsPayload(raw, preferredFormat)
    }

  suspend fun fetchCoverUrl(
    plugin: InstalledLyricoPlugin,
    title: String,
    artist: String,
    album: String,
  ): String? {
    if (!plugin.manifest.supportsCoverSearch()) return null
    val payload =
      buildSearchRequestPayload(
        keyword = "$artist $album $title".trim(),
        title = title,
        artist = artist,
        album = album,
        preferredFormat = "ttml",
        config = plugin.configValues,
      )
    val outcome =
      hostEngine.executePluginBundle(
        bundle = plugin.toRuntimeConfig(),
        functionName = "searchCovers",
        requestJson = payload,
      ).getOrNull() ?: return null
    val raw = outcome.rawJson
    if (raw.contains("\"__missing\":true")) return null
    val matches = parseSongResults(raw).getOrNull()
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

  private fun buildSearchRequestPayload(
    keyword: String,
    title: String,
    artist: String,
    album: String,
    preferredFormat: String,
    config: Map<String, String>,
  ): String =
    buildJsonObject {
      put("keyword", keyword)
      put("title", title)
      put("artist", artist)
      put("album", album)
      put("page", 1)
      put("pageSize", (config["searchLimit"]?.toIntOrNull() ?: 10).coerceIn(1, 30))
      put("separator", "/")
      put("preferredFormat", preferredFormat)
      put("metadata", config["metadata_details"]?.equals("false", ignoreCase = true) != true)
      put("config", configJsonObject(config))
    }.toString()

  private fun buildLyricsRequestPayload(
    match: PluginSongMatch,
    title: String,
    artist: String,
    album: String,
    preferredFormat: String,
    config: Map<String, String>,
  ): String {
    val songId = match.id.ifBlank { "local-song" }
    val resolvedTitle = match.title.ifBlank { title }
    val resolvedArtist = match.artist.ifBlank { artist }
    val resolvedAlbum = match.album.ifBlank { album }.ifBlank { resolvedTitle }
    val resolvedDate = match.date.ifBlank { match.fields["date"].orEmpty() }.ifBlank { "0000" }
    val fieldsObj =
      buildJsonObject {
        match.fields.forEach { (k, v) -> put(k, v) }
        put("title", resolvedTitle)
        put("artist", resolvedArtist)
        put("album", resolvedAlbum)
        if (resolvedDate.isNotBlank()) put("date", resolvedDate)
      }
    val internalObj =
      buildJsonObject {
        match.internal.forEach { (k, v) -> put(k, v) }
      }
    val songObj =
      buildJsonObject {
        put("id", songId)
        put("title", resolvedTitle)
        put("artist", resolvedArtist)
        put("album", resolvedAlbum)
        put("duration", match.durationMs)
        put("date", resolvedDate)
        if (match.trackNumber.isNotBlank()) put("trackNumber", match.trackNumber)
        if (match.discNumber.isNotBlank()) put("discNumber", match.discNumber)
        if (!match.coverUrl.isNullOrBlank()) put("picUrl", match.coverUrl)
        put("fields", fieldsObj)
        put("internal", internalObj)
      }

    return buildJsonObject {
      put("songId", songId)
      put("id", songId)
      put("keyword", "$resolvedTitle $resolvedArtist".trim())
      put("title", resolvedTitle)
      put("artist", resolvedArtist)
      put("album", resolvedAlbum)
      put("page", 1)
      put("pageSize", 5)
      put("separator", "/")
      put("metadata", false)
      put("preferredFormat", preferredFormat)
      put("song", songObj)
      put("config", configJsonObject(config))
    }.toString()
  }

  private fun configJsonObject(config: Map<String, String>): JsonObject =
    buildJsonObject {
      config.forEach { (k, v) ->
        when {
          v.equals("true", ignoreCase = true) -> put(k, true)
          v.equals("false", ignoreCase = true) -> put(k, false)
          else -> put(k, v)
        }
      }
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
        versionName = "1.1.0",
        versionCode = 2,
        author = "amll-dev / Lyrico Spec",
        apiVersion = 5,
        description = "优先检索 AMLL 官方库与镜像 TTML 逐字双语和声时间轴，缺失时自动回退网易云 YRC / LRC",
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
        const limit = parseInt((request.config && request.config.searchLimit) || "8", 10) || 8;
        const kw = encodeURIComponent(request.keyword || ((request.title || "") + " " + (request.artist || "")));
        const url = "https://music.163.com/api/cloudsearch/pc?s=" + kw + "&type=1&offset=0&limit=" + limit;
        const resp = Platform.http.get(url, { headers: { "Referer": "https://music.163.com/", "User-Agent": "Mozilla/5.0" } });
        if (!resp.ok || !resp.body) {
          throw new Error("AMLL 曲目检索失败: HTTP " + (resp.code || resp.status || 0) + " " + (resp.error || ""));
        }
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
            coverUrl: alObj.picUrl ? String(alObj.picUrl) : null,
            internal: { albumId: String(alObj.id || "") }
          };
        });
      }

      function fetchAmllTtml(songId, config) {
        const base = ((config && config.ttmlMirrorBase) || "https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics").replace(/\/+$/, "");
        const urls = [base + "/" + encodeURIComponent(songId) + ".ttml"];
        if (!config || (config.enableFallbackMirror !== false && config.enableFallbackMirror !== "false")) {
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
        const sid = request.songId || (request.song && request.song.id) || "";
        if (!sid) return { lyric: "" };
        const fmt = (request.preferredFormat || "ttml").toLowerCase();
        var ttmlBody = null;
        if (fmt === "ttml" || fmt === "auto") {
          ttmlBody = fetchAmllTtml(sid, request.config || {});
        }
        const url = "https://music.163.com/api/song/lyric?id=" + encodeURIComponent(sid) +
          "&lv=-1&kv=-1&tv=-1&rv=-1&yv=-1&ytv=-1&yrv=-1";
        const resp = Platform.http.get(url, { headers: { "Referer": "https://music.163.com/" } });
        if (!resp.ok && !ttmlBody) {
          throw new Error("歌词接口异常: HTTP " + (resp.code || resp.status || 0));
        }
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
        versionName = "1.3.1",
        versionCode = 4,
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
        const base = (request.config && request.config.endpoint) || "https://lrclib.net/api";
        const limit = parseInt((request.config && request.config.searchLimit) || "8", 10) || 8;
        const q = encodeURIComponent(request.keyword || ((request.title || "") + " " + (request.artist || "")));
        const resp = Platform.http.get(base + "/search?q=" + q);
        if (!resp.ok || !resp.body) {
          throw new Error("LRCLIB HTTP " + (resp.code || resp.status || 0) + " " + (resp.error || ""));
        }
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
      }

      function getLyrics(request) {
        const base = (request.config && request.config.endpoint) || "https://lrclib.net/api";
        const preferSynced = !request.config || (request.config.preferSynced !== false && request.config.preferSynced !== "false");
        const exactFallback = !request.config || (request.config.useExactFallback !== false && request.config.useExactFallback !== "false");
        const sid = request.songId || (request.song && request.song.id) || "";
        if (sid && sid !== "local-song") {
          const resp = Platform.http.get(base + "/get/" + encodeURIComponent(sid));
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
        return { lyric: "" };
      }
      """.trimIndent()

    return InstalledLyricoPlugin(
      manifest = manifest,
      sourceCode = source,
      enabled = true,
      priority = 3,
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
        versionName = "1.2.1",
        versionCode = 3,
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
        const base = ((request.config && request.config.apiBase) || "https://music.163.com").replace(/\/+$/, "");
        const limit = parseInt((request.config && request.config.searchLimit) || "10", 10) || 10;
        const kw = encodeURIComponent(request.keyword || ((request.title || "") + " " + (request.artist || "")));
        const url = base + "/api/cloudsearch/pc?s=" + kw + "&type=1&offset=0&limit=" + limit;
        const resp = Platform.http.get(url, { headers: { "Referer": "https://music.163.com/", "User-Agent": "Mozilla/5.0" } });
        if (!resp.ok || !resp.body) {
          throw new Error("网易云搜索失败: HTTP " + (resp.code || resp.status || 0) + " " + (resp.error || ""));
        }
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
            coverUrl: alObj.picUrl ? String(alObj.picUrl) : null,
            internal: { albumId: String(alObj.id || "") }
          };
        });
      }

      function getLyrics(request) {
        const base = ((request.config && request.config.apiBase) || "https://music.163.com").replace(/\/+$/, "");
        const fmt = (request.preferredFormat || "ttml").toLowerCase();
        const tryTtml = (fmt === "ttml" || fmt === "auto") && (!request.config || (request.config.tryTtmlFirst !== false && request.config.tryTtmlFirst !== "false"));
        const preferYrc = fmt === "yrc" || (fmt !== "lrc" && (!request.config || (request.config.preferWordByWord !== false && request.config.preferWordByWord !== "false")));
        const withTrans = !request.config || (request.config.includeTranslation !== false && request.config.includeTranslation !== "false");
        const withRoma = !request.config || (request.config.includeRomanization !== false && request.config.includeRomanization !== "false");
        const sid = request.songId || (request.song && request.song.id) || "";
        if (!sid) return { lyric: "" };

        var ttmlText = null;
        if (tryTtml) {
          const cdnResp = Platform.http.get("https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics/" + encodeURIComponent(sid) + ".ttml");
          if (cdnResp.ok && cdnResp.body && cdnResp.body.indexOf("<tt") !== -1) {
            ttmlText = cdnResp.body;
          }
        }

        const url = base + "/api/song/lyric?id=" + encodeURIComponent(sid) +
          "&lv=-1&kv=-1&tv=-1&rv=-1&yv=-1&ytv=-1&yrv=-1";
        const resp = Platform.http.get(url, { headers: { "Referer": "https://music.163.com/" } });
        if (!resp.ok && !ttmlText) {
          throw new Error("网易云歌词请求失败: HTTP " + (resp.code || resp.status || 0));
        }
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
        versionName = "1.1.1",
        versionCode = 2,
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
          { headers: { "Referer": "https://y.qq.com/", "Content-Type": "application/json; charset=utf-8" } }
        );
        if (!resp.ok || !resp.body) {
          throw new Error("QQ音乐搜索失败: HTTP " + (resp.code || resp.status || 0) + " " + (resp.error || ""));
        }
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
      }

      function getLyrics(request) {
        const songMid = request.songId || request.id || (request.song && request.song.id) || "";
        if (!songMid) return { lyric: "" };
        const withTrans = !request.config || (request.config.includeTranslation !== false && request.config.includeTranslation !== "false");
        const url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=" +
          encodeURIComponent(songMid) + "&format=json&nobase64=1";
        const resp = Platform.http.get(url, { headers: { "Referer": "https://y.qq.com/" } });
        if (!resp.ok || !resp.body) {
          throw new Error("QQ音乐歌词失败: HTTP " + (resp.code || resp.status || 0));
        }
        const data = JSON.parse(resp.body);
        return {
          lyric: String(data.lyric || ""),
          translation: withTrans ? (data.trans || null) : null
        };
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

  data class ParsedPluginPackage(
    val manifest: LyricoPluginManifest,
    val scriptParts: List<PluginScriptPart>,
    val combinedSource: String,
    val i18nCatalogs: Map<String, Map<String, String>>,
    val defaultLocale: String,
  )

  companion object {
    private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parsePluginPackageBytes(
      bytes: ByteArray,
      fallbackName: String,
      preferredLocales: List<String> = listOf("zh-Hans", "zh", "en"),
    ): ParsedPluginPackage {
      val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
      if (!isZip) {
        val text = bytes.toString(Charsets.UTF_8).trim()
        require(text.isNotBlank()) { "JavaScript 插件内容为空" }
        val embeddedManifest = extractEmbeddedManifest(text)
        val manifest =
          if (!embeddedManifest.isNullOrBlank()) {
            parseManifestJson(embeddedManifest, fallbackName)
          } else {
            LyricoPluginManifest(
              id = "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
              name = fallbackName,
              description = "Replica0110/Lyrico compatible JS plugin",
              capabilities = listOf("lyrics", "tag", "cover"),
            )
          }
        val part = PluginScriptPart(manifest.entry.ifBlank { "source.js" }, text)
        return ParsedPluginPackage(
          manifest = manifest,
          scriptParts = listOf(part),
          combinedSource = text,
          i18nCatalogs = emptyMap(),
          defaultLocale = "en",
        )
      }

      val rawFiles = LinkedHashMap<String, ByteArray>()
      ZipInputStream(bytes.inputStream()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          val normalized = entry.name.replace('\\', '/').trimStart('/')
          if (
            !entry.isDirectory &&
            normalized.isNotBlank() &&
            !normalized.startsWith("__MACOSX/") &&
            !normalized.endsWith(".DS_Store")
          ) {
            rawFiles[normalized] = zis.readBytes()
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }

      require(rawFiles.isNotEmpty()) { "ZIP 插件包内无有效文件" }

      // Detect whether manifest.json sits at root or inside one common top folder (e.g., netease/manifest.json)
      val manifestKey =
        rawFiles.keys
          .filter { it.substringAfterLast('/').equals("manifest.json", ignoreCase = true) }
          .minByOrNull { it.count { ch -> ch == '/' } }
      val rootPrefix =
        manifestKey?.let {
          val slashIdx = it.lastIndexOf('/')
          if (slashIdx >= 0) it.substring(0, slashIdx + 1) else ""
        } ?: ""

      val files = LinkedHashMap<String, ByteArray>()
      for ((path, data) in rawFiles) {
        val rel =
          if (rootPrefix.isNotEmpty() && path.startsWith(rootPrefix)) {
            path.removePrefix(rootPrefix)
          } else {
            path
          }
        if (rel.isNotBlank()) files[rel] = data
      }

      val manifestRaw = files.entries.firstOrNull { it.key.equals("manifest.json", ignoreCase = true) }
        ?.value?.toString(Charsets.UTF_8)

      val manifestRootObj =
        manifestRaw?.let {
          runCatching { lenientJson.parseToJsonElement(it) as? JsonObject }.getOrNull()
        }

      // Load i18n catalogs referenced in manifest.json (or auto-discovered locales/*.json)
      val i18nObj = manifestRootObj?.get("i18n") as? JsonObject
      val defaultLocale = (i18nObj?.get("defaultLocale") as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: "en"
      val i18nCatalogs = LinkedHashMap<String, Map<String, String>>()

      val declaredResources = i18nObj?.get("resources") as? JsonObject
      if (declaredResources != null) {
        for ((localeTag, pathElem) in declaredResources) {
          val relPath = (pathElem as? JsonPrimitive)?.content?.trimStart('/') ?: continue
          val rawLocaleBytes = files.entries.firstOrNull { it.key.equals(relPath, ignoreCase = true) }?.value ?: continue
          val parsedDict = parseLocaleDictionary(rawLocaleBytes.toString(Charsets.UTF_8))
          if (parsedDict.isNotEmpty()) i18nCatalogs[localeTag] = parsedDict
        }
      } else {
        files.entries
          .filter { it.key.startsWith("locales/", ignoreCase = true) && it.key.endsWith(".json", ignoreCase = true) }
          .forEach { (relPath, data) ->
            val tag = relPath.substringAfterLast('/').substringBeforeLast('.')
            val parsedDict = parseLocaleDictionary(data.toString(Charsets.UTF_8))
            if (parsedDict.isNotEmpty()) i18nCatalogs[tag] = parsedDict
          }
      }

      val resolvedLocale = QuickJsHostEngine.resolveBestLocale(i18nCatalogs.keys, preferredLocales, defaultLocale)
      val mergedStrings = LinkedHashMap<String, String>()
      i18nCatalogs[defaultLocale]?.let { mergedStrings.putAll(it) }
      i18nCatalogs[resolvedLocale.substringBefore('-')]?.let { mergedStrings.putAll(it) }
      i18nCatalogs[resolvedLocale]?.let { mergedStrings.putAll(it) }

      val manifest =
        if (!manifestRaw.isNullOrBlank()) {
          parseManifestJson(manifestRaw, fallbackName, mergedStrings)
        } else {
          LyricoPluginManifest(
            id = "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
            name = fallbackName,
            description = "Replica0110/Lyrico compatible JS plugin",
            capabilities = listOf("lyrics", "tag", "cover"),
          )
        }

      // Assemble multi-file JS execution order matching tools/plugin-devkit/src/plugin-loader.js
      val jsFiles = files.keys.filter { it.endsWith(".js", ignoreCase = true) || it.endsWith(".mjs", ignoreCase = true) }
      val includeDirs =
        if (manifest.includeDirs.isNotEmpty()) {
          manifest.includeDirs
        } else if (jsFiles.any { it.startsWith("lib/", ignoreCase = true) }) {
          listOf("lib")
        } else {
          emptyList()
        }

      val parts = mutableListOf<PluginScriptPart>()
      val addedPaths = LinkedHashSet<String>()

      for (dir in includeDirs) {
        val normDir = dir.replace('\\', '/').trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val inDir =
          jsFiles
            .filter { normDir.isNotEmpty() && it.startsWith(normDir, ignoreCase = true) }
            .sorted()
        for (relPath in inDir) {
          if (addedPaths.add(relPath)) {
            parts.add(PluginScriptPart(relPath, files.getValue(relPath).toString(Charsets.UTF_8)))
          }
        }
      }

      val entryPath =
        jsFiles.firstOrNull { it.equals(manifest.entry, ignoreCase = true) }
          ?: jsFiles.firstOrNull { it.equals("source.js", ignoreCase = true) }
          ?: jsFiles.firstOrNull { it.equals("index.js", ignoreCase = true) }
          ?: jsFiles.firstOrNull { it !in addedPaths }
          ?: jsFiles.firstOrNull()

      if (entryPath != null && addedPaths.add(entryPath)) {
        parts.add(PluginScriptPart(entryPath, files.getValue(entryPath).toString(Charsets.UTF_8)))
      }

      require(parts.isNotEmpty()) { "ZIP 插件包内未找到任何 JavaScript 源码" }

      val combined =
        parts.joinToString("\n\n") { part ->
          "//# sourceURL=${part.path}\n${part.code}"
        }

      return ParsedPluginPackage(
        manifest = manifest,
        scriptParts = parts,
        combinedSource = combined,
        i18nCatalogs = i18nCatalogs,
        defaultLocale = defaultLocale,
      )
    }

    private fun parseLocaleDictionary(rawJson: String): Map<String, String> {
      val obj = runCatching { lenientJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return emptyMap()
      val out = LinkedHashMap<String, String>()
      for ((k, v) in obj) {
        val txt = (v as? JsonPrimitive)?.content
        if (k.isNotBlank() && txt != null) {
          out[k] = txt
        }
      }
      return out
    }

    private fun resolveTextRef(raw: String, i18n: Map<String, String>): String {
      return when {
        raw.startsWith("@@") -> raw.removePrefix("@")
        raw.startsWith("@") -> {
          val key = raw.removePrefix("@")
          i18n[key] ?: raw
        }
        else -> raw
      }
    }

    private fun extractEmbeddedManifest(jsSource: String): String? {
      val regex = Regex("""/\*\*\s*@manifest\s*(\{[\s\S]*?\})\s*\*/""")
      return regex.find(jsSource)?.groupValues?.getOrNull(1)
    }

    /**
     * Parses both AuraMusic native manifests and upstream Replica0110/Lyrico `manifest.json`
     * (`configFields`, `fields`, `title`, `summary`, `label`, `hint`, `options[{value, label}]`, `@i18n` refs).
     */
    fun parseManifestJson(
      rawJson: String,
      fallbackName: String = "Custom Plugin",
      i18nStrings: Map<String, String> = emptyMap(),
    ): LyricoPluginManifest {
      val direct = runCatching { lenientJson.decodeFromString<LyricoPluginManifest>(rawJson) }.getOrNull()
      val root = runCatching { lenientJson.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject
      if (root == null) {
        return direct ?: LyricoPluginManifest(
          id = "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
          name = fallbackName,
        )
      }

      fun str(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { k ->
          (root[k] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let { resolveTextRef(it, i18nStrings) }
        }

      fun strList(vararg keys: String): List<String>? =
        keys.firstNotNullOfOrNull { k ->
          val arr = root[k] as? JsonArray ?: return@firstNotNullOfOrNull null
          arr.mapNotNull { (it as? JsonPrimitive)?.content?.takeIf { s -> s.isNotBlank() } }
        }

      val fieldsArr =
        (root["configFields"] as? JsonArray)
          ?: (root["configSchema"] as? JsonArray)
          ?: (root["fields"] as? JsonArray)

      val parsedSchema =
        fieldsArr?.mapNotNull { elem ->
          val obj = elem as? JsonObject ?: return@mapNotNull null
          val key = (obj["key"] as? JsonPrimitive)?.content ?: return@mapNotNull null
          val rawLabel =
            (obj["title"] as? JsonPrimitive)?.content
              ?: (obj["name"] as? JsonPrimitive)?.content
              ?: (obj["label"] as? JsonPrimitive)?.content
              ?: key
          val label = resolveTextRef(rawLabel, i18nStrings)
          val rawType = (obj["type"] as? JsonPrimitive)?.content ?: "string"
          val normalizedType =
            when (rawType.lowercase()) {
              "dropdown" -> "select"
              "switch" -> "boolean"
              else -> rawType
            }
          val defVal =
            (obj["defaultValue"] as? JsonPrimitive)?.content
              ?: (obj["default"] as? JsonPrimitive)?.content
              ?: ""
          val rawDesc =
            (obj["summary"] as? JsonPrimitive)?.content
              ?: (obj["description"] as? JsonPrimitive)?.content
              ?: (obj["hint"] as? JsonPrimitive)?.content
              ?: ""
          val desc = resolveTextRef(rawDesc, i18nStrings)

          val optionValues = mutableListOf<String>()
          val optionLabels = LinkedHashMap<String, String>()
          (obj["options"] as? JsonArray)?.forEach { optElem ->
            when (optElem) {
              is JsonPrimitive -> {
                optionValues.add(optElem.content)
              }
              is JsonObject -> {
                val optVal = (optElem["value"] as? JsonPrimitive)?.content ?: return@forEach
                val optLabelRaw = (optElem["label"] as? JsonPrimitive)?.content ?: optVal
                optionValues.add(optVal)
                optionLabels[optVal] = resolveTextRef(optLabelRaw, i18nStrings)
              }
              else -> Unit
            }
          }

          PluginConfigField(
            key = key,
            name = label,
            type = normalizedType,
            defaultValue = defVal,
            description = desc,
            options = optionValues,
            optionLabels = optionLabels,
          )
        } ?: direct?.configSchema.orEmpty()

      val id = (root["id"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        ?: direct?.id
        ?: "custom.${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
      val name = str("name", "label") ?: direct?.name ?: fallbackName
      val verName = (root["versionName"] as? JsonPrimitive)?.content
        ?: (root["version"] as? JsonPrimitive)?.content
        ?: direct?.versionName
        ?: "1.0.0"
      val verCode =
        (root["versionCode"] as? JsonPrimitive)?.content?.toIntOrNull()
          ?: direct?.versionCode
          ?: 1
      val apiVer =
        (root["apiVersion"] as? JsonPrimitive)?.content?.toIntOrNull()
          ?: direct?.apiVersion
          ?: 5
      val minHostApi =
        (root["minHostApiVersion"] as? JsonPrimitive)?.content?.toIntOrNull()
          ?: direct?.minHostApiVersion
          ?: 1

      return LyricoPluginManifest(
        id = id,
        name = name,
        versionName = verName,
        versionCode = verCode,
        author = str("author") ?: direct?.author ?: "Replica0110/Lyrico",
        apiVersion = apiVer,
        description = str("description", "hint") ?: direct?.description.orEmpty(),
        homepage = (root["homepage"] as? JsonPrimitive)?.content
          ?: (root["url"] as? JsonPrimitive)?.content
          ?: direct?.homepage.orEmpty(),
        capabilities = strList("capabilities") ?: direct?.capabilities ?: listOf("lyrics"),
        supportedFormats = strList("supportedFormats", "formats") ?: direct?.supportedFormats ?: listOf("ttml", "yrc", "lrc"),
        configSchema = parsedSchema,
        includeDirs = strList("includeDirs") ?: direct?.includeDirs.orEmpty(),
        entry = (root["entry"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: direct?.entry ?: "source.js",
        minHostApiVersion = minHostApi,
        scriptType = (root["scriptType"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: direct?.scriptType ?: "script",
      )
    }

    /**
     * Parses `searchSongs` / `searchCovers` JSON output from both legacy and Replica0110/Lyrico API v4–v5 plugins.
     */
    fun parseSongResults(rawJson: String): Result<List<PluginSongMatch>> =
      runCatching {
        val elem = lenientJson.parseToJsonElement(rawJson)
        val arr: JsonArray =
          when (elem) {
            is JsonArray -> elem
            is JsonObject -> {
              listOf("items", "results", "songs", "data")
                .firstNotNullOfOrNull { elem[it] as? JsonArray }
                ?: JsonArray(emptyList())
            }
            else -> JsonArray(emptyList())
          }

        arr.mapNotNull { itemElem ->
          val obj = itemElem as? JsonObject ?: return@mapNotNull null
          val id = firstJsonString(obj, "id", "songId", "trackId").orEmpty()
          val cover = firstJsonString(obj, "picUrl", "coverUrl", "cover_url", "artworkUrl")
          if (id.isBlank() && cover.isNullOrBlank()) return@mapNotNull null
          val title = firstJsonString(obj, "title", "name", "songName").orEmpty()
          val artist = firstJsonString(obj, "artist", "artists", "singer").orEmpty()
          val album = firstJsonString(obj, "album", "albumName").orEmpty()
          val duration = firstJsonLong(obj, "durationMs", "duration", "duration_ms") ?: 0L
          val date = firstJsonString(obj, "date", "year", "releaseDate", "release_date").orEmpty()
          val trackNumber = firstJsonString(obj, "trackNumber", "trackerNumber", "track_number").orEmpty()
          val discNumber = firstJsonString(obj, "discNumber", "disc_number").orEmpty()
          val fieldsMap = parseStringMap(obj["fields"] as? JsonObject ?: obj["metadata"] as? JsonObject)
          val internalMap = parseStringMap(obj["internal"] as? JsonObject)

          PluginSongMatch(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = duration,
            coverUrl = cover?.takeIf { it.isNotBlank() },
            date = date,
            trackNumber = trackNumber,
            discNumber = discNumber,
            fields = fieldsMap,
            internal = internalMap,
          )
        }
      }

    /**
     * Parses `getLyrics` output from BOTH legacy `{ ttml, lyric, translation, romanization }` and
     * Replica0110/Lyrico API v4–v5 candidate arrays / `type: "structured"` compact word lines / raw formats.
     */
    fun parseLyricsPayload(rawJson: String, preferredFormat: String = "ttml"): Result<PluginLyricResult?> =
      runCatching {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed == "null") return@runCatching null

        val root = lenientJson.parseToJsonElement(trimmed)
        if (root is JsonPrimitive) {
          val str = root.content
          return@runCatching if (str.isBlank()) null else PluginLyricResult(lyric = str)
        }

        // Legacy object shortcut `{ ttml, lyric, translation, romanization, coverUrl }`
        if (root is JsonObject &&
          (root.containsKey("ttml") || root.containsKey("lyric") || root.containsKey("coverUrl")) &&
          !root.containsKey("original") &&
          !root.containsKey("type")
        ) {
          val legacy = lenientJson.decodeFromJsonElement(PluginLyricResult.serializer(), root)
          return@runCatching legacy
        }

        val candidates: List<JsonObject> =
          when (root) {
            is JsonArray -> root.mapNotNull { it as? JsonObject }
            is JsonObject -> {
              if ((root["notFound"] as? JsonPrimitive)?.content == "true") {
                emptyList()
              } else {
                val arr = listOf("items", "results", "candidates").firstNotNullOfOrNull { root[it] as? JsonArray }
                arr?.mapNotNull { it as? JsonObject } ?: listOf(root)
              }
            }
            else -> emptyList()
          }

        if (candidates.isEmpty()) return@runCatching null

        val preferTtml = preferredFormat.equals("ttml", true) || preferredFormat.equals("auto", true)
        val converted = candidates.mapNotNull { convertCandidateObjectToLyricResult(it) }
        if (converted.isEmpty()) return@runCatching null

        if (preferTtml) {
          converted.firstOrNull { !it.ttml.isNullOrBlank() } ?: converted.first()
        } else {
          converted.firstOrNull { !it.lyric.isNullOrBlank() } ?: converted.first()
        }
      }

    private fun convertCandidateObjectToLyricResult(obj: JsonObject): PluginLyricResult? {
      if ((obj["notFound"] as? JsonPrimitive)?.content == "true") return null
      val type = (obj["type"] as? JsonPrimitive)?.content?.trim().orEmpty()

      val rawTtml = firstJsonString(obj, "rawTtml", "raw_ttml", "ttml")
      val rawVerbatim = firstJsonString(obj, "rawVerbatimLrc", "raw_verbatim_lrc")
      val rawEnhanced = firstJsonString(obj, "rawEnhancedLrc", "raw_enhanced_lrc", "rawMultiPersonEnhancedLrc", "raw_multi_person_enhanced_lrc")
      val rawPlain = firstJsonString(obj, "rawPlainLrc", "raw_plain_lrc", "plainLrc", "plain_lrc", "lrc", "originalLrc", "original_lrc", "lyric")

      if (type.isNotEmpty() && !type.equals("structured", ignoreCase = true)) {
        val rawBody = rawTtml ?: rawEnhanced ?: rawVerbatim ?: rawPlain ?: return null
        return PluginLyricResult(
          ttml = rawTtml?.takeIf { it.isNotBlank() },
          lyric = rawEnhanced ?: rawVerbatim ?: rawPlain ?: if (rawTtml.isNullOrBlank()) rawBody else null,
          translation = firstJsonString(obj, "translation", "translated"),
          romanization = firstJsonString(obj, "romanization", "roma"),
        )
      }

      // If non-empty raw TTML was returned alongside structured
      val originalArr = (obj["original"] as? JsonArray) ?: (obj["lines"] as? JsonArray)
      if (originalArr == null || originalArr.isEmpty()) {
        val fallbackRaw = rawTtml ?: rawEnhanced ?: rawVerbatim ?: rawPlain
        return if (!fallbackRaw.isNullOrBlank()) {
          PluginLyricResult(
            ttml = rawTtml?.takeIf { it.isNotBlank() },
            lyric = rawEnhanced ?: rawVerbatim ?: rawPlain,
          )
        } else null
      }

      val translatedArr = (obj["translated"] as? JsonArray) ?: (obj["translation"] as? JsonArray) ?: (obj["translations"] as? JsonArray)
      val romanArr = (obj["romanization"] as? JsonArray) ?: (obj["romanized"] as? JsonArray) ?: (obj["roma"] as? JsonArray)

      val originalLines = parseCompactWordLines(originalArr)
      if (originalLines.isEmpty()) return null
      val transLines = translatedArr?.let { parseCompactWordLines(it) }.orEmpty()
      val romaLines = romanArr?.let { parseCompactWordLines(it) }.orEmpty()

      val ttmlXml = buildTtmlFromStructuredLines(originalLines, transLines, romaLines)
      val lrcText = buildLrcFromStructuredLines(originalLines)
      val transLrc = if (transLines.isNotEmpty()) buildLrcFromStructuredLines(transLines) else null
      val romaLrc = if (romaLines.isNotEmpty()) buildLrcFromStructuredLines(romaLines) else null

      return PluginLyricResult(
        ttml = ttmlXml,
        lyric = lrcText,
        translation = transLrc,
        romanization = romaLrc,
      )
    }

    private data class CompactWord(val startMs: Long, val endMs: Long, val text: String)
    private data class CompactLine(val startMs: Long, val endMs: Long, val words: List<CompactWord>)

    private fun parseCompactWordLines(arr: JsonArray): List<CompactLine> {
      val out = ArrayList<CompactLine>(arr.size)
      for (lineElem in arr) {
        val lineArr = lineElem as? JsonArray ?: continue
        if (lineArr.size < 3) continue
        val start = (lineArr[0] as? JsonPrimitive)?.content?.toDoubleOrNull()?.toLong() ?: continue
        val end = (lineArr[1] as? JsonPrimitive)?.content?.toDoubleOrNull()?.toLong() ?: (start + 3000L)
        val third = lineArr[2]
        val words =
          when (third) {
            is JsonArray -> {
              third.mapNotNull { wElem ->
                val wArr = wElem as? JsonArray ?: return@mapNotNull null
                if (wArr.size < 3) return@mapNotNull null
                val ws = (wArr[0] as? JsonPrimitive)?.content?.toDoubleOrNull()?.toLong() ?: start
                val we = (wArr[1] as? JsonPrimitive)?.content?.toDoubleOrNull()?.toLong() ?: end
                val wt = (wArr[2] as? JsonPrimitive)?.content.orEmpty()
                if (wt.isEmpty()) null else CompactWord(ws, we.coerceAtLeast(ws), wt)
              }
            }
            is JsonPrimitive -> {
              val wt = third.content
              if (wt.isEmpty()) emptyList() else listOf(CompactWord(start, end.coerceAtLeast(start), wt))
            }
            else -> emptyList()
          }
        if (words.isNotEmpty()) {
          out.add(CompactLine(start.coerceAtLeast(0L), end.coerceAtLeast(start), words))
        }
      }
      return out
    }

    private fun buildTtmlFromStructuredLines(
      original: List<CompactLine>,
      translated: List<CompactLine>,
      romanized: List<CompactLine>,
    ): String {
      fun esc(s: String): String =
        s.replace("&", "&amp;")
          .replace("<", "&lt;")
          .replace(">", "&gt;")
          .replace("\"", "&quot;")
          .replace("'", "&apos;")

      fun fmtMs(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val mins = clamped / 60_000L
        val secs = (clamped % 60_000L) / 1000L
        val millis = clamped % 1000L
        return if (mins > 0) "%d:%02d.%03d".format(mins, secs, millis) else "%d.%03d".format(secs, millis)
      }

      val sb = StringBuilder()
      sb.append("""<tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata" xmlns:itunes="http://music.apple.com/lyric-ttml-internal">""")
      sb.append("\n  <body><div>\n")
      original.forEachIndexed { idx, line ->
        sb.append("""    <p begin="${fmtMs(line.startMs)}" end="${fmtMs(line.endMs)}" itunes:key="L$idx">""")
        line.words.forEach { w ->
          sb.append("""<span begin="${fmtMs(w.startMs)}" end="${fmtMs(w.endMs)}">${esc(w.text)}</span>""")
        }
        val tr = translated.getOrNull(idx)?.words?.joinToString("") { it.text }?.takeIf { it.isNotBlank() }
        if (tr != null) {
          sb.append("""<span ttm:role="x-translation">${esc(tr)}</span>""")
        }
        val rm = romanized.getOrNull(idx)?.words?.joinToString("") { it.text }?.takeIf { it.isNotBlank() }
        if (rm != null) {
          sb.append("""<span ttm:role="x-roman">${esc(rm)}</span>""")
        }
        sb.append("</p>\n")
      }
      sb.append("  </div></body>\n</tt>")
      return sb.toString()
    }

    private fun buildLrcFromStructuredLines(lines: List<CompactLine>): String =
      lines.mapNotNull { line ->
        val txt = line.words.joinToString("") { it.text }.trim()
        if (txt.isEmpty()) return@mapNotNull null
        val clamped = line.startMs.coerceAtLeast(0L)
        val min = clamped / 60_000L
        val sec = (clamped % 60_000L) / 1000L
        val cs = (clamped % 1000L) / 10L
        "[%02d:%02d.%02d]%s".format(min, sec, cs, txt)
      }.joinToString("\n")

    private fun firstJsonString(obj: JsonObject, vararg keys: String): String? {
      for (k in keys) {
        val elem = obj[k] ?: continue
        when (elem) {
          is JsonPrimitive -> return elem.content
          is JsonArray -> {
            val joined =
              elem.mapNotNull { item ->
                when (item) {
                  is JsonPrimitive -> item.content
                  is JsonObject -> firstJsonString(item, "name", "title", "value")
                  else -> null
                }
              }.filter { it.isNotBlank() }.joinToString("/")
            if (joined.isNotBlank()) return joined
          }
          else -> Unit
        }
      }
      return null
    }

    private fun firstJsonLong(obj: JsonObject, vararg keys: String): Long? {
      for (k in keys) {
        val prim = obj[k] as? JsonPrimitive ?: continue
        val num = prim.content.toDoubleOrNull() ?: continue
        return num.toLong()
      }
      return null
    }

    private fun parseStringMap(obj: JsonObject?): Map<String, String> {
      if (obj == null) return emptyMap()
      val out = LinkedHashMap<String, String>()
      for ((k, v) in obj) {
        val content =
          when (v) {
            is JsonPrimitive -> v.content
            else -> v.toString()
          }
        if (k.isNotBlank() && content.isNotBlank()) {
          out[k] = content
        }
      }
      return out
    }
  }
}
