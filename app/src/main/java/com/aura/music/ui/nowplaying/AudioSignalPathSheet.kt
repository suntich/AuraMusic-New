package com.aura.music.ui.nowplaying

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.AudioEqPreset
import com.aura.audio.PlaybackAudioQuality
import com.aura.audio.SignalPathInfo
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.liquidGlass
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle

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
  val sheetBg = if (isDarkTheme) Color(0xFF121520) else Color(0xFFF6F8FC)
  val cardTint = if (isDarkTheme) Color(0xB81E2332) else Color(0xE8FFFFFF)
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
          tint = if (signalPath.isLosslessPath) Color(0xFF10B981) else accent,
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
  val fg = AdaptiveLuminance.adaptiveForeground(cardTint)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .liquidGlass(
          style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
        )
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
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

@Composable
private fun SignalConnector(fg: Color) {
  Icon(
    imageVector = Icons.Rounded.ArrowDownward,
    contentDescription = null,
    tint = fg.copy(alpha = 0.35f),
    modifier = Modifier.size(16.dp),
  )
}
