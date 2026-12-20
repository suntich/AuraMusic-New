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
  val white = Color.White
  val dim = white.copy(alpha = .62f)
  val track = playback.currentTrack
  BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
    Color(0xF0181B22), Color(0xAD181D24), Color(0x20101818), Color(0x40101818)
  ))).statusBarsPadding().navigationBarsPadding().testTag("portrait_lyrics_page")) {
    val pageHeight = maxHeight
    val gutter = maxWidth * .073f
    val artSize = (maxWidth * .166f).coerceIn(48.dp,72.dp)
    val type = (maxWidth.value * .080f * config.fontSizeSp / 28f).coerceIn(18f,44f)
    val layoutConfig = remember(type, config) { config.copy(fontSizeSp = type, alignPosition = (config.alignPosition - .12f).coerceIn(.15f,.65f)) }
    CompositionLocalProvider(LocalContentColor provides white) {
      Column(Modifier.fillMaxSize().padding(horizontal = gutter)) {
        if (!focused) {
          TopGrabberPill(false, white, dismiss, drag)
          Row(Modifier.fillMaxWidth().height(artSize), verticalAlignment = Alignment.CenterVertically) {
            TrackArtworkBox(coverPath = cover, modifier = Modifier.size(artSize).clip(RoundedCornerShape(8.dp)).clickable(onClick = openCover))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
              Text(track?.title ?: s.selectTrackTitle, color = white, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(track?.artist.orEmpty(), color = dim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Box(Modifier.size(32.dp).background(if(selected) Color.White.copy(alpha=.7f) else if(disc) Color.White.copy(alpha=.10f) else Color.Transparent,CircleShape),contentAlignment=Alignment.Center) {
      Icon(icon,label,tint=if(selected) Color(0xFF182421) else Color.White,modifier=Modifier.size(21.dp))
    }
  }
}
