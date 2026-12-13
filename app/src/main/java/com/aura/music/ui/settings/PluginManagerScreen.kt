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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.PluginConfigField

@Composable
fun PluginManagerScreen(
  plugins: List<InstalledLyricoPlugin>,
  isDarkTheme: Boolean,
  onImportPlugin: (Uri) -> Unit,
  onToggleEnabled: (String, Boolean) -> Unit,
  onMovePriority: (Int, Int) -> Unit,
  onUpdateConfig: (String, String, String) -> Unit,
  onRemovePlugin: (String) -> Unit,
  onBack: () -> Unit,
) {
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)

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
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = fg)
      }
      Spacer(Modifier.width(8.dp))
      Text("Lyrico Plugins", style = MaterialTheme.typography.headlineMedium, color = fg, modifier = Modifier.weight(1f))
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        LiquidGlassPillButton(
          text = "Import Lyrico Plugin (.js / .zip)",
          icon = Icons.Rounded.Add,
          isDarkTheme = isDarkTheme,
          highlighted = true,
          modifier = Modifier.fillMaxWidth().testTag("import_lyrico_plugin_btn"),
          onClick = { pluginPicker.launch(arrayOf("*/*")) },
        )
      }

      itemsIndexed(plugins, key = { _, p -> p.manifest.id }) { idx, plugin ->
        val cardFg = AdaptiveLuminance.adaptiveForeground(cardTint)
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
            Icon(Icons.Rounded.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "#${idx + 1} ${plugin.manifest.name}",
                color = cardFg,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
              )
              Text(
                text = "v${plugin.manifest.versionName} · ${plugin.manifest.author} · ${plugin.manifest.capabilities.joinToString("/")}",
                color = cardFg.copy(alpha = 0.68f),
                fontSize = 12.sp,
              )
            }
            Switch(
              checked = plugin.enabled,
              onCheckedChange = { onToggleEnabled(plugin.manifest.id, it) },
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
              onClick = { if (idx > 0) onMovePriority(idx, idx - 1) },
              enabled = idx > 0,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move priority up", tint = cardFg)
            }
            IconButton(
              onClick = { if (idx < plugins.lastIndex) onMovePriority(idx, idx + 1) },
              enabled = idx < plugins.lastIndex,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move priority down", tint = cardFg)
            }
            Spacer(Modifier.weight(1f))
            IconButton(
              onClick = { onRemovePlugin(plugin.manifest.id) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete plugin", tint = subFg)
            }
          }

          // Dynamic Compose Settings Form generated from manifest.configSchema
          if (plugin.manifest.configSchema.isNotEmpty()) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          field.options.forEach { opt ->
            val selected = currentValue == opt
            Text(
              text = opt,
              color = if (selected) MaterialTheme.colorScheme.primary else fg.copy(alpha = 0.7f),
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
              fontSize = 12.sp,
              modifier = Modifier.gelPress { onValueChange(opt) }.padding(6.dp),
            )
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
