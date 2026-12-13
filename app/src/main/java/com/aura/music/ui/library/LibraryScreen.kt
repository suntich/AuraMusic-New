package com.aura.music.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.PlaylistEntity
import com.aura.music.data.TrackEntity
import com.example.R
import java.io.File
import kotlin.math.roundToInt

enum class LibraryCategory(val label: String, val icon: ImageVector) {
  ALL("All Songs", Icons.Rounded.MusicNote),
  PLAYLISTS("Playlists", Icons.AutoMirrored.Rounded.QueueMusic),
  ARTISTS("Artists", Icons.Rounded.Person),
  ALBUMS("Albums", Icons.Rounded.Album),
  GENRES("Genres", Icons.Rounded.Category),
  FOLDERS("Folders", Icons.Rounded.Folder),
}

@Composable
fun LibraryScreen(
  tracks: List<TrackEntity>,
  playlists: List<PlaylistEntity>,
  features: Map<String, TrackAudioFeatures>,
  activeTrackId: String?,
  isDarkTheme: Boolean,
  isScanning: Boolean,
  scanDetail: String,
  listState: LazyListState,
  onPlayQueue: (List<TrackEntity>, Int) -> Unit,
  onAddFolder: (Uri) -> Unit,
  onSeedDemos: () -> Unit,
  onCreatePlaylist: (String, List<String>) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf(LibraryCategory.ALL) }
  var selectedFilterValue by remember { mutableStateOf<String?>(null) }

  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)
  val accent = MaterialTheme.colorScheme.primary

  val folderPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) onAddFolder(uri)
    }

  val filteredTracks =
    remember(tracks, searchQuery, selectedCategory, selectedFilterValue) {
      tracks.filter { track ->
        val matchesQuery =
          searchQuery.isBlank() ||
            track.title.contains(searchQuery, true) ||
            track.artist.contains(searchQuery, true) ||
            track.album.contains(searchQuery, true)
        val matchesCategory =
          when {
            selectedFilterValue == null -> true
            selectedCategory == LibraryCategory.ARTISTS ->
              track.splitArtistsPipe.contains("|${selectedFilterValue}|", ignoreCase = true) ||
                track.artist.contains(selectedFilterValue!!, true)
            selectedCategory == LibraryCategory.ALBUMS -> track.album == selectedFilterValue
            selectedCategory == LibraryCategory.GENRES -> track.genre == selectedFilterValue
            selectedCategory == LibraryCategory.FOLDERS ->
              (track.folderTreeUri ?: "Demo Storage") == selectedFilterValue
            else -> true
          }
        matchesQuery && matchesCategory
      }
    }

  val distinctBuckets: List<Pair<String, Int>> =
    remember(tracks, selectedCategory) {
      when (selectedCategory) {
        LibraryCategory.ARTISTS -> {
          val map = linkedMapOf<String, Int>()
          tracks.forEach { t ->
            val tokens = t.splitArtistsPipe.split('|').filter { it.isNotBlank() }
            val list = if (tokens.isEmpty()) listOf(t.artist) else tokens
            list.forEach { artist -> map[artist] = (map[artist] ?: 0) + 1 }
          }
          map.entries.sortedBy { it.key }.map { it.key to it.value }
        }
        LibraryCategory.ALBUMS ->
          tracks.groupBy { it.album }.entries.sortedBy { it.key }.map { it.key to it.value.size }
        LibraryCategory.GENRES ->
          tracks.groupBy { it.genre }.entries.sortedBy { it.key }.map { it.key to it.value.size }
        LibraryCategory.FOLDERS ->
          tracks.groupBy { it.folderTreeUri ?: "Demo Storage" }.entries.map {
            (Uri.parse(it.key).lastPathSegment ?: it.key) to it.value.size
          }
        LibraryCategory.PLAYLISTS ->
          playlists.map { it.name to 0 }
        LibraryCategory.ALL -> emptyList()
      }
    }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("library_lazy_column"),
    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 190.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Header Title + Folder Add Action
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Library",
          style = MaterialTheme.typography.displaySmall,
          color = fg,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = { folderPicker.launch(null) },
            modifier = Modifier.size(48.dp).testTag("library_add_folder_btn"),
          ) {
            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Add Music Folder", tint = accent)
          }
        }
      }
    }

    // Liquid Glass Search Capsule
    item {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(50.dp)
            .liquidGlass(
              style = LiquidGlassStyle(cornerRadius = 25.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = subFg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (searchQuery.isEmpty()) {
            Text("Search songs, artists, albums...", color = subFg, fontSize = 14.sp)
          }
          BasicTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            textStyle = TextStyle(color = fg, fontSize = 14.sp),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.fillMaxWidth().testTag("library_search_input"),
          )
        }
      }
    }

    if (isScanning) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          Text(text = scanDetail, color = subFg, fontSize = 12.sp)
        }
      }
    }

    // Six Apple Music Library Category Entry Tiles (2x3 Grid)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val rows = LibraryCategory.entries.chunked(2)
        rows.forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            pair.forEach { cat ->
              val selected = selectedCategory == cat
              val tileTint = if (selected) accent.copy(alpha = 0.24f) else cardTint
              Row(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(52.dp)
                    .liquidGlass(
                      style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = tileTint, isDarkBehind = isDarkTheme)
                    )
                    .gelPress {
                      selectedCategory = cat
                      selectedFilterValue = null
                    }
                    .padding(horizontal = 14.dp)
                    .testTag("category_${cat.name}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = cat.icon,
                  contentDescription = cat.label,
                  tint = if (selected) accent else fg.copy(alpha = 0.85f),
                  modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                  text = cat.label,
                  color = fg,
                  fontSize = 14.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }

    // Category Bucket Drill-down List (Artists / Albums / Genres / Folders / Playlists)
    if (selectedCategory != LibraryCategory.ALL && selectedFilterValue == null) {
      if (selectedCategory == LibraryCategory.PLAYLISTS && tracks.isNotEmpty()) {
        item {
          LiquidGlassPillButton(
            text = "Create Quick Mix Playlist",
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onCreatePlaylist("Aura Mix #${playlists.size + 1}", tracks.take(8).map { it.id }) },
          )
        }
      }
      itemsIndexed(distinctBuckets) { _, (label, count) ->
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
              )
              .gelPress { selectedFilterValue = label }
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(text = label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
          if (count > 0) {
            Text(text = "$count tracks", color = subFg, fontSize = 12.sp)
          }
        }
      }
    }

    if (selectedFilterValue != null) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "${selectedCategory.label}: $selectedFilterValue",
            color = accent,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          )
          LiquidGlassPillButton(
            text = "Clear Filter",
            isDarkTheme = isDarkTheme,
            onClick = { selectedFilterValue = null },
          )
        }
      }
    }

    // Empty State
    if (tracks.isEmpty()) {
      item {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 26.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
              )
              .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(44.dp),
          )
          Text("Your Library Is Empty", color = fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
          Text(
            "Select a local music folder to index FLAC, ALAC, WAV, MP3 & CUE files, or try lossless demo tracks.",
            color = subFg,
            fontSize = 13.sp,
          )
          LiquidGlassPillButton(
            text = "Select Local Folder",
            icon = Icons.Rounded.CreateNewFolder,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = { folderPicker.launch(null) },
          )
          LiquidGlassPillButton(
            text = "Load Demo Tracks",
            icon = Icons.Rounded.GraphicEq,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxWidth(),
            onClick = onSeedDemos,
          )
        }
      }
    } else if (selectedCategory == LibraryCategory.ALL && selectedFilterValue == null && searchQuery.isBlank()) {
      // Recently Added 2-Column Large Artwork Grid (Apple Music signature)
      item {
        Text(
          text = "Recently Added",
          style = MaterialTheme.typography.titleLarge,
          color = fg,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      val recentGridPairs = tracks.take(4).chunked(2)
      itemsIndexed(recentGridPairs) { _, pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEach { track ->
            val idx = tracks.indexOf(track)
            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .gelPress { onPlayQueue(tracks, idx) }
                  .testTag("recent_card_${track.id}"),
            ) {
              TrackArtworkBox(
                coverPath = track.coverPath,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)),
              )
              Spacer(Modifier.height(6.dp))
              Text(
                text = track.title,
                color = fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = track.artist,
                color = subFg,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
      }

      item {
        Text(
          text = "All Tracks (${filteredTracks.size})",
          style = MaterialTheme.typography.titleLarge,
          color = fg,
          modifier = Modifier.padding(top = 8.dp),
        )
      }
    }

    // Track Rows
    if (selectedCategory == LibraryCategory.ALL || selectedFilterValue != null || searchQuery.isNotBlank()) {
      itemsIndexed(filteredTracks, key = { _, t -> t.id }) { idx, track ->
        val isActive = track.id == activeTrackId
        val feat = features[track.id]
        val rowTint = if (isActive) accent.copy(alpha = 0.22f) else cardTint
        val rowFg = AdaptiveLuminance.adaptiveForeground(rowTint)

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = rowTint, isDarkBehind = isDarkTheme)
              )
              .gelPress { onPlayQueue(filteredTracks, idx) }
              .padding(10.dp)
              .testTag("track_row_${track.id}"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkBox(
            coverPath = track.coverPath,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = track.title,
              color = if (isActive) accent else rowFg,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${track.artist} · ${track.album}",
              color = rowFg.copy(alpha = 0.68f),
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val bpmText = feat?.bpm?.roundToInt()?.let { "$it BPM · ${feat.camelotKey}" }
              ?: track.bpm?.roundToInt()?.let { "$it BPM" }
            val specText =
              listOfNotNull(
                track.codecName,
                "${track.bitDepth}b/${track.sampleRateHz / 1000}k",
                bpmText,
              ).joinToString(" · ")
            Text(
              text = specText,
              style = MaterialTheme.typography.labelMedium,
              color = accent.copy(alpha = 0.88f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun TrackArtworkBox(coverPath: String?, modifier: Modifier = Modifier) {
  if (!coverPath.isNullOrBlank() && File(coverPath).exists()) {
    AsyncImage(
      model = File(coverPath),
      contentDescription = "Album Artwork",
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
  } else {
    Image(
      painter = painterResource(R.drawable.img_default_album_art_1797180667532),
      contentDescription = "Default Album Artwork",
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
  }
}
