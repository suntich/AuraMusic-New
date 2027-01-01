package com.aura.music.ui.settings

import com.aura.music.ui.theme.auraPalette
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.gelPress
import com.aura.music.ai.OfflinePackStatus
import com.aura.music.data.AiPresetType
import com.aura.music.data.AiProtocol
import com.aura.music.data.AiProviderProfile
import com.aura.music.data.AppLanguage
import com.aura.music.data.AuraSettingsState
import com.aura.music.data.TranslationStrategy
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedSub
import com.aura.music.ui.i18n.localizedTitle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSettingsScreen(
  settings: AuraSettingsState,
  offlinePacks: List<OfflinePackStatus>,
  downloadingPackCode: String?,
  transfer: com.aura.automix.ModelItemStatus? = null,
  pauseTransfer: () -> Unit = {},
  isFetchingModels: Boolean,
  isDarkTheme: Boolean,
  onSelectProfile: (String) -> Unit,
  onSaveProfile: (AiProviderProfile) -> Unit,
  onDeleteCustomProfile: (String) -> Unit,
  onFetchModels: (AiProviderProfile) -> Unit,
  onSetTranslationPreferences: (TranslationStrategy, AppLanguage) -> Unit,
  onRefreshOfflinePacks: () -> Unit,
  onDownloadOfflinePack: (String) -> Unit,
  onDeleteOfflinePack: (String) -> Unit,
  onImportTranslation: (android.net.Uri)->Unit = {},
  onBack: () -> Unit,
) {
  val pickModel=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onImportTranslation) }
  val s = LocalAuraStrings.current
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val accent = MaterialTheme.colorScheme.primary
  val cardTint = auraPalette(isDarkTheme).surface

  LaunchedEffect(Unit) {
    onRefreshOfflinePacks()
  }

  val activeProfile = settings.activeAiProfile ?: settings.aiProfiles.first()
  var baseUrlInput by remember(activeProfile.id, activeProfile.baseUrl) { mutableStateOf(activeProfile.baseUrl) }
  var apiKeyInput by remember(activeProfile.id, activeProfile.apiKey) { mutableStateOf(activeProfile.apiKey) }
  var modelInput by remember(activeProfile.id, activeProfile.selectedModel) { mutableStateOf(activeProfile.selectedModel) }
  var showApiKey by remember { mutableStateOf(false) }

  var showAddCustomDialog by remember { mutableStateOf(false) }
  var customName by remember { mutableStateOf("") }
  var customUrl by remember { mutableStateOf("https://api.openai.com/v1") }
  var customKey by remember { mutableStateOf("") }
  var customModel by remember { mutableStateOf("gpt-4o-mini") }

  fun buildDraftProfile(): AiProviderProfile =
    activeProfile.copy(
      baseUrl = baseUrlInput.trim(),
      apiKey = apiKeyInput.trim(),
      selectedModel = modelInput.trim(),
    )

  Box(Modifier.fillMaxSize().navigationBarsPadding()) {
    com.aura.music.ui.components.LargeTitleScaffold(s.aiHubTitle,androidx.compose.foundation.lazy.rememberLazyListState(),
      contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(24.dp)) {
      item { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.testTag("ai_settings_back")) { com.aura.music.ui.components.GlassCircleButton(Icons.AutoMirrored.Rounded.ArrowBack,s.back,isDarkTheme,onBack) }
        Text(s.aiHubTitle,Modifier.padding(start=8.dp),style=MaterialTheme.typography.displaySmall)
      } }

      // 1. Built-in 4 Presets + Custom OpenAI-Compatible Providers
      item {
        GlassSettingsSection(
          title = s.aiPresetsSectionTitle,
          icon = Icons.Rounded.Psychology,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
        ) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            settings.aiProfiles.forEach { profile ->
              val selected = profile.id == activeProfile.id
              val isConfigured = profile.apiKey.isNotBlank()
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
                    .gelPress { onSelectProfile(profile.id) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("ai_profile_chip_${profile.id}"),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = profile.name,
                    color = if (selected) accent else fg,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  )
                  if (isConfigured) {
                    Icon(
                      Icons.Rounded.CheckCircle,
                      contentDescription = null,
                      tint = auraPalette(isDarkTheme).success,
                      modifier = Modifier.size(13.dp),
                    )
                  }
                }
              }
            }

            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(14.dp))
                  .background(accent.copy(alpha = 0.14f))
                  .gelPress {
                    customName = ""
                    customUrl = "https://api.openai.com/v1"
                    customKey = ""
                    customModel = ""
                    showAddCustomDialog = true
                  }
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("ai_add_custom_btn"),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Text(s.addCustomProviderBtn, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }

          Spacer(Modifier.height(4.dp))
          Text(
            text = "${s.aiProtocolLabel}: ${activeProfile.protocol.localizedTitle(s)}",
            color = subFg,
            fontSize = 11.sp,
          )

          OutlinedTextField(
            value = baseUrlInput,
            onValueChange = { baseUrlInput = it },
            label = { Text(s.aiBaseUrlLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ai_base_url_input"),
          )

          OutlinedTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            label = { Text(s.aiApiKeyLabel) },
            singleLine = true,
            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showApiKey = !showApiKey }, modifier = Modifier.size(48.dp)) {
                Icon(
                  imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = null,
                  tint = subFg,
                )
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("ai_api_key_input"),
          )

          OutlinedTextField(
            value = modelInput,
            onValueChange = { modelInput = it },
            label = { Text(s.aiSelectedModelLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ai_selected_model_input"),
          )

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiquidGlassPillButton(
              text = if (isFetchingModels) s.aiFetchingModelsBtn else s.aiFetchModelsBtn,
              icon = Icons.Rounded.Refresh,
              isDarkTheme = isDarkTheme,
              modifier = Modifier.weight(1f).testTag("ai_fetch_models_btn"),
              onClick = {
                if (!isFetchingModels) {
                  val draft = buildDraftProfile()
                  onSaveProfile(draft)
                  onFetchModels(draft)
                }
              },
            )
            LiquidGlassPillButton(
              text = s.aiSaveProviderBtn,
              icon = Icons.Rounded.Save,
              isDarkTheme = isDarkTheme,
              highlighted = true,
              modifier = Modifier.weight(1.2f).testTag("ai_save_provider_btn"),
              onClick = { onSaveProfile(buildDraftProfile()) },
            )
          }

          if (activeProfile.fetchedModels.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(s.aiFetchedModelsHint, color = subFg, fontSize = 11.sp)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              activeProfile.fetchedModels.take(24).forEach { mdl ->
                val chosen = modelInput == mdl
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(if (chosen) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
                      .gelPress {
                        modelInput = mdl
                        onSaveProfile(buildDraftProfile().copy(selectedModel = mdl))
                      }
                      .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Text(
                    text = mdl,
                    color = if (chosen) accent else fg,
                    fontSize = 11.sp,
                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                  )
                }
              }
            }
          }

          if (activeProfile.presetType == AiPresetType.CUSTOM) {
            LiquidGlassPillButton(
              text = s.aiDeleteCustomBtn,
              icon = Icons.Rounded.Delete,
              isDarkTheme = isDarkTheme,
              modifier = Modifier.fillMaxWidth().testTag("ai_delete_custom_btn"),
              onClick = { onDeleteCustomProfile(activeProfile.id) },
            )
          }
        }
      }

      // 2. iOS 27 Lyric Translation Strategy & Target Language
      item {
        GlassSettingsSection(
          title = s.translationSectionTitle,
          icon = Icons.Rounded.Translate,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
        ) {
          TranslationStrategy.entries.forEach { strat ->
            val selected = settings.translationStrategy == strat
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                  .gelPress { onSetTranslationPreferences(strat, settings.translationTargetLanguage) }
                  .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = strat.localizedTitle(s),
                  color = if (selected) accent else fg,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = strat.localizedSub(s),
                  color = subFg,
                  fontSize = 11.sp,
                  lineHeight = 15.sp,
                )
              }
              if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = s.selectedLabel, tint = accent, modifier = Modifier.size(18.dp))
              }
            }
          }

          Spacer(Modifier.height(4.dp))
          Text(s.translationTargetLangLabel, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
              val selected = settings.translationTargetLanguage == lang
              LiquidGlassPillButton(
                text = lang.nativeName,
                isDarkTheme = isDarkTheme,
                highlighted = selected,
                modifier = Modifier.weight(1f),
                onClick = { onSetTranslationPreferences(settings.translationStrategy, lang) },
              )
            }
          }
        }
      }

      // 3. ML Kit Offline Machine Translation Packs
      item {
        GlassSettingsSection(
          title = s.offlinePackSectionTitle,
          icon = Icons.Rounded.CloudDownload,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
        ) {
          Text(s.offlinePackSectionDesc, color = subFg, fontSize = 12.sp, lineHeight = 17.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            LiquidGlassPillButton(
              text = s.offlinePackRefreshBtn,
              icon = Icons.Rounded.Refresh,
              isDarkTheme = isDarkTheme,
              onClick = onRefreshOfflinePacks,
            )
          }

          Text("Qwen2.5 0.5B · Apache-2.0 · 521 MiB", color=subFg,fontSize=12.sp)
          androidx.compose.material3.TextButton({pickModel.launch(arrayOf("*/*"))},enabled=downloadingPackCode==null){Text(com.aura.music.ui.browse.copy("导入已下载的 Qwen .task","Import downloaded Qwen .task","Qwen .task をインポート"))}
          offlinePacks.forEach { pack ->
            val isDownloading = downloadingPackCode == pack.mlkitLangCode
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(fg.copy(alpha = 0.05f))
                  .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(pack.displayName, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                  text = if (pack.isDownloaded) s.offlinePackDownloaded else s.offlinePackNotDownloaded,
                  color = if (pack.isDownloaded) auraPalette(isDarkTheme).success else subFg,
                  fontSize = 11.sp,
                )
              }
              Spacer(Modifier.width(8.dp))
              when {
                isDownloading -> {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                    Text("${(transfer?.downloadedBytes ?: 0)/1048576} / 521 MiB",color=accent,fontSize=12.sp)
                    androidx.compose.material3.TextButton(onClick=pauseTransfer){Text(s.pauseDownloadBtn)}
                  }
                }
                pack.isDownloaded -> {
                  IconButton(
                    onClick = { onDeleteOfflinePack(pack.mlkitLangCode) },
                    modifier = Modifier.size(48.dp).testTag("delete_offline_pack_${pack.mlkitLangCode}"),
                  ) {
                    Icon(Icons.Rounded.Delete, contentDescription = s.deletePackBtn, tint = subFg)
                  }
                }
                else -> {
                  LiquidGlassPillButton(
                    text = s.offlinePackDownloadBtn,
                    icon = Icons.Rounded.CloudDownload,
                    isDarkTheme = isDarkTheme,
                    highlighted = true,
                    modifier = Modifier.testTag("download_offline_pack_${pack.mlkitLangCode}"),
                    onClick = { onDownloadOfflinePack(pack.mlkitLangCode) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddCustomDialog) {
    com.aura.music.ui.components.GlassDialog(
      onDismissRequest = { showAddCustomDialog = false },
      title = { Text(s.aiCustomDialogTitle) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = customName,
            onValueChange = { customName = it },
            label = { Text(s.aiProviderNameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_ai_name_input"),
          )
          OutlinedTextField(
            value = customUrl,
            onValueChange = { customUrl = it },
            label = { Text(s.aiBaseUrlLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_ai_url_input"),
          )
          OutlinedTextField(
            value = customKey,
            onValueChange = { customKey = it },
            label = { Text(s.aiApiKeyLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_ai_key_input"),
          )
          OutlinedTextField(
            value = customModel,
            onValueChange = { customModel = it },
            label = { Text(s.aiSelectedModelLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_ai_model_input"),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            val newId = "custom_${System.currentTimeMillis()}"
            val profile =
              AiProviderProfile(
                id = newId,
                name = customName.trim().ifBlank { "Custom OpenAI" },
                presetType = AiPresetType.CUSTOM,
                protocol = AiProtocol.OPENAI_COMPATIBLE,
                baseUrl = customUrl.trim().ifBlank { "https://api.openai.com/v1" },
                apiKey = customKey.trim(),
                selectedModel = customModel.trim(),
                fetchedModels = listOfNotNull(customModel.trim().takeIf { it.isNotEmpty() }),
              )
            onSaveProfile(profile)
            showAddCustomDialog = false
          },
        ) {
          Text(s.save)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddCustomDialog = false }) { Text(s.cancel) }
      },
    )
  }
}
