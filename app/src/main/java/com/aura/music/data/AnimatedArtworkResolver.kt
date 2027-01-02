package com.aura.music.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class AnimatedArtworkResult(
  val albumKey: String,
  val staticCoverPath: String?,
  val animatedCoverPath: String?,
  val animatedCoverUrl: String?,
  val fromLocalCache: Boolean,
)

/**
 * 免费公开动态专辑封面探测与本地缓存引擎：
 * 1) 优先读取本地 AlbumDao 专辑库包缓存（filesDir/animated_covers/<albumKey>.mp4）
 * 2) 调用免费公开的 iTunes Search API + Apple Music 公开专辑页 / editorialVideo 接口检测动态封面 (.m3u8/.mp4)
 * 3) 实时返回流地址播放的同时，后台把 HLS 分片无损合并为本地 .mp4 缓存文件，实现永久离线秒开与同专辑记忆复用
 */
class AnimatedArtworkResolver(
  private val context: Context,
  private val albumDao: AlbumDao,
  private val trackDao: TrackDao,
) {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()

  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  private val animatedDir: File
    get() = File(context.filesDir, "animated_covers").apply { if (!exists()) mkdirs() }

  private val staticDir: File
    get() = File(context.filesDir, "cover_cache").apply { if (!exists()) mkdirs() }

  @Volatile
  private var cachedAppleAnonJwt: String? = null

  suspend fun resolveAndCacheForTrack(
    albumName: String,
    albumArtist: String,
    trackTitle: String = "",
    existingStaticCover: String? = null,
    allowNetwork: Boolean = true,
    forceRefresh: Boolean = false,
    onStreamUrlReady: (albumKey: String, streamUrl: String) -> Unit = { _, _ -> },
  ): AnimatedArtworkResult =
    withContext(Dispatchers.IO) {
      val cleanAlbum = albumName.trim().ifBlank { "未知专辑" }
      val cleanArtist = albumArtist.trim().ifBlank { "未知艺人" }
      val albumKey = AlbumKeyHelper.compute(cleanAlbum, cleanArtist)

      var album = albumDao.getByKey(albumKey)
      if (album == null) {
        album =
          AlbumEntity(
            albumKey = albumKey,
            albumName = cleanAlbum,
            albumArtist = cleanArtist,
            staticCoverPath = existingStaticCover,
            trackCount = 1,
          )
        albumDao.upsert(album)
      } else if (album.staticCoverPath.isNullOrBlank() && !existingStaticCover.isNullOrBlank()) {
        albumDao.updateStaticCover(albumKey, existingStaticCover)
      }

      // 1. 本地动态封面缓存命中 -> 直接离线播放
      val localCached = album.animatedCoverPath
      if (!forceRefresh && !localCached.isNullOrBlank() && File(localCached).let { it.exists() && it.length() > 16_384L }) {
        return@withContext AnimatedArtworkResult(
          albumKey = albumKey,
          staticCoverPath = album.staticCoverPath ?: existingStaticCover,
          animatedCoverPath = localCached,
          animatedCoverUrl = album.animatedCoverUrl,
          fromLocalCache = true,
        )
      }

      // Skip dummy / placeholder names or recently checked misses unless user manually forces refresh
      val isUnknownMeta =
        cleanAlbum == "未知专辑" || cleanArtist == "未知艺人"
      val recentlyChecked =
        album.lookupAttemptedAtMs > 0L && (System.currentTimeMillis() - album.lookupAttemptedAtMs) < 12 * 3600_000L

      if (!allowNetwork || isUnknownMeta || (!forceRefresh && recentlyChecked && album.animatedCoverUrl.isNullOrBlank())) {
        return@withContext AnimatedArtworkResult(
          albumKey = albumKey,
          staticCoverPath = album.staticCoverPath ?: existingStaticCover,
          animatedCoverPath = null,
          animatedCoverUrl = album.animatedCoverUrl,
          fromLocalCache = false,
        )
      }

      // 2. 查询免费公开 iTunes Search API 获取 Apple Music 专辑链接与高清封面
      val lookup =
        searchPublicAppleAlbum(cleanAlbum, cleanArtist, trackTitle)
      val now = System.currentTimeMillis()

      var finalStaticPath = album.staticCoverPath ?: existingStaticCover
      if ((finalStaticPath.isNullOrBlank() || !File(finalStaticPath).exists()) && !lookup?.artworkUrl1000.isNullOrBlank()) {
        val dlStatic = downloadAndSaveStaticCover(lookup!!.artworkUrl1000!!, File(staticDir, "$albumKey.jpg"))
        if (dlStatic != null) {
          finalStaticPath = dlStatic
          albumDao.updateStaticCover(albumKey, dlStatic, now)
          trackDao.backfillCoverPathByAlbumKey(albumKey, dlStatic)
        }
      }

      // 3. 检测动态专辑封面 URL (.m3u8 / .mp4)
      val collectionUrl = lookup?.collectionViewUrl ?: album.appleCollectionUrl
      var streamUrl = album.animatedCoverUrl
      if (forceRefresh || streamUrl.isNullOrBlank()) {
        streamUrl =
          if (!collectionUrl.isNullOrBlank()) {
            detectAnimatedVideoUrl(collectionUrl, lookup?.collectionId)
          } else {
            null
          }
      }

      if (streamUrl.isNullOrBlank()) {
        albumDao.updateAnimatedCover(
          albumKey = albumKey,
          animatedCoverPath = null,
          animatedCoverUrl = null,
          appleCollectionUrl = collectionUrl,
          attemptedAtMs = now,
        )
        return@withContext AnimatedArtworkResult(
          albumKey = albumKey,
          staticCoverPath = finalStaticPath,
          animatedCoverPath = null,
          animatedCoverUrl = null,
          fromLocalCache = false,
        )
      }

      // 通知 UI 立即用流 URL 实时播放，同时后台将其缓存到本地 .mp4
      albumDao.updateAnimatedCover(
        albumKey = albumKey,
        animatedCoverPath = album.animatedCoverPath,
        animatedCoverUrl = streamUrl,
        appleCollectionUrl = collectionUrl,
        attemptedAtMs = now,
      )
      onStreamUrlReady(albumKey, streamUrl)

      // 4. 下载并合成完整本地 .mp4 缓存文件
      val destMp4 = File(animatedDir, "$albumKey.mp4")
      val cachedMp4Path = downloadMediaStreamToMp4(streamUrl, destMp4)
      if (cachedMp4Path != null) {
        albumDao.updateAnimatedCover(
          albumKey = albumKey,
          animatedCoverPath = cachedMp4Path,
          animatedCoverUrl = streamUrl,
          appleCollectionUrl = collectionUrl,
          attemptedAtMs = now,
        )
      }

      AnimatedArtworkResult(
        albumKey = albumKey,
        staticCoverPath = finalStaticPath,
        animatedCoverPath = cachedMp4Path,
        animatedCoverUrl = streamUrl,
        fromLocalCache = false,
      )
    }

  suspend fun importLocalAnimatedMp4(albumKey: String, uri: Uri): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val dest = File(animatedDir, "$albumKey.mp4")
        val tmp = File(animatedDir, "$albumKey.tmp")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(tmp).use { output -> input.copyTo(output) }
        }
        if (tmp.exists() && tmp.length() > 10_000L) {
          if (dest.exists()) dest.delete()
          tmp.renameTo(dest)
          val existing = albumDao.getByKey(albumKey)
          albumDao.updateAnimatedCover(
            albumKey = albumKey,
            animatedCoverPath = dest.absolutePath,
            animatedCoverUrl = existing?.animatedCoverUrl,
            appleCollectionUrl = existing?.appleCollectionUrl,
            attemptedAtMs = System.currentTimeMillis(),
          )
          dest.absolutePath
        } else {
          tmp.delete()
          null
        }
      }.getOrNull()
    }

  suspend fun clearAllAnimatedCache(): Long =
    withContext(Dispatchers.IO) {
      var freed = 0L
      animatedDir.listFiles()?.forEach { file ->
        freed += file.length()
        file.delete()
      }
      albumDao.clearAnimatedCache()
      freed
    }

  fun getAnimatedCacheSizeBytes(): Long =
    animatedDir.listFiles()?.sumOf { it.length() } ?: 0L

  private data class PublicAlbumLookup(
    val collectionId: String?,
    val collectionViewUrl: String?,
    val artworkUrl1000: String?,
  )

  private fun searchPublicAppleAlbum(
    albumName: String,
    albumArtist: String,
    trackTitle: String,
  ): PublicAlbumLookup? {
    val queries =
      listOf(
        "$albumName $albumArtist" to "album",
        albumName to "album",
        "$trackTitle $albumArtist".trim() to "song",
      ).filter { it.first.isNotBlank() }

    val countries = listOf("cn", "us", "jp")
    for ((term, entity) in queries) {
      for (country in countries) {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&entity=$entity&country=$country&limit=8"
        val body = httpGetText(url) ?: continue
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: continue
        val results = root["results"]?.jsonArray ?: continue
        if (results.isEmpty()) continue

        val targetAlbumNorm = AlbumKeyHelper.normalizeText(albumName)
        val targetArtistNorm = AlbumKeyHelper.normalizeText(albumArtist)

        val scored =
          results.mapNotNull { elem ->
            val obj = elem.jsonObject
            val cUrl = obj["collectionViewUrl"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val cName = obj["collectionName"]?.jsonPrimitive?.content.orEmpty()
            val aName = obj["artistName"]?.jsonPrimitive?.content.orEmpty()
            val cId = obj["collectionId"]?.jsonPrimitive?.content
            val art100 = obj["artworkUrl100"]?.jsonPrimitive?.content
            val art1000 = art100?.replace(Regex("\\d+x\\d+bb"), "1000x1000bb")

            val cNorm = AlbumKeyHelper.normalizeText(cName)
            val aNorm = AlbumKeyHelper.normalizeText(aName)
            var score = 0
            if (cNorm == targetAlbumNorm) score += 10
            else if (cNorm.contains(targetAlbumNorm) || targetAlbumNorm.contains(cNorm)) score += 5
            if (aNorm == targetArtistNorm) score += 8
            else if (aNorm.contains(targetArtistNorm) || targetArtistNorm.contains(aNorm)) score += 4

            score to PublicAlbumLookup(cId, cUrl, art1000)
          }

        val best = scored.maxByOrNull { it.first }
        if (best != null && best.first >= 4) {
          return best.second
        }
        // If only artwork is wanted on single result
        if (scored.isNotEmpty() && entity == "album" && country == "us") {
          return scored.first().second
        }
      }
    }
    return null
  }

  /** Read-only search: never mutates the automatic cache while the chooser is open. */
  suspend fun candidates(album: AlbumEntity): List<Pair<String, String>> = withContext(Dispatchers.IO) {
    val terms=listOf(album.albumName,album.albumArtist).map(String::trim).filter(String::isNotEmpty)
    if(terms.isEmpty()) return@withContext emptyList()
    val term=URLEncoder.encode(terms.joinToString(" ").take(240),"UTF-8")
    val region=java.util.Locale.getDefault().country.lowercase(java.util.Locale.ROOT).takeIf { it.matches(Regex("[a-z]{2}")) }
    val stores=listOfNotNull(region,"us").distinct()
    var answered=false
    for(query in listOf(term,URLEncoder.encode(album.albumName.trim(),"UTF-8")).distinct().filter { it.isNotEmpty() }) for(store in stores){
      kotlinx.coroutines.currentCoroutineContext().ensureActive()
      val raw=httpGetText("https://itunes.apple.com/search?term=$query&media=music&entity=album&country=$store&limit=20") ?: continue
      val rows=json.parseToJsonElement(raw).jsonObject["results"]?.jsonArray ?: continue
      answered=true
      val pages=rows.mapNotNull { row -> val obj=row as? JsonObject ?: return@mapNotNull null
        val page=MotionCatalog.page(obj["collectionViewUrl"]?.jsonPrimitive?.content,obj["collectionId"]?.jsonPrimitive?.content,store) ?: return@mapNotNull null
        val name=listOf("collectionName","artistName").mapNotNull { obj[it]?.jsonPrimitive?.content }.joinToString(" · ")
        name to page
      }.distinctBy { it.second }
      if(pages.isNotEmpty()) return@withContext pages
    }
    if(!answered) throw java.io.IOException("Artwork catalog unavailable")
    emptyList()
  }

  /** Resolve only the album the listener selected; a motionless album is still a valid catalog hit. */
  suspend fun resolvePublicPage(page:String):String? = withContext(Dispatchers.IO) {
    require(URI(page).let { it.scheme=="https" && it.host=="music.apple.com" && it.path.contains("/album/") })
    val text=httpGetText(page,true,16*1024*1024)
    val parts=URI(page).path.split('/').filter { it.isNotEmpty() }
    text?.let(MotionCatalog::stream) ?: parts.lastOrNull()?.takeIf { it.matches(Regex("[0-9]{1,20}")) }?.let { id ->
      val embedded=httpGetText("https://embed.music.apple.com/${parts.first()}/album/$id",true,8*1024*1024)
      embedded?.let(MotionCatalog::stream) ?: queryAmpApiEditorialVideo(parts.first(),id)?.let { MotionCatalog.stream("<video src=\"$it\">") }
    }
  }

  private fun detectAnimatedVideoUrl(collectionViewUrl: String, collectionId: String?): String? {
    // 1. 直接抓取 Apple Music 公开网页中的 <amp-ambient-video> 或内嵌 editorialVideo JSON
    val html = httpGetText(collectionViewUrl, useBrowserUa = true)
    if (!html.isNullOrBlank()) {
      extractM3u8FromHtml(html)?.let { return it }
    }

    // 2. Fallback：提取匿名网页 JWT 后请求 Apple Music 公开 catalog editorialVideo 接口
    val parsedId =
      collectionId ?: Regex("/(\\d+)(?:\\?|$)").find(collectionViewUrl)?.groupValues?.getOrNull(1)
    val storefront =
      Regex("music\\.apple\\.com/([a-z]{2})/").find(collectionViewUrl)?.groupValues?.getOrNull(1) ?: "us"
    if (!parsedId.isNullOrBlank()) {
      queryAmpApiEditorialVideo(storefront, parsedId)?.let { return it }
    }
    return null
  }

  private fun extractM3u8FromHtml(html: String): String? {
    return MotionCatalog.stream(html)
  }

  private fun queryAmpApiEditorialVideo(storefront: String, albumId: String): String? {
    val token = getOrFetchAnonymousAppleJwt() ?: return null
    val apiUrl =
      "https://amp-api.music.apple.com/v1/catalog/$storefront/albums/$albumId?extend=editorialVideo"
    val body =
      runCatching {
        val req =
          Request.Builder()
            .url(apiUrl)
            .header("Authorization", "Bearer $token")
            .header("Origin", "https://music.apple.com")
            .header("User-Agent", BROWSER_UA)
            .build()
        client.newCall(req).execute().use { resp ->
          if (resp.isSuccessful) resp.body?.let { boundedBytes(it, 4 * 1024 * 1024)?.toString(Charsets.UTF_8) } else null
        }
      }.getOrNull() ?: return null

    return runCatching {
      val root = json.parseToJsonElement(body).jsonObject
      val data = root["data"]?.jsonArray ?: return@runCatching null
      val attrs = data.firstOrNull()?.jsonObject?.get("attributes")?.jsonObject ?: return@runCatching null
      val ev = attrs["editorialVideo"]?.jsonObject ?: return@runCatching null
      val keys = listOf("motionSquareVideo1x1", "motionDetailSquare", "motionDetailTall")
      for (k in keys) {
        val videoUrl = ev[k]?.jsonObject?.get("video")?.jsonPrimitive?.content
        if (!videoUrl.isNullOrBlank()) return@runCatching videoUrl
      }
      null
    }.getOrNull()
  }

  private fun getOrFetchAnonymousAppleJwt(): String? {
    cachedAppleAnonJwt?.let { return it }
    val homeHtml = httpGetText("https://music.apple.com/us/browse", useBrowserUa = true) ?: return null
    val scriptPath =
      Regex("""src="(/assets/index[^"]+\.js)"""").find(homeHtml)?.groupValues?.getOrNull(1)
        ?: return null
    val jsContent = httpGetText("https://music.apple.com$scriptPath", useBrowserUa = true) ?: return null
    val jwt =
      Regex("""eyJhbGciOiJFUzI1NiIsInR5cCI6IkpXVCIsImtpZCI6[^"']+""").find(jsContent)?.value
    if (!jwt.isNullOrBlank()) {
      cachedAppleAnonJwt = jwt
    }
    return jwt
  }

  private fun downloadMediaStreamToMp4(streamUrl: String, destFile: File): String? {
    if (destFile.exists() && destFile.length() > 16_384L) return destFile.absolutePath

    // Direct MP4 link
    if (!streamUrl.contains(".m3u8", ignoreCase = true)) {
      return downloadSingleFile(streamUrl, destFile)
    }

    // HLS .m3u8 playlist -> pick crisp variant -> concatenate fMP4 init + segments into standalone .mp4
    return runCatching {
      var playlistUrl = streamUrl
      var playlistText = httpGetText(playlistUrl, useBrowserUa = true) ?: return@runCatching null

      if (playlistText.contains("#EXT-X-STREAM-INF")) {
        val variant = pickBestSquareOrHdVariant(playlistText, playlistUrl) ?: return@runCatching null
        playlistUrl = variant
        playlistText = httpGetText(playlistUrl, useBrowserUa = true) ?: return@runCatching null
      }

      val segmentUrls = mutableListOf<String>()
      var initUri: String? = null
      val lines = playlistText.lines()
      for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("#EXT-X-MAP:")) {
          val rawUri = Regex("""URI="([^"]+)"""").find(trimmed)?.groupValues?.getOrNull(1)
          if (!rawUri.isNullOrBlank()) {
            initUri = resolveRelativeUrl(playlistUrl, rawUri)
          }
        } else if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
          segmentUrls.add(resolveRelativeUrl(playlistUrl, trimmed))
        }
      }

      if (segmentUrls.isEmpty()) return@runCatching null
      // Apple editorialVideo uses fMP4 init + m4s/mp4 fragments
      val isMp4Fragments =
        initUri != null || segmentUrls.first().contains(".mp4", true) || segmentUrls.first().contains(".m4s", true)
      if (!isMp4Fragments) {
        return@runCatching null
      }

      val tmp = File(animatedDir, "${destFile.nameWithoutExtension}.part")
      var totalBytes = 0L
      val maxCacheBytes = 25L * 1024L * 1024L

      FileOutputStream(tmp).use { out ->
        if (initUri != null) {
          val initBytes = httpGetBytes(initUri) ?: return@runCatching null
          out.write(initBytes)
          totalBytes += initBytes.size
        }
        for (segUrl in segmentUrls) {
          val segBytes = httpGetBytes(segUrl) ?: return@runCatching null
          totalBytes += segBytes.size
          if (totalBytes > maxCacheBytes) {
            tmp.delete()
            return@runCatching null
          }
          out.write(segBytes)
        }
      }

      if (tmp.exists() && tmp.length() > 16_384L) {
        if (destFile.exists()) destFile.delete()
        tmp.renameTo(destFile)
        destFile.absolutePath
      } else {
        tmp.delete()
        null
      }
    }.getOrNull()
  }

  private fun pickBestSquareOrHdVariant(masterM3u8: String, baseUrl: String): String? {
    val variants = mutableListOf<Triple<Int, Int, String>>() // bandwidth, width, url
    val lines = masterM3u8.lines()
    var lastBandwidth = 0
    var lastWidth = 0
    for (line in lines) {
      val trimmed = line.trim()
      if (trimmed.startsWith("#EXT-X-STREAM-INF:")) {
        lastBandwidth = Regex("""BANDWIDTH=(\d+)""").find(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        lastWidth = Regex("""RESOLUTION=(\d+)x(\d+)""").find(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
      } else if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
        variants.add(Triple(lastBandwidth, lastWidth, resolveRelativeUrl(baseUrl, trimmed)))
        lastBandwidth = 0
        lastWidth = 0
      }
    }
    if (variants.isEmpty()) return null
    // Pick highest variant up to 1080p so cache stays sharp (~3-10MB) without 4K bloat
    val preferred =
      variants.filter { it.second in 480..1200 }.maxByOrNull { it.first }
        ?: variants.sortedBy { it.first }.let { it[it.size / 2] }
    return preferred.third
  }

  private fun resolveRelativeUrl(baseUrl: String, relative: String): String =
    runCatching {
      URI(baseUrl).resolve(relative).toString()
    }.getOrDefault(relative)

  private fun downloadAndSaveStaticCover(imageUrl: String, destFile: File): String? {
    if (destFile.exists() && destFile.length() > 128L) return destFile.absolutePath
    val bytes = httpGetBytes(imageUrl) ?: return null
    return runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      var sample = 1
      while (bounds.outWidth / sample > 800 || bounds.outHeight / sample > 800) {
        sample *= 2
      }
      val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return@runCatching null
      val out = ByteArrayOutputStream()
      bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
      destFile.writeBytes(out.toByteArray())
      if (!bmp.isRecycled) bmp.recycle()
      destFile.absolutePath
    }.getOrNull()
  }

  private fun downloadSingleFile(url: String, destFile: File): String? {
    val bytes = httpGetBytes(url) ?: return null
    if (bytes.size < 16_384 || bytes.size > 30 * 1024 * 1024) return null
    return runCatching {
      val tmp = File(animatedDir, "${destFile.nameWithoutExtension}.part")
      tmp.writeBytes(bytes)
      if (destFile.exists()) destFile.delete()
      tmp.renameTo(destFile)
      destFile.absolutePath
    }.getOrNull()
  }

  private fun httpGetText(url: String, useBrowserUa: Boolean = false, maxBytes:Int=4*1024*1024): String? =
    runCatching {
      val req =
        Request.Builder()
          .url(url)
          .apply {
            if (useBrowserUa) header("User-Agent", BROWSER_UA)
          }
          .build()
      client.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) resp.body?.let { boundedBytes(it, maxBytes)?.toString(Charsets.UTF_8) } else null
      }
    }.getOrNull()

  private fun httpGetBytes(url: String): ByteArray? =
    runCatching {
      val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
      client.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) resp.body?.let { boundedBytes(it, 30 * 1024 * 1024) } else null
      }
    }.getOrNull()

  private fun boundedBytes(body: okhttp3.ResponseBody, limit: Int): ByteArray? {
    if (body.contentLength() > limit) return null
    val input = body.byteStream()
    val output = ByteArrayOutputStream()
    val chunk = ByteArray(8192)
    while (true) {
      val count = input.read(chunk)
      if (count < 0) return output.toByteArray()
      if (output.size() + count > limit) return null
      output.write(chunk, 0, count)
    }
  }

  companion object {
    private const val BROWSER_UA =
      "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Safari/605.1.15"
  }
}
