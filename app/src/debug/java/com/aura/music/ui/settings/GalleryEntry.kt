package com.aura.music.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aura.liquidglass.*
import com.aura.music.data.AppearanceMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import com.aura.music.ui.components.*
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.theme.AuraTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Isolated previews: switching preview density or material never writes user preferences. */
@Composable internal fun GalleryEntry() {
  val s = LocalAuraStrings.current
  var galleryVisible by remember { mutableStateOf(false) }
  TextButton(onClick = { galleryVisible = true }) { Text(s.gallery) }
  if (galleryVisible) Dialog(onDismissRequest = { galleryVisible = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize()) {
      Column(Modifier.safeDrawingPadding().padding(16.dp)) {
        TextButton(onClick = { galleryVisible = false }) { Text(s.close) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
          for (dark in listOf(true, false)) for (scale in listOf(1f, 1.3f)) for (level in listOf(0f, 0.5f, 1f)) item {
            AuraTheme(if (dark) AppearanceMode.OBSIDIAN_DARK else AppearanceMode.FROSTED_LIGHT) {
              val layer = rememberLayerBackdrop()
              CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale),
                LocalLiquidBackdrop provides layer, LocalWindowBackdrop provides layer, LocalGlassStyle provides GlassStyle.resolve(level, false, false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                  Box {
                  Box(Modifier.matchParentSize().layerBackdrop(layer).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainer,MaterialTheme.colorScheme.primaryContainer))))
                  Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InsetGroupedList(dark, Modifier) {
                      Text(s.gallery, Modifier.padding(12.dp), style = MaterialTheme.typography.displaySmall)
                      Text("${s.glassLabel}: $level · ${(scale * 100).toInt()}%", Modifier.padding(12.dp))
                    }
                    var sheet by remember { mutableStateOf(false) }
                    var confirm by remember { mutableStateOf(false) }
                    var notice by remember { mutableStateOf(false) }
                    val style = LiquidGlassStyle(tintColor = MaterialTheme.colorScheme.surface, isDarkBehind = dark)
                    com.aura.music.diagnostics.FrameBadge(60,0)
                    var segment by remember { mutableIntStateOf(0) }
                    GlassSegmentedControl(listOf(s.statTracks,s.catAlbums,s.catArtists),segment,{segment=it})
                    var checked by remember {mutableStateOf(false)};var progress by remember {mutableFloatStateOf(.5f)}
                    OpticalSwitch(checked,{checked=it});GelProgressSlider(progress,{progress=it},MaterialTheme.colorScheme.primary,MaterialTheme.colorScheme.surfaceVariant)
                    SectionHeader(s.libraryTitle, { sheet = true })
                    GlassTabBar(listOf(DockNavItem("home", s.navHome, Icons.Rounded.Home, "gallery_home")), "home", {}, false, style, DeviceTilt(), 0f)
                    GlassMiniPlayer(MiniPlayerDockState(s.albumDetailTitle, s.artistFieldLabel, false, 0.5f, 0f), style, DeviceTilt(), 0f,
                      { sheet = true }, { notice = true }, { notice = true }) { TrackArtworkBox(null) }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                      AlbumCard(s.albumDetailTitle, s.artistFieldLabel, { sheet = true }, Modifier.weight(1f)) { TrackArtworkBox(null) }
                      ArtistCircle(s.artistFieldLabel, { sheet = true }, Modifier.weight(1f)) { TrackArtworkBox(null) }
                    }
                    SongRow(dark, { notice = true }, { notice = true }, { notice = true }, { notice = true }) { Text(s.titleFieldLabel) }
                    Row {
                      GlassCircleButton(Icons.Rounded.Home, s.navHome, dark) { notice = true }
                      GlassCapsuleButton(s.gallery, dark) { sheet = true }
                    }
                    PillButton(s.confirm, { confirm = true })
                    EmptyState(s.searchEmptyTracks, s.searchSubtitle)
                    SkeletonShimmer(Modifier.fillMaxWidth().height(16.dp))
                    if (notice) Snackbar(action = { TextButton({ notice = false }) { Text(s.close) } }) { Text(s.done) }
                    if (sheet) GlassSheet({ sheet = false }, dark) { Text(s.gallery, Modifier.fillMaxWidth().height(320.dp)) }
                    if (confirm) ConfirmationDialog(s.confirm, s.gallery, { confirm = false }, { confirm = false })
                  }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
