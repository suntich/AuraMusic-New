package com.aura.music.ui.nowplaying

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.RepeatMode
import com.aura.audio.TransitionMode
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.PluginCandidateMatch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingMoreMenuSheet(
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
  hasAlbum: Boolean,
  isDarkTheme: Boolean,
  onToggleFavorite: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onCycleTransition: () -> Unit,
  onToggleCoverStyle: () -> Unit,
  onOpenManualLyricSearch: () -> Unit,
  onOpenLyricOffset: () -> Unit,
  onOpenLyricCustomization: () -> Unit,
  onRefreshAnimatedCover: () -> Unit,
  onImportAnimatedMp4: (Uri) -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSignalPath: () -> Unit,
  onOpenAiSettings: () -> Unit,
  onOpenAlbum: () -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val sheetBg = if (isDarkTheme) Color(0xFF141722) else Color(0xFFF6F8FC)
  val cardTint = if (isDarkTheme) Color(0xB8212636) else Color(0xE8FFFFFF)
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.65f)
  val accent = MaterialTheme.colorScheme.primary

  val mp4Picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onImportAnimatedMp4(uri)
        onDismiss()
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = sheetBg,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Apple Music Header Card inside ••• Sheet
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrackArtworkBox(
          coverPath = coverPath,
          modifier = Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(trackTitle, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text("$trackArtist · $trackAlbum", color = subFg, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }

      // Quick Toggle Pills: Favorite / Shuffle / Repeat
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LiquidGlassPillButton(
          text = if (isFavorite) s.favoritedLabel else s.favoriteLabel,
          icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          isDarkTheme = isDarkTheme,
          highlighted = isFavorite,
          modifier = Modifier.weight(1f),
          onClick = { onToggleFavorite() },
        )
        LiquidGlassPillButton(
          text = s.shuffleLabel,
          icon = Icons.Rounded.Shuffle,
          isDarkTheme = isDarkTheme,
          highlighted = isShuffleEnabled,
          modifier = Modifier.weight(1.1f),
          onClick = { onToggleShuffle() },
        )
        LiquidGlassPillButton(
          text = repeatMode.localizedTitle(s),
          icon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
          isDarkTheme = isDarkTheme,
          highlighted = repeatMode != RepeatMode.OFF,
          modifier = Modifier.weight(1.2f),
          onClick = { onCycleRepeat() },
        )
      }

      // Grouped Menu Rows 1: Animated Cover & Appearance
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(style = LiquidGlassStyle(cornerRadius = 20.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
            .padding(vertical = 4.dp),
      ) {
        MoreMenuRow(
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
          MoreMenuRow(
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
        MoreMenuRow(
          label = s.coverStyleMenu,
          value = coverStyle.localizedTitle(s),
          icon = Icons.Rounded.AspectRatio,
          fg = fg,
          subFg = subFg,
          accent = accent,
          testTag = "menu_toggle_cover_style",
          onClick = onToggleCoverStyle,
        )
      }

      // Grouped Menu Rows 2: Lyrics, AMLL & AI Translation
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(style = LiquidGlassStyle(cornerRadius = 20.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
            .padding(vertical = 4.dp),
      ) {
        MoreMenuRow(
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
        MoreMenuRow(
          label = s.lyricOffsetMenu,
          value = "±ms",
          icon = Icons.Rounded.Timer,
          fg = fg,
          subFg = subFg,
          accent = accent,
          testTag = "menu_lyric_offset",
          onClick = {
            onDismiss()
            onOpenLyricOffset()
          },
        )
        MoreMenuRow(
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
        MoreMenuRow(
          label = s.aiTranslateMenu,
          value = "AI / ML Kit",
          icon = Icons.Rounded.Translate,
          fg = fg,
          subFg = subFg,
          accent = accent,
          testTag = "menu_ai_translate_settings",
          onClick = {
            onDismiss()
            onOpenAiSettings()
          },
        )
      }

      // Grouped Menu Rows 3: Audio Path, Transitions, Sleep Timer & Album
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(style = LiquidGlassStyle(cornerRadius = 20.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
            .padding(vertical = 4.dp),
      ) {
        val transitionVal =
          when (transitionMode) {
            TransitionMode.AUTO_MIX -> transitionMode.localizedTitle(s)
            TransitionMode.FIXED_CROSSFADE -> "${crossfadeSeconds}s ${transitionMode.localizedTitle(s)}"
            TransitionMode.GAPLESS_CUT -> transitionMode.localizedTitle(s)
          }
        MoreMenuRow(
          label = s.transitionModeMenu,
          value = transitionVal,
          icon = Icons.Rounded.GraphicEq,
          fg = fg,
          subFg = subFg,
          accent = accent,
          testTag = "menu_cycle_transition",
          onClick = onCycleTransition,
        )
        MoreMenuRow(
          label = s.signalPathSpeedMenu,
          value = "${playbackSpeed}x",
          icon = Icons.Rounded.Speed,
          fg = fg,
          subFg = subFg,
          accent = accent,
          testTag = "menu_signal_path",
          onClick = {
            onDismiss()
            onOpenSignalPath()
          },
        )
        MoreMenuRow(
          label = s.sleepTimerMenu,
          value = "",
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
        if (hasAlbum) {
          MoreMenuRow(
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
      }

      Spacer(Modifier.height(10.dp))
    }
  }
}

@Composable
private fun MoreMenuRow(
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
        .gelPress(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 13.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(12.dp))
    Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    if (value.isNotBlank()) {
      Text(
        text = value,
        color = subFg,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.width(4.dp))
    }
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = subFg, modifier = Modifier.size(18.dp))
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
  isSearching: Boolean,
  isDarkTheme: Boolean,
  onSearch: (title: String, artist: String, album: String, onlyPluginId: String?) -> Unit,
  onApplyCandidate: (PluginCandidateMatch, persistToLibrary: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val sheetBg = if (isDarkTheme) Color(0xFF121520) else Color(0xFFF6F8FC)
  val cardTint = if (isDarkTheme) Color(0xB81E2332) else Color(0xE8FFFFFF)
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.65f)
  val accent = MaterialTheme.colorScheme.primary

  var titleQuery by remember(initialTitle) { mutableStateOf(initialTitle) }
  var artistQuery by remember(initialArtist) { mutableStateOf(initialArtist) }
  var selectedPluginId by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = sheetBg,
  ) {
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
          Text("AMLL TTML · YRC · LRCLIB", color = subFg, fontSize = 11.sp)
        }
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
        plugins.filter { it.enabled && it.manifest.capabilities.contains("lyrics") }.forEach { pl ->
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

      if (isSearching) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = accent)
        }
      } else if (candidates.isEmpty()) {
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
      } else {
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
                  .liquidGlass(
                    style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
                  )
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
                  text = s.tempApplyBtn,
                  icon = Icons.Rounded.AutoAwesome,
                  isDarkTheme = isDarkTheme,
                  modifier = Modifier.weight(1f),
                  onClick = {
                    onApplyCandidate(cand, false)
                    onDismiss()
                  },
                )
                LiquidGlassPillButton(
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
  val sheetBg = if (isDarkTheme) Color(0xFF121520) else Color(0xFFF6F8FC)
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val accent = MaterialTheme.colorScheme.primary

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = sheetBg,
  ) {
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
        .clip(RoundedCornerShape(14.dp))
        .background(if (selected) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
        .gelPress(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 6.dp),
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
