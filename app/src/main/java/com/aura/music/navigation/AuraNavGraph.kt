package com.aura.music.navigation

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aura.audio.TransitionMode
import com.aura.automix.CamelotWheel
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.DockNavItem
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.LiquidMergingBottomDock
import com.aura.liquidglass.MiniPlayerDockState
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.AuraMusicViewModel
import com.aura.music.data.TrackEntity
import com.aura.music.ui.library.LibraryScreen
import com.aura.music.ui.library.TrackArtworkBox
import com.aura.music.ui.nowplaying.NowPlayingScreen
import com.aura.music.ui.onboarding.OnboardingWizardScreen
import com.aura.music.ui.settings.AutoMixModelScreen
import com.aura.music.ui.settings.LyricCustomizationScreen
import com.aura.music.ui.settings.PluginManagerScreen
import com.aura.music.ui.settings.SettingsScreen
import com.aura.music.ui.theme.AuraMusicTheme
import com.aura.music.ui.theme.resolveIsDarkTheme
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable object LibraryRoute
@Serializable object DiscoverMixRoute
@Serializable object SettingsRoute
@Serializable object LyricCustomizationRoute
@Serializable object PluginManagerRoute
@Serializable object AutoMixModelRoute

@Composable
fun AuraMusicRoot(viewModel: AuraMusicViewModel) {
  val settings by viewModel.settingsState.collectAsStateWithLifecycle()
  val tracks by viewModel.tracks.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val activeLyrics by viewModel.activeLyrics.collectAsStateWithLifecycle()
  val meshPalette by viewModel.meshPalette.collectAsStateWithLifecycle()
  val plugins by viewModel.plugins.collectAsStateWithLifecycle()
  val modelStatuses by viewModel.modelStatuses.collectAsStateWithLifecycle()
  val audioFeatures by viewModel.audioFeatures.collectAsStateWithLifecycle()
  val isAnalyzing by viewModel.isAnalyzingLibrary.collectAsStateWithLifecycle()
  val analysisProgress by viewModel.analysisProgress.collectAsStateWithLifecycle()
  val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
  val scanDetail by viewModel.scanDetail.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

  val isDark = resolveIsDarkTheme(settings.appearanceMode)
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  AuraMusicTheme(appearanceMode = settings.appearanceMode) {
    if (!settings.onboardingCompleted) {
      OnboardingWizardScreen(
        initialAppearance = settings.appearanceMode,
        initialSaveStrategy = settings.lyricoSaveStrategy,
        initialTransitionMode = settings.transitionMode,
        addedFolders = settings.musicFolderUris,
        indexedTrackCount = tracks.size,
        isScanning = isScanning,
        scanDetail = scanDetail,
        onPreviewAppearance = viewModel::setAppearanceMode,
        onAddFolder = viewModel::addMusicFolder,
        onSeedDemos = viewModel::seedSampleDemoTracks,
        onImportPlugin = viewModel::importLyricoPlugin,
        onFinishOnboarding = viewModel::completeOnboarding,
      )
      return@AuraMusicTheme
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()

    var showNowPlaying by remember { mutableStateOf(false) }

    val libraryListState = rememberLazyListState()
    val mixListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    val activeScrollState =
      when {
        currentRoute.contains("DiscoverMixRoute") -> mixListState
        currentRoute.contains("SettingsRoute") -> settingsListState
        else -> libraryListState
      }

    // Track scroll direction to contract/expand Liquid Glass bottom capsules
    var isScrolledDown by remember { mutableStateOf(false) }
    var lastIndex by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeScrollState) {
      snapshotFlow { activeScrollState.firstVisibleItemIndex to activeScrollState.firstVisibleItemScrollOffset }
        .collect { (idx, off) ->
          if (idx == 0 && off < 40) {
            isScrolledDown = false
          } else if (idx > lastIndex || (idx == lastIndex && off > lastOffset + 12)) {
            isScrolledDown = true
          } else if (idx < lastIndex || off < lastOffset - 12) {
            isScrolledDown = false
          }
          lastIndex = idx
          lastOffset = off
        }
    }

    val scrollOffsetPx by
      remember(activeScrollState) {
        derivedStateOf {
          activeScrollState.firstVisibleItemIndex * 180f + activeScrollState.firstVisibleItemScrollOffset
        }
      }

    val showBottomDock =
      !showNowPlaying &&
        !currentRoute.contains("LyricCustomizationRoute") &&
        !currentRoute.contains("PluginManagerRoute") &&
        !currentRoute.contains("AutoMixModelRoute")

    val selectedNavId =
      when {
        currentRoute.contains("DiscoverMixRoute") -> "mix"
        currentRoute.contains("SettingsRoute") -> "settings"
        else -> "library"
      }

    val navItems =
      remember {
        listOf(
          DockNavItem("library", "Library", Icons.Rounded.LibraryMusic, "nav_library"),
          DockNavItem("mix", "Auto Mix", Icons.Rounded.GraphicEq, "nav_automix"),
          DockNavItem("settings", "Settings", Icons.Rounded.Settings, "nav_settings"),
        )
      }

    Box(modifier = Modifier.fillMaxSize()) {
      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
      ) { _ ->
        NavHost(
          navController = navController,
          startDestination = LibraryRoute,
          modifier = Modifier.fillMaxSize(),
        ) {
          composable<LibraryRoute> {
            LibraryScreen(
              tracks = tracks,
              playlists = playlists,
              features = audioFeatures,
              activeTrackId = playbackState.currentTrack?.id,
              isDarkTheme = isDark,
              isScanning = isScanning,
              scanDetail = scanDetail,
              listState = libraryListState,
              onPlayQueue = { list, idx ->
                viewModel.playTrackList(list, idx)
              },
              onAddFolder = viewModel::addMusicFolder,
              onSeedDemos = viewModel::seedSampleDemoTracks,
              onCreatePlaylist = viewModel::createPlaylist,
            )
          }

          composable<DiscoverMixRoute> {
            AutoMixDiscoverScreen(
              tracks = tracks,
              features = audioFeatures,
              isDarkTheme = isDark,
              listState = mixListState,
              onPlayOrderedSet = { ordered ->
                viewModel.playTrackList(ordered, 0)
                showNowPlaying = true
              },
              onRunAnalysis = viewModel::runLibraryAnalysisNow,
            )
          }

          composable<SettingsRoute> {
            SettingsScreen(
              settings = settings,
              pluginCount = plugins.size,
              analyzedCount = audioFeatures.size,
              totalTracksCount = tracks.size,
              isDarkTheme = isDark,
              listState = settingsListState,
              onSetAppearance = viewModel::setAppearanceMode,
              onSetSaveStrategy = viewModel::setLyricoSaveStrategy,
              onAddFolder = viewModel::addMusicFolder,
              onRemoveFolder = viewModel::removeMusicFolder,
              onRescanLibrary = viewModel::rescanAllFolders,
              onUpdateArtistRules = viewModel::updateArtistRules,
              onOpenLyricCustomization = { navController.navigate(LyricCustomizationRoute) },
              onOpenPluginManager = { navController.navigate(PluginManagerRoute) },
              onOpenAutoMixModels = { navController.navigate(AutoMixModelRoute) },
            )
          }

          composable<LyricCustomizationRoute> {
            LyricCustomizationScreen(
              config = settings.lyricConfig,
              isDarkTheme = isDark,
              onUpdateConfig = viewModel::updateLyricConfig,
              onImportFont = viewModel::importCustomLyricFont,
              onRequestOverlayPermission = {
                val intent = viewModel.floatingOverlay.createOverlayPermissionIntent()
                context.startActivity(intent)
              },
              onBack = { navController.popBackStack() },
            )
          }

          composable<PluginManagerRoute> {
            PluginManagerScreen(
              plugins = plugins,
              isDarkTheme = isDark,
              onImportPlugin = viewModel::importLyricoPlugin,
              onToggleEnabled = viewModel::togglePluginEnabled,
              onMovePriority = viewModel::movePluginPriority,
              onUpdateConfig = viewModel::updatePluginConfig,
              onRemovePlugin = viewModel::removePlugin,
              onBack = { navController.popBackStack() },
            )
          }

          composable<AutoMixModelRoute> {
            AutoMixModelScreen(
              settings = settings,
              modelStatuses = modelStatuses,
              analyzedFeatures = audioFeatures,
              isAnalyzing = isAnalyzing,
              analysisProgress = analysisProgress,
              isDarkTheme = isDark,
              onDownloadModel = viewModel::downloadAutoMixModel,
              onPauseDownload = viewModel::pauseAutoMixDownload,
              onImportOnnx = viewModel::importLocalOnnxModel,
              onDeleteModel = viewModel::deleteAutoMixModel,
              onRunAnalysis = viewModel::runLibraryAnalysisNow,
              onUpdateTransitionSettings = viewModel::setTransitionSettings,
              onBack = { navController.popBackStack() },
            )
          }
        }
      }

      if (showBottomDock) {
        val curTrack = playbackState.currentTrack
        val miniState =
          curTrack?.let { t ->
            val dur = playbackState.durationMs.coerceAtLeast(1L)
            MiniPlayerDockState(
              title = t.title,
              artist = t.artist,
              isPlaying = playbackState.isPlaying,
              progress = (playbackState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
              audioEnergy = playbackState.audioEnergy,
              autoMixActiveLabel = playbackState.autoMixState.statusLabel,
            )
          }

        LiquidMergingBottomDock(
          navItems = navItems,
          selectedNavId = selectedNavId,
          onSelectNav = { id ->
            val route: Any =
              when (id) {
                "mix" -> DiscoverMixRoute
                "settings" -> SettingsRoute
                else -> LibraryRoute
              }
            navController.navigate(route) {
              popUpTo(LibraryRoute) { saveState = true }
              launchSingleTop = true
              restoreState = true
            }
          },
          miniPlayer = miniState,
          isScrolledDown = isScrolledDown,
          scrollOffsetPx = scrollOffsetPx,
          isDarkTheme = isDark,
          onOpenNowPlaying = { showNowPlaying = true },
          onTogglePlayPause = viewModel::togglePlayPause,
          onSkipNext = viewModel::skipNext,
          modifier = Modifier.align(Alignment.BottomCenter),
          artworkContent = {
            TrackArtworkBox(coverPath = curTrack?.coverPath, modifier = Modifier.fillMaxSize())
          },
        )
      }

      AnimatedVisibility(
        visible = showNowPlaying,
        enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = 320f)) { it },
        exit = slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) { it },
      ) {
        BackHandler { showNowPlaying = false }
        val activeEntity = tracks.firstOrNull { it.id == playbackState.currentTrack?.id }
        NowPlayingScreen(
          playbackState = playbackState,
          activeLyrics = activeLyrics,
          trackOffsetMs = activeEntity?.lyricOffsetMs ?: 0L,
          lyricConfig = settings.lyricConfig,
          meshPalette = meshPalette,
          isDarkTheme = isDark,
          allTracks = tracks,
          onDismiss = { showNowPlaying = false },
          onTogglePlayPause = viewModel::togglePlayPause,
          onSeekToMs = viewModel::seekTo,
          onSkipNext = viewModel::skipNext,
          onSkipPrevious = viewModel::skipPrevious,
          onCycleTransitionMode = {
            val next =
              when (settings.transitionMode) {
                TransitionMode.AUTO_MIX -> TransitionMode.FIXED_CROSSFADE
                TransitionMode.FIXED_CROSSFADE -> TransitionMode.GAPLESS_CUT
                TransitionMode.GAPLESS_CUT -> TransitionMode.AUTO_MIX
              }
            viewModel.setTransitionMode(next)
          },
          onAdjustLyricOffset = { delta ->
            activeEntity?.let { viewModel.adjustTrackLyricOffset(it.id, delta) }
          },
          onResetLyricOffset = {
            activeEntity?.let { viewModel.resetTrackLyricOffset(it.id) }
          },
          onFetchLyricsWithLyrico = viewModel::forceFetchLyricsWithLyrico,
          onPlayQueueIndex = { idx ->
            val queueTracks =
              playbackState.queue.mapNotNull { q -> tracks.firstOrNull { it.id == q.id } }
            if (queueTracks.isNotEmpty()) {
              viewModel.playTrackList(queueTracks, idx)
            }
          },
        )
      }
    }
  }
}

