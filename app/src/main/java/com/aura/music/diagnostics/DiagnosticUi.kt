package com.aura.music.diagnostics

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable private fun guardedAction(): (suspend () -> Unit) -> Unit {
  val scope=rememberCoroutineScope();val c=LocalContext.current;val failure=stringResource(R.string.diag_failed)
  return { action -> scope.launch { try { action() } catch(e:CancellationException){throw e} catch(_:Exception){ Toast.makeText(c,failure,Toast.LENGTH_LONG).show() } };Unit }
}

@Composable fun CrashNotice() {
  val c=LocalContext.current;val action=guardedAction();var open by remember { mutableStateOf(false) }
  LaunchedEffect(c){ try {open=Diagnostics.pending(c)} catch(e:CancellationException){throw e} catch(_:Exception){open=false} }
  val dismiss={ action { Diagnostics.acknowledge(c);open=false } }
  if(open) AlertDialog(onDismissRequest=dismiss,title={Text(stringResource(R.string.diag_crash))},text={Text(stringResource(R.string.diag_privacy))},
    confirmButton={TextButton({action { Diagnostics.share(c);Diagnostics.acknowledge(c);open=false }}){Text(stringResource(R.string.diag_export))}},dismissButton={TextButton(dismiss){Text(stringResource(android.R.string.cancel))}})
}

@Composable fun DiagnosticPanel() {
  val c=LocalContext.current;val action=guardedAction();val lines by Diagnostics.events.lines.collectAsStateWithLifecycle()
  var query by remember {mutableStateOf("")};var level by remember {mutableStateOf("")};var crash by remember {mutableStateOf("")};var clear by remember {mutableStateOf(false)}
  LaunchedEffect(c){try{crash=Diagnostics.last(c)}catch(e:CancellationException){throw e}catch(_:Exception){crash=""}}
  Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.diag_experiments),style=MaterialTheme.typography.titleMedium)
    DebugFlag.entries.forEach { f -> val enabled by remember(c,f){c.flag(f)}.collectAsStateWithLifecycle(initialValue=false)
      Row(verticalAlignment=Alignment.CenterVertically){Text(stringResource(if(f==DebugFlag.FRAME_OVERLAY) R.string.diag_frames else R.string.diag_record),Modifier.weight(1f));Switch(enabled,{v->action { c.setFlag(f,v) }})}
    }
    OutlinedTextField(query,{query=it.take(120)},label={Text(stringResource(R.string.diag_search))},singleLine=true)
    Row { listOf("","INFO","WARN","ERROR").forEach { key->TextButton({level=key}){Text((if(level==key) "✓ " else "")+key.ifEmpty { stringResource(R.string.diag_all) })} } }
    val report=remember(lines,crash,level,query){buildList {
      if(crash.isNotBlank() && level in listOf("","ERROR")) add(crash)
      addAll(lines.asReversed().filter {level.isEmpty() || it.contains(" $level ")})
    }.filter { it.contains(query,true) }.joinToString("\n")}
    Text(report.ifEmpty {stringResource(R.string.diag_empty)},Modifier.heightIn(max=260.dp).verticalScroll(rememberScrollState()),style=MaterialTheme.typography.bodySmall)
    Row {TextButton({action { Diagnostics.share(c) }}){Text(stringResource(R.string.diag_export))};TextButton({clear=true}){Text(stringResource(R.string.diag_clear))}}
    if(clear) AlertDialog(onDismissRequest={clear=false},title={Text(stringResource(R.string.diag_clear))},text={Text(stringResource(R.string.diag_confirm))},confirmButton={TextButton({clear=false;action { Diagnostics.clear(c);crash="" }}){Text(stringResource(android.R.string.ok))}},dismissButton={TextButton({clear=false}){Text(stringResource(android.R.string.cancel))}})
  }
}

@Composable internal fun FrameBadge(fps:Int, jank:Long, modifier:Modifier=Modifier) {
  Surface(modifier,shape=MaterialTheme.shapes.small){Text(stringResource(R.string.diag_fps,fps,jank))}
}

@androidx.compose.ui.tooling.preview.Preview(fontScale=1.3f,showBackground=true)
@Composable private fun FrameBadgePreview(){MaterialTheme { FrameBadge(60,0) }}
