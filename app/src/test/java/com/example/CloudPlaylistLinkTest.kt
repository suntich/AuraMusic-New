package com.example

import com.aura.music.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudPlaylistLinkTest {
  @Test fun canonicalPlatformLinks() {
    assertEquals("823",CloudPlaylistLink.parse("https://i.y.qq.com/n2/m/share/details/taoge.html?id=823&share=1")?.qqId)
    assertEquals("823",CloudPlaylistLink.parse("https://y.qq.com/n/ryqq/playlist/823?tracking=1")?.qqId)
    assertEquals("https://music.163.com/playlist?id=123",CloudPlaylistLink.parse("https://music.163.com/#/playlist?id=123&x=1")?.url)
    assertEquals(CloudService.KUGOU,CloudPlaylistLink.parse("https://www.kugou.com/yy/special/single/123.html")?.service)
    assertEquals(CloudService.APPLE,CloudPlaylistLink.parse("https://music.apple.com/tw/playlist/name/pl.abc-123")?.service)
  }
  @Test fun rejectUnknownAuthoritiesAndNonPlaylists() {
    for(link in listOf("https://music.apple.com.example/tw/playlist/pl.abc", "https://y.qq.com@evil.test/n/ryqq/playlist/1", "http://y.qq.com/n/ryqq/playlist/1", "https://music.163.com:444/playlist?id=42", "https://music.163.com/song?id=42", "https://music.163.com/playlist?id=42&id=43")) assertNull(link,CloudPlaylistLink.parse(link))
  }
}
