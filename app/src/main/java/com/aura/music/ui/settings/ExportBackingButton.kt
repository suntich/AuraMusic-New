package com.aura.music.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.aura.music.ui.browse.copy
import com.aura.automix.AccompanimentExporter
import kotlinx.coroutines.launch

@Composable internal fun ExportBackingButton(model:String) {
  val ctx=LocalContext.current; val scope=rememberCoroutineScope(); var input by remember {mutableStateOf<Uri?>(null)}
  var busy by remember {mutableStateOf(false)};var message by remember {mutableStateOf("")}
  val done=copy("伴奏已导出","Accompaniment exported","伴奏を保存しました")
  val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")){ dest ->
    val src=input;if(src!=null && dest!=null)scope.launch {busy=true;message="";try {AccompanimentExporter.export(ctx,src,dest,model);message=done} catch(e:Exception){message=e.localizedMessage.orEmpty()} finally {busy=false}}
  }
  val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->input=uri;if(uri!=null)save.launch("accompaniment.wav")}
  TextButton({open.launch(arrayOf("audio/*"))},enabled=!busy){Text(copy("导出伴奏（44.1 kHz 双声道 WAV）","Export accompaniment (44.1 kHz stereo WAV)","伴奏を保存（44.1 kHz ステレオ WAV）"))}
  if(busy)LinearProgressIndicator();if(message.isNotBlank())Text(message)
}
