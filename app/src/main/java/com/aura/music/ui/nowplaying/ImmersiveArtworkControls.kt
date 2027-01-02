package com.aura.music.ui.nowplaying

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import com.aura.music.data.AlbumEntity
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.i18n.LocalAuraStrings

@Composable
internal fun ImmersiveBars(hidden: Boolean) {
  val view = LocalView.current
  DisposableEffect(view, hidden) {
    val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
    val controller = activity?.let { WindowCompat.getInsetsController(it.window, view) }
    val insets = ViewCompat.getRootWindowInsets(view)
    val visible = listOf(WindowInsetsCompat.Type.statusBars(), WindowInsetsCompat.Type.navigationBars()).filter { insets?.isVisible(it) == true }
    if (hidden) controller?.hide(WindowInsetsCompat.Type.systemBars())
    onDispose { if (hidden) visible.forEach { controller?.show(it) } }
  }
}

@Composable
internal fun ArtworkChooser(album: AlbumEntity, search: suspend (AlbumEntity) -> List<Pair<String,String>>, resolve:suspend (String)->String?, reduced: Boolean,
  apply: (String?) -> Unit, dismiss: () -> Unit) {
  val s = LocalAuraStrings.current
  var choices by remember(album.albumKey) { mutableStateOf<List<Pair<String,String>>?>(null) }
  var selected by remember(album.albumKey) { mutableStateOf<String?>(null) }
  var name by androidx.compose.runtime.saveable.rememberSaveable(album.albumKey) { mutableStateOf(album.albumName) }
  var artist by androidx.compose.runtime.saveable.rememberSaveable(album.albumKey) { mutableStateOf(album.albumArtist) }
  var request by remember(album.albumKey) { mutableStateOf(Triple(name.trim(),artist.trim(),0)) }
  var failed by remember(album.albumKey) { mutableStateOf(false) }
  var inspecting by remember(request) { mutableStateOf<Pair<String,Int>?>(null) }
  var resolving by remember(request) { mutableStateOf(false) }; var unavailable by remember(request) { mutableStateOf(false) }
  var previewError by remember(inspecting) { mutableStateOf<String?>(null) }
  var pageError by remember(request) { mutableStateOf(false) }
  LaunchedEffect(inspecting,request) {
    val page=inspecting?.first ?: return@LaunchedEffect
    try {selected=resolve(page);unavailable=selected==null}
    catch(e:kotlinx.coroutines.CancellationException){throw e}
    catch(e:Exception){pageError=true} finally {resolving=false}
  }
  val dirty=name.trim()!=request.first || artist.trim()!=request.second
  LaunchedEffect(album.albumKey,request) {
    choices=null; selected=null; failed=false
    try { choices=search(album.copy(albumName=request.first,albumArtist=request.second)) }
    catch(e:kotlinx.coroutines.CancellationException){throw e}
    catch(e:Exception){failed=true;choices=emptyList()}
  }
  AlertDialog(onDismissRequest = dismiss, title = { Text(s.refreshAnimatedCoverMenu) }, text = {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      OutlinedTextField(name,{name=it.take(120);selected=null},singleLine=true,label={Text(s.catAlbums)},modifier=Modifier.fillMaxWidth())
      OutlinedTextField(artist,{artist=it.take(120);selected=null},singleLine=true,label={Text(s.artistFieldLabel)},modifier=Modifier.fillMaxWidth())
      Button(onClick={request=Triple(name.trim(),artist.trim(),request.third+1)},enabled=(name.isNotBlank() || artist.isNotBlank()) && (dirty || choices!=null)) {Text(s.searchTitle)}
      TextButton(onClick = { apply(null) }) { Text(s.autoArt) }
      TextButton(onClick = { apply("static") }) { Text(s.staticArt) }
      if (!dirty) {
      if (failed) Text(androidx.compose.ui.res.stringResource(com.example.R.string.art_lookup_failed)) else if (choices == null) CircularProgressIndicator() else if (choices.isNullOrEmpty()) Text(s.noArt)
      choices.orEmpty().forEach { (name,page) -> TextButton(onClick = { selected=null;pageError=false;unavailable=false;resolving=true;inspecting=page to ((inspecting?.second ?: 0)+1) }) { Text((if(page==inspecting?.first) "› " else "")+name) } }
      if(resolving) CircularProgressIndicator() else if(pageError) Text(androidx.compose.ui.res.stringResource(com.example.R.string.art_lookup_failed)) else if(unavailable) Text(s.noArt)
      selected?.let { url -> AnimatedAlbumArtwork(album.staticCoverPath, null, url.takeUnless { reduced }, !reduced,
        Modifier.fillMaxWidth().height(180.dp),onPreviewError={previewError=it})
        previewError?.let { Text("动态封面播放失败：$it") };if(reduced)Text("减少动态效果已开启，预览暂停") }
      }
    }
  }, confirmButton = { TextButton(enabled = !dirty && selected != null && previewError==null, onClick = { selected?.let(apply) }) { Text(s.save) } },
    dismissButton = { TextButton(onClick = dismiss) { Text(s.cancel) } })
}
