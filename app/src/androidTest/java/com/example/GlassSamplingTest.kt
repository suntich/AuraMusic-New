package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.aura.liquidglass.*
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GlassSamplingTest {
  @get:Rule val ui=createComposeRule()
  @Test fun transparentRecordingChangesTheOpticalSurface(){
    val cold=mutableStateOf(false)
    ui.setContent {
      val source=rememberLayerBackdrop()
      Box(Modifier.size(160.dp).background(Color.Black)) {
        Box(Modifier.matchParentSize().alpha(0f).layerBackdrop(source).background(if(cold.value) Color.Blue else Color.Red))
        Box(Modifier.matchParentSize().testTag("sample").liquidGlass(style=LiquidGlassStyle(tintColor=Color.White),backdrop=source))
      }
    }
    fun sample():Color { val img=ui.onNodeWithTag("sample").captureToImage();return img.toPixelMap()[img.width/2,img.height/2] }
    val red=sample();ui.runOnIdle {cold.value=true};ui.waitForIdle();val blue=sample()
    assertTrue("Hidden source should color the sampled surface: $red / $blue",red.red>red.blue+.15f && blue.blue>blue.red+.15f)
  }
}
