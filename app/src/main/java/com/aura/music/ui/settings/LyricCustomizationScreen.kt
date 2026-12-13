package com.aura.music.ui.settings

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
import androidx.compose.material3.Switch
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
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)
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
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = fg)
      }
      Spacer(Modifier.width(8.dp))
      Text("Lyric Customization", style = MaterialTheme.typography.headlineMedium, color = fg)
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Source Priority Ordering
      item {
        GlassSettingsSection(title = "Lyric Source Priority", icon = Icons.Rounded.Lyrics, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          Text("Higher items are checked first when resolving track lyrics.", color = subFg, fontSize = 12.sp)
          config.sourcePriority.forEachIndexed { idx, source ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("${idx + 1}. ${source.displayName}", color = fg, modifier = Modifier.weight(1f), fontSize = 14.sp)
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
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", tint = fg)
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
                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", tint = fg)
              }
            }
          }
        }
      }

      // 2. Sidecar Directories, Filename Templates & Encoding
      item {
        GlassSettingsSection(title = "Sidecar Matching & Encoding", icon = Icons.Rounded.CreateNewFolder, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          LiquidGlassPillButton(
            text = "Add Extra Lyric Folder (${config.extraLyricFolderUris.size})",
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
                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = subFg)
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
            label = { Text("Filename Templates ({artist} - {title})") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
          )
          Text("Charset Encoding", color = subFg, fontSize = 12.sp)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LyricCharsetMode.entries.forEach { mode ->
              val selected = config.charsetMode == mode
              Text(
                text = mode.displayName,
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
        GlassSettingsSection(title = "Typography & Physics", icon = Icons.Rounded.FormatSize, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          LiquidGlassPillButton(
            text = if (config.customFontPath == null) "Import Local .ttf / .otf Font" else "Replace Custom Font",
            icon = Icons.Rounded.FontDownload,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxWidth(),
            onClick = { fontPicker.launch(arrayOf("font/*", "*/*")) },
          )

          SliderRow("Font Size: ${config.fontSizeSp.roundToInt()} sp", config.fontSizeSp, 18f..38f) {
            onUpdateConfig(config.copy(fontSizeSp = it))
          }
          SliderRow("Font Weight: ${config.fontWeightValue}", config.fontWeightValue.toFloat(), 400f..900f) {
            onUpdateConfig(config.copy(fontWeightValue = (it / 100f).roundToInt() * 100))
          }
          SliderRow("Line Spacing: ${config.lineSpacingDp.roundToInt()} dp", config.lineSpacingDp, 10f..36f) {
            onUpdateConfig(config.copy(lineSpacingDp = it))
          }
          SliderRow("Inactive Depth Blur: ${"%.1f".format(config.maxBlurDp)} dp", config.maxBlurDp, 0f..12f) {
            onUpdateConfig(config.copy(maxBlurDp = it))
          }
          SliderRow("Syllable Spring Damping: ${"%.2f".format(config.syllableSpringDamping)}", config.syllableSpringDamping, 0.45f..0.95f) {
            onUpdateConfig(config.copy(syllableSpringDamping = it))
          }
          SliderRow("Active Scale Boost: ${"%.2f".format(config.syllableScaleBoost)}x", config.syllableScaleBoost, 1.0f..1.18f) {
            onUpdateConfig(config.copy(syllableScaleBoost = it))
          }
          SwitchRow("Background Audio-Reactive Breathing", config.backgroundBreathingSync) {
            onUpdateConfig(config.copy(backgroundBreathingSync = it))
          }
        }
      }

      // 4. Multi-Language & Display Order
      item {
        GlassSettingsSection(title = "Translation & Romanization", icon = Icons.Rounded.Translate, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          SwitchRow("Show Translation Line", config.showTranslation) {
            onUpdateConfig(config.copy(showTranslation = it))
          }
          SwitchRow("Show Transliteration / Romanization", config.showTransliteration) {
            onUpdateConfig(config.copy(showTransliteration = it))
          }
          SliderRow("Sub-line Scale: ${(config.subLineScale * 100).roundToInt()}%", config.subLineScale, 0.5f..0.9f) {
            onUpdateConfig(config.copy(subLineScale = it))
          }
          LyricTextOrder.entries.forEach { order ->
            val selected = config.textOrder == order
            Row(
              modifier = Modifier.fillMaxWidth().gelPress { onUpdateConfig(config.copy(textOrder = order)) }.padding(vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(order.displayName, color = if (selected) accent else fg, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            }
          }
        }
      }

      // 5. System Extensions (Floating Glass Lyrics & Status Bar Broadcast)
      item {
        GlassSettingsSection(title = "System Lyric Extensions", icon = Icons.Rounded.PictureInPictureAlt, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          SwitchRow("Floating Liquid Glass Lyrics Window", config.floatingLyricsEnabled) { wantEnable ->
            if (wantEnable && !Settings.canDrawOverlays(context)) {
              onRequestOverlayPermission()
            } else {
              onUpdateConfig(config.copy(floatingLyricsEnabled = wantEnable))
            }
          }
          if (config.floatingLyricsEnabled) {
            SwitchRow("Lock Floating Window (Anti-Misstouch)", config.floatingLyricsLocked) {
              onUpdateConfig(config.copy(floatingLyricsLocked = it))
            }
          }
          SwitchRow("Status Bar Lyrics (ColorOS Fluid Cloud / Flyme)", config.statusBarLyricsEnabled) {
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
