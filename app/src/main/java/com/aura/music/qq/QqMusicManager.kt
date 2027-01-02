package com.aura.music.qq

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private val Context.qqDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_qq_prefs")

/**
 * Halcyon-inspired QQ Music client:
 * - Official QQ ptlogin2 QR code login -> check_sig -> OAuth2 POST authorize -> LoginServer.Login
 * - Built-in WebView / manual cookie capture fallback
 * - Strictly local DataStore persistence of session, nickname, avatar & quality preference
 * - User profile sync, created + liked playlists sync, online search, quality-aware vkey stream resolution & lyrics
 */
class QqMusicManager(private val context: Context) {

  private val json = Json { ignoreUnknownKeys = true; isLenient = true }
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val sessionKey = stringPreferencesKey("qq_session_json")

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()

  // Short-lived in-memory vkey cache (songMid+quality -> (url, expiresAtMs))
  private val vkeyCache = ConcurrentHashMap<String, Pair<String, Long>>()

  val sessionFlow: Flow<QqSessionState> =
    context.qqDataStore.data.map { prefs ->
      prefs[sessionKey]?.let {
        runCatching { json.decodeFromString<QqSessionState>(it) }.getOrNull()
      } ?: QqSessionState()
    }

  suspend fun saveSession(session: QqSessionState) {
    context.qqDataStore.edit { prefs ->
      prefs[sessionKey] = json.encodeToString(session)
    }
  }

  suspend fun updatePreferredQuality(quality: QqAudioQuality) {
    val cur = sessionFlow.first()
    saveSession(cur.copy(preferredQuality = quality))
    vkeyCache.clear()
  }

  suspend fun logout() {
    val cur = sessionFlow.first()
    saveSession(QqSessionState(preferredQuality = cur.preferredQuality))
    vkeyCache.clear()
  }

  // --- QR Code Authentication (QQ ptlogin2 + OAuth2 + LoginServer) ---

