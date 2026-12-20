package com.aura.music.ui.nowplaying

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aura.audio.PlayableTrack
import com.aura.music.ui.components.GlassSheet
import com.aura.music.ui.i18n.LocalAuraStrings
import com.example.R

/** Library metadata, not a claim about the live device or bit-perfect output. */
internal fun sourceBadge(track:PlayableTrack, lossless:String, hiRes:String):String {
  val codec=track.codecName.trim()
  return when(codec.lowercase(java.util.Locale.ROOT)) {
    "flac","alac","pcm" -> if(track.sampleRateHz>48_000 && track.bitDepth>=24) hiRes else lossless
    else -> listOfNotNull(codec.takeIf { it.isNotBlank() },track.bitrateKbps.takeIf { it>0 }?.let { "$it kbps" }).joinToString(" · ").ifBlank { "—" }
  }
}

@Composable internal fun TrackInfoSheet(track:PlayableTrack, dark:Boolean, onClose:()->Unit) {
  val s=LocalAuraStrings.current
  val uri=Uri.parse(track.uriString)
  // Never display credentials or query strings from a cloud playback URL.
  val location=when(uri.scheme){"file"->uri.path;"content"->uri.buildUpon().clearQuery().fragment(null).build().toString();else->null}
  GlassSheet(onClose,dark){
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
      Text(stringResource(R.string.track_info_title),style=MaterialTheme.typography.titleLarge)
      Text(track.title);Text(track.artist);if(track.album.isNotBlank())Text(track.album)
      Text(listOfNotNull(track.codecName.takeIf {it.isNotBlank()},track.bitrateKbps.takeIf{it>0}?.let{"$it kbps"},track.sampleRateHz.takeIf{it>0}?.let{"$it Hz"},track.bitDepth.takeIf{it>0}?.let{"$it bit"}).joinToString(" · "))
      track.replayGainDb?.takeIf{it.isFinite()}?.let {Text("${s.signalStageReplayGain}: $it dB")}
      location?.let { Text(it,style=MaterialTheme.typography.bodySmall) }
      TextButton(onClick=onClose){Text(s.close)}
    }
  }
}
