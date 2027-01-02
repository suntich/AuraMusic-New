package com.aura.music.data

import java.net.URI

enum class CloudService(val label:String, val official:String) {
  QQ("QQ 音乐", "https://y.qq.com/"), NETEASE("网易云音乐", "https://music.163.com/"),
  KUGOU("酷狗概念版", "https://www.kugou.com/"), APPLE("Apple Music", "https://music.apple.com/")
}

data class CloudPlaylistLink(val service:CloudService, val url:String, val qqId:String?=null) {
  companion object {
    fun parse(input:String):CloudPlaylistLink? {
      if(input.length>2048) return null
      val uri=runCatching { URI(input.trim()) }.getOrNull() ?: return null
      if(uri.scheme!="https" || uri.rawUserInfo!=null || uri.port!=-1) return null
      val path=uri.rawPath.orEmpty(); val host=uri.host?.lowercase() ?: return null
      fun id(query:String?)=query.orEmpty().split('&').singleOrNull { it.startsWith("id=") }?.removePrefix("id=")?.takeIf { it.matches(Regex("[1-9][0-9]{0,17}")) }
      return when(host) {
        "y.qq.com", "i.y.qq.com" -> {
          val qqId = Regex("""/(?:n/ryqq/playlist|n/yqq/playlist|n/ryqq_v2/playlist)/(\d{1,18})(?:\.html)?/?""").matchEntire(path)?.groupValues?.get(1)
            ?: if(path in setOf("/n2/m/share/details/taoge.html","/n/m/detail/taoge/index.html")) id(uri.rawQuery) else null
          qqId?.let { CloudPlaylistLink(CloudService.QQ,"https://y.qq.com/n/ryqq/playlist/$it",it) }
        }
        "music.163.com" -> (if(path in listOf("/playlist","/m/playlist")) id(uri.rawQuery) else if(path=="/" && uri.rawFragment?.startsWith("/playlist?")==true) id(uri.rawFragment.substringAfter('?')) else null)?.let { CloudPlaylistLink(CloudService.NETEASE,"https://music.163.com/playlist?id=$it") }
        "music.apple.com" -> if(path.matches(Regex("/[a-zA-Z]{2}/playlist/(?:[^/]+/)?pl\\.[a-zA-Z0-9-]+/?"))) CloudPlaylistLink(CloudService.APPLE,"https://music.apple.com$path") else null
        "www.kugou.com" -> if(path.matches(Regex("/(?:songlist/[0-9a-zA-Z]+|yy/special/single/\\d+)\\.html"))) CloudPlaylistLink(CloudService.KUGOU,"https://www.kugou.com$path") else null
        else -> null
      }
    }
  }
}