  suspend fun fetchQrChallenge(): Result<QqQrChallenge> =
    withContext(Dispatchers.IO) {
      runCatching {
        val url =
          "https://ssl.ptlogin2.qq.com/ptqrshow?appid=716027609&e=2&l=M&s=3&d=72&v=4&t=${Math.random()}&daid=383&pt_3rd_aid=100497308"
        val req =
          Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://xui.ptlogin2.qq.com/")
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) error("QR fetch HTTP ${resp.code}")
          val setCookies = resp.headers("Set-Cookie")
          val qrsig =
            setCookies.firstNotNullOfOrNull { header ->
              Regex("qrsig=([^;]+)").find(header)?.groupValues?.getOrNull(1)
            } ?: error("Missing qrsig cookie")
          val bytes = resp.body?.bytes() ?: error("Empty QR image")
          QqQrChallenge(
            qrImageBytes = bytes,
            qrsig = qrsig,
            ptqrToken = calculatePtqrtoken(qrsig),
          )
        }
      }
    }

  suspend fun pollQrStatus(challenge: QqQrChallenge): Pair<QqQrPollStatus, QqSessionState?> =
    withContext(Dispatchers.IO) {
      runCatching {
        val url =
          "https://ssl.ptlogin2.qq.com/ptqrlogin?u1=https%3A%2F%2Fgraph.qq.com%2Foauth2.0%2Flogin_jump" +
            "&ptqrtoken=${challenge.ptqrToken}&ptredirect=0&h=1&t=1&g=1&from_ui=1&ptlang=2052" +
            "&action=0-0-${System.currentTimeMillis()}&js_ver=21020514&js_type=1&login_sig=&pt_uistyle=40" +
            "&aid=716027609&daid=383&pt_3rd_aid=100497308"

        val req =
          Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://xui.ptlogin2.qq.com/")
            .header("Cookie", "qrsig=${challenge.qrsig}")
            .get()
            .build()

        var redirectCookies: List<String> = emptyList()
        val body =
          httpClient.newCall(req).execute().use { resp ->
            redirectCookies = resp.headers("Set-Cookie")
            resp.body?.string().orEmpty()
          }
        val args =
          Regex("ptuiCB\\((.*)\\)").find(body)?.groupValues?.getOrNull(1)
            ?.split(",")
            ?.map { it.trim().trim('\'', '"') }
            .orEmpty()

        val code = args.getOrNull(0) ?: ""
        when (code) {
          "66" -> QqQrPollStatus.WAITING_SCAN to null
          "67" -> QqQrPollStatus.SCANNED_CONFIRMING to null
          "65" -> QqQrPollStatus.EXPIRED to null
          "0" -> {
            val redirectUrl = args.getOrNull(2).orEmpty()
            val nickname = args.getOrNull(5).orEmpty()
            val session = exchangePtSigForSession(redirectUrl, nickname, redirectCookies)
            if (session.isLoggedIn) {
              saveSession(session)
              QqQrPollStatus.SUCCESS to session
            } else {
              QqQrPollStatus.ERROR to null
            }
          }
          else -> QqQrPollStatus.ERROR to null
        }
      }.getOrElse {
        QqQrPollStatus.ERROR to null
      }
    }

  private suspend fun exchangePtSigForSession(
    redirectUrl: String,
    nicknameHint: String,
    initialSetCookies: List<String>,
  ): QqSessionState {
    // Domain-scoped cookie store so qq.com / graph.qq.com / y.qq.com never overwrite each other's skey/p_skey
    val domainCookies = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()

    fun putCookie(domainRaw: String, name: String, value: String, expired: Boolean = false) {
      val dom = domainRaw.trim().trimStart('.').lowercase().ifBlank { "qq.com" }
      val map = domainCookies.getOrPut(dom) { ConcurrentHashMap() }
      if (expired || value.isBlank()) {
        map.remove(name)
      } else {
        map[name] = value
      }
    }

    initialSetCookies.forEach { header ->
      val firstPair = header.substringBefore(';').trim()
      val eq = firstPair.indexOf('=')
      if (eq > 0) {
        putCookie("qq.com", firstPair.substring(0, eq).trim(), firstPair.substring(eq + 1).trim())
      }
    }

    fun findCookie(vararg names: String): String {
      val preferredOrder = listOf("y.qq.com", "u.y.qq.com", "graph.qq.com", "qq.com")
      for (name in names) {
        for (dom in preferredOrder) {
          val v = domainCookies[dom]?.get(name)
          if (!v.isNullOrBlank()) return v
        }
        for ((_, map) in domainCookies) {
          val v = map[name]
          if (!v.isNullOrBlank()) return v
        }
      }
      return ""
    }

    val cookieJar =
      object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
          val now = System.currentTimeMillis()
          cookies.forEach { c ->
            putCookie(c.domain, c.name, c.value, expired = c.expiresAt < now || c.value.isBlank())
          }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
          val host = url.host.lowercase()
          val merged = linkedMapOf<String, String>()
          domainCookies.forEach { (dom, map) ->
            if (host == dom || host.endsWith(".$dom")) {
              merged.putAll(map)
            }
          }
          return merged.map { (k, v) ->
            Cookie.Builder().name(k).value(v).domain(url.host).path("/").build()
          }
        }
      }

    val authClient = httpClient.newBuilder().cookieJar(cookieJar).followRedirects(true).build()
    val noRedirectClient = httpClient.newBuilder().cookieJar(cookieJar).followRedirects(false).build()

    // Step 1: Follow ptlogin check_sig redirectUrl -> obtains graph.qq.com p_skey, uin, pt4_token
    if (redirectUrl.isNotBlank()) {
      runCatching {
        authClient.newCall(
          Request.Builder()
            .url(redirectUrl)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://xui.ptlogin2.qq.com/")
            .get()
            .build()
        ).execute().close()
      }
    }

    // Step 2: Obtain OAuth2 code from graph.qq.com/oauth2.0/authorize (try GET 302 first, then POST consent form)
    val redirectUri = "https://y.qq.com/portal/wx_redirect.html?login_type=1"
    val encRedirectUri = URLEncoder.encode(redirectUri, "UTF-8")
    val pSkey = findCookie("p_skey", "skey")
    val gTk = calculateGtk(pSkey)

    var oauthCode = ""
    runCatching {
      val getAuthUrl =
        "https://graph.qq.com/oauth2.0/authorize?response_type=code&client_id=100497308" +
          "&redirect_uri=$encRedirectUri&state=state&display=pc"
      noRedirectClient.newCall(
        Request.Builder()
          .url(getAuthUrl)
          .header("User-Agent", DESKTOP_UA)
          .header("Referer", "https://y.qq.com/")
          .get()
          .build()
      ).execute().use { resp ->
        val loc = resp.header("Location").orEmpty()
        oauthCode = Regex("[?&]code=([^&]+)").find(loc)?.groupValues?.getOrNull(1).orEmpty()
      }
    }

    if (oauthCode.isBlank()) {
      runCatching {
        val formBody =
          FormBody.Builder()
            .add("response_type", "code")
            .add("client_id", "100497308")
            .add("redirect_uri", redirectUri)
            .add("scope", "get_user_info")
            .add("state", "state")
            .add("switch", "")
            .add("from_ptlogin", "1")
            .add("src", "1")
            .add("update_auth", "1")
            .add("openapi", "80901010")
            .add("g_tk", gTk.toString())
            .add("auth_time", System.currentTimeMillis().toString())
            .add("ui", java.util.UUID.randomUUID().toString())
            .build()

        noRedirectClient.newCall(
          Request.Builder()
            .url("https://graph.qq.com/oauth2.0/authorize")
            .header("User-Agent", DESKTOP_UA)
            .header(
              "Referer",
              "https://graph.qq.com/oauth2.0/show?which=Login&display=pc&response_type=code&client_id=100497308",
            )
            .post(formBody)
            .build()
        ).execute().use { resp ->
          val loc = resp.header("Location").orEmpty()
          oauthCode = Regex("[?&]code=([^&]+)").find(loc)?.groupValues?.getOrNull(1).orEmpty()
          if (oauthCode.isBlank()) {
            val html = resp.body?.string().orEmpty()
            oauthCode = Regex("[?&]code=([A-Za-z0-9_\\-]+)").find(html)?.groupValues?.getOrNull(1).orEmpty()
          }
        }
      }
    }

    // Step 3: Hit wx_redirect and exchange OAuth code via music.login.LoginServer.Login for qm_keyst / musickey
    var serverNick = ""
    var serverAvatar = ""
    var serverMusicId = ""
    var serverMusicKey = ""

    if (oauthCode.isNotBlank()) {
      runCatching {
        authClient.newCall(
          Request.Builder()
            .url("$redirectUri&code=${URLEncoder.encode(oauthCode, "UTF-8")}&state=state")
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://graph.qq.com/")
            .get()
            .build()
        ).execute().close()
      }

      runCatching {
        val uinCandidate = normalizeUin(findCookie("uin", "p_uin", "wxuin"))
        val loginPayload =
          buildJsonObject {
            put(
              "comm",
              buildJsonObject {
                put("ct", 19)
                put("cv", 1859)
                if (uinCandidate.isNotBlank()) put("uin", uinCandidate)
              },
            )
            put(
              "req",
              buildJsonObject {
                put("module", "music.login.LoginServer")
                put("method", "Login")
                put(
                  "param",
                  buildJsonObject {
                    put("code", oauthCode)
                    put("platform", 20)
                    put("strAppid", "100497308")
                    put("tmeLoginType", 2)
                  },
                )
              },
            )
          }
        val raw =
          authClient.newCall(
            Request.Builder()
              .url("https://u.y.qq.com/cgi-bin/musicu.fcg")
              .header("User-Agent", DESKTOP_UA)
              .header("Referer", "https://y.qq.com/")
              .header("Origin", "https://y.qq.com")
              .post(loginPayload.toString().toRequestBody(jsonMediaType))
              .build()
          ).execute().use { resp ->
            resp.body?.string().orEmpty()
          }
        val dataObj = json.parseToJsonElement(raw).jsonObject["req"]?.jsonObject?.get("data")?.jsonObject
        if (dataObj != null) {
          serverMusicKey =
            dataObj["musickey"]?.jsonPrimitive?.contentOrNull
              ?: dataObj["qm_keyst"]?.jsonPrimitive?.contentOrNull
              ?: dataObj["qqmusic_key"]?.jsonPrimitive?.contentOrNull
              ?: ""
          serverMusicId =
            dataObj["musicid"]?.jsonPrimitive?.contentOrNull
              ?: dataObj["str_musicid"]?.jsonPrimitive?.contentOrNull
              ?: ""
          serverNick = dataObj["nick"]?.jsonPrimitive?.contentOrNull.orEmpty()
          serverAvatar = dataObj["headimgurl"]?.jsonPrimitive?.contentOrNull.orEmpty()
        }
      }
    }

    val rawUin =
      serverMusicId.ifBlank {
        normalizeUin(findCookie("uin", "p_uin", "wxuin", "musicid"))
      }.ifBlank {
        Regex("[?&]uin=o?0*([0-9]+)").find(redirectUrl)?.groupValues?.getOrNull(1).orEmpty()
      }

    val qmKeyst =
      serverMusicKey.ifBlank {
        findCookie("qm_keyst", "qqmusic_key", "musickey", "p_skey", "skey")
      }

    val flatCookies = linkedMapOf<String, String>()
    domainCookies.values.forEach { flatCookies.putAll(it) }
    if (rawUin.isNotBlank()) {
      flatCookies.putIfAbsent("uin", "o$rawUin")
      flatCookies["tmeLoginType"] = "2"
    }
    if (qmKeyst.isNotBlank()) {
      flatCookies["qm_keyst"] = qmKeyst
      flatCookies["qqmusic_key"] = qmKeyst
    }
    val cookieStr = flatCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }

    val curQuality = sessionFlow.first().preferredQuality
    val initialSession =
      QqSessionState(
        uin = rawUin,
        qmKeyst = qmKeyst,
        cookie = cookieStr,
        nickname = serverNick.ifBlank { nicknameHint }.ifBlank { if (rawUin.isNotBlank()) "QQ $rawUin" else "" },
        avatarUrl = serverAvatar,
        preferredQuality = curQuality,
      )

    return if (initialSession.isLoggedIn) {
      enrichSessionWithProfile(initialSession)
    } else {
      initialSession
    }
  }

  suspend fun importManualCookie(rawCookie: String): Result<QqSessionState> =
    withContext(Dispatchers.IO) {
      runCatching {
        val pairs = linkedMapOf<String, String>()
        rawCookie.split(";").forEach { part ->
          val idx = part.indexOf('=')
          if (idx > 0) {
            val k = part.substring(0, idx).trim()
            val v = part.substring(idx + 1).trim()
            if (k.isNotEmpty() && v.isNotEmpty()) {
              pairs[k] = v
            }
          }
        }

        val uin =
          normalizeUin(pairs["uin"] ?: pairs["p_uin"] ?: pairs["wxuin"] ?: pairs["musicid"] ?: "")
        val keyst =
          pairs["qm_keyst"]
            ?: pairs["qqmusic_key"]
            ?: pairs["musickey"]
            ?: pairs["p_skey"]
            ?: pairs["skey"]
            ?: ""
        require(uin.isNotBlank() && keyst.isNotBlank()) { "Cookie missing uin or qm_keyst" }

        pairs.putIfAbsent("qm_keyst", keyst)
        pairs.putIfAbsent("qqmusic_key", keyst)
        val normalizedCookie = pairs.entries.joinToString("; ") { "${it.key}=${it.value}" }

        val cur = sessionFlow.first()
        val initial =
          QqSessionState(
            uin = uin,
            qmKeyst = keyst,
            cookie = normalizedCookie,
            nickname = "QQ $uin",
            preferredQuality = cur.preferredQuality,
          )
        val enriched = enrichSessionWithProfile(initial)
        saveSession(enriched)
        enriched
      }
    }

  suspend fun refreshUserProfile(): Result<QqSessionState> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cur = sessionFlow.first()
        require(cur.isLoggedIn) { "Not logged in" }
        val enriched = enrichSessionWithProfile(cur)
        saveSession(enriched)
        enriched
      }
    }

  private fun enrichSessionWithProfile(session: QqSessionState): QqSessionState {
    if (!session.isLoggedIn) return session
    return runCatching {
      val gTk = calculateGtk(session.qmKeyst)
      val url =
        "https://c.y.qq.com/rsc/fcgi-bin/fcg_get_profile_homepage.fcg?cid=205360838&ct=20" +
          "&userid=${URLEncoder.encode(session.uin, "UTF-8")}&reqfrom=1&reqtype=0&format=json&g_tk=$gTk"
      val req =
        Request.Builder()
          .url(url)
          .header("User-Agent", DESKTOP_UA)
          .header("Referer", "https://y.qq.com/portal/profile.html")
          .header("Cookie", session.cookie)
          .get()
          .build()

      val raw =
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return session
          resp.body?.string().orEmpty()
        }
      val creator = json.parseToJsonElement(raw).jsonObject["data"]?.jsonObject?.get("creator")?.jsonObject
      val nick = creator?.get("nick")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
      val head = creator?.get("headpic")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
      session.copy(
        nickname = nick ?: session.nickname.ifBlank { "QQ ${session.uin}" },
        avatarUrl = head ?: session.avatarUrl,
      )
    }.getOrDefault(session)
  }

  // --- Online Search & Playlists ---

  private fun catalogRequest(module:String, method:String, param:kotlinx.serialization.json.JsonObject):kotlinx.serialization.json.JsonObject {
    val payload=buildJsonObject { put("comm",buildJsonObject {put("ct",11);put("cv",14000000);put("format","json")});put("req",buildJsonObject {put("module",module);put("method",method);put("param",param)}) }
    val req=Request.Builder().url("https://u.y.qq.com/cgi-bin/musicu.fcg").header("Referer","https://y.qq.com/").header("User-Agent",DESKTOP_UA).post(payload.toString().toRequestBody(jsonMediaType)).build()
    return httpClient.newCall(req).execute().use { r -> check(r.isSuccessful){"QQ HTTP ${r.code}"};val obj=json.parseToJsonElement(r.body!!.string()).jsonObject.getValue("req").jsonObject;check(obj["code"]?.jsonPrimitive?.intOrNull==0){"QQ: ${obj["code"]}"};obj.getValue("data").jsonObject }
  }

  suspend fun cloudChart()=withContext(Dispatchers.IO) {
    val param=buildJsonObject {put("topId",26);put("offset",0);put("num",24)}
    val data=runCatching {catalogRequest("music.musicToplist.Toplist","GetDetail",param)}.getOrElse { catalogRequest("musicToplist.ToplistInfoServer","GetDetail",param) }
    parseQqSongList(data.getValue("songInfoList").jsonArray).distinctBy { it.songMid }.also {check(it.isNotEmpty()) {"QQ chart empty"}}
  }

  suspend fun playlistFromShare(text:String):String=withContext(Dispatchers.IO) {
    var url=Regex("""https://[^\s，。】]+""").find(text)?.value ?: error("请粘贴 QQ 音乐歌单链接")
    val redirects=OkHttpClient.Builder().followRedirects(false).build()
    repeat(5){
      com.aura.music.data.CloudPlaylistLink.parse(url)?.qqId?.let { return@withContext it }
      val uri=java.net.URI(url);require(uri.scheme=="https" && uri.host in setOf("y.qq.com","i.y.qq.com","c.y.qq.com") && uri.userInfo==null && uri.port==-1){"仅支持 QQ 音乐歌单链接"}
      url=redirects.newCall(Request.Builder().url(url).get().build()).execute().use { r -> val next=r.header("Location") ?: error("无法识别歌单，请复制完整歌单链接");uri.resolve(next).toString() }
    };error("歌单链接跳转过多")
  }

  suspend fun searchCatalog(query:String,type:QqSearchType):Result<List<QqSearchHit>> = withContext(Dispatchers.IO) {
    val mobile=runCatching {
      val code=when(type){ QqSearchType.SONG->0;QqSearchType.ALBUM->2;QqSearchType.ARTIST->1 }
      val data=catalogRequest("music.search.SearchCgiService","DoSearchForQQMusicMobile",buildJsonObject {put("query",query.trim());put("search_type",code);put("num_per_page",30);put("page_num",1);put("highlight",0);put("searchid",System.currentTimeMillis().toString())})
      val rows=data.getValue("body").jsonObject.getValue(type.section).jsonObject.getValue("list").jsonArray
      if(type==QqSearchType.SONG) parseQqSongList(rows).map { QqSearchHit(it.songMid,it.title,it.artist,it) }
      else rows.mapNotNull { e -> val o=e.jsonObject
        fun field(vararg keys:String)=keys.firstNotNullOfOrNull { (o[it] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
        val mid=field("albumMID","singerMID","albumMid","singerMid","mid","album_mid","singer_mid") ?: return@mapNotNull null
        val title=field("albumName","singerName","name","album_name","singer_name") ?: return@mapNotNull null
        QqSearchHit(mid,title,field("singerName","subtitle","publishDate").orEmpty(),null)
      }
    }.getOrNull();if(!mobile.isNullOrEmpty())return@withContext Result.success(mobile.distinctBy { it.mid })
    // Prefer the full song record (file MID, duration and cover); quick search is also available to guests.
    if(type==QqSearchType.SONG){
      searchTracks(query).getOrNull()?.takeIf { it.isNotEmpty() }?.let { tracks ->
        return@withContext Result.success(tracks.map { QqSearchHit(it.songMid,it.title,it.artist,it) })
      }
    }
    runCatching {
      val term=URLEncoder.encode(query.trim(),"UTF-8")
      val req=Request.Builder().url("https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?format=json&key=$term").header("Referer","https://y.qq.com/").header("User-Agent",DESKTOP_UA).build()
      val raw=httpClient.newCall(req).execute().use { check(it.isSuccessful){"QQ HTTP ${it.code}"};it.body!!.string() }
      parseQuickSearch(raw,type)
    }
  }

  suspend fun searchTracks(query: String, limit: Int = 25): Result<List<QqTrackItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanQuery = query.trim()
        require(cleanQuery.isNotEmpty()) { "Empty query" }
        val session = sessionFlow.first()
        val payload =
          buildJsonObject {
            put(
              "comm",
              buildJsonObject {
                put("ct", 24)
                put("cv", 0)
                if (session.uin.isNotBlank()) put("uin", session.uin)
              },
            )
            put(
              "req_1",
              buildJsonObject {
                put("module", "music.search.SearchCgiService")
                put("method", "DoSearchForQQMusicDesktop")
                put(
                  "param",
                  buildJsonObject {
                    put("num_per_page", limit)
                    put("page_num", 1)
                    put("query", cleanQuery)
                    put("search_type", 0)
                  },
                )
              },
            )
          }

        val reqBuilder =
          Request.Builder()
            .url("https://u.y.qq.com/cgi-bin/musicu.fcg")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://y.qq.com/")
        if (session.cookie.isNotBlank()) {
          reqBuilder.header("Cookie", session.cookie)
        }

        val raw =
          httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) error("QQ Search HTTP ${resp.code}")
            resp.body?.string().orEmpty()
          }

        val root = json.parseToJsonElement(raw).jsonObject
        val reply = (root["req_1"] ?: root["req"])?.jsonObject ?: error("Missing search response")
        for (node in listOf(root,reply)) node["code"]?.jsonPrimitive?.contentOrNull?.let { if(it!="0") error("QQ search code $it") }
        val songList =
          reply
            ?.get("data")?.jsonObject
            ?.get("body")?.jsonObject
            ?.get("song")?.jsonObject
            ?.get("list")?.jsonArray
            ?: error("Missing QQ song list")

        songList.mapNotNull { elem ->
          val obj = elem.jsonObject
          val songMid = obj["mid"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
          val title = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
          val songId = obj["id"]?.jsonPrimitive?.longOrNull ?: 0L
          val singers =
            obj["singer"]?.jsonArray?.mapNotNull { sObj ->
              sObj.jsonObject["name"]?.jsonPrimitive?.contentOrNull
            }?.joinToString(" / ").orEmpty()
          val albObj = obj["album"]?.jsonObject
          val albumName = albObj?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
          val albumMid = albObj?.get("mid")?.jsonPrimitive?.contentOrNull.orEmpty()
          val fileObj = obj["file"]?.jsonObject
          val mediaMid = fileObj?.get("media_mid")?.jsonPrimitive?.contentOrNull ?: songMid
          val intervalSec = obj["interval"]?.jsonPrimitive?.longOrNull ?: 210L
          val coverUrl =
            if (albumMid.isNotBlank()) "https://y.gtimg.cn/music/photo_new/T002R500x500M000$albumMid.jpg"
            else ""
          QqTrackItem(
            songMid = songMid,
            mediaMid = mediaMid,
            songId = songId,
            title = title,
            artist = singers,
            album = albumName,
            albumMid = albumMid,
            durationMs = intervalSec * 1000L,
            coverUrl = coverUrl,
          )
        }
      }
    }

  suspend fun fetchUserPlaylists(): Result<List<QqPlaylistSummary>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val session = sessionFlow.first()
        require(session.isLoggedIn) { "QQ Music session not connected" }
        val gTk = calculateGtk(session.qmKeyst)
        val merged = linkedMapOf<String, QqPlaylistSummary>()

        // Source 1: Profile homepage (includes "我喜欢" + created playlists + nick/avatar update)
        runCatching {
          val profileUrl =
            "https://c.y.qq.com/rsc/fcgi-bin/fcg_get_profile_homepage.fcg?cid=205360838&ct=20" +
              "&userid=${URLEncoder.encode(session.uin, "UTF-8")}&reqfrom=1&reqtype=0&format=json&g_tk=$gTk"
          val raw =
            httpClient.newCall(
              Request.Builder()
                .url(profileUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Referer", "https://y.qq.com/portal/profile.html")
                .header("Cookie", session.cookie)
                .get()
                .build()
            ).execute().use { resp ->
              if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
          if (raw.isNotBlank()) {
            val data = json.parseToJsonElement(raw).jsonObject["data"]?.jsonObject
            // Update profile nickname/avatar if present
            val creator = data?.get("creator")?.jsonObject
            val nick = creator?.get("nick")?.jsonPrimitive?.contentOrNull
            val head = creator?.get("headpic")?.jsonPrimitive?.contentOrNull
            if (!nick.isNullOrBlank() || !head.isNullOrBlank()) {
              saveSession(
                session.copy(
                  nickname = nick?.takeIf { it.isNotBlank() } ?: session.nickname,
                  avatarUrl = head?.takeIf { it.isNotBlank() } ?: session.avatarUrl,
                )
              )
            }
            // Liked songs / Favorites playlist inside mymusic
            data?.get("mymusic")?.jsonArray?.forEach { elem ->
              val obj = elem.jsonObject
              val tid = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
              val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "我喜欢"
              val cnt = obj["num0"]?.jsonPrimitive?.intOrNull ?: 0
              val pic = obj["picurl"]?.jsonPrimitive?.contentOrNull.orEmpty()
              if (tid.isNotBlank() && tid != "0") {
                merged[tid] = QqPlaylistSummary(disstid = tid, title = title, songCount = cnt, coverUrl = pic)
              }
            }
            // User created playlists inside mydiss.list
            data?.get("mydiss")?.jsonObject?.get("list")?.jsonArray?.forEach { elem ->
              val obj = elem.jsonObject
              val tid = obj["dissid"]?.jsonPrimitive?.contentOrNull.orEmpty()
              val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "QQ Playlist"
              val sub = obj["subtitle"]?.jsonPrimitive?.contentOrNull.orEmpty()
              val cnt = Regex("(\\d+)").find(sub)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
              val pic = obj["picurl"]?.jsonPrimitive?.contentOrNull.orEmpty()
              if (tid.isNotBlank() && tid != "0") {
                merged[tid] = QqPlaylistSummary(disstid = tid, title = title, songCount = cnt, coverUrl = pic)
              }
            }
          }
        }

        // Source 2: Created songlist endpoint
        val url =
          "https://c.y.qq.com/rsc/fcgi-bin/fcg_get_created_songlist.fcg?hostuin=${session.uin}&g_tk=$gTk&format=json&inCharset=utf8&outCharset=utf-8"
        val req =
          Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://y.qq.com/portal/profile.html")
            .header("Cookie", session.cookie)
            .get()
            .build()

        val raw =
          httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Playlist fetch HTTP ${resp.code}")
            resp.body?.string().orEmpty()
          }
        val root = json.parseToJsonElement(raw).jsonObject
        val dissList =
          root["data"]?.jsonObject?.get("disslist")?.jsonArray ?: JsonArray(emptyList())

        dissList.forEach { item ->
          val obj = item.jsonObject
          val tid = obj["tid"]?.jsonPrimitive?.contentOrNull ?: return@forEach
          if (tid == "0") return@forEach
          val name = obj["diss_name"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "QQ Playlist" }
          val cnt = obj["song_cnt"]?.jsonPrimitive?.intOrNull ?: 0
          val pic = obj["diss_cover"]?.jsonPrimitive?.contentOrNull.orEmpty()
          merged[tid] = QqPlaylistSummary(disstid = tid, title = name, songCount = cnt, coverUrl = pic)
        }

        merged.values.toList()
      }
    }

  suspend fun fetchPlaylistTracks(disstid: String): Result<List<QqTrackItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val session = sessionFlow.first()
        val cookieHeader = buildEffectiveCookieHeader(session)
        val url =
          "https://c.y.qq.com/qzone/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg?type=1&json=1&utf8=1&onlysong=0&new_format=1&disstid=$disstid&format=json"
        val reqBuilder =
          Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://y.qq.com/n/ryqq/playlist/$disstid")
            .get()
        if (cookieHeader.isNotBlank()) reqBuilder.header("Cookie", cookieHeader)

        val primaryTracks =
          runCatching {
            val raw =
              httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("Playlist tracks HTTP ${resp.code}")
                resp.body?.string().orEmpty()
              }
            val root = json.parseToJsonElement(raw).jsonObject
            val cdObj = root["cdlist"]?.jsonArray?.firstOrNull()?.jsonObject
            val songList = cdObj?.get("songlist")?.jsonArray ?: JsonArray(emptyList())
            parseQqSongList(songList)
          }.getOrDefault(emptyList())

        if (primaryTracks.isNotEmpty()) return@runCatching primaryTracks

        // Fallback: musicu uniform_get_Dissinfo (works reliably for Liked songs & new playlists)
        val dissIdLong = disstid.toLongOrNull() ?: return@runCatching emptyList()
        val gTk = calculateGtk(session.qmKeyst)
        val payload =
          buildJsonObject {
            put(
              "comm",
              buildJsonObject {
                put("ct", 24)
                put("cv", 0)
                put("g_tk", gTk)
                if (session.uin.isNotBlank()) put("uin", session.uin)
                if (session.qmKeyst.isNotBlank()) {
                  put("authst", session.qmKeyst)
                  put("tmeLoginType", 2)
                }
                put("format", "json")
              },
            )
            put(
              "req_0",
              buildJsonObject {
                put("module", "music.srfDissInfo.aiDissInfo")
                put("method", "uniform_get_Dissinfo")
                put(
                  "param",
                  buildJsonObject {
                    put("disstid", dissIdLong)
                    put("userinfo", 1)
                    put("tag", 1)
                    put("song_begin", 0)
                    put("song_num", 200)
                    put("onlysonglist", 0)
                  },
                )
              },
            )
          }
        val fbReq =
          Request.Builder()
            .url("https://u.y.qq.com/cgi-bin/musicu.fcg")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://y.qq.com/")
            .header("Origin", "https://y.qq.com")
            .apply { if (cookieHeader.isNotBlank()) header("Cookie", cookieHeader) }
            .build()
        val fbRaw =
          httpClient.newCall(fbReq).execute().use { resp ->
            if (!resp.isSuccessful) error("Playlist fallback HTTP ${resp.code}")
            resp.body?.string().orEmpty()
          }
        val fbRoot = json.parseToJsonElement(fbRaw).jsonObject
        val songList =
          fbRoot["req_0"]?.jsonObject
            ?.get("data")?.jsonObject
            ?.get("songlist")?.jsonArray
            ?: JsonArray(emptyList())
        parseQqSongList(songList)
      }
    }

  private fun parseQqSongList(songList: JsonArray): List<QqTrackItem> =
    songList.mapNotNull { elem ->
      val obj = elem.jsonObject
      val songMid = obj["mid"]?.jsonPrimitive?.contentOrNull
        ?: obj["songmid"]?.jsonPrimitive?.contentOrNull
        ?: return@mapNotNull null
      val title = obj["name"]?.jsonPrimitive?.contentOrNull
        ?: obj["songname"]?.jsonPrimitive?.contentOrNull
        ?: return@mapNotNull null
      val songId = obj["id"]?.jsonPrimitive?.longOrNull ?: obj["songid"]?.jsonPrimitive?.longOrNull ?: 0L
      val singers =
        obj["singer"]?.jsonArray?.mapNotNull {
          it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
        }?.joinToString(" / ").orEmpty()
      val albObj = obj["album"]?.jsonObject
      val albumName = albObj?.get("name")?.jsonPrimitive?.contentOrNull
        ?: obj["albumname"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val albumMid = albObj?.get("mid")?.jsonPrimitive?.contentOrNull
        ?: obj["albummid"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val fileObj = obj["file"]?.jsonObject
      val mediaMid =
        fileObj?.get("media_mid")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
          ?: fileObj?.get("strMediaMid")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
          ?: obj["strMediaMid"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
          ?: songMid
      val interval = obj["interval"]?.jsonPrimitive?.longOrNull ?: 210L
      val coverUrl =
        if (albumMid.isNotBlank()) "https://y.gtimg.cn/music/photo_new/T002R500x500M000$albumMid.jpg" else ""
      QqTrackItem(
        songMid = songMid,
        mediaMid = mediaMid,
        songId = songId,
        title = title,
        artist = singers,
        album = albumName,
        albumMid = albumMid,
        durationMs = interval * 1000L,
        coverUrl = coverUrl,
      )
    }

  suspend fun getCookieHeader(): String =
    withContext(Dispatchers.IO) {
      buildEffectiveCookieHeader(sessionFlow.first())
    }

  fun invalidateStreamCache(uriString: String) {
    if (!uriString.startsWith("qqmusic://track/")) return
    val songMid = uriString.removePrefix("qqmusic://track/").substringBefore("/").trim()
    if (songMid.isBlank()) return
    vkeyCache.keys.filter { it.startsWith("${songMid}_") }.forEach { vkeyCache.remove(it) }
  }

  /**
   * Resolves a playable stream URL for `qqmusic://track/<songMid>/<mediaMid>` with automatic quality downgrade fallback.
   */
  suspend fun resolveStreamUrl(uriString: String): String? =
    withContext(Dispatchers.IO) {
      if (!uriString.startsWith("qqmusic://track/")) return@withContext uriString
      val parts = uriString.removePrefix("qqmusic://track/").split("/")
      val songMid = parts.getOrNull(0).orEmpty()
      val mediaMid = parts.getOrNull(1).orEmpty().ifBlank { songMid }
      if (songMid.isBlank()) return@withContext null

      val session = sessionFlow.first()
      val cacheKey = "${songMid}_${session.preferredQuality.name}"
      val cached = vkeyCache[cacheKey]
      if (cached != null && System.currentTimeMillis() < cached.second) {
        val cookieHeader = buildEffectiveCookieHeader(session)
        if (probeStreamUrl(cached.first, cookieHeader)) {
          return@withContext cached.first
        }
        vkeyCache.remove(cacheKey)
      }

      val midCandidates = listOf(mediaMid, songMid).distinct().filter { it.isNotBlank() }
      val qualitiesToTry = qualityFallbackChain(session.preferredQuality)

      for (q in qualitiesToTry) {
        for (mid in midCandidates) {
          val resolved = requestVkeyUrl(songMid, "${q.prefix}$mid${q.ext}", session)
          if (!resolved.isNullOrBlank()) {
            vkeyCache[cacheKey] = resolved to (System.currentTimeMillis() + 15 * 60_000L)
            return@withContext resolved
          }
        }
      }
      for (mid in midCandidates) {
        val m4a = requestVkeyUrl(songMid, "C400$mid.m4a", session)
        if (!m4a.isNullOrBlank()) {
          vkeyCache[cacheKey] = m4a to (System.currentTimeMillis() + 15 * 60_000L)
          return@withContext m4a
        }
      }
      // Last-resort auto-filename request let server pick default playable purl
      val autoResolved = requestVkeyUrl(songMid, filename = null, session = session)
      if (!autoResolved.isNullOrBlank()) {
        vkeyCache[cacheKey] = autoResolved to (System.currentTimeMillis() + 15 * 60_000L)
      }
      autoResolved
    }

  private fun requestVkeyUrl(songMid: String, filename: String?, session: QqSessionState): String? {
    val endpoints =
      if (filename != null) {
        listOf(
          "music.vkey.GetEVkey" to "CgiGetEVkey",
          "vkey.GetVkeyServer" to "CgiGetVkey",
          "music.vkey.GetVkey" to "CgiGetVkey",
        )
      } else {
        listOf(
          "vkey.GetVkeyServer" to "CgiGetVkey",
          "music.vkey.GetEVkey" to "CgiGetEVkey",
          "music.vkey.GetVkey" to "CgiGetVkey",
        )
      }
    val hosts = listOf("https://u.y.qq.com/cgi-bin/musicu.fcg", "https://u6.y.qq.com/cgi-bin/musicu.fcg")
    val cookieHeader = buildEffectiveCookieHeader(session)
    val guid =
      session.uin.takeIf { it.isNotBlank() }?.let { (it.hashCode().toLong() and 0x7FFFFFFFL).plus(1000000000L).toString() }
        ?: "7347291408"

    for (hostUrl in hosts) {
      for ((module, method) in endpoints) {
        val candidateUrls =
          runCatching {
            val payload = buildVkeyRequestPayload(songMid, filename, session, module, method, guid)
            val reqBuilder =
              Request.Builder()
                .url(hostUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", DESKTOP_UA)
                .header("Referer", "https://y.qq.com/")
                .header("Origin", "https://y.qq.com")
            if (cookieHeader.isNotBlank()) reqBuilder.header("Cookie", cookieHeader)

            val raw =
              httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string().orEmpty()
              }
            val dataObj = json.parseToJsonElement(raw).jsonObject["req_0"]?.jsonObject?.get("data")?.jsonObject
              ?: return@runCatching emptyList()
            val info = dataObj["midurlinfo"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@runCatching emptyList()
            val purl =
              listOf("purl", "wifiurl", "flowurl")
                .firstNotNullOfOrNull { key ->
                  info[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() && !isEncryptedQqStreamUrl(it) }
                }.orEmpty()
            if (purl.isBlank()) {
              return@runCatching emptyList()
            }
            val sips =
              dataObj["sip"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
                ?.filter { it.startsWith("http") }
                .orEmpty()
            buildCandidateStreamUrls(purl, sips)
          }.getOrDefault(emptyList())

        for (candidate in candidateUrls) {
          if (probeStreamUrl(candidate, cookieHeader)) {
            return candidate
          }
        }
      }
    }
    return null
  }

  private fun probeStreamUrl(url: String, cookieHeader: String = ""): Boolean =
    runCatching {
      val probeClient =
        httpClient.newBuilder()
          .connectTimeout(6, TimeUnit.SECONDS)
          .readTimeout(6, TimeUnit.SECONDS)
          .build()
      val getReq =
        Request.Builder()
          .url(url)
          .header("User-Agent", DESKTOP_UA)
          .header("Referer", "https://y.qq.com/")
          .header("Origin", "https://y.qq.com")
          .apply { if (cookieHeader.isNotBlank()) header("Cookie", cookieHeader) }
          .header("Range", "bytes=0-63")
          .get()
          .build()
      val getResult =
        probeClient.newCall(getReq).execute().use { resp ->
          val contentType = resp.header("Content-Type").orEmpty().lowercase()
          when {
            (resp.code == 200 || resp.code == 206) && !contentType.contains("text/html") -> true
            resp.code == 405 || resp.code == 416 -> null
            else -> false
          }
        }
      if (getResult != null) return@runCatching getResult

      val headReq =
        Request.Builder()
          .url(url)
          .header("User-Agent", DESKTOP_UA)
          .header("Referer", "https://y.qq.com/")
          .header("Origin", "https://y.qq.com")
          .apply { if (cookieHeader.isNotBlank()) header("Cookie", cookieHeader) }
          .head()
          .build()
      probeClient.newCall(headReq).execute().use { resp ->
        val contentType = resp.header("Content-Type").orEmpty().lowercase()
        resp.code in 200..299 && !contentType.contains("text/html")
      }
    }.getOrDefault(false)

  /**
   * Fetches official LRC + bilingual translation from QQ Music for a `songMid`.
   */
  suspend fun fetchLyricsForSongMid(songMid: String): Pair<String, String>? =
    withContext(Dispatchers.IO) {
      runCatching {
        val enc = URLEncoder.encode(songMid, "UTF-8")
        val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=$enc&format=json&nobase64=1"
        val session = sessionFlow.first()
        val cookieHeader = buildEffectiveCookieHeader(session)
        val reqBuilder =
          Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://y.qq.com/")
            .get()
        if (cookieHeader.isNotBlank()) reqBuilder.header("Cookie", cookieHeader)

        val raw =
          httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string().orEmpty()
          }
        val obj = json.parseToJsonElement(raw).jsonObject
        val lyric = obj["lyric"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val trans = obj["trans"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (lyric.isBlank()) null else lyric to trans
      }.getOrNull()
    }

  companion object {
    private const val DESKTOP_UA =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val FALLBACK_HTTPS_SIPS =
      listOf(
        "https://isure.stream.qqmusic.qq.com/",
        "https://ws.stream.qqmusic.qq.com/",
        "https://dl.stream.qqmusic.qq.com/",
      )

    fun normalizeUin(raw: String): String {
      val stripped = raw.trim().removePrefix("o").trimStart('0')
      return if (stripped.isNotBlank()) stripped else raw.trim()
    }

    fun calculatePtqrtoken(qrsig: String): Long {
      var e = 0L
      for (ch in qrsig) {
        e += (e shl 5) + ch.code.toLong()
      }
      return 2147483647L and e
    }

    fun calculateGtk(skey: String): Long {
      var hash = 5381L
      for (ch in skey) {
        hash += (hash shl 5) + ch.code.toLong()
      }
      return hash and 0x7FFFFFFFL
    }

    fun qualityFallbackChain(preferred: QqAudioQuality): List<QqAudioQuality> =
      when (preferred) {
        QqAudioQuality.HIRES -> listOf(QqAudioQuality.HIRES, QqAudioQuality.SQ_FLAC, QqAudioQuality.HQ_320, QqAudioQuality.STANDARD_128)
        QqAudioQuality.SQ_FLAC -> listOf(QqAudioQuality.SQ_FLAC, QqAudioQuality.HQ_320, QqAudioQuality.STANDARD_128)
        QqAudioQuality.HQ_320 -> listOf(QqAudioQuality.HQ_320, QqAudioQuality.STANDARD_128)
        QqAudioQuality.STANDARD_128 -> listOf(QqAudioQuality.STANDARD_128)
      }

    fun isEncryptedQqStreamUrl(purlOrUrl: String): Boolean {
      val pathOnly = purlOrUrl.substringBefore('?').lowercase()
      return pathOnly.endsWith(".mflac") || pathOnly.endsWith(".mgg")
    }

    fun buildEffectiveCookieHeader(session: QqSessionState): String {
      val base = session.cookie.trim()
      if (!session.isLoggedIn) return base
      val parts = linkedMapOf<String, String>()
      base.split(";").forEach { segment ->
        val idx = segment.indexOf('=')
        if (idx > 0) {
          val k = segment.substring(0, idx).trim()
          val v = segment.substring(idx + 1).trim()
          if (k.isNotEmpty() && v.isNotEmpty()) parts[k] = v
        }
      }
      val isWeChatLogin = session.qmKeyst.startsWith("W_X_") || parts.containsKey("wxuin")
      if (isWeChatLogin) {
        parts.putIfAbsent("wxuin", session.uin)
        parts.putIfAbsent("uin", session.uin)
        parts["tmeLoginType"] = "1"
      } else {
        parts.putIfAbsent("uin", "o${session.uin}")
        parts.putIfAbsent("p_uin", "o${session.uin}")
        parts.putIfAbsent("tmeLoginType", "2")
      }
      parts["qm_keyst"] = session.qmKeyst
      parts["qqmusic_key"] = session.qmKeyst
      return parts.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun buildVkeyRequestPayload(
      songMid: String,
      filename: String?,
      session: QqSessionState,
      module: String = "music.vkey.GetEVkey",
      method: String = "CgiGetEVkey",
      guid: String = "7347291408",
    ) = buildJsonObject {
      val isWebVkey = module == "vkey.GetVkeyServer" || module == "music.vkey.GetVkey"
      val loginType =
        if (session.qmKeyst.startsWith("W_X_") || session.cookie.contains("wxuin=")) "1" else "2"
      put(
        "comm",
        buildJsonObject {
          if (isWebVkey) {
            put("ct", 24)
            put("cv", 0)
          } else {
            put("ct", "19")
            put("cv", "1859")
          }
          put("format", "json")
          put("uin", session.uin.ifBlank { "0" })
          if (session.qmKeyst.isNotBlank()) {
            put("authst", session.qmKeyst)
            put("tmeLoginType", loginType)
          }
        },
      )
      put(
        "req_0",
        buildJsonObject {
          put("module", module)
          put("method", method)
          put(
            "param",
            buildJsonObject {
              put("guid", guid)
              put("songmid", JsonArray(listOf(JsonPrimitive(songMid))))
              put("songtype", JsonArray(listOf(JsonPrimitive(0))))
              if (filename != null) {
                put("filename", JsonArray(listOf(JsonPrimitive(filename))))
              }
              put("uin", session.uin.ifBlank { "0" })
              put("loginflag", 1)
              put("platform", "20")
            },
          )
        },
      )
    }

    fun buildCandidateStreamUrls(purl: String, sips: List<String>): List<String> {
      if (purl.startsWith("http://") || purl.startsWith("https://")) {
        val httpsFirst =
          if (purl.startsWith("http://")) listOf(purl.replaceFirst("http://", "https://"), purl)
          else listOf(purl)
        return httpsFirst.distinct()
      }
      val cleanPurl = purl.trimStart('/')
      val normalizedSips =
        buildList {
          sips.forEach { raw ->
            val withSlash = if (raw.endsWith('/')) raw else "$raw/"
            if (withSlash.startsWith("http://")) {
              add(withSlash.replaceFirst("http://", "https://"))
            }
            add(withSlash)
          }
          addAll(FALLBACK_HTTPS_SIPS)
        }.distinct()
      return normalizedSips.map { "$it$cleanPurl" }
    }
  }
}

internal fun parseQuickSearch(raw:String,type:QqSearchType):List<QqSearchHit> {
  val root=Json.parseToJsonElement(raw).jsonObject
  check(root["code"]?.jsonPrimitive?.intOrNull==0){"QQ search service unavailable"}
  val data=root.getValue("data").jsonObject
  val items=data[type.section]?.jsonObject?.get("itemlist") as? JsonArray ?: return emptyList()
  return items.mapNotNull { elem ->
    val obj=elem.jsonObject
    fun field(k:String)=obj[k]?.jsonPrimitive?.contentOrNull.orEmpty()
    val mid=field("mid");val title=field("name");val artist=field("singer")
    if(!mid.matches(Regex("[A-Za-z0-9]+")) || title.isBlank())return@mapNotNull null
    val song=if(type==QqSearchType.SONG) QqTrackItem(mid,mid,field("id").toLongOrNull() ?: 0,title,artist,"","",0,field("pic")) else null
    QqSearchHit(mid,title,artist,song)
  }.distinctBy { it.mid }
}
