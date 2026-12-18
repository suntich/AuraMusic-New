package com.aura.music.ui.search

import com.aura.music.ui.theme.auraPalette
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.QrCode2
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.gelPress
import com.aura.music.data.AlbumEntity
import com.aura.music.data.TrackEntity
import com.aura.music.qq.QqSessionState
import com.aura.music.qq.QqTrackItem
import com.aura.music.ui.components.InsetGroupedList
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings
import kotlin.math.roundToInt

enum class SearchFilterChip {
  ALL,
  LOSSLESS,
  ANIMATED_COVER,
  ANALYZED_BPM,
}

@Composable
fun SearchScreen(
  tracks: List<TrackEntity>,
  albums: List<AlbumEntity>,
  features: Map<String, TrackAudioFeatures>,
  activeTrackId: String?,
  isDarkTheme: Boolean,
  listState: LazyListState,
  qqSession: QqSessionState = QqSessionState(),
  qqSearchResults: List<QqTrackItem> = emptyList(),
  isSearchingQq: Boolean = false,
  onSearchQqOnline: (String) -> Unit = {},
  onPlayQqTracks: (List<QqTrackItem>, Int) -> Unit = { _, _ -> },
  onOpenQqMusic: () -> Unit = {},
  onPlayQueue: (List<TrackEntity>, Int) -> Unit,
  onOpenAlbum: (String) -> Unit,
) {
  val s = LocalAuraStrings.current
  var query by remember { mutableStateOf("") }
  var selectedFilter by remember { mutableStateOf(SearchFilterChip.ALL) }

  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val accent = MaterialTheme.colorScheme.primary
  val surfaceBg = auraPalette(isDarkTheme).surface
  val hairlineColor = if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)

  val distinctTracks = remember(tracks) { tracks.distinctBy { it.id } }
  val animatedAlbumKeys =
    remember(albums) { albums.filter { !it.animatedCoverPath.isNullOrBlank() }.map { it.albumKey }.toSet() }

  val matchedAlbums =
    remember(albums, query, selectedFilter) {
      albums.filter { alb ->
        val matchesText =
          query.isBlank() ||
            alb.albumName.contains(query, true) ||
            alb.albumArtist.contains(query, true)
        val matchesChip =
          selectedFilter != SearchFilterChip.ANIMATED_COVER || !alb.animatedCoverPath.isNullOrBlank()
        matchesText && matchesChip
      }
    }

  val matchedTracks =
    remember(distinctTracks, query, selectedFilter, animatedAlbumKeys, features) {
      distinctTracks.filter { t ->
        val matchesText =
          query.isBlank() ||
            t.title.contains(query, true) ||
            t.artist.contains(query, true) ||
            t.album.contains(query, true) ||
            t.genre.contains(query, true)
        val matchesChip =
          when (selectedFilter) {
            SearchFilterChip.ALL -> true
            SearchFilterChip.LOSSLESS ->
              t.codecName.contains("FLAC", true) ||
                t.codecName.contains("ALAC", true) ||
                t.codecName.contains("WAV", true) ||
                t.codecName.contains("DSD", true)
            SearchFilterChip.ANIMATED_COVER -> t.albumKey in animatedAlbumKeys
            SearchFilterChip.ANALYZED_BPM -> features.containsKey(t.id) || t.bpm != null
          }
        matchesText && matchesChip
      }
    }

  com.aura.music.ui.components.LargeTitleScaffold(
    title = s.searchTitle,
    state = listState,
    modifier = Modifier.fillMaxSize().testTag("search_lazy_column"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 195.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(text = s.searchTitle, style = MaterialTheme.typography.displaySmall, color = fg)
      Text(
        text = s.searchSubtitle,
        color = subFg,
        fontSize = 12.sp,
      )
    }

    // 简洁 SwiftUI 风格搜索栏
    item {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceBg)
            .border(0.6.dp, hairlineColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Search, contentDescription = s.navSearch, tint = accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (query.isEmpty()) {
            Text(s.searchHint, color = subFg, fontSize = 14.sp)
          }
          BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = fg, fontSize = 14.sp),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.fillMaxWidth().testTag("search_screen_input"),
          )
        }
        if (query.isNotEmpty()) {
          IconButton(onClick = { query = "" }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Clear, contentDescription = s.clearLabel, tint = subFg)
          }
        }
      }
    }

    // QQ Music Online Search Bar & Connection Status
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = s.qqSearchOnlineBtn,
            icon = Icons.Rounded.CloudQueue,
            isDarkTheme = isDarkTheme,
            highlighted = query.isNotBlank(),
            modifier = Modifier.weight(1f).testTag("search_qq_online_btn"),
            onClick = { if (query.isNotBlank()) onSearchQqOnline(query) },
          )
          LiquidGlassPillButton(
            text =
              if (qqSession.isLoggedIn) qqSession.preferredQuality.localizedLabel(s)
              else s.qqManageBtn,
            icon = Icons.Rounded.QrCode2,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f).testTag("search_open_qq_sheet_btn"),
            onClick = onOpenQqMusic,
          )
        }
        if (isSearchingQq) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
      }
    }

    // 快捷筛选胶囊
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(SearchFilterChip.entries) { chip ->
          val selected = selectedFilter == chip
          val chipBg = if (selected) accent.copy(alpha = if (isDarkTheme) 0.22f else 0.14f) else surfaceBg
          val chipBorder = if (selected) accent.copy(alpha = 0.45f) else hairlineColor
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(chipBg)
                .border(0.75.dp, chipBorder, RoundedCornerShape(14.dp))
                .gelPress { selectedFilter = chip }
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .testTag("search_chip_${chip.name}"),
          ) {
            val chipLabel =
              when (chip) {
                SearchFilterChip.ALL -> s.chipAll
                SearchFilterChip.LOSSLESS -> s.chipLossless
                SearchFilterChip.ANIMATED_COVER -> s.chipAnimated
                SearchFilterChip.ANALYZED_BPM -> s.chipBpm
              }
            Text(
              text = chipLabel,
              color = if (selected) accent else fg,
              fontSize = 12.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
          }
        }
      }
    }

    // QQ Music Online Results
    if (qqSearchResults.isNotEmpty()) {
      item {
        Text(
          "${s.qqSearchOnlineTab} (${qqSearchResults.size})",
          style = MaterialTheme.typography.titleMedium,
          color = accent,
        )
      }
      itemsIndexed(qqSearchResults, key = { _, item -> "qq_${item.songMid}" }) { idx, item ->
        val isActive = "qq_${item.songMid}" == activeTrackId
        val rowBg =
          if (isActive) accent.copy(alpha = if (isDarkTheme) 0.16f else 0.11f)
          else surfaceBg.copy(alpha = if (isDarkTheme) 0.78f else 0.88f)
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(rowBg)
              .gelPress(pressedScale = 0.985f) { onPlayQqTracks(qqSearchResults, idx) }
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("qq_search_row_${item.songMid}"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkBox(
            coverPath = item.coverUrl,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(11.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.title,
              color = if (isActive) accent else fg,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${item.artist} · ${item.album}",
              color = subFg,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(s.qqStreamTag, style = MaterialTheme.typography.labelMedium, color = auraPalette(isDarkTheme).success)
        }
      }
    }

    // 匹配的专辑库包
    if (matchedAlbums.isNotEmpty()) {
      item {
        Text(s.albumPackagesCount(matchedAlbums.size), style = MaterialTheme.typography.titleMedium, color = fg)
      }
      items(matchedAlbums.take(10), key = { it.albumKey }) { album ->
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(surfaceBg.copy(alpha = if (isDarkTheme) 0.78f else 0.88f))
              .gelPress(pressedScale = 0.985f) { onOpenAlbum(album.albumKey) }
              .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkBox(
            coverPath = album.staticCoverPath,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(11.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(album.albumName, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
            Text(
              "${album.albumArtist} · ${s.playlistTracksCount(album.trackCount)}",
              color = subFg,
              fontSize = 12.sp,
              style = TextStyle(fontFeatureSettings = "tnum"),
              maxLines = 1,
            )
          }
          if (!album.animatedCoverPath.isNullOrBlank()) {
            Icon(Icons.Rounded.MotionPhotosAuto, contentDescription = s.animatedBadge, tint = accent, modifier = Modifier.size(18.dp))
          } else {
            Icon(Icons.Rounded.Album, contentDescription = null, tint = subFg, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    // 匹配的歌曲列表
    item {
      Text(s.playlistTracksCount(matchedTracks.size), style = MaterialTheme.typography.titleMedium, color = fg)
    }

    if (matchedTracks.isEmpty()) {
      item {
        InsetGroupedList(isDarkTheme = isDarkTheme) {
          Box(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (distinctTracks.isEmpty()) s.searchEmptyTracks else s.searchNoResult,
              color = subFg,
              fontSize = 13.sp,
            )
          }
        }
      }
    } else {
      itemsIndexed(matchedTracks, key = { _, t -> t.id }) { idx, track ->
        val isActive = track.id == activeTrackId
        val feat = features[track.id]
        val rowBg =
          if (isActive) accent.copy(alpha = if (isDarkTheme) 0.16f else 0.11f)
          else surfaceBg.copy(alpha = if (isDarkTheme) 0.78f else 0.88f)

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(rowBg)
              .gelPress(pressedScale = 0.985f) { onPlayQueue(matchedTracks, idx) }
              .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkBox(
            coverPath = track.coverPath,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(11.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = track.title,
              color = if (isActive) accent else fg,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${track.artist} · ${track.album}",
              color = subFg,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          val bpmText = feat?.bpm?.roundToInt()?.let { "$it BPM" } ?: track.codecName
          Text(bpmText, style = MaterialTheme.typography.labelMedium, color = accent)
        }
      }
    }
  }
}