@Composable
private fun AutoMixDiscoverScreen(
  tracks: List<TrackEntity>,
  features: Map<String, TrackAudioFeatures>,
  isDarkTheme: Boolean,
  listState: LazyListState,
  onPlayOrderedSet: (List<TrackEntity>) -> Unit,
  onRunAnalysis: () -> Unit,
) {
  val fg = MaterialTheme.colorScheme.onBackground
  val subFg = MaterialTheme.colorScheme.onSurfaceVariant
  val cardTint = if (isDarkTheme) Color(0xAA171B26) else Color(0xDCFFFFFF)
  val accent = MaterialTheme.colorScheme.primary

  // Build harmonic Camelot + BPM-sorted DJ set
  val harmonicSet =
    remember(tracks, features) {
      if (tracks.isEmpty()) emptyList()
      else {
        val remaining = tracks.toMutableList()
        val ordered = mutableListOf<TrackEntity>()
        ordered.add(remaining.removeAt(0))
        while (remaining.isNotEmpty()) {
          val prev = ordered.last()
          val prevFeat = features[prev.id]
          val next =
            remaining.minByOrNull { cand ->
              val candFeat = features[cand.id]
              if (prevFeat == null || candFeat == null) {
                100.0
              } else {
                val bpmDiff = abs(prevFeat.bpm - candFeat.bpm)
                val keyBonus = if (CamelotWheel.isHarmonicCompatible(prevFeat.camelotKey, candFeat.camelotKey)) 0.0 else 25.0
                bpmDiff + keyBonus
              }
            } ?: remaining.first()
          remaining.remove(next)
          ordered.add(next)
        }
        ordered
      }
    }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().statusBarsPadding().testTag("automix_discover_list"),
    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 190.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text("AI Auto Mix", style = MaterialTheme.typography.displaySmall, color = fg)
      Text(
        "Harmonic Camelot Wheel sequencing & beat-matched dual-deck transitions",
        color = subFg,
        fontSize = 13.sp,
      )
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LiquidGlassPillButton(
          text = "Start Harmonic Set",
          icon = Icons.Rounded.PlayArrow,
          isDarkTheme = isDarkTheme,
          highlighted = true,
          modifier = Modifier.weight(1f).testTag("start_harmonic_set_btn"),
          onClick = { if (harmonicSet.isNotEmpty()) onPlayOrderedSet(harmonicSet) },
        )
        LiquidGlassPillButton(
          text = "Analyze Beats",
          icon = Icons.Rounded.AutoAwesome,
          isDarkTheme = isDarkTheme,
          modifier = Modifier.weight(1f),
          onClick = onRunAnalysis,
        )
      }
    }

    itemsIndexed(harmonicSet, key = { _, t -> t.id }) { idx, track ->
      val feat = features[track.id]
      val cardFg = AdaptiveLuminance.adaptiveForeground(cardTint)
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(
              style = LiquidGlassStyle(cornerRadius = 20.dp, tintColor = cardTint, isDarkBehind = isDarkTheme)
            )
            .gelPress {
              onPlayOrderedSet(harmonicSet.drop(idx) + harmonicSet.take(idx))
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${idx + 1}",
          color = accent,
          fontWeight = FontWeight.Bold,
          fontSize = 14.sp,
          modifier = Modifier.width(24.dp),
        )
        TrackArtworkBox(
          coverPath = track.coverPath,
          modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(track.title, color = cardFg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
          Text(track.artist, color = cardFg.copy(alpha = 0.68f), fontSize = 12.sp, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = feat?.let { "${it.bpm.roundToInt()} BPM" } ?: (track.bpm?.let { "${it.roundToInt()} BPM" } ?: "Pending"),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
          )
          Text(
            text = feat?.camelotKey ?: (track.initialKey ?: "--"),
            style = MaterialTheme.typography.labelMedium,
            color = cardFg.copy(alpha = 0.72f),
          )
        }
      }
    }
  }
}
