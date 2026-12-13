package com.aura.music.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aura.audio.TransitionMode
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.MeshGradientBackground
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.data.AppearanceMode
import com.aura.music.ui.theme.resolveIsDarkTheme
import com.aura.plugin.LyricoSaveStrategy
import com.example.R

@Composable
fun OnboardingWizardScreen(
  initialAppearance: AppearanceMode,
  initialSaveStrategy: LyricoSaveStrategy,
  initialTransitionMode: TransitionMode,
  addedFolders: List<String>,
  indexedTrackCount: Int,
  isScanning: Boolean,
  scanDetail: String,
  onPreviewAppearance: (AppearanceMode) -> Unit,
  onScanMediaStore: () -> Unit,
  onAddFolder: (Uri) -> Unit,
  onSeedDemos: () -> Unit,
  onImportPlugin: (Uri) -> Unit,
  onFinishOnboarding: (AppearanceMode, LyricoSaveStrategy, TransitionMode) -> Unit,
) {
  val context = LocalContext.current
  var step by remember { mutableIntStateOf(0) }
  var selectedAppearance by remember { mutableStateOf(initialAppearance) }
  var selectedSaveStrategy by remember { mutableStateOf(initialSaveStrategy) }
  var selectedTransition by remember { mutableStateOf(initialTransitionMode) }

  val isDark = resolveIsDarkTheme(selectedAppearance)
  val fg = if (isDark) Color(0xFFF5F7FA) else Color(0xFF111318)
  val subFg = fg.copy(alpha = 0.68f)
  val cardTint = if (isDark) Color(0xB8181C28) else Color(0xD8FFFFFF)

  val audioPermission =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) onScanMediaStore()
    }

  val folderPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) onAddFolder(uri)
    }

  val pluginPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportPlugin(uri)
    }

  MeshGradientBackground(
    palette = AlbumMeshPalette(),
    audioEnergy = 0.25f,
    isDarkTheme = isDark,
    modifier = Modifier.fillMaxSize(),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 16.dp)
          .widthIn(max = 600.dp)
          .align(Alignment.Center),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        if (step > 0) {
          IconButton(
            onClick = { step-- },
            modifier = Modifier.size(48.dp).testTag("onboarding_back"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "上一步", tint = fg)
          }
        } else {
          Spacer(Modifier.size(48.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          repeat(4) { idx ->
            Box(
              modifier =
                Modifier
                  .height(6.dp)
                  .width(if (idx == step) 28.dp else 10.dp)
                  .clip(CircleShape)
                  .background(
                    if (idx <= step) MaterialTheme.colorScheme.primary else fg.copy(alpha = 0.22f)
                  )
            )
          }
        }

        TextButton(
          onClick = { onFinishOnboarding(selectedAppearance, selectedSaveStrategy, selectedTransition) },
          modifier = Modifier.testTag("onboarding_skip"),
        ) {
          Text("跳过", color = subFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
      }

      Spacer(Modifier.height(12.dp))

      AnimatedContent(
        targetState = step,
        transitionSpec = { fadeIn(spring()) togetherWith fadeOut(spring()) },
        modifier = Modifier.weight(1f),
        label = "onboardingStep",
      ) { currentStep ->
        Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          when (currentStep) {
            0 -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                  painter = painterResource(R.drawable.img_default_album_art_1797180667532),
                  contentDescription = "AuraMusic Artwork",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Column {
                  Text("欢迎使用 AuraMusic", color = fg, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                  Text("首次启动设置 · 选择默认液态玻璃质感", color = subFg, fontSize = 13.sp)
                }
              }

              AppearanceMode.entries.forEach { mode ->
                WizardOptionCard(
                  title = mode.displayName,
                  subtitle = mode.subtitle,
                  icon = Icons.Rounded.Palette,
                  selected = selectedAppearance == mode,
                  cardTint = cardTint,
                  isDark = isDark,
                  testTag = "onboarding_theme_${mode.name}",
                  onClick = {
                    selectedAppearance = mode
                    onPreviewAppearance(mode)
                  },
                )
              }
            }

            1 -> {
              Text("扫描并直接播放本机音乐", color = fg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
              Text(
                "AuraMusic 直接读取本机音频文件进行无损解码播放，并按「专辑名 + 专辑作家」自动建立专辑库包、记住动态封面与提取全局配色。",
                color = subFg,
                fontSize = 13.sp,
                lineHeight = 19.sp,
              )

              LiquidGlassPillButton(
                text = if (isScanning) "正在安全扫描中..." else "一键扫描本机歌曲库 (推荐)",
                icon = Icons.Rounded.Refresh,
                isDarkTheme = isDark,
                highlighted = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_scan_mediastore"),
                onClick = {
                  if (!isScanning) {
                    val granted =
                      ContextCompat.checkSelfPermission(context, audioPermission) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) onScanMediaStore() else permissionLauncher.launch(audioPermission)
                  }
                },
              )

              LiquidGlassPillButton(
                text = "添加特定音乐文件夹 (SAF)",
                icon = Icons.Rounded.CreateNewFolder,
                isDarkTheme = isDark,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_add_folder"),
                onClick = { folderPicker.launch(null) },
              )

              LiquidGlassPillButton(
                text = "加载无损 + TTML 逐字歌词演示音轨",
                icon = Icons.Rounded.LibraryMusic,
                isDarkTheme = isDark,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_seed_demos"),
                onClick = onSeedDemos,
              )

              if (isScanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(scanDetail, color = subFg, fontSize = 12.sp)
              }

              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                      style = LiquidGlassStyle(cornerRadius = 22.dp, tintColor = cardTint, isDarkBehind = isDark)
                    )
                    .padding(16.dp),
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "已入库歌曲：$indexedTrackCount 首",
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                  )
                  Text(
                    text =
                      if (addedFolders.isEmpty()) "您也可以随时跳过并在「首页」或「我的」页面补充扫描。"
                      else "已关联 ${addedFolders.size} 个外部授权文件夹。",
                    color = subFg,
                    fontSize = 12.sp,
                  )
                }
              }
            }

            2 -> {
              Text("Lyrico 歌词与封面匹配", color = fg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
              Text(
                "播放本地歌曲时，如果内嵌无歌词，将自动运行 QuickJS-ng 插件并同步检测动态专辑封面。请选择默认保存策略：",
                color = subFg,
                fontSize = 13.sp,
              )

              LyricoSaveStrategy.entries.forEach { strategy ->
                WizardOptionCard(
                  title = strategy.displayName,
                  subtitle = strategy.subtitle,
                  icon = Icons.Rounded.AutoAwesome,
                  selected = selectedSaveStrategy == strategy,
                  cardTint = cardTint,
                  isDark = isDark,
                  testTag = "onboarding_lyrico_${strategy.name}",
                  onClick = { selectedSaveStrategy = strategy },
                )
              }

              LiquidGlassPillButton(
                text = "导入外部 .js / .zip 插件",
                icon = Icons.Rounded.Extension,
                isDarkTheme = isDark,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_import_plugin"),
                onClick = { pluginPicker.launch(arrayOf("*/*")) },
              )
            }

            3 -> {
              Text("AI Auto Mix 混音引擎", color = fg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
              Text(
                "选择双轨协同切歌模式，进入后可在播放页随时实时切换：",
                color = subFg,
                fontSize = 13.sp,
              )

              TransitionMode.entries.forEach { mode ->
                WizardOptionCard(
                  title = mode.displayName,
                  subtitle = mode.description,
                  icon = Icons.Rounded.GraphicEq,
                  selected = selectedTransition == mode,
                  cardTint = cardTint,
                  isDark = isDark,
                  testTag = "onboarding_transition_${mode.name}",
                  onClick = { selectedTransition = mode },
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        if (step < 3) {
          LiquidGlassPillButton(
            text = "下一步",
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            isDarkTheme = isDark,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_next"),
            onClick = { step++ },
          )
        } else {
          LiquidGlassPillButton(
            text = "进入 AuraMusic",
            icon = Icons.Rounded.CheckCircle,
            isDarkTheme = isDark,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_finish"),
            onClick = {
              onFinishOnboarding(selectedAppearance, selectedSaveStrategy, selectedTransition)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun WizardOptionCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  cardTint: Color,
  isDark: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  val accent = MaterialTheme.colorScheme.primary
  val fg = AdaptiveLuminance.adaptiveForeground(cardTint)
  val borderColor = if (selected) accent else Color.Transparent

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .liquidGlass(
          style = LiquidGlassStyle(cornerRadius = 22.dp, tintColor = cardTint, isDarkBehind = isDark)
        )
        .border(if (selected) 2.dp else 0.dp, borderColor, RoundedCornerShape(22.dp))
        .gelPress(onClick = onClick)
        .padding(16.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (selected) accent else fg.copy(alpha = 0.72f),
      modifier = Modifier.size(26.dp),
    )
    Spacer(Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
      Spacer(Modifier.height(2.dp))
      Text(text = subtitle, color = fg.copy(alpha = 0.68f), fontSize = 12.sp, lineHeight = 16.sp)
    }
    if (selected) {
      Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = "已选择",
        tint = accent,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}
