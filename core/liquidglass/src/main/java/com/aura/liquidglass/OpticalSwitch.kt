package com.aura.liquidglass

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Switch
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.catalog.components.LiquidToggle

@Composable
fun OpticalSwitch(checked:Boolean,onCheckedChange:(Boolean)->Unit,modifier:Modifier=Modifier) {
  val backdrop=LocalLiquidBackdrop.current
  if(backdrop==null || LocalGlassStyle.current.reduced || android.os.Build.VERSION.SDK_INT<33) {
    Switch(checked,onCheckedChange,modifier); return
  }
  val current by rememberUpdatedState(checked); val update by rememberUpdatedState(onCheckedChange)
  LiquidToggle({current},{update(it)},backdrop,modifier.heightIn(min=48.dp).semantics(mergeDescendants=true) {
    role=Role.Switch; toggleableState=ToggleableState(current); onClick { update(!current);true }
  })
}
