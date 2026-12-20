package com.aura.music.ui.settings

import com.aura.music.ui.theme.auraPalette
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MotionPhotosAuto
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.aura.liquidglass.liquidGlass
import androidx.compose.material3.OutlinedTextField
import com.aura.liquidglass.OpticalSwitch as Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.gelPress
import com.aura.music.comments.CommentDebugEntry
import com.aura.music.data.AnimationQualityTier
import com.aura.music.data.AppLanguage
import com.aura.music.data.AppearanceMode
import com.aura.music.data.AuraSettingsState
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.ui.components.SettingsRow
import com.aura.music.ui.components.HairlineDivider
import com.aura.music.ui.components.InsetGroupedList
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
  quality: com.aura.audio.PlaybackAudioQuality,
  onQuality: (com.aura.audio.PlaybackAudioQuality)->Unit,
  onTransition: (com.aura.audio.TransitionMode)->Unit,
  onTimer: (Int)->Unit,
  onSetLanguage: (AppLanguage) -> Unit,
  onSetAppearance: (AppearanceMode) -> Unit,
  onSetCoverStyle: (HalcyonCoverStyle) -> Unit,
  onSetAutoAnimatedArtwork: (Boolean) -> Unit,
  onResetPanel:(com.aura.music.data.ResettablePanel)->Unit,
  onSetAppFont:(String)->Unit,
  onSetGlassLevel: (Float) -> Unit,
  onSetReduceTransparency: (Boolean) -> Unit,
  onSetReduceMotion: (Boolean) -> Unit,
  onMiniSwipe:(Boolean)->Unit,
  onHaptics:(Boolean)->Unit,
  onSetAccent: (com.aura.music.data.AccentChoice) -> Unit,
  onSetCustomRgb: (Int) -> Unit,
  onSetSaveStrategy: (LyricoSaveStrategy) -> Unit,
  onScanMediaStore: () -> Unit,
  onAddFolder: (Uri) -> Unit,
  onRemoveFolder: (String) -> Unit,
  onRescanLibrary: (Boolean) -> Unit,
  onBatchDetectAnimatedCovers: () -> Unit,
  onClearAnimatedCache: () -> Unit,
  onUpdateArtistRules: (List<String>, List<String>, Map<String,String>) -> Unit,
  onOpenAiSettings: () -> Unit,
  onOpenLyricCustomization: () -> Unit,
  onOpenPluginManager: () -> Unit,
  onOpenAutoMixModels: () -> Unit,
  lastLyricDiagnostic: String? = null,
  initialNeteaseCookie: String = "",
  initialQqCommentCookie: String = "",
  commentDebugLogs: List<CommentDebugEntry> = emptyList(),
  onSetAnimationQualityTier: (AnimationQualityTier) -> Unit = {},
  onSaveCommentCookies: (String, String) -> Unit = { _, _ -> },
  onClearCommentCache: () -> Unit = {},
  onSetCommentDebugLogging: (Boolean) -> Unit = {},
  onClearCommentDebugLogs: () -> Unit = {},
) {
  val context = LocalContext.current
  val s = LocalAuraStrings.current
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = auraPalette(isDarkTheme).surface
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
    mutableStateOf(settings.artistDelimiters.joinToString("\n"))
  }
  var aliasInput by remember(settings.artistAliases) { mutableStateOf(settings.artistAliases.entries.joinToString("\n") { "${it.key}=${it.value}" }) }
  val aliases=remember(aliasInput){com.aura.music.data.parseArtistAliases(aliasInput)}
  var whitelistInput by remember(settings.artistWhitelist) {
    mutableStateOf(settings.artistWhitelist.joinToString("\n"))
  }
  var neteaseCookieInput by remember(initialNeteaseCookie) { mutableStateOf(initialNeteaseCookie) }
  var qqCookieInput by remember(initialQqCommentCookie) { mutableStateOf(initialQqCommentCookie) }
  var resetTarget by remember { mutableStateOf<com.aura.music.data.ResettablePanel?>(null) }
  var pendingClear by remember { mutableStateOf<String?>(null) }
  var showDebugLogDialog by remember { mutableStateOf(false) }

  var panel by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
  var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
  var jump by remember { mutableStateOf<Pair<String,Int>?>(null) }
  var pendingFolderRemoval by remember { mutableStateOf<String?>(null) }
  val panels=listOf("appearance" to s.appearanceSection,"play" to s.playbackGroup,"lyrics" to s.lyricCustomTitle,
    "storage" to s.storageGroup,"plugins" to s.pluginMgrTitle,"ai" to s.aiHubTitle,"comments" to s.commentSourcesSectionTitle,
    "language" to s.languageSectionTitle,"about" to s.aboutGroup) + if(com.example.BuildConfig.DEBUG) listOf("diagnostics" to androidx.compose.ui.res.stringResource(com.example.R.string.diag_debug)) else emptyList()
  val index = mapOf(
    "appearance" to listOf(androidx.compose.ui.res.stringResource(com.example.R.string.app_font_title),s.glassLabel,s.reduceMotion,s.reduceTransparency,s.animQualitySectionTitle,s.animatedArtworkSection,s.clearCacheBtn(animatedCacheSizeMb))+s.accentLabels,
    "play" to listOf(s.autoMixTitle,s.sleepTimerMenu,s.audioQualitySectionTitle,s.mixRails,s.mixStretchLabel),
    "lyrics" to listOf(s.idleLyrics,s.lyricSourcePriority,s.lyricoSaveSection,s.showTranslationLabel,s.showTranslitLabel,"TTML","LRC"),
    "storage" to listOf(s.musicSourceSection,s.artistRuleSection),
    "plugins" to listOf(s.preferredFormatTitle,"Lyrico","QQ"),"ai" to listOf("API","AI",settings.activeAiProfile?.name.orEmpty()),
    "comments" to listOf("Cookie","QQ"),"language" to AppLanguage.entries.map { it.nativeName },"about" to listOf("AMLL","Kyant","AGPL"))
  val wide=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
  val detail=panel.ifEmpty { if(wide) "appearance" else "" }
  val pageTitle=panels.firstOrNull { it.first==detail }?.second ?: s.settingsTitle
  androidx.activity.compose.BackHandler(panel.isNotEmpty()) { panel="" }
  val directory: @Composable () -> Unit = {
      Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(value=query,onValueChange={query=it.take(120)},singleLine=true,label={Text(s.searchTitle)},
          modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
        val icons=listOf(Icons.Rounded.Palette, Icons.Rounded.GraphicEq, Icons.Rounded.Lyrics, Icons.Rounded.CleaningServices,
          Icons.Rounded.Extension, Icons.Rounded.Psychology, Icons.Rounded.Forum, Icons.Rounded.Language, Icons.Rounded.Tune)
        panels.forEachIndexed { i,(key,label) ->
          val term=query.trim()
          val hits=if(term.isEmpty()) listOf(label) else (listOf(label)+index[key].orEmpty()).distinct().filter { it.contains(term,ignoreCase=true) }
          hits.forEach { hit ->
          val value=when(key) { "language"->settings.appLanguage.nativeName; "appearance"->settings.appearanceMode.localizedTitle(s); "play"->quality.localizedTitle(s); "plugins"->pluginCount.toString(); "ai"->settings.activeAiProfile?.name.orEmpty(); "about"->com.example.BuildConfig.VERSION_NAME; else->"" }
          androidx.compose.material3.Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surfaceContainer) {
          SettingsRow(icons.getOrElse(i){ Icons.Rounded.Tune },accent,if(term.isEmpty())label else hit,if(term.isEmpty() || hit==label) "" else label,fg, onClick={
            when {
              key=="plugins" -> onOpenPluginManager()
              key=="ai" -> onOpenAiSettings()
              key=="lyrics" && hit!=label && hit!=s.lyricoSaveSection -> onOpenLyricCustomization()
              key=="play" && hit in listOf(s.autoMixTitle,s.mixRails,s.mixStretchLabel) -> onOpenAutoMixModels()
              else -> {
                panel=key
                if(term.isNotEmpty()) jump=key to when {
                  key=="appearance" && hit==s.animQualitySectionTitle -> 3
                  key=="appearance" && hit !in listOf(label,s.animatedArtworkSection,s.clearCacheBtn(animatedCacheSizeMb)) -> 2
                  key=="storage" && hit==s.artistRuleSection -> 2
                  key=="lyrics" && hit==s.lyricoSaveSection -> 2
                  else -> 1
                }
              }
            }
          },badgeText=value,searchTerm=term)
          }
          }
        }
      }
    }
  Row(Modifier.fillMaxSize()) {
    if(wide) androidx.compose.foundation.lazy.LazyColumn(Modifier.width(280.dp).statusBarsPadding().padding(12.dp)) { item { directory() } }
  androidx.compose.runtime.saveable.rememberSaveableStateHolder().SaveableStateProvider(detail.ifEmpty { "directory" }) {
  val detailList=if(detail.isEmpty()) listState else androidx.compose.foundation.lazy.rememberLazyListState()
  androidx.compose.runtime.LaunchedEffect(detail,jump) {
    jump?.takeIf { it.first==detail }?.let { detailList.scrollToItem(it.second);jump=null }
  }
  com.aura.music.ui.components.LargeTitleScaffold(
    title = pageTitle,
    state = detailList,
    modifier = Modifier.fillMaxSize().testTag("settings_lazy_column"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 195.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    item {
      Text(text = pageTitle, style = MaterialTheme.typography.displaySmall, color = fg)
      Text(
        text = s.settingsSubtitle,
        color = subFg,
        fontSize = 12.sp,
      )
    }

    if(!wide && panel.isEmpty()) item { directory() }
    if(com.example.BuildConfig.DEBUG && detail=="diagnostics") item { com.aura.music.diagnostics.DiagnosticPanel() }
    if(detail=="about") item { Text(androidx.compose.ui.res.stringResource(com.example.R.string.diag_build,com.example.BuildConfig.VERSION_NAME,com.example.BuildConfig.REVISION,com.example.BuildConfig.BUILD_UTC,com.example.BuildConfig.CI_RUN)) }
    if(detail=="about" && com.example.BuildConfig.PRIVATE_AMLL) item { Text("YAQMC/amll-android · AGPL-3.0-only · 1a3e2c4") }
    if(detail=="about") item { Text("AuraMusic · ${com.example.BuildConfig.VERSION_NAME}\nKyant Backdrop · Apache-2.0\nAMLL · AGPL-3.0-only") }
    if(detail=="play") item {
      InsetGroupedList(isDarkTheme) {
        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
          Text(androidx.compose.ui.res.stringResource(com.example.R.string.mini_swipe_tracks),Modifier.weight(1f));Switch(settings.swipeMiniTracks,onMiniSwipe)
        }
        SettingsRow(Icons.Rounded.GraphicEq,accent,s.autoMixTitle,"",fg,onOpenAutoMixModels)
        com.aura.audio.TransitionMode.entries.forEach { mode -> TextButton({onTransition(mode)}) {Text(mode.localizedTitle(s) + if(mode==settings.transitionMode) " ✓" else "")} }
        Text(s.audioQualitySectionTitle,Modifier.padding(16.dp)); com.aura.audio.PlaybackAudioQuality.entries.forEach { q ->TextButton({onQuality(q)}) {Text(q.localizedTitle(s) + if(q==quality) " ✓" else "")} }
        Text(s.sleepTimerMenu,Modifier.padding(16.dp)); Row { listOf(0,15,30,60).forEach { m->TextButton({onTimer(m)}) {Text(if(m==0)s.sleepOffLabel else s.sleepRemainingLabel(m*60L))} } }
      }
    }
    if(detail=="lyrics") item { SettingsRow(Icons.Rounded.Lyrics,accent,s.lyricCustomTitle,"",fg,onOpenLyricCustomization) }
    if(detail=="about" && lastLyricDiagnostic!=null) item { Text(lastLyricDiagnostic) }
    if (com.example.BuildConfig.DEBUG && detail=="about") item { GalleryEntry() }
    // 个人曲库与专辑库包统计总览
    if(detail=="about") item {
      InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 20.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          StatMetricBlock(value = "$totalTracksCount", label = s.statTracks, accent = accent, fg = fg)
          StatMetricBlock(value = "$totalAlbumsCount", label = s.statAlbums, accent = accent, fg = fg)
          StatMetricBlock(value = "$cachedAnimatedAlbumsCount", label = s.statAnimatedCovers, accent = accent, fg = fg)
          StatMetricBlock(value = "$analyzedCount", label = s.statAutoMix, accent = accent, fg = fg)
        }
      }
    }

    // 语言切换（简体中文 / English / 日本語）
    if(detail=="language") item {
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

    // 专辑库包 & 动态封面缓存管理
    if(detail=="appearance") item {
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
            onClick = { pendingClear="art" },
          )
        }
      }
    }

    // 液态玻璃外观与封面展示
    if(detail=="appearance") item {
      GlassSettingsSection(title = s.appearanceSection, icon = Icons.Rounded.Palette, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        AppFontSetting(settings.appFont,onSetAppFont)
        com.aura.music.data.AccentChoice.entries.zip(s.accentLabels).forEach { (choice, label) ->
          Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onSetAccent(choice) }, verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.RadioButton(selected = choice == settings.accentChoice, onClick = null, modifier = Modifier.padding(12.dp))
            Text(label)
          }
        }
        if (settings.accentChoice == com.aura.music.data.AccentChoice.CUSTOM) {
          var hex by remember(settings.customRgb) { mutableStateOf(settings.customRgb.toString(16).padStart(6, '0')) }
          OutlinedTextField(value = hex, onValueChange = { raw ->
            val candidate = raw.removePrefix("#").take(6)
            if (candidate.all { it in "0123456789abcdefABCDEF" }) {
              hex = candidate
              if (candidate.length == 6) candidate.toIntOrNull(16)?.let(onSetCustomRgb)
            }
          }, singleLine = true, label = { Text(s.accentLabels.last() + " (#RRGGBB)") })
        }
        var level by remember(settings.glassLevel) { mutableStateOf(settings.glassLevel) }
        Text("${s.glassLabel} · ${(level * 100).toInt()}%")
        if(settings.reduceTransparency) {
          androidx.compose.material3.Slider(value=level,onValueChange={},enabled=false,modifier=Modifier.semantics { contentDescription=s.glassLabel })
          Text(androidx.compose.ui.res.stringResource(com.example.R.string.glass_disabled_reason),color=subFg)
        } else com.aura.liquidglass.GlassSlider(level,{level=it;onSetGlassLevel(it)},accent,subFg.copy(alpha=.28f),Modifier.semantics { contentDescription=s.glassLabel }) { dragging,v ->
          level=if(dragging) v else settings.glassLevel
        }
        androidx.compose.runtime.CompositionLocalProvider(com.aura.liquidglass.LocalGlassStyle provides
          com.aura.liquidglass.GlassStyle.resolve(level,settings.reduceTransparency,settings.reduceMotion)) {
          TextButton({ level=.5f; onSetGlassLevel(level) },enabled=!settings.reduceTransparency,modifier=Modifier.liquidGlass()) { Text("${s.glassLabel} ↺ 50%") }
        }
        listOf(Triple(s.reduceTransparency, settings.reduceTransparency, onSetReduceTransparency),
          Triple(s.reduceMotion, settings.reduceMotion, onSetReduceMotion),
          Triple(androidx.compose.ui.res.stringResource(com.example.R.string.ui_touch_feedback),settings.hapticsEnabled,onHaptics)).forEach { (label, checked, change) ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f))
            Switch(checked, change, modifier = Modifier.semantics { contentDescription = label })
          }
        }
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

    // 动画与渲染质量分级 (Task 2)
    if(detail=="appearance") item {
      GlassSettingsSection(
        title = s.animQualitySectionTitle,
        icon = Icons.Rounded.Tune,
        cardTint = cardTint,
        isDarkTheme = isDarkTheme,
      ) {
        Text(s.animQualityDesc, color = subFg, fontSize = 12.sp)
        AnimationQualityTier.entries.forEach { tier ->
          val selected = settings.animationQualityTier == tier
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .gelPress { onSetAnimationQualityTier(tier) }
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .testTag("setting_anim_quality_${tier.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(tier.localizedTitle(s), color = if (selected) accent else fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(tier.localizedSub(s), color = subFg, fontSize = 12.sp)
            }
            if (selected) {
              Text(s.inUse, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // 评论源与隐私 Cookie + 脱敏日志 (Task 3)
    if(detail=="comments") item {
      GlassSettingsSection(
        title = s.commentSourcesSectionTitle,
        icon = Icons.Rounded.Forum,
        cardTint = cardTint,
        isDarkTheme = isDarkTheme,
      ) {
        Text(s.commentSourcesSectionDesc, color = subFg, fontSize = 12.sp)
        OutlinedTextField(
          value = neteaseCookieInput,
          onValueChange = { neteaseCookieInput = it },
          label = { Text(s.neteaseCookieLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_netease_cookie_input"),
        )
        OutlinedTextField(
          value = qqCookieInput,
          onValueChange = { qqCookieInput = it },
          label = { Text(s.qqCommentCookieLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_qq_comment_cookie_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = s.saveCookiesBtn,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.weight(1f).testTag("settings_save_cookies_btn"),
            onClick = { onSaveCommentCookies(neteaseCookieInput, qqCookieInput) },
          )
          LiquidGlassPillButton(
            text = s.clearCommentCacheBtn,
            icon = Icons.Rounded.CleaningServices,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.weight(1f).testTag("settings_clear_comment_cache_btn"),
            onClick = { pendingClear="comments" },
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(s.commentDebugToggleLabel, color = fg, fontSize = 13.sp, modifier = Modifier.weight(1f))
          Switch(
            checked = settings.commentDebugLogging,
            onCheckedChange = onSetCommentDebugLogging,
            modifier = Modifier.testTag("settings_comment_debug_switch"),
          )
        }
        LiquidGlassPillButton(
          text = s.commentDebugViewerBtn,
          icon = Icons.Rounded.BugReport,
          isDarkTheme = isDarkTheme,
          modifier = Modifier.fillMaxWidth().testTag("settings_comment_debug_viewer_btn"),
          onClick = { showDebugLogDialog = true },
        )
      }
    }

    // Lyrico 歌词保存策略
    if(detail=="lyrics") item {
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
    if(detail=="storage") item {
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
              IconButton(onClick = { pendingFolderRemoval=uriStr }, modifier = Modifier.size(48.dp)) {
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
    if(detail=="storage") item {
      GlassSettingsSection(title = s.artistRuleSection, icon = Icons.Rounded.Lyrics, cardTint = cardTint, isDarkTheme = isDarkTheme) {
        OutlinedTextField(
          value = delimitersInput,
          onValueChange = { delimitersInput = it },
          label = { Text(androidx.compose.ui.res.stringResource(com.example.R.string.artist_delimiters_lines)) },
          modifier = Modifier.fillMaxWidth(),
          maxLines = 5,
        )
        OutlinedTextField(
          value = whitelistInput,
          onValueChange = { whitelistInput = it },
          label = { Text(s.whitelistFieldLabel) },
          modifier = Modifier.fillMaxWidth(),
          minLines = 3,
          maxLines = 5,
        )
        OutlinedTextField(value=aliasInput,onValueChange={aliasInput=it},isError=aliases==null,
          label={Text(androidx.compose.ui.res.stringResource(com.example.R.string.artist_alias_rule))},modifier=Modifier.fillMaxWidth(),maxLines=6)
        if(aliases==null) Text(androidx.compose.ui.res.stringResource(com.example.R.string.artist_alias_invalid),color=MaterialTheme.colorScheme.error)
        LiquidGlassPillButton(
          text = s.saveApplyRulesBtn,
          isDarkTheme = isDarkTheme,
          highlighted = true,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            val delims = delimitersInput.lines().filter { it.isNotEmpty() }.distinct()
            val wl = whitelistInput.lines().map { it.trim() }.filter { it.isNotEmpty() }
            aliases?.let { onUpdateArtistRules(delims, wl, it) }
          },
        )
      }
    }
    com.aura.music.data.ResettablePanel.entries.firstOrNull { it.id==detail }?.let { target ->
      item(key="reset_${target.id}") { TextButton({resetTarget=target}){Text(androidx.compose.ui.res.stringResource(com.example.R.string.settings_reset_panel))} }
    }
  }

  } // retain per-panel scroll state
  } // responsive row
  pendingFolderRemoval?.let { uri ->
    AlertDialog(onDismissRequest={pendingFolderRemoval=null},title={Text(s.musicSourceSection)},text={Text(androidx.compose.ui.res.stringResource(com.example.R.string.settings_remove_folder))},
      confirmButton={TextButton({pendingFolderRemoval=null;onRemoveFolder(uri)}){Text(s.confirm)}},dismissButton={TextButton({pendingFolderRemoval=null}){Text(s.close)}})
  }
  resetTarget?.let { target ->
    val label=panels.first { it.first==target.id }.second
    AlertDialog(onDismissRequest={resetTarget=null},title={Text(label)},text={Text(androidx.compose.ui.res.stringResource(com.example.R.string.settings_reset_confirm,label))},
      confirmButton={TextButton({resetTarget=null;onResetPanel(target)}){Text(s.confirm)}},dismissButton={TextButton({resetTarget=null}){Text(s.close)}})
  }
  pendingClear?.let { target ->
    val label=when(target){"art"->s.clearCacheBtn(animatedCacheSizeMb);"comments"->s.clearCommentCacheBtn;else->s.commentDebugViewerBtn}
    AlertDialog(onDismissRequest={pendingClear=null},title={Text(label)},text={Text(androidx.compose.ui.res.stringResource(com.example.R.string.settings_clear_confirm))},
      confirmButton={TextButton({pendingClear=null;when(target){"art"->onClearAnimatedCache();"comments"->onClearCommentCache();else->onClearCommentDebugLogs()}}){Text(s.clearLabel)}},
      dismissButton={TextButton({pendingClear=null}){Text(s.close)}})
  }
  if (showDebugLogDialog) {
    com.aura.music.ui.components.GlassDialog(
      onDismissRequest = { showDebugLogDialog = false },
      modifier = Modifier.testTag("comment_debug_logs_dialog"),
      title = { Text(s.commentDebugViewerBtn, fontWeight = FontWeight.Bold) },
      text = {
        if (commentDebugLogs.isEmpty()) {
          Text(s.noDebugLogsHint, color = subFg, fontSize = 13.sp)
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(commentDebugLogs) { entry ->
              Text(
                text = "[${entry.source}/${entry.operation}] HTTP=${entry.httpCode ?: "-"} ${entry.durationMs}ms\n${entry.message}",
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = fg,
              )
              HairlineDivider(fg = fg)
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = { pendingClear="log" },
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text(s.clearLabel)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showDebugLogDialog = false },
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text(s.close)
        }
      },
    )
  }
}

@Composable
private fun StatMetricBlock(value: String, label: String, accent: Color, fg: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      color = accent,
      fontWeight = FontWeight.Bold,
      fontSize = 20.sp,
      style = TextStyle(fontFeatureSettings = "tnum"),
    )
    Text(label, color = fg.copy(alpha = 0.65f), fontSize = 11.sp)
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
  val fg = auraPalette(isDarkTheme).ink
  val accent = MaterialTheme.colorScheme.primary
  InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 20.dp) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier
              .size(28.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(accent.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
          text = title,
          color = fg,
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
          letterSpacing = (-0.2).sp,
        )
      }
      HairlineDivider(fg = fg)
      content()
    }
  }
}
