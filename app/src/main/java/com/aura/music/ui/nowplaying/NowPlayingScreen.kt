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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import com.aura.audio.RepeatMode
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
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.PluginCandidateMatch

enum class NowPlayingTab { COVER, LYRICS, QUEUE }

/**
 * iOS 27 (iOS 26+) Apple Music 1:1 Now Playing Screen:
 * - Top drag grabber handle
 * - Uninterrupted animated album artwork stage with Apple Music spring scale
 * - Title / Artist + circular Favorite + circular `•••` More Options menu
 * - Sticky mini header when switching to Lyrics or Playing Next Queue
 * - Clean scrubber with elapsed / lossless badge / remaining (-m:ss)
 * - 3-button transport (`Prev | Play/Pause | Next`) + 4-icon Apple Music utility dock (`Lyrics | Translate | AudioPath | Queue`)
 */
@Composable
fun NowPlayingScreen(
  playbackState: PlayerPlaybackState,
  activeAlbum: AlbumEntity?,
  activeLyrics: ParsedLyrics?,
  trackOffsetMs: Long,
  isCurrentTrackFavorite: Boolean,
  isTranslatingLyrics: Boolean,
  coverStyle: HalcyonCoverStyle,
  lyricConfig: LyricCustomizationConfig,
  meshPalette: AlbumMeshPalette,
  isDarkTheme: Boolean,
  plugins: List<InstalledLyricoPlugin>,
  manualSearchResults: List<PluginCandidateMatch>,
  isSearchingManualLyrics: Boolean,
  sleepTimerRemainingMs: Long?,
  sleepAtEndOfTrack: Boolean,
  onDismiss: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekToMs: (Long) -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  onToggleFavorite: (String) -> Unit,
  onToggleCoverStyle: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onCycleTransitionMode: () -> Unit,
  onAdjustLyricOffset: (Long) -> Unit,
  onResetLyricOffset: () -> Unit,
  onFetchLyricsWithLyrico: () -> Unit,
  onSearchLyricsManually: (title: String, artist: String, album: String, onlyPluginId: String?) -> Unit,
  onApplyManualLyricCandidate: (PluginCandidateMatch, persistToLibrary: Boolean) -> Unit,
  onTranslateOrToggleLyrics: () -> Unit,
  onRefreshAnimatedCover: (AlbumEntity) -> Unit,
  onPlayQueueIndex: (Int) -> Unit,
  onStartSleepTimerMinutes: (Int) -> Unit,
  onSleepAtEndOfTrack: () -> Unit,
  onCancelSleepTimer: () -> Unit,
  onOpenAiSettings: () -> Unit,
  onOpenAlbumInLibrary: (String) -> Unit,
) {
  val s = LocalAuraStrings.current
  var currentTab by remember { mutableStateOf(NowPlayingTab.COVER) }
  var showMoreMenuSheet by remember { mutableStateOf(false) }
  var showSignalPathSheet by remember { mutableStateOf(false) }
  var showManualSearchSheet by remember { mutableStateOf(false) }
  var showSleepTimerSheet by remember { mutableStateOf(false) }
  var shareLines by remember { mutableStateOf<List<LyricLine>?>(null) }

  val track = playbackState.currentTrack
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.68f)
  val accent = MaterialTheme.colorScheme.primary
  val pillSurface = fg.copy(alpha = if (isDarkTheme) 0.14f else 0.09f)
  val energyForMesh = if (lyricConfig.backgroundBreathingSync) playbackState.audioEnergy else 0.1f

  val hasTranslations = remember(activeLyrics) {
    activeLyrics?.lines?.any { !it.translation.isNullOrBlank() } == true
  }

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
          .padding(horizontal = 24.dp)
          .widthIn(max = 560.dp)
          .align(Alignment.Center),
    ) {
      // Apple Music Top Grabber Handle (48dp touch area -> tap to dismiss)
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(36.dp)
            .gelPress(onClick = onDismiss)
            .testTag("now_playing_dismiss"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier
              .width(40.dp)
              .height(5.dp)
              .clip(CircleShape)
              .background(fg.copy(alpha = 0.34f)),
        )
      }

      // Apple Music Sticky Mini Header in Lyrics / Queue view
      AnimatedVisibility(visible = currentTab != NowPlayingTab.COVER && track != null) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(top = 2.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkBox(
            coverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
            modifier =
              Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(10.dp))
                .gelPress { currentTab = NowPlayingTab.COVER },
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = track?.title.orEmpty(),
              color = fg,
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = track?.artist.orEmpty(),
              color = subFg,
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          CircleActionChip(
            onClick = { track?.id?.let(onToggleFavorite) },
            bgColor = pillSurface,
            modifier = Modifier.testTag("sticky_favorite_btn"),
          ) {
            Icon(
              imageVector = if (isCurrentTrackFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              contentDescription = null,
              tint = if (isCurrentTrackFavorite) Color(0xFFFF375F) else fg,
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(Modifier.width(8.dp))
          CircleActionChip(
            onClick = { showMoreMenuSheet = true },
            bgColor = pillSurface,
            modifier = Modifier.testTag("sticky_more_btn"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreHoriz,
              contentDescription = s.moreOptionsTitle,
              tint = fg,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Main Stage: Artwork | AMLL Lyrics | Playing Next Queue
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (currentTab) {
          NowPlayingTab.COVER -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              val baseFraction = if (coverStyle == HalcyonCoverStyle.IMMERSIVE_LARGE) 0.96f else 0.84f
              val cornerRad = if (coverStyle == HalcyonCoverStyle.IMMERSIVE_LARGE) 18.dp else 24.dp
              val artScale by
                animateFloatAsState(
                  targetValue = if (playbackState.isPlaying) 1.0f else 0.84f,
                  animationSpec = spring(dampingRatio = 0.65f, stiffness = 300f),
                  label = "amCoverScale",
                )
              val shadowElev by
                animateDpAsState(
                  targetValue = if (playbackState.isPlaying) 28.dp else 6.dp,
                  animationSpec = spring(dampingRatio = 0.72f, stiffness = 280f),
                  label = "amCoverShadow",
                )

              Box(
                modifier =
                  Modifier
                    .fillMaxWidth((baseFraction * artScale).coerceIn(0.4f, 1f))
                    .aspectRatio(1f)
                    .shadow(
                      elevation = shadowElev,
                      shape = RoundedCornerShape(cornerRad),
                      ambientColor = meshPalette.primary,
                      spotColor = meshPalette.primary,
                    )
                    .clip(RoundedCornerShape(cornerRad)),
              ) {
                AnimatedAlbumArtwork(
                  staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                  animatedCoverPath = activeAlbum?.animatedCoverPath,
                  animatedCoverUrl = activeAlbum?.animatedCoverUrl,
                  isPlaying = playbackState.isPlaying,
                  modifier = Modifier.fillMaxSize(),
                )
              }

              // Subtle Apple Music status indicators (AutoMix / Animated Motion / Sleep)
              if (playbackState.autoMixState.statusLabel != null || !activeAlbum?.animatedCoverPath.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (playbackState.autoMixState.statusLabel != null) {
                    Row(
                      modifier =
                        Modifier
                          .clip(CircleShape)
                          .background(accent.copy(alpha = 0.22f))
                          .padding(horizontal = 10.dp, vertical = 4.dp)
                          .testTag("automix_status_capsule"),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
                      Spacer(Modifier.width(4.dp))
                      Text(
                        text = playbackState.autoMixState.statusLabel.orEmpty(),
                        color = fg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                  if (!activeAlbum?.animatedCoverPath.isNullOrBlank()) {
                    Row(
                      modifier =
                        Modifier
                          .clip(CircleShape)
                          .background(pillSurface)
                          .padding(horizontal = 10.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(Icons.Rounded.MotionPhotosAuto, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                      Spacer(Modifier.width(4.dp))
                      Text(s.animatedCachedTag.removePrefix("· "), color = subFg, fontSize = 11.sp)
                    }
                  }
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
              trackTitle = track?.title ?: s.selectTrackTitle,
              trackArtist = track?.artist ?: "",
              onSeekToMs = onSeekToMs,
              onAdjustOffsetMs = onAdjustLyricOffset,
              onResetOffsetMs = onResetLyricOffset,
              onFetchWithLyrico = onFetchLyricsWithLyrico,
              onManualSearchLyrics = { showManualSearchSheet = true },
              onShareSelectedLyrics = { lines -> shareLines = lines },
            )
          }

          NowPlayingTab.QUEUE -> {
            Column(modifier = Modifier.fillMaxSize()) {
              // Apple Music Queue Controls Row: Playing Next + Shuffle / Repeat / AutoMix
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = s.playingNextHeader,
                  color = fg,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  CircleActionChip(
                    onClick = onToggleShuffle,
                    bgColor = if (playbackState.isShuffleEnabled) accent.copy(alpha = 0.28f) else pillSurface,
                    modifier = Modifier.testTag("now_playing_shuffle"),
                  ) {
                    Icon(
                      Icons.Rounded.Shuffle,
                      contentDescription = s.shuffleLabel,
                      tint = if (playbackState.isShuffleEnabled) accent else fg,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  CircleActionChip(
                    onClick = onCycleRepeatMode,
                    bgColor = if (playbackState.repeatMode != RepeatMode.OFF) accent.copy(alpha = 0.28f) else pillSurface,
                    modifier = Modifier.testTag("now_playing_repeat"),
                  ) {
                    Icon(
                      imageVector = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                      contentDescription = s.repeatLabel,
                      tint = if (playbackState.repeatMode != RepeatMode.OFF) accent else fg,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  CircleActionChip(
                    onClick = onCycleTransitionMode,
                    bgColor = if (playbackState.transitionMode == TransitionMode.AUTO_MIX) accent.copy(alpha = 0.28f) else pillSurface,
                    modifier = Modifier.testTag("now_playing_transition_toggle"),
                  ) {
                    Icon(
                      Icons.Rounded.AutoAwesome,
                      contentDescription = s.transitionModeMenu,
                      tint = if (playbackState.transitionMode == TransitionMode.AUTO_MIX) accent else fg,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }

              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                itemsIndexed(playbackState.queue) { idx, qTrack ->
                  val isCur = idx == playbackState.currentIndex
                  val qTint =
                    if (isCur) accent.copy(alpha = 0.28f)
                    else if (isDarkTheme) Color(0x661A1E2B) else Color(0xB8FFFFFF)
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                          style = LiquidGlassStyle(cornerRadius = 16.dp, tintColor = qTint, isDarkBehind = isDarkTheme)
                        )
                        .gelPress { onPlayQueueIndex(idx) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    TrackArtworkBox(
                      coverPath = qTrack.coverPath,
                      modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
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
      }

      // Bottom Section: Track Title/Artist + Favorite + ••• (on COVER tab) + Scrubber + Transport + 4-icon Apple Music Bar
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        if (currentTab == NowPlayingTab.COVER) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = track?.title ?: s.selectTrackTitle,
                color = fg,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = track?.let { "${it.artist} — ${it.album}" } ?: "AuraMusic",
                color = subFg,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (track != null) {
              Spacer(Modifier.width(10.dp))
              CircleActionChip(
                onClick = { onToggleFavorite(track.id) },
                bgColor = pillSurface,
                modifier = Modifier.testTag("cover_favorite_btn"),
              ) {
                Icon(
                  imageVector = if (isCurrentTrackFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                  contentDescription = null,
                  tint = if (isCurrentTrackFavorite) Color(0xFFFF375F) else fg,
                  modifier = Modifier.size(19.dp),
                )
              }
              Spacer(Modifier.width(8.dp))
              CircleActionChip(
                onClick = { showMoreMenuSheet = true },
                bgColor = pillSurface,
                modifier = Modifier.testTag("now_playing_more_btn"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.MoreHoriz,
                  contentDescription = s.moreOptionsTitle,
                  tint = fg,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
          }
          Spacer(Modifier.height(10.dp))
        }

        // Apple Music Scrubber Bar
        val dur = playbackState.durationMs.coerceAtLeast(1L)
        val prog = (playbackState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        val remainingMs = (dur - playbackState.positionMs).coerceAtLeast(0L)

        GelProgressSlider(
          progress = prog,
          onSeek = { ratio -> onSeekToMs((ratio * dur).toLong()) },
          activeColor = fg,
          trackColor = fg.copy(alpha = 0.24f),
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = formatDurationMs(playbackState.positionMs),
            style = MaterialTheme.typography.labelMedium,
            color = subFg,
          )

          // Centered Lossless Micro Pill (Apple Music "Lossless" pill between timestamps)
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(pillSurface)
                .gelPress { showSignalPathSheet = true }
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("audio_signal_path_badge"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Rounded.Verified,
              contentDescription = null,
              tint = if (playbackState.signalPath.isLosslessPath) Color(0xFF10B981) else accent,
              modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text =
                if (track != null) "${track.codecName} ${track.bitDepth}b/${track.sampleRateHz / 1000}k"
                else s.losslessBadge,
              color = fg.copy(alpha = 0.85f),
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }

          Text(
            text = "-${formatDurationMs(remainingMs)}",
            style = MaterialTheme.typography.labelMedium,
            color = subFg,
          )
        }

        Spacer(Modifier.height(14.dp))

        // Clean Apple Music 3-Button Main Transport
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier.size(60.dp).testTag("now_playing_prev"),
          ) {
            Icon(
              Icons.Rounded.SkipPrevious,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(42.dp),
            )
          }

          Box(
            modifier =
              Modifier
                .size(72.dp)
                .clip(CircleShape)
                .gelPress(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(52.dp),
            )
          }

          IconButton(
            onClick = onSkipNext,
            modifier = Modifier.size(60.dp).testTag("now_playing_next"),
          ) {
            Icon(
              Icons.Rounded.SkipNext,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(42.dp),
            )
          }
        }

        Spacer(Modifier.height(14.dp))

        // Apple Music iOS 27 4-Icon Bottom Utility Dock:
        // [ Lyrics | Translate (iOS 27 译词按钮) | Audio Signal & AutoMix | Playing Next Queue ]
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceAround,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BottomUtilityIconButton(
            active = currentTab == NowPlayingTab.LYRICS,
            activeBg = fg,
            activeTint = if (isDarkTheme) Color.Black else Color.White,
            inactiveTint = fg.copy(alpha = 0.72f),
            testTag = "tab_lyrics",
            onClick = {
              currentTab = if (currentTab == NowPlayingTab.LYRICS) NowPlayingTab.COVER else NowPlayingTab.LYRICS
            },
          ) { tint ->
            Icon(Icons.Rounded.Lyrics, contentDescription = s.lyricsTabLabel, tint = tint, modifier = Modifier.size(22.dp))
          }

          // iOS 27 Apple Music Translate Button
          val translateActive = (hasTranslations && lyricConfig.showTranslation) || isTranslatingLyrics
          BottomUtilityIconButton(
            active = translateActive,
            activeBg = fg,
            activeTint = if (isDarkTheme) Color.Black else Color.White,
            inactiveTint = fg.copy(alpha = 0.72f),
            testTag = "now_playing_translate_btn",
            onClick = {
              if (!isTranslatingLyrics) {
                currentTab = NowPlayingTab.LYRICS
                onTranslateOrToggleLyrics()
              }
            },
          ) { tint ->
            if (isTranslatingLyrics) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = tint,
              )
            } else {
              Icon(Icons.Rounded.Translate, contentDescription = s.translateLyricsAction, tint = tint, modifier = Modifier.size(22.dp))
            }
          }

          BottomUtilityIconButton(
            active = playbackState.transitionMode == TransitionMode.AUTO_MIX,
            activeBg = accent.copy(alpha = 0.30f),
            activeTint = fg,
            inactiveTint = fg.copy(alpha = 0.72f),
            testTag = "now_playing_audio_path_btn",
            onClick = { showSignalPathSheet = true },
          ) { tint ->
            Icon(Icons.Rounded.GraphicEq, contentDescription = s.audioPathTabLabel, tint = tint, modifier = Modifier.size(22.dp))
          }

          BottomUtilityIconButton(
            active = currentTab == NowPlayingTab.QUEUE,
            activeBg = fg,
            activeTint = if (isDarkTheme) Color.Black else Color.White,
            inactiveTint = fg.copy(alpha = 0.72f),
            testTag = "tab_queue",
            onClick = {
              currentTab = if (currentTab == NowPlayingTab.QUEUE) NowPlayingTab.COVER else NowPlayingTab.QUEUE
            },
          ) { tint ->
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = s.queueTabLabel, tint = tint, modifier = Modifier.size(22.dp))
          }
        }
      }
    }
  }

  if (showMoreMenuSheet && track != null) {
    NowPlayingMoreMenuSheet(
      trackTitle = track.title,
      trackArtist = track.artist,
      trackAlbum = track.album,
      coverPath = activeAlbum?.staticCoverPath ?: track.coverPath,
      isFavorite = isCurrentTrackFavorite,
      isShuffleEnabled = playbackState.isShuffleEnabled,
      repeatMode = playbackState.repeatMode,
      transitionMode = playbackState.transitionMode,
      crossfadeSeconds = playbackState.crossfadeSeconds,
      coverStyle = coverStyle,
      playbackSpeed = playbackState.playbackSpeed,
      hasAlbum = activeAlbum != null || track.albumKey.isNotBlank(),
      isDarkTheme = isDarkTheme,
      onToggleFavorite = { onToggleFavorite(track.id) },
      onToggleShuffle = onToggleShuffle,
      onCycleRepeat = onCycleRepeatMode,
      onCycleTransition = onCycleTransitionMode,
      onToggleCoverStyle = onToggleCoverStyle,
      onOpenManualLyricSearch = { showManualSearchSheet = true },
      onRefreshAnimatedCover = { activeAlbum?.let(onRefreshAnimatedCover) },
      onOpenSleepTimer = { showSleepTimerSheet = true },
      onOpenSignalPath = { showSignalPathSheet = true },
      onOpenAiSettings = {
        onDismiss()
        onOpenAiSettings()
      },
      onOpenAlbum = {
        val key = activeAlbum?.albumKey ?: track.albumKey
        if (key.isNotBlank()) {
          onDismiss()
          onOpenAlbumInLibrary(key)
        }
      },
      onDismiss = { showMoreMenuSheet = false },
    )
  }

  if (showSignalPathSheet) {
    AudioSignalPathSheet(
      signalPath = playbackState.signalPath,
      playbackSpeed = playbackState.playbackSpeed,
      isDarkTheme = isDarkTheme,
      onSetPlaybackSpeed = onSetPlaybackSpeed,
      onDismiss = { showSignalPathSheet = false },
    )
  }

  if (showManualSearchSheet && track != null) {
    ManualLyricSearchSheet(
      initialTitle = track.title,
      initialArtist = track.artist,
      initialAlbum = track.album,
      plugins = plugins,
      candidates = manualSearchResults,
      isSearching = isSearchingManualLyrics,
      isDarkTheme = isDarkTheme,
      onSearch = onSearchLyricsManually,
      onApplyCandidate = onApplyManualLyricCandidate,
      onDismiss = { showManualSearchSheet = false },
    )
  }

  if (showSleepTimerSheet) {
    SleepTimerSheet(
      remainingMs = sleepTimerRemainingMs,
      sleepAtEndOfTrack = sleepAtEndOfTrack,
      isDarkTheme = isDarkTheme,
      onStartMinutes = onStartSleepTimerMinutes,
      onSleepEndOfTrack = onSleepAtEndOfTrack,
      onCancel = onCancelSleepTimer,
      onDismiss = { showSleepTimerSheet = false },
    )
  }

  if (shareLines != null) {
    AlertDialog(
      onDismissRequest = { shareLines = null },
      title = { Text("Lyric Card") },
      text = {
        LyricShareCardPreview(
          selectedLines = shareLines.orEmpty(),
          trackTitle = track?.title ?: "",
          trackArtist = track?.artist ?: "",
          isDarkTheme = isDarkTheme,
        )
      },
      confirmButton = {
        TextButton(onClick = { shareLines = null }) { Text(s.done) }
      },
    )
  }
}

@Composable
private fun CircleActionChip(
  onClick: () -> Unit,
  bgColor: Color,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Box(
    modifier =
      modifier
        .size(34.dp)
        .clip(CircleShape)
        .background(bgColor)
        .gelPress(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    content()
  }
}

@Composable
private fun BottomUtilityIconButton(
  active: Boolean,
  activeBg: Color,
  activeTint: Color,
  inactiveTint: Color,
  testTag: String,
  onClick: () -> Unit,
  iconContent: @Composable (Color) -> Unit,
) {
  Box(
    modifier =
      Modifier
        .size(48.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(if (active) activeBg else Color.Transparent)
        .gelPress(onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    iconContent(if (active) activeTint else inactiveTint)
  }
}

private fun formatDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val m = totalSec / 60L
  val s = totalSec % 60L
  return "%d:%02d".format(m, s)
}
