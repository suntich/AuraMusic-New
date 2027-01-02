package com.aura.music.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal object MotionCatalog {
  // iTunes catalog rows can return a legacy itunes.apple.com link or only an ID.
  fun page(link:String?, id:String?, store:String):String? {
    val url=link?.toHttpUrlOrNull()
    if(url!=null && url.scheme=="https" && url.host in setOf("itunes.apple.com","music.apple.com") && url.pathSegments.contains("album")) {
      return url.newBuilder().host("music.apple.com").query(null).fragment(null).build().toString()
    }
    return id?.takeIf { it.matches(Regex("[0-9]{1,20}")) }?.let { "https://music.apple.com/$store/album/$it" }
  }
  private val motion = Regex("""(?is)(?:motionSquareVideo1x1|motionDetailSquare|motionDetailTall|editorialVideo|<amp-ambient-video|<video)[\s\S]{0,2000}?(https://[^\s"'<>\\]+?\.(?:m3u8|mp4)(?:\?[^\s"'<>\\]*)?)""")
  private val cdn = Regex("""(?i)(https://(?:[a-z0-9-]+\.)+(?:apple\.com|mzstatic\.com)/[^\s"'<>\\]+?\.(?:m3u8)(?:\?[^\s"'<>\\]*)?)""")
  fun stream(html:String):String? {
    val text=html.replace("\\/","/").replace("\\u002f","/",true).replace("\\u0026","&",true).replace("&amp;","&").replace("&quot;","\"").replace("\\\"","\"")
    return (motion.findAll(text)+cdn.findAll(text)).mapNotNull { it.groupValues[1].toHttpUrlOrNull() }
      .firstOrNull { it.host.endsWith(".apple.com") || it.host.endsWith(".mzstatic.com") }?.toString()
  }
}
