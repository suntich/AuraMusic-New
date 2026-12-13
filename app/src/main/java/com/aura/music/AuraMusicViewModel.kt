package com.aura.music

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aura.audio.AudioEngineLocator
import com.aura.audio.AuraStatusBarLyricBroadcaster
import com.aura.audio.FloatingLyricsOverlay
import com.aura.audio.PlayableTrack
import com.aura.audio.PlaybackService
import com.aura.audio.PlayerPlaybackState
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
import com.aura.music.data.AlbumEntity
import com.aura.music.data.AlbumKeyHelper
import com.aura.music.data.AnimatedArtworkResolver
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
import kotlinx.coroutines.CoroutineExceptionHandler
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
    runCatching { AudioFeatureStore.init(this) }
  }
}

class AuraMusicViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val db = AuraDatabase.getInstance(appContext)
  private val trackDao = db.trackDao()
  private val albumDao = db.albumDao()
  private val playlistDao = db.playlistDao()
  private val prefsRepo = AuraPreferencesRepository(appContext)
  private val scanner = LocalLibraryScanner(appContext, trackDao, albumDao)
  private val animatedResolver = AnimatedArtworkResolver(appContext, albumDao, trackDao)

  val playerManager = AudioEngineLocator.getOrCreate(appContext)
  val lyricRepository = LyricRepository(appContext)
  val pluginManager = LyricoPluginManager(appContext, QuickJsHostEngine())
  val autoEnricher = AutoMetadataEnricher(appContext, pluginManager, lyricRepository)
  val modelDownloadManager = ModelDownloadManager(appContext)
  val floatingOverlay = FloatingLyricsOverlay(appContext)

  private val safeHandler =
    CoroutineExceptionHandler { _, throwable ->
      _isScanning.value = false
      _scanDetail.value = ""
      val msg = throwable.localizedMessage?.takeIf { it.isNotBlank() } ?: "发生未知异常"
      showMessage("操作提示：$msg")
    }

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

  private val _liveAnimatedStreamUrl = MutableStateFlow<Pair<String, String>?>(null)

  /**
   * 实时绑定当前正在播放歌曲对应的专辑动态封面：
   * 返回 Pair(albumKey, AlbumEntity?)，让播放页与专辑库自动同步缓存的本地 .mp4 或实时 .m3u8 流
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

  init {
    viewModelScope.launch(safeHandler) {
      runCatching { pluginManager.initialize() }
    }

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

    viewModelScope.launch(safeHandler) {
      settingsState.collect { st ->
        playerManager.setTransitionMode(st.transitionMode)
        playerManager.setCrossfadeSeconds(st.crossfadeSeconds)
        playerManager.setProtectSameAlbumGapless(st.protectSameAlbumGapless)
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

    // Keep global color theme synchronized with active track cover OR featured library album cover when idle
    viewModelScope.launch(safeHandler) {
      combine(
        playbackState.map { it.currentTrack }.distinctUntilChanged { a, b ->
          a?.id == b?.id && a?.coverPath == b?.coverPath
        },
        albums,
        tracks,
        settingsState.map { it.appearanceMode to it.dynamicAlbumTheme }.distinctUntilChanged(),
      ) { curTrack, albumList, trackList, _ ->
        val fallbackCover =
          albumList.firstOrNull { !it.staticCoverPath.isNullOrBlank() }?.staticCoverPath
            ?: trackList.firstOrNull { !it.coverPath.isNullOrBlank() }?.coverPath
        curTrack?.coverPath ?: fallbackCover
      }.distinctUntilChanged().collect { coverPath ->
        updateMeshPaletteForTrack(coverPath)
      }
    }

    // Trigger lyrics + animated cover detection when active track changes
    viewModelScope.launch(safeHandler) {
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
    viewModelScope.launch(safeHandler) {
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
            runCatching { floatingOverlay.updateText(activeLine.text, activeLine.translation.orEmpty()) }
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
    val albumKey =
      playable.albumKey.ifBlank {
        AlbumKeyHelper.compute(playable.album, playable.albumArtist.ifBlank { playable.artist })
      }

    // 1. 异步自动探测 & 本地缓存当前专辑动态封面
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val allowNet = settingsState.value.autoAnimatedArtwork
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
        updateMeshPaletteForTrack(result.staticCoverPath)
      }
      if (!result.animatedCoverPath.isNullOrBlank() && !result.fromLocalCache) {
        showMessage("已缓存《${playable.album}》动态专辑封面至本地库包")
      }
    }

    // 2. 匹配内嵌/外挂/Lyrico 逐字歌词
    viewModelScope.launch(safeHandler) {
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
        albumDao.updateStaticCover(albumKey, outcome.coverFilePath!!)
        updateMeshPaletteForTrack(outcome.coverFilePath)
      }
      if (outcome.matchedPluginName != null) {
        val tagInfo = if (outcome.wroteBackToTag) " 并已写回音频标签" else ""
        showMessage("已通过 ${outcome.matchedPluginName} 匹配歌词$tagInfo")
      }
    }
  }

  private fun updateMeshPaletteForTrack(coverPath: String?) {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val isDark = settingsState.value.appearanceMode != AppearanceMode.FROSTED_LIGHT
      val bmp: Bitmap? =
        runCatching {
          val f = coverPath?.let { File(it) }
          if (f != null && f.exists() && f.length() > 64L) {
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
          } else {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            BitmapFactory.decodeResource(
              appContext.resources,
              R.drawable.img_default_album_art_1797180667532,
              opts,
            )
          }
        }.getOrNull()

      _meshPalette.value = AlbumPaletteExtractor.extractFromBitmap(bmp, isDark)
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
  ) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.completeOnboarding(appearanceMode, saveStrategy, transitionMode)
      if (transitionMode == TransitionMode.AUTO_MIX && tracks.value.isNotEmpty()) {
        runCatching { LibraryAnalysisScheduler.enqueue(appContext) }
      }
    }
  }

  fun setAppearanceMode(mode: AppearanceMode) {
    viewModelScope.launch(safeHandler) { prefsRepo.setAppearanceMode(mode) }
  }

  fun setAutoAnimatedArtwork(enabled: Boolean) {
    viewModelScope.launch(safeHandler) { prefsRepo.setAutoAnimatedArtwork(enabled) }
  }

  fun setDynamicAlbumTheme(enabled: Boolean) {
    viewModelScope.launch(safeHandler) { prefsRepo.setDynamicAlbumTheme(enabled) }
  }

  /**
   * 直接扫描设备 MediaStore 本机歌曲文件（无需繁琐文件夹挑选即可直接播放设备音频）。
   */
  fun scanDeviceMediaStore() {
    if (_isScanning.value) return
    viewModelScope.launch(safeHandler) {
      try {
        _isScanning.value = true
        _scanDetail.value = "正在读取本机音频库与专辑封面..."
        val cfg = settingsState.value
        val count =
          scanner.scanMediaStore(
            delimiters = cfg.artistDelimiters,
            whitelist = cfg.artistWhitelist.toSet(),
          ) { n, name ->
            _scanDetail.value = "正在入库 #$n：$name"
          }
        if (count > 0) {
          showMessage("已扫描并导入 $count 首本机歌曲，并生成专辑库包")
          if (settingsState.value.transitionMode == TransitionMode.AUTO_MIX) {
            runCatching { LibraryAnalysisScheduler.enqueue(appContext) }
          }
        } else {
          showMessage("未发现符合条件的本机音频文件，可尝试添加特定文件夹或体验示例曲目")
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
      showMessage(if (count > 0) "已从文件夹导入 $count 首曲目" else "该文件夹下未检测到支持的音频文件")
      if (settingsState.value.transitionMode == TransitionMode.AUTO_MIX && count > 0) {
        runCatching { LibraryAnalysisScheduler.enqueue(appContext) }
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
          _scanDetail.value = "正在刷新本机媒体库..."
          total +=
            scanner.scanMediaStore(
              delimiters = cfg.artistDelimiters,
              whitelist = cfg.artistWhitelist.toSet(),
            ) { n, name ->
              _scanDetail.value = "本机库 #$n：$name"
            }
        }
        cfg.musicFolderUris.forEach { uriStr ->
          total +=
            scanner.scanFolder(
              treeUri = Uri.parse(uriStr),
              delimiters = cfg.artistDelimiters,
              whitelist = cfg.artistWhitelist.toSet(),
            ) { n, name ->
              _scanDetail.value = "文件夹 #$n：$name"
            }
        }
      } finally {
        _isScanning.value = false
        _scanDetail.value = ""
      }
      showMessage("已完成刷新，共索引 $total 首曲目")
      if (settingsState.value.transitionMode == TransitionMode.AUTO_MIX && total > 0) {
        runCatching { LibraryAnalysisScheduler.enqueue(appContext) }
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
        whitelist = cfg.artistWhitelist.toSet(),
      ) { n, name ->
        _scanDetail.value = "正在扫描 #$n：$name"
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
        _scanDetail.value = "正在生成无损演示音轨与逐字 TTML 歌词..."
        val count = scanner.seedDemoTracks()
        showMessage("已加载 $count 首无损演示曲目")
        if (settingsState.value.transitionMode == TransitionMode.AUTO_MIX) {
          runCatching { LibraryAnalysisScheduler.enqueue(appContext) }
        }
      } finally {
        _isScanning.value = false
        _scanDetail.value = ""
      }
    }
  }

  fun refreshAnimatedCoverForAlbum(album: AlbumEntity) {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      showMessage("正在联网检索《${album.albumName}》动态专辑封面...")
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
        showMessage("《${album.albumName}》动态封面检测并缓存成功！")
      } else {
        showMessage("公开库暂未收录《${album.albumName}》的动态封面（已尽力匹配高清静态封面）")
      }
    }
  }

  fun batchDetectMissingAnimatedCovers() {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val list = albums.value.filter { it.animatedCoverPath.isNullOrBlank() }.take(12)
      if (list.isEmpty()) {
        showMessage("所有专辑均已检测或完成缓存")
        return@launch
      }
      showMessage("正在批量匹配 ${list.size} 张专辑的动态封面...")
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
      showMessage("专辑库包扫描完成：新发现并缓存 $found 张动态封面")
    }
  }

  fun importLocalAnimatedCoverForAlbum(albumKey: String, uri: Uri) {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val saved = animatedResolver.importLocalAnimatedMp4(albumKey, uri)
      showMessage(if (saved != null) "已绑定本地动态封面视频 (.mp4) 到专辑库包" else "导入动态封面失败，请选择有效的 MP4 文件")
    }
  }

  fun clearAnimatedCoverCache() {
    viewModelScope.launch(Dispatchers.IO + safeHandler) {
      val freedMb = animatedResolver.clearAllAnimatedCache() / (1024f * 1024f)
      showMessage("已清理动态封面本地缓存 (${"%.1f".format(freedMb)} MB)")
    }
  }

  fun getAnimatedCacheSizeMb(): Float = animatedResolver.getAnimatedCacheSizeBytes() / (1024f * 1024f)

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
    viewModelScope.launch(safeHandler) {
      val st = settingsState.value
      prefsRepo.setTransitionSettings(mode, st.crossfadeSeconds, st.protectSameAlbumGapless)
      if (mode == TransitionMode.AUTO_MIX && tracks.value.isNotEmpty()) {
        runCatching { LibraryAnalysisScheduler.enqueue(appContext) }
      }
    }
  }

  fun setTransitionSettings(mode: TransitionMode, crossfadeSec: Int, protectSameAlbum: Boolean) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.setTransitionSettings(mode, crossfadeSec, protectSameAlbum)
    }
  }

  fun setLyricoSaveStrategy(strategy: LyricoSaveStrategy) {
    viewModelScope.launch(safeHandler) { prefsRepo.setLyricoSaveStrategy(strategy) }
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

  fun forceFetchLyricsWithLyrico() {
    val playable = playbackState.value.currentTrack ?: return
    viewModelScope.launch(safeHandler) {
      showMessage("正在通过已启用 Lyrico 插件搜索歌词...")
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
        showMessage("已更新歌词（来源：${outcome.matchedPluginName ?: "Lyrico"}）")
      } else {
        showMessage("所有已启用插件均未找到匹配歌词")
      }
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
        showMessage("已导入插件：${plugin.manifest.name}")
      }.onFailure { err ->
        showMessage("插件导入失败：${err.message}")
      }
    }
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

  fun downloadAutoMixModel(id: String) {
    viewModelScope.launch(safeHandler) {
      val ok = modelDownloadManager.downloadModel(id)
      showMessage(if (ok) "ONNX 模型校验完成，已就绪" else "模型下载中断")
    }
  }

  fun pauseAutoMixDownload() = modelDownloadManager.pauseDownload()

  fun importLocalOnnxModel(id: String, uri: Uri) {
    viewModelScope.launch(safeHandler) {
      val ok = modelDownloadManager.importLocalOnnxModel(id, uri)
      showMessage(if (ok) "ONNX 模型已导入" else "ONNX 模型导入失败")
    }
  }

  fun deleteAutoMixModel(id: String) {
    viewModelScope.launch(safeHandler) { modelDownloadManager.deleteModel(id) }
  }

  fun runLibraryAnalysisNow() {
    if (tracks.value.isEmpty()) {
      showMessage("请先导入或扫描本机歌曲后再运行 Auto Mix 分析")
      return
    }
    runCatching { LibraryAnalysisScheduler.enqueue(appContext) }
    showMessage("已启动后台节拍与和声（Camelot）分析")
  }

  fun updateArtistRules(delimiters: List<String>, whitelist: List<String>) {
    viewModelScope.launch(safeHandler) {
      prefsRepo.updateArtistRules(delimiters, whitelist)
      val updated =
        tracks.value.map { t ->
          val split = SmartArtistSplitter.split(t.artist, delimiters, whitelist.toSet())
          t.copy(splitArtistsPipe = "|${split.joinToString("|")}|")
        }
      if (updated.isNotEmpty()) trackDao.upsertAll(updated)
      showMessage("已更新智能艺人分割规则")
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
      showMessage("已创建播放列表「$name」")
    }
  }

  private fun startPlaybackServiceIfNeeded() {
    val intent = Intent(appContext, PlaybackService::class.java)
    // 使用 startService 并在播放活跃时由 MediaSessionService 自主提升前台，避免 ForegroundServiceDidNotStartInTimeException 闪退
    runCatching {
      appContext.startService(intent)
    }
  }

  override fun onCleared() {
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
}
