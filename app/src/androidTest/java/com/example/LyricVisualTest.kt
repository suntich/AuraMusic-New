package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.parser.TtmlParser
import com.aura.lyrics.ui.AppleMusicLyricsView
import com.aura.music.data.AppearanceMode
import com.aura.music.ui.theme.AuraTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

/** Sample the real native lyric canvas at fixed transport positions (not a whole-player screenshot). */
class LyricVisualTest {
  @get:Rule val ui=createComposeRule()
  @Test fun captureDuetAndHarmonyAtAccessibleFontScale() {
    val lyrics=TtmlParser.parse("""<tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body><div>
      <p begin="0s" end="3s"><span begin="0s" end="1s">Into </span><span begin="1s" end="3s">the night</span></p>
      <p begin="3s" end="7s" ttm:agent="v2"><span begin="3s" end="5s">月</span><span begin="5s" end="7s">光</span><span ttm:role="x-bg"><span begin="4s" end="6s">ah</span></span><span ttm:role="x-roman">yuè guāng</span><span ttm:role="x-translation">Moonlight</span></p>
      <p begin="12s" end="15s">And back again</p></div></body></tt>""")
    val dark=mutableStateOf(true)
    ui.setContent {
      AuraTheme(if(dark.value) AppearanceMode.OBSIDIAN_DARK else AppearanceMode.FROSTED_LIGHT) {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
          Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("capture")) {
            AppleMusicLyricsView(lyrics,4900L,0L,LyricCustomizationConfig(),dark.value,"Moonlight","Duo",onSeekToMs={},onShareSelectedLyrics={},isPlaying=false)
          }
        }
      }
    }
    val dir=InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
    for(mode in listOf(true,false)) {
      ui.runOnIdle { dark.value=mode }; ui.waitForIdle()
      val bmp=ui.onNodeWithTag("capture").captureToImage().asAndroidBitmap()
      File(dir,"lyrics-${if(mode) "dark" else "light"}-130.png").outputStream().use { check(bmp.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
  }
}
