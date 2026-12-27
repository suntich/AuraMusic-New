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
import com.aura.music.ui.components.GlassDialog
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
internal fun ArtworkChooser(album: AlbumEntity, search: suspend (AlbumEntity) -> List<Pair<String,String>>, reduced: Boolean,
  apply: (String?) -> Unit, dismiss: () -> Unit) {
  val s = LocalAuraStrings.current
  var choices by remember(album.albumKey) { mutableStateOf<List<Pair<String,String>>?>(null) }
  var selected by remember(album.albumKey) { mutableStateOf<String?>(null) }
  LaunchedEffect(album.albumKey) { choices = search(album) }
  GlassDialog(
    onDismissRequest = dismiss,
    title = { Text(s.refreshAnimatedCoverMenu) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        TextButton(onClick = { apply(null) }) { Text(s.autoArt) }
        TextButton(onClick = { apply("static") }) { Text(s.staticArt) }
        if (choices == null) CircularProgressIndicator() else if (choices.isNullOrEmpty()) Text(s.noArt)
        choices.orEmpty().forEach { (name, url) ->
          TextButton(onClick = { selected = url }) { Text((if (url == selected) "✓ " else "") + name) }
        }
        selected?.let { url ->
          AnimatedAlbumArtwork(
            album.staticCoverPath,
            null,
            url.takeUnless { reduced },
            !reduced,
            Modifier.fillMaxWidth().height(180.dp),
          )
        }
      }
    },
    confirmButton = { TextButton(enabled = selected != null, onClick = { selected?.let(apply) }) { Text(s.save) } },
    dismissButton = { TextButton(onClick = dismiss) { Text(s.cancel) } },
  )
}
