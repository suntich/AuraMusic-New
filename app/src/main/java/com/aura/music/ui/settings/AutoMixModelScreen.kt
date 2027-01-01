package com.aura.music.ui.settings

import com.aura.music.ui.theme.auraPalette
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.TransitionMode
import com.aura.automix.BackgroundAnalysisStrategy
import com.aura.automix.ModelDownloadState
import com.aura.automix.ModelItemStatus
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.gelPress
import com.aura.music.data.AuraSettingsState
import com.aura.music.ui.components.InsetGroupedList
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedDesc
import com.aura.music.ui.i18n.localizedSub
import com.aura.music.ui.i18n.localizedTitle
import kotlin.math.roundToInt

@Composable
fun AutoMixModelScreen(
  settings: AuraSettingsState,
  modelStatuses: List<ModelItemStatus>,
  analyzedFeatures: Map<String, TrackAudioFeatures>,
  isAnalyzing: Boolean,
  analysisProgress: Pair<Int, Int>,
  isDarkTheme: Boolean,
  onDownloadModel: (String) -> Unit,
  onPauseDownload: () -> Unit,
  onImportOnnx: (String, Uri) -> Unit,
  onDeleteModel: (String) -> Unit,
  onRunAnalysis: () -> Unit,
  onSetBackgroundStrategy: (BackgroundAnalysisStrategy) -> Unit,
  onUpdateTransitionSettings: (TransitionMode, Int, Boolean) -> Unit,
  nextPlan: com.aura.audio.AutoMixPlan? = null,
  setLimits:(Boolean,Int,Int,Int)->Unit = { _,_,_,_ -> },
  clearCache:()->Unit = {},
  onBack: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = auraPalette(isDarkTheme).surface
  val accent = MaterialTheme.colorScheme.primary

  var pendingImportModelId by remember { mutableStateOf<String?>(null) }
  val onnxPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      val targetId = pendingImportModelId
      if (uri != null && targetId != null) {
        onImportOnnx(targetId, uri)
      }
    }

  Column(
    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("automix_models_back")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back, tint = fg)
      }
      Spacer(Modifier.width(8.dp))
      Text(s.autoMixTitle, style = MaterialTheme.typography.headlineMedium, color = fg)
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Transition Rules
      item {
        GlassSettingsSection(title = s.transitionRulesSection, icon = Icons.Rounded.GraphicEq, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          TransitionMode.entries.forEach { mode ->
            val selected = settings.transitionMode == mode
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .gelPress {
                    onUpdateTransitionSettings(mode, settings.crossfadeSeconds, settings.protectSameAlbumGapless)
                  }
                  .padding(vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(mode.localizedTitle(s), color = if (selected) accent else fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(mode.localizedDesc(s), color = subFg, fontSize = 12.sp)
              }
              if (selected) Text(s.inUse, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }

          Row(verticalAlignment=Alignment.CenterVertically) {
            Text(s.mixOn,modifier=Modifier.weight(1f)); Switch(settings.mixEnabled,{ setLimits(it,settings.mixStretch,settings.mixMin,settings.mixMax) })
          }
          Text("${s.mixStretchLabel}: ±${settings.mixStretch}%")
          Slider(settings.mixStretch.toFloat(),{ setLimits(settings.mixEnabled,it.roundToInt(),settings.mixMin,settings.mixMax) },valueRange=0f..4f,steps=3)
          Text("${s.mixRails}: ${settings.mixMin}–${settings.mixMax} s")
          Slider(settings.mixMin.toFloat(),{ setLimits(settings.mixEnabled,settings.mixStretch,it.roundToInt().coerceAtMost(settings.mixMax),settings.mixMax) },valueRange=3f..12f,steps=8)
          Slider(settings.mixMax.toFloat(),{ setLimits(settings.mixEnabled,settings.mixStretch,settings.mixMin,it.roundToInt().coerceAtLeast(settings.mixMin)) },valueRange=3f..12f,steps=8)
          Text("${s.nextMix}: " + (nextPlan?.let { "${it.statusLabel} · Δ ${it.deltaPercent?.let { d -> "%.1f%%".format(d) } ?: "—"} · C ${"%.2f".format(it.confidence)}" + (it.downgradeReason?.let { why -> " · ${s.mixReason(why)}" } ?: "") } ?: "—"))
          androidx.compose.material3.TextButton(onClick=clearCache) { Text(s.mixClear) }
          Text(s.crossfadeDurationLabel(settings.crossfadeSeconds), color = fg, fontSize = 13.sp)
          Slider(
            value = settings.crossfadeSeconds.toFloat(),
            onValueChange = {
              onUpdateTransitionSettings(settings.transitionMode, it.roundToInt(), settings.protectSameAlbumGapless)
            },
            valueRange = 1f..12f,
            steps = 10,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(s.sameAlbumGaplessTitle, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
              Text(s.sameAlbumGaplessDesc, color = subFg, fontSize = 11.sp)
            }
            Switch(
              checked = settings.protectSameAlbumGapless,
              onCheckedChange = {
                onUpdateTransitionSettings(settings.transitionMode, settings.crossfadeSeconds, it)
              },
            )
          }
        }
      }

      // Background Analysis Strategy
      item {
        GlassSettingsSection(
          title = s.bgStrategySection,
          icon = Icons.Rounded.BatteryChargingFull,
          cardTint = cardTint,
          isDarkTheme = isDarkTheme,
        ) {
          BackgroundAnalysisStrategy.entries.forEach { strat ->
            val selected = settings.backgroundAnalysisStrategy == strat
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .gelPress { onSetBackgroundStrategy(strat) }
                  .padding(vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(strat.localizedTitle(s), color = if (selected) accent else fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(strat.localizedSub(s), color = subFg, fontSize = 11.sp, lineHeight = 15.sp)
              }
              if (selected) Text(s.selectedLabel, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }

      // WorkManager Background Library Analysis
      item {
        GlassSettingsSection(title = s.libraryAnalysisSection, icon = Icons.Rounded.AutoAwesome, cardTint = cardTint, isDarkTheme = isDarkTheme) {
          Text(
            text = s.autoMixAnalyzedCountLabel(analyzedFeatures.size),
            color = subFg,
            fontSize = 12.sp,
          )
          if (isAnalyzing) {
            val (done, total) = analysisProgress
            val pct = if (total > 0) done.toFloat() / total.toFloat() else 0f
            LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth())
            Text("$done / $total", color = accent, fontSize = 12.sp)
          }
          LiquidGlassPillButton(
            text = if (isAnalyzing) s.analyzingBtn else s.analyzeNowBtn,
            icon = Icons.Rounded.GraphicEq,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("run_library_analysis_btn"),
            onClick = onRunAnalysis,
          )
        }
      }

      // Downloadable On-Device ONNX Models
      items(modelStatuses.filterNot {it.descriptor.id==com.aura.automix.ModelDownloadManager.TRANSLATOR}, key = { it.descriptor.id }) { status ->
        InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 20.dp) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(status.descriptor.name, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(status.descriptor.description, color = subFg, fontSize = 12.sp)
              }
              if (status.state == ModelDownloadState.READY) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = auraPalette(isDarkTheme).success)
              }
            }

            if (status.state == ModelDownloadState.DOWNLOADING || status.state == ModelDownloadState.VERIFYING) {
              LinearProgressIndicator(progress = { status.progress }, modifier = Modifier.fillMaxWidth())
              Text(
                text =
                  if (status.state == ModelDownloadState.VERIFYING) s.verifyingSha
                  else "${(status.progress * 100).roundToInt()}% (${status.downloadedBytes / 1024} KB)",
                color = accent,
                style = MaterialTheme.typography.labelMedium,
              )
            }

          if(status.descriptor.id==com.aura.automix.AccompanimentExporter.MODEL && status.localFilePath!=null) ExportBackingButton(status.localFilePath!!)
          if (status.errorMessage != null) {
            Text(status.errorMessage!!, color = auraPalette(isDarkTheme).danger, fontSize = 12.sp)
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (status.state) {
              ModelDownloadState.DOWNLOADING -> {
                LiquidGlassPillButton(
                  text = s.pauseDownloadBtn,
                  icon = Icons.Rounded.Pause,
                  isDarkTheme = isDarkTheme,
                  modifier = Modifier.weight(1f),
                  onClick = onPauseDownload,
                )
              }
              ModelDownloadState.READY -> {
                LiquidGlassPillButton(
                  text = s.modelReadyBtn(status.downloadedBytes / 1024),
                  icon = Icons.Rounded.CheckCircle,
                  isDarkTheme = isDarkTheme,
                  modifier = Modifier.weight(1f),
                  onClick = {},
                )
                IconButton(onClick = { onDeleteModel(status.descriptor.id) }, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.Rounded.Delete, contentDescription = s.deletePackBtn, tint = subFg)
                }
              }
              else -> {
                LiquidGlassPillButton(
                  text = s.downloadModelBtn(status.descriptor.approxSizeMb.toInt()),
                  icon = Icons.Rounded.Download,
                  isDarkTheme = isDarkTheme,
                  highlighted = true,
                  modifier = Modifier.weight(1f),
                  onClick = { onDownloadModel(status.descriptor.id) },
                )
                IconButton(
                  onClick = {
                    pendingImportModelId = status.descriptor.id
                    onnxPicker.launch(arrayOf("*/*"))
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = fg)
                }
              }
            }
          }
          }
        }
      }
    }
  }
}
