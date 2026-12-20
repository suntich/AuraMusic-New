package com.example

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import com.aura.liquidglass.*
import com.kyant.backdrop.Backdrop
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class GlassHostTest {
  @get:Rule val ui=createComposeRule()
  @Test fun sceneCannotSampleItselfAndOverlayKeepsSourceAcrossRecomposition(){
    var isolated=false;var source:Backdrop?=null; var revision = -1
    val version=mutableStateOf(0)
    ui.setContent { LiquidGlassHost(scene={
      val recorded=LocalLiquidBackdrop.current; SideEffect { isolated=recorded==null }
    }) { val backdrop=LocalLiquidBackdrop.current; val n=version.value; SideEffect {source=backdrop;revision=n} } }
    val initial=ui.runOnIdle { assertTrue(isolated);assertNotNull(source);source }
    ui.runOnIdle {version.value=1};ui.runOnIdle {assertEquals(1,revision);assertSame(initial,source)}
  }
}
