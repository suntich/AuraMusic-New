package com.aura.music.comments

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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class QQCommentProvider(
  private val cookieProvider: () -> String = { "" },
) : CommentProvider {

  override val source: CommentSource = CommentSource.QQ

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .writeTimeout(10, TimeUnit.SECONDS)
      .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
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
      val safeLimit = limit.coerceIn(1, 30)
      val body =
        buildJsonObject {
          put(
            "comm",
            buildJsonObject {
              put("ct", 24)
              put("cv", 0)
            },
          )
          put(
            "req_1",
            buildJsonObject {
              put("method", "DoSearchForQQMusicDesktop")
              put("module", "music.search.SearchCgiService")
              put(
                "param",
                buildJsonObject {
                  put("num_per_page", safeLimit)
                  put("page_num", 1)
                  put("query", keyword.trim())
                  put("search_type", 0)
                },
              )
            },
          )
        }.toString()

      executePostJson(
        url = "https://u.y.qq.com/cgi-bin/musicu.fcg",
        jsonBody = body,
        operation = "qq_search",
        debugLogging = debugLogging,
      ).mapCatching { raw ->
        parseSearchJson(raw)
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
      val parts = remoteId.split("|")
      val songMid = parts.getOrNull(0)?.trim().orEmpty()
      val numericSongId = parts.getOrNull(1)?.trim().orEmpty().ifBlank { songMid }
      val safePage = page.coerceAtLeast(1)
      val safeSize = pageSize.coerceIn(5, 50)

      val cmd = if (sort == CommentSort.HOT) 8 else 6
      val encodedId = URLEncoder.encode(numericSongId, "UTF-8")
      val h5Url =
        "https://c.y.qq.com/base/fcgi-bin/fcg_global_comment_h5.fcg" +
          "?g_tk=5381&loginUin=0&hostUin=0&format=json&inCharset=utf8&outCharset=utf-8" +
          "&notice=0&platform=yqq.json&needNewCode=0&cid=205360772&reqtype=2&biztype=1" +
          "&topid=$encodedId&cmd=$cmd&needmusiccrit=0&pagenum=${safePage - 1}&pagesize=$safeSize"

      val h5Res = executeGet(h5Url, operation = "qq_comments_h5", debugLogging = debugLogging)
      if (h5Res.isSuccess) {
        val parsed = runCatching { parseCommentsJson(h5Res.getOrThrow(), sort, safePage, safeSize) }
        if (parsed.isSuccess && parsed.getOrThrow().items.isNotEmpty()) {
          return@withContext parsed
        }
      }

      // Fallback to musicu CommentReadServer
      val bizId = numericSongId.toLongOrNull() ?: 0L
      val musicuBody =
        buildJsonObject {
          put(
            "comm",
            buildJsonObject {
              put("ct", 24)
              put("cv", 4747474)
            },
          )
          put(
            "req_1",
            buildJsonObject {
              put("module", "music.globalComment.CommentReadServer")
              put("method", "GetNewCommentList")
              put(
                "param",
                buildJsonObject {
                  put("BizType", 1)
                  put("BizId", bizId.toString())
                  put("LastCommentSeqNo", "")
                  put("PageSize", safeSize)
                  put("PageNum", safePage - 1)
                  put("HotType", if (sort == CommentSort.HOT) 1 else 2)
                  put("WithHot", if (sort == CommentSort.HOT) 1 else 0)
                },
              )
            },
          )
        }.toString()

      val musicuRes =
        executePostJson(
          url = "https://u.y.qq.com/cgi-bin/musicu.fcg",
          jsonBody = musicuBody,
          operation = "qq_comments_musicu",
          debugLogging = debugLogging,
        )

      if (musicuRes.isSuccess) {
        return@withContext musicuRes.mapCatching { parseCommentsJson(it, sort, safePage, safeSize) }
      }
      h5Res.mapCatching { parseCommentsJson(it, sort, safePage, safeSize) }
    }

  override suspend fun fetchReplies(
    remoteId: String,
    parentCommentId: String,
    debugLogging: Boolean,
  ): Result<List<CommentReply>> =
    withContext(Dispatchers.IO) {
      val parts = remoteId.split("|")
      val numericSongId = parts.getOrNull(1)?.trim().orEmpty().ifBlank { parts.getOrNull(0)?.trim().orEmpty() }
      val body =
        buildJsonObject {
          put(
            "comm",
            buildJsonObject {
              put("ct", 24)
              put("cv", 4747474)
            },
          )
          put(
            "req_1",
            buildJsonObject {
              put("module", "music.globalComment.CommentReadServer")
              put("method", "GetSubCommentList")
              put(
                "param",
                buildJsonObject {
                  put("BizType", 1)
                  put("BizId", numericSongId)
                  put("CommentId", parentCommentId.trim())
                  put("PageSize", 20)
                  put("PageNum", 0)
                },
              )
            },
          )
        }.toString()

      executePostJson(
        url = "https://u.y.qq.com/cgi-bin/musicu.fcg",
        jsonBody = body,
        operation = "qq_replies",
        debugLogging = debugLogging,
      ).mapCatching { raw ->
        parseRepliesJson(raw)
      }
    }

  private suspend fun executeGet(
    url: String,
    operation: String,
    debugLogging: Boolean,
  ): Result<String> {
    val cookie = cookieProvider().trim()
    var lastErr: CommentError = CommentError.Network("Unknown error")
    for (attempt in 0..1) {
      throttle()
      val startMs = System.currentTimeMillis()
      val reqBuilder =
        Request.Builder()
          .url(url)
          .get()
          .header("User-Agent", DESKTOP_UA)
          .header("Referer", "https://y.qq.com/")
      if (cookie.isNotEmpty()) reqBuilder.header("Cookie", cookie)

      try {
        client.newCall(reqBuilder.build()).execute().use { resp ->
          val dur = System.currentTimeMillis() - startMs
          val body = resp.body?.string().orEmpty()
          CommentDebugLog.record(
            enabled = debugLogging,
            source = "QQ",
            operation = operation,
            httpCode = resp.code,
            durationMs = dur,
            rawMessage = "bytes=${body.length}",
          )
          when {
            resp.code == 401 || resp.code == 403 ->
              return Result.failure(CommentProviderException(CommentError.CookieRequired("HTTP ${resp.code}")))
            resp.code == 429 -> {
              lastErr = CommentError.RateLimited("HTTP 429")
              if (attempt == 0) delay(550L)
            }
            resp.code >= 500 -> {
              lastErr = CommentError.Network("HTTP ${resp.code}")
              if (attempt == 0) delay(400L)
            }
            !resp.isSuccessful || body.isBlank() -> {
              return Result.failure(CommentProviderException(CommentError.ApiChanged("HTTP ${resp.code}")))
            }
            else -> return Result.success(body)
          }
        }
      } catch (io: IOException) {
        val dur = System.currentTimeMillis() - startMs
        CommentDebugLog.record(
          enabled = debugLogging,
          source = "QQ",
          operation = operation,
          httpCode = null,
          durationMs = dur,
          rawMessage = "IOException: ${io.message}",
        )
        lastErr = CommentError.Network(io.localizedMessage ?: "Network error")
        if (attempt == 0) delay(450L)
      }
    }
    return Result.failure(CommentProviderException(lastErr))
  }

  private suspend fun executePostJson(
    url: String,
    jsonBody: String,
    operation: String,
    debugLogging: Boolean,
  ): Result<String> {
    val cookie = cookieProvider().trim()
    var lastErr: CommentError = CommentError.Network("Unknown error")
    for (attempt in 0..1) {
      throttle()
      val startMs = System.currentTimeMillis()
      val reqBuilder =
        Request.Builder()
          .url(url)
          .post(jsonBody.toRequestBody(jsonMediaType))
          .header("User-Agent", DESKTOP_UA)
          .header("Referer", "https://y.qq.com/")
          .header("Origin", "https://y.qq.com")
      if (cookie.isNotEmpty()) reqBuilder.header("Cookie", cookie)

      try {
        client.newCall(reqBuilder.build()).execute().use { resp ->
          val dur = System.currentTimeMillis() - startMs
          val body = resp.body?.string().orEmpty()
          CommentDebugLog.record(
            enabled = debugLogging,
            source = "QQ",
            operation = operation,
            httpCode = resp.code,
            durationMs = dur,
            rawMessage = "bytes=${body.length}",
          )
          when {
            resp.code == 401 || resp.code == 403 ->
              return Result.failure(CommentProviderException(CommentError.CookieRequired("HTTP ${resp.code}")))
            resp.code == 429 -> {
              lastErr = CommentError.RateLimited("HTTP 429")
              if (attempt == 0) delay(550L)
            }
            resp.code >= 500 -> {
              lastErr = CommentError.Network("HTTP ${resp.code}")
              if (attempt == 0) delay(400L)
            }
            !resp.isSuccessful || body.isBlank() -> {
              return Result.failure(CommentProviderException(CommentError.ApiChanged("HTTP ${resp.code}")))
            }
            else -> return Result.success(body)
          }
        }
      } catch (io: IOException) {
        val dur = System.currentTimeMillis() - startMs
        CommentDebugLog.record(
          enabled = debugLogging,
          source = "QQ",
          operation = operation,
          httpCode = null,
          durationMs = dur,
          rawMessage = "IOException: ${io.message}",
        )
        lastErr = CommentError.Network(io.localizedMessage ?: "Network error")
        if (attempt == 0) delay(450L)
      }
    }
    return Result.failure(CommentProviderException(lastErr))
  }

  companion object {
    private const val MIN_INTERVAL_MS = 450L
    private const val DESKTOP_UA =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseSearchJson(rawJson: String): List<SongMatchCandidate> {
      val root = json.parseToJsonElement(rawJson).jsonObject
      val list =
        root["req_1"]?.jsonObject
          ?.get("data")?.jsonObject
          ?.get("body")?.jsonObject
          ?.get("song")?.jsonObject
          ?.get("list")?.jsonArray
          ?: return emptyList()

      return list.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val mid = obj["mid"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val numericId = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          .ifBlank { obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }
        val singers =
          obj["singer"]?.jsonArray
            ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString(" / ")
            .orEmpty()
        val album = obj["album"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val intervalSec = obj["interval"]?.jsonPrimitive?.longOrNull ?: 0L
        SongMatchCandidate(
          source = CommentSource.QQ,
          remoteId = mid,
          secondaryId = numericId,
          title = title,
          artist = singers,
          album = album,
          durationMs = (intervalSec * 1000L).coerceAtLeast(0L),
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

      // Path A: fcg_global_comment_h5.fcg
      if (root.containsKey("comment") || root.containsKey("hot_comment")) {
        val code = root["code"]?.jsonPrimitive?.intOrNull ?: 0
        if (code == 1000 || code == -100001) {
          throw CommentProviderException(CommentError.CookieRequired("QQ code $code"))
        }
        val block =
          if (sort == CommentSort.HOT) {
            (root["hot_comment"] as? JsonObject)?.takeIf {
              (it["commentlist"] as? JsonArray)?.isNotEmpty() == true
            } ?: (root["comment"] as? JsonObject)
          } else {
            root["comment"] as? JsonObject
          }
        val total = block?.get("commenttotal")?.jsonPrimitive?.intOrNull ?: 0
        val arr = (block?.get("commentlist") as? JsonArray) ?: JsonArray(emptyList())
        val items = arr.mapNotNull { el ->
          val obj = el as? JsonObject ?: return@mapNotNull null
          parseH5Comment(obj, isHot = sort == CommentSort.HOT)
        }
        return CommentPagePayload(
          items = items,
          totalCount = maxOf(total, items.size),
          hasMore = (page * pageSize < total) && items.isNotEmpty(),
        )
      }

      // Path B: music.globalComment.CommentReadServer
      val dataObj =
        root["req_1"]?.jsonObject?.get("data") as? JsonObject
          ?: throw CommentProviderException(CommentError.ApiChanged("Unexpected QQ comment payload"))
      val listObj = (dataObj["CommentList"] as? JsonObject) ?: (dataObj["CommentList2"] as? JsonObject) ?: dataObj
      val total = listObj["Total"]?.jsonPrimitive?.intOrNull ?: dataObj["Total"]?.jsonPrimitive?.intOrNull ?: 0
      val hasMoreFlag = (listObj["HasMore"]?.jsonPrimitive?.intOrNull ?: 0) == 1
      val arr = (listObj["Comments"] as? JsonArray) ?: JsonArray(emptyList())

      val items = arr.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val cid = obj["CmId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val content = obj["Content"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (content.isBlank()) return@mapNotNull null
        val subCount = obj["SubComments"]?.jsonArray?.size ?: 0
        val totalSub = obj["TotalSubCommentNum"]?.jsonPrimitive?.intOrNull ?: subCount
        val timeSec = obj["PubTime"]?.jsonPrimitive?.longOrNull ?: 0L
        CommentItem(
          id = cid,
          source = CommentSource.QQ,
          authorName = obj["Nick"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "QQ Listener" },
          authorAvatarUrl = obj["Avatar"]?.jsonPrimitive?.contentOrNull?.replace("http://", "https://"),
          content = content,
          timeMs = if (timeSec in 1L..9_999_999_999L) timeSec * 1000L else timeSec,
          likeCount = (obj["PraiseNum"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
          isHot = sort == CommentSort.HOT,
          replyCount = totalSub,
          replies = emptyList(),
        )
      }

      return CommentPagePayload(
        items = items,
        totalCount = maxOf(total, items.size),
        hasMore = hasMoreFlag || (page * pageSize < total && items.isNotEmpty()),
      )
    }

    fun parseRepliesJson(rawJson: String): List<CommentReply> {
      val root = json.parseToJsonElement(rawJson).jsonObject
      val arr =
        root["req_1"]?.jsonObject
          ?.get("data")?.jsonObject
          ?.get("Comments")?.jsonArray
          ?: return emptyList()
      return arr.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val content = obj["Content"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (content.isBlank()) return@mapNotNull null
        val sec = obj["PubTime"]?.jsonPrimitive?.longOrNull ?: 0L
        CommentReply(
          id = obj["CmId"]?.jsonPrimitive?.contentOrNull ?: content.hashCode().toString(),
          authorName = obj["Nick"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "User" },
          authorAvatarUrl = obj["Avatar"]?.jsonPrimitive?.contentOrNull?.replace("http://", "https://"),
          content = content,
          timeMs = if (sec in 1L..9_999_999_999L) sec * 1000L else sec,
          likeCount = (obj["PraiseNum"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
        )
      }
    }

    private fun parseH5Comment(obj: JsonObject, isHot: Boolean): CommentItem? {
      val cid =
        obj["commentid"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
          ?: obj["rootcommentid"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
          ?: return null
      val content = obj["rootcommentcontent"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
      if (content.isBlank()) return null
      val timeSec = obj["time"]?.jsonPrimitive?.longOrNull ?: 0L
      val middle =
        (obj["middlecommentcontent"] as? JsonArray)?.mapNotNull { repEl ->
          val rObj = repEl as? JsonObject ?: return@mapNotNull null
          val rContent = rObj["subcommentcontent"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          if (rContent.isBlank()) return@mapNotNull null
          CommentReply(
            id = rObj["subcommentid"]?.jsonPrimitive?.contentOrNull ?: "${cid}_sub",
            authorName = rObj["replynick"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "User" },
            content = rContent,
          )
        }.orEmpty()

      return CommentItem(
        id = cid,
        source = CommentSource.QQ,
        authorName =
          obj["nick"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { obj["rootcommentnick"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }
            .ifBlank { "QQ Listener" },
        authorAvatarUrl = obj["avatarurl"]?.jsonPrimitive?.contentOrNull?.replace("http://", "https://"),
        content = content,
        timeMs = if (timeSec in 1L..9_999_999_999L) timeSec * 1000L else timeSec,
        likeCount = (obj["praisenum"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
        isHot = isHot,
        replyCount = middle.size,
        replies = middle,
        repliesLoaded = middle.isNotEmpty(),
      )
    }
  }
}
