package com.aura.music.comments

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.math.BigInteger
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class NeteaseCommentProvider(
  private val cookieProvider: () -> String = { "" },
) : CommentProvider {

  override val source: CommentSource = CommentSource.NETEASE

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .writeTimeout(10, TimeUnit.SECONDS)
      .build()

  private val rateMutex = Mutex()
  private var lastCallAtMs = 0L

  private suspend fun throttle() {
    rateMutex.withLock {
      val now = System.currentTimeMillis()
      val wait = MIN_INTERVAL_MS - (now - lastCallAtMs)
      if (wait > 0L) delay(wait)
      lastCallAtMs = System.currentTimeMillis()
    }
  }

  override suspend fun searchTracks(
    keyword: String,
    limit: Int,
    debugLogging: Boolean,
  ): Result<List<SongMatchCandidate>> =
    withContext(Dispatchers.IO) {
      if (keyword.isBlank()) return@withContext Result.success(emptyList())
      val payload =
        buildJsonObject {
          put("s", keyword.trim())
          put("type", 1)
          put("limit", limit.coerceIn(1, 30))
          put("offset", 0)
          put("total", true)
        }.toString()

      val rawResult =
        executeWeapiPost(
          url = "https://music.music.163.com/weapi/cloudsearch/get/web",
          fallbackAltUrl = "https://music.163.com/weapi/cloudsearch/get/web",
          payloadJson = payload,
          operation = "netease_search",
          debugLogging = debugLogging,
        )

      rawResult.mapCatching { body ->
        parseSearchJson(body)
      }
    }

  override suspend fun fetchComments(
    remoteId: String,
    sort: CommentSort,
    page: Int,
    pageSize: Int,
    debugLogging: Boolean,
  ): Result<CommentPagePayload> =
    withContext(Dispatchers.IO) {
      val cleanId = remoteId.trim()
      if (cleanId.isEmpty()) {
        return@withContext Result.failure(CommentProviderException(CommentError.ApiChanged("Missing NetEase song id")))
      }
      val safePage = page.coerceAtLeast(1)
      val safeSize = pageSize.coerceIn(5, 50)
      val sortType = if (sort == CommentSort.HOT) 2 else 3
      val cursor = ((safePage - 1) * safeSize).toString()

      val weapiPayload =
        buildJsonObject {
          put("rid", "R_SO_4_$cleanId")
          put("threadId", "R_SO_4_$cleanId")
          put("pageNo", safePage)
          put("pageSize", safeSize)
          put("cursor", if (sort == CommentSort.HOT) "0" else cursor)
          put("offset", (safePage - 1) * safeSize)
          put("orderType", if (sort == CommentSort.HOT) 1 else 0)
          put("sortType", sortType)
        }.toString()

      val weapiRes =
        executeWeapiPost(
          url = "https://music.163.com/weapi/comment/resource/comments/get",
          fallbackAltUrl = "https://music.163.com/weapi/v1/resource/comments/R_SO_4_$cleanId",
          payloadJson = weapiPayload,
          operation = "netease_comments",
          debugLogging = debugLogging,
        )

      weapiRes.mapCatching { body ->
        parseCommentsJson(body, sort = sort, page = safePage, pageSize = safeSize)
      }
    }

  override suspend fun fetchReplies(
    remoteId: String,
    parentCommentId: String,
    debugLogging: Boolean,
  ): Result<List<CommentReply>> =
    withContext(Dispatchers.IO) {
      val cleanSongId = remoteId.trim()
      val cleanCommentId = parentCommentId.trim()
      val payload =
        buildJsonObject {
          put("parentCommentId", cleanCommentId)
          put("threadId", "R_SO_4_$cleanSongId")
          put("time", -1L)
          put("limit", 20)
        }.toString()

      val rawRes =
        executeWeapiPost(
          url = "https://music.163.com/weapi/v1/resource/comments/floor/get",
          fallbackAltUrl = "https://music.163.com/weapi/comment/resource/comments/reply/get",
          payloadJson = payload,
          operation = "netease_replies",
          debugLogging = debugLogging,
        )

      rawRes.mapCatching { body ->
        parseRepliesJson(body)
      }
    }

  private suspend fun executeWeapiPost(
    url: String,
    fallbackAltUrl: String,
    payloadJson: String,
    operation: String,
    debugLogging: Boolean,
  ): Result<String> {
    val cookie = cookieProvider().trim()
    val endpoints = listOf(url, fallbackAltUrl).distinct()
    var lastErr: CommentError = CommentError.Network("Unknown error")

    for (endpoint in endpoints) {
      for (attempt in 0..1) {
        throttle()
        val startMs = System.currentTimeMillis()
        val encrypted =
          runCatching { encryptWeapi(payloadJson) }.getOrElse { ex ->
            return Result.failure(CommentProviderException(CommentError.ApiChanged("WEAPI encrypt failed: ${ex.message}")))
          }

        val form =
          FormBody.Builder()
            .add("params", encrypted.first)
            .add("encSecKey", encrypted.second)
            .build()

        val reqBuilder =
          Request.Builder()
            .url(endpoint)
            .post(form)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://music.163.com/")
            .header("Origin", "https://music.163.com")
            .header("Accept", "*/*")
        if (cookie.isNotEmpty()) {
          reqBuilder.header("Cookie", cookie)
        } else {
          reqBuilder.header("Cookie", "os=pc; appver=2.9.7")
        }

        try {
          client.newCall(reqBuilder.build()).execute().use { resp ->
            val durationMs = System.currentTimeMillis() - startMs
            val body = resp.body?.string().orEmpty()
            CommentDebugLog.record(
              enabled = debugLogging,
              source = "NETEASE",
              operation = operation,
              httpCode = resp.code,
              durationMs = durationMs,
              rawMessage = "Endpoint=${endpoint.substringAfter(".com")} bytes=${body.length}",
            )

            when {
              resp.code == 401 || resp.code == 403 -> {
                return Result.failure(CommentProviderException(CommentError.CookieRequired("HTTP ${resp.code}")))
              }
              resp.code == 429 -> {
                lastErr = CommentError.RateLimited("HTTP 429")
                if (attempt == 0) delay(600L)
              }
              resp.code >= 500 -> {
                lastErr = CommentError.Network("HTTP ${resp.code}")
                if (attempt == 0) delay(400L)
              }
              !resp.isSuccessful -> {
                lastErr = CommentError.ApiChanged("HTTP ${resp.code}")
                break
              }
              body.isBlank() -> {
                lastErr = CommentError.ApiChanged("Empty response body")
                break
              }
              else -> {
                val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                val apiCode = root?.get("code")?.jsonPrimitive?.intOrNull ?: 200
                return when (apiCode) {
                  200 -> Result.success(body)
                  301, 302, 20001 -> Result.failure(CommentProviderException(CommentError.CookieRequired("NetEase code $apiCode")))
                  -460, -447, 405 -> {
                    if (cookie.isEmpty()) {
                      Result.failure(CommentProviderException(CommentError.CookieRequired("NetEase code $apiCode")))
                    } else {
                      Result.failure(CommentProviderException(CommentError.RateLimited("NetEase code $apiCode")))
                    }
                  }
                  else -> {
                    lastErr = CommentError.ApiChanged("NetEase code $apiCode")
                    Result.failure(CommentProviderException(lastErr))
                  }
                }
              }
            }
          }
        } catch (io: IOException) {
          val durationMs = System.currentTimeMillis() - startMs
          CommentDebugLog.record(
            enabled = debugLogging,
            source = "NETEASE",
            operation = operation,
            httpCode = null,
            durationMs = durationMs,
            rawMessage = "IOException: ${io.javaClass.simpleName}: ${io.message}",
          )
          lastErr = CommentError.Network(io.localizedMessage ?: "Network error")
          if (attempt == 0) delay(450L)
        } catch (t: Throwable) {
          lastErr = CommentError.ApiChanged(t.localizedMessage ?: "Unexpected parse failure")
          break
        }
      }
    }

    return Result.failure(CommentProviderException(lastErr))
  }

  companion object {
    private const val MIN_INTERVAL_MS = 450L
    private const val DESKTOP_UA =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private const val PRESET_KEY = "0CoJUm6Qyw8W8jud"
    private const val IV = "0102030405060708"
    private const val MODULUS =
      "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b725152b3ab17a876aea8a5aa76d2e417629" +
        "ec4ee341f56135fccf695280104e0312ecbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b42" +
        "4d813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7"
    private const val PUB_EXPONENT = "010001"
    private const val CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val random = SecureRandom()

    internal fun encryptWeapi(text: String): Pair<String, String> {
      val secKey =
        buildString(16) {
          repeat(16) { append(CHARS[random.nextInt(CHARS.length)]) }
        }
      val firstEnc = aesCbcEncryptBase64(text.toByteArray(Charsets.UTF_8), PRESET_KEY.toByteArray(Charsets.UTF_8))
      val params = aesCbcEncryptBase64(firstEnc.toByteArray(Charsets.UTF_8), secKey.toByteArray(Charsets.UTF_8))
      val encSecKey = rsaEncryptNoPadding(secKey.reversed(), PUB_EXPONENT, MODULUS)
      return params to encSecKey
    }

    private fun aesCbcEncryptBase64(input: ByteArray, key: ByteArray): String {
      val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
      cipher.init(
        Cipher.ENCRYPT_MODE,
        SecretKeySpec(key, "AES"),
        IvParameterSpec(IV.toByteArray(Charsets.UTF_8)),
      )
      return androidBase64(cipher.doFinal(input))
    }

    private fun androidBase64(bytes: ByteArray): String =
      runCatching { Base64.encodeToString(bytes, Base64.NO_WRAP) }
        .getOrElse { java.util.Base64.getEncoder().encodeToString(bytes) }

    private fun rsaEncryptNoPadding(text: String, pubExpHex: String, modulusHex: String): String {
      val raw = text.toByteArray(Charsets.UTF_8)
      val bi = BigInteger(1, raw)
      val mod = BigInteger(modulusHex, 16)
      val exp = BigInteger(pubExpHex, 16)
      val rs = bi.modPow(exp, mod)
      val hex = rs.toString(16)
      return hex.padStart(modulusHex.length, '0').takeLast(256)
    }

    fun parseSearchJson(rawJson: String): List<SongMatchCandidate> {
      val root = json.parseToJsonElement(rawJson).jsonObject
      val result = root["result"]?.jsonObject ?: return emptyList()
      val songs = result["songs"]?.jsonArray ?: return emptyList()
      return songs.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val title = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val artists =
          (obj["ar"] ?: obj["artists"])?.jsonArray
            ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString(" / ")
            .orEmpty()
        val album = (obj["al"] ?: obj["album"])?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val dt = (obj["dt"] ?: obj["duration"])?.jsonPrimitive?.longOrNull ?: 0L
        SongMatchCandidate(
          source = CommentSource.NETEASE,
          remoteId = id,
          title = title,
          artist = artists,
          album = album,
          durationMs = dt.coerceAtLeast(0L),
        )
      }
    }

    fun parseCommentsJson(
      rawJson: String,
      sort: CommentSort,
      page: Int,
      pageSize: Int,
    ): CommentPagePayload {
      val root = json.parseToJsonElement(rawJson).jsonObject
      val dataObj = root["data"] as? JsonObject
      val totalCount =
        dataObj?.get("totalCount")?.jsonPrimitive?.intOrNull
          ?: root["total"]?.jsonPrimitive?.intOrNull
          ?: 0
      val hasMoreFlag =
        dataObj?.get("hasMore")?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
          ?: root["more"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
          ?: false

      val listArray: JsonArray =
        when {
          dataObj != null -> (dataObj["comments"] as? JsonArray) ?: JsonArray(emptyList())
          sort == CommentSort.HOT -> (root["hotComments"] as? JsonArray)?.takeIf { it.isNotEmpty() }
            ?: (root["comments"] as? JsonArray)
            ?: JsonArray(emptyList())
          else -> (root["comments"] as? JsonArray) ?: JsonArray(emptyList())
        }

      val hotIds =
        (root["hotComments"] as? JsonArray)
          ?.mapNotNull { it.jsonObject["commentId"]?.jsonPrimitive?.contentOrNull }
          ?.toSet()
          .orEmpty()

      val items = listArray.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        parseSingleNeteaseComment(obj, isHotOverride = sort == CommentSort.HOT, hotIds = hotIds)
      }

      val computedHasMore =
        hasMoreFlag || (page * pageSize < totalCount && items.size >= pageSize)

      return CommentPagePayload(
        items = items,
        totalCount = maxOf(totalCount, items.size),
        hasMore = computedHasMore,
      )
    }

    fun parseRepliesJson(rawJson: String): List<CommentReply> {
      val root = json.parseToJsonElement(rawJson).jsonObject
      val dataObj = root["data"] as? JsonObject
      val arr =
        (dataObj?.get("comments") as? JsonArray)
          ?: (root["comments"] as? JsonArray)
          ?: return emptyList()
      return arr.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val cid = obj["commentId"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        val user = obj["user"] as? JsonObject
        CommentReply(
          id = cid,
          authorName = user?.get("nickname")?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Anonymous" },
          authorAvatarUrl = user?.get("avatarUrl")?.jsonPrimitive?.contentOrNull?.replace("http://", "https://"),
          content = obj["content"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
          timeMs = obj["time"]?.jsonPrimitive?.longOrNull ?: 0L,
          likeCount = obj["likedCount"]?.jsonPrimitive?.intOrNull ?: 0,
        )
      }
    }

    private fun parseSingleNeteaseComment(
      obj: JsonObject,
      isHotOverride: Boolean,
      hotIds: Set<String>,
    ): CommentItem? {
      val cid = obj["commentId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
      val user = obj["user"] as? JsonObject
      val author = user?.get("nickname")?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Listener" }
      val avatar = user?.get("avatarUrl")?.jsonPrimitive?.contentOrNull?.replace("http://", "https://")
      val content = obj["content"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
      if (content.isBlank()) return null

      val ipLocation =
        (obj["ipLocation"] as? JsonObject)?.get("location")?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

      val inlineReplies =
        (obj["beReplied"] as? JsonArray)?.mapNotNull { repEl ->
          val rObj = repEl as? JsonObject ?: return@mapNotNull null
          val rUser = rObj["user"] as? JsonObject
          val rContent = rObj["content"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          if (rContent.isBlank()) return@mapNotNull null
          CommentReply(
            id = rObj["beRepliedCommentId"]?.jsonPrimitive?.contentOrNull ?: "${cid}_rep",
            authorName = rUser?.get("nickname")?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "User" },
            authorAvatarUrl = rUser?.get("avatarUrl")?.jsonPrimitive?.contentOrNull?.replace("http://", "https://"),
            content = rContent,
          )
        }.orEmpty()

      val replyCount =
        (obj["replyCount"]?.jsonPrimitive?.intOrNull)
          ?: (obj["showFloorComment"] as? JsonObject)?.get("replyCount")?.jsonPrimitive?.intOrNull
          ?: inlineReplies.size

      return CommentItem(
        id = cid,
        source = CommentSource.NETEASE,
        authorName = author,
        authorAvatarUrl = avatar,
        content = content,
        timeMs = obj["time"]?.jsonPrimitive?.longOrNull ?: 0L,
        likeCount = (obj["likedCount"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
        ipLocation = ipLocation,
        isHot = isHotOverride || cid in hotIds,
        replyCount = maxOf(replyCount, inlineReplies.size),
        replies = inlineReplies,
        repliesLoaded = false,
      )
    }
  }
}
