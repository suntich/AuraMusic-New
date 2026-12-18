package com.aura.music.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/** Personalized metadata only. Both tokens must come from the app's authorized MusicKit flow. */
internal class AppleLibraryClient {
  data class Playlist(val id: String, val name: String)
  private val origin = "https://api.music.apple.com/".toHttpUrl()
  private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build()

  suspend fun playlists(developerToken: String, musicUserToken: String): List<Playlist> = withContext(Dispatchers.IO) {
    require(developerToken.isNotBlank() && musicUserToken.isNotBlank()) { "MusicKit authorization required" }
    val path = "/v1/me/library/playlists"
    var next: String? = path
    val seen = mutableSetOf<String>()
    val result = mutableListOf<Playlist>()
    while (next != null) {
      currentCoroutineContext().ensureActive()
      val url = origin.resolve(next) ?: throw IOException("Invalid playlist page")
      // Never forward account headers to a redirect or a foreign pagination URL.
      if (url.scheme != origin.scheme || url.host != origin.host || url.port != origin.port ||
          url.encodedPath != path || url.username.isNotEmpty() || url.password.isNotEmpty() || !seen.add(url.toString())) {
        throw IOException("Invalid playlist pagination")
      }
      val request = Request.Builder().url(url).header("Authorization", "Bearer $developerToken")
        .header("Music-User-Token", musicUserToken).build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("Apple Music library HTTP ${response.code}")
        val page = JSONObject(response.body?.string() ?: throw IOException("Empty library response"))
        val rows = page.getJSONArray("data")
        for (i in 0 until rows.length()) {
          val item = rows.getJSONObject(i)
          result.add(Playlist(item.getString("id"), item.getJSONObject("attributes").getString("name")))
        }
        next = if (page.isNull("next")) null else page.getString("next").takeIf { it.isNotBlank() }
      }
    }
    result
  }
}
