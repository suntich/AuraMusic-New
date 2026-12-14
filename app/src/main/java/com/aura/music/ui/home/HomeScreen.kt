package com.aura.music.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aura.audio.PlayerPlaybackState
import com.aura.automix.CamelotWheel
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.gelPress
import com.aura.music.data.AlbumEntity
import com.aura.music.data.TrackEntity
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.HairlineDivider
import com.aura.music.ui.components.InsetGroupedSection
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
  tracks: List<TrackEntity>,
  albums: List<AlbumEntity>,
  features: Map<String, TrackAudioFeatures>,
  playbackState: PlayerPlaybackState,
  activeAlbum: AlbumEntity?,
  meshPalette: AlbumMeshPalette,
  isDarkTheme: Boolean,
  isScanning: Boolean,
  scanDetail: String,
  listState: LazyListState,
  onPlayQueue: (List<TrackEntity>, Int) -> Unit,
  onTogglePlayPause: () -> Unit,
  onOpenNowPlaying: () -> Unit,
  onScanMediaStore: () -> Unit,
  onAddFolder: (Uri) -> Unit,
  onSeedDemos: () -> Unit,
  onOpenAlbumInLibrary: (String) -> Unit,
  onRunAnalysis: () -> Unit,
) {
  val context = LocalContext.current
  val s = LocalAuraStrings.current
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val accent = MaterialTheme.colorScheme.primary
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)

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

  fun triggerMediaStoreScan() {
    val granted =
      ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
    if (granted) {
      onScanMediaStore()
    } else {
      permissionLauncher.launch(audioPermission)
    }
  }

  val distinctTracks = remember(tracks) { tracks.distinctBy { it.id } }

  val harmonicMixQueue =
    remember(distinctTracks, features) {
      if (distinctTracks.size <= 1) distinctTracks
      else {
        val remaining = distinctTracks.toMutableList()
        val ordered = mutableListOf(remaining.removeAt(0))
        while (remaining.isNotEmpty() && ordered.size < 20) {
          val prev = ordered.last()
          val prevFeat = features[prev.id]
          val next =
            remaining.minByOrNull { cand ->
              val candFeat = features[cand.id]
              if (prevFeat == null || candFeat == null) 100.0
              else {
                val bpmDiff = abs(prevFeat.bpm - candFeat.bpm)
                val keyBonus =
                  if (CamelotWheel.isHarmonicCompatible(prevFeat.camelotKey, candFeat.camelotKey)) 0.0 else 25.0
                bpmDiff + keyBonus
              }
            } ?: remaining.first()
          remaining.remove(next)
          ordered.add(next)
        }
        ordered
      }
    }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("home_lazy_column"),
    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 195.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 顶部品牌标题 + 专辑提取配色色板指示器
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(text = "AuraMusic", style = MaterialTheme.typography.displaySmall, color = fg)
          Text(
            text = s.homeSubtitle,
            color = subFg,
            fontSize = 12.sp,
          )
        }
        // 展示从当前专辑封面提取的四色主题色块
        Row(
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (isDarkTheme) Color(0xCC141722) else Color(0xECFFFFFF))
              .border(0.6.dp, fg.copy(alpha = 0.08f), CircleShape)
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          listOf(meshPalette.primary, meshPalette.secondary, meshPalette.tertiary, meshPalette.quaternary).forEach { c ->
            Box(
              modifier = Modifier.size(9.dp).clip(CircleShape).background(c)
            )
          }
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

    // 正在播放 / 专辑直放主卡片（SwiftUI 风格柔和微渐变卡片）
    item {
      val cur = playbackState.currentTrack
      val featuredTrack = distinctTracks.firstOrNull()
      val cardFg = fg

      InsetGroupedSection(
        isDarkTheme = isDarkTheme,
        cornerRadius = 26.dp,
        modifier =
          Modifier
            .gelPress {
              when {
                cur != null -> onOpenNowPlaying()
                distinctTracks.isNotEmpty() -> {
                  onPlayQueue(distinctTracks, 0)
                  onOpenNowPlaying()
                }
              }
            }
            .testTag("home_hero_card"),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(
                  listOf(
                    meshPalette.primary.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                    meshPalette.secondary.copy(alpha = if (isDarkTheme) 0.10f else 0.06f),
                    Color.Transparent,
                  )
                )
              )
              .padding(16.dp),
        ) {
        if (cur != null) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(86.dp).clip(RoundedCornerShape(20.dp))) {
              AnimatedAlbumArtwork(
                staticCoverPath = activeAlbum?.staticCoverPath ?: cur.coverPath,
                animatedCoverPath = activeAlbum?.animatedCoverPath,
                animatedCoverUrl = activeAlbum?.animatedCoverUrl,
                isPlaying = playbackState.isPlaying,
                modifier = Modifier.fillMaxSize(),
              )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = if (playbackState.isPlaying) s.nowPlayingBadge else s.pausedBadge,
                  color = accent,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                )
                if (!activeAlbum?.animatedCoverPath.isNullOrBlank() || !activeAlbum?.animatedCoverUrl.isNullOrBlank()) {
                  Text(
                    text = if (!activeAlbum?.animatedCoverPath.isNullOrBlank()) s.animatedCachedTag else s.animatedStreamTag,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
              Text(
                text = cur.title,
                color = cardFg,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${cur.artist} · ${cur.album}",
                color = cardFg.copy(alpha = 0.72f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${cur.codecName} ${cur.bitDepth}-bit/${cur.sampleRateHz / 1000}kHz",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
              )
            }
            Spacer(Modifier.width(8.dp))
            Box(
              modifier =
                Modifier
                  .size(50.dp)
                  .clip(CircleShape)
                  .background(accent)
                  .gelPress(onClick = onTogglePlayPause),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playbackState.isPlaying) s.pausedBadge else s.nowPlayingBadge,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(28.dp),
              )
            }
          }
        } else if (featuredTrack != null) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            TrackArtworkBox(
              coverPath = featuredTrack.coverPath,
              modifier = Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(s.oneTapPlayLocal, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              Text(
                featuredTrack.title,
                color = cardFg,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                "${featuredTrack.artist} · ${s.playlistTracksCount(distinctTracks.size)}",
                color = cardFg.copy(alpha = 0.72f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Box(
              modifier =
                Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(accent)
                  .gelPress {
                    onPlayQueue(distinctTracks, 0)
                    onOpenNowPlaying()
                  },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = s.oneTapPlayLocal,
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
              Spacer(Modifier.width(10.dp))
              Column {
                Text(s.scanLocalMusicTitle, color = cardFg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                  s.scanLocalMusicDesc,
                  color = cardFg.copy(alpha = 0.72f),
                  fontSize = 12.sp,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              LiquidGlassPillButton(
                text = s.scanLocalBtn,
                icon = Icons.Rounded.Refresh,
                isDarkTheme = isDarkTheme,
                highlighted = true,
                modifier = Modifier.weight(1f).testTag("home_scan_mediastore"),
                onClick = { triggerMediaStoreScan() },
              )
              LiquidGlassPillButton(
                text = s.chooseFolderBtn,
                icon = Icons.Rounded.CreateNewFolder,
                isDarkTheme = isDarkTheme,
                modifier = Modifier.weight(1f),
                onClick = { folderPicker.launch(null) },
              )
            }
            LiquidGlassPillButton(
              text = s.seedDemoBtn,
              icon = Icons.Rounded.GraphicEq,
              isDarkTheme = isDarkTheme,
              modifier = Modifier.fillMaxWidth().testTag("home_seed_demos"),
              onClick = onSeedDemos,
            )
          }
        }
        }
      }
    }

    // 快速动作栏（已有曲库时也方便随时刷新扫描）
    if (distinctTracks.isNotEmpty()) {
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiquidGlassPillButton(
            text = s.harmonicAutoMixBtn,
            icon = Icons.Rounded.GraphicEq,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.weight(1f).testTag("home_start_automix"),
            onClick = {
              if (harmonicMixQueue.isNotEmpty()) {
                onPlayQueue(harmonicMixQueue, 0)
                onOpenNowPlaying()
              }
            },
          )
          LiquidGlassPillButton(
            text = s.scanNewTracksBtn,
            icon = Icons.Rounded.FolderOpen,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f),
            onClick = { triggerMediaStoreScan() },
          )
        }
      }
    }

    // 专辑库包横向精选（Apple Music 极简编辑风封面陈列）
    if (albums.isNotEmpty()) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(s.albumPackagesCount(albums.size), style = MaterialTheme.typography.titleLarge, color = fg)
          Text(
            text = s.animatedCoversCachedCount(albums.count { !it.animatedCoverPath.isNullOrBlank() }),
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
          items(albums.take(15), key = { it.albumKey }) { album ->
            val hasCachedMotion = !album.animatedCoverPath.isNullOrBlank()
            val hasStreamMotion = !album.animatedCoverUrl.isNullOrBlank()
            Column(
              modifier =
                Modifier
                  .width(144.dp)
                  .gelPress(pressedScale = 0.96f) { onOpenAlbumInLibrary(album.albumKey) }
                  .testTag("home_album_card_${album.albumKey}"),
            ) {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(10.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .border(0.5.dp, fg.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
              ) {
                TrackArtworkBox(coverPath = album.staticCoverPath, modifier = Modifier.fillMaxSize())
                if (hasCachedMotion || hasStreamMotion) {
                  Row(
                    modifier =
                      Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.90f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      Icons.Rounded.MotionPhotosAuto,
                      contentDescription = s.animatedBadge,
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(11.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                      text = if (hasCachedMotion) s.cachedBadge else s.animatedBadge,
                      color = MaterialTheme.colorScheme.onPrimary,
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
              Spacer(Modifier.height(8.dp))
              Text(
                text = album.albumName,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = album.albumArtist,
                color = subFg,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    // AI Auto Mix 推荐队列 + 最近添加曲目（InsetGroupedSection 单组列表 + 0.5dp 发丝分隔线）
    if (distinctTracks.isNotEmpty()) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(s.playLocalTracksHeading, style = MaterialTheme.typography.titleLarge, color = fg)
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.14f))
                .gelPress(onClick = onRunAnalysis)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(s.analyzeBpmKeyBtn, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      item {
        val visibleTracks = remember(distinctTracks) { distinctTracks.take(25) }
        InsetGroupedSection(isDarkTheme = isDarkTheme, cornerRadius = 22.dp) {
          visibleTracks.forEachIndexed { idx, track ->
            val isActive = track.id == playbackState.currentTrack?.id
            val feat = features[track.id]
            val specLabel =
              feat?.let { "${it.bpm.roundToInt()} BPM" }
                ?: "${track.codecName} ${track.bitDepth}b"

            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .then(
                    if (isActive) Modifier.background(accent.copy(alpha = if (isDarkTheme) 0.18f else 0.10f))
                    else Modifier
                  )
                  .gelPress(pressedScale = 0.985f) { onPlayQueue(distinctTracks, idx) }
                  .padding(horizontal = 14.dp, vertical = 10.dp)
                  .testTag("home_track_${track.id}"),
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
                  fontSize = 14.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                  text = "${track.artist} · ${track.album}",
                  color = subFg,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(Modifier.width(8.dp))
              Text(
                text = specLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) accent else subFg,
              )
            }
            if (idx < visibleTracks.lastIndex) {
              HairlineDivider(fg = fg, startPadding = 74.dp)
            }
          }
        }
      }
    }
  }
}
