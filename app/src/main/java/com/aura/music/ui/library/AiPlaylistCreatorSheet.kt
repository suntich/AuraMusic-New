package com.aura.music.ui.library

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.TrackEntity
import com.aura.music.ui.i18n.LocalAuraStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiPlaylistCreatorSheet(
  tracks: List<TrackEntity>,
  activeAiLabel: String?,
  isGenerating: Boolean,
  isDarkTheme: Boolean,
  onCreateManualPlaylist: (String, List<String>) -> Unit,
  onGenerateAiPlaylist: (String, Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val sheetBg = if (isDarkTheme) Color(0xFF121520) else Color(0xFFF6F8FC)
  val cardTint = if (isDarkTheme) Color(0xB81E2332) else Color(0xE8FFFFFF)
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.65f)
  val accent = MaterialTheme.colorScheme.primary

  var useAiMode by remember { mutableStateOf(true) }
  var aiPrompt by remember { mutableStateOf("") }
  var desiredCount by remember { mutableIntStateOf(12) }

  var manualName by remember { mutableStateOf("") }
  val selectedTrackIds = remember { mutableStateListOf<String>() }

  ModalBottomSheet(
    onDismissRequest = { if (!isGenerating) onDismiss() },
    containerColor = sheetBg,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(s.playlistCreatorTitle, color = fg, fontSize = 19.sp, fontWeight = FontWeight.Bold)
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LiquidGlassPillButton(
          text = s.playlistTabAi,
          icon = Icons.Rounded.Psychology,
          isDarkTheme = isDarkTheme,
          highlighted = useAiMode,
          modifier = Modifier.weight(1f).testTag("playlist_tab_ai"),
          onClick = { useAiMode = true },
        )
        LiquidGlassPillButton(
          text = s.playlistTabManual,
          icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
          isDarkTheme = isDarkTheme,
          highlighted = !useAiMode,
          modifier = Modifier.weight(1f).testTag("playlist_tab_manual"),
          onClick = { useAiMode = false },
        )
      }

      if (useAiMode) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 14.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
              )
              .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Rounded.Psychology, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text =
              if (activeAiLabel != null) "${s.playlistAiReadyBadge}$activeAiLabel"
              else s.playlistAiFallbackHint,
            color = subFg,
            fontSize = 12.sp,
            lineHeight = 16.sp,
          )
        }

        OutlinedTextField(
          value = aiPrompt,
          onValueChange = { aiPrompt = it },
          label = { Text(s.playlistPromptLabel) },
          placeholder = { Text(s.playlistPromptPlaceholder, fontSize = 12.sp) },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("ai_playlist_prompt_input"),
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          s.playlistSuggestedPrompts.forEach { presetPrompt ->
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(fg.copy(alpha = 0.08f))
                  .gelPress { aiPrompt = presetPrompt }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(presetPrompt, color = fg.copy(alpha = 0.85f), fontSize = 11.sp)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(s.playlistCountLabel, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(8, 12, 20, 30).forEach { count ->
              val selected = desiredCount == count
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
                    .gelPress { desiredCount = count }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Text(
                  text = "$count",
                  color = if (selected) accent else fg,
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
              }
            }
          }
        }

        if (isGenerating) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = accent)
            Spacer(Modifier.width(10.dp))
            Text(s.playlistGeneratingBtn, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        } else {
          LiquidGlassPillButton(
            text = s.playlistGenerateBtn,
            icon = Icons.Rounded.AutoAwesome,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("ai_playlist_generate_btn"),
            onClick = { onGenerateAiPlaylist(aiPrompt, desiredCount) },
          )
        }
      } else {
        OutlinedTextField(
          value = manualName,
          onValueChange = { manualName = it },
          label = { Text(s.playlistNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("manual_playlist_name_input"),
        )
        Text(
          text = "${s.playlistSelectTracksHint} (${selectedTrackIds.size})",
          color = subFg,
          fontSize = 12.sp,
        )
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
          contentPadding = PaddingValues(vertical = 2.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(tracks.distinctBy { it.id }, key = { it.id }) { track ->
            val checked = selectedTrackIds.contains(track.id)
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (checked) accent.copy(alpha = 0.16f) else fg.copy(alpha = 0.05f))
                  .gelPress {
                    if (checked) selectedTrackIds.remove(track.id) else selectedTrackIds.add(track.id)
                  }
                  .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (checked) accent else subFg,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = subFg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
        LiquidGlassPillButton(
          text = s.playlistCreateManualBtn,
          icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
          isDarkTheme = isDarkTheme,
          highlighted = manualName.isNotBlank() && selectedTrackIds.isNotEmpty(),
          modifier = Modifier.fillMaxWidth().testTag("manual_playlist_create_btn"),
          onClick = {
            if (manualName.isNotBlank()) {
              onCreateManualPlaylist(manualName.trim(), selectedTrackIds.toList())
              onDismiss()
            }
          },
        )
      }

      Spacer(Modifier.height(10.dp))
    }
  }
}
