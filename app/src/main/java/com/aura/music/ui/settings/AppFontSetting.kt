package com.aura.music.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aura.music.ui.theme.*
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.components.GlassDialog
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable internal fun AppFontSetting(selected:String,select:(String)->Unit){
  var open by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf(false)}
  var failed by remember {mutableStateOf(false)}
  var busy by remember {mutableStateOf(false)}
  val ctx=LocalContext.current.applicationContext;val scope=rememberCoroutineScope();val strings=LocalAuraStrings.current
  val system=stringResource(R.string.app_font_system);val ping=stringResource(R.string.app_font_ping)
  val title=stringResource(R.string.app_font_title)
  val current=when(selected){DEFAULT_FONT->system;PINGFANG_FONT->ping;else->selected.substringAfterLast('/').substringBefore(':').takeUnless {selected.startsWith("family:")} ?: selected.removePrefix("family:")}
  TextButton({open=true;failed=false}){Text("$title · $current")}
  if(!open)return
  val faces by produceState<List<InstalledFace>?>(null){value=withContext(Dispatchers.IO){runCatching{AppFonts.catalog()}.getOrDefault(emptyList())}}
  val document=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
    if(uri!=null)scope.launch {busy=true
      val ok=withContext(Dispatchers.IO){runCatching{AppFonts.importPing(ctx,uri)}.getOrDefault(false)}
      busy=false;failed=!ok;if(ok){select(PINGFANG_FONT);open=false}
    }
  }
  GlassDialog(onDismissRequest={if(!busy)open=false},title={Text(title)},text={
    LazyColumn(Modifier.fillMaxWidth().heightIn(max=460.dp)) {
      fun option(id:String,label:String,action:()->Unit){item(key=id){FontOption(label,selected==id,!busy,action)}}
      option(DEFAULT_FONT,system){select(DEFAULT_FONT);open=false}
      option(PINGFANG_FONT,ping){scope.launch {
        busy=true;val available=withContext(Dispatchers.IO){runCatching{AppFonts.resolve(ctx,PINGFANG_FONT)!=null}.getOrDefault(false)};busy=false
        if(available){select(PINGFANG_FONT);open=false}else document.launch(arrayOf("*/*"))
      }}
      item {Text(stringResource(R.string.app_font_ping_hint),style=MaterialTheme.typography.bodySmall)}
      if(failed)item {Text(stringResource(R.string.app_font_failed),color=MaterialTheme.colorScheme.error)}
      item {Text(stringResource(R.string.app_font_installed),Modifier.padding(top=16.dp),style=MaterialTheme.typography.titleMedium)}
      if(faces==null)item{CircularProgressIndicator()} else items(faces.orEmpty(),key={it.id}){face->
        FontOption(face.label,face.id==selected,!busy){select(face.id);open=false}
      }
    }
  },confirmButton={TextButton({open=false},enabled=!busy){Text(strings.close)}})
}

@Composable private fun FontOption(label:String,selected:Boolean,enabled:Boolean,action:()->Unit){
  Row(Modifier.fillMaxWidth().clickable(enabled=enabled,onClick=action).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
    RadioButton(selected,onClick=null,enabled=enabled);Text(label,Modifier.padding(start=12.dp))
  }
}
