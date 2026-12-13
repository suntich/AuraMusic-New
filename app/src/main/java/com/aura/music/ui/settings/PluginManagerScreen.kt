package com.aura.music.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.AuraSettingsState
import com.aura.music.data.PreferredLyricFormat
import com.aura.music.qq.QqSessionState
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedSub
import com.aura.music.ui.i18n.localizedTitle
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.LyricoSaveStrategy
import com.aura.plugin.PluginConfigField
import com.aura.plugin.PluginLyricResult
import com.aura.plugin.PluginSongMatch
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PluginManagerScreen(
  plugins: List<InstalledLyricoPlugin>,
  settings: AuraSettingsState,
  qqSession: QqSessionState = QqSessionState(),
  isDarkTheme: Boolean,
  onImportPlugin: (Uri) -> Unit,
  onToggleEnabled: (String, Boolean) -> Unit,
  onMovePriority: (Int, Int) -> Unit,
  onUpdateConfig: (String, String, String) -> Unit,
  onRemovePlugin: (String) -> Unit,
  onResetBuiltins: () -> Unit,
  onSetPreferredFormat: (PreferredLyricFormat) -> Unit,
  onSetSaveStrategy: (LyricoSaveStrategy) -> Unit,
  onSetMatchPreferences: (Boolean, Int) -> Unit,
  onTestPlugin: suspend (String, String, String) -> Result<Pair<List<PluginSongMatch>, PluginLyricResult?>>,
  onOpenQqMusic: () -> Unit = {},
  onBack: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val accent = MaterialTheme.colorScheme.primary
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)
  val expandedStates = remember { mutableStateMapOf<String, Boolean>() }
  val scope = rememberCoroutineScope()

  var testingPlugin by remember { mutableStateOf<InstalledLyricoPlugin?>(null) }
  var testTitle by remember { mutableStateOf("稻香") }
  var testArtist by remember { mutableStateOf("周杰伦") }
  var isTesting by remember { mutableStateOf(false) }
  var testOutput by remember { mutableStateOf<String?>(null) }

  val pluginPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportPlugin(uri)
    }

  Column(
    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("plugin_mgr_back")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back, tint = fg)
      }
      Spacer(Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(s.pluginMgrTitle, style = MaterialTheme.typography.headlineMedium, color = fg)
        Text(
          text = s.pluginMgrHeaderSub,
          color = subFg,
          fontSize = 11.sp,
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Halcyon QQ Music Source Plugin Card
      item {
        GlassSettingsSection(
          title = s.qqSectionTitle,
          icon = if (qqSession.isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.QrCode2,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
        ) {
          Text(s.qqPluginTitle, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          Text(
            text =
              if (qqSession.isLoggedIn) "${qqSession.nickname} · ${qqSession.preferredQuality.localizedLabel(s)} · ${s.qqConnectedSub}"
              else s.qqDisconnectedSub,
            color = if (qqSession.isLoggedIn) Color(0xFF10B981) else subFg,
            fontSize = 12.sp,
            lineHeight = 16.sp,
          )
          LiquidGlassPillButton(
            text = s.qqManageBtn,
            icon = Icons.Rounded.QrCode2,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("plugin_open_qq_music_btn"),
            onClick = onOpenQqMusic,
          )
        }
      }

      // 导入与恢复内置插件
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = s.importPluginBtn,
            icon = Icons.Rounded.Add,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.weight(1f).testTag("import_lyrico_plugin_btn"),
            onClick = { pluginPicker.launch(arrayOf("*/*")) },
          )
          LiquidGlassPillButton(
            text = s.resetBuiltinPluginsBtn,
            icon = Icons.Rounded.RestartAlt,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.testTag("reset_builtin_plugins_btn"),
            onClick = onResetBuiltins,
          )
        }
      }

      // 首选抓取歌词格式（TTML 默认最先获取）+ 全局写回策略
      item {
        GlassSettingsSection(
          title = s.globalMatchSection,
          icon = Icons.Rounded.Tune,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
        ) {
          Text(s.preferredFormatTitle, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            PreferredLyricFormat.entries.forEach { fmt ->
              val selected = settings.lyricoPreferredFormat == fmt
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
                    .gelPress { onSetPreferredFormat(fmt) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("preferred_format_${fmt.formatKey}"),
              ) {
                Text(
                  text = fmt.localizedTitle(s),
                  color = if (selected) accent else fg,
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
              }
            }
          }
          Text(settings.lyricoPreferredFormat.localizedSub(s), color = subFg, fontSize = 11.sp)

          Spacer(Modifier.height(6.dp))
          Text(s.lyricoSaveSection, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LyricoSaveStrategy.entries.forEach { strat ->
              val selected = settings.lyricoSaveStrategy == strat
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
                    .gelPress { onSetSaveStrategy(strat) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
              ) {
                Text(
                  text = strat.localizedTitle(s),
                  color = if (selected) accent else fg,
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
              }
            }
          }
          Text(settings.lyricoSaveStrategy.localizedSub(s), color = subFg, fontSize = 11.sp)

          Spacer(Modifier.height(4.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(s.autoFetchCoverTitle, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
              Text(s.autoFetchCoverDesc, color = subFg, fontSize = 11.sp)
            }
            Switch(
              checked = settings.lyricoAutoFetchCover,
              onCheckedChange = { onSetMatchPreferences(it, settings.lyricoMinMatchScore) },
            )
          }

          Text(
            text = s.minConfidenceLabel(settings.lyricoMinMatchScore),
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
          )
          Text(
            text = s.minConfidenceHint,
            color = subFg,
            fontSize = 11.sp,
          )
          Slider(
            value = settings.lyricoMinMatchScore.toFloat(),
            onValueChange = { onSetMatchPreferences(settings.lyricoAutoFetchCover, it.roundToInt()) },
            valueRange = 20f..85f,
            steps = 12,
          )
        }
      }

      // 已安装插件列表 + 详细参数面板
      itemsIndexed(plugins, key = { _, p -> p.manifest.id }) { idx, plugin ->
        val cardFg = AdaptiveLuminance.adaptiveForeground(cardTint)
        val isExpanded = expandedStates[plugin.manifest.id] ?: (idx == 0)
        val isBuiltin = plugin.manifest.id.endsWith(".builtin")

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 22.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
              )
              .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Extension, contentDescription = null, tint = accent)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "#${idx + 1} ${plugin.manifest.name}",
                color = cardFg,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
              )
              Text(
                text = "v${plugin.manifest.versionName} · ${plugin.manifest.author}",
                color = cardFg.copy(alpha = 0.68f),
                fontSize = 12.sp,
              )
            }
            Switch(
              checked = plugin.enabled,
              onCheckedChange = { onToggleEnabled(plugin.manifest.id, it) },
            )
          }

          if (plugin.manifest.description.isNotBlank()) {
            Text(
              text = plugin.manifest.description,
              color = cardFg.copy(alpha = 0.78f),
              fontSize = 12.sp,
              lineHeight = 16.sp,
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            (plugin.manifest.capabilities + plugin.manifest.supportedFormats).distinct().forEach { tag ->
              Text(
                text = tag.uppercase(),
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
              onClick = { if (idx > 0) onMovePriority(idx, idx - 1) },
              enabled = idx > 0,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = cardFg)
            }
            IconButton(
              onClick = { if (idx < plugins.lastIndex) onMovePriority(idx, idx + 1) },
              enabled = idx < plugins.lastIndex,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = cardFg)
            }

            LiquidGlassPillButton(
              text = s.testSearchBtn,
              icon = Icons.Rounded.Science,
              isDarkTheme = isDarkTheme,
              onClick = {
                testingPlugin = plugin
                testOutput = null
              },
            )

            Spacer(Modifier.weight(1f))

            if (plugin.manifest.configSchema.isNotEmpty()) {
              IconButton(
                onClick = { expandedStates[plugin.manifest.id] = !isExpanded },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = null,
                  tint = cardFg,
                )
              }
            }

            if (!isBuiltin) {
              IconButton(
                onClick = { onRemovePlugin(plugin.manifest.id) },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Rounded.Delete, contentDescription = s.deletePackBtn, tint = subFg)
              }
            }
          }

          AnimatedVisibility(visible = isExpanded && plugin.manifest.configSchema.isNotEmpty()) {
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(cardFg.copy(alpha = 0.05f))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "${s.pluginConfigTitle} (${plugin.manifest.configSchema.size})",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
              )
              plugin.manifest.configSchema.forEach { field ->
                DynamicPluginConfigField(
                  field = field,
                  currentValue = plugin.configValues[field.key] ?: field.defaultValue,
                  fg = cardFg,
                  onValueChange = { nextVal ->
                    onUpdateConfig(plugin.manifest.id, field.key, nextVal)
                  },
                )
              }
            }
          }
        }
      }
    }
  }

  val activeTest = testingPlugin
  if (activeTest != null) {
    AlertDialog(
      onDismissRequest = { if (!isTesting) testingPlugin = null },
      title = { Text("${s.testSearchBtn}: ${activeTest.manifest.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = testTitle,
            onValueChange = { testTitle = it },
            label = { Text(s.titleFieldLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = testArtist,
            onValueChange = { testArtist = it },
            label = { Text(s.artistFieldLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (isTesting) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              Text(s.runningQuickJsLabel, fontSize = 12.sp)
            }
          }
          if (!testOutput.isNullOrBlank()) {
            Text(
              text = testOutput.orEmpty(),
              fontSize = 12.sp,
              lineHeight = 16.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      },
      confirmButton = {
        TextButton(
          enabled = !isTesting,
          onClick = {
            isTesting = true
            testOutput = null
            scope.launch {
              val res = onTestPlugin(activeTest.manifest.id, testTitle, testArtist)
              isTesting = false
              testOutput =
                res.fold(
                  onSuccess = { (songs, lyric) ->
                    if (songs.isEmpty()) {
                      s.searchNoResult
                    } else {
                      val top = songs.first()
                      val hasTtml = !lyric?.ttml.isNullOrBlank()
                      val fmtTag = if (hasTtml) "TTML" else if (!lyric?.lyric.isNullOrBlank()) "YRC/LRC" else "EMPTY"
                      val preview = (lyric?.ttml ?: lyric?.lyric)?.lines()?.take(4)?.joinToString("\n") ?: "-"
                      "[${fmtTag}] ${songs.size} · ${top.title} - ${top.artist}\n\n$preview"
                    }
                  },
                  onFailure = { it.localizedMessage ?: "Error" },
                )
            }
          },
        ) {
          Text(s.testSearchBtn)
        }
      },
      dismissButton = {
        TextButton(enabled = !isTesting, onClick = { testingPlugin = null }) {
          Text(s.close)
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicPluginConfigField(
  field: PluginConfigField,
  currentValue: String,
  fg: Color,
  onValueChange: (String) -> Unit,
) {
  when (field.type.lowercase()) {
    "boolean", "switch" -> {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(field.name, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
          if (field.description.isNotBlank()) {
            Text(field.description, color = fg.copy(alpha = 0.6f), fontSize = 11.sp)
          }
        }
        Switch(
          checked = currentValue.equals("true", ignoreCase = true),
          onCheckedChange = { onValueChange(it.toString()) },
        )
      }
    }

    "select", "enum" -> {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(field.name, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        if (field.description.isNotBlank()) {
          Text(field.description, color = fg.copy(alpha = 0.6f), fontSize = 11.sp)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          field.options.forEach { opt ->
            val selected = currentValue == opt
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else fg.copy(alpha = 0.08f))
                  .gelPress { onValueChange(opt) }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = opt,
                color = if (selected) MaterialTheme.colorScheme.primary else fg.copy(alpha = 0.78f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 12.sp,
              )
            }
          }
        }
      }
    }

    else -> {
      OutlinedTextField(
        value = currentValue,
        onValueChange = onValueChange,
        label = { Text(field.name) },
        supportingText = if (field.description.isNotBlank()) { { Text(field.description) } } else null,
        visualTransformation =
          if (field.type.equals("password", ignoreCase = true)) PasswordVisualTransformation()
          else VisualTransformation.None,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
