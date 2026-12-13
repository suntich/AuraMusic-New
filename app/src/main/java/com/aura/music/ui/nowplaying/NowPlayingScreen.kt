package com.aura.music.ui.nowplaying

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.PlayerPlaybackState
import com.aura.audio.TransitionMode
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.liquidglass.GelProgressSlider
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.MeshGradientBackground
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.ui.AppleMusicLyricsView
import com.aura.lyrics.ui.LyricShareCardPreview
import com.aura.music.data.AlbumEntity
import com.aura.music.data.TrackEntity
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.TrackArtworkBox

enum class NowPlayingTab { COVER, LYRICS, QUEUE }

@Composable
fun NowPlayingScreen(
  playbackState: PlayerPlaybackState,
  activeAlbum: AlbumEntity?,
  activeLyrics: ParsedLyrics?,
  trackOffsetMs: Long,
  lyricConfig: LyricCustomizationConfig,
  meshPalette: AlbumMeshPalette,
  isDarkTheme: Boolean,
  allTracks: List<TrackEntity>,
  onDismiss: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekToMs: (Long) -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onCycleTransitionMode: () -> Unit,
  onAdjustLyricOffset: (Long) -> Unit,
  onResetLyricOffset: () -> Unit,
  onFetchLyricsWithLyrico: () -> Unit,
  onRefreshAnimatedCover: (AlbumEntity) -> Unit,
  onPlayQueueIndex: (Int) -> Unit,
) {
  var currentTab by remember { mutableStateOf(NowPlayingTab.COVER) }
  var showSignalPathSheet by remember { mutableStateOf(false) }
  var shareLines by remember { mutableStateOf<List<LyricLine>?>(null) }

  val track = playbackState.currentTrack
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.68f)
  val accent = MaterialTheme.colorScheme.primary
  val energyForMesh = if (lyricConfig.backgroundBreathingSync) playbackState.audioEnergy else 0.1f

  MeshGradientBackground(
    palette = meshPalette,
    audioEnergy = energyForMesh,
    isDarkTheme = isDarkTheme,
    modifier = Modifier.fillMaxSize(),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .widthIn(max = 560.dp)
          .align(Alignment.Center),
    ) {
      // 顶部收起按钮 + 实时 Auto Mix 状态胶囊 + 切歌模式开关
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(48.dp).testTag("now_playing_dismiss"),
        ) {
          Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = "最小化播放页",
            tint = fg,
            modifier = Modifier.size(30.dp),
          )
        }

        AnimatedVisibility(visible = playbackState.autoMixState.statusLabel != null) {
          Row(
            modifier =
              Modifier
                .liquidGlass(
                  style =
                    LiquidGlassStyle(
                      cornerRadius = 18.dp,
                      tintColor = accent.copy(alpha = 0.38f),
                      isDarkBehind = isDarkTheme,
                    )
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("automix_status_capsule"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              text = playbackState.autoMixState.statusLabel.orEmpty(),
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        LiquidGlassPillButton(
          text =
            when (playbackState.transitionMode) {
              TransitionMode.AUTO_MIX -> "Auto Mix"
              TransitionMode.FIXED_CROSSFADE -> "${playbackState.crossfadeSeconds}s 淡入"
              TransitionMode.GAPLESS_CUT -> "无缝直切"
            },
          icon = Icons.Rounded.AutoAwesome,
          isDarkTheme = isDarkTheme,
          highlighted = playbackState.transitionMode == TransitionMode.AUTO_MIX,
          modifier = Modifier.testTag("now_playing_transition_toggle"),
          onClick = onCycleTransitionMode,
        )
      }

      // 主舞台：动态专辑封面 / TTML 逐字歌词 / 播放队列
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (currentTab) {
          NowPlayingTab.COVER -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              val artScale by
                animateFloatAsState(
                  targetValue = if (playbackState.isPlaying) 1.0f else 0.88f,
                  animationSpec = spring(dampingRatio = 0.65f, stiffness = 320f),
                  label = "coverScale",
                )
              val shadowElev by
                animateDpAsState(
                  targetValue = if (playbackState.isPlaying) 28.dp else 8.dp,
                  animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f),
                  label = "coverShadow",
                )

              Box(
                modifier =
                  Modifier
                    .fillMaxWidth(0.84f * artScale)
                    .aspectRatio(1f)
                    .shadow(
                      elevation = shadowElev,
                      shape = RoundedCornerShape(28.dp),
                      ambientColor = meshPalette.primary,
                      spotColor = meshPalette.primary,
                    )
                    .clip(RoundedCornerShape(28.dp)),
              ) {
                AnimatedAlbumArtwork(
                  staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                  animatedCoverPath = activeAlbum?.animatedCoverPath,
                  animatedCoverUrl = activeAlbum?.animatedCoverUrl,
                  isPlaying = playbackState.isPlaying,
                  modifier = Modifier.fillMaxSize(),
                )
              }

              Spacer(Modifier.height(18.dp))

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                // 音频信号通路徽章
                Row(
                  modifier =
                    Modifier
                      .liquidGlass(
                        style =
                          LiquidGlassStyle(
                            cornerRadius = 18.dp,
                            tintColor = if (isDarkTheme) Color(0x88202432) else Color(0xCCFFFFFF),
                            isDarkBehind = isDarkTheme,
                          )
                      )
                      .gelPress { showSignalPathSheet = true }
                      .padding(horizontal = 12.dp, vertical = 7.dp)
                      .testTag("audio_signal_path_badge"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    Icons.Rounded.Verified,
                    contentDescription = "音频信号通路",
                    tint = if (playbackState.signalPath.isLosslessPath) Color(0xFF10B981) else accent,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(5.dp))
                  Text(
                    text =
                      if (track != null) {
                        "${track.codecName} ${track.bitDepth}b/${track.sampleRateHz / 1000}k · 通路"
                      } else {
                        "音频信号通路"
                      },
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                  )
                }

                // 动态封面状态与手动探测按钮
                val motionLabel =
                  when {
                    !activeAlbum?.animatedCoverPath.isNullOrBlank() -> "动态封面已缓存"
                    !activeAlbum?.animatedCoverUrl.isNullOrBlank() -> "动态封面实时流"
                    else -> "检测动态封面"
                  }
                Row(
                  modifier =
                    Modifier
                      .liquidGlass(
                        style =
                          LiquidGlassStyle(
                            cornerRadius = 18.dp,
                            tintColor = if (isDarkTheme) Color(0x88202432) else Color(0xCCFFFFFF),
                            isDarkBehind = isDarkTheme,
                          )
                      )
                      .gelPress {
                        activeAlbum?.let { onRefreshAnimatedCover(it) }
                      }
                      .padding(horizontal = 12.dp, vertical = 7.dp)
                      .testTag("now_playing_animated_badge"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    Icons.Rounded.MotionPhotosAuto,
                    contentDescription = motionLabel,
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(5.dp))
                  Text(text = motionLabel, style = MaterialTheme.typography.labelMedium, color = fg)
                }
              }
            }
          }

          NowPlayingTab.LYRICS -> {
            AppleMusicLyricsView(
              lyrics = activeLyrics,
              currentPositionMs = playbackState.positionMs,
              trackOffsetMs = trackOffsetMs,
              config = lyricConfig,
              isDarkTheme = isDarkTheme,
              trackTitle = track?.title ?: "未选择曲目",
              trackArtist = track?.artist ?: "",
              onSeekToMs = onSeekToMs,
              onAdjustOffsetMs = onAdjustLyricOffset,
              onResetOffsetMs = onResetLyricOffset,
              onFetchWithLyrico = onFetchLyricsWithLyrico,
              onShareSelectedLyrics = { lines -> shareLines = lines },
            )
          }

          NowPlayingTab.QUEUE -> {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              itemsIndexed(playbackState.queue) { idx, qTrack ->
                val isCur = idx == playbackState.currentIndex
                val qTint =
                  if (isCur) accent.copy(alpha = 0.28f)
                  else if (isDarkTheme) Color(0x881A1E2B) else Color(0xCCFFFFFF)
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .liquidGlass(
                        style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = qTint, isDarkBehind = isDarkTheme)
                      )
                      .gelPress { onPlayQueueIndex(idx) }
                      .padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  TrackArtworkBox(
                    coverPath = qTrack.coverPath,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                  )
                  Spacer(Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      qTrack.title,
                      color = if (isCur) accent else fg,
                      fontWeight = FontWeight.SemiBold,
                      fontSize = 14.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      qTrack.artist,
                      color = subFg,
                      fontSize = 12.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 曲目信息 + 果冻进度条 + 播控 + 底部切换胶囊
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(
          text = track?.title ?: "请选择本地歌曲",
          color = fg,
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = track?.let { "${it.artist} — ${it.album}" } ?: "AuraMusic 无损直放引擎",
          color = subFg,
          fontSize = 14.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(6.dp))

        val dur = playbackState.durationMs.coerceAtLeast(1L)
        val prog = (playbackState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        GelProgressSlider(
          progress = prog,
          onSeek = { ratio -> onSeekToMs((ratio * dur).toLong()) },
          activeColor = fg,
          trackColor = fg.copy(alpha = 0.22f),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(formatDurationMs(playbackState.positionMs), style = MaterialTheme.typography.labelMedium, color = subFg)
          Text(formatDurationMs(playbackState.durationMs), style = MaterialTheme.typography.labelMedium, color = subFg)
        }

        Spacer(Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier.size(56.dp).testTag("now_playing_prev"),
          ) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一曲", tint = fg, modifier = Modifier.size(36.dp))
          }

          Box(
            modifier =
              Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(fg.copy(alpha = 0.16f))
                .gelPress(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playbackState.isPlaying) "暂停" else "播放",
              tint = fg,
              modifier = Modifier.size(40.dp),
            )
          }

          IconButton(
            onClick = onSkipNext,
            modifier = Modifier.size(56.dp).testTag("now_playing_next"),
          ) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "下一曲", tint = fg, modifier = Modifier.size(36.dp))
          }
        }

        Spacer(Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          LiquidGlassPillButton(
            text = "封面",
            icon = Icons.Rounded.Album,
            isDarkTheme = isDarkTheme,
            highlighted = currentTab == NowPlayingTab.COVER,
            modifier = Modifier.testTag("tab_cover"),
            onClick = { currentTab = NowPlayingTab.COVER },
          )
          LiquidGlassPillButton(
            text = "歌词",
            icon = Icons.Rounded.Lyrics,
            isDarkTheme = isDarkTheme,
            highlighted = currentTab == NowPlayingTab.LYRICS,
            modifier = Modifier.testTag("tab_lyrics"),
            onClick = { currentTab = NowPlayingTab.LYRICS },
          )
          LiquidGlassPillButton(
            text = "队列",
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            isDarkTheme = isDarkTheme,
            highlighted = currentTab == NowPlayingTab.QUEUE,
            modifier = Modifier.testTag("tab_queue"),
            onClick = { currentTab = NowPlayingTab.QUEUE },
          )
        }
      }
    }
  }

  if (showSignalPathSheet) {
    AudioSignalPathSheet(
      signalPath = playbackState.signalPath,
      isDarkTheme = isDarkTheme,
      onDismiss = { showSignalPathSheet = false },
    )
  }

  if (shareLines != null) {
    AlertDialog(
      onDismissRequest = { shareLines = null },
      title = { Text("歌词分享卡片") },
      text = {
        LyricShareCardPreview(
          selectedLines = shareLines.orEmpty(),
          trackTitle = track?.title ?: "",
          trackArtist = track?.artist ?: "",
          isDarkTheme = isDarkTheme,
        )
      },
      confirmButton = {
        TextButton(onClick = { shareLines = null }) { Text("完成") }
      },
    )
  }
}

private fun formatDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val m = totalSec / 60L
  val s = totalSec % 60L
  return "%d:%02d".format(m, s)
}
