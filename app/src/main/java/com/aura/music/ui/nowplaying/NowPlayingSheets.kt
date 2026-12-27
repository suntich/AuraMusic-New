package com.aura.music.ui.nowplaying

import com.aura.music.ui.theme.auraPalette
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.AudioEqPreset
import com.aura.audio.PlaybackAudioQuality
import com.aura.audio.RepeatMode
import com.aura.audio.TransitionMode
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassFloatingPopover
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.data.PlaylistEntity
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.components.GlassSheet
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.PluginCandidateMatch
import kotlin.math.abs

/**
 * iOS 27 Apple Music anchored Liquid Glass floating popover menu (`•••`) housing all secondary & pro features:
 * - Audio Quality (Lossless ALAC / Dolby Atmos / Hi-Res), Playback Speed, EQ Presets, Transition Mode, Sleep Timer
 * - Lyrics toggles (Translation / Romanization), AI Translate, Lyrico Manual Search, Offset Fine-Tune, AMLL Customization
 * - Track & Cover actions (Add to Playlist, View Album, Share Song, Cover Style Toggle, Animated Artwork / MP4 Import)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowPlayingMorePopover(
  visible: Boolean,
  trackTitle: String,
  trackArtist: String,
  trackAlbum: String,
  coverPath: String?,
  isFavorite: Boolean,
  isShuffleEnabled: Boolean,
  repeatMode: RepeatMode,
  transitionMode: TransitionMode,
  crossfadeSeconds: Int,
  coverStyle: HalcyonCoverStyle,
  playbackSpeed: Float,
  eqPreset: AudioEqPreset,
  audioQuality: PlaybackAudioQuality,
  showTranslation: Boolean,
  showTransliteration: Boolean,
  isTranslatingLyrics: Boolean,
  lyricSourceSummary: String? = null,
  trackOffsetMs: Long = 0L,
  lyricFontSizeSp: Float = 28f,
  onSetLyricFontSize: (Float) -> Unit = {},
  sleepTimerRemainingMs: Long?,
  sleepAtEndOfTrack: Boolean,
  hasAlbum: Boolean,
  isDarkTheme: Boolean,
  onToggleFavorite: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onCycleTransition: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetEqPreset: (AudioEqPreset) -> Unit,
  onSetAudioQuality: (PlaybackAudioQuality) -> Unit,
  onToggleShowTranslation: () -> Unit,
  onToggleShowTransliteration: () -> Unit,
  onTranslateLyricsWithAi: () -> Unit,
  onToggleCoverStyle: () -> Unit,
  onOpenManualLyricSearch: () -> Unit,
  onOpenLyricSelection: () -> Unit = {},
  onShareLyricCard: () -> Unit = {},
  onOpenLyricOffset: () -> Unit = {},
  onAdjustLyricOffset: (Long) -> Unit = {},
  onResetLyricOffset: () -> Unit = {},
  onOpenLyricCustomization: () -> Unit,
  onRefreshAnimatedCover: () -> Unit,
  onImportAnimatedMp4: (Uri) -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSignalPath: () -> Unit,
  onOpenAiSettings: () -> Unit,
  onOpenAddToPlaylist: () -> Unit,
  onShareSong: () -> Unit,
  onOpenAlbum: () -> Unit,
  onOpenCommentsChat: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val fg = auraPalette(isDarkTheme).ink
  val subFg = fg.copy(alpha = 0.66f)
  val dividerColor = fg.copy(alpha = 0.10f)
  val accent = MaterialTheme.colorScheme.primary

  val mp4Picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onImportAnimatedMp4(uri)
        onDismiss()
      }
    }

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(spring(stiffness = 460f)),
    exit = fadeOut(spring(stiffness = 520f)),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(com.aura.music.ui.theme.AuraColorTokens.scrim(isDarkTheme))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 14.dp)
          .testTag("now_playing_more_popover_scrim"),
    ) {
      AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.CenterEnd),
        enter =
          scaleIn(
            initialScale = 0.86f,
            transformOrigin = TransformOrigin(1f, 0.2f),
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
          ) + fadeIn(),
        exit =
          scaleOut(
            targetScale = 0.88f,
            transformOrigin = TransformOrigin(1f, 0.2f),
            animationSpec = spring(stiffness = 460f),
          ) + fadeOut(),
      ) {
        LiquidGlassFloatingPopover(
          isDarkTheme = isDarkTheme,
          modifier =
            Modifier
              .widthIn(min = 260.dp, max = 336.dp)
              .heightIn(max = 560.dp)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
              )
              .testTag("now_playing_more_popover"),
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Compact Track Header
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TrackArtworkBox(
                coverPath = coverPath,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = trackTitle,
                  color = fg,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (trackAlbum.isNotBlank()) "$trackArtist · $trackAlbum" else trackArtist,
                  color = subFg,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            // Quick Toggle Row: Favorite / Shuffle / Repeat
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              PopoverChip(
                label = if (isFavorite) s.favoritedLabel else s.favoriteLabel,
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                selected = isFavorite,
                fg = fg,
                accent = accent,
                modifier = Modifier.weight(1f).testTag("popover_favorite"),
                onClick = onToggleFavorite,
              )
              PopoverChip(
                label = s.shuffleLabel,
                icon = Icons.Rounded.Shuffle,
                selected = isShuffleEnabled,
                fg = fg,
                accent = accent,
                modifier = Modifier.weight(1f).testTag("popover_shuffle"),
                onClick = onToggleShuffle,
              )
              PopoverChip(
                label = repeatMode.localizedTitle(s),
                icon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                selected = repeatMode != RepeatMode.OFF,
                fg = fg,
                accent = accent,
                modifier = Modifier.weight(1.1f).testTag("popover_repeat"),
                onClick = onCycleRepeat,
              )
            }

            HorizontalDivider(color = dividerColor)

            // Audio Quality & EQ & Speed Section
            PopoverSectionLabel(s.audioSectionLabel, subFg)

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              PlaybackAudioQuality.entries.forEach { q ->
                PopoverChip(
                  label = q.localizedTitle(s),
                  icon = Icons.Rounded.SurroundSound,
                  selected = audioQuality == q,
                  fg = fg,
                  accent = accent,
                  modifier = Modifier.testTag("popover_quality_${q.name.lowercase()}"),
                  onClick = { onSetAudioQuality(q) },
                )
              }
            }

            PopoverSectionLabel(s.eqSectionTitle, subFg)
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AudioEqPreset.entries.forEach { preset ->
                PopoverChip(
                  label = preset.localizedTitle(s),
                  icon = Icons.Rounded.Equalizer,
                  selected = eqPreset == preset,
                  fg = fg,
                  accent = accent,
                  modifier = Modifier.testTag("popover_eq_${preset.name.lowercase()}"),
                  onClick = { onSetEqPreset(preset) },
                )
              }
            }

            // Playback Speed Pills
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
              Text(s.playbackSpeedLabel, color = subFg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              Spacer(Modifier.weight(1f))
              listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                val sel = abs(playbackSpeed - spd) < 0.05f
                PopoverChip(
                  label = "${spd}x",
                  icon = null,
                  selected = sel,
                  fg = fg,
                  accent = accent,
                  modifier = Modifier.testTag("popover_speed_$spd"),
                  onClick = { onSetPlaybackSpeed(spd) },
                )
              }
            }

            val transitionVal =
              when (transitionMode) {
                TransitionMode.AUTO_MIX -> transitionMode.localizedTitle(s)
                TransitionMode.FIXED_CROSSFADE -> "${crossfadeSeconds}s ${transitionMode.localizedTitle(s)}"
                TransitionMode.GAPLESS_CUT -> transitionMode.localizedTitle(s)
              }
            PopoverMenuRow(
              label = s.transitionModeMenu,
              value = transitionVal,
              icon = Icons.Rounded.GraphicEq,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_cycle_transition",
              onClick = onCycleTransition,
            )

            val sleepBadge =
              when {
                sleepAtEndOfTrack -> s.sleepEndOfTrackLabel
                sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L ->
                  "${(sleepTimerRemainingMs / 60_000L).coerceAtLeast(1L)}m"
                else -> s.sleepOffLabel
              }
            PopoverMenuRow(
              label = s.sleepTimerMenu,
              value = sleepBadge,
              icon = Icons.Rounded.Bedtime,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_sleep_timer",
              onClick = {
                onDismiss()
                onOpenSleepTimer()
              },
            )
            PopoverMenuRow(
              label = s.signalPathSpeedMenu,
              value = "DSP",
              icon = Icons.Rounded.GraphicEq,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_signal_path",
              onClick = {
                onDismiss()
                onOpenSignalPath()
              },
            )

            HorizontalDivider(color = dividerColor)

            // Lyrics & Translation Section
            PopoverSectionLabel(s.lyricsSectionLabel, subFg)
            if (!lyricSourceSummary.isNullOrBlank()) {
              PopoverMenuRow(
                label = s.currentLyricSourceMenu,
                value = lyricSourceSummary,
                icon = Icons.Rounded.Lyrics,
                fg = fg,
                subFg = accent,
                accent = accent,
                testTag = "menu_current_lyric_source",
                onClick = {
                  onDismiss()
                  onOpenManualLyricSearch()
                },
              )
            }
            PopoverSwitchRow(
              label = s.showTranslationSwitch,
              checked = showTranslation,
              fg = fg,
              testTag = "popover_toggle_translation",
              onToggle = onToggleShowTranslation,
            )
            PopoverSwitchRow(
              label = s.showTranslitSwitch,
              checked = showTransliteration,
              fg = fg,
              testTag = "popover_toggle_translit",
              onToggle = onToggleShowTransliteration,
            )
            PopoverMenuRow(
              label = androidx.compose.ui.res.stringResource(com.example.R.string.lyric_retranslate),
              value = if (isTranslatingLyrics) "..." else "AI / ML Kit",
              icon = Icons.Rounded.Translate,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "popover_ai_translate",
              onClick = {
                onDismiss()
                onTranslateLyricsWithAi()
              },
            )
            PopoverMenuRow(
              label = s.manualLyricSearchMenu,
              value = "Lyrico",
              icon = Icons.Rounded.Search,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_manual_lyric_search",
              onClick = {
                onDismiss()
                onOpenManualLyricSearch()
              },
            )
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(fg.copy(alpha = 0.05f))
                  .padding(horizontal = 10.dp, vertical = 8.dp)
                  .testTag("menu_lyric_offset"),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Rounded.Timer, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                  Spacer(Modifier.width(8.dp))
                  Text(s.lyricOffsetMenu, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Text(
                  text = "${if (trackOffsetMs >= 0) "+" else ""}${"%.1f".format(trackOffsetMs / 1000.0)}s",
                  color = accent,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                PopoverChip("-0.5s", null, false, fg, accent, Modifier.weight(1f)) { onAdjustLyricOffset(-500L) }
                PopoverChip("-0.1s", null, false, fg, accent, Modifier.weight(1f)) { onAdjustLyricOffset(-100L) }
                PopoverChip(s.offsetResetBtn, null, trackOffsetMs == 0L, fg, accent, Modifier.weight(1f)) { onResetLyricOffset() }
                PopoverChip("+0.1s", null, false, fg, accent, Modifier.weight(1f)) { onAdjustLyricOffset(100L) }
                PopoverChip("+0.5s", null, false, fg, accent, Modifier.weight(1f)) { onAdjustLyricOffset(500L) }
              }
            }
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(fg.copy(alpha = 0.05f))
                  .padding(horizontal = 10.dp, vertical = 8.dp)
                  .testTag("menu_lyric_font_size"),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = androidx.compose.ui.res.stringResource(com.example.R.string.lyric_font_size),
                  color = fg,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = "%.0fsp".format(lyricFontSizeSp),
                  color = accent,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                PopoverChip("-", null, false, fg, accent, Modifier.weight(1f)) {
                  onSetLyricFontSize((lyricFontSizeSp - 1f).coerceIn(14f, 64f))
                }
                PopoverChip("+", null, false, fg, accent, Modifier.weight(1f)) {
                  onSetLyricFontSize((lyricFontSizeSp + 1f).coerceIn(14f, 64f))
                }
              }
            }
            PopoverMenuRow(
              label = s.shareLyricCardBtn,
              value = "",
              icon = Icons.Rounded.Share,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_share_lyric_card",
              onClick = {
                onDismiss()
                onShareLyricCard()
              },
            )
            PopoverMenuRow(
              label = s.lyricMenuSelect,
              value = "",
              icon = Icons.Rounded.FormatListBulleted,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_select_lyrics",
              onClick = {
                onDismiss()
                onOpenLyricSelection()
              },
            )
            PopoverMenuRow(
              label = s.lyricCustomizationMenu,
              value = "AMLL",
              icon = Icons.Rounded.Lyrics,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_lyric_customization",
              onClick = {
                onDismiss()
                onOpenLyricCustomization()
              },
            )
            PopoverMenuRow(
              label = s.aiTranslateMenu,
              value = "API",
              icon = Icons.Rounded.AutoAwesome,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_ai_translate_settings",
              onClick = {
                onDismiss()
                onOpenAiSettings()
              },
            )

            HorizontalDivider(color = dividerColor)

            // Track & Artwork Actions
            PopoverSectionLabel(s.trackActionsLabel, subFg)
            if (onOpenCommentsChat != null) {
              PopoverMenuRow(
                label = s.commentsMenuTitle,
                value = "AI",
                icon = Icons.Rounded.Forum,
                fg = fg,
                subFg = accent,
                accent = accent,
                testTag = "menu_comments_chat",
                onClick = {
                  onDismiss()
                  onOpenCommentsChat()
                },
              )
            }
            PopoverMenuRow(
              label = s.addToPlaylistMenu,
              value = "",
              icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "popover_add_to_playlist",
              onClick = {
                onDismiss()
                onOpenAddToPlaylist()
              },
            )
            if (hasAlbum) {
              PopoverMenuRow(
                label = s.openAlbumMenu,
                value = trackAlbum,
                icon = Icons.Rounded.Album,
                fg = fg,
                subFg = subFg,
                accent = accent,
                testTag = "menu_open_album",
                onClick = {
                  onDismiss()
                  onOpenAlbum()
                },
              )
            }
            PopoverMenuRow(
              label = s.shareSongMenu,
              value = "",
              icon = Icons.Rounded.Share,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "popover_share_song",
              onClick = {
                onDismiss()
                onShareSong()
              },
            )
            PopoverMenuRow(
              label = s.coverStyleMenu,
              value = coverStyle.localizedTitle(s),
              icon = Icons.Rounded.AspectRatio,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_toggle_cover_style",
              onClick = onToggleCoverStyle,
            )
            PopoverMenuRow(
              label = s.refreshAnimatedCoverMenu,
              value = "",
              icon = Icons.Rounded.MotionPhotosAuto,
              fg = fg,
              subFg = subFg,
              accent = accent,
              testTag = "menu_refresh_animated_cover",
              onClick = {
                onDismiss()
                onRefreshAnimatedCover()
              },
            )
            if (hasAlbum) {
              PopoverMenuRow(
                label = s.importAnimatedMp4Menu,
                value = ".mp4",
                icon = Icons.Rounded.VideoLibrary,
                fg = fg,
                subFg = subFg,
                accent = accent,
                testTag = "menu_import_animated_mp4",
                onClick = { mp4Picker.launch(arrayOf("video/mp4")) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PopoverSectionLabel(text: String, subFg: Color) {
  Text(
    text = text,
    color = subFg,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun PopoverChip(
  label: String,
  icon: ImageVector?,
  selected: Boolean,
  fg: Color,
  accent: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      modifier
        .heightIn(min = 38.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(if (selected) accent else fg.copy(alpha = 0.08f))
        .gelPress(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) com.aura.music.ui.theme.AuraColorTokens.PlayerInk else fg.copy(alpha = 0.82f),
        modifier = Modifier.size(14.dp),
      )
      Spacer(Modifier.width(4.dp))
    }
    Text(
      text = label,
      color = if (selected) com.aura.music.ui.theme.AuraColorTokens.PlayerInk else fg,
      fontSize = 11.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun PopoverSwitchRow(
  label: String,
  checked: Boolean,
  fg: Color,
  testTag: String,
  onToggle: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(role = Role.Switch, onClick = onToggle)
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Switch(checked = checked, onCheckedChange = { onToggle() })
  }
}

@Composable
private fun PopoverMenuRow(
  label: String,
  value: String,
  icon: ImageVector,
  fg: Color,
  subFg: Color,
  accent: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .gelPress(onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 8.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(10.dp))
    Text(
      text = label,
      color = fg,
      fontSize = 13.sp,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (value.isNotBlank()) {
      Text(
        text = value,
        color = subFg,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 100.dp),
      )
      Spacer(Modifier.width(4.dp))
    }
    Icon(
      Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = subFg,
      modifier = Modifier.size(16.dp),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
  playlists: List<PlaylistEntity>,
  isDarkTheme: Boolean,
  onSelectPlaylist: (PlaylistEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val sheetBg = auraPalette(isDarkTheme).background
  val cardTint = auraPalette(isDarkTheme).surface
  val fg = auraPalette(isDarkTheme).ink
  val subFg = fg.copy(alpha = 0.65f)
  val accent = MaterialTheme.colorScheme.primary

  GlassSheet(onDismiss = onDismiss, dark = isDarkTheme) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(s.choosePlaylistTitle, color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
      }
      if (playlists.isEmpty()) {
        Text(
          text = s.noPlaylistsHint,
          color = subFg,
          fontSize = 13.sp,
          modifier = Modifier.padding(vertical = 20.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(playlists, key = { _, p -> p.id }) { _, pl ->
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .heightIn(min = 52.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(cardTint.copy(alpha = if (isDarkTheme) 0.85f else 0.96f))
                  .gelPress {
                    onSelectPlaylist(pl)
                    onDismiss()
                  }
                  .padding(horizontal = 14.dp, vertical = 10.dp)
                  .testTag("add_playlist_item_${pl.id}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(pl.name, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (pl.description.isNotBlank()) {
                  Text(pl.description, color = subFg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualLyricSearchSheet(
  initialTitle: String,
  initialArtist: String,
  initialAlbum: String,
  plugins: List<InstalledLyricoPlugin>,
  candidates: List<PluginCandidateMatch>,
  searchError: String? = null,
  isSearching: Boolean,
  isDarkTheme: Boolean,
  onSearch: (title: String, artist: String, album: String, onlyPluginId: String?) -> Unit,
  onApplyCandidate: (PluginCandidateMatch, persistToLibrary: Boolean) -> Unit,
  preview: Pair<PluginCandidateMatch, com.aura.lyrics.model.ParsedLyrics>? = null,
  previewDocument:(suspend (Uri)->com.aura.lyrics.model.ParsedLyrics?)?=null,
  saveDocument:((com.aura.lyrics.model.ParsedLyrics)->Unit)?=null,
  locked: Boolean = false,
  onRestore: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val sheetBg = auraPalette(isDarkTheme).background
  val cardTint = auraPalette(isDarkTheme).surface
  val fg = auraPalette(isDarkTheme).ink
  val subFg = fg.copy(alpha = 0.65f)
  val accent = MaterialTheme.colorScheme.primary

  var document by remember { mutableStateOf<Uri?>(null) }
  var localLyrics by remember(document) { mutableStateOf<com.aura.lyrics.model.ParsedLyrics?>(null) }
  var unavailable by remember(document) { mutableStateOf(false) }
  val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null) document=uri }
  androidx.compose.runtime.LaunchedEffect(document) { document?.let { uri -> localLyrics=previewDocument?.invoke(uri); unavailable=localLyrics==null } }
  var titleQuery by remember(initialTitle) { mutableStateOf(initialTitle) }
  var artistQuery by remember(initialArtist) { mutableStateOf(initialArtist) }
  var selectedPluginId by remember { mutableStateOf<String?>(null) }

  androidx.compose.runtime.LaunchedEffect(initialTitle,initialArtist,selectedPluginId) {
    onSearch(titleQuery,artistQuery,initialAlbum,selectedPluginId)
  }
  GlassSheet(onDismiss = onDismiss, dark = isDarkTheme) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(s.manualLyricSearchMenu, color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
          if(locked) androidx.compose.material3.TextButton(onClick=onRestore) { Text(s.restoreLyrics) }
        }
      }

      if(previewDocument!=null && saveDocument!=null) {
        Row { androidx.compose.material3.TextButton({ picker.launch(arrayOf("*/*")) }) { Text(s.openLyricFile) }
          localLyrics?.let { parsed -> androidx.compose.material3.TextButton({ saveDocument(parsed); onDismiss() }) { Text(s.save) } }
        }
        if(unavailable) Text(s.noLyricsTitle,color=subFg)
        localLyrics?.let { parsed -> Text(parsed.lines.take(3).joinToString("\n"){it.text}, maxLines=3,color=fg) }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = titleQuery,
          onValueChange = { titleQuery = it },
          label = { Text(s.titleFieldLabel) },
          singleLine = true,
          modifier = Modifier.weight(1.2f).testTag("manual_lyric_title_input"),
        )
        OutlinedTextField(
          value = artistQuery,
          onValueChange = { artistQuery = it },
          label = { Text(s.artistFieldLabel) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("manual_lyric_artist_input"),
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChipPill(
          label = s.chipAll,
          selected = selectedPluginId == null,
          accent = accent,
          fg = fg,
          onClick = { selectedPluginId = null },
        )
        plugins.filter { it.enabled && it.manifest.supportsLyricsSearch() }.forEach { pl ->
          FilterChipPill(
            label = pl.manifest.name,
            selected = selectedPluginId == pl.manifest.id,
            accent = accent,
            fg = fg,
            onClick = { selectedPluginId = pl.manifest.id },
          )
        }
      }

      LiquidGlassPillButton(
        text = if (isSearching) "..." else s.manualLyricSearchMenu,
        icon = Icons.Rounded.Search,
        isDarkTheme = isDarkTheme,
        highlighted = true,
        modifier = Modifier.fillMaxWidth().testTag("manual_lyric_execute_search_btn"),
        onClick = {
          if (!isSearching && (titleQuery.isNotBlank() || artistQuery.isNotBlank())) {
            onSearch(titleQuery, artistQuery, initialAlbum, selectedPluginId)
          }
        },
      )

      if (!searchError.isNullOrBlank()) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(auraPalette(isDarkTheme).danger.copy(alpha = 0.16f))
              .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Text(
            text = searchError,
            color = auraPalette(isDarkTheme).danger,
            fontSize = 11.sp,
            lineHeight = 15.sp,
          )
        }
      }

      if (isSearching) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = accent)
        }
      } else if (candidates.isEmpty() && searchError.isNullOrBlank()) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = s.searchNoResult,
            color = subFg,
            fontSize = 12.sp,
          )
        }
      } else if (candidates.isNotEmpty()) {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
          contentPadding = PaddingValues(vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(candidates, key = { i, c -> "${c.pluginId}_${c.match.id}_$i" }) { _, cand ->
            val cardFg = AdaptiveLuminance.adaptiveForeground(cardTint)
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(18.dp))
                  .background(cardTint.copy(alpha = if (isDarkTheme) 0.85f else 0.96f))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = cand.match.title.ifBlank { "-" },
                    color = cardFg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val albumPart = if (cand.match.album.isNotBlank()) " · ${cand.match.album}" else ""
                  Text(
                    text = "${cand.match.artist}$albumPart",
                    color = cardFg.copy(alpha = 0.70f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = cand.pluginName,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "${cand.score}%",
                    color = cardFg.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                  )
                }
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassPillButton(
                  text = s.previewLyrics,
                  icon = Icons.Rounded.AutoAwesome,
                  isDarkTheme = isDarkTheme,
                  modifier = Modifier.weight(1f),
                  onClick = {
                    onApplyCandidate(cand, false)
                  },
                )
                if(preview?.first == cand) LiquidGlassPillButton(
                  text = s.save,
                  icon = Icons.Rounded.Save,
                  isDarkTheme = isDarkTheme,
                  highlighted = true,
                  modifier = Modifier.weight(1f),
                  onClick = {
                    onApplyCandidate(cand, true)
                    onDismiss()
                  },
                )
              }
              if(preview?.first == cand) Text(preview.second.lines.take(5).joinToString("\n") { it.text }, maxLines=5, color=fg)
            }
          }
        }
      }

      Spacer(Modifier.height(10.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
  remainingMs: Long?,
  sleepAtEndOfTrack: Boolean,
  isDarkTheme: Boolean,
  onStartMinutes: (Int) -> Unit,
  onSleepEndOfTrack: () -> Unit,
  onCancel: () -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val sheetBg = auraPalette(isDarkTheme).background
  val fg = auraPalette(isDarkTheme).ink
  val accent = MaterialTheme.colorScheme.primary

  GlassSheet(onDismiss = onDismiss, dark = isDarkTheme) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(s.sleepTimerMenu, color = fg, fontSize = 19.sp, fontWeight = FontWeight.Bold)
      }

      val statusText =
        when {
          sleepAtEndOfTrack -> s.sleepEndOfTrackLabel
          remainingMs != null && remainingMs > 0L -> s.sleepRemainingLabel(remainingMs / 1000L)
          else -> s.sleepOffLabel
        }
      Text(statusText, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(15, 30, 45, 60).forEach { min ->
          LiquidGlassPillButton(
            text = "${min}m",
            isDarkTheme = isDarkTheme,
            highlighted = false,
            onClick = {
              onStartMinutes(min)
              onDismiss()
            },
          )
        }
        LiquidGlassPillButton(
          text = s.sleepEndOfTrackLabel,
          isDarkTheme = isDarkTheme,
          highlighted = sleepAtEndOfTrack,
          onClick = {
            onSleepEndOfTrack()
            onDismiss()
          },
        )
      }

      if (remainingMs != null || sleepAtEndOfTrack) {
        LiquidGlassPillButton(
          text = s.cancel,
          icon = Icons.Rounded.Close,
          isDarkTheme = isDarkTheme,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            onCancel()
            onDismiss()
          },
        )
      }
      Spacer(Modifier.height(10.dp))
    }
  }
}

@Composable
private fun FilterChipPill(
  label: String,
  selected: Boolean,
  accent: Color,
  fg: Color,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .heightIn(min = 36.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(if (selected) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
        .gelPress(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) accent else fg.copy(alpha = 0.8f),
      fontSize = 11.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
