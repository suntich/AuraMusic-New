package com.aura.music.ui.nowplaying

import com.aura.music.ui.theme.auraPalette
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.PlayerPlaybackState
import com.aura.audio.RepeatMode
import com.aura.audio.TransitionMode
import com.aura.liquidglass.gelPress
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings

@Composable
internal fun PlayingNextQueueView(
  playbackState: PlayerPlaybackState,
  fg: Color,
  subFg: Color,
  accent: Color,
  liquidCircleTint: Color,
  liquidCircleRim: Color,
  isDarkTheme: Boolean,
  onToggleShuffle: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  onCycleTransitionMode: () -> Unit,
  onPlayQueueIndex: (Int) -> Unit,
) {
  val s = LocalAuraStrings.current
  val total = playbackState.queue.size
  val displayIdx = if (total > 0) (playbackState.currentIndex.coerceAtLeast(0) + 1) else 0
  val invertedIcon = auraPalette(isDarkTheme).background

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(
          text = s.playingNextHeader,
          color = fg,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
        )
        if (total > 0) {
          Text(
            text = "$displayIdx / $total",
            color = subFg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val autoMixActive = playbackState.transitionMode == TransitionMode.AUTO_MIX
        AppleLiquidCircleChip(
          onClick = onCycleTransitionMode,
          tintColor = if (autoMixActive) accent.copy(alpha = 0.28f) else liquidCircleTint,
          rimColor = if (autoMixActive) accent.copy(alpha = 0.65f) else liquidCircleRim,
          isDarkTheme = isDarkTheme,
          contentDescription = s.transitionModeMenu,
          circleSize = 36.dp,
          modifier = Modifier.testTag("now_playing_transition_toggle"),
        ) {
          Icon(
            Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = if (autoMixActive) accent else fg,
            modifier = Modifier.size(18.dp),
          )
        }
        AppleLiquidCircleChip(
          onClick = onToggleShuffle,
          tintColor = if (playbackState.isShuffleEnabled) fg else liquidCircleTint,
          rimColor = if (playbackState.isShuffleEnabled) com.aura.music.ui.theme.AuraColorTokens.PlayerInk else liquidCircleRim,
          isDarkTheme = isDarkTheme && !playbackState.isShuffleEnabled,
          contentDescription = s.shuffleLabel,
          circleSize = 36.dp,
          modifier = Modifier.testTag("now_playing_shuffle"),
        ) {
          Icon(
            Icons.Rounded.Shuffle,
            contentDescription = null,
            tint = if (playbackState.isShuffleEnabled) invertedIcon else fg,
            modifier = Modifier.size(18.dp),
          )
        }
        AppleLiquidCircleChip(
          onClick = onCycleRepeatMode,
          tintColor = if (playbackState.repeatMode != RepeatMode.OFF) fg else liquidCircleTint,
          rimColor = if (playbackState.repeatMode != RepeatMode.OFF) com.aura.music.ui.theme.AuraColorTokens.PlayerInk else liquidCircleRim,
          isDarkTheme = isDarkTheme && playbackState.repeatMode == RepeatMode.OFF,
          contentDescription = s.repeatLabel,
          circleSize = 36.dp,
          modifier = Modifier.testTag("now_playing_repeat"),
        ) {
          Icon(
            imageVector = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = null,
            tint = if (playbackState.repeatMode != RepeatMode.OFF) invertedIcon else fg,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      itemsIndexed(playbackState.queue) { idx, qTrack ->
        val isCur = idx == playbackState.currentIndex
        val rowBg =
          when {
            isCur -> auraPalette(isDarkTheme).raised
            else -> com.aura.music.ui.theme.AuraColorTokens.Transparent
          }
        val rowMod =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .gelPress { onPlayQueueIndex(idx) }
            .padding(horizontal = 10.dp, vertical = 8.dp)
        Row(
          modifier = rowMod,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkBox(
            coverPath = qTrack.coverPath,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              qTrack.title,
              color = fg,
              fontWeight = if (isCur) FontWeight.Bold else FontWeight.SemiBold,
              fontSize = 15.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              qTrack.artist,
              color = subFg,
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(Modifier.width(8.dp))
          Icon(
            imageVector = Icons.Rounded.Menu,
            contentDescription = null,
            tint = fg.copy(alpha = 0.34f),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}
