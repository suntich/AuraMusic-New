package com.aura.music.ui.nowplaying

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.PlayerPlaybackState
import com.example.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Flat capsule without a persistent thumb. The transparent Material slider owns gestures and accessibility. */
@Composable private fun LyricRail(
  value: Float,
  enabled: Boolean,
  label: String,
  tag: String,
  trackColor: Color = com.aura.music.ui.theme.AuraColorTokens.RailTrack,
  activeColor: Color = com.aura.music.ui.theme.AuraColorTokens.RailActive,
  change: (Float) -> Unit,
  finish: () -> Unit,
) {
  Box(Modifier.fillMaxWidth().height(48.dp),contentAlignment=Alignment.CenterStart) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(trackColor)) {
      Box(Modifier.fillMaxWidth(value.coerceIn(0f,1f)).fillMaxHeight().background(activeColor))
    }
    Slider(value,onValueChange=change,enabled=enabled,onValueChangeFinished=finish,
      modifier=Modifier.fillMaxSize().semantics { contentDescription=label }.testTag(tag).alpha(0f))
  }
}

@Composable internal fun LyricTimeRail(playback:PlayerPlaybackState,clock:()->Long,seek:(Long)->Unit,info:()->Unit) {
  val source by rememberUpdatedState(clock)
  val duration=playback.durationMs.coerceAtLeast(0)
  var time by remember(playback.currentTrack?.id){mutableLongStateOf(playback.positionMs)}
  var drag by remember(playback.currentTrack?.id){mutableStateOf<Float?>(null)}
  LaunchedEffect(playback.isPlaying,playback.positionMs) {
    time=source(); while(playback.isPlaying){delay(100);time=source()}
  }
  val value=drag ?: (time.toFloat()/duration.coerceAtLeast(1)).coerceIn(0f,1f)
  val shown=if(drag==null) time.coerceIn(0,duration) else (duration*value.toDouble()).toLong()
  Column {
    LyricRail(value,duration>0,stringResource(R.string.lyric_seek),"gel_progress_slider",change={drag=it},finish={drag?.let { seek((duration*it.toDouble()).toLong()) };drag=null})
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
      val ink=com.aura.music.ui.theme.AuraColorTokens.PlayerInk.copy(alpha=.60f)
      Text(formatDurationMs(shown).removePrefix("0").let { if(it.startsWith(":")) "0$it" else it },Modifier.align(Alignment.CenterStart),color=ink,fontSize=11.sp)
      playback.currentTrack?.let { Text(sourceBadge(it,stringResource(R.string.track_lossless),stringResource(R.string.track_hires)),
        Modifier.clip(CircleShape).background(com.aura.music.ui.theme.AuraColorTokens.PlayerInk.copy(alpha=.08f)).clickable(onClick=info).testTag("now_playing_quality_micro_label").padding(horizontal=8.dp),color=ink,fontSize=10.sp) }
      Text("−"+formatDurationMs(duration-shown),Modifier.align(Alignment.CenterEnd),color=ink,fontSize=11.sp)
    }
  }
}

@Composable internal fun LyricVolumeRail(
  fg: Color = com.aura.music.ui.theme.AuraColorTokens.PlayerInk,
  tag: String = "lyric_volume",
  label: String = stringResource(R.string.lyric_volume),
) {
  val context=LocalContext.current
  val audio=remember(context){context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager}
  val stream=AudioManager.STREAM_MUSIC
  val max=remember(audio){audio?.getStreamMaxVolume(stream)?.coerceAtLeast(1) ?: 1}
  fun read()=(audio?.getStreamVolume(stream) ?: 0).toFloat()/max
  var value by remember(audio){mutableFloatStateOf(read())}
  DisposableEffect(context,audio){
    val observer=object:ContentObserver(Handler(Looper.getMainLooper())){override fun onChange(selfChange:Boolean){value=read()}}
    val registered=runCatching {context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI,true,observer)}.isSuccess
    onDispose {if(registered) context.contentResolver.unregisterContentObserver(observer)}
  }
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    Icon(Icons.AutoMirrored.Rounded.VolumeDown,null,Modifier.size(18.dp),tint=fg.copy(alpha=.57f))
    Box(Modifier.weight(1f)){LyricRail(
      value.coerceIn(0f,1f),
      audio!=null && !audio.isVolumeFixed,
      label,
      tag,
      trackColor = fg.copy(alpha = .24f),
      activeColor = fg.copy(alpha = .77f),
      change = {
        value=it;runCatching { audio?.setStreamVolume(stream,(it*max).roundToInt(),0) }
      },
      finish = { value=read() },
    )}
    Icon(Icons.AutoMirrored.Rounded.VolumeUp,null,Modifier.size(20.dp),tint=fg.copy(alpha=.57f))
  }
}
