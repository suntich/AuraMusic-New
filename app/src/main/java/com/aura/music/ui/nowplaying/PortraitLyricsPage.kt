package com.aura.music.ui.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.PlayerPlaybackState
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.components.transitionCover
import com.aura.music.ui.components.transitionCoverArtist
import com.aura.music.ui.components.transitionCoverTitle
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.lyrics.model.LyricCustomizationConfig

/** Handset lyrics composition. The header, actions and transport do not scroll with the verses. */
@Composable internal fun PortraitLyricsPage(
  playback: PlayerPlaybackState, cover: String?, favorite: Boolean, focused: Boolean,
  config: LyricCustomizationConfig, clock: () -> Long, seek: (Long) -> Unit,
  dismiss: () -> Unit, drag: (Float) -> Unit, openCover: () -> Unit, star: () -> Unit, more: () -> Unit,
  previous: () -> Unit, toggle: () -> Unit, next: () -> Unit, output: () -> Unit, queue: () -> Unit,
  info: () -> Unit, actions: @Composable () -> Unit, verses: @Composable (LyricCustomizationConfig) -> Unit,
) {
  val s = LocalAuraStrings.current
  val white = com.aura.music.ui.theme.AuraColorTokens.PlayerInk
  val dim = white.copy(alpha = .62f)
  val track = playback.currentTrack
  BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
    com.aura.music.ui.theme.AuraColorTokens.LyricsScrimTop, com.aura.music.ui.theme.AuraColorTokens.LyricsScrimMid, com.aura.music.ui.theme.AuraColorTokens.LyricsScrimClear, com.aura.music.ui.theme.AuraColorTokens.LyricsScrimBottom
  ))).statusBarsPadding().navigationBarsPadding().testTag("portrait_lyrics_page")) {
    val pageHeight = maxHeight
    val gutter = maxWidth * .073f
    val artSize = (maxWidth * .166f).coerceIn(48.dp,72.dp)
    val type = (maxWidth.value * .080f * config.fontSizeSp / 28f).coerceIn(18f,44f)
    // AMLL uses a Center anchor: targetTop = viewport * alignPosition - rowHeight/2
    // (FocusAnchor.kt:23-35). Keep the configured alignPosition unchanged; the old
    // -0.12 compensation assumed a top-anchored renderer.
    val layoutConfig = remember(type, config) { config.copy(fontSizeSp = type) }
    CompositionLocalProvider(LocalContentColor provides white) {
      Column(Modifier.fillMaxSize().padding(horizontal = gutter)) {
        if (!focused) {
          TopGrabberPill(false, white, dismiss, drag)
          Row(Modifier.fillMaxWidth().height(artSize), verticalAlignment = Alignment.CenterVertically) {
            TrackArtworkBox(
              coverPath = cover,
              modifier = Modifier
                .size(artSize)
                .transitionCover(track?.id)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = openCover),
            )
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
              Text(
                track?.title ?: s.selectTrackTitle,
                modifier = Modifier.transitionCoverTitle(track?.id),
                color = white,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                track?.artist.orEmpty(),
                modifier = Modifier.transitionCoverArtist(track?.id),
                color = dim,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            LyricCircle(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,s.favoriteLabel,"sticky_favorite_btn",star)
            LyricCircle(Icons.Rounded.MoreHoriz,s.moreOptionsTitle,"sticky_more_btn",more)
          }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(0.dp))) { verses(layoutConfig) }
        if (!focused) {
          actions()
          LyricTimeRail(playback, clock, seek, info)
          Row(Modifier.fillMaxWidth().height((pageHeight*.16f).coerceIn(64.dp,140.dp)), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            AppleTransportButton(Icons.Rounded.FastRewind,"Previous",white,42.dp,64.dp,"now_playing_prev",previous)
            ApplePlayPauseButton(playback.isPlaying,white,"now_playing_play_pause",toggle)
            AppleTransportButton(Icons.Rounded.FastForward,"Next",white,42.dp,64.dp,"now_playing_next",next)
          }
          LyricVolumeRail()
          Row(Modifier.fillMaxWidth().height(50.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            LyricCircle(Icons.Rounded.Lyrics,s.lyricsTabLabel,"tab_lyrics",openCover,true)
            LyricCircle(Icons.Rounded.SpeakerGroup,s.airPlayOutputTitle,"now_playing_audio_path_btn",output,false,false)
            LyricCircle(Icons.AutoMirrored.Rounded.QueueMusic,s.queueTabLabel,"tab_queue",queue,false,false)
          }
          Spacer(Modifier.height((pageHeight*.024f).coerceAtMost(20.dp)))
        }
      }
    }
  }
}

@Composable internal fun LyricCircle(icon:ImageVector,label:String,tag:String,click:()->Unit,selected:Boolean=false,disc:Boolean=true) {
  IconButton(onClick=click,modifier=Modifier.size(48.dp).testTag(tag)) {
    Box(Modifier.size(32.dp).background(if(selected) com.aura.music.ui.theme.AuraColorTokens.PlayerSurfaceDim else if(disc) com.aura.music.ui.theme.AuraColorTokens.PlayerInk.copy(alpha=.10f) else com.aura.music.ui.theme.AuraColorTokens.Transparent,CircleShape),contentAlignment=Alignment.Center) {
      Icon(icon,label,tint=if(selected) com.aura.music.ui.theme.AuraColorTokens.LyricsSelectedInk else com.aura.music.ui.theme.AuraColorTokens.PlayerInk,modifier=Modifier.size(21.dp))
    }
  }
}
