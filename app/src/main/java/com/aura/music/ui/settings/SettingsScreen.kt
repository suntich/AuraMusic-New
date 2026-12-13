package com.aura.music.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.AppearanceMode
import com.aura.music.data.AuraSettingsState
import com.aura.plugin.LyricoSaveStrategy

@Composable
fun SettingsScreen(
  settings: AuraSettingsState,
  pluginCount: Int,
  analyzedCount: Int,
  totalTracksCount: Int,
  isDarkTheme: Boolean,
  listState: LazyListState,
  onSetAppearance: (AppearanceMode) -> Unit,
  onSetSaveStrategy: (LyricoSaveStrategy) -> Unit,
  onAddFolder: (Uri) -> Unit,
  onRemoveFolder: (String) -> Unit,
  onRescanLibrary: () -> Unit,
  onUpdateArtistRules: (List<String>, List<String>) -> Unit,
  onOpenLyricCustomization: () -> Unit,
  onOpenPluginManager: () -> Unit,
  onOpenAutoMixModels: () -> Unit,
) {
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)
  val accent = MaterialTheme.colorScheme.primary

  val folderPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) onAddFolder(uri)
    }

  var delimitersInput by remember(settings.artistDelimiters) {
    mutableStateOf(settings.artistDelimiters.joinToString(", "))
  }
  var whitelistInput by remember(settings.artistWhitelist) {
    mutableStateOf(settings.artistWhitelist.joinToString("\n"))
  }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("settings_lazy_column"),
    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 190.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(text = "Settings", style = MaterialTheme.typography.displaySmall, color = fg)
    }

    // Core Consoles Navigation
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsNavCard(
          title = "Lyric Customization Center",
          subtitle = "TTML/LRC priority, fonts, blur depth, translation order & floating lyrics",
          icon = Icons.Rounded.Lyrics,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_lyric_customization",
          onClick = onOpenLyricCustomization,
        )
        SettingsNavCard(
          title = "Lyrico Plugin Ecosystem",
          subtitle = "$pluginCount plugin(s) installed · QuickJS-ng runtime & dynamic config",
          icon = Icons.Rounded.Extension,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_plugin_manager",
          onClick = onOpenPluginManager,
        )
        SettingsNavCard(
          title = "Auto Mix & ONNX Model Center",
          subtitle = "$analyzedCount/$totalTracksCount tracks analyzed · Dual-deck beatmatch & Silero VAD",
          icon = Icons.Rounded.GraphicEq,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_automix_models",
          onClick = onOpenAutoMixModels,
        )
      }
    }

    // Liquid Glass Appearance
    item {
      GlassSettingsSection(title = "Liquid Glass Appearance", icon = Icons.Rounded.Palette, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        AppearanceMode.entries.forEach { mode ->
          val selected = settings.appearanceMode == mode
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .gelPress { onSetAppearance(mode) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(mode.displayName, color = if (selected) accent else fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(mode.subtitle, color = subFg, fontSize = 12.sp)
            }
            if (selected) {
              Text("Active", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // Lyrico Auto-Match Save Strategy
    item {
      GlassSettingsSection(title = "Lyrico Save Policy", icon = Icons.Rounded.AutoAwesome, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        LyricoSaveStrategy.entries.forEach { strat ->
          val selected = settings.lyricoSaveStrategy == strat
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .gelPress { onSetSaveStrategy(strat) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strat.displayName, color = if (selected) accent else fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(strat.subtitle, color = subFg, fontSize = 12.sp)
            }
            if (selected) {
              Text("Default", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // Music Folders & Rescan
    item {
      GlassSettingsSection(title = "Local Music Folders", icon = Icons.Rounded.CreateNewFolder, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        if (settings.musicFolderUris.isEmpty()) {
          Text("No external folders added yet.", color = subFg, fontSize = 13.sp)
        } else {
          settings.musicFolderUris.forEach { uriStr ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = Uri.parse(uriStr).lastPathSegment ?: uriStr,
                color = fg,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { onRemoveFolder(uriStr) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Remove folder", tint = subFg)
              }
            }
          }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = "Add Folder",
            icon = Icons.Rounded.CreateNewFolder,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.weight(1f),
            onClick = { folderPicker.launch(null) },
          )
          LiquidGlassPillButton(
            text = "Rescan",
            icon = Icons.Rounded.Refresh,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f),
            onClick = onRescanLibrary,
          )
        }
      }
    }

    // Smart Artist Splitting Rules
    item {
      GlassSettingsSection(title = "Smart Artist Splitting", icon = Icons.Rounded.Lyrics, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        Text(
          "Delimiters (comma-separated) and Whitelist Exceptions (one per line):",
          color = subFg,
          fontSize = 12.sp,
        )
        OutlinedTextField(
          value = delimitersInput,
          onValueChange = { delimitersInput = it },
          label = { Text("Delimiters") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
        )
        OutlinedTextField(
          value = whitelistInput,
          onValueChange = { whitelistInput = it },
          label = { Text("Whitelist Exceptions (e.g., Guns N' Roses)") },
          modifier = Modifier.fillMaxWidth(),
          minLines = 3,
          maxLines = 5,
        )
        LiquidGlassPillButton(
          text = "Apply Artist Rules",
          isDarkTheme = isDarkTheme,
          highlighted = true,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            val delims = delimitersInput.split(",").map { it.trimEnd() }.filter { it.isNotEmpty() }
            val wl = whitelistInput.lines().map { it.trim() }.filter { it.isNotEmpty() }
            onUpdateArtistRules(delims, wl)
          },
        )
      }
    }
  }
}

@Composable
private fun SettingsNavCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  cardTint: Color,
  isDarkTheme: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  val fg = AdaptiveLuminance.adaptiveForeground(cardTint)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .liquidGlass(
          style = LiquidGlassStyle(cornerRadius = 22.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
        )
        .gelPress(onClick = onClick)
        .padding(16.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
    Spacer(Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
      Text(subtitle, color = fg.copy(alpha = 0.68f), fontSize = 12.sp, lineHeight = 16.sp)
    }
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = fg.copy(alpha = 0.6f))
  }
}

@Composable
fun GlassSettingsSection(
  title: String,
  icon: ImageVector,
  cardTint: Color,
  isDarkTheme: Boolean,
  content: @Composable () -> Unit,
) {
  val fg = AdaptiveLuminance.adaptiveForeground(cardTint)
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .liquidGlass(
          style = LiquidGlassStyle(cornerRadius = 24.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
        )
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(8.dp))
      Text(title, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
    content()
  }
}
