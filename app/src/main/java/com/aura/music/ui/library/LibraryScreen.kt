package com.aura.music.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassSegmentedSwitch
import com.aura.liquidglass.gelPress
import com.aura.music.data.AlbumEntity
import com.aura.music.data.LibraryDisplayTrack
import com.aura.music.data.LibrarySortOption
import com.aura.music.data.LibrarySourceTab
import com.aura.music.data.PlaylistEntity
import com.aura.music.data.TrackDedupHelper
import com.aura.music.data.TrackEntity
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.HairlineDivider
import com.aura.music.ui.components.InsetGroupedSection
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class LibraryCategory(val icon: ImageVector) {
  ALL(Icons.Rounded.MusicNote),
  ALBUMS(Icons.Rounded.Album),
  ARTISTS(Icons.Rounded.Person),
  GENRES(Icons.Rounded.Category),
  PLAYLISTS(Icons.AutoMirrored.Rounded.QueueMusic),
  FOLDERS(Icons.Rounded.Folder),
}

@Composable
fun LibraryScreen(
  tracks: List<TrackEntity>,
  albums: List<AlbumEntity>,
  playlists: List<PlaylistEntity>,
  playlistTrackCounts: Map<String, Int>,
  activePlaylistTracks: List<TrackEntity>,
  features: Map<String, TrackAudioFeatures>,
  activeTrackId: String?,
  isPlaying: Boolean,
  activeAiLabel: String?,
  isGeneratingPlaylist: Boolean,
  initialSelectedAlbumKey: String?,
  onConsumeInitialAlbumKey: () -> Unit,
  isDarkTheme: Boolean,
  isScanning: Boolean,
  scanDetail: String,
  listState: LazyListState,
  onPlayQueue: (List<TrackEntity>, Int) -> Unit,
  onScanMediaStore: () -> Unit,
  onAddFolder: (Uri) -> Unit,
  onSeedDemos: () -> Unit,
  onCreatePlaylist: (String, List<String>) -> Unit,
  onGenerateAiPlaylist: (String, Int, () -> Unit) -> Unit,
  onSelectPlaylist: (String?) -> Unit,
  onDeletePlaylist: (String) -> Unit,
  onRefreshAlbumAnimatedCover: (AlbumEntity) -> Unit,
  onImportAlbumAnimatedMp4: (String, Uri) -> Unit,
  onOpenQqMusic: () -> Unit = {},
) {
  val renderStartMs = remember { System.currentTimeMillis() }
  val context = LocalContext.current
  val s = LocalAuraStrings.current
  val scope = rememberCoroutineScope()

  var sourceTab by rememberSaveable { mutableStateOf(LibrarySourceTab.ALL) }
  var sortOption by rememberSaveable { mutableStateOf(LibrarySortOption.ADDED_AT_DESC) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedCategory by rememberSaveable { mutableStateOf(LibraryCategory.ALL) }
  var selectedFilterValue by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedAlbumKey by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
  var showCreatePlaylistSheet by remember { mutableStateOf(false) }

  // 三个标签页保持各自独立的滚动位置
  val localListState = rememberLazyListState()
  val onlineListState = rememberLazyListState()
  val allListState = listState
  val activeListState =
    when (sourceTab) {
      LibrarySourceTab.LOCAL -> localListState
      LibrarySourceTab.ONLINE -> onlineListState
      LibrarySourceTab.ALL -> allListState
    }

  val isScrollInProgress by remember(activeListState) {
    derivedStateOf { activeListState.isScrollInProgress }
  }

  LaunchedEffect(tracks.isNotEmpty()) {
    val elapsed = (System.currentTimeMillis() - renderStartMs).coerceAtLeast(0L)
    Log.d("LibraryPerf", "LibraryScreen first render (${tracks.size} tracks) ready in ${elapsed}ms")
  }

  LaunchedEffect(sourceTab) {
    if (sourceTab == LibrarySourceTab.ONLINE && selectedCategory == LibraryCategory.FOLDERS) {
      selectedCategory = LibraryCategory.ALL
      selectedFilterValue = null
    }
  }

  LaunchedEffect(initialSelectedAlbumKey) {
    if (!initialSelectedAlbumKey.isNullOrBlank()) {
      sourceTab = LibrarySourceTab.ALL
      selectedCategory = LibraryCategory.ALBUMS
      selectedFilterValue = null
      selectedPlaylistId = null
      selectedAlbumKey = initialSelectedAlbumKey
      onConsumeInitialAlbumKey()
    }
  }

  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val surfaceBg = if (isDarkTheme) Color(0xD6141722) else Color(0xF2FFFFFF)
  val hairlineColor = if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
  val accent = MaterialTheme.colorScheme.primary

  val audioPermission =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) onScanMediaStore()
    }

  val folderPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) onAddFolder(uri)
    }

  val mp4Picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      val key = selectedAlbumKey
      if (uri != null && key != null) {
        onImportAlbumAnimatedMp4(key, uri)
      }
    }

  val distinctTracks = remember(tracks) { tracks.distinctBy { it.id } }

  val sourceCounts by remember(distinctTracks) {
    derivedStateOf {
      val local = distinctTracks.count { !it.isOnlineSource }
      val online = distinctTracks.count { it.isOnlineSource }
      Triple(local, online, distinctTracks.size)
    }
  }

  val sourceDisplayTracks by remember(distinctTracks, sourceTab, sortOption) {
    derivedStateOf {
      TrackDedupHelper.filterAndSort(
        tracks = distinctTracks,
        sourceTab = sourceTab,
        sortOption = sortOption,
      )
    }
  }

  val sourceAlbumKeys by remember(sourceDisplayTracks) {
    derivedStateOf { sourceDisplayTracks.map { it.track.albumKey }.toHashSet() }
  }

  val filteredAlbums by remember(albums, searchQuery, sourceTab, sourceAlbumKeys) {
    derivedStateOf {
      albums.filter { alb ->
        val matchesSource = sourceTab == LibrarySourceTab.ALL || alb.albumKey in sourceAlbumKeys
        val matchesQuery =
          searchQuery.isBlank() ||
            alb.albumName.contains(searchQuery, true) ||
            alb.albumArtist.contains(searchQuery, true)
        matchesSource && matchesQuery
      }
    }
  }

  val selectedAlbum =
    remember(albums, selectedAlbumKey) {
      albums.firstOrNull { it.albumKey == selectedAlbumKey }
    }

  val selectedPlaylist =
    remember(playlists, selectedPlaylistId) {
      playlists.firstOrNull { it.id == selectedPlaylistId }
    }

  val filteredDisplayTracks by remember(
    sourceDisplayTracks,
    activePlaylistTracks,
    sourceTab,
    sortOption,
    searchQuery,
    selectedCategory,
    selectedFilterValue,
    selectedAlbumKey,
    selectedPlaylistId,
  ) {
    derivedStateOf {
      val baseList: List<LibraryDisplayTrack> =
        if (selectedCategory == LibraryCategory.PLAYLISTS && selectedPlaylistId != null) {
          TrackDedupHelper.filterAndSort(
            tracks = activePlaylistTracks.distinctBy { it.id },
            sourceTab = sourceTab,
            sortOption = sortOption,
          )
        } else {
          sourceDisplayTracks
        }

      val filtered =
        baseList.filter { item ->
          val track = item.track
          val matchesQuery =
            searchQuery.isBlank() ||
              track.title.contains(searchQuery, true) ||
              track.artist.contains(searchQuery, true) ||
              track.album.contains(searchQuery, true)
          val matchesCategory =
            when {
              selectedCategory == LibraryCategory.ALBUMS && selectedAlbumKey != null ->
                track.albumKey == selectedAlbumKey
              selectedCategory == LibraryCategory.PLAYLISTS && selectedPlaylistId != null ->
                true
              selectedFilterValue == null -> true
              selectedCategory == LibraryCategory.ARTISTS ->
                track.splitArtistsPipe.contains("|${selectedFilterValue}|", ignoreCase = true) ||
                  track.artist.contains(selectedFilterValue!!, true)
              selectedCategory == LibraryCategory.GENRES -> track.genre == selectedFilterValue
              selectedCategory == LibraryCategory.FOLDERS ->
                (track.folderTreeUri ?: "Demo Storage") == selectedFilterValue
              else -> true
            }
          matchesQuery && matchesCategory
        }

      if (selectedAlbumKey != null) {
        filtered.sortedBy { it.track.trackNumber }
      } else {
        filtered
      }
    }
  }

  val playableQueue by remember(filteredDisplayTracks) {
    derivedStateOf { filteredDisplayTracks.map { it.track } }
  }

  val distinctBuckets: List<Pair<String, Int>> by remember(sourceDisplayTracks, selectedCategory) {
    derivedStateOf {
      when (selectedCategory) {
        LibraryCategory.ARTISTS -> {
          val map = linkedMapOf<String, Int>()
          sourceDisplayTracks.forEach { item ->
            val t = item.track
            val tokens = t.splitArtistsPipe.split('|').filter { it.isNotBlank() }
            val list = if (tokens.isEmpty()) listOf(t.artist) else tokens
            list.forEach { artist -> map[artist] = (map[artist] ?: 0) + 1 }
          }
          map.entries.sortedBy { it.key.lowercase() }.map { it.key to it.value }
        }
        LibraryCategory.GENRES ->
          sourceDisplayTracks.groupBy { it.track.genre }.entries.sortedBy { it.key.lowercase() }.map { it.key to it.value.size }
        LibraryCategory.FOLDERS ->
          sourceDisplayTracks.filterNot { it.track.isOnlineSource }
            .groupBy { it.track.folderTreeUri ?: "Demo Storage" }.entries.map {
              it.key to it.value.size
            }
        LibraryCategory.ALL, LibraryCategory.ALBUMS, LibraryCategory.PLAYLISTS -> emptyList()
      }
    }
  }

  val visibleCategories =
    remember(sourceTab) {
      if (sourceTab == LibrarySourceTab.ONLINE) {
        LibraryCategory.entries.filterNot { it == LibraryCategory.FOLDERS }
      } else {
        LibraryCategory.entries
      }
    }

  val showTrackList =
    selectedCategory == LibraryCategory.ALL ||
      selectedFilterValue != null ||
      selectedAlbumKey != null ||
      selectedPlaylistId != null ||
      searchQuery.isNotBlank()

  val fastIndexMap by remember(filteredDisplayTracks, sortOption) {
    derivedStateOf {
      if (sortOption !in setOf(LibrarySortOption.TITLE_ASC, LibrarySortOption.ARTIST_ASC, LibrarySortOption.ALBUM_ASC)) {
        emptyMap()
      } else {
        val map = LinkedHashMap<Char, Int>()
        filteredDisplayTracks.forEachIndexed { idx, item ->
          val keyStr =
            when (sortOption) {
              LibrarySortOption.TITLE_ASC -> item.track.title
              LibrarySortOption.ARTIST_ASC -> item.track.artist
              LibrarySortOption.ALBUM_ASC -> item.track.album
              else -> item.track.title
            }
          val initial = TrackDedupHelper.indexInitialFor(keyStr)
          if (initial !in map) {
            map[initial] = idx
          }
        }
        map
      }
    }
  }

  var headerItemCount = 0

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = activeListState,
      modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("library_lazy_column"),
      contentPadding = PaddingValues(start = 18.dp, end = if (fastIndexMap.isNotEmpty()) 34.dp else 18.dp, top = 12.dp, bottom = 195.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. 顶部标题与扫描操作
      headerItemCount++
      item(key = "header_title", contentType = "header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = s.libraryTitle,
              style = MaterialTheme.typography.displaySmall,
              color = fg,
            )
            Text(
              text = s.libraryStats(sourceDisplayTracks.size, filteredAlbums.size),
              color = subFg,
              fontSize = 12.sp,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
              onClick = {
                val granted =
                  ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
                if (granted) onScanMediaStore() else permissionLauncher.launch(audioPermission)
              },
              modifier = Modifier.size(48.dp).testTag("library_scan_mediastore_btn"),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = s.scanLocalBtn, tint = accent)
            }
            IconButton(
              onClick = { folderPicker.launch(null) },
              modifier = Modifier.size(48.dp).testTag("library_add_folder_btn"),
            ) {
              Icon(Icons.Rounded.CreateNewFolder, contentDescription = s.chooseFolderBtn, tint = accent)
            }
          }
        }
      }

      // 2. 顶部液态玻璃分段切换：「本地」「在线」「全部」+ 数量
      headerItemCount++
      item(key = "source_segmented_switch", contentType = "segmented") {
        val (localCnt, onlineCnt, allCnt) = sourceCounts
        LiquidGlassSegmentedSwitch(
          options =
            listOf(
              s.segmentLocalCount(localCnt),
              s.segmentOnlineCount(onlineCnt),
              s.segmentAllCount(allCnt),
            ),
          selectedIndex =
            when (sourceTab) {
              LibrarySourceTab.LOCAL -> 0
              LibrarySourceTab.ONLINE -> 1
              LibrarySourceTab.ALL -> 2
            },
          isDarkTheme = isDarkTheme,
          testTagPrefix = "library_source_seg",
          onSelect = { idx ->
            sourceTab =
              when (idx) {
                0 -> LibrarySourceTab.LOCAL
                1 -> LibrarySourceTab.ONLINE
                else -> LibrarySourceTab.ALL
              }
            selectedFilterValue = null
            selectedAlbumKey = null
          },
        )
      }

      // 3. 搜索栏
      headerItemCount++
      item(key = "search_bar", contentType = "search") {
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
          Icon(Icons.Rounded.Search, contentDescription = null, tint = subFg, modifier = Modifier.size(19.dp))
          Spacer(Modifier.width(10.dp))
          Box(modifier = Modifier.weight(1f)) {
            if (searchQuery.isEmpty()) {
              Text(s.librarySearchHint, color = subFg, fontSize = 14.sp)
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
          if (searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { searchQuery = "" },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = s.clearLabel, tint = subFg, modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      if (isScanning) {
        headerItemCount++
        item(key = "scan_progress", contentType = "progress") {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(text = scanDetail, color = subFg, fontSize = 12.sp)
          }
        }
      }

      // 4. 分类入口网格（在线模式自动隐藏文件夹）
      headerItemCount++
      item(key = "category_grid", contentType = "categories") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val rows = visibleCategories.chunked(2)
          rows.forEach { pair ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              pair.forEach { cat ->
                val selected = selectedCategory == cat
                val tileBg = if (selected) accent.copy(alpha = if (isDarkTheme) 0.22f else 0.14f) else surfaceBg
                val tileBorder = if (selected) accent.copy(alpha = 0.45f) else hairlineColor
                val catLabel =
                  when (cat) {
                    LibraryCategory.ALL -> s.catAll
                    LibraryCategory.ALBUMS -> s.catAlbums
                    LibraryCategory.ARTISTS -> s.catArtists
                    LibraryCategory.GENRES -> s.catGenres
                    LibraryCategory.PLAYLISTS -> s.catPlaylists
                    LibraryCategory.FOLDERS -> s.catFolders
                  }
                Row(
                  modifier =
                    Modifier
                      .weight(1f)
                      .height(50.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(tileBg)
                      .border(0.75.dp, tileBorder, RoundedCornerShape(16.dp))
                      .gelPress {
                        selectedCategory = cat
                        selectedFilterValue = null
                        selectedAlbumKey = null
                        selectedPlaylistId = null
                        onSelectPlaylist(null)
                      }
                      .padding(horizontal = 14.dp)
                      .testTag("category_${cat.name}"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = cat.icon,
                    contentDescription = catLabel,
                    tint = if (selected) accent else fg.copy(alpha = 0.80f),
                    modifier = Modifier.size(19.dp),
                  )
                  Spacer(Modifier.width(10.dp))
                  Text(
                    text = catLabel,
                    color = if (selected) accent else fg,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                  )
                }
              }
              if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
          }
        }
      }

      // 5. 排序栏
      if (showTrackList && sourceDisplayTracks.isNotEmpty()) {
        headerItemCount++
        item(key = "sort_bar", contentType = "sort_bar") {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = s.sortLabel, color = subFg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            LibrarySortOption.entries.forEach { opt ->
              val selected = sortOption == opt
              Box(
                modifier =
                  Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (selected) accent.copy(alpha = if (isDarkTheme) 0.25f else 0.16f) else surfaceBg)
                    .border(0.6.dp, if (selected) accent else hairlineColor, RoundedCornerShape(17.dp))
                    .gelPress { sortOption = opt }
                    .padding(horizontal = 12.dp)
                    .testTag("sort_${opt.name}"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = opt.localizedTitle(s),
                  color = if (selected) accent else fg.copy(alpha = 0.85f),
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      // 6. 专辑库包列表视图
      if (selectedCategory == LibraryCategory.ALBUMS && selectedAlbumKey == null) {
        if (filteredAlbums.isEmpty()) {
          headerItemCount++
          item(key = "empty_albums", contentType = "empty") {
            InsetGroupedSection(isDarkTheme = isDarkTheme) {
              Text(
                text = s.searchEmptyTracks,
                color = subFg,
                fontSize = 13.sp,
                modifier = Modifier.padding(20.dp),
              )
            }
          }
        } else {
          val albumPairs = filteredAlbums.chunked(2)
          headerItemCount += albumPairs.size
          itemsIndexed(
            items = albumPairs,
            key = { idx, pair -> "alb_${sourceTab.name}_${idx}_${pair.first().albumKey}" },
            contentType = { _, _ -> "album_pair" },
          ) { _, pair ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              pair.forEach { album ->
                val hasCachedMotion = !album.animatedCoverPath.isNullOrBlank()
                val hasStream = !album.animatedCoverUrl.isNullOrBlank()
                Column(
                  modifier =
                    Modifier
                      .weight(1f)
                      .gelPress { selectedAlbumKey = album.albumKey }
                      .testTag("album_package_${album.albumKey}"),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .shadow(8.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp)),
                  ) {
                    TrackArtworkBox(
                      coverPath = album.staticCoverPath,
                      targetSizePx = 384,
                      pauseLoad = isScrollInProgress,
                      modifier = Modifier.fillMaxSize(),
                    )
                    if (hasCachedMotion || hasStream) {
                      Row(
                        modifier =
                          Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.9f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Icon(
                          Icons.Rounded.MotionPhotosAuto,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(12.dp),
                        )
                      }
                    }
                  }
                  Spacer(Modifier.height(8.dp))
                  Text(
                    text = album.albumName,
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = album.albumArtist,
                    color = subFg,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = s.playlistTracksCount(album.trackCount),
                    color = if (hasCachedMotion) accent else subFg,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                  )
                }
              }
              if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
          }
        }
      }

      // 7. 单个专辑库包详情视图
      if (selectedCategory == LibraryCategory.ALBUMS && selectedAlbum != null) {
        headerItemCount++
        item(key = "album_detail_${selectedAlbum.albumKey}", contentType = "album_detail") {
          val alb = selectedAlbum
          InsetGroupedSection(isDarkTheme = isDarkTheme, cornerRadius = 24.dp) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = { selectedAlbumKey = null },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back, tint = fg)
                }
                Spacer(Modifier.width(6.dp))
                Text(s.albumDetailTitle, color = accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(112.dp).clip(RoundedCornerShape(20.dp))) {
                  AnimatedAlbumArtwork(
                    staticCoverPath = alb.staticCoverPath,
                    animatedCoverPath = alb.animatedCoverPath,
                    animatedCoverUrl = alb.animatedCoverUrl,
                    isPlaying = true,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(alb.albumName, color = fg, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 2)
                  Text(alb.albumArtist, color = subFg, fontSize = 13.sp, maxLines = 1)
                }
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassPillButton(
                  text = s.playAlbumBtn,
                  icon = Icons.Rounded.PlayArrow,
                  isDarkTheme = isDarkTheme,
                  highlighted = true,
                  modifier = Modifier.weight(1f),
                  onClick = {
                    if (playableQueue.isNotEmpty()) onPlayQueue(playableQueue, 0)
                  },
                )
                LiquidGlassPillButton(
                  text = s.detectAnimatedCoverBtn,
                  icon = Icons.Rounded.AutoAwesome,
                  isDarkTheme = isDarkTheme,
                  modifier = Modifier.weight(1f),
                  onClick = { onRefreshAlbumAnimatedCover(alb) },
                )
              }

              LiquidGlassPillButton(
                text = s.importMp4CoverBtn,
                icon = Icons.Rounded.VideoLibrary,
                isDarkTheme = isDarkTheme,
                modifier = Modifier.fillMaxWidth(),
                onClick = { mp4Picker.launch(arrayOf("video/mp4")) },
              )
            }
          }
        }
      }

      // 8. 播放列表管理视图
      if (selectedCategory == LibraryCategory.PLAYLISTS) {
        if (selectedPlaylist == null) {
          if (distinctTracks.isNotEmpty()) {
            headerItemCount++
            item(key = "create_playlist_btn", contentType = "button") {
              LiquidGlassPillButton(
                text = s.createPlaylistBtn,
                icon = Icons.Rounded.AutoAwesome,
                isDarkTheme = isDarkTheme,
                highlighted = true,
                modifier = Modifier.fillMaxWidth().testTag("open_create_playlist_sheet_btn"),
                onClick = { showCreatePlaylistSheet = true },
              )
            }
          }
          headerItemCount++
          item(key = "qq_music_entry_btn", contentType = "button") {
            LiquidGlassPillButton(
              text = "${s.qqPluginTitle} · ${s.qqManageBtn}",
              icon = Icons.Rounded.QrCode2,
              isDarkTheme = isDarkTheme,
              modifier = Modifier.fillMaxWidth().testTag("library_open_qq_music_btn"),
              onClick = onOpenQqMusic,
            )
          }
          if (playlists.isNotEmpty()) {
            headerItemCount++
            item(key = "playlist_group", contentType = "playlists") {
              InsetGroupedSection(isDarkTheme = isDarkTheme, cornerRadius = 20.dp) {
                playlists.forEachIndexed { idx, pl ->
                  val count = playlistTrackCounts[pl.id] ?: 0
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .gelPress(pressedScale = 0.985f) {
                          selectedPlaylistId = pl.id
                          onSelectPlaylist(pl.id)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("playlist_row_${pl.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = if (pl.isAiGenerated) Icons.Rounded.AutoAwesome else Icons.AutoMirrored.Rounded.QueueMusic,
                      contentDescription = null,
                      tint = accent,
                      modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                          text = pl.name,
                          color = fg,
                          fontWeight = FontWeight.SemiBold,
                          fontSize = 15.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        if (pl.isAiGenerated) {
                          Text(
                            text = s.aiGeneratedBadge,
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier =
                              Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                          )
                        }
                      }
                      if (pl.description.isNotBlank()) {
                        Text(pl.description, color = subFg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      }
                      Text(
                        s.playlistTracksCount(count),
                        color = subFg,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                      )
                    }
                    IconButton(
                      onClick = { onDeletePlaylist(pl.id) },
                      modifier = Modifier.size(48.dp),
                    ) {
                      Icon(Icons.Rounded.Delete, contentDescription = s.deletePackBtn, tint = subFg)
                    }
                  }
                  if (idx < playlists.lastIndex) {
                    HairlineDivider(fg = fg, startPadding = 50.dp)
                  }
                }
              }
            }
          }
        } else {
          headerItemCount++
          item(key = "playlist_detail_${selectedPlaylist.id}", contentType = "playlist_detail") {
            InsetGroupedSection(isDarkTheme = isDarkTheme, cornerRadius = 20.dp) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = {
                    selectedPlaylistId = null
                    onSelectPlaylist(null)
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back, tint = fg)
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(selectedPlaylist.name, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  if (selectedPlaylist.description.isNotBlank()) {
                    Text(selectedPlaylist.description, color = subFg, fontSize = 12.sp, maxLines = 2)
                  }
                }
                if (playableQueue.isNotEmpty()) {
                  LiquidGlassPillButton(
                    text = s.playAlbumBtn,
                    icon = Icons.Rounded.PlayArrow,
                    isDarkTheme = isDarkTheme,
                    highlighted = true,
                    onClick = { onPlayQueue(playableQueue, 0) },
                  )
                }
              }
            }
          }
        }
      }

      // 9. 艺人 / 流派 / 文件夹 分组列表
      if (selectedCategory != LibraryCategory.ALL &&
        selectedCategory != LibraryCategory.ALBUMS &&
        selectedCategory != LibraryCategory.PLAYLISTS &&
        selectedFilterValue == null &&
        distinctBuckets.isNotEmpty()
      ) {
        headerItemCount++
        item(key = "buckets_${selectedCategory.name}", contentType = "buckets") {
          InsetGroupedSection(isDarkTheme = isDarkTheme, cornerRadius = 20.dp) {
            distinctBuckets.forEachIndexed { idx, (rawKey, count) ->
              val displayLabel =
                if (selectedCategory == LibraryCategory.FOLDERS) {
                  runCatching { Uri.parse(rawKey).lastPathSegment ?: rawKey }.getOrDefault(rawKey)
                } else rawKey
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .gelPress(pressedScale = 0.985f) { selectedFilterValue = rawKey }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(text = displayLabel, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                if (count > 0) {
                  Text(
                    text = s.playlistTracksCount(count),
                    color = subFg,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                  )
                }
              }
              if (idx < distinctBuckets.lastIndex) {
                HairlineDivider(fg = fg, startPadding = 16.dp)
              }
            }
          }
        }
      }

      if (selectedFilterValue != null) {
        headerItemCount++
        item(key = "active_filter_chip", contentType = "filter") {
          val currentFilter = selectedFilterValue.orEmpty()
          val labelDisplay: String =
            if (selectedCategory == LibraryCategory.FOLDERS) {
              runCatching { Uri.parse(currentFilter).lastPathSegment ?: currentFilter }.getOrDefault(currentFilter)
            } else currentFilter
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = labelDisplay,
              color = accent,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
              modifier = Modifier.weight(1f),
            )
            LiquidGlassPillButton(
              text = s.clearFilter,
              isDarkTheme = isDarkTheme,
              onClick = { selectedFilterValue = null },
            )
          }
        }
      }

      // 10. 空状态引导（全局空 / 本地 tab 空 / 在线 tab 空）
      if (distinctTracks.isEmpty()) {
        headerItemCount++
        item(key = "empty_all", contentType = "empty") {
          InsetGroupedSection(isDarkTheme = isDarkTheme, cornerRadius = 24.dp) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(44.dp),
              )
              Text(s.scanLocalMusicTitle, color = fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
              Text(s.scanLocalMusicDesc, color = subFg, fontSize = 13.sp)
              LiquidGlassPillButton(
                text = s.scanLocalBtn,
                icon = Icons.Rounded.Refresh,
                isDarkTheme = isDarkTheme,
                highlighted = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                  val granted =
                    ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
                  if (granted) onScanMediaStore() else permissionLauncher.launch(audioPermission)
                },
              )
              LiquidGlassPillButton(
                text = s.chooseFolderBtn,
                icon = Icons.Rounded.CreateNewFolder,
                isDarkTheme = isDarkTheme,
                modifier = Modifier.fillMaxWidth(),
                onClick = { folderPicker.launch(null) },
              )
              LiquidGlassPillButton(
                text = s.seedDemoBtn,
                icon = Icons.Rounded.GraphicEq,
                isDarkTheme = isDarkTheme,
                modifier = Modifier.fillMaxWidth(),
                onClick = onSeedDemos,
              )
              LiquidGlassPillButton(
                text = "${s.qqPluginTitle} · ${s.qqManageBtn}",
                icon = Icons.Rounded.QrCode2,
                isDarkTheme = isDarkTheme,
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenQqMusic,
              )
            }
          }
        }
      } else if (sourceDisplayTracks.isEmpty()) {
        headerItemCount++
        item(key = "empty_source_${sourceTab.name}", contentType = "empty") {
          InsetGroupedSection(isDarkTheme = isDarkTheme, cornerRadius = 24.dp) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = if (sourceTab == LibrarySourceTab.ONLINE) Icons.Rounded.QrCode2 else Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = if (sourceTab == LibrarySourceTab.ONLINE) s.emptyOnlineTabHint else s.emptyLocalTabHint,
                color = subFg,
                fontSize = 13.sp,
              )
              if (sourceTab == LibrarySourceTab.ONLINE) {
                LiquidGlassPillButton(
                  text = "${s.qqPluginTitle} · ${s.qqManageBtn}",
                  icon = Icons.Rounded.QrCode2,
                  isDarkTheme = isDarkTheme,
                  highlighted = true,
                  modifier = Modifier.fillMaxWidth(),
                  onClick = onOpenQqMusic,
                )
              } else {
                LiquidGlassPillButton(
                  text = s.scanLocalBtn,
                  icon = Icons.Rounded.Refresh,
                  isDarkTheme = isDarkTheme,
                  highlighted = true,
                  modifier = Modifier.fillMaxWidth(),
                  onClick = {
                    val granted =
                      ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
                    if (granted) onScanMediaStore() else permissionLauncher.launch(audioPermission)
                  },
                )
              }
            }
          }
        }
      } else if (selectedCategory == LibraryCategory.ALL && selectedFilterValue == null && searchQuery.isBlank()) {
        headerItemCount++
        item(key = "recent_header_${sourceTab.name}", contentType = "section_header") {
          Text(
            text = s.oneTapPlayLocal,
            style = MaterialTheme.typography.titleLarge,
            color = fg,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        val recentGridPairs = sourceDisplayTracks.take(4).chunked(2)
        val sourcePlayable = sourceDisplayTracks.map { it.track }
        headerItemCount += recentGridPairs.size
        itemsIndexed(
          items = recentGridPairs,
          key = { idx, pair -> "recent_${sourceTab.name}_${idx}_${pair.first().track.id}" },
          contentType = { _, _ -> "recent_grid_pair" },
        ) { _, pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            pair.forEach { item ->
              val track = item.track
              val idx = sourcePlayable.indexOf(track).coerceAtLeast(0)
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .gelPress { onPlayQueue(sourcePlayable, idx) }
                    .testTag("recent_card_${track.id}"),
              ) {
                TrackArtworkBox(
                  coverPath = track.coverPath,
                  targetSizePx = 384,
                  pauseLoad = isScrollInProgress,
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

        headerItemCount++
        item(key = "all_tracks_header_${sourceTab.name}", contentType = "section_header") {
          Text(
            text = "${s.catAll} (${filteredDisplayTracks.size})",
            style = MaterialTheme.typography.titleLarge,
            color = fg,
            modifier = Modifier.padding(top = 8.dp),
          )
        }
      }

      val trackStartIndex = headerItemCount

      // 11. 歌曲行列表（稳定 key + contentType + 限尺寸封面解码 + 来源标签）
      if (showTrackList && sourceDisplayTracks.isNotEmpty()) {
        itemsIndexed(
          items = filteredDisplayTracks,
          key = { _, item -> "track_${sourceTab.name}_${item.track.id}" },
          contentType = { _, _ -> "library_track_row" },
        ) { idx, item ->
          val track = item.track
          val isActive = track.id == activeTrackId
          val feat = features[track.id]
          val rowBg =
            if (isActive) accent.copy(alpha = if (isDarkTheme) 0.16f else 0.11f)
            else surfaceBg.copy(alpha = if (isDarkTheme) 0.78f else 0.88f)

          val sourceBadgeText =
            when {
              item.hasLocal && item.hasOnline -> s.sourceBadgeDual
              item.hasOnline -> s.sourceBadgeOnline
              else -> s.sourceBadgeLocal
            }
          val badgeTint =
            when {
              item.hasLocal && item.hasOnline -> Color(0xFF34C759)
              item.hasOnline -> Color(0xFF0A84FF)
              else -> subFg.copy(alpha = 0.82f)
            }

          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(rowBg)
                .gelPress(pressedScale = 0.985f) { onPlayQueue(playableQueue, idx) }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("track_row_${track.id}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isActive) {
              Box(
                modifier =
                  Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
              )
              Spacer(Modifier.width(10.dp))
            }
            TrackArtworkBox(
              coverPath = track.coverPath,
              targetSizePx = 192,
              pauseLoad = isScrollInProgress,
              modifier = Modifier.size(50.dp).clip(RoundedCornerShape(11.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = track.title,
                  color = if (isActive) accent else fg,
                  fontSize = 15.sp,
                  fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (sourceTab == LibrarySourceTab.ALL || (item.hasLocal && item.hasOnline)) {
                  Text(
                    text = sourceBadgeText,
                    color = badgeTint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeTint.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              Text(
                text = "${track.artist} · ${track.album}",
                color = subFg,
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

      // Fast A-Z index spacer hook tracked for exact offset jump
      if (trackStartIndex >= 0 && fastIndexMap.isNotEmpty() && showTrackList) {
        item(key = "az_tail_pad", contentType = "spacer") {
          Spacer(Modifier.height(12.dp))
        }
      }
    }

    // 右侧 A-Z / # 快速索引栏（按歌名/艺人/专辑排序且曲目足够多时显示）
    if (showTrackList && fastIndexMap.isNotEmpty() && filteredDisplayTracks.size >= 8) {
      val computedStartIndex =
        remember(
          isScanning,
          showTrackList,
          sourceDisplayTracks.isNotEmpty(),
          selectedCategory,
          selectedAlbumKey,
          selectedPlaylistId,
          selectedFilterValue,
          searchQuery,
          filteredAlbums.size,
          playlists.size,
          distinctBuckets.size,
        ) {
          var count = 4 // header, seg, search, category
          if (isScanning) count++
          if (sourceDisplayTracks.isNotEmpty()) count++ // sort bar
          if (selectedCategory == LibraryCategory.ALBUMS && selectedAlbumKey == null) {
            count += if (filteredAlbums.isEmpty()) 1 else filteredAlbums.chunked(2).size
          }
          if (selectedCategory == LibraryCategory.ALBUMS && selectedAlbum != null) count++
          if (selectedCategory == LibraryCategory.PLAYLISTS) {
            if (selectedPlaylist == null) {
              if (distinctTracks.isNotEmpty()) count++
              count++
              if (playlists.isNotEmpty()) count++
            } else count++
          }
          if (selectedCategory != LibraryCategory.ALL &&
            selectedCategory != LibraryCategory.ALBUMS &&
            selectedCategory != LibraryCategory.PLAYLISTS &&
            selectedFilterValue == null &&
            distinctBuckets.isNotEmpty()
          ) count++
          if (selectedFilterValue != null) count++
          if (selectedCategory == LibraryCategory.ALL && selectedFilterValue == null && searchQuery.isBlank()) {
            count += 1 + sourceDisplayTracks.take(4).chunked(2).size + 1
          }
          count
        }

      val railEntries = remember(fastIndexMap) { fastIndexMap.entries.toList() }
      var railHeightPx by remember { mutableIntStateOf(1) }

      Column(
        modifier =
          Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 4.dp, top = 80.dp, bottom = 180.dp)
            .widthIn(min = 28.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isDarkTheme) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.55f))
            .onSizeChanged { sz -> railHeightPx = sz.height.coerceAtLeast(1) }
            .pointerInput(railEntries, computedStartIndex) {
              fun jumpAtY(y: Float) {
                if (railEntries.isEmpty() || railHeightPx <= 0) return
                val frac = (y / railHeightPx.toFloat()).coerceIn(0f, 0.9999f)
                val targetBucketIdx = (frac * railEntries.size).toInt().coerceIn(0, railEntries.lastIndex)
                val listIdx = railEntries[targetBucketIdx].value
                scope.launch {
                  runCatching {
                    activeListState.scrollToItem((computedStartIndex + listIdx).coerceAtLeast(0))
                  }
                }
              }
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                jumpAtY(down.position.y)
                while (true) {
                  val event = awaitPointerEvent()
                  val pointer = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                  if (pointer == null || !pointer.pressed) break
                  jumpAtY(pointer.position.y)
                }
              }
            }
            .padding(vertical = 4.dp, horizontal = 6.dp)
            .testTag("library_az_rail"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
      ) {
        railEntries.forEach { (letter, _) ->
          Text(
            text = letter.toString(),
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }

  if (showCreatePlaylistSheet) {
    AiPlaylistCreatorSheet(
      tracks = distinctTracks,
      activeAiLabel = activeAiLabel,
      isGenerating = isGeneratingPlaylist,
      isDarkTheme = isDarkTheme,
      onCreateManualPlaylist = onCreatePlaylist,
      onGenerateAiPlaylist = { prompt, count ->
        onGenerateAiPlaylist(prompt, count) {
          showCreatePlaylistSheet = false
        }
      },
      onDismiss = { showCreatePlaylistSheet = false },
    )
  }
}
