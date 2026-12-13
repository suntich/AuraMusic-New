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
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.Palette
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
import com.aura.music.data.AppearanceMode
import com.aura.music.data.AuraSettingsState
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
  onSetAppearance: (AppearanceMode) -> Unit,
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
  onOpenLyricCustomization: () -> Unit,
  onOpenPluginManager: () -> Unit,
  onOpenAutoMixModels: () -> Unit,
) {
  val context = LocalContext.current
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
      Text(text = "我的与控制中心", style = MaterialTheme.typography.displaySmall, color = fg)
      Text(
        text = "曲库统计 · 专辑动态封面缓存 · 个性化外观与高级音频控制台",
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
        StatMetricBlock(value = "$totalTracksCount", label = "本机曲目", accent = accent, fg = fg)
        StatMetricBlock(value = "$totalAlbumsCount", label = "专辑库包", accent = accent, fg = fg)
        StatMetricBlock(value = "$cachedAnimatedAlbumsCount", label = "动态封面缓存", accent = accent, fg = fg)
        StatMetricBlock(value = "$analyzedCount", label = "AutoMix 分析", accent = accent, fg = fg)
      }
    }

    // 高级控制台导航
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsNavCard(
          title = "歌词定制中心",
          subtitle = "TTML/LRC 优先级、自定义字体、非激活模糊景深、译音序与悬浮歌词",
          icon = Icons.Rounded.Lyrics,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_lyric_customization",
          onClick = onOpenLyricCustomization,
        )
        SettingsNavCard(
          title = "Lyrico 插件生态",
          subtitle = "已安装 $pluginCount 个插件 · QuickJS-ng 沙箱与外部 .js/.zip 导入",
          icon = Icons.Rounded.Extension,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
          testTag = "nav_plugin_manager",
          onClick = onOpenPluginManager,
        )
        SettingsNavCard(
          title = "Auto Mix 与 ONNX 模型中心",
          subtitle = "已分析 $analyzedCount/$totalTracksCount 首 · 双轨节拍对齐与 Silero VAD 模型",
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
        title = "动态专辑封面与取色",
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
            Text("自动探测并缓存动态专辑封面", color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("播放时联网检测公开库动画封面并缓存为本地 .mp4", color = subFg, fontSize = 12.sp)
          }
          Switch(checked = settings.autoAnimatedArtwork, onCheckedChange = onSetAutoAnimatedArtwork)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("全局专辑封面取色主题", color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("从正在播放的专辑封面提取四色主题同步至首页与控件", color = subFg, fontSize = 12.sp)
          }
          Switch(checked = settings.dynamicAlbumTheme, onCheckedChange = onSetDynamicAlbumTheme)
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = "批量补全动态封面",
            icon = Icons.Rounded.AutoAwesome,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.weight(1f),
            onClick = onBatchDetectAnimatedCovers,
          )
          LiquidGlassPillButton(
            text = "清理 (${"%.1f".format(animatedCacheSizeMb)}MB)",
            icon = Icons.Rounded.CleaningServices,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f),
            onClick = onClearAnimatedCache,
          )
        }
      }
    }

    // 液态玻璃外观
    item {
      GlassSettingsSection(title = "液态玻璃外观", icon = Icons.Rounded.Palette, cardTint = cardTint, isDarkTheme = isDarkTheme) {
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
              Text("使用中", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // Lyrico 歌词保存策略
    item {
      GlassSettingsSection(title = "Lyrico 歌词保存策略", icon = Icons.Rounded.AutoAwesome, cardTint = cardTint, isDarkTheme = isDarkTheme) {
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
              Text("默认", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // 本机扫描与 SAF 音乐文件夹
    item {
      GlassSettingsSection(title = "本机音乐来源与文件夹", icon = Icons.Rounded.CreateNewFolder, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        LiquidGlassPillButton(
          text = "一键扫描设备本机音乐 (MediaStore)",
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
          Text("尚未额外指定 SAF 文件夹，可直接使用上方全盘媒体库扫描。", color = subFg, fontSize = 12.sp)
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
                Icon(Icons.Rounded.Delete, contentDescription = "移除文件夹", tint = subFg)
              }
            }
          }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = "添加文件夹",
            icon = Icons.Rounded.CreateNewFolder,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f),
            onClick = { folderPicker.launch(null) },
          )
          LiquidGlassPillButton(
            text = "全量刷新",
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
      GlassSettingsSection(title = "智能艺人分割规则", icon = Icons.Rounded.Lyrics, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        Text(
          "分隔符（英文逗号分隔）与白名单例外（每行一个，如 Guns N' Roses）：",
          color = subFg,
          fontSize = 12.sp,
        )
        OutlinedTextField(
          value = delimitersInput,
          onValueChange = { delimitersInput = it },
          label = { Text("分隔符") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
        )
        OutlinedTextField(
          value = whitelistInput,
          onValueChange = { whitelistInput = it },
          label = { Text("白名单乐队 / 艺人") },
          modifier = Modifier.fillMaxWidth(),
          minLines = 3,
          maxLines = 5,
        )
        LiquidGlassPillButton(
          text = "保存并应用规则",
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
