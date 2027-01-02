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
}
