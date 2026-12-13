package com.aura.music.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.AppLanguage
import com.aura.music.data.AppearanceMode
import com.aura.music.data.AuraSettingsState
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedSub
import com.aura.music.ui.i18n.localizedTitle
import com.aura.plugin.LyricoSaveStrategy

@Composable
fun SettingsScreen(
  settings: AuraSettingsState,
  pluginCount: Int,
  analyzedCount: Int,
  totalTracksCount: Int,
  totalAlbumsCount: Int,
  cachedAnimatedAlbumsCount: Int,
  animatedCacheSizeMb: Float,
  isDarkTheme: Boolean,
  listState: LazyListState,
  onSetLanguage: (AppLanguage) -> Unit,
  onSetAppearance: (AppearanceMode) -> Unit,
  onSetCoverStyle: (HalcyonCoverStyle) -> Unit,
  onSetAutoAnimatedArtwork: (Boolean) -> Unit,
  onSetDynamicAlbumTheme: (Boolean) -> Unit,
  onSetSaveStrategy: (LyricoSaveStrategy) -> Unit,
  onScanMediaStore: () -> Unit,
  onAddFolder: (Uri) -> Unit,
  onRemoveFolder: (String) -> Unit,
  onRescanLibrary: (Boolean) -> Unit,
  onBatchDetectAnimatedCovers: () -> Unit,
  onClearAnimatedCache: () -> Unit,
  onUpdateArtistRules: (List<String>, List<String>) -> Unit,
  onOpenAiSettings: () -> Unit,
  onOpenLyricCustomization: () -> Unit,
  onOpenPluginManager: () -> Unit,
  onOpenAutoMixModels: () -> Unit,
) {
  val context = LocalContext.current
  val s = LocalAuraStrings.current
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)
  val accent = MaterialTheme.colorScheme.primary

  val audioPermission =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }

  val hasMediaPermission =
    ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) onScanMediaStore()
    }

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
    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 195.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(text = s.settingsTitle, style = MaterialTheme.typography.displaySmall, color = fg)
      Text(
        text = s.settingsSubtitle,
        color = subFg,
        fontSize = 12.sp,
      )
    }

    // 个人曲库与专辑库包统计总览
    item {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(
              style = LiquidGlassStyle(cornerRadius = 24.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
            )
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        StatMetricBlock(value = "$totalTracksCount", label = s.statTracks, accent = accent, fg = fg)
        StatMetricBlock(value = "$totalAlbumsCount", label = s.statAlbums, accent = accent, fg = fg)
        StatMetricBlock(value = "$cachedAnimatedAlbumsCount", label = s.statAnimatedCovers, accent = accent, fg = fg)
        StatMetricBlock(value = "$analyzedCount", label = s.statAutoMix, accent = accent, fg = fg)
      }
    }

    // 语言切换（简体中文 / English / 日本語）
    item {
      GlassSettingsSection(
        title = s.languageSectionTitle,
        icon = Icons.Rounded.Language,
        cardTint = cardTint,
        isDarkTheme = isDarkTheme,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AppLanguage.entries.forEach { lang ->
            val selected = settings.appLanguage == lang
            LiquidGlassPillButton(
              text = lang.nativeName,
              isDarkTheme = isDarkTheme,
              highlighted = selected,
              modifier = Modifier.weight(1f).testTag("lang_btn_${lang.code}"),
              onClick = { onSetLanguage(lang) },
            )
          }
        }
      }
    }

    // 高级控制台导航
    item {
      val activeAi = settings.activeAiProfile
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsNavCard(
          title = s.aiHubTitle,
          subtitle = s.aiHubSubtitle(activeAi?.name ?: "OpenAI", activeAi?.selectedModel.orEmpty()),
          icon = Icons.Rounded.Psychology,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_ai_settings",
          onClick = onOpenAiSettings,
        )
        SettingsNavCard(
          title = s.lyricCustomTitle,
          subtitle = s.lyricCustomSubtitle,
          icon = Icons.Rounded.Lyrics,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_lyric_customization",
          onClick = onOpenLyricCustomization,
        )
        SettingsNavCard(
          title = s.pluginMgrTitle,
          subtitle = s.pluginMgrSubtitle(
            pluginCount,
            settings.lyricoMinMatchScore,
            settings.lyricoPreferredFormat.formatKey.uppercase(),
          ),
          icon = Icons.Rounded.Extension,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_plugin_manager",
          onClick = onOpenPluginManager,
        )
        SettingsNavCard(
          title = s.autoMixTitle,
          subtitle = s.autoMixSubtitle(settings.backgroundAnalysisStrategy.localizedTitle(s), analyzedCount),
          icon = Icons.Rounded.GraphicEq,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_automix_models",
          onClick = onOpenAutoMixModels,
        )
      }
    }

    // 专辑库包 & 动态封面缓存管理
    item {
      GlassSettingsSection(
        title = s.animatedArtworkSection,
        icon = Icons.Rounded.MotionPhotosAuto,
        cardTint = cardTint,
        isDarkTheme = isDarkTheme,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(s.autoDetectAnimatedTitle, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(s.autoDetectAnimatedDesc, color = subFg, fontSize = 12.sp)
          }
          Switch(checked = settings.autoAnimatedArtwork, onCheckedChange = onSetAutoAnimatedArtwork)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(s.dynamicThemeTitle, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(s.dynamicThemeDesc, color = subFg, fontSize = 12.sp)
          }
          Switch(checked = settings.dynamicAlbumTheme, onCheckedChange = onSetDynamicAlbumTheme)
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = s.batchDetectCoversBtn,
            icon = Icons.Rounded.AutoAwesome,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.weight(1f),
            onClick = onBatchDetectAnimatedCovers,
          )
          LiquidGlassPillButton(
            text = s.clearCacheBtn(animatedCacheSizeMb),
            icon = Icons.Rounded.CleaningServices,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f),
            onClick = onClearAnimatedCache,
          )
        }
      }
    }

    // 液态玻璃外观与封面展示
    item {
      GlassSettingsSection(title = s.appearanceSection, icon = Icons.Rounded.Palette, cardTint = cardTint, isDarkTheme = isDarkTheme) {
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
              Text(mode.localizedTitle(s), color = if (selected) accent else fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(mode.localizedSub(s), color = subFg, fontSize = 12.sp)
            }
            if (selected) {
              Text(s.inUse, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }

        Spacer(Modifier.height(6.dp))
        Text(s.coverStyleLabel, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          HalcyonCoverStyle.entries.forEach { style ->
            val selected = settings.coverStyle == style
            LiquidGlassPillButton(
              text = style.localizedTitle(s),
              isDarkTheme = isDarkTheme,
              highlighted = selected,
              modifier = Modifier.weight(1f),
              onClick = { onSetCoverStyle(style) },
            )
          }
        }
      }
    }

    // Lyrico 歌词保存策略
    item {
      GlassSettingsSection(title = s.lyricoSaveSection, icon = Icons.Rounded.AutoAwesome, cardTint = cardTint, isDarkTheme = isDarkTheme) {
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
              Text(strat.localizedTitle(s), color = if (selected) accent else fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(strat.localizedSub(s), color = subFg, fontSize = 12.sp)
            }
            if (selected) {
              Text(s.defaultLabel, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // 本机扫描与 SAF 音乐文件夹
    item {
      GlassSettingsSection(title = s.musicSourceSection, icon = Icons.Rounded.CreateNewFolder, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        LiquidGlassPillButton(
          text = s.oneTapScanMediaStore,
          icon = Icons.Rounded.Refresh,
          isDarkTheme = isDarkTheme,
          highlighted = true,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            if (hasMediaPermission) onScanMediaStore() else permissionLauncher.launch(audioPermission)
          },
        )
        Spacer(Modifier.height(4.dp))
        if (settings.musicFolderUris.isEmpty()) {
          Text(s.noSafFoldersHint, color = subFg, fontSize = 12.sp)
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
                Icon(Icons.Rounded.Delete, contentDescription = s.deletePackBtn, tint = subFg)
              }
            }
          }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = s.addFolderBtn,
            icon = Icons.Rounded.CreateNewFolder,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f),
            onClick = { folderPicker.launch(null) },
          )
          LiquidGlassPillButton(
            text = s.fullRefreshBtn,
            icon = Icons.Rounded.Refresh,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f),
            onClick = { onRescanLibrary(hasMediaPermission) },
          )
        }
      }
    }

    // 智能艺人分割规则
    item {
      GlassSettingsSection(title = s.artistRuleSection, icon = Icons.Rounded.Lyrics, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        OutlinedTextField(
          value = delimitersInput,
          onValueChange = { delimitersInput = it },
          label = { Text(s.delimitersFieldLabel) },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
        )
        OutlinedTextField(
          value = whitelistInput,
          onValueChange = { whitelistInput = it },
          label = { Text(s.whitelistFieldLabel) },
          modifier = Modifier.fillMaxWidth(),
          minLines = 3,
          maxLines = 5,
        )
        LiquidGlassPillButton(
          text = s.saveApplyRulesBtn,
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
private fun StatMetricBlock(value: String, label: String, accent: Color, fg: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, color = accent, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    Text(label, color = fg.copy(alpha = 0.72f), fontSize = 11.sp)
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
