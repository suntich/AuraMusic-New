package com.aura.music.navigation

import com.aura.music.ui.components.CoverTransitionHost
import com.aura.music.ui.components.CoverTransitionSide
import com.aura.music.ui.components.transitionCover
import com.aura.music.ui.browse.*
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Cloud
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.aura.music.data.artistNames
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
@Serializable object CloudRoute
@Serializable data class BrowseDetailRoute(val kind: String, val key: String, val cloud: Boolean, val allSources:Boolean=false, val ownerTab:String="home")
@Serializable object SearchRoute
@Serializable object AccountRoute
@Serializable object SettingsRoute
@Serializable object MeRoute
@Serializable object AiSettingsRoute
@Serializable object LyricCustomizationRoute
@Serializable object PluginManagerRoute
@Serializable object AutoMixModelRoute
@Serializable data class SongCommentsChatRoute(val trackId: String)

/** Bottom tabs and Home shortcuts share a single save/restore policy. */
internal fun androidx.navigation.NavHostController.openTopLevel(route: Any) {
  navigate(route) {
    popUpTo(HomeRoute) { saveState = true }
    launchSingleTop = true
    restoreState = true
  }
}

@Composable
fun AuraMusicRoot(viewModel: AuraMusicViewModel) {
  val settings by viewModel.settingsState.collectAsStateWithLifecycle()
  val tracks by viewModel.tracks.collectAsStateWithLifecycle()
  val history by viewModel.searchHistory.collectAsStateWithLifecycle()
  val playLog by viewModel.browsePlayLog.collectAsStateWithLifecycle()
  val local by viewModel.localSongs.collectAsStateWithLifecycle()
  val online by viewModel.onlineSongs.collectAsStateWithLifecycle()
  val localAlbums by viewModel.localAlbums.collectAsStateWithLifecycle()
  val localLists by viewModel.localPlaylists.collectAsStateWithLifecycle()
  val cloudLists by viewModel.onlinePlaylists.collectAsStateWithLifecycle()
  val albums by viewModel.albums.collectAsStateWithLifecycle()
  val activeAlbum by viewModel.activeAlbumEntity.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val localCounts by viewModel.localCounts.collectAsStateWithLifecycle()
  val playlistTrackCounts = remember(localCounts) { localCounts.associate { it.playlistId to it.count } }
  val activePlaylistTracks by viewModel.activePlaylistTracks.collectAsStateWithLifecycle()
  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val lyricSession by viewModel.lyricState.collectAsStateWithLifecycle()
  val lyricPreview by viewModel.lyricPreview.collectAsStateWithLifecycle()
  val sameSong = lyricSession.request.trackId == playbackState.currentTrack?.id
  val activeLyrics = lyricSession.lyrics.takeIf { sameSong }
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
  val highContrast = com.aura.liquidglass.rememberHighContrastText()
  val reduceNavigationMotion = highContrast || settings.reduceMotion || settings.reduceTransparency || systemMotionOff
  val platformHaptics=androidx.compose.ui.platform.LocalHapticFeedback.current
  val appHaptics=remember(platformHaptics,settings.hapticsEnabled){ object:androidx.compose.ui.hapticfeedback.HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType:androidx.compose.ui.hapticfeedback.HapticFeedbackType){
      if(settings.hapticsEnabled) platformHaptics.performHapticFeedback(hapticFeedbackType)
    }
  } }
  CompositionLocalProvider(androidx.compose.ui.platform.LocalHapticFeedback provides appHaptics, LocalAuraStrings provides auraStrings, com.aura.liquidglass.LocalGlassStyle provides
    com.aura.liquidglass.GlassStyle.resolve(settings.glassLevel, highContrast || settings.reduceTransparency, settings.reduceMotion || systemMotionOff)) {
    AuraTheme(
      appearanceMode = settings.appearanceMode, accentChoice = settings.accentChoice, customRgb = settings.customRgb, appFont = settings.appFont,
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
      var draggingPlayer by remember { mutableStateOf(false) }
      val pull=remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
      var viewport by remember { mutableIntStateOf(1) }
      val playerOffset=remember { androidx.compose.animation.core.Animatable(0f) }
      var settling by remember { mutableStateOf(false) }
      LaunchedEffect(settling) {
        if(settling){
          playerOffset.snapTo(pull.floatValue)
          playerOffset.animateTo(if(showNowPlaying) 1f else 0f,spring(.82f,400f))
          settling=false;draggingPlayer=false;pull.floatValue=0f
        }
      }
      var showQqMusicSheet by remember { mutableStateOf(false) }
      var pendingAlbumKeyForLibrary by rememberSaveable { mutableStateOf<String?>(null) }

      var pendingCategory by rememberSaveable { mutableStateOf<String?>(null) }
      val homeListState = rememberLazyListState()
      val libraryListState = rememberLazyListState()
      val searchListState = rememberLazyListState()
      val meListState = rememberLazyListState()

      var isScrolledDown by remember(currentRoute) { mutableStateOf(false) }
      var searchFocused by remember(currentRoute) { mutableStateOf(false) }
      val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 32.dp.toPx() }
      val direction = remember(currentRoute, threshold) {
        object : NestedScrollConnection {
          var distance = 0f
          override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val dy = consumed.y
            if (dy.isFinite() && dy != 0f) {
              if (dy * distance < 0) distance = 0f
              distance = (distance + dy).coerceIn(-threshold, threshold)
              if (distance <= -threshold) isScrolledDown = true else if (distance >= threshold) isScrolledDown = false
            }
            return Offset.Zero
          }
        }
      }
      val showBottomDock =
        !showNowPlaying &&
          !currentRoute.contains("AccountRoute") && !currentRoute.contains("SettingsRoute") &&
          !currentRoute.contains("AiSettingsRoute") &&
          !currentRoute.contains("LyricCustomizationRoute") &&
          !currentRoute.contains("PluginManagerRoute") &&
          !currentRoute.contains("AutoMixModelRoute") &&
          !currentRoute.contains("SongCommentsChatRoute")

      val selectedNavId =
        when {
          currentRoute.contains("BrowseDetailRoute") -> backStackEntry?.toRoute<BrowseDetailRoute>()?.ownerTab ?: "home"
          currentRoute.contains("CloudRoute") -> "cloud"
          currentRoute.contains("LibraryRoute") -> "library"
          currentRoute.contains("SearchRoute") -> "search"
          currentRoute.contains("MeRoute") -> "me"
          else -> "home"
        }

      val navItems =
        remember(settings.appLanguage) {
          listOf(
            DockNavItem("home", s.navHome, Icons.Rounded.Home, "nav_home"),
            DockNavItem("library", s.localTab, Icons.Rounded.LibraryMusic, "nav_library"),
            DockNavItem("cloud", s.cloudTab, Icons.Rounded.Cloud, "nav_cloud"),
            DockNavItem("search", s.navSearch, Icons.Rounded.Search, "nav_search"),
            DockNavItem("me", s.navMe, Icons.Rounded.Person, "nav_me"),
          )
        }

      fun openAlbumInLibrary(albumKey: String) {
        pendingAlbumKeyForLibrary = albumKey
        navController.openTopLevel(LibraryRoute)
      }

      val activeAiLabel =
        settings.activeAiProfile?.let { p ->
          val ready = p.apiKey.isNotBlank() && p.selectedModel.isNotBlank()
          if (ready) "${p.name} · ${p.selectedModel}" else null
        }

      CoverTransitionHost {
      Box(modifier = Modifier.fillMaxSize().onSizeChanged {viewport=it.height.coerceAtLeast(1)}) {
        com.aura.liquidglass.LiquidGlassHost(Modifier.fillMaxSize(), scene = {
          val pageMaterial = rememberLayerBackdrop()
          Box(Modifier.fillMaxSize().layerBackdrop(pageMaterial).background(androidx.compose.material3.MaterialTheme.colorScheme.background))
          CompositionLocalProvider(LocalLiquidBackdrop provides pageMaterial) {
          Scaffold(
            // Each destination already owns its status/navigation insets.
            contentWindowInsets = WindowInsets(0,0,0,0),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
          ) { contentPadding ->
            NavHost(
              navController = navController,
              startDestination = HomeRoute,
              enterTransition = { if (reduceNavigationMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInHorizontally { it } },
              exitTransition = { if (reduceNavigationMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutHorizontally { -(it * 0.3f).toInt() } },
              popEnterTransition = { if (reduceNavigationMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInHorizontally { -(it * 0.3f).toInt() } },
              popExitTransition = { if (reduceNavigationMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutHorizontally { it } },
              modifier = Modifier.fillMaxSize().padding(contentPadding).nestedScroll(direction),
            ) {
              composable<HomeRoute> {
                BrowseHome(local, playLog, localLists, playbackState.currentTrack?.title,playbackState.currentTrack?.coverPath,isDark,homeListState,
                  { showNowPlaying = true },viewModel::playTrackList,{navController.openTopLevel(LibraryRoute)}, {navController.openTopLevel(MeRoute)},
                  {category->pendingCategory=category; navController.openTopLevel(LibraryRoute)},
                  {kind,key->navController.navigate(BrowseDetailRoute(kind,key,false))},features=audioFeatures)
              }
              composable<CloudRoute> {
                CloudPage(online,playLog,cloudLists,rememberLazyListState(),{navController.navigate(AccountRoute)},
                  {kind,key->navController.navigate(BrowseDetailRoute(kind,key,true,ownerTab="cloud"))},viewModel::playTrackList)
              }
              composable<BrowseDetailRoute> { entry ->
                val arg = entry.toRoute<BrowseDetailRoute>()
                val collection = if(arg.cloud) online else local
                val members = if(arg.kind == "playlist") remember(arg) { if(arg.allSources) viewModel.allPlaylistMembers(arg.key) else viewModel.browseMembers(arg.key, if(arg.cloud) "ONLINE" else "LOCAL") }.collectAsStateWithLifecycle(initialValue=emptyList()).value
                  else remember(arg,collection) { collection.filter { if(arg.kind == "album") it.albumKey==arg.key else it.artist==arg.key || arg.key in it.artistNames() } }
                val name = when(arg.kind) { "playlist" -> (if(arg.allSources) playlists else if(arg.cloud) cloudLists else localLists).firstOrNull { it.id==arg.key }?.name.orEmpty(); "album" -> members.firstOrNull()?.album.orEmpty(); else -> arg.key }
                var creator by rememberSaveable { mutableStateOf(false) }
                BrowseDetail(arg.kind,name,members,isDark,playbackState.currentTrack?.id,playbackState.isPlaying,
                  {kind,key->navController.navigate(BrowseDetailRoute(kind,key,arg.cloud,ownerTab=arg.ownerTab))},viewModel::playTrackList,
                  {viewModel.renamePlaylist(arg.key,it)}, {viewModel.deletePlaylist(arg.key);navController.popBackStack()}, if(arg.cloud) null else ({creator=true}))
                if(creator) com.aura.music.ui.library.AiPlaylistCreatorSheet(local,activeAiLabel,isGeneratingPlaylist,isDark,
                  {name,ids->viewModel.createPlaylist(name,ids);creator=false},{prompt,count->viewModel.generateAndSaveAiPlaylist(prompt,count){creator=false}}, {creator=false})
              }
              composable<LibraryRoute> {
                LibraryScreen(
                  initialCategory=pendingCategory,onApplyCategory={pendingCategory=null},
                  tracks = local,
                  albums = localAlbums,
                  playlists = localLists,
                  onFavorite = viewModel::toggleTrackFavorite,
                  onEnqueue = viewModel::enqueue,
                  playlistTrackCounts = playlistTrackCounts,
                  activePlaylistTracks = remember(activePlaylistTracks) { activePlaylistTracks.filter { it.sourceType == "LOCAL" } },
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
                  onBrowseDetail = { kind,key->navController.navigate(BrowseDetailRoute(kind,key,false,ownerTab="library")) },
                )
              }

              composable<SearchRoute> {
                BrowseSearch(history,viewModel::recordSearch,local, online, searchListState,isDark,{searchFocused=it},viewModel::playTrackList,
                  {kind,key,cloud->navController.navigate(BrowseDetailRoute(kind,key,cloud,ownerTab="search"))},
                  remote = qqSearchResults, searching = isSearchingQq, searchRemote = viewModel::searchQqOnline, playRemote = viewModel::playQqTrackItems)
              }
              composable<AccountRoute> {
                AccountPage(if(qqSession.isLoggedIn) qqSession.nickname.ifBlank { "QQ Music" } else "",{showQqMusicSheet=true},{navController.navigate(PluginManagerRoute)})
              }
              composable<MeRoute> {
                var creator by rememberSaveable { mutableStateOf(false) }
                PersonalPage(meListState,if(qqSession.isLoggedIn) qqSession.nickname.ifBlank { "QQ Music" } else "",playlists,playLog,tracks,
                  {navController.navigate(SettingsRoute)}, {navController.navigate(AccountRoute)}, {creator=true},
                  {id->navController.navigate(BrowseDetailRoute("playlist",id,cloudLists.any { it.id==id } && localLists.none { it.id==id },allSources=true,ownerTab="me"))},
                  {id,name->viewModel.importOrPlayQqPlaylist(com.aura.music.qq.QqPlaylistSummary(id,name,0,""),false)})
                if(creator) com.aura.music.ui.library.AiPlaylistCreatorSheet(local,activeAiLabel,isGeneratingPlaylist,isDark,
                  {name,ids->viewModel.createPlaylist(name,ids);creator=false},{prompt,count->viewModel.generateAndSaveAiPlaylist(prompt,count){creator=false}},{creator=false})
              }
              composable<SettingsRoute> {
                SettingsScreen(
                  lastLyricDiagnostic=viewModel.lyricRepository.lastParseDiagnostic.collectAsStateWithLifecycle().value,
                  quality=playbackState.audioQuality, onQuality=viewModel::setPlaybackAudioQuality, onTransition=viewModel::setTransitionMode,
                  onTimer={ if(it==0)viewModel.cancelSleepTimer() else viewModel.startSleepTimerMinutes(it) },
                  settings = settings,
                  pluginCount = plugins.size,
                  analyzedCount = audioFeatures.size,
                  totalTracksCount = tracks.size,
                  totalAlbumsCount = albums.size,
                  cachedAnimatedAlbumsCount = albums.count { !it.animatedCoverPath.isNullOrBlank() },
                  animatedCacheSizeMb = viewModel.getAnimatedCacheSizeMb(),
                  isDarkTheme = isDark,
                  listState = rememberLazyListState(),
                  onSetLanguage = viewModel::setAppLanguage,
                  onTranslationTarget = {viewModel.setTranslationPreferences(settings.translationStrategy,it)},
                  onSetAppearance = viewModel::setAppearanceMode,
                  onSetCoverStyle = viewModel::setCoverStyle,
                  onSetAutoAnimatedArtwork = viewModel::setAutoAnimatedArtwork,
                  onSetGlassLevel = viewModel::setGlassLevel,
                  onSetAppFont = viewModel::setAppFont,
                  onResetPanel = viewModel::resetSettingsPanel,
                  onSetReduceTransparency = viewModel::setReduceTransparency,
                  onHaptics=viewModel::setHaptics, onMiniSwipe=viewModel::setMiniSwipe,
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
                  transfer = modelStatuses.firstOrNull { it.descriptor.id==com.aura.automix.ModelDownloadManager.TRANSLATOR }, pauseTransfer=viewModel::pauseAutoMixDownload,
                  isFetchingModels = isFetchingModels,
                  isDarkTheme = isDark,
                  onSelectProfile = viewModel::selectAiProfile,
                  onSaveProfile = viewModel::saveAiProfile,
                  onDeleteCustomProfile = viewModel::deleteCustomAiProfile,
                  onFetchModels = viewModel::fetchModelsForProfile,
                  onSetTranslationPreferences = viewModel::setTranslationPreferences,
                  onRefreshOfflinePacks = viewModel::refreshOfflinePacks,
                  onDownloadOfflinePack = viewModel::downloadOfflinePack,
                  onImportTranslation = viewModel::importTranslationModel,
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
                  nextPlan = playbackState.nextMixPlan,
                  setLimits = viewModel::setMixLimits, clearCache = viewModel::clearMixCache,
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
                    navController.navigate(SettingsRoute) {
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
        }) {
        AnimatedVisibility(showBottomDock,modifier=Modifier.align(Alignment.BottomCenter),
          enter=if(reduceNavigationMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn(),
          exit=if(reduceNavigationMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut()) {
        CoverTransitionSide(if(reduceNavigationMotion || draggingPlayer) null else this) {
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
              onSelectNav = select@{ id ->
                if(id==selectedNavId) return@select
                val route: Any =
                  when (id) {
                    "library" -> LibraryRoute
                    "cloud" -> CloudRoute
                    "search" -> SearchRoute
                    "me" -> MeRoute
                    else -> HomeRoute
                  }
                navController.openTopLevel(route)
              },
              swipeTracks=settings.swipeMiniTracks,onSkipPrevious=viewModel::skipPrevious,
              onExpandDrag={ pixels -> if(!settling){pull.floatValue=(pixels/viewport).coerceIn(0f,1f);if(!reduceNavigationMotion && pixels>0f)draggingPlayer=true} },
              onExpandEnd={ open -> if(!settling){if(open) showNowPlaying=true;if(draggingPlayer){settling=true}} },
              miniPlayer = miniState,
              miniTint = if (settings.dynamicAlbumTheme) com.aura.music.ui.theme.artworkTint(meshPalette.primary, isDark) else null,
              isScrolledDown = isScrolledDown || searchFocused,
              scrollOffsetPx = if(isScrolledDown) threshold else 0f,
              isDarkTheme = isDark,
              onOpenNowPlaying = { showNowPlaying = true },
              onTogglePlayPause = viewModel::togglePlayPause,
              onSkipNext = viewModel::skipNext,
              modifier = Modifier.fillMaxWidth(),
              artworkContent = {
                TrackArtworkBox(coverPath = curTrack?.coverPath, modifier = Modifier.fillMaxSize().transitionCover(curTrack?.id))
              },
            )
        }
        }
        }

        AnimatedVisibility(
          visible = showNowPlaying || draggingPlayer,
          modifier=Modifier.graphicsLayer {
            val progress=if(settling && playerOffset.isRunning) playerOffset.value else pull.floatValue
            translationY=if(draggingPlayer) (1f-progress)*size.height else 0f
          },
          enter = if(draggingPlayer || reduceNavigationMotion) androidx.compose.animation.EnterTransition.None else slideInVertically(spring(dampingRatio = 0.82f, stiffness = 320f)) { it },
          exit = if(draggingPlayer || reduceNavigationMotion) androidx.compose.animation.ExitTransition.None else slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) { it },
        ) {
          CoverTransitionSide(if(reduceNavigationMotion || draggingPlayer) null else this) {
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
            reducedEffects = reduceNavigationMotion,
            artworkChoice = settings.artworkChoices[activeAlbum?.albumKey],
            findArtwork = viewModel::artworkCandidates,
            resolveArtwork = viewModel::resolveArtworkPage,
            chooseArtwork = viewModel::chooseArtwork,
            activeLyrics = activeLyrics,
            lyricsLoading = !sameSong || lyricSession.loading,
            lyricLocked = sameSong && lyricSession.locked,
            preview = lyricPreview.takeIf {sameSong},
            onRestoreLyrics = viewModel::restoreAutomaticLyrics,
            previewDocument=viewModel::previewLyricDocument, saveDocument=viewModel::lockSelectedLyrics,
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
            onTranslateOrToggleLyrics = { viewModel.translateOrToggleActiveLyrics() },
            onRetranslateLyrics = { viewModel.translateOrToggleActiveLyrics(forceRefresh = true) },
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
}
