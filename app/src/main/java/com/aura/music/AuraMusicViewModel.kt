package com.aura.music

import com.aura.lyrics.model.hasTranslationFor
import androidx.room.withTransaction
import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.aura.audio.AudioEngineLocator
import com.aura.audio.AudioEqPreset
import com.aura.audio.AuraStatusBarLyricBroadcaster
import com.aura.audio.FloatingLyricsOverlay
import com.aura.audio.PlayableTrack
import com.aura.audio.PlaybackAudioQuality
import com.aura.audio.PlayerPlaybackState
import com.aura.audio.TransitionMode
import com.aura.automix.AudioFeatureStore
import com.aura.automix.BackgroundAnalysisStrategy
import com.aura.automix.LibraryAnalysisScheduler
import com.aura.automix.ModelDownloadManager
import com.aura.automix.ModelItemStatus
import com.aura.automix.PendingAnalysisTrack
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.liquidglass.AlbumPaletteExtractor
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.resolver.LyricRepository
import com.aura.lyrics.resolver.LyricTrackQuery
import com.aura.music.ai.AuraAiEngine
import com.aura.music.ai.ChatStreamError
import com.aura.music.ai.OfflinePackStatus
import com.aura.music.ai.SongChatContextBuilder
import com.aura.music.ai.StreamChatEvent
import com.aura.music.comments.CommentDebugEntry
import com.aura.music.comments.CommentDebugLog
import com.aura.music.comments.CommentError
import com.aura.music.comments.CommentItem
import com.aura.music.comments.CommentProviderException
import com.aura.music.comments.CommentRepository
import com.aura.music.comments.CommentSort
import com.aura.music.comments.CommentSource
import com.aura.music.comments.EncryptedCookieStore
import com.aura.music.comments.MatchConfidence
import com.aura.music.comments.NeteaseCommentProvider
import com.aura.music.comments.QQCommentProvider
import com.aura.music.comments.SongMatchCandidate
import com.aura.music.data.AiProviderProfile
import com.aura.music.data.AlbumEntity
import com.aura.music.data.ChatMessageEntity
import com.aura.music.data.ChatSessionEntity
import com.aura.music.data.AlbumKeyHelper
import com.aura.music.data.AnimatedArtworkResolver
import com.aura.music.data.AnimationQualityTier
import com.aura.music.data.AppLanguage
import com.aura.music.data.AppearanceMode
import com.aura.music.data.AuraDatabase
import com.aura.music.data.AuraPreferencesRepository
import com.aura.music.data.AuraSettingsState
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.data.LocalLibraryScanner
import com.aura.music.data.LyricoUiStyle
import com.aura.music.data.PlaylistEntity
import com.aura.music.data.PlaylistTrackCrossRef
import com.aura.music.data.PreferredLyricFormat
import com.aura.music.data.TrackEntity
import com.aura.music.data.TranslationStrategy
import com.aura.music.qq.QqAudioQuality
import com.aura.music.qq.QqSearchType
import com.aura.music.qq.QqSearchHit
import com.aura.music.qq.QqMusicManager
import com.aura.music.qq.QqPlaylistSummary
import com.aura.music.qq.QqQrChallenge
import com.aura.music.qq.QqQrPollStatus
import com.aura.music.qq.QqSessionState
import com.aura.music.qq.QqTrackItem
import com.aura.music.ui.i18n.localizedTitle
import com.aura.music.ui.i18n.stringsFor
import com.aura.music.ui.nowplaying.NowPlayingTab
import com.aura.plugin.AutoMetadataEnricher
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.LyricoPluginManager
import com.aura.plugin.LyricoSaveStrategy
import com.aura.plugin.PluginCandidateMatch
import com.aura.plugin.PluginLyricResult
import com.aura.plugin.PluginSongMatch
import com.aura.plugin.QuickJsHostEngine
import com.aura.taglib.SmartArtistSplitter
import com.aura.taglib.TagLibHelper
import com.example.R
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import com.aura.music.data.LyricSession
import com.aura.music.data.LyricLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class AuraMusicApp : Application(), ImageLoaderFactory {
  override fun onCreate() {
    super.onCreate()
    com.aura.music.diagnostics.Diagnostics.install(this)
    runCatching { AudioFeatureStore.init(this) }
  }

  override fun newImageLoader(): ImageLoader =
    ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.20)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(File(cacheDir, "coil_artwork_cache"))
          .maxSizeBytes(128L * 1024L * 1024L)
          .build()
      }
      .respectCacheHeaders(false)
      .allowHardware(false)
      .crossfade(true)
      .build()
}

class AuraMusicViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val db = AuraDatabase.getInstance(appContext)
  private val trackDao = db.trackDao()
  private val albumDao = db.albumDao()
  private val playlistDao = db.playlistDao()
  private val commentDao = db.commentDao()
  private val chatDao = db.chatDao()
  private val prefsRepo = AuraPreferencesRepository(appContext)
  private val scanner = LocalLibraryScanner(appContext, trackDao, albumDao)
  private val animatedResolver = AnimatedArtworkResolver(appContext, albumDao, trackDao)

  val encryptedCookieStore = EncryptedCookieStore(appContext)
  val playerManager = AudioEngineLocator.getOrCreate(appContext)
  val lyricRepository = LyricRepository(appContext)
  val pluginManager = LyricoPluginManager(appContext, QuickJsHostEngine())
  val autoEnricher = AutoMetadataEnricher(appContext, pluginManager, lyricRepository)
  val modelDownloadManager = ModelDownloadManager(appContext)
  val floatingOverlay = FloatingLyricsOverlay(appContext)
  val aiEngine = AuraAiEngine(appContext)
  val qqMusicManager = QqMusicManager(appContext)
  val commentRepository =
    CommentRepository(
      commentDao = commentDao,
      neteaseProvider = NeteaseCommentProvider { encryptedCookieStore.getNeteaseCookie() },
      qqProvider = QQCommentProvider {
        encryptedCookieStore.getQqCommentCookie().ifBlank {
          val st = qqSession.value
          st.cookie.ifBlank {
            if (st.qmKeyst.isNotBlank() && st.uin.isNotBlank()) "uin=${st.uin}; qm_keyst=${st.qmKeyst}" else ""
          }
        }
      },
    )

  private val safeHandler =
    CoroutineExceptionHandler { _, throwable ->
      if(throwable !is CancellationException) com.aura.music.diagnostics.Diagnostics.events.record(com.aura.music.diagnostics.Event.FAILURE)
      _isScanning.value = false
      _scanDetail.value = ""
      _isSearchingManualLyrics.value = false
      _isTranslatingLyrics.value = false
      _isGeneratingPlaylist.value = false
      _isFetchingModels.value = false
      _isLoadingQqPlaylists.value = false
      _isSearchingQq.value = false
      _downloadingPackCode.value = null
      val errMsg = throwable.localizedMessage?.takeIf { it.isNotBlank() } ?: msg("发生未知异常", "Unexpected error", "不明なエラー")
      showMessage(msg("操作提示：$errMsg", "Notice: $errMsg", "お知らせ: $errMsg"))
    }

  val settingsState: StateFlow<AuraSettingsState> =
    prefsRepo.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AuraSettingsState(),
    )

  val qqSession: StateFlow<QqSessionState> =
    qqMusicManager.sessionFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = QqSessionState(),
    )

  private fun <T> Flow<List<T>>.browseState() = catch { e ->
    android.util.Log.e("AuraBrowse", "Library query failed", e)
    emit(emptyList())
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val searchHistory = prefsRepo.searchLog.browseState()
  fun recordSearch(term:String) { viewModelScope.launch(safeHandler) { prefsRepo.recordSearch(term) } }
  val browsePlayLog = prefsRepo.playLog.browseState()
  val localSongs = trackDao.observeTracksBySource(com.aura.music.data.TrackSourceType.LOCAL).browseState()
  val onlineSongs = trackDao.observeTracksBySource(com.aura.music.data.TrackSourceType.ONLINE).browseState()
  val localAlbums = albumDao.observeBySource(com.aura.music.data.TrackSourceType.LOCAL).browseState()
  val onlinePlaylists = playlistDao.observeBySource(com.aura.music.data.TrackSourceType.ONLINE).browseState()
  val localCounts = playlistDao.observeCounts("LOCAL").browseState()
  fun renamePlaylist(id:String,name:String) { if(name.isNotBlank()) viewModelScope.launch(safeHandler) { playlistDao.rename(id,name.trim().take(200)) } }
  val localPlaylists = playlistDao.observeBySource(com.aura.music.data.TrackSourceType.LOCAL).browseState()
  fun allPlaylistMembers(id:String) = playlistDao.observeTracksInPlaylist(id)
  fun browseMembers(id: String, source: String) = playlistDao.observeMembers(id, source).catch { e ->
    android.util.Log.e("AuraBrowse", "Playlist query failed", e); emit(emptyList())
  }

  val tracks: StateFlow<List<TrackEntity>> =
    trackDao.observeAllTracks().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val albums: StateFlow<List<AlbumEntity>> =
    albumDao.observeAllAlbums().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val playlists: StateFlow<List<PlaylistEntity>> =
    playlistDao.observePlaylists().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val playlistTrackCounts: StateFlow<Map<String, Int>> =
    playlistDao.observePlaylistTrackCounts()
      .map { list -> list.associate { it.playlistId to it.count } }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap(),
      )

  private val _activePlaylistTracks = MutableStateFlow<List<TrackEntity>>(emptyList())
  val activePlaylistTracks: StateFlow<List<TrackEntity>> = _activePlaylistTracks.asStateFlow()

  private val _offlinePacks = MutableStateFlow<List<OfflinePackStatus>>(emptyList())
  val offlinePacks: StateFlow<List<OfflinePackStatus>> = _offlinePacks.asStateFlow()

  private val _downloadingPackCode = MutableStateFlow<String?>(null)
  val downloadingPackCode: StateFlow<String?> = _downloadingPackCode.asStateFlow()

  private val _isFetchingModels = MutableStateFlow(false)
  val isFetchingModels: StateFlow<Boolean> = _isFetchingModels.asStateFlow()

  private val _isTranslatingLyrics = MutableStateFlow(false)
  val isTranslatingLyrics: StateFlow<Boolean> = _isTranslatingLyrics.asStateFlow()

  private val _isGeneratingPlaylist = MutableStateFlow(false)
  val isGeneratingPlaylist: StateFlow<Boolean> = _isGeneratingPlaylist.asStateFlow()

  val playbackState: StateFlow<PlayerPlaybackState> = playerManager.state
  val livePositionMs: Long get() = playerManager.liveMediaTimeMs
  val plugins: StateFlow<List<InstalledLyricoPlugin>> = pluginManager.plugins
  val modelStatuses: StateFlow<List<ModelItemStatus>> = modelDownloadManager.statuses
  val audioFeatures: StateFlow<Map<String, TrackAudioFeatures>> = AudioFeatureStore.features
  val isAnalyzingLibrary: StateFlow<Boolean> = LibraryAnalysisScheduler.isAnalyzing
  val analysisProgress: StateFlow<Pair<Int, Int>> = LibraryAnalysisScheduler.progress

  private val lyricSession = LyricSession()
  val lyricState = lyricSession.state
  private val activeLyrics = lyricState.map { it.lyrics }
  private val pluginsReady = CompletableDeferred<Unit>()
  private var lyricLoad: Job? = null
  private var manualSearch: Job? = null
  private var manualPreview: Job? = null
  private var translationJob: Job? = null
  private val _preview = MutableStateFlow<Pair<PluginCandidateMatch, ParsedLyrics>?>(null)
  val lyricPreview = _preview.asStateFlow()

  private val _meshPalette = MutableStateFlow(AlbumMeshPalette())
  val meshPalette: StateFlow<AlbumMeshPalette> = _meshPalette.asStateFlow()

  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  private val _scanDetail = MutableStateFlow("")
  val scanDetail: StateFlow<String> = _scanDetail.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _manualSearchResults = MutableStateFlow<List<PluginCandidateMatch>>(emptyList())
  val manualSearchResults: StateFlow<List<PluginCandidateMatch>> = _manualSearchResults.asStateFlow()

  private val _manualSearchError = MutableStateFlow<String?>(null)
  val manualSearchError: StateFlow<String?> = _manualSearchError.asStateFlow()

  private val _isSearchingManualLyrics = MutableStateFlow(false)
  val isSearchingManualLyrics: StateFlow<Boolean> = _isSearchingManualLyrics.asStateFlow()

  private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
  val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

  private val _sleepAtEndOfTrack = MutableStateFlow(false)
  val sleepAtEndOfTrack: StateFlow<Boolean> = _sleepAtEndOfTrack.asStateFlow()

  private val _qqQrChallenge = MutableStateFlow<QqQrChallenge?>(null)
  val qqQrChallenge: StateFlow<QqQrChallenge?> = _qqQrChallenge.asStateFlow()

  private val _qqQrPollStatus = MutableStateFlow(QqQrPollStatus.IDLE)
  val qqQrPollStatus: StateFlow<QqQrPollStatus> = _qqQrPollStatus.asStateFlow()

  private val _qqPlaylists = MutableStateFlow<List<QqPlaylistSummary>>(emptyList())
  val qqPlaylists: StateFlow<List<QqPlaylistSummary>> = _qqPlaylists.asStateFlow()

  private val _isLoadingQqPlaylists = MutableStateFlow(false)
  val isLoadingQqPlaylists: StateFlow<Boolean> = _isLoadingQqPlaylists.asStateFlow()

  private val _qqSearchResults = MutableStateFlow<List<QqSearchHit>>(emptyList())
  val qqSearchResults: StateFlow<List<QqSearchHit>> = _qqSearchResults.asStateFlow()

  private val _isSearchingQq = MutableStateFlow(false)
  val isSearchingQq: StateFlow<Boolean> = _isSearchingQq.asStateFlow()

  private val _nowPlayingTab = MutableStateFlow(NowPlayingTab.COVER)
  val nowPlayingTab: StateFlow<NowPlayingTab> = _nowPlayingTab.asStateFlow()

  data class SongCommentsUiState(
    val trackId: String = "",
    val source: CommentSource = CommentSource.NETEASE,
    val sort: CommentSort = CommentSort.HOT,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isPaginating: Boolean = false,
    val items: List<CommentItem> = emptyList(),
    val totalCount: Int = 0,
    val hasMore: Boolean = false,
    val page: Int = 1,
    val remoteId: String = "",
    val matchConfidence: MatchConfidence = MatchConfidence.HIGH,
    val matchedTitle: String = "",
    val matchedArtist: String = "",
    val isOfflineStale: Boolean = false,
    val error: CommentError? = null,
    val loadingRepliesForId: String? = null,
    val expandedRepliesIds: Set<String> = emptySet(),
    val isSearchingManualCandidates: Boolean = false,
    val manualCandidates: List<SongMatchCandidate> = emptyList(),
    val manualSearchError: String? = null,
  )

  private val _commentsUiState = MutableStateFlow(SongCommentsUiState())
  val commentsUiState: StateFlow<SongCommentsUiState> = _commentsUiState.asStateFlow()

  val commentDebugLogs: StateFlow<List<CommentDebugEntry>> = CommentDebugLog.entries

  private val _isChatStreaming = MutableStateFlow(false)
  val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

  private val _chatStreamError = MutableStateFlow<ChatStreamError?>(null)
  val chatStreamError: StateFlow<ChatStreamError?> = _chatStreamError.asStateFlow()

  private var commentLoadJob: Job? = null
  private var chatStreamJob: Job? = null
  private var activeStreamingMsgId: Long? = null

  private val _liveAnimatedStreamUrl = MutableStateFlow<Pair<String, String>?>(null)

  /**
   * 实时绑定当前正在播放歌曲对应的专辑动态封面：
   * 返回 AlbumEntity?，让播放页与专辑库自动同步缓存的本地 .mp4 或实时 .m3u8 流
   */
  val activeAlbumEntity: StateFlow<AlbumEntity?> =
    combine(playbackState, albums, _liveAnimatedStreamUrl) { pb, albumList, livePair ->
      val cur = pb.currentTrack ?: return@combine null
      val key =
        cur.albumKey.ifBlank {
          AlbumKeyHelper.compute(cur.album, cur.albumArtist.ifBlank { cur.artist })
        }
      val stored = albumList.firstOrNull { it.albumKey == key }
      if (stored != null) {
        if (stored.animatedCoverUrl.isNullOrBlank() && livePair?.first == key) {
          stored.copy(animatedCoverUrl = livePair.second)
        } else {
          stored
        }
      } else if (livePair?.first == key) {
        AlbumEntity(
          albumKey = key,
          albumName = cur.album,
          albumArtist = cur.albumArtist.ifBlank { cur.artist },
          staticCoverPath = cur.coverPath,
          animatedCoverUrl = livePair.second,
        )
      } else {
        null
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = null,
    )

  private var lastBroadcastLineId: String? = null
  private var lastPaletteKey: String? = null
  private var sleepTimerJob: Job? = null
  private var qqPollJob: Job? = null
  private var sleepEndTrackId: String? = null

  private fun msg(zh: String, en: String, ja: String): String =
    when (settingsState.value.appLanguage) {
      AppLanguage.ZH_CN -> zh
      AppLanguage.EN -> en
      AppLanguage.JA -> ja
    }

  init {
    viewModelScope.launch(safeHandler) {
      var previous: String? = null
      playbackState.map { if(it.isPlaying) it.currentTrack?.id else null }.distinctUntilChanged().collect { id ->
        if(id != null && id != previous) { prefsRepo.recordPlay(id); previous = id }
      }
    }
    viewModelScope.launch(safeHandler) {
      try { runCatching { pluginManager.initialize() } } finally { pluginsReady.complete(Unit) }
      if (AuraDatabase.consumeRecoveryRescanFlag()) {
        val perm =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
          } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
          }
        if (ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED) {
          Log.w("AuraMusicVM", "Triggering automatic rescan after DB schema recovery")
          scanDeviceMediaStore(forceFull = true)
        }
      }
    }

    playerManager.trackUriResolver = { playable ->
      qqMusicManager.resolveStreamUrl(playable.uriString)
    }
    playerManager.trackCookieProvider = { playable ->
      if (playable.uriString.startsWith("qqmusic://")) {
        qqMusicManager.getCookieHeader()
      } else {
        null
      }
    }
    playerManager.onStreamFailure = { playable ->
      qqMusicManager.invalidateStreamCache(playable.uriString)
    }

    // Bind MediaController to MediaSessionService up front so background playback never loses foreground protection
    AudioEngineLocator.ensureSessionConnected(appContext)

    LibraryAnalysisScheduler.pendingTracksProvider = {
      val pb=playbackState.value
      pb.queue.drop(pb.currentIndex.coerceAtLeast(0)).take(3).map { t ->
        PendingAnalysisTrack(
          trackId = t.id,
          uriString = t.uriString,
          embeddedBpm = null,
          embeddedKey = null,
          durationMs = t.durationMs,
        )
      }
    }

    viewModelScope.launch(safeHandler) {
      settingsState.collect { st ->
        playerManager.setTransitionMode(if(st.mixEnabled) st.transitionMode else TransitionMode.GAPLESS_CUT)
        playerManager.setMixLimits(st.mixStretch,st.mixMin,st.mixMax)
        playerManager.setCrossfadeSeconds(st.crossfadeSeconds)
        playerManager.setProtectSameAlbumGapless(st.protectSameAlbumGapless)
        playerManager.setEqPreset(st.audioEqPreset)
        playerManager.setAudioQuality(st.playbackAudioQuality)
      }
    }

    // Automatically refresh QQ user profile & playlists when a local QQ session is present
    viewModelScope.launch(safeHandler) {
      qqSession
        .map { it.isLoggedIn }
        .distinctUntilChanged()
        .collect { loggedIn ->
          if (loggedIn) {
            qqMusicManager.refreshUserProfile()
            if (_qqPlaylists.value.isEmpty()) {
              refreshQqPlaylists()
            }
          }
        }
    }

    // Surface ExoPlayer playback errors cleanly instead of silent failure or crash
    viewModelScope.launch(safeHandler) {
      playbackState
        .map { it.playbackError }
        .distinctUntilChanged()
        .collect { err ->
          if (!err.isNullOrBlank()) {
            showMessage(err)
            playerManager.clearPlaybackError()
          }
        }
    }

    // Keep global color theme synchronized with active track cover OR featured library album cover when idle (strictly keyed & cached)
    viewModelScope.launch(safeHandler) {
      combine(
        playbackState.map { it.currentTrack }.distinctUntilChanged { a, b ->
          a?.id == b?.id && a?.coverPath == b?.coverPath
        },
        albums,
        tracks,
        settingsState.map { (it.appearanceMode != AppearanceMode.FROSTED_LIGHT) to it.dynamicAlbumTheme }.distinctUntilChanged(),
      ) { curTrack, albumList, trackList, (isDark, _) ->
        val fallbackCover =
          albumList.firstOrNull { !it.staticCoverPath.isNullOrBlank() }?.staticCoverPath
            ?: trackList.firstOrNull { !it.coverPath.isNullOrBlank() }?.coverPath
        Triple(curTrack?.id ?: "__idle__", curTrack?.coverPath ?: fallbackCover, isDark)
      }.distinctUntilChanged().collect { (trackKey, coverPath, _) ->
        updateMeshPaletteForTrack(coverPath, trackId = trackKey)
      }
    }

    viewModelScope.launch(safeHandler) {
      combine(playbackState.map { it.currentTrack }.distinctUntilChangedById(),
        prefsRepo.settingsFlow.map { it.lyricConfig.autoSearchAndApply }.distinctUntilChanged()) { track, _ -> track }
        .collect { beginLyrics(it) }
    }
    viewModelScope.launch(safeHandler) {
      combine(playbackState, settingsState.map { it.lyricConfig.autoSearchAndApply }.distinctUntilChanged()) { st, enabled ->
        if (enabled && st.isPlaying && st.durationMs > 0 && st.positionMs >= st.durationMs / 2)
          st.queue.getOrNull(st.currentIndex + 1)?.takeUnless { it.id == st.currentTrack?.id } else null
      }.distinctUntilChangedById().collectLatest { next ->
        if (next != null) isolated { resolveForTrack(next, prefetch = true) }
      }
    }

    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val queueSlice = playbackState.map { st ->
        if (!st.isPlaying || st.isShuffleEnabled || st.currentIndex !in st.queue.indices) emptyList()
        else (0..2).mapNotNull { st.queue.getOrNull(st.currentIndex+it) }
      }.distinctUntilChanged()
      combine(queueSlice,settingsState.map { it.mixEnabled && it.transitionMode == TransitionMode.AUTO_MIX &&
        it.backgroundAnalysisStrategy == BackgroundAnalysisStrategy.QUEUE_PRIORITY }.distinctUntilChanged()) { slice,on ->
        if(on) slice else emptyList()
      }.distinctUntilChanged().collectLatest { slice ->
        if(slice.isNotEmpty()) LibraryAnalysisScheduler.analyzeQueueSlice(appContext,slice.map { p ->
          PendingAnalysisTrack(p.id,p.uriString,durationMs=p.durationMs)
        })
      }
    }
    // Trigger lyrics + animated cover + lazy TagLib + queue-priority analysis when active track changes
    viewModelScope.launch(safeHandler) {
      playbackState
        .map { it.currentTrack }
        .distinctUntilChanged { a, b -> a?.id == b?.id }
        .collect { playable ->
          if (playable != null) {
            // Handle "sleep at end of track" if armed for previous track
            if (_sleepAtEndOfTrack.value && sleepEndTrackId != null && sleepEndTrackId != playable.id) {
              _sleepAtEndOfTrack.value = false
              sleepEndTrackId = null
              playerManager.deferTransitionForSleep(false)
              playerManager.pausePlayback()
              showMessage(
                msg(
                  "睡眠定时：本曲播放结束，已自动暂停播放",
                  "Sleep timer: track ended, playback paused",
                  "スリープタイマー：曲の終了後に一時停止しました",
                )
              )
            }
            onTrackBecameActive(playable)
          }
        }
    }

    // Sync active lyric line to Floating Overlay and Status Bar Broadcasts (throttled to 200ms buckets)
    viewModelScope.launch(safeHandler) {
      combine(
        playbackState.map { Triple(it.currentTrack, it.isPlaying, it.positionMs / 200L) }.distinctUntilChanged(),
        lyricState,
        settingsState.map { it.lyricConfig }.distinctUntilChanged(),
      ) { (track, isPlaying, bucket), lyr, lyricCfg ->
        val posMs = bucket * 200L
        Quad(track, isPlaying, posMs, lyr.lyrics.takeIf { lyr.request.trackId == track?.id } to lyricCfg)
      }.collect { (track, isPlaying, posMs, lyrAndCfg) ->
        if (track == null || !isPlaying) return@collect
        val (lyr, lyricCfg) = lyrAndCfg
        val lines = lyr?.lines.orEmpty()
        if (lines.isEmpty()) return@collect

        val trackEntity = tracks.value.firstOrNull { it.id == track.id }
        val effectivePos = posMs + (trackEntity?.lyricOffsetMs ?: 0L)
        val activeLine = lines.lastOrNull { effectivePos >= it.startMs } ?: lines.first()

        if (activeLine.id != lastBroadcastLineId) {
          lastBroadcastLineId = activeLine.id
          if (lyricCfg.floatingLyricsEnabled && floatingOverlay.canDrawOverlays()) {
            runCatching { floatingOverlay.updateText(activeLine.text, activeLine.translation.orEmpty()) }
          }
          AuraStatusBarLyricBroadcaster.broadcastLyricLine(
            context = appContext,
            enabled = lyricCfg.statusBarLyricsEnabled,
            title = track.title,
            artist = track.artist,
            lyricLine = activeLine.text,
          )
        }
      }
    }
  }

  private fun onTrackBecameActive(playable: PlayableTrack) {
    val albumKey =
      playable.albumKey.ifBlank {
        AlbumKeyHelper.compute(playable.album, playable.albumArtist.ifBlank { playable.artist })
      }
    val cfg = settingsState.value

    // 1. 按需轻量惰性补充音频内嵌标签 (BPM / Key / 内嵌歌词 / 真实采样率) —— 扫描阶段跳过以实现秒级导入
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val existing = trackDao.getById(playable.id)
      var resolvedEmbeddedLyrics = playable.embeddedLyrics ?: existing?.embeddedLyrics

      if (existing != null && existing.bpm == null && existing.embeddedLyrics.isNullOrBlank()) {
        val uri = runCatching { Uri.parse(playable.uriString) }.getOrNull()
        if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
          val deepMeta = TagLibHelper.readMetadata(appContext, uri, readPictures = false)
          if (deepMeta != null) {
            resolvedEmbeddedLyrics = resolvedEmbeddedLyrics ?: deepMeta.embeddedLyrics
            trackDao.updateEnrichedTags(
              trackId = existing.id,
              bpm = deepMeta.bpm,
              initialKey = deepMeta.initialKey,
              replayGainDb = deepMeta.replayGainDb,
              embeddedLyrics = deepMeta.embeddedLyrics,
              sampleRateHz = deepMeta.sampleRateHz,
              bitrateKbps = deepMeta.bitrateKbps,
              bitDepth = deepMeta.bitDepth,
              codecName = deepMeta.codecName,
            )
          }
        }
      }

    }

    // 3. 异步自动探测 & 本地缓存当前专辑动态封面
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val allowNet = cfg.autoAnimatedArtwork
      val result =
        animatedResolver.resolveAndCacheForTrack(
          albumName = playable.album,
          albumArtist = playable.albumArtist.ifBlank { playable.artist },
          trackTitle = playable.title,
          existingStaticCover = playable.coverPath,
          allowNetwork = allowNet,
          forceRefresh = false,
          onStreamUrlReady = { key, url ->
            _liveAnimatedStreamUrl.value = key to url
          },
        )
      if (!result.staticCoverPath.isNullOrBlank()) {
        updateMeshPaletteForTrack(result.staticCoverPath, trackId = playable.id)
      }
      if (!result.animatedCoverPath.isNullOrBlank() && !result.fromLocalCache) {
        showMessage(
          msg(
            "已缓存《${playable.album}》动态专辑封面至本地库包",
            "Cached motion cover for ${playable.album}",
            "「${playable.album}」の動的カバーをキャッシュしました",
          )
        )
      }
    }


  }

  private fun scheduleAnalysisAccordingToStrategy() {
    val cfg = settingsState.value
    if (!cfg.mixEnabled || cfg.transitionMode != TransitionMode.AUTO_MIX) {
      runCatching { LibraryAnalysisScheduler.cancelAll(appContext) }
      return
    }
    when (cfg.backgroundAnalysisStrategy) {
      BackgroundAnalysisStrategy.CHARGING_ONLY -> {
        if (tracks.value.isNotEmpty()) {
          runCatching { LibraryAnalysisScheduler.enqueue(appContext, requiresCharging = true) }
        }
      }
      BackgroundAnalysisStrategy.QUEUE_PRIORITY,
      BackgroundAnalysisStrategy.MANUAL_ONLY, -> {
        runCatching { LibraryAnalysisScheduler.cancelAll(appContext) }
      }
    }
  }

  private fun updateMeshPaletteForTrack(
    coverPath: String?,
    trackId: String? = playbackState.value.currentTrack?.id,
  ) {
    val isDark = settingsState.value.appearanceMode != AppearanceMode.FROSTED_LIGHT
    val cacheKey = "${trackId ?: "__idle__"}|${coverPath ?: "__default__"}"
    val fullKey = "$cacheKey|$isDark"
    if (lastPaletteKey == fullKey) return
    lastPaletteKey = fullKey

    AlbumPaletteExtractor.getCached(cacheKey, isDark)?.let { cached ->
      _meshPalette.value = cached
      return
    }

    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val bmp: Bitmap? =
        runCatching {
          when {
            coverPath != null && (coverPath.startsWith("http://") || coverPath.startsWith("https://")) -> {
              val conn = (URL(coverPath).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
                setRequestProperty("Referer", "https://y.qq.com/")
              }
              val bytes = conn.inputStream.use { it.readBytes() }
              conn.disconnect()
              BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 2 })
            }
            coverPath != null -> {
              val f = File(coverPath)
              if (f.exists() && f.length() > 64L) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 240 || bounds.outHeight / sample > 240) {
                  sample *= 2
                }
                BitmapFactory.decodeFile(
                  f.absolutePath,
                  BitmapFactory.Options().apply { inSampleSize = sample },
                )
              } else null
            }
            else -> null
          } ?: BitmapFactory.decodeResource(
            appContext.resources,
            R.drawable.img_default_album_art_1797180667532,
            BitmapFactory.Options().apply { inSampleSize = 4 },
          )
        }.getOrNull()

      _meshPalette.value = AlbumPaletteExtractor.extractFromBitmap(bmp, isDark, cacheKey = cacheKey)
      if (bmp != null && !bmp.isRecycled) {
        runCatching { bmp.recycle() }
      }
    }
  }

  fun clearMessage() {
    _statusMessage.value = null
  }

  fun showMessage(msg: String) {
    _statusMessage.value = msg
  }

  fun completeOnboarding(
    appearanceMode: AppearanceMode,
    saveStrategy: LyricoSaveStrategy,
    transitionMode: TransitionMode,
    appLanguage: AppLanguage = AppLanguage.ZH_CN,
  ) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.completeOnboarding(appearanceMode, saveStrategy, transitionMode, appLanguage)
      scheduleAnalysisAccordingToStrategy()
    }
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch(safeHandler) { prefsRepo.setAppLanguage(language) }
  }

  fun setPreferredLyricFormat(format: PreferredLyricFormat) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.setPreferredLyricFormat(format)
      val s = stringsFor(settingsState.value.appLanguage)
      showMessage(
        msg(
          "已切换首选歌词格式：${format.localizedTitle(s)}",
          "Preferred lyric format: ${format.localizedTitle(s)}",
          "優先歌詞形式：${format.localizedTitle(s)}",
        )
      )
    }
  }

  fun setAppearanceMode(mode: AppearanceMode) {
    viewModelScope.launch(safeHandler) { prefsRepo.setAppearanceMode(mode) }
  }

  fun setCoverStyle(style: HalcyonCoverStyle) {
    viewModelScope.launch(safeHandler) { prefsRepo.setCoverStyle(style) }
  }

  suspend fun resolveArtworkPage(page:String)=animatedResolver.resolvePublicPage(page)

  suspend fun artworkCandidates(album: AlbumEntity) = animatedResolver.candidates(album)
  fun chooseArtwork(key: String, choice: String?) { viewModelScope.launch(safeHandler) { prefsRepo.chooseArtwork(key, choice) } }

  fun setAutoAnimatedArtwork(enabled: Boolean) {
    viewModelScope.launch(safeHandler) { prefsRepo.setAutoAnimatedArtwork(enabled) }
  }

  fun setAccent(choice: com.aura.music.data.AccentChoice) { viewModelScope.launch(safeHandler) { prefsRepo.setAccent(choice) } }
  fun setCustomRgb(rgb: Int) { viewModelScope.launch(safeHandler) { prefsRepo.setCustomRgb(rgb) } }
  fun resetSettingsPanel(panel:com.aura.music.data.ResettablePanel) { viewModelScope.launch(safeHandler) { prefsRepo.resetPanel(panel) } }
  fun setAppFont(id:String) { viewModelScope.launch(safeHandler) { prefsRepo.setAppFont(id) } }
  fun setGlassLevel(value: Float) { viewModelScope.launch(safeHandler) { prefsRepo.setGlassLevel(value) } }
  fun setHaptics(value:Boolean){viewModelScope.launch(safeHandler){prefsRepo.setHaptics(value)}}
  fun setMiniSwipe(value:Boolean) { viewModelScope.launch(safeHandler) { prefsRepo.setMiniSwipe(value) } }
  fun setReduceMotion(value: Boolean) { viewModelScope.launch(safeHandler) { prefsRepo.setReduceMotion(value) } }
  fun setReduceTransparency(value: Boolean) { viewModelScope.launch(safeHandler) { prefsRepo.setReduceTransparency(value) } }

  fun setDynamicAlbumTheme(enabled: Boolean) {
    viewModelScope.launch(safeHandler) { prefsRepo.setDynamicAlbumTheme(enabled) }
  }

  fun setAnimationQualityTier(tier: AnimationQualityTier) {
    viewModelScope.launch(safeHandler) { prefsRepo.setAnimationQualityTier(tier) }
  }

  fun setAiChatPrivacyConfirmed(confirmed: Boolean) {
    viewModelScope.launch(safeHandler) { prefsRepo.setAiChatPrivacyConfirmed(confirmed) }
  }

  fun setCommentDebugLogging(enabled: Boolean) {
    viewModelScope.launch(safeHandler) { prefsRepo.setCommentDebugLogging(enabled) }
  }

  /**
   * 增量高速扫描设备 MediaStore 本机歌曲文件（列级快扫 + DATE_MODIFIED/GENERATION_MODIFIED 增量跳过 + 清理已删条目）。
   */
  fun scanDeviceMediaStore() = scanDeviceMediaStore(forceFull = false)

  fun scanDeviceMediaStore(forceFull: Boolean) {
    if (_isScanning.value) return
    viewModelScope.launch(safeHandler) {
      try {
        _isScanning.value = true
        _scanDetail.value = msg("正在高速索引本机音频库与专辑封面...", "Indexing local audio & covers...", "ローカル音楽とカバーをスキャン中...")
        val cfg = settingsState.value
        val stats =
          scanner.scanMediaStoreIncremental(
            delimiters = cfg.artistDelimiters,
            whitelist = cfg.artistWhitelist.toSet(), aliases = cfg.artistAliases,
            lastKnownGeneration = cfg.lastMediaStoreGen,
            lastScanTimestampSec = cfg.lastMediaStoreScanSec,
            forceFullScan = forceFull,
          ) { n, name ->
            _scanDetail.value = msg("正在入库 #$n：$name", "Importing #$n: $name", "読込中 #$n: $name")
          }
        prefsRepo.updateMediaStoreWatermark(stats.maxGeneration, stats.maxDateModifiedSec)
        if (stats.totalActive > 0 || stats.removed > 0) {
          showMessage(
            msg(
              "扫描完成 (${stats.durationMs}ms)：更新 ${stats.importedOrUpdated} 首，跳过 ${stats.skippedUnchanged} 首，清理 ${stats.removed} 首",
              "Scan (${stats.durationMs}ms): ${stats.importedOrUpdated} updated, ${stats.skippedUnchanged} skipped, ${stats.removed} removed",
              "完了 (${stats.durationMs}ms)：更新${stats.importedOrUpdated}・スキップ${stats.skippedUnchanged}・削除${stats.removed}",
            )
          )
          scheduleAnalysisAccordingToStrategy()
        } else {
          showMessage(msg("未发现符合条件的本机音频文件，可尝试添加特定文件夹或体验示例曲目", "No local audio files found", "ローカル音楽ファイルが見つかりませんでした"))
        }
      } finally {
        _isScanning.value = false
        _scanDetail.value = ""
      }
    }
  }

  fun addMusicFolder(uri: Uri) {
    viewModelScope.launch(safeHandler) {
      runCatching {
        appContext.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
      }.recoverCatching {
        appContext.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }
      prefsRepo.addFolderUri(uri.toString())
      val count = scanFolderUriInternal(uri)
      showMessage(
        if (count > 0) msg("已从文件夹导入 $count 首曲目", "Imported $count tracks from folder", "フォルダから${count}曲を取り込みました")
        else msg("该文件夹下未检测到支持的音频文件", "No supported audio found in folder", "対応ファイルが見つかりませんでした")
      )
      if (count > 0) {
        scheduleAnalysisAccordingToStrategy()
      }
    }
  }

  fun removeMusicFolder(uriString: String) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.removeFolderUri(uriString)
      trackDao.deleteByFolder(uriString)
    }
  }

  fun rescanAllSources(hasMediaPermission: Boolean) {
    if (_isScanning.value) return
    viewModelScope.launch(safeHandler) {
      var total = 0
      try {
        _isScanning.value = true
        val cfg = settingsState.value
        if (hasMediaPermission) {
          _scanDetail.value = msg("正在高速刷新本机媒体库...", "Refreshing MediaStore...", "メディアを更新中...")
          val stats =
            scanner.scanMediaStoreIncremental(
              delimiters = cfg.artistDelimiters,
              whitelist = cfg.artistWhitelist.toSet(), aliases = cfg.artistAliases,
              lastKnownGeneration = cfg.lastMediaStoreGen,
              lastScanTimestampSec = cfg.lastMediaStoreScanSec,
              forceFullScan = true,
            ) { n, name ->
              _scanDetail.value = "#$n: $name"
            }
          prefsRepo.updateMediaStoreWatermark(stats.maxGeneration, stats.maxDateModifiedSec)
          total += stats.totalActive
        }
        cfg.musicFolderUris.forEach { uriStr ->
          total +=
            scanner.scanFolder(
              treeUri = Uri.parse(uriStr),
              delimiters = cfg.artistDelimiters,
              whitelist = cfg.artistWhitelist.toSet(), aliases = cfg.artistAliases,
            ) { n, name ->
              _scanDetail.value = "#$n: $name"
            }
        }
      } finally {
        _isScanning.value = false
        _scanDetail.value = ""
      }
      showMessage(msg("已完成刷新，共索引 $total 首曲目", "Refresh complete: $total tracks indexed", "${total}曲を再スキャンしました"))
      if (total > 0) {
        scheduleAnalysisAccordingToStrategy()
      }
    }
  }

  private suspend fun scanFolderUriInternal(uri: Uri): Int {
    return try {
      _isScanning.value = true
      val cfg = settingsState.value
      scanner.scanFolder(
        treeUri = uri,
        delimiters = cfg.artistDelimiters,
        whitelist = cfg.artistWhitelist.toSet(), aliases = cfg.artistAliases,
      ) { n, name ->
        _scanDetail.value = "#$n: $name"
      }
    } finally {
      _isScanning.value = false
      _scanDetail.value = ""
    }
  }

  fun seedSampleDemoTracks() {
    if (_isScanning.value) return
    viewModelScope.launch(safeHandler) {
      try {
        _isScanning.value = true
        _scanDetail.value = msg("正在生成无损演示音轨与逐字 TTML 歌词...", "Generating Hi-Res demo tracks...", "デモ曲を生成中...")
        val count = scanner.seedDemoTracks()
        showMessage(msg("已加载 $count 首无损演示曲目", "Loaded $count demo tracks", "${count}曲のデモを読み込みました"))
        scheduleAnalysisAccordingToStrategy()
      } finally {
        _isScanning.value = false
        _scanDetail.value = ""
      }
    }
  }

  fun refreshAnimatedCoverForAlbum(album: AlbumEntity) {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      showMessage(msg("正在联网检索《${album.albumName}》动态专辑封面...", "Searching motion cover for ${album.albumName}...", "「${album.albumName}」の動的カバーを検索中..."))
      val result =
        animatedResolver.resolveAndCacheForTrack(
          albumName = album.albumName,
          albumArtist = album.albumArtist,
          existingStaticCover = album.staticCoverPath,
          allowNetwork = true,
          forceRefresh = true,
          onStreamUrlReady = { key, url -> _liveAnimatedStreamUrl.value = key to url },
        )
      if (!result.animatedCoverPath.isNullOrBlank() || !result.animatedCoverUrl.isNullOrBlank()) {
        showMessage(msg("《${album.albumName}》动态封面检测并缓存成功！", "Motion cover cached for ${album.albumName}!", "「${album.albumName}」の動的カバーを取得しました！"))
      } else {
        showMessage(msg("公开库暂未收录《${album.albumName}》的动态封面", "No motion cover found for ${album.albumName}", "動的カバーが見つかりませんでした"))
      }
    }
  }

  fun batchDetectMissingAnimatedCovers() {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val list = albums.value.filter { it.animatedCoverPath.isNullOrBlank() }.take(12)
      if (list.isEmpty()) {
        showMessage(msg("所有专辑均已检测或完成缓存", "All albums already checked", "すべてチェック済みです"))
        return@launch
      }
      showMessage(msg("正在批量匹配 ${list.size} 张专辑的动态封面...", "Checking ${list.size} albums for motion covers...", "${list.size}枚の動的カバーを検索中..."))
      var found = 0
      list.forEach { album ->
        val res =
          animatedResolver.resolveAndCacheForTrack(
            albumName = album.albumName,
            albumArtist = album.albumArtist,
            existingStaticCover = album.staticCoverPath,
            allowNetwork = true,
            forceRefresh = true,
          )
        if (!res.animatedCoverPath.isNullOrBlank() || !res.animatedCoverUrl.isNullOrBlank()) {
          found++
        }
      }
      showMessage(msg("专辑库包扫描完成：新发现并缓存 $found 张动态封面", "Batch complete: $found motion covers cached", "${found}枚の動的カバーを保存しました"))
    }
  }

  fun importLocalAnimatedCoverForAlbum(albumKey: String, uri: Uri) {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val saved = animatedResolver.importLocalAnimatedMp4(albumKey, uri)
      showMessage(
        if (saved != null) msg("已绑定本地动态封面视频 (.mp4) 到专辑库包", "Bound local .mp4 motion artwork", "ローカル.mp4カバーを適用しました")
        else msg("导入动态封面失败，请选择有效的 MP4 文件", "Failed to import MP4 motion cover", "MP4の読み込みに失敗しました")
      )
    }
  }

  fun clearAnimatedCoverCache() {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val freedMb = animatedResolver.clearAllAnimatedCache() / (1024f * 1024f)
      showMessage(msg("已清理动态封面本地缓存 (${"%.1f".format(freedMb)} MB)", "Cleared ${"%.1f".format(freedMb)} MB cache", "キャッシュを${"%.1f".format(freedMb)} MB削除しました"))
    }
  }

  fun getAnimatedCacheSizeMb(): Float = animatedResolver.getAnimatedCacheSizeBytes() / (1024f * 1024f)

  fun enqueue(track: TrackEntity, next: Boolean) {
    if (playerManager.state.value.currentTrack == null) playTrackList(listOf(track), 0)
    else playerManager.enqueue(track.toPlayable(), next)
  }

  fun playTrackList(list: List<TrackEntity>, startIndex: Int) {
    if (list.isEmpty()) return
    startPlaybackServiceIfNeeded()
    val playable = list.map { it.toPlayable() }
    playerManager.playQueue(playable, startIndex)
  }

  fun togglePlayPause() {
    if (playerManager.state.value.currentTrack == null && tracks.value.isNotEmpty()) {
      playTrackList(tracks.value, 0)
      return
    }
    startPlaybackServiceIfNeeded()
    playerManager.togglePlayPause()
  }

  fun seekTo(ms: Long) = playerManager.seekTo(ms)
  fun skipNext() = playerManager.skipNext(fromAutoEnd = false)
  fun skipPrevious() = playerManager.skipPrevious()
  fun toggleShuffle() = playerManager.toggleShuffle()
  fun cycleRepeatMode() = playerManager.cycleRepeatMode()
  fun setPlaybackSpeed(speed: Float) = playerManager.setPlaybackSpeed(speed)

  fun toggleTrackFavorite(trackId: String) {
    viewModelScope.launch(safeHandler) {
      val cur = tracks.value.firstOrNull { it.id == trackId }?.isFavorite ?: false
      trackDao.updateFavorite(trackId, !cur)
      showMessage(
        if (!cur) msg("已添加到我喜欢的音乐", "Added to Favorites", "お気に入りに追加しました")
        else msg("已取消喜欢", "Removed from Favorites", "お気に入りから削除しました")
      )
    }
  }

  // Sleep Timer Controls
  fun startSleepTimerMinutes(minutes: Int) {
    sleepTimerJob?.cancel()
    _sleepAtEndOfTrack.value = false
    sleepEndTrackId = null
    playerManager.deferTransitionForSleep(false)
    val totalMs = minutes.coerceAtLeast(1) * 60_000L
    _sleepTimerRemainingMs.value = totalMs
    sleepTimerJob =
      viewModelScope.launch(safeHandler) {
        var rem = totalMs
        while (isActive && rem > 0L) {
          delay(1000L)
          rem = (rem - 1000L).coerceAtLeast(0L)
          _sleepTimerRemainingMs.value = rem
        }
        if (isActive) {
          _sleepTimerRemainingMs.value = null
          playerManager.pausePlayback()
          showMessage(msg("睡眠定时已到，已自动停止播放", "Sleep timer finished", "スリープタイマーが終了しました"))
        }
      }
    showMessage(msg("已设置 $minutes 分钟后自动暂停", "Sleep timer set for ${minutes}m", "${minutes}分後に一時停止します"))
  }

  fun setSleepAtEndOfTrack() {
    sleepTimerJob?.cancel()
    _sleepTimerRemainingMs.value = null
    val curId = playbackState.value.currentTrack?.id
    if (curId == null) {
      showMessage(msg("当前没有正在播放的曲目", "No active track", "再生中の曲がありません"))
      return
    }
    sleepEndTrackId = curId
    playerManager.deferTransitionForSleep(true)
    _sleepAtEndOfTrack.value = true
    showMessage(msg("将在本首歌曲播放结束后自动暂停", "Will pause at end of track", "この曲の終了後に一時停止します"))
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    _sleepTimerRemainingMs.value = null
    _sleepAtEndOfTrack.value = false
    sleepEndTrackId = null
    playerManager.deferTransitionForSleep(false)
    showMessage(msg("已取消睡眠定时", "Sleep timer canceled", "タイマーを解除しました"))
  }

  fun setTransitionMode(mode: TransitionMode) {
    viewModelScope.launch(safeHandler) {
      val st = settingsState.value
      prefsRepo.setTransitionSettings(mode, st.crossfadeSeconds, st.protectSameAlbumGapless)
      scheduleAnalysisAccordingToStrategy()
    }
  }

  fun setTransitionSettings(mode: TransitionMode, crossfadeSec: Int, protectSameAlbum: Boolean) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.setTransitionSettings(mode, crossfadeSec, protectSameAlbum)
      scheduleAnalysisAccordingToStrategy()
    }
  }

  fun setMixLimits(enabled:Boolean,stretch:Int,min:Int,max:Int) { viewModelScope.launch(safeHandler) { prefsRepo.setMixLimits(enabled,stretch,min,max) } }
  fun clearMixCache() { viewModelScope.launch(safeHandler) { LibraryAnalysisScheduler.clearCache() } }
  fun setBackgroundAnalysisStrategy(strategy: BackgroundAnalysisStrategy) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.setBackgroundAnalysisStrategy(strategy)
      scheduleAnalysisAccordingToStrategy()
      val s = stringsFor(settingsState.value.appLanguage)
      showMessage(
        msg(
          "后台分析策略已切换为：${strategy.localizedTitle(s)}",
          "Analysis strategy: ${strategy.localizedTitle(s)}",
          "解析戦略：${strategy.localizedTitle(s)}",
        )
      )
    }
  }

  fun setLyricoSaveStrategy(strategy: LyricoSaveStrategy) {
    viewModelScope.launch(safeHandler) { prefsRepo.setLyricoSaveStrategy(strategy) }
  }

  fun setLyricoMatchPreferences(autoFetchCover: Boolean, minMatchScore: Int) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.setLyricoMatchPreferences(autoFetchCover, minMatchScore)
    }
  }

  fun adjustTrackLyricOffset(trackId: String, deltaMs: Long) {
    viewModelScope.launch(safeHandler) {
      val cur = tracks.value.firstOrNull { it.id == trackId }?.lyricOffsetMs ?: 0L
      trackDao.updateLyricOffset(trackId, (cur + deltaMs).coerceIn(-15_000L, 15_000L))
    }
  }

  fun resetTrackLyricOffset(trackId: String) {
    viewModelScope.launch(safeHandler) { trackDao.updateLyricOffset(trackId, 0L) }
  }

  private fun Flow<PlayableTrack?>.distinctUntilChangedById() = distinctUntilChanged { a, b -> a?.id == b?.id }

  private suspend fun <T> isolated(block: suspend () -> T): T? = try { block() }
    catch (cancel: CancellationException) { throw cancel }
    catch (err: Exception) { Log.w("AuraLyrics", "Lyric operation failed", err); null }

  private fun PlayableTrack.query(embedded: String?) = LyricTrackQuery(id, uriString, folderTreeUri, title, artist, album, embedded)

  private suspend fun fetchCandidate(candidate: PluginCandidateMatch, fmt: String): Pair<ParsedLyrics,String>? {
    val plugin = plugins.value.firstOrNull { it.enabled && it.manifest.id == candidate.pluginId && it.manifest.supportsLyricsSearch() } ?: return null
    val m = candidate.match
    val result = pluginManager.fetchLyrics(plugin, m, m.title, m.artist, m.album, fmt) ?: return null
    if (listOf(result.lyric,result.ttml,result.translation,result.romanization).any { (it?.length ?: 0) > 500_000 }) return null
    return withContext(Dispatchers.Default) { autoEnricher.parsePluginLyricResult(result, fmt) }
  }

  private suspend fun resolveForTrack(track: PlayableTrack, prefetch: Boolean = false): Pair<ParsedLyrics,Boolean>? {
    val cfg = prefsRepo.settingsFlow.first()
    // A lock read failure must not accidentally authorize a plugin write.
    db.lyricLocks().read(track.id)?.let { return Json.decodeFromString<ParsedLyrics>(it) to true }
    val query = track.query(track.embeddedLyrics ?: isolated { trackDao.getById(track.id)?.embeddedLyrics })
    lyricRepository.resolveLocalLyrics(query,cfg.lyricConfig)?.let { return it to false }
    if (!cfg.lyricConfig.autoSearchAndApply) return null
    delay(400L)
    pluginsReady.await()
    val fmt = cfg.lyricoPreferredFormat.formatKey
    for (plugin in plugins.value.filter { it.enabled && it.manifest.supportsLyricsSearch() }.sortedBy { it.priority }) {
      currentCoroutineContext().ensureActive()
      val found = isolated { withTimeoutOrNull(8_000L) {
        val first = pluginManager.searchSongs(plugin,query.title,query.artist,query.album,fmt).firstOrNull() ?: return@withTimeoutOrNull null
        fetchCandidate(PluginCandidateMatch(plugin.manifest.id,plugin.manifest.name,first,0),fmt)
      } } ?: continue
      currentCoroutineContext().ensureActive()
      if (prefetch) lyricRepository.saveToCache(track.id,found.second)
      else isolated { autoEnricher.persistMatchedLyrics(query,found.second,null,cfg.lyricoSaveStrategy,cfg.lyricConfig) }
      return found.first to false
    }
    return null
  }

  private fun beginLyrics(track: PlayableTrack?) {
    lyricLoad?.cancel(); manualSearch?.cancel(); manualPreview?.cancel(); translationJob?.cancel()
    _isTranslatingLyrics.value=false; _isSearchingManualLyrics.value=false
    clearManualSearchResults(); lastBroadcastLineId=null
    val request=lyricSession.begin(track?.id)
    if(track==null) return
    lyricLoad=viewModelScope.launch(safeHandler) {
      val result=isolated { withContext(Dispatchers.IO) { resolveForTrack(track) } }
      lyricSession.publish(request, playbackState.value.currentTrack?.id,result?.first,result?.second==true)
    }
  }

  fun forceFetchLyricsWithLyrico() = beginLyrics(playbackState.value.currentTrack)

  fun searchLyricsManually(title:String, artist:String, album:String="", onlyPluginId:String?=null) {
    manualSearch?.cancel(); manualPreview?.cancel(); clearManualSearchResults()
    val req=lyricState.value.request
    manualSearch=viewModelScope.launch(safeHandler) {
      _isSearchingManualLyrics.value=true
      try {
        pluginsReady.await()
        val fmt=settingsState.value.lyricoPreferredFormat.formatKey
        val results=mutableListOf<PluginCandidateMatch>()
        for(plugin in plugins.value.sortedBy {it.priority}.filter {it.enabled && it.manifest.supportsLyricsSearch() && (onlyPluginId==null || onlyPluginId==it.manifest.id)}) {
          val report=isolated { withTimeoutOrNull(8_000L) { autoEnricher.searchManualCandidatesDetailed(title.trim(),artist.trim(),album.trim(),plugin.manifest.id,fmt) } }
          results += report?.candidates.orEmpty().take(100)
        }
        currentCoroutineContext().ensureActive()
        if(req==lyricState.value.request && req.trackId==playbackState.value.currentTrack?.id) _manualSearchResults.value=results
      } finally { if(isActive) _isSearchingManualLyrics.value=false }
    }
  }

  fun clearManualSearchResults() { _manualSearchResults.value=emptyList(); _manualSearchError.value=null; _preview.value=null }

  fun applyManualLyricCandidate(candidate:PluginCandidateMatch, persistToLibrary:Boolean) {
    val req=lyricState.value.request
    val track=playbackState.value.currentTrack ?: return
    if(req.trackId!=track.id || candidate !in _manualSearchResults.value) return
    manualPreview?.cancel()
    if(!persistToLibrary) {
      _preview.value=null; _manualSearchError.value=null
      manualPreview=viewModelScope.launch(safeHandler) {
        val parsed=isolated { withTimeoutOrNull(8_000L) { fetchCandidate(candidate,settingsState.value.lyricoPreferredFormat.formatKey)?.first } }
        currentCoroutineContext().ensureActive()
        if(req==lyricState.value.request && req.trackId==playbackState.value.currentTrack?.id) {
          if(parsed!=null) _preview.value=candidate to parsed else _manualSearchError.value=stringsFor(settingsState.value.appLanguage).noLyricsTitle
        }
      }; return
    }
    val parsed=_preview.value?.takeIf {it.first==candidate}?.second ?: return
    lockSelectedLyrics(track.id,parsed)
  }

  suspend fun previewLyricDocument(uri:Uri) = isolated { lyricRepository.previewDocument(uri,settingsState.value.lyricConfig.charsetMode) }

  fun lockSelectedLyrics(trackId:String,parsed:ParsedLyrics) {
    val track=playbackState.value.currentTrack ?: return
    if(track.id!=trackId || lyricState.value.request.trackId!=trackId || parsed.lines.isEmpty()) return
    lyricLoad?.cancel(); translationJob?.cancel(); _isTranslatingLyrics.value=false
    val lockedRequest=lyricSession.begin(track.id)
    lyricLoad=viewModelScope.launch(safeHandler) {
      val saved=isolated { withContext(Dispatchers.IO) {
        val payload=Json.encodeToString(parsed); require(payload.toByteArray().size <= 1_000_000)
        db.lyricLocks().put(LyricLock(track.id,payload)); true
      } } == true
      if(saved) lyricSession.publish(lockedRequest,playbackState.value.currentTrack?.id,parsed,true)
      else if(lockedRequest==lyricState.value.request) { showMessage(stringsFor(settingsState.value.appLanguage).lyricSaveError); beginLyrics(playbackState.value.currentTrack) }
    }
  }

  fun restoreAutomaticLyrics() {
    val req=lyricState.value.request; val track=playbackState.value.currentTrack ?: return
    if(req.trackId!=track.id) return
    viewModelScope.launch(safeHandler) {
      db.lyricLocks().remove(track.id)
      if(req==lyricState.value.request && playbackState.value.currentTrack?.id==track.id) beginLyrics(track)
    }
  }

  fun updateLyricConfig(config: LyricCustomizationConfig) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.updateLyricConfig(config)
      val isDark = settingsState.value.appearanceMode != AppearanceMode.FROSTED_LIGHT
      runCatching {
        if (config.floatingLyricsEnabled && floatingOverlay.canDrawOverlays()) {
          floatingOverlay.show(isDarkTheme = isDark, locked = config.floatingLyricsLocked)
        } else {
          floatingOverlay.dismiss()
        }
      }
    }
  }

  fun importCustomLyricFont(uri: Uri) {
    viewModelScope.launch(safeHandler) {
      val path =
        withContext(Dispatchers.IO) {
          runCatching {
            val fontDir = File(appContext.filesDir, "custom_fonts").apply { if (!exists()) mkdirs() }
            val dest = File(fontDir, "user_lyric_font_${System.currentTimeMillis()}.ttf")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
              FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
            dest.absolutePath
          }.getOrNull()
        }
      if (path != null) {
        updateLyricConfig(settingsState.value.lyricConfig.copy(customFontPath = path))
        showMessage("自定义歌词字体已安装")
      } else {
        showMessage("字体文件导入失败")
      }
    }
  }

  fun importLyricoPlugin(uri: Uri) {
    viewModelScope.launch(safeHandler) {
      pluginManager.importFromUri(uri).onSuccess { plugin ->
        showMessage(msg("已导入插件：${plugin.manifest.name}", "Imported plugin: ${plugin.manifest.name}", "プラグインを追加: ${plugin.manifest.name}"))
      }.onFailure { err ->
        showMessage(msg("插件导入失败：${err.message}", "Import failed: ${err.message}", "取込失敗: ${err.message}"))
      }
    }
  }

  fun importLyricoPluginFromUrl(url: String) {
    val clean = url.trim()
    if (clean.isBlank()) return
    viewModelScope.launch(safeHandler) {
      pluginManager.importFromUrl(clean).onSuccess { plugin ->
        showMessage(msg("已从 URL 导入插件：${plugin.manifest.name}", "Imported from URL: ${plugin.manifest.name}", "URLから取込: ${plugin.manifest.name}"))
      }.onFailure { err ->
        showMessage(msg("URL 插件导入失败：${err.message}", "URL import failed: ${err.message}", "URL取込失敗: ${err.message}"))
      }
    }
  }

  fun setLyricoUiStyle(style: LyricoUiStyle) {
    viewModelScope.launch(safeHandler) { prefsRepo.setLyricoUiStyle(style) }
  }

  fun setAudioEqPreset(preset: AudioEqPreset) {
    playerManager.setEqPreset(preset)
    viewModelScope.launch(safeHandler) { prefsRepo.setAudioEqPreset(preset) }
  }

  fun setPlaybackAudioQuality(quality: PlaybackAudioQuality) {
    playerManager.setAudioQuality(quality)
    viewModelScope.launch(safeHandler) { prefsRepo.setPlaybackAudioQuality(quality) }
  }

  fun toggleShowTranslation() {
    val cur = settingsState.value.lyricConfig
    updateLyricConfig(cur.copy(showTranslation = !cur.showTranslation))
  }

  fun toggleShowTransliteration() {
    val cur = settingsState.value.lyricConfig
    updateLyricConfig(cur.copy(showTransliteration = !cur.showTransliteration))
  }

  fun togglePluginEnabled(id: String, enabled: Boolean) {
    viewModelScope.launch(safeHandler) { pluginManager.setPluginEnabled(id, enabled) }
  }

  fun movePluginPriority(fromIndex: Int, toIndex: Int) {
    viewModelScope.launch(safeHandler) { pluginManager.movePlugin(fromIndex, toIndex) }
  }

  fun updatePluginConfig(id: String, key: String, value: String) {
    viewModelScope.launch(safeHandler) { pluginManager.updateConfigValue(id, key, value) }
  }

  fun removePlugin(id: String) {
    viewModelScope.launch(safeHandler) { pluginManager.removePlugin(id) }
  }

  fun resetBuiltinPlugins() {
    viewModelScope.launch(safeHandler) {
      pluginManager.resetBuiltinPlugins()
      showMessage("已恢复内置 LRCLIB 与网易云 YRC 插件默认配置")
    }
  }

  suspend fun testPluginSearch(
    pluginId: String,
    title: String,
    artist: String,
  ): Result<Pair<List<PluginSongMatch>, PluginLyricResult?>> =
    pluginManager.testPluginSearch(
      pluginId = pluginId,
      title = title,
      artist = artist,
      preferredFormat = settingsState.value.lyricoPreferredFormat.formatKey,
    )

  fun selectAiProfile(profileId: String) {
    viewModelScope.launch(safeHandler) { prefsRepo.setActiveAiProfile(profileId) }
  }

  fun saveAiProfile(profile: AiProviderProfile) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.upsertAiProfile(profile, setActive = true)
      showMessage("已保存并启用 AI 模型：${profile.name} (${profile.selectedModel.ifBlank { "默认" }})")
    }
  }

  fun deleteCustomAiProfile(profileId: String) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.deleteCustomAiProfile(profileId)
      showMessage("已删除自定义 AI 提供商")
    }
  }

  fun fetchModelsForProfile(profile: AiProviderProfile) {
    if (_isFetchingModels.value) return
    viewModelScope.launch(safeHandler) {
      _isFetchingModels.value = true
      try {
        val result = aiEngine.fetchModels(profile)
        result.onSuccess { models ->
          val nextSelected =
            if (profile.selectedModel.isNotBlank() && profile.selectedModel in models) {
              profile.selectedModel
            } else {
              models.firstOrNull() ?: profile.selectedModel
            }
          prefsRepo.upsertAiProfile(
            profile.copy(fetchedModels = models, selectedModel = nextSelected),
            setActive = true,
          )
          showMessage("成功获取 ${models.size} 个可用模型")
        }.onFailure { err ->
          showMessage("获取模型失败：${err.localizedMessage ?: "请检查 API Key 或 Base URL"}")
        }
      } finally {
        _isFetchingModels.value = false
      }
    }
  }

  fun setTranslationPreferences(strategy: TranslationStrategy, targetLang: AppLanguage) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.setTranslationPreferences(strategy, targetLang)
    }
  }

  fun refreshOfflinePacks() {
    viewModelScope.launch(safeHandler) {
      _offlinePacks.value = aiEngine.listOfflinePackStatuses()
    }
  }

  fun downloadOfflinePack(mlkitLangCode: String) {
    if (_downloadingPackCode.value != null) return
    viewModelScope.launch(safeHandler) {
      _downloadingPackCode.value = mlkitLangCode
      try {
        aiEngine.downloadOfflinePack(mlkitLangCode).onSuccess {
          showMessage("离线翻译语言包下载完成")
          _offlinePacks.value = aiEngine.listOfflinePackStatuses()
        }.onFailure { err ->
          showMessage("离线包下载失败：${err.localizedMessage ?: "网络不可用"}")
        }
      } finally {
        _downloadingPackCode.value = null
      }
    }
  }

  fun importTranslationModel(uri:Uri) {
    viewModelScope.launch(safeHandler) {
      val ok=aiEngine.importTranslation(uri)
      _offlinePacks.value=aiEngine.listOfflinePackStatuses()
      showMessage(if(ok) msg("模型导入完成","Model imported","インポートしました") else msg("模型不匹配或无法读取","Model mismatch or read error","モデル不一致または読み込みエラー"))
    }
  }

  fun deleteOfflinePack(mlkitLangCode: String) {
    viewModelScope.launch(safeHandler) {
      aiEngine.deleteOfflinePack(mlkitLangCode).onSuccess {
        _offlinePacks.value = aiEngine.listOfflinePackStatuses()
        showMessage("已移除离线翻译语言包")
      }
    }
  }

  /**
   * iOS 27 Apple Music 播放页翻译按钮逻辑：
   * 1. 如果当前歌词已自带翻译（例如双语 TTML/LRC），则一键切换显示/隐藏翻译。
   * 2. 如果没有翻译，则按「AI 优先 · 本地离线机翻(ML Kit)兜底」即时翻译并刷新歌词显示。
   */
  fun translateOrToggleActiveLyrics(forceRefresh: Boolean = false) {
    val session = lyricState.value
    val curLyrics = session.lyrics.takeIf { session.request.trackId == playbackState.value.currentTrack?.id }
    val curTrack = playbackState.value.currentTrack
    if (curLyrics == null || curLyrics.lines.isEmpty() || curTrack == null) {
      showMessage("当前暂无可翻译的歌词")
      return
    }
    val cfg = settingsState.value
    if (!forceRefresh && curLyrics.lines.filter { it.text.isNotBlank() }.let { rows -> rows.isNotEmpty() && rows.all { it.hasTranslationFor(cfg.translationTargetLanguage.code) } }) {
      val nextShow = !cfg.lyricConfig.showTranslation
      updateLyricConfig(cfg.lyricConfig.copy(showTranslation = nextShow))
      showMessage(if (nextShow) "已显示歌词翻译" else "已隐藏歌词翻译")
      return
    }
    if (_isTranslatingLyrics.value) return
    translationJob = viewModelScope.launch(safeHandler) {
      _isTranslatingLyrics.value = true
      try {
        val result =
          aiEngine.translateLyrics(
            trackId = curTrack.id,
            parsed = curLyrics,
            forceRefresh = forceRefresh,
            targetLanguage = cfg.translationTargetLanguage,
            strategy = cfg.translationStrategy,
            activeProfile = cfg.activeAiProfile,
          )
        result.onSuccess { outcome ->
          if (!lyricSession.publish(session.request, playbackState.value.currentTrack?.id, outcome.parsedLyrics,session.locked)) return@onSuccess
          if (!cfg.lyricConfig.showTranslation) {
            updateLyricConfig(cfg.lyricConfig.copy(showTranslation = true))
          }
          showMessage("歌词翻译完成（引擎：${outcome.usedEngineLabel}）")
        }.onFailure { err ->
          showMessage("歌词翻译失败：${err.localizedMessage ?: "请检查网络或在 AI 设置中下载离线翻译包"}")
        }
      } finally {
        _isTranslatingLyrics.value = false
      }
    }
  }

  fun downloadAutoMixModel(id: String) {
    viewModelScope.launch(safeHandler) {
      val ok = modelDownloadManager.downloadModel(id)
      showMessage(
        if (ok) msg("ONNX 模型校验完成，已就绪", "ONNX model verified & ready", "ONNXモデル準備完了")
        else msg("模型下载中断", "Model download interrupted", "ダウンロードが中断されました")
      )
    }
  }

  fun pauseAutoMixDownload() = modelDownloadManager.pauseDownload()

  fun importLocalOnnxModel(id: String, uri: Uri) {
    viewModelScope.launch(safeHandler) {
      val ok = modelDownloadManager.importLocalOnnxModel(id, uri)
      showMessage(
        if (ok) msg("ONNX 模型已导入", "ONNX model imported", "ONNXモデルを取り込みました")
        else msg("ONNX 模型导入失败", "ONNX model import failed", "取込に失敗しました")
      )
    }
  }

  fun deleteAutoMixModel(id: String) {
    viewModelScope.launch(safeHandler) { modelDownloadManager.deleteModel(id) }
  }

  fun runLibraryAnalysisNow() {
    if (playbackState.value.queue.isEmpty()) {
      showMessage(msg("请先将歌曲加入播放队列", "Add tracks to the queue first", "先に再生キューに曲を追加してください"))
      return
    }
    runCatching { LibraryAnalysisScheduler.enqueue(appContext, requiresCharging = false) }
    showMessage(msg("已启动当前队列的节拍与和声分析", "Started background BPM & Camelot analysis", "バックグラウンド解析を開始しました"))
  }

  fun updateArtistRules(delimiters: List<String>, whitelist: List<String>, aliases: Map<String,String>) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.updateArtistRules(delimiters, whitelist, aliases)
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val protectedNames=whitelist.toSet()
        db.withTransaction {
          var offset=0
          while(true) {
            val page=trackDao.artistIndexPage(offset); if(page.isEmpty()) break
            offset+=page.size
            page.forEach { t ->
            val names=SmartArtistSplitter.split(t.artist,delimiters,protectedNames,aliases).joinToString("|","|","|")
            if(names!=t.splitArtistsPipe) trackDao.updateArtistIndex(t.id,t.artist,names)
            }
          }
        }
      }
      showMessage(msg("已更新智能艺人分割规则", "Updated artist splitting rules", "アーティスト分割ルールを更新しました"))
    }
  }

  fun createPlaylist(name: String, trackIds: List<String>) {
    if (name.isBlank()) return
    viewModelScope.launch(safeHandler) {
      val pid = "pl_${System.currentTimeMillis()}"
      playlistDao.upsertPlaylist(PlaylistEntity(id = pid, name = name.trim()))
      trackIds.forEachIndexed { idx, tid ->
        playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(pid, tid, idx))
      }
      showMessage(msg("已创建播放列表「$name」", "Created playlist \"$name\"", "プレイリスト「$name」を作成しました"))
    }
  }

  fun addTrackToPlaylist(playlistId: String, trackId: String) {
    viewModelScope.launch(safeHandler) {
      val count = withContext(Dispatchers.IO) { playlistDao.getTracksInPlaylist(playlistId).size }
      withContext(Dispatchers.IO) {
        playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId, trackId, count))
      }
      val plName = playlists.value.firstOrNull { it.id == playlistId }?.name.orEmpty()
      showMessage(
        msg(
          "已添加到歌单「$plName」",
          "Added to \"$plName\"",
          "「$plName」に追加しました",
        )
      )
    }
  }

  fun generateAndSaveAiPlaylist(prompt: String, desiredCount: Int, onSuccess: () -> Unit) {
    if (_isGeneratingPlaylist.value) return
    val lib = localSongs.value
    if (lib.isEmpty()) {
      showMessage(msg("曲库暂无歌曲，请先导入音乐后再使用 AI 生成歌单", "Library is empty", "先に楽曲を追加してください"))
      return
    }
    viewModelScope.launch(safeHandler) {
      _isGeneratingPlaylist.value = true
      try {
        val cfg = settingsState.value
        val result =
          aiEngine.generatePlaylist(
            prompt = prompt.ifBlank { "Mood mix" },
            desiredCount = desiredCount,
            tracks = lib,
            activeProfile = cfg.activeAiProfile,
          )
        result.onSuccess { draft ->
          val pid = "pl_ai_${System.currentTimeMillis()}"
          playlistDao.upsertPlaylist(
            PlaylistEntity(
              id = pid,
              name = draft.name,
              description = draft.description,
              isAiGenerated = draft.generatedByAi,
            )
          )
          draft.trackIds.forEachIndexed { idx, tid ->
            playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(pid, tid, idx))
          }
          val badge =
            if (draft.generatedByAi) msg("AI 大模型", "AI", "AI生成")
            else msg("本地智能精选", "Local Smart Mix", "ローカル選曲")
          showMessage(
            msg(
              "已生成歌单「${draft.name}」（$badge · ${draft.trackIds.size} 首）",
              "Created \"${draft.name}\" ($badge · ${draft.trackIds.size} tracks)",
              "「${draft.name}」を作成（$badge · ${draft.trackIds.size}曲）",
            )
          )
          onSuccess()
        }.onFailure { err ->
          showMessage(msg("歌单生成失败：${err.localizedMessage ?: "请稍后重试"}", "Generation failed: ${err.localizedMessage ?: "Retry"}", "生成に失敗しました"))
        }
      } finally {
        _isGeneratingPlaylist.value = false
      }
    }
  }

  fun loadPlaylistTracks(playlistId: String?) {
    if (playlistId.isNullOrBlank()) {
      _activePlaylistTracks.value = emptyList()
      return
    }
    viewModelScope.launch(safeHandler) {
      _activePlaylistTracks.value = playlistDao.getTracksInPlaylist(playlistId)
    }
  }

  fun deletePlaylist(playlistId: String) {
    viewModelScope.launch(safeHandler) {
      playlistDao.clearPlaylistTracks(playlistId)
      playlistDao.deletePlaylist(playlistId)
      _activePlaylistTracks.value = emptyList()
      showMessage(msg("已删除歌单", "Playlist deleted", "プレイリストを削除しました"))
    }
  }

  // --- Halcyon-style QQ Music Source Integration ---

  fun startQqQrLogin() {
    qqPollJob?.cancel()
    _qqQrPollStatus.value = QqQrPollStatus.IDLE
    qqPollJob =
      viewModelScope.launch(safeHandler) {
        val chRes = qqMusicManager.fetchQrChallenge()
        val challenge =
          chRes.getOrElse { err ->
            _qqQrPollStatus.value = QqQrPollStatus.ERROR
            showMessage(
              msg(
                "获取 QQ 二维码失败：${err.localizedMessage ?: "网络不可用"}",
                "Failed to fetch QQ QR code: ${err.localizedMessage ?: "Network error"}",
                "QQ QR取得失敗：${err.localizedMessage ?: "通信エラー"}",
              )
            )
            return@launch
          }
        _qqQrChallenge.value = challenge
        _qqQrPollStatus.value = QqQrPollStatus.WAITING_SCAN

        repeat(90) {
          delay(2_000L)
          if (!isActive) return@launch
          val (status, savedSession) = qqMusicManager.pollQrStatus(challenge)
          _qqQrPollStatus.value = status
          when (status) {
            QqQrPollStatus.SUCCESS -> {
              _qqQrChallenge.value = null
              val nick = savedSession?.nickname?.takeIf { it.isNotBlank() } ?: "QQ"
              showMessage(msg("QQ 音乐登录成功：$nick", "QQ Music connected: $nick", "QQ音楽接続完了：$nick"))
              refreshQqPlaylists()
              return@launch
            }
            QqQrPollStatus.EXPIRED, QqQrPollStatus.ERROR -> return@launch
            else -> Unit
          }
        }
      }
  }

  fun stopQqQrPolling() {
    qqPollJob?.cancel()
    qqPollJob = null
  }

  fun setQqAudioQuality(quality: QqAudioQuality) {
    viewModelScope.launch(safeHandler) {
      qqMusicManager.updatePreferredQuality(quality)
      val s = stringsFor(settingsState.value.appLanguage)
      showMessage(
        msg(
          "QQ 音乐音质偏好：${quality.localizedLabel(s)}",
          "QQ Music quality: ${quality.localizedLabel(s)}",
          "QQ音楽音質：${quality.localizedLabel(s)}",
        )
      )
    }
  }

  fun importQqManualCookie(cookie: String) {
    viewModelScope.launch(safeHandler) {
      qqMusicManager.importManualCookie(cookie).onSuccess { saved ->
        val nick = saved.nickname.ifBlank { "QQ ${saved.uin}" }
        showMessage(msg("QQ 音乐登录已保存：$nick", "QQ Music saved: $nick", "QQ音楽保存完了：$nick"))
        refreshQqPlaylists()
      }.onFailure { err ->
        showMessage(
          msg(
            "Cookie 无效：${err.localizedMessage ?: "需包含 uin 与 qm_keyst"}",
            "Invalid cookie: ${err.localizedMessage ?: "Missing uin/qm_keyst"}",
            "無効なCookie：${err.localizedMessage ?: "uin/qm_keyst が必要です"}",
          )
        )
      }
    }
  }

  fun refreshQqPlaylists() {
    if (_isLoadingQqPlaylists.value) return
    viewModelScope.launch(safeHandler) {
      _isLoadingQqPlaylists.value = true
      try {
        qqMusicManager.fetchUserPlaylists().onSuccess { list ->
          _qqPlaylists.value = list
        }.onFailure { err ->
          showMessage(
            msg(
              "同步 QQ 歌单失败：${err.localizedMessage ?: "请重新登录"}",
              "Failed to sync QQ playlists: ${err.localizedMessage ?: "Check session"}",
              "QQプレイリスト同期失敗：${err.localizedMessage ?: "再ログインしてください"}",
            )
          )
        }
      } finally {
        _isLoadingQqPlaylists.value = false
      }
    }
  }

  fun importQqShare(text:String) { viewModelScope.launch(safeHandler) {
    runCatching { qqMusicManager.playlistFromShare(text) }.onSuccess { id -> importOrPlayQqPlaylist(_qqPlaylists.value.find { it.disstid==id } ?: QqPlaylistSummary(id,"QQ · $id",0,""),false) }.onFailure {showMessage(it.localizedMessage ?: "无法导入歌单")}
  } }

  fun importOrPlayQqPlaylist(pl: QqPlaylistSummary, playNow: Boolean) {
    viewModelScope.launch(safeHandler) {
      val q = qqSession.value.preferredQuality
      qqMusicManager.fetchPlaylistTracks(pl.disstid).onSuccess { items ->
        if (items.isEmpty()) {
          showMessage(msg("该 QQ 歌单暂无曲目或暂不可访问", "Playlist is empty or inaccessible", "曲が見つかりませんでした"))
          return@onSuccess
        }
        val entities = items.map { it.toTrackEntity(q) }
        withContext(Dispatchers.IO) {
          trackDao.upsertAll(entities)
          entities.groupBy { it.albumKey }.forEach { (albKey, albTracks) ->
            val first = albTracks.first()
            if (albumDao.getByKey(albKey) == null) {
              albumDao.upsert(
                AlbumEntity(
                  albumKey = albKey,
                  albumName = first.album,
                  albumArtist = first.albumArtist,
                  staticCoverPath = first.coverPath,
                  trackCount = albTracks.size,
                )
              )
            }
          }
          val pid = "qq_pl_${pl.disstid}"
          playlistDao.upsertPlaylist(
            PlaylistEntity(
              id = pid,
              name = pl.title,
              description = "QQ Music · ${entities.size}",
              isAiGenerated = false,
            )
          )
          playlistDao.clearPlaylistTracks(pid)
          entities.forEachIndexed { idx, t ->
            playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(pid, t.id, idx))
          }
        }
        showMessage(
          msg(
            "已同步歌单「${pl.title}」(${entities.size} 首)",
            "Synced \"${pl.title}\" (${entities.size} tracks)",
            "「${pl.title}」を取り込みました (${entities.size}曲)",
          )
        )
        if (playNow) {
          playTrackList(entities, 0)
        }
      }.onFailure { err ->
        showMessage(
          msg(
            "拉取歌单曲目失败：${err.localizedMessage ?: "网络异常"}",
            "Failed to load playlist tracks",
            "プレイリスト取得に失敗しました",
          )
        )
      }
    }
  }

  private var searchSerial=0L
  fun searchQqOnline(query: String, type:QqSearchType) {
    val serial=++searchSerial
    _qqSearchResults.value=emptyList()
    val clean = query.trim()
    if (clean.isEmpty()) {
      _isSearchingQq.value=false
      return
    }
    viewModelScope.launch(safeHandler) {
      _isSearchingQq.value = true
      try {
        qqMusicManager.searchCatalog(clean,type).onSuccess { list ->
          if(serial==searchSerial) _qqSearchResults.value = list
        }.onFailure { err ->
          if(serial!=searchSerial)return@onFailure
          showMessage(
            msg(
              "QQ 音乐搜索失败：${err.localizedMessage ?: "网络不可用"}",
              "QQ search failed: ${err.localizedMessage ?: "Network error"}",
              "QQ検索失敗：${err.localizedMessage ?: "通信エラー"}",
            )
          )
        }
      } finally {
        if(serial==searchSerial) _isSearchingQq.value = false
      }
    }
  }

  fun playQqTrackItems(items: List<QqTrackItem>, startIndex: Int) {
    if (items.isEmpty()) return
    val quality = qqSession.value.preferredQuality
    val entities = items.map { it.toTrackEntity(quality) }
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      trackDao.upsertAll(entities)
      entities.groupBy { it.albumKey }.forEach { (albKey, albTracks) ->
        val first = albTracks.first()
        if (albumDao.getByKey(albKey) == null) {
          albumDao.upsert(
            AlbumEntity(
              albumKey = albKey,
              albumName = first.album,
              albumArtist = first.albumArtist,
              staticCoverPath = first.coverPath,
              trackCount = albTracks.size,
            )
          )
        }
      }
    }
    playTrackList(entities, startIndex)
  }

  fun logoutQq() {
    qqPollJob?.cancel()
    viewModelScope.launch(safeHandler) {
      qqMusicManager.logout()
      _qqPlaylists.value = emptyList()
      _qqQrChallenge.value = null
      _qqQrPollStatus.value = QqQrPollStatus.IDLE
      showMessage(msg("已退出 QQ 音乐登录", "Signed out of QQ Music", "QQ音楽からログアウトしました"))
    }
  }

  // --- Task 3: Song Comments & Per-Song Streaming AI Chat ---

  fun observeChatMessages(trackId: String): Flow<List<ChatMessageEntity>> =
    chatDao.observeMessages(chatSessionId(trackId))

  fun isAiProfileConfiguredForChat(): Boolean =
    aiEngine.isProfileConfigured(settingsState.value.activeAiProfile)

  fun openSongComments(track: TrackEntity) {
    val cur = _commentsUiState.value
    val isSameTrack = cur.trackId == track.id
    val preferredSource =
      if (isSameTrack) cur.source
      else if (track.sourcePluginId == "qq_music" || track.uriString.startsWith("qqmusic://")) CommentSource.QQ
      else CommentSource.NETEASE

    if (isSameTrack && (cur.items.isNotEmpty() || cur.isLoading)) {
      return
    }
    _commentsUiState.value =
      SongCommentsUiState(
        trackId = track.id,
        source = preferredSource,
        sort = cur.sort,
      )
    loadCommentsPage(track = track, page = 1, forceRefresh = false)
  }

  fun selectCommentSource(source: CommentSource, track: TrackEntity?) {
    val targetTrack = track ?: tracks.value.firstOrNull { it.id == _commentsUiState.value.trackId } ?: return
    if (_commentsUiState.value.source == source && _commentsUiState.value.trackId == targetTrack.id) return
    _commentsUiState.value =
      SongCommentsUiState(
        trackId = targetTrack.id,
        source = source,
        sort = _commentsUiState.value.sort,
      )
    loadCommentsPage(track = targetTrack, page = 1, forceRefresh = false)
  }

  fun selectCommentSort(sort: CommentSort, track: TrackEntity?) {
    val targetTrack = track ?: tracks.value.firstOrNull { it.id == _commentsUiState.value.trackId } ?: return
    if (_commentsUiState.value.sort == sort && _commentsUiState.value.trackId == targetTrack.id) return
    _commentsUiState.value =
      _commentsUiState.value.copy(
        sort = sort,
        page = 1,
        items = emptyList(),
        error = null,
        expandedRepliesIds = emptySet(),
      )
    loadCommentsPage(track = targetTrack, page = 1, forceRefresh = false)
  }

  fun refreshSongComments(track: TrackEntity?) {
    val targetTrack = track ?: tracks.value.firstOrNull { it.id == _commentsUiState.value.trackId } ?: return
    loadCommentsPage(track = targetTrack, page = 1, forceRefresh = true)
  }

  fun loadMoreSongComments(track: TrackEntity?) {
    val state = _commentsUiState.value
    if (state.isLoading || state.isRefreshing || state.isPaginating || !state.hasMore) return
    val targetTrack = track ?: tracks.value.firstOrNull { it.id == state.trackId } ?: return
    loadCommentsPage(track = targetTrack, page = state.page + 1, forceRefresh = false)
  }

  private fun loadCommentsPage(
    track: TrackEntity,
    page: Int,
    forceRefresh: Boolean,
  ) {
    commentLoadJob?.cancel()
    val stateSnapshot = _commentsUiState.value
    val source = stateSnapshot.source
    val sort = stateSnapshot.sort
    val debug = settingsState.value.commentDebugLogging

    _commentsUiState.value =
      stateSnapshot.copy(
        trackId = track.id,
        isLoading = page == 1 && !forceRefresh && stateSnapshot.items.isEmpty(),
        isRefreshing = forceRefresh,
        isPaginating = page > 1,
        error = null,
      )

    commentLoadJob =
      viewModelScope.launch(safeHandler) {
        try {
          val res =
            commentRepository.loadComments(
              track = track,
              source = source,
              sort = sort,
              page = page,
              forceRefresh = forceRefresh,
              debugLogging = debug,
            )
          res.onSuccess { fetched ->
            val cur = _commentsUiState.value
            if (cur.trackId != track.id || cur.source != source || cur.sort != sort) return@onSuccess
            val mergedItems =
              if (page <= 1) fetched.items
              else (cur.items + fetched.items).distinctBy { it.id }

            _commentsUiState.value =
              cur.copy(
                isLoading = false,
                isRefreshing = false,
                isPaginating = false,
                items = mergedItems,
                totalCount = maxOf(fetched.totalCount, mergedItems.size),
                hasMore = fetched.hasMore,
                page = page,
                remoteId = fetched.remoteId,
                matchConfidence = fetched.matchConfidence,
                matchedTitle = fetched.matchedTitle,
                matchedArtist = fetched.matchedArtist,
                isOfflineStale = fetched.isOfflineStale,
                error = null,
              )
          }.onFailure { err ->
            val mapped = (err as? CommentProviderException)?.error ?: CommentError.Network(err.localizedMessage ?: "Failed")
            _commentsUiState.value =
              _commentsUiState.value.copy(
                isLoading = false,
                isRefreshing = false,
                isPaginating = false,
                error = mapped,
              )
          }
        } catch (t: Throwable) {
          _commentsUiState.value =
            _commentsUiState.value.copy(
              isLoading = false,
              isRefreshing = false,
              isPaginating = false,
              error = CommentError.Network(t.localizedMessage ?: "Error"),
            )
        }
      }
  }

  fun toggleCommentReplies(comment: CommentItem) {
    val cur = _commentsUiState.value
    val isExpanded = comment.id in cur.expandedRepliesIds
    if (isExpanded) {
      _commentsUiState.value = cur.copy(expandedRepliesIds = cur.expandedRepliesIds - comment.id)
      return
    }
    _commentsUiState.value = cur.copy(expandedRepliesIds = cur.expandedRepliesIds + comment.id)
    if (comment.repliesLoaded || cur.remoteId.isBlank()) return

    val debug = settingsState.value.commentDebugLogging
    _commentsUiState.value = _commentsUiState.value.copy(loadingRepliesForId = comment.id)
    viewModelScope.launch(safeHandler) {
      try {
        commentRepository.loadReplies(
          source = cur.source,
          remoteId = cur.remoteId,
          parentCommentId = comment.id,
          debugLogging = debug,
        ).onSuccess { fetchedReplies ->
          val latest = _commentsUiState.value
          val updated =
            latest.items.map { item ->
              if (item.id == comment.id) {
                item.copy(
                  replies = fetchedReplies.ifEmpty { item.replies },
                  repliesLoaded = true,
                )
              } else item
            }
          _commentsUiState.value = latest.copy(items = updated, loadingRepliesForId = null)
        }.onFailure {
          _commentsUiState.value = _commentsUiState.value.copy(loadingRepliesForId = null)
        }
      } finally {
        _commentsUiState.value = _commentsUiState.value.copy(loadingRepliesForId = null)
      }
    }
  }

  fun searchManualCommentCandidates(keyword: String, track: TrackEntity?) {
    val clean = keyword.trim()
    if (clean.isEmpty()) return
    val state = _commentsUiState.value
    val debug = settingsState.value.commentDebugLogging
    _commentsUiState.value = state.copy(isSearchingManualCandidates = true, manualSearchError = null)
    viewModelScope.launch(safeHandler) {
      try {
        commentRepository.searchCandidates(
          source = state.source,
          keyword = clean,
          trackTitle = track?.title ?: clean,
          trackArtist = track?.artist ?: "",
          trackDurationMs = track?.durationMs ?: 0L,
          debugLogging = debug,
        ).onSuccess { list ->
          _commentsUiState.value =
            _commentsUiState.value.copy(
              isSearchingManualCandidates = false,
              manualCandidates = list,
              manualSearchError = null,
            )
        }.onFailure { err ->
          _commentsUiState.value =
            _commentsUiState.value.copy(
              isSearchingManualCandidates = false,
              manualSearchError = err.localizedMessage ?: "Search failed",
            )
        }
      } finally {
        _commentsUiState.value = _commentsUiState.value.copy(isSearchingManualCandidates = false)
      }
    }
  }

  fun selectManualCommentCandidate(candidate: SongMatchCandidate, track: TrackEntity?) {
    val targetTrack = track ?: tracks.value.firstOrNull { it.id == _commentsUiState.value.trackId } ?: return
    viewModelScope.launch(safeHandler) {
      commentRepository.applyManualMatch(targetTrack.id, candidate.source, candidate)
      _commentsUiState.value =
        _commentsUiState.value.copy(
          source = candidate.source,
          manualCandidates = emptyList(),
          page = 1,
          items = emptyList(),
        )
      loadCommentsPage(track = targetTrack, page = 1, forceRefresh = true)
    }
  }

  fun saveCommentCookies(neteaseCookie: String, qqCookie: String) {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      encryptedCookieStore.setNeteaseCookie(neteaseCookie)
      encryptedCookieStore.setQqCommentCookie(qqCookie)
      commentRepository.clearAllCaches()
      showMessage(
        msg(
          "已使用 Keystore 加密保存评论 Cookie 并刷新缓存",
          "Comment cookies encrypted & saved cleanly",
          "コメントCookieを暗号化保存しました",
        )
      )
    }
  }

  fun clearCommentCache() {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      commentRepository.clearAllCaches()
      showMessage(msg("已清除本地评论缓存", "Cleared comment cache", "コメントキャッシュを削除しました"))
    }
  }

  fun clearCommentDebugLogs() = CommentDebugLog.clear()

  fun sendSongChatMessage(track: TrackEntity, promptText: String) {
    val cleanPrompt = promptText.trim()
    if (cleanPrompt.isEmpty() || _isChatStreaming.value) return
    val profile = settingsState.value.activeAiProfile
    if (!aiEngine.isProfileConfigured(profile)) {
      _chatStreamError.value = ChatStreamError.UnconfiguredKey
      return
    }
    _chatStreamError.value = null
    val sessionId = chatSessionId(track.id)

    viewModelScope.launch(safeHandler) {
      withContext(Dispatchers.IO) {
        chatDao.upsertSession(
          ChatSessionEntity(
            sessionId = sessionId,
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            updatedAtMs = System.currentTimeMillis(),
          )
        )
        chatDao.insertMessage(
          ChatMessageEntity(
            sessionId = sessionId,
            role = "user",
            content = cleanPrompt,
            status = "DONE",
          )
        )
      }
      startAssistantChatStream(track = track, sessionId = sessionId)
    }
  }

  fun regenerateLastChatResponse(track: TrackEntity) {
    if (_isChatStreaming.value) return
    val sessionId = chatSessionId(track.id)
    viewModelScope.launch(safeHandler) {
      val snapshot = withContext(Dispatchers.IO) { chatDao.getMessagesSnapshot(sessionId) }
      val lastMsg = snapshot.lastOrNull()
      if (lastMsg != null && lastMsg.role == "assistant") {
        withContext(Dispatchers.IO) { chatDao.deleteMessageById(lastMsg.id) }
      }
      startAssistantChatStream(track = track, sessionId = sessionId)
    }
  }

  private fun startAssistantChatStream(
    track: TrackEntity,
    sessionId: String,
  ) {
    chatStreamJob?.cancel()
    val profile = settingsState.value.activeAiProfile
    if (!aiEngine.isProfileConfigured(profile)) {
      _chatStreamError.value = ChatStreamError.UnconfiguredKey
      return
    }
    val modelLabel = profile?.let { "${it.name} · ${it.selectedModel.ifBlank { it.presetType.defaultModel }}" }
    val appLang = settingsState.value.appLanguage
    val lyricsForTrack =
      lyricState.value.takeIf { it.request.trackId == track.id }?.lyrics
    val hotComments =
      if (_commentsUiState.value.trackId == track.id) _commentsUiState.value.items else emptyList()

    _chatStreamError.value = null
    _isChatStreaming.value = true

    chatStreamJob =
      viewModelScope.launch(safeHandler) {
        var assistantMsgId = 0L
        val accumulated = StringBuilder()
        var lastPersistMs = 0L
        try {
          val history = withContext(Dispatchers.IO) { chatDao.getMessagesSnapshot(sessionId) }
          val turns = SongChatContextBuilder.buildConversationTurns(history)
          val systemPrompt = SongChatContextBuilder.buildSystemPrompt(track, lyricsForTrack, hotComments, appLang)

          assistantMsgId =
            withContext(Dispatchers.IO) {
              chatDao.insertMessage(
                ChatMessageEntity(
                  sessionId = sessionId,
                  role = "assistant",
                  content = "",
                  status = "STREAMING",
                  modelLabel = modelLabel,
                )
              )
            }
          activeStreamingMsgId = assistantMsgId

          aiEngine.streamSongChat(profile = profile, systemPrompt = systemPrompt, turns = turns)
            .collect { ev ->
              when (ev) {
                is StreamChatEvent.Delta -> {
                  accumulated.append(ev.text)
                  val now = System.currentTimeMillis()
                  if (now - lastPersistMs >= 65L || ev.text.contains('\n')) {
                    lastPersistMs = now
                    val textNow = accumulated.toString()
                    withContext(Dispatchers.IO) {
                      chatDao.updateMessage(assistantMsgId, textNow, "STREAMING", null)
                    }
                  }
                }
                is StreamChatEvent.Done -> {
                  val finalText = accumulated.toString()
                  withContext(Dispatchers.IO) {
                    chatDao.updateMessage(assistantMsgId, finalText, "DONE", null)
                  }
                }
                is StreamChatEvent.Failure -> {
                  _chatStreamError.value = ev.error
                  val finalText = accumulated.toString()
                  withContext(Dispatchers.IO) {
                    chatDao.updateMessage(assistantMsgId, finalText, "ERROR", ev.error.detail)
                  }
                }
              }
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
          if (assistantMsgId > 0L) {
            val partial = accumulated.toString()
            withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
              if (partial.isBlank()) {
                chatDao.deleteMessageById(assistantMsgId)
              } else {
                chatDao.updateMessage(assistantMsgId, partial, "DONE", null)
              }
            }
          }
        } catch (t: Throwable) {
          val netErr = ChatStreamError.NetworkError(t.localizedMessage ?: "Stream error")
          _chatStreamError.value = netErr
          if (assistantMsgId > 0L) {
            withContext(Dispatchers.IO) {
              chatDao.updateMessage(assistantMsgId, accumulated.toString(), "ERROR", netErr.detail)
            }
          }
        } finally {
          activeStreamingMsgId = null
          _isChatStreaming.value = false
        }
      }
  }

  fun stopSongChatGeneration() {
    chatStreamJob?.cancel()
    chatStreamJob = null
    _isChatStreaming.value = false
  }

  fun clearSongChatHistory(trackId: String) {
    stopSongChatGeneration()
    _chatStreamError.value = null
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      chatDao.clearSessionMessages(chatSessionId(trackId))
    }
  }

  private fun chatSessionId(trackId: String): String = "song_chat_$trackId"

  fun selectNowPlayingTab(tab: NowPlayingTab) {
    _nowPlayingTab.value = tab
  }

  fun toggleLyricsTab() {
    _nowPlayingTab.value =
      if (_nowPlayingTab.value == NowPlayingTab.LYRICS) NowPlayingTab.COVER else NowPlayingTab.LYRICS
  }

  fun toggleQueueTab() {
    _nowPlayingTab.value =
      if (_nowPlayingTab.value == NowPlayingTab.QUEUE) NowPlayingTab.COVER else NowPlayingTab.QUEUE
  }

  private fun startPlaybackServiceIfNeeded() {
    AudioEngineLocator.ensureSessionConnected(appContext)
  }

  override fun onCleared() {
    sleepTimerJob?.cancel()
    qqPollJob?.cancel()
    commentLoadJob?.cancel()
    chatStreamJob?.cancel()
    runCatching { floatingOverlay.dismiss() }
    super.onCleared()
  }

  private fun TrackEntity.toPlayable(): PlayableTrack =
    PlayableTrack(
      id = id,
      uriString = uriString,
      title = title,
      artist = artist,
      album = album,
      albumArtist = albumArtist,
      albumKey = albumKey,
      durationMs = durationMs,
      codecName = codecName,
      sampleRateHz = sampleRateHz,
      bitDepth = bitDepth,
      bitrateKbps = bitrateKbps,
      replayGainDb = replayGainDb,
      embeddedLyrics = embeddedLyrics,
      coverPath = coverPath,
      folderTreeUri = folderTreeUri,
    )

  private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
