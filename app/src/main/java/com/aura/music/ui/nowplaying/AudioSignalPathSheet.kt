package com.aura.music.ui.nowplaying

import com.aura.music.ui.theme.auraPalette
import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.AudioEqPreset
import com.aura.audio.PlaybackAudioQuality
import com.aura.audio.SignalPathInfo
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.music.ui.components.InsetGroupedList
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioSignalPathSheet(
  signalPath: SignalPathInfo,
  playbackSpeed: Float,
  eqPreset: AudioEqPreset = AudioEqPreset.DEFAULT,
  audioQuality: PlaybackAudioQuality = PlaybackAudioQuality.LOSSLESS_ALAC,
  isDarkTheme: Boolean,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetEqPreset: (AudioEqPreset) -> Unit = {},
  onSetAudioQuality: (PlaybackAudioQuality) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val context = LocalContext.current
  val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
  val maxVolume = remember(audioManager) {
    runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrNull()?.coerceAtLeast(1) ?: 15
  }
  val initialVolumeRatio = remember(audioManager, maxVolume) {
    val cur = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: (maxVolume / 2)
    (cur.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
  }
  var volumeRatio by remember { mutableFloatStateOf(initialVolumeRatio) }

  val sheetBg = auraPalette(isDarkTheme).background
  val cardTint = auraPalette(isDarkTheme).surface
  val fg = auraPalette(isDarkTheme).ink
  val accent = MaterialTheme.colorScheme.primary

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
          .padding(horizontal = 20.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.Verified,
          contentDescription = null,
          tint = if (signalPath.isLosslessPath) auraPalette(isDarkTheme).success else accent,
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = s.airPlayOutputTitle,
          color = fg,
          fontSize = 19.sp,
          fontWeight = FontWeight.Bold,
        )
      }
      Text(
        text = if (signalPath.isLosslessPath) s.signalPathLosslessSub else s.signalPathNormalSub,
        color = fg.copy(alpha = 0.65f),
        fontSize = 13.sp,
      )
      Spacer(Modifier.height(4.dp))

      SignalStageNode(s.signalStageSource, signalPath.sourceFormat, Icons.Rounded.Album, cardTint, isDarkTheme)
      SignalConnector(fg)
      SignalStageNode(s.signalStageDecoder, signalPath.decoderStage, Icons.Rounded.Memory, cardTint, isDarkTheme)
      SignalConnector(fg)
      SignalStageNode(s.signalStageReplayGain, signalPath.replayGainStage, Icons.Rounded.Equalizer, cardTint, isDarkTheme)
      SignalConnector(fg)
      SignalStageNode(s.signalStageDsp, signalPath.dspStage, Icons.Rounded.GraphicEq, cardTint, isDarkTheme)
      SignalConnector(fg)
      SignalStageNode(s.signalStageOutput, signalPath.outputDevice, Icons.Rounded.Headphones, cardTint, isDarkTheme)
      // Let the platform advertise and select only routes it can actually play live audio on.
      // The native view owns its discovery callback and releases it on detach.
      androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx -> android.app.MediaRouteButton(ctx).apply { setRouteTypes(android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO) } },
        update = { it.contentDescription = s.airPlayOutputTitle },
        modifier = Modifier.size(48.dp).testTag("output_route_picker"),
      )

      Spacer(Modifier.height(4.dp))
      InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 18.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = s.airPlayOutputTitle,
            tint = accent,
            modifier = Modifier.size(20.dp),
          )
          Slider(
            value = volumeRatio,
            onValueChange = { ratio ->
              val clamped = ratio.coerceIn(0f, 1f)
              volumeRatio = clamped
              val targetStep = (clamped * maxVolume).roundToInt().coerceIn(0, maxVolume)
              runCatching {
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
              }
            },
            colors =
              SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = fg.copy(alpha = 0.16f),
              ),
            modifier = Modifier.weight(1f).testTag("output_sheet_volume_slider"),
          )
          Text(
            text = "${(volumeRatio * 100f).roundToInt()}%",
            color = fg.copy(alpha = 0.72f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      Spacer(Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.SurroundSound, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(s.audioQualitySectionTitle, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PlaybackAudioQuality.entries.forEach { q ->
          LiquidGlassPillButton(
            text = q.localizedTitle(s),
            isDarkTheme = isDarkTheme,
            highlighted = audioQuality == q,
            modifier = Modifier.testTag("sheet_quality_${q.name.lowercase()}"),
            onClick = { onSetAudioQuality(q) },
          )
        }
      }

      Spacer(Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(s.eqSectionTitle, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AudioEqPreset.entries.forEach { preset ->
          LiquidGlassPillButton(
            text = preset.localizedTitle(s),
            isDarkTheme = isDarkTheme,
            highlighted = eqPreset == preset,
            modifier = Modifier.testTag("sheet_eq_${preset.name.lowercase()}"),
            onClick = { onSetEqPreset(preset) },
          )
        }
      }

      Spacer(Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(s.playbackSpeedTitle, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("${playbackSpeed}x", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
          LiquidGlassPillButton(
            text = "${spd}x",
            isDarkTheme = isDarkTheme,
            highlighted = kotlin.math.abs(playbackSpeed - spd) < 0.05f,
            modifier = Modifier.weight(1f),
            onClick = { onSetPlaybackSpeed(spd) },
          )
        }
      }

      Spacer(Modifier.height(14.dp))
    }
  }
}

@Composable
private fun SignalStageNode(
  label: String,
  detail: String,
  icon: ImageVector,
  cardTint: Color,
  isDarkTheme: Boolean,
) {
  val fg = auraPalette(isDarkTheme).ink
  InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 18.dp) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
      }
      Spacer(Modifier.width(12.dp))
      Column {
        Text(label, color = fg.copy(alpha = 0.65f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Text(detail, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun SignalConnector(fg: Color) {
  Icon(
    imageVector = Icons.Rounded.ArrowDownward,
    contentDescription = null,
    tint = fg.copy(alpha = 0.35f),
    modifier = Modifier.size(16.dp),
  )
}
