package com.aura.music.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.aura.audio.TransitionMode
import com.aura.liquidglass.DockNavItem
import com.aura.liquidglass.LiquidMergingBottomDock
import com.aura.liquidglass.LocalLiquidBackdrop
import com.aura.liquidglass.MiniPlayerDockState
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.aura.music.AuraMusicViewModel
import com.aura.music.ui.comments.SongCommentsChatScreen
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.home.HomeScreen
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.stringsFor
import com.aura.music.ui.library.LibraryScreen
import com.aura.music.ui.nowplaying.NowPlayingScreen
import com.aura.music.ui.nowplaying.NowPlayingTab
import com.aura.music.ui.onboarding.OnboardingWizardScreen
import com.aura.music.ui.search.SearchScreen
import com.aura.music.ui.settings.AiSettingsScreen
import com.aura.music.ui.settings.AutoMixModelScreen
import com.aura.music.ui.settings.LyricCustomizationScreen
import com.aura.music.ui.settings.PluginManagerScreen
import com.aura.music.ui.settings.QqMusicSheet
import com.aura.music.ui.settings.SettingsScreen
import com.aura.music.ui.theme.AuraTheme
import com.aura.music.ui.theme.resolveIsDarkTheme
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object LibraryRoute
@Serializable object SearchRoute
@Serializable object MeRoute
@Serializable object AiSettingsRoute
@Serializable object LyricCustomizationRoute
@Serializable object PluginManagerRoute
@Serializable object AutoMixModelRoute
@Serializable data class SongCommentsChatRoute(val trackId: String)

