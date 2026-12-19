package com.aura.music.ui.settings

import com.aura.music.ui.theme.auraPalette
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import com.aura.liquidglass.OpticalSwitch as Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.gelPress
import com.aura.lyrics.model.LyricCharsetMode
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricTextOrder
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle
import kotlin.math.roundToInt

@Composable
fun LyricCustomizationScreen(
  config: LyricCustomizationConfig,
  isDarkTheme: Boolean,
  onUpdateConfig: (LyricCustomizationConfig) -> Unit,
  onImportFont: (Uri) -> Unit,
  onRequestOverlayPermission: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val s = LocalAuraStrings.current
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = auraPalette(isDarkTheme).surface
  val accent = MaterialTheme.colorScheme.primary

  val extraFolderPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        val next = (config.extraLyricFolderUris + uri.toString()).distinct()
        onUpdateConfig(config.copy(extraLyricFolderUris = next))
      }
    }

  val fontPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportFont(uri)
    }

  var templatesText by remember(config.filenameTemplates) {
    mutableStateOf(config.filenameTemplates.joinToString("\n"))
  }

  Column(
    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("lyric_settings_back")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back, tint = fg)
      }
      Spacer(Modifier.width(8.dp))
      Text(s.lyricCustomTitle, style = MaterialTheme.typography.headlineMedium, color = fg)
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column {
          Text(s.idleLyrics, style = MaterialTheme.typography.titleMedium)
          Row { listOf(0, 5, 10, 20).forEach { seconds ->
            androidx.compose.material3.TextButton(onClick = { onUpdateConfig(config.copy(immersiveIdleSeconds = seconds)) }) {
              Text((if (seconds == config.immersiveIdleSeconds) "✓ " else "") + if(seconds == 0) "—" else "${seconds}s")
            }
          } }
          SwitchRow(s.idleBars, config.immersiveSystemBars) { onUpdateConfig(config.copy(immersiveSystemBars = it)) }
        }
      }
      item {
        Column {
          val names=s.lyricOptics
          SliderRow("${names[0]} · %.2f".format(config.wordFadeWidth),config.wordFadeWidth,.2f..1.4f) { onUpdateConfig(config.copy(wordFadeWidth=it)) }
          SliderRow("${names[1]} · %.2f".format(config.alignPosition),config.alignPosition,.2f.. .6f) { onUpdateConfig(config.copy(alignPosition=it)) }
          SwitchRow(names[2],config.springScroll) { onUpdateConfig(config.copy(springScroll=it)) }
          SwitchRow(names[3],config.hidePassedLines) { onUpdateConfig(config.copy(hidePassedLines=it)) }
          SwitchRow(names[4],config.showInterludes) { onUpdateConfig(config.copy(showInterludes=it)) }
          SliderRow("${names[5]} · ${config.fluidFps}",config.fluidFps.toFloat(),10f..60f) { onUpdateConfig(config.copy(fluidFps=it.roundToInt())) }
          SliderRow("${names[6]} · %.2f".format(config.renderScale),config.renderScale,.5f..1f) { onUpdateConfig(config.copy(renderScale=it)) }
          SliderRow("${names[7]} · %.2f".format(config.flowSpeed),config.flowSpeed,.25f..2f) { onUpdateConfig(config.copy(flowSpeed=it)) }
          SwitchRow(names[8],config.staticMode) { onUpdateConfig(config.copy(staticMode=it)) }
        }
      }
      // 1. Source Priority Ordering
      item { SwitchRow(s.autoLyrics, config.autoSearchAndApply) { onUpdateConfig(config.copy(autoSearchAndApply = it)) } }
      item {
        GlassSettingsSection(title = s.lyricSourcePriority, icon = Icons.Rounded.Lyrics, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          Text(s.lyricSourcePriorityHint, color = subFg, fontSize = 12.sp)
          config.sourcePriority.forEachIndexed { idx, source ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("${idx + 1}. ${source.localizedTitle(s)}", color = fg, modifier = Modifier.weight(1f), fontSize = 14.sp)
              IconButton(
                onClick = {
                  if (idx > 0) {
                    val m = config.sourcePriority.toMutableList()
                    val item = m.removeAt(idx)
                    m.add(idx - 1, item)
                    onUpdateConfig(config.copy(sourcePriority = m))
                  }
                },
                enabled = idx > 0,
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = fg)
              }
              IconButton(
                onClick = {
                  if (idx < config.sourcePriority.lastIndex) {
                    val m = config.sourcePriority.toMutableList()
                    val item = m.removeAt(idx)
                    m.add(idx + 1, item)
                    onUpdateConfig(config.copy(sourcePriority = m))
                  }
                },
                enabled = idx < config.sourcePriority.lastIndex,
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = fg)
              }
            }
          }
        }
      }

      // 2. Sidecar Directories, Filename Templates & Encoding
      item {
        GlassSettingsSection(title = s.sidecarMatchingTitle, icon = Icons.Rounded.CreateNewFolder, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          LiquidGlassPillButton(
            text = s.addExtraLyricFolder(config.extraLyricFolderUris.size),
            icon = Icons.Rounded.CreateNewFolder,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxWidth(),
            onClick = { extraFolderPicker.launch(null) },
          )
          config.extraLyricFolderUris.forEach { uriStr ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Text(Uri.parse(uriStr).lastPathSegment ?: uriStr, color = fg, fontSize = 12.sp, modifier = Modifier.weight(1f))
              IconButton(onClick = {
                onUpdateConfig(config.copy(extraLyricFolderUris = config.extraLyricFolderUris.filterNot { it == uriStr }))
              }) {
                Icon(Icons.Rounded.Delete, contentDescription = s.deletePackBtn, tint = subFg)
              }
            }
          }
          OutlinedTextField(
            value = templatesText,
            onValueChange = {
              templatesText = it
              val list = it.lines().map { line -> line.trim() }.filter { line -> line.isNotEmpty() }
              if (list.isNotEmpty()) onUpdateConfig(config.copy(filenameTemplates = list))
            },
            label = { Text(s.filenameTemplatesLabel) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
          )
          Text(s.charsetEncoding, color = subFg, fontSize = 12.sp)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LyricCharsetMode.entries.forEach { mode ->
              val selected = config.charsetMode == mode
              Text(
                text = mode.localizedTitle(s),
                color = if (selected) accent else fg,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 12.sp,
                modifier =
                  Modifier
                    .gelPress { onUpdateConfig(config.copy(charsetMode = mode)) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
              )
            }
          }
        }
      }

      // 3. Typography & Animation Physics
      item {
        GlassSettingsSection(title = s.typographyPhysicsTitle, icon = Icons.Rounded.FormatSize, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          LiquidGlassPillButton(
            text = if (config.customFontPath == null) s.importFontBtn else s.replaceFontBtn,
            icon = Icons.Rounded.FontDownload,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxWidth(),
            onClick = { fontPicker.launch(arrayOf("font/*", "*/*")) },
          )

          SliderRow(s.fontSizeLabel(config.fontSizeSp.roundToInt()), config.fontSizeSp, 18f..38f) {
            onUpdateConfig(config.copy(fontSizeSp = it))
          }
          SliderRow(s.fontWeightLabel(config.fontWeightValue), config.fontWeightValue.toFloat(), 400f..900f) {
            onUpdateConfig(config.copy(fontWeightValue = (it / 100f).roundToInt() * 100))
          }
          SliderRow(s.lineSpacingLabel(config.lineSpacingDp.roundToInt()), config.lineSpacingDp, 10f..36f) {
            onUpdateConfig(config.copy(lineSpacingDp = it))
          }
          SliderRow(s.inactiveBlurLabel(config.maxBlurDp), config.maxBlurDp, 0f..12f) {
            onUpdateConfig(config.copy(maxBlurDp = it))
          }
          SliderRow(s.springDampingLabel(config.syllableSpringDamping), config.syllableSpringDamping, 0.45f..0.95f) {
            onUpdateConfig(config.copy(syllableSpringDamping = it))
          }
          SliderRow(s.activeScaleLabel(config.syllableScaleBoost), config.syllableScaleBoost, 1.0f..1.18f) {
            onUpdateConfig(config.copy(syllableScaleBoost = it))
          }
          SwitchRow(s.bgBreathingLabel, config.backgroundBreathingSync) {
            onUpdateConfig(config.copy(backgroundBreathingSync = it))
          }
        }
      }

      // 4. Multi-Language & Display Order
      item {
        GlassSettingsSection(title = s.translationRomanTitle, icon = Icons.Rounded.Translate, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          SwitchRow(s.showTranslationLabel, config.showTranslation) {
            onUpdateConfig(config.copy(showTranslation = it))
          }
          SwitchRow(s.showTranslitLabel, config.showTransliteration) {
            onUpdateConfig(config.copy(showTransliteration = it))
          }
          SliderRow(s.subLineScaleLabel((config.subLineScale * 100).roundToInt()), config.subLineScale, 0.5f..0.9f) {
            onUpdateConfig(config.copy(subLineScale = it))
          }
          LyricTextOrder.entries.forEach { order ->
            val selected = config.textOrder == order
            Row(
              modifier = Modifier.fillMaxWidth().gelPress { onUpdateConfig(config.copy(textOrder = order)) }.padding(vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(order.localizedTitle(s), color = if (selected) accent else fg, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            }
          }
        }
      }

      // 5. System Extensions
      item {
        GlassSettingsSection(title = s.systemExtTitle, icon = Icons.Rounded.PictureInPictureAlt, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          SwitchRow(s.floatingLyricsLabel, config.floatingLyricsEnabled) { wantEnable ->
            if (wantEnable && !Settings.canDrawOverlays(context)) {
              onRequestOverlayPermission()
            } else {
              onUpdateConfig(config.copy(floatingLyricsEnabled = wantEnable))
            }
          }
          if (config.floatingLyricsEnabled) {
            SwitchRow(s.lockFloatingLabel, config.floatingLyricsLocked) {
              onUpdateConfig(config.copy(floatingLyricsLocked = it))
            }
          }
          SwitchRow(s.statusBarLyricsLabel, config.statusBarLyricsEnabled) {
            onUpdateConfig(config.copy(statusBarLyricsEnabled = it))
          }
        }
      }
    }
  }
}

@Composable
private fun SliderRow(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column {
    Text(label, color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Slider(value = value, onValueChange = onValueChange, valueRange = range)
  }
}

@Composable
private fun SwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
