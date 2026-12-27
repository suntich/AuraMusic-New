package com.aura.music.ui.onboarding

import com.aura.music.ui.theme.auraPalette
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
import com.aura.liquidglass.GlassControlStyles
import com.aura.liquidglass.liquidGlass
import com.aura.liquidglass.LiquidGlassStyle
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
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.MeshGradientBackground
import com.aura.liquidglass.gelPress
import com.aura.music.data.AppLanguage
import com.aura.music.data.AppearanceMode
import com.aura.music.ui.components.InsetGroupedList
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedDesc
import com.aura.music.ui.i18n.localizedSub
import com.aura.music.ui.i18n.localizedTitle
import com.aura.music.ui.theme.resolveIsDarkTheme
import com.aura.plugin.LyricoSaveStrategy
import com.example.R

@Composable
fun OnboardingWizardScreen(
  initialLanguage: AppLanguage,
  initialAppearance: AppearanceMode,
  initialSaveStrategy: LyricoSaveStrategy,
  initialTransitionMode: TransitionMode,
  addedFolders: List<String>,
  indexedTrackCount: Int,
  isScanning: Boolean,
  scanDetail: String,
  onSelectLanguage: (AppLanguage) -> Unit,
  onPreviewAppearance: (AppearanceMode) -> Unit,
  onScanMediaStore: () -> Unit,
  onAddFolder: (Uri) -> Unit,
  onSeedDemos: () -> Unit,
  onImportPlugin: (Uri) -> Unit,
  onFinishOnboarding: (AppearanceMode, LyricoSaveStrategy, TransitionMode, AppLanguage) -> Unit,
) {
  val context = LocalContext.current
  val s = LocalAuraStrings.current
  var step by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
  var selectedLanguage by remember { mutableStateOf(initialLanguage) }
  var selectedAppearance by remember { mutableStateOf(initialAppearance) }
  var selectedSaveStrategy by remember { mutableStateOf(initialSaveStrategy) }
  var selectedTransition by remember { mutableStateOf(initialTransitionMode) }

  val isDark = resolveIsDarkTheme(selectedAppearance)
  val fg = auraPalette(isDark).ink
  val subFg = fg.copy(alpha = 0.68f)
  val cardTint = auraPalette(isDark).surface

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

  Box(Modifier.fillMaxSize().background(auraPalette(isDark).background)) {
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
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back, tint = fg)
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
          onClick = {
            onFinishOnboarding(selectedAppearance, selectedSaveStrategy, selectedTransition, selectedLanguage)
          },
          modifier = Modifier.testTag("onboarding_skip"),
        ) {
          Text(s.onboardingSkip, color = subFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                  Text(s.onboardingWelcome, color = fg, style = MaterialTheme.typography.displaySmall)
                  Text(s.onboardingStep1Sub, color = subFg, fontSize = 13.sp)
                }
              }

              Text(s.onboardingLangLabel, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                  val chosen = selectedLanguage == lang
                  LiquidGlassPillButton(
                    text = lang.nativeName,
                    isDarkTheme = isDark,
                    highlighted = chosen,
                    modifier = Modifier.weight(1f),
                    onClick = {
                      selectedLanguage = lang
                      onSelectLanguage(lang)
                    },
                  )
                }
              }

              AppearanceMode.entries.forEach { mode ->
                WizardOptionCard(
                  title = mode.localizedTitle(s),
                  subtitle = mode.localizedSub(s),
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
              Text(s.scanLocalMusicTitle, color = fg, style = MaterialTheme.typography.displaySmall)
              Text(
                s.scanLocalMusicDesc,
                color = subFg,
                fontSize = 13.sp,
                lineHeight = 19.sp,
              )

              LiquidGlassPillButton(
                text = if (isScanning) scanDetail.ifBlank { "..." } else s.scanLocalBtn,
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
                text = s.chooseFolderBtn,
                icon = Icons.Rounded.CreateNewFolder,
                isDarkTheme = isDark,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_add_folder"),
                onClick = { folderPicker.launch(null) },
              )

              LiquidGlassPillButton(
                text = s.seedDemoBtn,
                icon = Icons.Rounded.LibraryMusic,
                isDarkTheme = isDark,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_seed_demos"),
                onClick = onSeedDemos,
              )

              if (isScanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(scanDetail, color = subFg, fontSize = 12.sp)
              }

              InsetGroupedList(isDarkTheme = isDark, cornerRadius = 20.dp) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = s.libraryStats(indexedTrackCount, 0),
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                  )
                  Text(
                    text = "${addedFolders.size} SAF",
                    color = subFg,
                    fontSize = 12.sp,
                  )
                }
              }
            }

            2 -> {
              Text(s.lyricoSaveSection, color = fg, style = MaterialTheme.typography.displaySmall)
              Text(
                s.pluginMgrHeaderSub,
                color = subFg,
                fontSize = 13.sp,
              )

              LyricoSaveStrategy.entries.forEach { strategy ->
                WizardOptionCard(
                  title = strategy.localizedTitle(s),
                  subtitle = strategy.localizedSub(s),
                  icon = Icons.Rounded.AutoAwesome,
                  selected = selectedSaveStrategy == strategy,
                  cardTint = cardTint,
                  isDark = isDark,
                  testTag = "onboarding_lyrico_${strategy.name}",
                  onClick = { selectedSaveStrategy = strategy },
                )
              }

              LiquidGlassPillButton(
                text = s.importPluginBtn,
                icon = Icons.Rounded.Extension,
                isDarkTheme = isDark,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_import_plugin"),
                onClick = { pluginPicker.launch(arrayOf("*/*")) },
              )
            }

            3 -> {
              Text(s.transitionRulesSection, color = fg, style = MaterialTheme.typography.displaySmall)
              Text(
                s.autoMixTitle,
                color = subFg,
                fontSize = 13.sp,
              )

              TransitionMode.entries.forEach { mode ->
                WizardOptionCard(
                  title = mode.localizedTitle(s),
                  subtitle = mode.localizedDesc(s),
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
            text = s.onboardingNext,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            isDarkTheme = isDark,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_next"),
            onClick = { step++ },
          )
        } else {
          LiquidGlassPillButton(
            text = s.onboardingFinish,
            icon = Icons.Rounded.CheckCircle,
            isDarkTheme = isDark,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_finish"),
            onClick = {
              onFinishOnboarding(selectedAppearance, selectedSaveStrategy, selectedTransition, selectedLanguage)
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
  val fg = auraPalette(isDark).ink
  val surfaceBg = auraPalette(isDark).surface
  val borderColor = if (selected) accent else fg.copy(alpha = 0.08f)
  val shape = RoundedCornerShape(20.dp)

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(shape)
        .liquidGlass(GlassControlStyles.squircle(
          tintColor = if (selected) accent else surfaceBg,
          rimHighlightColor = if (selected) accent else surfaceBg,
          isDarkBehind = isDark,
          cornerRadius = 20.dp,
        ), shape)
        .border(if (selected) 1.8.dp else 0.6.dp, borderColor, shape)
        .gelPress(pressedScale = 0.985f, onClick = onClick)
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
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}
