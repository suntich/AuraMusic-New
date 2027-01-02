package com.example

import com.aura.music.data.MotionCatalog
import org.junit.Assert.*
import org.junit.Test

class MotionCatalogTest {
  @Test fun legacyAlbumLinksAndMissingUrls() {
    assertEquals("https://music.apple.com/tw/album/name/123",MotionCatalog.page("https://itunes.apple.com/tw/album/name/123?uo=4","123","tw"))
    assertEquals("https://music.apple.com/jp/album/234",MotionCatalog.page(null,"234","jp"))
    assertNull(MotionCatalog.page(null,"not-an-id","us"))
  }
  @Test fun inlineVideoWithEscapes() {
    assertEquals("https://a1.mzstatic.com/video/clip.mp4?a=1&b=2",MotionCatalog.stream("""{"editorialVideo":{"video":"https:\/\/a1.mzstatic.com\/video\/clip.mp4?a=1\u0026b=2"}}"""))
    assertEquals("https://aod.itunes.apple.com/path/master.m3u8", MotionCatalog.stream("<source src=\"https://aod.itunes.apple.com/path/master.m3u8\">"))
    assertNull(MotionCatalog.stream("<video src=\"https://example.com/unrelated.mp4\">"))
  }
}
