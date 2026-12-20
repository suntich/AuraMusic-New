package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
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
  @Test fun uncoloredPageHeadingsFollowAppThemeNotPlatformDefault(){
    val dark=mutableStateOf(true)
    ui.setContent {
      val mode=if(dark.value)com.aura.music.data.AppearanceMode.OBSIDIAN_DARK else com.aura.music.data.AppearanceMode.FROSTED_LIGHT
      com.aura.music.ui.theme.AuraTheme(mode){
        Box(Modifier.background(androidx.compose.material3.MaterialTheme.colorScheme.background)){
          androidx.compose.material3.Text("主页 资料库",Modifier.testTag("heading"),style=androidx.compose.material3.MaterialTheme.typography.displaySmall)
        }
      }
    }
    fun assertInk(light:Boolean){
      val bitmap=ui.onNodeWithTag("heading").captureToImage();val pixels=bitmap.toPixelMap();var count=0
      for(y in 0 until bitmap.height)for(x in 0 until bitmap.width){val c=pixels[x,y];if(if(light)c.red>.9f && c.green>.9f && c.blue>.9f else c.red<.1f && c.green<.1f && c.blue<.1f)count++}
      assertTrue("No contrasting heading pixels",count>20)
    }
    assertInk(true);ui.runOnIdle{dark.value=false};assertInk(false)
  }
  @Test fun selectedCategoryRetainsSharpForegroundPixels(){
    val selected=mutableIntStateOf(0)
    ui.setContent {
      androidx.compose.material3.MaterialTheme(colorScheme=androidx.compose.material3.lightColorScheme(onSurface=Color.Magenta)) {
        GlassSegmentedControl(listOf("单曲","专辑","艺人"),selected.intValue,{selected.intValue=it},tags=listOf("tracks","albums","artists"))
      }
    }
    for ((i,tag) in listOf("tracks","albums","artists").withIndex()) {
      ui.runOnIdle { selected.intValue=i };ui.waitForIdle()
      val bitmap = ui.onNodeWithTag(tag).captureToImage()
      val pixels = bitmap.toPixelMap()
      var ink = 0
      for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
        val pixel = pixels[x,y]
        if (pixel.red > 0.9f && pixel.blue > 0.9f && pixel.green < 0.1f) ink++
      }
      assertTrue("No sharp glyph interiors on $tag",ink>4)
    }
  }
  @Test fun readbackChoosesContrastingInkForNewScene(){
    val light=mutableStateOf(false);val ink=mutableStateOf<Color?>(null)
    ui.setContent {
      val source=rememberLayerBackdrop()
      Box(Modifier.size(100.dp)) {
        Box(Modifier.matchParentSize().layerBackdrop(source).background(if(light.value)Color.White else Color.Black))
        Box(Modifier.matchParentSize().liquidGlass(style=LiquidGlassStyle(tintColor=Color.Black),backdrop=source,onSampledInk={ink.value=it}))
      }
    }
    ui.waitUntil(5000){ink.value==Color.White};ui.runOnIdle{light.value=true};ui.waitUntil(5000){ink.value==Color.Black}
  }
  @Test fun playerSeekPreviewsMovesButCommitsOnceAtRelease(){
    var commits=0;var previews=0;val ratio=mutableFloatStateOf(0f)
    ui.setContent { GlassSlider(ratio.floatValue,{ratio.floatValue=it;commits++},Color.White,Color.Gray,onPreview={active,_->if(active)previews++}) }
    ui.onNodeWithTag("gel_progress_slider").performTouchInput {swipe(Offset(width*.1f,height*.5f),Offset(width*.8f,height*.5f),500)}
    ui.runOnIdle { assertTrue(previews>0 && commits==1 && ratio.floatValue>.7f) }
  }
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
