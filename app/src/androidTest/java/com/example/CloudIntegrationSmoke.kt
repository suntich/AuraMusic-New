package com.example

import androidx.test.platform.app.InstrumentationRegistry
import com.aura.music.ai.OfflineMt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Opt-in network smoke test; never uses a user account or private lyrics. */
class CloudIntegrationSmoke {
  @Test fun downloadAndTranslate() = runBlocking(Dispatchers.IO) {
    org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("cloudSmoke")=="true")
    val mt=OfflineMt(InstrumentationRegistry.getInstrumentation().targetContext)
    mt.download("enzh")
    assertTrue(mt.statuses().single { it.mlkitLangCode=="enzh" }.isDownloaded)
    val translated=mt.translate("en","zh",listOf("Good morning.")).single()
    assertTrue(translated,translated.any { it.code in 0x4e00..0x9fff })
  }
  @Test fun publicArtworkStream() = runBlocking(Dispatchers.IO) {
    org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("cloudSmoke")=="true")
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext
    val db=com.aura.music.data.AuraDatabase.getInstance(ctx)
    val art=com.aura.music.data.AnimatedArtworkResolver(ctx,db.albumDao(),db.trackDao())
    val stream=art.resolvePublicPage("https://music.apple.com/us/album/1989-taylors-version-deluxe/1713845538") ?: error("No public artwork stream")
    okhttp3.OkHttpClient().newCall(okhttp3.Request.Builder().url(stream).header("Referer","https://music.apple.com/").build()).execute().use { r -> assertTrue("Media HTTP ${r.code}",r.isSuccessful);assertTrue(r.body!!.source().request(8)) }
  }
}
