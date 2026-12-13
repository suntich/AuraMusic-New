package com.aura.music.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.AlbumEntity
import com.aura.music.data.PlaylistEntity
import com.aura.music.data.TrackEntity
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.TrackArtworkBox
import kotlin.math.roundToInt

enum class LibraryCategory(val label: String, val icon: ImageVector) {
  ALL("全部歌曲", Icons.Rounded.MusicNote),
  ALBUMS("专辑库包", Icons.Rounded.Album),
  ARTISTS("艺人", Icons.Rounded.Person),
  GENRES("流派", Icons.Rounded.Category),
  PLAYLISTS("播放列表", Icons.AutoMirrored.Rounded.QueueMusic),
  FOLDERS("文件夹", Icons.Rounded.Folder),
}

@Composable
fun LibraryScreen(
  tracks: List<TrackEntity>,
  albums: List<AlbumEntity>,
  playlists: List<PlaylistEntity>,
  features: Map<String, TrackAudioFeatures>,
  activeTrackId: String?,
  isPlaying: Boolean,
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
  onRefreshAlbumAnimatedCover: (AlbumEntity) -> Unit,
  onImportAlbumAnimatedMp4: (String, Uri) -> Unit,
) {
  val context = LocalContext.current
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf(LibraryCategory.ALL) }
  var selectedFilterValue by remember { mutableStateOf<String?>(null) }
  var selectedAlbumKey by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(initialSelectedAlbumKey) {
    if (!initialSelectedAlbumKey.isNullOrBlank()) {
      selectedCategory = LibraryCategory.ALBUMS
      selectedFilterValue = null
      selectedAlbumKey = initialSelectedAlbumKey
      onConsumeInitialAlbumKey()
    }
  }

  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)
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

  val filteredAlbums =
    remember(albums, searchQuery) {
      albums.filter { alb ->
        searchQuery.isBlank() ||
          alb.albumName.contains(searchQuery, true) ||
          alb.albumArtist.contains(searchQuery, true)
      }
    }

  val selectedAlbum =
    remember(albums, selectedAlbumKey) {
      albums.firstOrNull { it.albumKey == selectedAlbumKey }
    }

  val filteredTracks =
    remember(distinctTracks, searchQuery, selectedCategory, selectedFilterValue, selectedAlbumKey) {
      distinctTracks.filter { track ->
        val matchesQuery =
          searchQuery.isBlank() ||
            track.title.contains(searchQuery, true) ||
            track.artist.contains(searchQuery, true) ||
            track.album.contains(searchQuery, true)
        val matchesCategory =
          when {
            selectedCategory == LibraryCategory.ALBUMS && selectedAlbumKey != null ->
              track.albumKey == selectedAlbumKey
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
      }.sortedWith(
        compareBy<TrackEntity>(
          { if (selectedAlbumKey != null) it.trackNumber else 0 },
          { it.title },
        )
      )
    }

  val distinctBuckets: List<Pair<String, Int>> =
    remember(distinctTracks, playlists, selectedCategory) {
      when (selectedCategory) {
        LibraryCategory.ARTISTS -> {
          val map = linkedMapOf<String, Int>()
          distinctTracks.forEach { t ->
            val tokens = t.splitArtistsPipe.split('|').filter { it.isNotBlank() }
            val list = if (tokens.isEmpty()) listOf(t.artist) else tokens
            list.forEach { artist -> map[artist] = (map[artist] ?: 0) + 1 }
          }
          map.entries.sortedBy { it.key }.map { it.key to it.value }
        }
        LibraryCategory.GENRES ->
          distinctTracks.groupBy { it.genre }.entries.sortedBy { it.key }.map { it.key to it.value.size }
        LibraryCategory.FOLDERS ->
          distinctTracks.groupBy { it.folderTreeUri ?: "Demo Storage" }.entries.map {
            it.key to it.value.size
          }
        LibraryCategory.PLAYLISTS ->
          playlists.map { it.name to 0 }
        LibraryCategory.ALL, LibraryCategory.ALBUMS -> emptyList()
      }
    }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("library_lazy_column"),
    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 195.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 顶部标题与扫描操作
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "歌曲库",
            style = MaterialTheme.typography.displaySmall,
            color = fg,
          )
          Text(
            text = "${distinctTracks.size} 首歌曲 · ${albums.size} 个专辑库包",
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
            Icon(Icons.Rounded.Refresh, contentDescription = "扫描本机歌曲", tint = accent)
          }
          IconButton(
            onClick = { folderPicker.launch(null) },
            modifier = Modifier.size(48.dp).testTag("library_add_folder_btn"),
          ) {
            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "添加音乐文件夹", tint = accent)
          }
        }
      }
    }

    // 液态玻璃快捷搜索栏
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
            Text("在当前库中筛选歌名、专辑或艺人...", color = subFg, fontSize = 14.sp)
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

    // 6大分类入口网格（2x3）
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
                      selectedAlbumKey = null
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

    // 专辑库包列表视图（记住专辑名称、专辑作家及动态封面缓存状态）
    if (selectedCategory == LibraryCategory.ALBUMS && selectedAlbumKey == null) {
      if (filteredAlbums.isEmpty()) {
        item {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .liquidGlass(style = LiquidGlassStyle(cornerRadius = 22.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
                .padding(20.dp),
          ) {
            Text("暂无专辑记录，扫描歌曲后将按「专辑名称 + 专辑作家」自动建包。", color = subFg, fontSize = 13.sp)
          }
        }
      } else {
        val albumPairs = filteredAlbums.chunked(2)
        itemsIndexed(albumPairs, key = { idx, pair -> "${idx}_${pair.first().albumKey}" }) { _, pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            pair.forEach { album ->
              val hasCachedMotion = !album.animatedCoverPath.isNullOrBlank()
              val hasStream = !album.animatedCoverUrl.isNullOrBlank()
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .liquidGlass(
                      style = LiquidGlassStyle(cornerRadius = 22.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
                    )
                    .gelPress { selectedAlbumKey = album.albumKey }
                    .padding(10.dp)
                    .testTag("album_package_${album.albumKey}"),
              ) {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))) {
                  TrackArtworkBox(coverPath = album.staticCoverPath, modifier = Modifier.fillMaxSize())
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
                        contentDescription = "动态封面",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                      )
                      Spacer(Modifier.width(3.dp))
                      Text(
                        text = if (hasCachedMotion) "已缓存" else "在线",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                  text = album.albumName,
                  color = fg,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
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
                  text = "${album.trackCount} 首 · ${if (hasCachedMotion) "本地动态封面" else "待检测"}",
                  color = if (hasCachedMotion) accent else subFg,
                  fontSize = 11.sp,
                  maxLines = 1,
                )
              }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
          }
        }
      }
    }

    // 单个专辑库包详情视图（展示动态专辑封面实时预览 + 联网探测 + 手动导入 MP4）
    if (selectedCategory == LibraryCategory.ALBUMS && selectedAlbum != null) {
      item {
        val alb = selectedAlbum
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 26.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
              )
              .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { selectedAlbumKey = null },
              modifier = Modifier.size(40.dp),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回专辑列表", tint = fg)
            }
            Spacer(Modifier.width(6.dp))
            Text("专辑库包详情", color = accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(112.dp).clip(RoundedCornerShape(22.dp))) {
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
              Text("专辑作者：${alb.albumArtist}", color = subFg, fontSize = 13.sp, maxLines = 1)
              val statusLabel =
                when {
                  !alb.animatedCoverPath.isNullOrBlank() -> "动态封面：已永久缓存至本地"
                  !alb.animatedCoverUrl.isNullOrBlank() -> "动态封面：在线流地址已记忆"
                  else -> "动态封面：暂未匹配（支持自动或手动探测）"
                }
              Text(statusLabel, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiquidGlassPillButton(
              text = "播放整张专辑",
              icon = Icons.Rounded.PlayArrow,
              isDarkTheme = isDarkTheme,
              highlighted = true,
              modifier = Modifier.weight(1f),
              onClick = {
                if (filteredTracks.isNotEmpty()) onPlayQueue(filteredTracks, 0)
              },
            )
            LiquidGlassPillButton(
              text = "探测动态封面",
              icon = Icons.Rounded.AutoAwesome,
              isDarkTheme = isDarkTheme,
              modifier = Modifier.weight(1f),
              onClick = { onRefreshAlbumAnimatedCover(alb) },
            )
          }

          LiquidGlassPillButton(
            text = "从本地导入动态封面视频 (.mp4) 并记住此专辑",
            icon = Icons.Rounded.VideoLibrary,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxWidth(),
            onClick = { mp4Picker.launch(arrayOf("video/mp4")) },
          )
        }
      }
    }

    // 艺人 / 流派 / 文件夹 / 播放列表 分组列表
    if (selectedCategory != LibraryCategory.ALL &&
      selectedCategory != LibraryCategory.ALBUMS &&
      selectedFilterValue == null
    ) {
      if (selectedCategory == LibraryCategory.PLAYLISTS && distinctTracks.isNotEmpty()) {
        item {
          LiquidGlassPillButton(
            text = "新建快捷混音播放列表",
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
              onCreatePlaylist("Aura 精选混音 #${playlists.size + 1}", distinctTracks.take(8).map { it.id })
            },
          )
        }
      }
      itemsIndexed(distinctBuckets, key = { idx, pair -> "${selectedCategory.name}_${idx}_${pair.first}" }) { _, (rawKey, count) ->
        val displayLabel =
          if (selectedCategory == LibraryCategory.FOLDERS) {
            runCatching { Uri.parse(rawKey).lastPathSegment ?: rawKey }.getOrDefault(rawKey)
          } else rawKey
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
              )
              .gelPress { selectedFilterValue = rawKey }
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(text = displayLabel, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
          if (count > 0) {
            Text(text = "$count 首", color = subFg, fontSize = 12.sp)
          }
        }
      }
    }

    if (selectedFilterValue != null) {
      item {
        val labelDisplay =
          if (selectedCategory == LibraryCategory.FOLDERS) {
            runCatching { Uri.parse(selectedFilterValue).lastPathSegment ?: selectedFilterValue }.getOrDefault(selectedFilterValue.orEmpty())
          } else selectedFilterValue.orEmpty()
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "${selectedCategory.label}：$labelDisplay",
            color = accent,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
          )
          LiquidGlassPillButton(
            text = "清除筛选",
            isDarkTheme = isDarkTheme,
            onClick = { selectedFilterValue = null },
          )
        }
      }
    }

    // 空状态引导
    if (distinctTracks.isEmpty()) {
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
          Text("曲库暂无本地歌曲", color = fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
          Text(
            "直接扫描本机音频库或选择特定音乐文件夹，支持 FLAC / ALAC / WAV / MP3 / CUE 无损格式直放。",
            color = subFg,
            fontSize = 13.sp,
          )
          LiquidGlassPillButton(
            text = "一键扫描本机音乐",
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
            text = "选择本地文件夹 (SAF)",
            icon = Icons.Rounded.CreateNewFolder,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxWidth(),
            onClick = { folderPicker.launch(null) },
          )
          LiquidGlassPillButton(
            text = "加载无损演示曲目",
            icon = Icons.Rounded.GraphicEq,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxWidth(),
            onClick = onSeedDemos,
          )
        }
      }
    } else if (selectedCategory == LibraryCategory.ALL && selectedFilterValue == null && searchQuery.isBlank()) {
      // 最近添加大封面双列网格
      item {
        Text(
          text = "最近入库",
          style = MaterialTheme.typography.titleLarge,
          color = fg,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      val recentGridPairs = distinctTracks.take(4).chunked(2)
      itemsIndexed(recentGridPairs, key = { idx, pair -> "recent_${idx}_${pair.first().id}" }) { _, pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEach { track ->
            val idx = distinctTracks.indexOf(track)
            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .gelPress { onPlayQueue(distinctTracks, idx) }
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
          text = "全部歌曲 (${filteredTracks.size})",
          style = MaterialTheme.typography.titleLarge,
          color = fg,
          modifier = Modifier.padding(top = 8.dp),
        )
      }
    }

    // 歌曲行列表
    if (selectedCategory == LibraryCategory.ALL ||
      selectedFilterValue != null ||
      selectedAlbumKey != null ||
      searchQuery.isNotBlank()
    ) {
      itemsIndexed(filteredTracks, key = { _, t -> "track_${t.id}" }) { idx, track ->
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
