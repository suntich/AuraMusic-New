package com.aura.music

import android.app.Application
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aura.audio.AudioEngineLocator
import com.aura.audio.AuraStatusBarLyricBroadcaster
import com.aura.audio.FloatingLyricsOverlay
import com.aura.audio.PlayableTrack
import com.aura.audio.PlayerPlaybackState
import com.aura.audio.PlaybackService
import com.aura.audio.TransitionMode
import com.aura.automix.AudioFeatureStore
import com.aura.automix.LibraryAnalysisScheduler
import com.aura.automix.ModelDownloadManager
import com.aura.automix.ModelItemStatus
import com.aura.automix.PendingAnalysisTrack
import com.aura.automix.TrackAudioFeatures
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.liquidglass.AlbumPaletteExtractor
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.resolver.LyricRepository
import com.aura.lyrics.resolver.LyricTrackQuery
import com.aura.music.data.AppearanceMode
import com.aura.music.data.AuraDatabase
import com.aura.music.data.AuraPreferencesRepository
import com.aura.music.data.AuraSettingsState
import com.aura.music.data.LocalLibraryScanner
import com.aura.music.data.PlaylistEntity
import com.aura.music.data.PlaylistTrackCrossRef
import com.aura.music.data.TrackEntity
import com.aura.plugin.AutoMetadataEnricher
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.LyricoPluginManager
import com.aura.plugin.LyricoSaveStrategy
import com.aura.plugin.QuickJsHostEngine
import com.aura.taglib.SmartArtistSplitter
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class AuraMusicApp : Application() {
  override fun onCreate() {
    super.onCreate()
    AudioFeatureStore.init(this)
  }
}

class AuraMusicViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val db = AuraDatabase.getInstance(appContext)
  private val trackDao = db.trackDao()
  private val playlistDao = db.playlistDao()
  private val prefsRepo = AuraPreferencesRepository(appContext)
  private val scanner = LocalLibraryScanner(appContext, trackDao)

  val playerManager = AudioEngineLocator.getOrCreate(appContext)
  val lyricRepository = LyricRepository(appContext)
  val pluginManager = LyricoPluginManager(appContext, QuickJsHostEngine())
  val autoEnricher = AutoMetadataEnricher(appContext, pluginManager, lyricRepository)
  val modelDownloadManager = ModelDownloadManager(appContext)
  val floatingOverlay = FloatingLyricsOverlay(appContext)

  val settingsState: StateFlow<AuraSettingsState> =
    prefsRepo.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AuraSettingsState(),
    )

  val tracks: StateFlow<List<TrackEntity>> =
    trackDao.observeAllTracks().stateIn(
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

  val playbackState: StateFlow<PlayerPlaybackState> = playerManager.state
  val plugins: StateFlow<List<InstalledLyricoPlugin>> = pluginManager.plugins
  val modelStatuses: StateFlow<List<ModelItemStatus>> = modelDownloadManager.statuses
  val audioFeatures: StateFlow<Map<String, TrackAudioFeatures>> = AudioFeatureStore.features
  val isAnalyzingLibrary: StateFlow<Boolean> = LibraryAnalysisScheduler.isAnalyzing
  val analysisProgress: StateFlow<Pair<Int, Int>> = LibraryAnalysisScheduler.progress

  private val _activeLyrics = MutableStateFlow<ParsedLyrics?>(null)
  val activeLyrics: StateFlow<ParsedLyrics?> = _activeLyrics.asStateFlow()

  private val _meshPalette = MutableStateFlow(AlbumMeshPalette())
  val meshPalette: StateFlow<AlbumMeshPalette> = _meshPalette.asStateFlow()

  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  private val _scanDetail = MutableStateFlow("")
  val scanDetail: StateFlow<String> = _scanDetail.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private var lastBroadcastLineId: String? = null

  init {
    viewModelScope.launch {
      pluginManager.initialize()
    }

    // Wire pending analysis track supplier for WorkManager
    LibraryAnalysisScheduler.pendingTracksProvider = {
      tracks.value.map { t ->
        PendingAnalysisTrack(
          trackId = t.id,
          uriString = t.uriString,
          embeddedBpm = t.bpm,
          embeddedKey = t.initialKey,
          durationMs = t.durationMs,
        )
      }
    }

    // Sync transition preferences into DualDeckPlayerManager
    viewModelScope.launch {
      settingsState.collect { st ->
        playerManager.setTransitionMode(st.transitionMode)
        playerManager.setCrossfadeSeconds(st.crossfadeSeconds)
        playerManager.setProtectSameAlbumGapless(st.protectSameAlbumGapless)
      }
    }

    // Playback-triggered Lyrico auto-matching + cover palette extraction
    viewModelScope.launch {
      playbackState
        .map { it.currentTrack }
        .distinctUntilChanged { a, b -> a?.id == b?.id }
        .collect { playable ->
          if (playable != null) {
            onTrackBecameActive(playable)
          }
        }
    }

    // Sync active lyric line to Floating Overlay and Status Bar Broadcasts
    viewModelScope.launch {
      combine(playbackState, activeLyrics, settingsState) { pb, lyr, st ->
        Triple(pb, lyr, st)
      }.collect { (pb, lyr, st) ->
        val track = pb.currentTrack ?: return@collect
        val lines = lyr?.lines.orEmpty()
        if (lines.isEmpty()) return@collect

        val trackEntity = tracks.value.firstOrNull { it.id == track.id }
        val effectivePos = pb.positionMs + (trackEntity?.lyricOffsetMs ?: 0L)
        val activeLine = lines.lastOrNull { effectivePos >= it.startMs } ?: lines.first()

        if (activeLine.id != lastBroadcastLineId && pb.isPlaying) {
          lastBroadcastLineId = activeLine.id
          if (st.lyricConfig.floatingLyricsEnabled && floatingOverlay.canDrawOverlays()) {
            floatingOverlay.updateText(activeLine.text, activeLine.translation.orEmpty())
          }
          AuraStatusBarLyricBroadcaster.broadcastLyricLine(
            context = appContext,
            enabled = st.lyricConfig.statusBarLyricsEnabled,
            title = track.title,
            artist = track.artist,
            lyricLine = activeLine.text,
          )
        }
      }
    }
  }

  private fun onTrackBecameActive(playable: PlayableTrack) {
    viewModelScope.launch {
      updateMeshPaletteForTrack(playable.coverPath)
      val cfg = settingsState.value
      val query =
        LyricTrackQuery(
          trackId = playable.id,
          uriString = playable.uriString,
          folderTreeUriString = playable.folderTreeUri,
          title = playable.title,
          artist = playable.artist,
          album = playable.album,
          embeddedLyrics = playable.embeddedLyrics,
        )
      val outcome =
        autoEnricher.resolveOrEnrichOnPlay(
          query = query,
          hasLocalCover = !playable.coverPath.isNullOrBlank(),
          lyricConfig = cfg.lyricConfig,
          saveStrategy = cfg.lyricoSaveStrategy,
          forcePluginFetch = false,
        )
      _activeLyrics.value = outcome.lyrics
      if (!outcome.coverFilePath.isNullOrBlank()) {
        trackDao.updateCoverPath(playable.id, outcome.coverFilePath!!)
        updateMeshPaletteForTrack(outcome.coverFilePath)
      }
      if (outcome.matchedPluginName != null) {
        val tagInfo = if (outcome.wroteBackToTag) " & embedded into audio tag" else ""
        showMessage("Matched via ${outcome.matchedPluginName}$tagInfo")
      }
    }
  }

  private fun updateMeshPaletteForTrack(coverPath: String?) {
    viewModelScope.launch(Dispatchers.IO) {
      val isDark = settingsState.value.appearanceMode != AppearanceMode.FROSTED_LIGHT
      val bmp =
        if (!coverPath.isNullOrBlank() && File(coverPath).exists()) {
          BitmapFactory.decodeFile(coverPath)
        } else {
          BitmapFactory.decodeResource(appContext.resources, R.drawable.img_default_album_art_1797180667532)
        }
      _meshPalette.value = AlbumPaletteExtractor.extractFromBitmap(bmp, isDark)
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
  ) {
    viewModelScope.launch {
      prefsRepo.completeOnboarding(appearanceMode, saveStrategy, transitionMode)
      if (transitionMode == TransitionMode.AUTO_MIX && tracks.value.isNotEmpty()) {
        LibraryAnalysisScheduler.enqueue(appContext)
      }
    }
  }

  fun setAppearanceMode(mode: AppearanceMode) {
    viewModelScope.launch { prefsRepo.setAppearanceMode(mode) }
  }

  fun addMusicFolder(uri: Uri) {
    viewModelScope.launch {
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
      scanFolderUri(uri)
    }
  }

  fun removeMusicFolder(uriString: String) {
    viewModelScope.launch {
      prefsRepo.removeFolderUri(uriString)
      trackDao.deleteByFolder(uriString)
    }
  }

  fun rescanAllFolders() {
    viewModelScope.launch {
      val folders = settingsState.value.musicFolderUris
      if (folders.isEmpty()) {
        showMessage("Add a local music folder first")
        return@launch
      }
      var total = 0
      folders.forEach { uriStr ->
        total += scanFolderUriInternal(Uri.parse(uriStr))
      }
      showMessage("Indexed $total tracks")
      if (settingsState.value.transitionMode == TransitionMode.AUTO_MIX) {
        LibraryAnalysisScheduler.enqueue(appContext)
      }
    }
  }

  private fun scanFolderUri(uri: Uri) {
    viewModelScope.launch {
      val count = scanFolderUriInternal(uri)
      showMessage("Indexed $count tracks from folder")
      if (settingsState.value.transitionMode == TransitionMode.AUTO_MIX && count > 0) {
        LibraryAnalysisScheduler.enqueue(appContext)
      }
    }
  }

  private suspend fun scanFolderUriInternal(uri: Uri): Int {
    _isScanning.value = true
    val cfg = settingsState.value
    val count =
      scanner.scanFolder(
        treeUri = uri,
        delimiters = cfg.artistDelimiters,
        whitelist = cfg.artistWhitelist.toSet(),
      ) { n, name ->
        _scanDetail.value = "Scanning #$n: $name"
      }
    _isScanning.value = false
    _scanDetail.value = ""
    return count
  }

  fun seedSampleDemoTracks() {
    viewModelScope.launch {
      _isScanning.value = true
      _scanDetail.value = "Preparing lossless demo tracks & TTML lyrics..."
      val count = scanner.seedDemoTracks()
      _isScanning.value = false
      _scanDetail.value = ""
      showMessage("Added $count lossless demo tracks")
      if (settingsState.value.transitionMode == TransitionMode.AUTO_MIX) {
        LibraryAnalysisScheduler.enqueue(appContext)
      }
    }
  }

  fun playTrackList(list: List<TrackEntity>, startIndex: Int) {
    if (list.isEmpty()) return
    startPlaybackServiceIfNeeded()
    val playable = list.map { it.toPlayable() }
    playerManager.playQueue(playable, startIndex)
  }

  fun togglePlayPause() {
    startPlaybackServiceIfNeeded()
    playerManager.togglePlayPause()
  }

  fun seekTo(ms: Long) = playerManager.seekTo(ms)
  fun skipNext() = playerManager.skipNext()
  fun skipPrevious() = playerManager.skipPrevious()

  fun setTransitionMode(mode: TransitionMode) {
    viewModelScope.launch {
      val st = settingsState.value
      prefsRepo.setTransitionSettings(mode, st.crossfadeSeconds, st.protectSameAlbumGapless)
      if (mode == TransitionMode.AUTO_MIX && tracks.value.isNotEmpty()) {
        LibraryAnalysisScheduler.enqueue(appContext)
      }
    }
  }

  fun setTransitionSettings(mode: TransitionMode, crossfadeSec: Int, protectSameAlbum: Boolean) {
    viewModelScope.launch {
      prefsRepo.setTransitionSettings(mode, crossfadeSec, protectSameAlbum)
    }
  }

  fun setLyricoSaveStrategy(strategy: LyricoSaveStrategy) {
    viewModelScope.launch { prefsRepo.setLyricoSaveStrategy(strategy) }
  }

  fun adjustTrackLyricOffset(trackId: String, deltaMs: Long) {
    viewModelScope.launch {
      val cur = tracks.value.firstOrNull { it.id == trackId }?.lyricOffsetMs ?: 0L
      trackDao.updateLyricOffset(trackId, (cur + deltaMs).coerceIn(-15_000L, 15_000L))
    }
  }

  fun resetTrackLyricOffset(trackId: String) {
    viewModelScope.launch { trackDao.updateLyricOffset(trackId, 0L) }
  }

  fun forceFetchLyricsWithLyrico() {
    val playable = playbackState.value.currentTrack ?: return
    viewModelScope.launch {
      showMessage("Querying enabled Lyrico plugins...")
      val cfg = settingsState.value
      val query =
        LyricTrackQuery(
          trackId = playable.id,
          uriString = playable.uriString,
          folderTreeUriString = playable.folderTreeUri,
          title = playable.title,
          artist = playable.artist,
          album = playable.album,
          embeddedLyrics = playable.embeddedLyrics,
        )
      val outcome =
        autoEnricher.resolveOrEnrichOnPlay(
          query = query,
          hasLocalCover = !playable.coverPath.isNullOrBlank(),
          lyricConfig = cfg.lyricConfig,
          saveStrategy = cfg.lyricoSaveStrategy,
          forcePluginFetch = true,
        )
      if (outcome.lyrics != null && outcome.lyrics!!.lines.isNotEmpty()) {
        _activeLyrics.value = outcome.lyrics
        showMessage("Updated lyrics via ${outcome.matchedPluginName ?: "Lyrico"}")
      } else {
        showMessage("No matching lyrics found across enabled plugins")
      }
    }
  }

  fun updateLyricConfig(config: LyricCustomizationConfig) {
    viewModelScope.launch {
      prefsRepo.updateLyricConfig(config)
      val isDark = settingsState.value.appearanceMode != AppearanceMode.FROSTED_LIGHT
      if (config.floatingLyricsEnabled && floatingOverlay.canDrawOverlays()) {
        floatingOverlay.show(isDarkTheme = isDark, locked = config.floatingLyricsLocked)
      } else {
        floatingOverlay.dismiss()
      }
    }
  }

  fun importCustomLyricFont(uri: Uri) {
    viewModelScope.launch {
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
        showMessage("Custom lyric font installed")
      } else {
        showMessage("Failed to import font file")
      }
    }
  }

  fun importLyricoPlugin(uri: Uri) {
    viewModelScope.launch {
      pluginManager.importFromUri(uri).onSuccess { plugin ->
        showMessage("Imported plugin: ${plugin.manifest.name}")
      }.onFailure { err ->
        showMessage("Plugin import error: ${err.message}")
      }
    }
  }

  fun togglePluginEnabled(id: String, enabled: Boolean) {
    viewModelScope.launch { pluginManager.setPluginEnabled(id, enabled) }
  }

  fun movePluginPriority(fromIndex: Int, toIndex: Int) {
    viewModelScope.launch { pluginManager.movePlugin(fromIndex, toIndex) }
  }

  fun updatePluginConfig(id: String, key: String, value: String) {
    viewModelScope.launch { pluginManager.updateConfigValue(id, key, value) }
  }

  fun removePlugin(id: String) {
    viewModelScope.launch { pluginManager.removePlugin(id) }
  }

  fun downloadAutoMixModel(id: String) {
    viewModelScope.launch {
      val ok = modelDownloadManager.downloadModel(id)
      showMessage(if (ok) "Model verified & ready" else "Model download interrupted")
    }
  }

  fun pauseAutoMixDownload() = modelDownloadManager.pauseDownload()

  fun importLocalOnnxModel(id: String, uri: Uri) {
    viewModelScope.launch {
      val ok = modelDownloadManager.importLocalOnnxModel(id, uri)
      showMessage(if (ok) "ONNX model imported" else "Failed to import ONNX file")
    }
  }

  fun deleteAutoMixModel(id: String) {
    viewModelScope.launch { modelDownloadManager.deleteModel(id) }
  }

  fun runLibraryAnalysisNow() {
    if (tracks.value.isEmpty()) {
      showMessage("Add music tracks before running Auto Mix analysis")
      return
    }
    LibraryAnalysisScheduler.enqueue(appContext)
    showMessage("Started background beat & Camelot analysis")
  }

  fun updateArtistRules(delimiters: List<String>, whitelist: List<String>) {
    viewModelScope.launch {
      prefsRepo.updateArtistRules(delimiters, whitelist)
      val updated =
        tracks.value.map { t ->
          val split = SmartArtistSplitter.split(t.artist, delimiters, whitelist.toSet())
          t.copy(splitArtistsPipe = "|${split.joinToString("|")}|")
        }
      if (updated.isNotEmpty()) trackDao.upsertAll(updated)
      showMessage("Updated artist split rules")
    }
  }

  fun createPlaylist(name: String, trackIds: List<String>) {
    if (name.isBlank()) return
    viewModelScope.launch {
      val pid = "pl_${System.currentTimeMillis()}"
      playlistDao.upsertPlaylist(PlaylistEntity(id = pid, name = name.trim()))
      trackIds.forEachIndexed { idx, tid ->
        playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(pid, tid, idx))
      }
      showMessage("Created playlist \"$name\"")
    }
  }

  private fun startPlaybackServiceIfNeeded() {
    val intent = Intent(appContext, PlaybackService::class.java)
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        appContext.startForegroundService(intent)
      } else {
        appContext.startService(intent)
      }
    }
  }

  override fun onCleared() {
    floatingOverlay.dismiss()
    super.onCleared()
  }

  private fun TrackEntity.toPlayable(): PlayableTrack =
    PlayableTrack(
      id = id,
      uriString = uriString,
      title = title,
      artist = artist,
      album = album,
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
}