@Composable
fun AuraMusicRoot(viewModel: AuraMusicViewModel) {
  val settings by viewModel.settingsState.collectAsStateWithLifecycle()
  val tracks by viewModel.tracks.collectAsStateWithLifecycle()
  val albums by viewModel.albums.collectAsStateWithLifecycle()
  val activeAlbum by viewModel.activeAlbumEntity.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val playlistTrackCounts by viewModel.playlistTrackCounts.collectAsStateWithLifecycle()
  val activePlaylistTracks by viewModel.activePlaylistTracks.collectAsStateWithLifecycle()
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
  val manualSearchResults by viewModel.manualSearchResults.collectAsStateWithLifecycle()
  val manualSearchError by viewModel.manualSearchError.collectAsStateWithLifecycle()
  val isSearchingManualLyrics by viewModel.isSearchingManualLyrics.collectAsStateWithLifecycle()
  val sleepTimerRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
  val sleepAtEndOfTrack by viewModel.sleepAtEndOfTrack.collectAsStateWithLifecycle()
  val offlinePacks by viewModel.offlinePacks.collectAsStateWithLifecycle()
  val downloadingPackCode by viewModel.downloadingPackCode.collectAsStateWithLifecycle()
  val isFetchingModels by viewModel.isFetchingModels.collectAsStateWithLifecycle()
  val isTranslatingLyrics by viewModel.isTranslatingLyrics.collectAsStateWithLifecycle()
  val isGeneratingPlaylist by viewModel.isGeneratingPlaylist.collectAsStateWithLifecycle()
  val qqSession by viewModel.qqSession.collectAsStateWithLifecycle()
  val qqQrChallenge by viewModel.qqQrChallenge.collectAsStateWithLifecycle()
  val qqQrPollStatus by viewModel.qqQrPollStatus.collectAsStateWithLifecycle()
  val qqPlaylists by viewModel.qqPlaylists.collectAsStateWithLifecycle()
  val isLoadingQqPlaylists by viewModel.isLoadingQqPlaylists.collectAsStateWithLifecycle()
  val qqSearchResults by viewModel.qqSearchResults.collectAsStateWithLifecycle()
  val isSearchingQq by viewModel.isSearchingQq.collectAsStateWithLifecycle()
  val nowPlayingTab by viewModel.nowPlayingTab.collectAsStateWithLifecycle()
  val commentsUiState by viewModel.commentsUiState.collectAsStateWithLifecycle()
  val commentDebugLogs by viewModel.commentDebugLogs.collectAsStateWithLifecycle()
  val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
  val chatStreamError by viewModel.chatStreamError.collectAsStateWithLifecycle()

  val isDark = resolveIsDarkTheme(settings.appearanceMode)
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val auraStrings = remember(settings.appLanguage) { stringsFor(settings.appLanguage) }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  val systemMotionOff = android.os.Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled()
  val reduceNavigationMotion = settings.reduceMotion || settings.reduceTransparency || systemMotionOff
  CompositionLocalProvider(LocalAuraStrings provides auraStrings, com.aura.liquidglass.LocalGlassStyle provides
    com.aura.liquidglass.GlassStyle.resolve(settings.glassLevel, settings.reduceTransparency, settings.reduceMotion || systemMotionOff)) {
    AuraTheme(
      appearanceMode = settings.appearanceMode, accentChoice = settings.accentChoice, customRgb = settings.customRgb,
    ) {
      if (!settings.onboardingCompleted) {
        OnboardingWizardScreen(
          initialLanguage = settings.appLanguage,
          initialAppearance = settings.appearanceMode,
          initialSaveStrategy = settings.lyricoSaveStrategy,
          initialTransitionMode = settings.transitionMode,
          addedFolders = settings.musicFolderUris,
          indexedTrackCount = tracks.size,
          isScanning = isScanning,
          scanDetail = scanDetail,
          onSelectLanguage = viewModel::setAppLanguage,
          onPreviewAppearance = viewModel::setAppearanceMode,
          onScanMediaStore = viewModel::scanDeviceMediaStore,
          onAddFolder = viewModel::addMusicFolder,
          onSeedDemos = viewModel::seedSampleDemoTracks,
          onImportPlugin = viewModel::importLyricoPlugin,
          onFinishOnboarding = viewModel::completeOnboarding,
        )
        return@AuraTheme
      }

      val s = LocalAuraStrings.current
      val navController = rememberNavController()
      val backStackEntry by navController.currentBackStackEntryAsState()
      val currentRoute = backStackEntry?.destination?.route.orEmpty()

      var showNowPlaying by rememberSaveable { mutableStateOf(false) }
      var showQqMusicSheet by remember { mutableStateOf(false) }
      var pendingAlbumKeyForLibrary by remember { mutableStateOf<String?>(null) }

      val homeListState = rememberLazyListState()
      val libraryListState = rememberLazyListState()
      val searchListState = rememberLazyListState()
      val meListState = rememberLazyListState()

      val activeScrollState =
        when {
          currentRoute.contains("LibraryRoute") -> libraryListState
          currentRoute.contains("SearchRoute") -> searchListState
          currentRoute.contains("MeRoute") -> meListState
          else -> homeListState
        }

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
          !currentRoute.contains("AiSettingsRoute") &&
          !currentRoute.contains("LyricCustomizationRoute") &&
          !currentRoute.contains("PluginManagerRoute") &&
          !currentRoute.contains("AutoMixModelRoute") &&
          !currentRoute.contains("SongCommentsChatRoute")

      val selectedNavId =
        when {
          currentRoute.contains("LibraryRoute") -> "library"
          currentRoute.contains("SearchRoute") -> "search"
          currentRoute.contains("MeRoute") -> "me"
          else -> "home"
        }

      val navItems =
        remember(settings.appLanguage) {
          listOf(
            DockNavItem("home", s.navHome, Icons.Rounded.Home, "nav_home"),
            DockNavItem("library", s.navLibrary, Icons.Rounded.LibraryMusic, "nav_library"),
            DockNavItem("search", s.navSearch, Icons.Rounded.Search, "nav_search"),
            DockNavItem("me", s.navMe, Icons.Rounded.Person, "nav_me"),
          )
        }

      fun openAlbumInLibrary(albumKey: String) {
        pendingAlbumKeyForLibrary = albumKey
        navController.navigate(LibraryRoute) {
          popUpTo(HomeRoute) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }

      val activeAiLabel =
        settings.activeAiProfile?.let { p ->
          val ready = p.apiKey.isNotBlank() && p.selectedModel.isNotBlank()
          if (ready) "${p.name} · ${p.selectedModel}" else null
        }

      val appBackdrop = rememberLayerBackdrop()
      Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().layerBackdrop(appBackdrop)) {
          Scaffold(
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
          ) { _ ->
            NavHost(
              navController = navController,
              startDestination = HomeRoute,
              enterTransition = { if (reduceNavigationMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInHorizontally { it } },
              exitTransition = { if (reduceNavigationMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutHorizontally { -(it * 0.3f).toInt() } },
              popEnterTransition = { if (reduceNavigationMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInHorizontally { -(it * 0.3f).toInt() } },
              popExitTransition = { if (reduceNavigationMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutHorizontally { it } },
              modifier = Modifier.fillMaxSize(),
            ) {
              composable<HomeRoute> {
                HomeScreen(
                  tracks = tracks,
                  albums = albums,
                  features = audioFeatures,
                  playbackState = playbackState,
                  activeAlbum = activeAlbum,
                  meshPalette = meshPalette,
                  isDarkTheme = isDark,
                  isScanning = isScanning,
                  scanDetail = scanDetail,
                  listState = homeListState,
                  onPlayQueue = viewModel::playTrackList,
                  onTogglePlayPause = viewModel::togglePlayPause,
                  onOpenNowPlaying = { showNowPlaying = true },
                  onScanMediaStore = viewModel::scanDeviceMediaStore,
                  onAddFolder = viewModel::addMusicFolder,
                  onSeedDemos = viewModel::seedSampleDemoTracks,
                  onOpenAlbumInLibrary = ::openAlbumInLibrary,
                  onRunAnalysis = viewModel::runLibraryAnalysisNow,
                )
              }

              composable<LibraryRoute> {
                LibraryScreen(
                  tracks = tracks,
                  albums = albums,
                  playlists = playlists,
                  onFavorite = viewModel::toggleTrackFavorite,
                  onEnqueue = viewModel::enqueue,
                  playlistTrackCounts = playlistTrackCounts,
                  activePlaylistTracks = activePlaylistTracks,
                  features = audioFeatures,
                  activeTrackId = playbackState.currentTrack?.id,
                  isPlaying = playbackState.isPlaying,
                  activeAiLabel = activeAiLabel,
                  isGeneratingPlaylist = isGeneratingPlaylist,
                  initialSelectedAlbumKey = pendingAlbumKeyForLibrary,
                  onConsumeInitialAlbumKey = { pendingAlbumKeyForLibrary = null },
                  isDarkTheme = isDark,
                  isScanning = isScanning,
                  scanDetail = scanDetail,
                  listState = libraryListState,
                  onPlayQueue = viewModel::playTrackList,
                  onScanMediaStore = viewModel::scanDeviceMediaStore,
                  onAddFolder = viewModel::addMusicFolder,
                  onSeedDemos = viewModel::seedSampleDemoTracks,
                  onCreatePlaylist = viewModel::createPlaylist,
                  onGenerateAiPlaylist = viewModel::generateAndSaveAiPlaylist,
                  onSelectPlaylist = viewModel::loadPlaylistTracks,
                  onDeletePlaylist = viewModel::deletePlaylist,
                  onRefreshAlbumAnimatedCover = viewModel::refreshAnimatedCoverForAlbum,
                  onImportAlbumAnimatedMp4 = viewModel::importLocalAnimatedCoverForAlbum,
                  onOpenQqMusic = { showQqMusicSheet = true },
                )
              }

              composable<SearchRoute> {
                SearchScreen(
                  tracks = tracks,
                  albums = albums,
                  features = audioFeatures,
                  activeTrackId = playbackState.currentTrack?.id,
                  isDarkTheme = isDark,
                  listState = searchListState,
                  qqSession = qqSession,
                  qqSearchResults = qqSearchResults,
                  isSearchingQq = isSearchingQq,
                  onSearchQqOnline = viewModel::searchQqOnline,
                  onPlayQqTracks = viewModel::playQqTrackItems,
                  onOpenQqMusic = { showQqMusicSheet = true },
                  onPlayQueue = viewModel::playTrackList,
                  onOpenAlbum = ::openAlbumInLibrary,
                )
              }

              composable<MeRoute> {
                SettingsScreen(
                  settings = settings,
                  pluginCount = plugins.size,
                  analyzedCount = audioFeatures.size,
                  totalTracksCount = tracks.size,
                  totalAlbumsCount = albums.size,
                  cachedAnimatedAlbumsCount = albums.count { !it.animatedCoverPath.isNullOrBlank() },
                  animatedCacheSizeMb = viewModel.getAnimatedCacheSizeMb(),
                  isDarkTheme = isDark,
                  listState = meListState,
                  onSetLanguage = viewModel::setAppLanguage,
                  onSetAppearance = viewModel::setAppearanceMode,
                  onSetCoverStyle = viewModel::setCoverStyle,
                  onSetAutoAnimatedArtwork = viewModel::setAutoAnimatedArtwork,
                  onSetGlassLevel = viewModel::setGlassLevel,
                  onSetReduceTransparency = viewModel::setReduceTransparency,
                  onSetReduceMotion = viewModel::setReduceMotion,
                  onSetAccent = viewModel::setAccent,
                  onSetCustomRgb = viewModel::setCustomRgb,
                  onSetSaveStrategy = viewModel::setLyricoSaveStrategy,
                  onScanMediaStore = viewModel::scanDeviceMediaStore,
                  onAddFolder = viewModel::addMusicFolder,
                  onRemoveFolder = viewModel::removeMusicFolder,
                  onRescanLibrary = viewModel::rescanAllSources,
                  onBatchDetectAnimatedCovers = viewModel::batchDetectMissingAnimatedCovers,
                  onClearAnimatedCache = viewModel::clearAnimatedCoverCache,
                  onUpdateArtistRules = viewModel::updateArtistRules,
                  onOpenAiSettings = { navController.navigate(AiSettingsRoute) },
                  onOpenLyricCustomization = { navController.navigate(LyricCustomizationRoute) },
                  onOpenPluginManager = { navController.navigate(PluginManagerRoute) },
                  onOpenAutoMixModels = { navController.navigate(AutoMixModelRoute) },
                  initialNeteaseCookie = viewModel.encryptedCookieStore.getNeteaseCookie(),
                  initialQqCommentCookie = viewModel.encryptedCookieStore.getQqCommentCookie(),
                  commentDebugLogs = commentDebugLogs,
                  onSetAnimationQualityTier = viewModel::setAnimationQualityTier,
                  onSaveCommentCookies = viewModel::saveCommentCookies,
                  onClearCommentCache = viewModel::clearCommentCache,
                  onSetCommentDebugLogging = viewModel::setCommentDebugLogging,
                  onClearCommentDebugLogs = viewModel::clearCommentDebugLogs,
                )
              }

              composable<AiSettingsRoute> {
                AiSettingsScreen(
                  settings = settings,
                  offlinePacks = offlinePacks,
                  downloadingPackCode = downloadingPackCode,
                  isFetchingModels = isFetchingModels,
                  isDarkTheme = isDark,
                  onSelectProfile = viewModel::selectAiProfile,
                  onSaveProfile = viewModel::saveAiProfile,
                  onDeleteCustomProfile = viewModel::deleteCustomAiProfile,
                  onFetchModels = viewModel::fetchModelsForProfile,
                  onSetTranslationPreferences = viewModel::setTranslationPreferences,
                  onRefreshOfflinePacks = viewModel::refreshOfflinePacks,
                  onDownloadOfflinePack = viewModel::downloadOfflinePack,
                  onDeleteOfflinePack = viewModel::deleteOfflinePack,
                  onBack = { navController.popBackStack() },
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
                    runCatching { context.startActivity(intent) }
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PluginManagerRoute> {
                PluginManagerScreen(
                  plugins = plugins,
                  settings = settings,
                  qqSession = qqSession,
                  isDarkTheme = isDark,
                  onImportPlugin = viewModel::importLyricoPlugin,
                  onImportPluginUrl = viewModel::importLyricoPluginFromUrl,
                  onToggleEnabled = viewModel::togglePluginEnabled,
                  onMovePriority = viewModel::movePluginPriority,
                  onUpdateConfig = viewModel::updatePluginConfig,
                  onRemovePlugin = viewModel::removePlugin,
                  onResetBuiltins = viewModel::resetBuiltinPlugins,
                  onSetPreferredFormat = viewModel::setPreferredLyricFormat,
                  onSetSaveStrategy = viewModel::setLyricoSaveStrategy,
                  onSetMatchPreferences = viewModel::setLyricoMatchPreferences,
                  onSetLyricoUiStyle = viewModel::setLyricoUiStyle,
                  onTestPlugin = viewModel::testPluginSearch,
                  onOpenQqMusic = { showQqMusicSheet = true },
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
                  onSetBackgroundStrategy = viewModel::setBackgroundAnalysisStrategy,
                  onUpdateTransitionSettings = viewModel::setTransitionSettings,
                  onBack = { navController.popBackStack() },
                )
              }

              composable<SongCommentsChatRoute> { backStack ->
                val args = backStack.toRoute<SongCommentsChatRoute>()
                val targetTrack =
                  remember(args.trackId, tracks, playbackState.currentTrack) {
                    tracks.firstOrNull { it.id == args.trackId }
                      ?: playbackState.currentTrack?.let { cur ->
                        if (cur.id == args.trackId) {
                          com.aura.music.data.TrackEntity(
                            id = cur.id,
                            uriString = cur.uriString,
                            folderTreeUri = null,
                            title = cur.title,
                            artist = cur.artist,
                            splitArtistsPipe = "|${cur.artist}|",
                            album = cur.album,
                            albumArtist = cur.albumArtist,
                            albumKey = cur.albumKey,
                            genre = "",
                            trackNumber = 0,
                            year = 0,
                            isrc = "",
                            durationMs = cur.durationMs,
                            bitrateKbps = 0,
                            sampleRateHz = 0,
                            channels = 2,
                            bitDepth = 16,
                            codecName = "",
                            bpm = null,
                            initialKey = null,
                            replayGainDb = null,
                            embeddedLyrics = null,
                            coverPath = cur.coverPath,
                          )
                        } else null
                      }
                  }
                LaunchedEffect(targetTrack?.id) {
                  if (targetTrack != null) {
                    viewModel.openSongComments(targetTrack)
                  }
                }
                val chatMessages by
                  remember(args.trackId) { viewModel.observeChatMessages(args.trackId) }
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                SongCommentsChatScreen(
                  track = targetTrack,
                  playbackState = playbackState,
                  commentsState = commentsUiState,
                  chatMessages = chatMessages,
                  isChatStreaming = isChatStreaming,
                  chatStreamError = chatStreamError,
                  isAiConfigured = viewModel.isAiProfileConfiguredForChat(),
                  aiChatPrivacyConfirmed = settings.aiChatPrivacyConfirmed,
                  activeAiLabel = activeAiLabel,
                  isDarkTheme = isDark,
                  onBack = { navController.popBackStack() },
                  onTogglePlayPause = viewModel::togglePlayPause,
                  onSkipNext = viewModel::skipNext,
                  onSelectCommentSource = { src -> viewModel.selectCommentSource(src, targetTrack) },
                  onSelectCommentSort = { srt -> viewModel.selectCommentSort(srt, targetTrack) },
                  onRefreshComments = { viewModel.refreshSongComments(targetTrack) },
                  onLoadMoreComments = { viewModel.loadMoreSongComments(targetTrack) },
                  onToggleCommentReplies = viewModel::toggleCommentReplies,
                  onSearchManualCandidates = { kw -> viewModel.searchManualCommentCandidates(kw, targetTrack) },
                  onSelectManualCandidate = { cand -> viewModel.selectManualCommentCandidate(cand, targetTrack) },
                  onAgreeAiPrivacy = { viewModel.setAiChatPrivacyConfirmed(true) },
                  onSendChatMessage = { prompt ->
                    if (targetTrack != null) viewModel.sendSongChatMessage(targetTrack, prompt)
                  },
                  onStopChatGeneration = viewModel::stopSongChatGeneration,
                  onRegenerateLastChat = {
                    if (targetTrack != null) viewModel.regenerateLastChatResponse(targetTrack)
                  },
                  onClearChatHistory = { viewModel.clearSongChatHistory(args.trackId) },
                  onOpenAiSettings = { navController.navigate(AiSettingsRoute) },
                  onOpenCommentCookieSettings = {
                    navController.navigate(MeRoute) {
                      popUpTo(HomeRoute) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  onShowStatusMessage = viewModel::showMessage,
                )
              }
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

          CompositionLocalProvider(LocalLiquidBackdrop provides appBackdrop) {
            LiquidMergingBottomDock(
              navItems = navItems,
              selectedNavId = selectedNavId,
              onSelectNav = { id ->
                val route: Any =
                  when (id) {
                    "library" -> LibraryRoute
                    "search" -> SearchRoute
                    "me" -> MeRoute
                    else -> HomeRoute
                  }
                navController.navigate(route) {
                  popUpTo(HomeRoute) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              miniPlayer = miniState,
              miniTint = if (settings.dynamicAlbumTheme) com.aura.music.ui.theme.artworkTint(meshPalette.primary, isDark) else null,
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
        }

        AnimatedVisibility(
          visible = showNowPlaying,
          enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = 320f)) { it },
          exit = slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) { it },
        ) {
          BackHandler {
            if (nowPlayingTab != NowPlayingTab.COVER) {
              viewModel.selectNowPlayingTab(NowPlayingTab.COVER)
            } else {
              showNowPlaying = false
            }
          }
          val activeEntity = tracks.firstOrNull { it.id == playbackState.currentTrack?.id }
          val stablePositionProvider = remember(viewModel) { { viewModel.livePositionMs } }
          NowPlayingScreen(
            playbackState = playbackState,
            activeAlbum = activeAlbum,
            activeLyrics = activeLyrics,
            trackOffsetMs = activeEntity?.lyricOffsetMs ?: 0L,
            isCurrentTrackFavorite = activeEntity?.isFavorite ?: false,
            isTranslatingLyrics = isTranslatingLyrics,
            coverStyle = settings.coverStyle,
            lyricConfig = settings.lyricConfig,
            meshPalette = meshPalette,
            isDarkTheme = isDark,
            plugins = plugins,
            manualSearchResults = manualSearchResults,
            manualSearchError = manualSearchError,
            isSearchingManualLyrics = isSearchingManualLyrics,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            sleepAtEndOfTrack = sleepAtEndOfTrack,
            currentTab = nowPlayingTab,
            onSelectTab = viewModel::selectNowPlayingTab,
            onToggleLyricsTab = viewModel::toggleLyricsTab,
            onToggleQueueTab = viewModel::toggleQueueTab,
            onDismiss = { showNowPlaying = false },
            onTogglePlayPause = viewModel::togglePlayPause,
            onSeekToMs = viewModel::seekTo,
            onSkipNext = viewModel::skipNext,
            onSkipPrevious = viewModel::skipPrevious,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeatMode = viewModel::cycleRepeatMode,
            onToggleFavorite = viewModel::toggleTrackFavorite,
            onToggleCoverStyle = {
              val next =
                if (settings.coverStyle == com.aura.music.data.HalcyonCoverStyle.ROUNDED_SQUARE) {
                  com.aura.music.data.HalcyonCoverStyle.IMMERSIVE_LARGE
                } else {
                  com.aura.music.data.HalcyonCoverStyle.ROUNDED_SQUARE
                }
              viewModel.setCoverStyle(next)
            },
            onSetPlaybackSpeed = viewModel::setPlaybackSpeed,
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
            onSearchLyricsManually = viewModel::searchLyricsManually,
            onApplyManualLyricCandidate = viewModel::applyManualLyricCandidate,
            onTranslateOrToggleLyrics = viewModel::translateOrToggleActiveLyrics,
            onRefreshAnimatedCover = viewModel::refreshAnimatedCoverForAlbum,
            onImportAnimatedCoverMp4 = viewModel::importLocalAnimatedCoverForAlbum,
            onPlayQueueIndex = { idx ->
              val queueTracks =
                playbackState.queue.mapNotNull { q -> tracks.firstOrNull { it.id == q.id } }
              if (queueTracks.isNotEmpty()) {
                viewModel.playTrackList(queueTracks, idx)
              }
            },
            onStartSleepTimerMinutes = viewModel::startSleepTimerMinutes,
            onSleepAtEndOfTrack = viewModel::setSleepAtEndOfTrack,
            onCancelSleepTimer = viewModel::cancelSleepTimer,
            onOpenAiSettings = {
              showNowPlaying = false
              navController.navigate(AiSettingsRoute)
            },
            onOpenLyricCustomization = {
              showNowPlaying = false
              navController.navigate(LyricCustomizationRoute)
            },
            onOpenAlbumInLibrary = { albumKey ->
              showNowPlaying = false
              openAlbumInLibrary(albumKey)
            },
            positionProvider = stablePositionProvider,
            playlists = playlists,
            onAddToPlaylist = viewModel::addTrackToPlaylist,
            onSetEqPreset = viewModel::setAudioEqPreset,
            onSetAudioQuality = viewModel::setPlaybackAudioQuality,
            onToggleShowTranslation = viewModel::toggleShowTranslation,
            onToggleShowTransliteration = viewModel::toggleShowTransliteration,
            animationQualityTier = settings.animationQualityTier,
            onOpenCommentsChat = {
              val tid = playbackState.currentTrack?.id ?: activeEntity?.id
              if (!tid.isNullOrBlank()) {
                activeEntity?.let { viewModel.openSongComments(it) }
                showNowPlaying = false
                navController.navigate(SongCommentsChatRoute(tid))
              }
            },
          )
        }

        if (showQqMusicSheet) {
          QqMusicSheet(
            session = qqSession,
            qrChallenge = qqQrChallenge,
            qrPollStatus = qqQrPollStatus,
            playlists = qqPlaylists,
            isLoadingPlaylists = isLoadingQqPlaylists,
            isDarkTheme = isDark,
            onStartQrLogin = viewModel::startQqQrLogin,
            onSelectQuality = viewModel::setQqAudioQuality,
            onImportManualCookie = viewModel::importQqManualCookie,
            onRefreshPlaylists = viewModel::refreshQqPlaylists,
            onImportPlaylist = viewModel::importOrPlayQqPlaylist,
            onLogout = viewModel::logoutQq,
            onDismiss = {
              viewModel.stopQqQrPolling()
              showQqMusicSheet = false
            },
          )
        }
      }
    }
  }
}
