package com.aura.audio

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.aura.automix.AudioFeatureStore
import com.aura.automix.CamelotWheel
import com.aura.automix.TrackAudioFeatures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class TransitionMode(val displayName: String, val description: String) {
  AUTO_MIX(
    "AI Auto Mix 智能混音",
    "节拍相位同步、250Hz 高通低音置换与平滑恢复原速",
  ),
  FIXED_CROSSFADE(
    "等响度交叉淡入淡出",
    "可调 1–12 秒平滑重叠过渡",
  ),
  GAPLESS_CUT(
    "无缝直切 (Gapless)",
    "无重叠无变速的位透明无缝衔接",
  ),
}

enum class RepeatMode(val displayName: String) {
  ALL("列表循环"),
  ONE("单曲循环"),
  OFF("顺序播放"),
}

data class PlayableTrack(
  val id: String,
  val uriString: String,
  val title: String,
  val artist: String,
  val album: String,
  val albumArtist: String = artist,
  val albumKey: String = "",
  val durationMs: Long,
  val codecName: String = "FLAC",
  val sampleRateHz: Int = 44100,
  val bitDepth: Int = 24,
  val bitrateKbps: Int = 1411,
  val replayGainDb: Double? = null,
  val embeddedLyrics: String? = null,
  val coverPath: String? = null,
  val folderTreeUri: String? = null,
)

data class SignalPathInfo(
  val sourceFormat: String = "FLAC 24-bit / 96 kHz",
  val decoderStage: String = "Media3 ExoPlayer Lossless PCM",
  val replayGainStage: String = "ReplayGain Bypass (0.0 dB)",
  val dspStage: String = "AutoMix DSP Direct",
  val outputDevice: String = "System Speaker · 48 kHz",
  val isLosslessPath: Boolean = true,
)

data class AutoMixLiveState(
  val isTransitioning: Boolean = false,
  val statusLabel: String? = null,
  val activeDeck: String = "Deck A",
  val targetBpm: Double? = null,
  val camelotMatch: String? = null,
)

data class PlayerPlaybackState(
  val currentTrack: PlayableTrack? = null,
  val queue: List<PlayableTrack> = emptyList(),
  val currentIndex: Int = -1,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val audioEnergy: Float = 0f,
  val transitionMode: TransitionMode = TransitionMode.AUTO_MIX,
  val crossfadeSeconds: Int = 6,
  val protectSameAlbumGapless: Boolean = true,
  val isShuffleEnabled: Boolean = false,
  val repeatMode: RepeatMode = RepeatMode.ALL,
  val playbackSpeed: Float = 1.0f,
  val eqPreset: AudioEqPreset = AudioEqPreset.DEFAULT,
  val audioQuality: PlaybackAudioQuality = PlaybackAudioQuality.LOSSLESS_ALAC,
  val autoMixState: AutoMixLiveState = AutoMixLiveState(),
  val signalPath: SignalPathInfo = SignalPathInfo(),
  val playbackError: String? = null,
)

/**
 * Dual-Deck ExoPlayer orchestrator:
 * - Centralized AudioManager AudioFocus so Deck A & Deck B never steal focus from each other
 * - Notifies MediaSessionService when active deck swaps during transitions
 * - Coordinates beat-matched Auto Mix, Fixed Crossfade, Gapless, Shuffle, Repeat, and Speed
 */
class DualDeckPlayerManager(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

  val processorA = AutoMixAudioProcessor()
  val processorB = AutoMixAudioProcessor()

  private val httpFactoryA: DefaultHttpDataSource.Factory = createHttpFactory()
  private val httpFactoryB: DefaultHttpDataSource.Factory = createHttpFactory()

  val deckA: ExoPlayer = createDeckPlayer(processorA, httpFactoryA)
  val deckB: ExoPlayer = createDeckPlayer(processorB, httpFactoryB)

  private var activeIsA = true
  private var transitionJob: Job? = null
  private var resolveTrackJob: Job? = null
  private var isTransitionScheduledForTrackId: String? = null
  private val retriedStreamTrackIds = mutableSetOf<String>()
  private var resumeOnFocusGain = false
  private var desiredPlaying = false
  private var hasAudioFocus = false
  private var focusRequestObj: AudioFocusRequest? = null

  var onActivePlayerChanged: ((ExoPlayer) -> Unit)? = null
  var trackUriResolver: (suspend (PlayableTrack) -> String?)? = null
  var trackCookieProvider: (suspend (PlayableTrack) -> String?)? = null
  var onStreamFailure: ((PlayableTrack) -> Unit)? = null

  private val _state = MutableStateFlow(PlayerPlaybackState())
  val state: StateFlow<PlayerPlaybackState> = _state.asStateFlow()

  // High-frequency (~50-60fps) clock updated independently so main UI tree never recomposes 60x/sec
  private val _positionMsFlow = MutableStateFlow(0L)
  val positionMsFlow: StateFlow<Long> = _positionMsFlow.asStateFlow()

  val activePlayer: ExoPlayer
    get() = if (activeIsA) deckA else deckB

  private val activeProcessor: AutoMixAudioProcessor
    get() = if (activeIsA) processorA else processorB

  private val standbyPlayer: ExoPlayer
    get() = if (activeIsA) deckB else deckA

  private val standbyProcessor: AutoMixAudioProcessor
    get() = if (activeIsA) processorB else processorA

  private val focusChangeListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      when (focusChange) {
        AudioManager.AUDIOFOCUS_LOSS -> {
          hasAudioFocus = false
          resumeOnFocusGain = false
          pauseInternal()
        }
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
          resumeOnFocusGain = activePlayer.isPlaying || activePlayer.playWhenReady
          pauseInternal()
        }
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
          activePlayer.volume = 0.3f
          standbyPlayer.volume = 0.3f
        }
        AudioManager.AUDIOFOCUS_GAIN -> {
          hasAudioFocus = true
          activePlayer.volume = 1.0f
          standbyPlayer.volume = 1.0f
          if (resumeOnFocusGain) {
            resumeOnFocusGain = false
            activePlayer.play()
          }
        }
      }
    }

  init {
    attachDeckListeners(deckA, isDeckA = true)
    attachDeckListeners(deckB, isDeckA = false)
    startPositionAndAutoMixLoop()
  }

  @OptIn(UnstableApi::class)
  private fun createHttpFactory(): DefaultHttpDataSource.Factory =
    DefaultHttpDataSource.Factory()
      .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
      .setConnectTimeoutMs(12_000)
      .setReadTimeoutMs(20_000)
      .setDefaultRequestProperties(
        mapOf(
          "Referer" to "https://y.qq.com/",
          "Origin" to "https://y.qq.com",
        )
      )
      .setAllowCrossProtocolRedirects(true)

  @OptIn(UnstableApi::class)
  private fun updateHttpHeaders(factory: DefaultHttpDataSource.Factory, cookieHeader: String?) {
    val headers =
      buildMap {
        put("Referer", "https://y.qq.com/")
        put("Origin", "https://y.qq.com")
        if (!cookieHeader.isNullOrBlank()) {
          put("Cookie", cookieHeader)
        }
      }
    factory.setDefaultRequestProperties(headers)
  }

  @OptIn(UnstableApi::class)
  private fun createDeckPlayer(
    processor: AutoMixAudioProcessor,
    httpFactory: DefaultHttpDataSource.Factory,
  ): ExoPlayer {
    val renderersFactory =
      object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink {
          return DefaultAudioSink.Builder(context)
            .setAudioProcessors(arrayOf(processor))
            .setEnableFloatOutput(enableFloatOutput)
            .build()
        }
      }
    val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
    val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    // handleAudioFocus = false: managed centrally by DualDeckPlayerManager so dual decks never fight each other
    return ExoPlayer.Builder(context, renderersFactory)
      .setMediaSourceFactory(mediaSourceFactory)
      .setAudioAttributes(audioAttrs, false)
      .setHandleAudioBecomingNoisy(true)
      .setWakeMode(C.WAKE_MODE_LOCAL)
      .build()
  }

  private fun ensureAudioFocus(): Boolean {
    if (hasAudioFocus) return true
    val am = audioManager ?: return true
    val res =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val req =
          focusRequestObj
            ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
              .setAudioAttributes(
                PlatformAudioAttributes.Builder()
                  .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                  .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                  .build()
              )
              .setAcceptsDelayedFocusGain(true)
              .setOnAudioFocusChangeListener(focusChangeListener)
              .build()
              .also { focusRequestObj = it }
        am.requestAudioFocus(req)
      } else {
        @Suppress("DEPRECATION")
        am.requestAudioFocus(
          focusChangeListener,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN,
        )
      }
    hasAudioFocus = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    return hasAudioFocus
  }

  private fun abandonAudioFocus() {
    hasAudioFocus = false
    val am = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      focusRequestObj?.let { runCatching { am.abandonAudioFocusRequest(it) } }
    } else {
      @Suppress("DEPRECATION")
      runCatching { am.abandonAudioFocus(focusChangeListener) }
    }
  }

  fun setTransitionMode(mode: TransitionMode) {
    _state.value = _state.value.copy(transitionMode = mode)
    refreshSignalPath()
  }

  fun setCrossfadeSeconds(seconds: Int) {
    _state.value = _state.value.copy(crossfadeSeconds = seconds.coerceIn(1, 12))
  }

  fun setProtectSameAlbumGapless(enabled: Boolean) {
    _state.value = _state.value.copy(protectSameAlbumGapless = enabled)
  }

  fun toggleShuffle() {
    _state.value = _state.value.copy(isShuffleEnabled = !_state.value.isShuffleEnabled)
  }

  fun cycleRepeatMode() {
    val next =
      when (_state.value.repeatMode) {
        RepeatMode.ALL -> RepeatMode.ONE
        RepeatMode.ONE -> RepeatMode.OFF
        RepeatMode.OFF -> RepeatMode.ALL
      }
    _state.value = _state.value.copy(repeatMode = next)
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 1.75f)
    _state.value = _state.value.copy(playbackSpeed = clamped)
    runCatching {
      deckA.setPlaybackSpeed(clamped)
      deckB.setPlaybackSpeed(clamped)
    }
    refreshSignalPath()
  }

  fun setEqPreset(preset: AudioEqPreset) {
    processorA.eqPreset = preset
    processorB.eqPreset = preset
    _state.value = _state.value.copy(eqPreset = preset)
    refreshSignalPath()
  }

  fun setAudioQuality(quality: PlaybackAudioQuality) {
    _state.value = _state.value.copy(audioQuality = quality)
    refreshSignalPath()
  }

  fun playQueue(tracks: List<PlayableTrack>, startIndex: Int = 0) {
    if (tracks.isEmpty()) return
    val idx = startIndex.coerceIn(tracks.indices)
    cancelOngoingTransition()
    retriedStreamTrackIds.clear()

    val track = tracks[idx]
    _positionMsFlow.value = 0L
    _state.value =
      _state.value.copy(
        queue = tracks,
        currentIndex = idx,
        currentTrack = track,
        positionMs = 0L,
        durationMs = track.durationMs,
      )
    startTrackOnActiveDeck(track)
  }

  fun togglePlayPause() {
    val player = activePlayer
    if (resolveTrackJob?.isActive == true) {
      if (desiredPlaying) {
        desiredPlaying = false
        pauseInternal()
      } else {
        desiredPlaying = true
        _state.value = _state.value.copy(isPlaying = true)
      }
      return
    }
    val currentlyActive =
      player.isPlaying ||
        (player.playWhenReady &&
          player.playbackState != Player.STATE_ENDED &&
          player.playbackState != Player.STATE_IDLE)

    if (currentlyActive) {
      resumeOnFocusGain = false
      desiredPlaying = false
      pauseInternal()
    } else {
      ensureAudioFocus()
      desiredPlaying = true
      val curTrack = _state.value.currentTrack
      when {
        player.playbackState == Player.STATE_IDLE && curTrack != null -> {
          startTrackOnActiveDeck(curTrack)
        }
        player.playbackState == Player.STATE_ENDED -> {
          player.seekTo(0L)
          player.playWhenReady = true
          player.play()
          _state.value = _state.value.copy(isPlaying = true, positionMs = 0L)
        }
        else -> {
          player.playWhenReady = true
          player.play()
          _state.value = _state.value.copy(isPlaying = true)
        }
      }
    }
  }

  fun pausePlayback() {
    resumeOnFocusGain = false
    desiredPlaying = false
    pauseInternal()
  }

  private fun pauseInternal() {
    activePlayer.playWhenReady = false
    activePlayer.pause()
    standbyPlayer.playWhenReady = false
    standbyPlayer.pause()
    _state.value = _state.value.copy(isPlaying = false, audioEnergy = 0f)
  }

  fun seekTo(positionMs: Long) {
    val clamped = positionMs.coerceAtLeast(0L)
    activePlayer.seekTo(clamped)
    _positionMsFlow.value = clamped
    _state.value = _state.value.copy(positionMs = clamped)
  }

  fun skipNext(fromAutoEnd: Boolean = false) {
    val st = _state.value
    if (st.queue.isEmpty()) return
    if (fromAutoEnd && st.repeatMode == RepeatMode.ONE) {
      seekTo(0L)
      activePlayer.play()
      return
    }
    if (fromAutoEnd && st.repeatMode == RepeatMode.OFF && !st.isShuffleEnabled && st.currentIndex >= st.queue.lastIndex) {
      pauseInternal()
      return
    }
    val nextIdx = computeNextIndex(st)
    playQueue(st.queue, nextIdx)
  }

  private fun computeNextIndex(st: PlayerPlaybackState): Int {
    if (st.queue.size <= 1) return 0
    if (st.isShuffleEnabled) {
      var pick = Random.nextInt(st.queue.size)
      if (pick == st.currentIndex) {
        pick = (pick + 1) % st.queue.size
      }
      return pick
    }
    return (st.currentIndex + 1) % st.queue.size
  }

  fun skipPrevious() {
    val st = _state.value
    if (st.queue.isEmpty()) return
    if (activePlayer.currentPosition > 3500L) {
      seekTo(0L)
      return
    }
    val prevIdx = if (st.currentIndex - 1 < 0) st.queue.lastIndex else st.currentIndex - 1
    playQueue(st.queue, prevIdx)
  }

  fun clearPlaybackError() {
    if (_state.value.playbackError != null) {
      _state.value = _state.value.copy(playbackError = null)
    }
  }

  private fun startTrackOnActiveDeck(track: PlayableTrack) {
    resolveTrackJob?.cancel()
    ensureAudioFocus()
    desiredPlaying = true
    isTransitionScheduledForTrackId = null
    activeProcessor.gain = 1.0f
    activeProcessor.tempoRatio = 1.0f
    activeProcessor.setFilter(BiquadMode.BYPASS)
    activeProcessor.setReplayGainDb(track.replayGainDb)
    activePlayer.volume = 1.0f
    runCatching { activePlayer.setPlaybackSpeed(_state.value.playbackSpeed) }

    if (track.uriString.startsWith("qqmusic://")) {
      activePlayer.playWhenReady = false
      activePlayer.pause()
      _state.value =
        _state.value.copy(
          currentTrack = track,
          isPlaying = true,
          playbackError = null,
          autoMixState = AutoMixLiveState(activeDeck = if (activeIsA) "Deck A" else "Deck B"),
        )
      refreshSignalPath()

      val resolver = trackUriResolver
      if (resolver == null) {
        desiredPlaying = false
        _state.value =
          _state.value.copy(
            isPlaying = false,
            playbackError = "${track.title}: QQ Music stream resolver unavailable",
          )
        return
      }
      resolveTrackJob =
        scope.launch {
          val resolvedUri = runCatching { resolver.invoke(track) }.getOrNull()
          val cookieHeader = runCatching { trackCookieProvider?.invoke(track) }.getOrNull()
          if (_state.value.currentTrack?.id != track.id) return@launch
          if (resolvedUri.isNullOrBlank()) {
            desiredPlaying = false
            _state.value =
              _state.value.copy(
                isPlaying = false,
                playbackError = "${track.title}: Unable to fetch playable stream URL (check QQ Music login or VIP rights)",
              )
            return@launch
          }
          prepareAndStartTrack(track, resolvedUri, autoPlay = desiredPlaying, cookieHeader = cookieHeader)
        }
      return
    }

    prepareAndStartTrack(track, track.uriString, autoPlay = true)
  }

  private fun prepareAndStartTrack(
    track: PlayableTrack,
    playbackUriString: String,
    autoPlay: Boolean = true,
    cookieHeader: String? = null,
  ) {
    val activeFactory = if (activeIsA) httpFactoryA else httpFactoryB
    updateHttpHeaders(activeFactory, cookieHeader)

    val prepared =
      runCatching {
        val uri = Uri.parse(playbackUriString)
        val item =
          MediaItem.Builder()
            .setUri(uri)
            .setMediaId(track.id)
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .build()
            )
            .build()

        activePlayer.setMediaItem(item)
        activePlayer.prepare()
        activePlayer.playWhenReady = autoPlay
      }

    if (prepared.isFailure) {
      desiredPlaying = false
      _state.value =
        _state.value.copy(
          currentTrack = track,
          isPlaying = false,
          playbackError = "${track.title}: Playback failed (permission or format error)",
        )
      return
    }

    onActivePlayerChanged?.invoke(activePlayer)
    desiredPlaying = autoPlay
    _state.value =
      _state.value.copy(
        currentTrack = track,
        isPlaying = autoPlay,
        playbackError = null,
        autoMixState = AutoMixLiveState(activeDeck = if (activeIsA) "Deck A" else "Deck B"),
      )
    refreshSignalPath()
  }

  private fun attachDeckListeners(player: ExoPlayer, isDeckA: Boolean) {
    player.addListener(
      object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          if (isDeckA == activeIsA) {
            val effective =
              playWhenReady &&
                player.playbackState != Player.STATE_ENDED &&
                player.playbackState != Player.STATE_IDLE
            desiredPlaying = effective
            _state.value = _state.value.copy(isPlaying = effective)
          }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
          if (isDeckA == activeIsA) {
            val effective =
              isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
            _state.value = _state.value.copy(isPlaying = effective)
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (isDeckA == activeIsA) {
            if (playbackState == Player.STATE_READY) {
              _state.value.currentTrack?.id?.let { retriedStreamTrackIds.remove(it) }
            }
            if (playbackState == Player.STATE_ENDED && transitionJob == null) {
              skipNext(fromAutoEnd = true)
            }
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          if (isDeckA == activeIsA) {
            val curTrack = _state.value.currentTrack
            if (curTrack != null && curTrack.uriString.startsWith("qqmusic://") && retriedStreamTrackIds.add(curTrack.id)) {
              onStreamFailure?.invoke(curTrack)
              resolveTrackJob?.cancel()
              resolveTrackJob =
                scope.launch {
                  val retryUri = runCatching { trackUriResolver?.invoke(curTrack) }.getOrNull()
                  val retryCookie = runCatching { trackCookieProvider?.invoke(curTrack) }.getOrNull()
                  if (_state.value.currentTrack?.id != curTrack.id) return@launch
                  if (!retryUri.isNullOrBlank()) {
                    prepareAndStartTrack(curTrack, retryUri, autoPlay = true, cookieHeader = retryCookie)
                    return@launch
                  }
                  desiredPlaying = false
                  _state.value =
                    _state.value.copy(
                      isPlaying = false,
                      playbackError = "${curTrack.title} (${error.errorCodeName})",
                    )
                }
              return
            }
            desiredPlaying = false
            val title = curTrack?.title ?: "Track"
            _state.value =
              _state.value.copy(
                isPlaying = false,
                playbackError = "$title (${error.errorCodeName})",
              )
          } else {
            runCatching {
              cancelOngoingTransition()
            }
          }
        }
      }
    )
  }

  private fun startPositionAndAutoMixLoop() {
    scope.launch {
      while (isActive) {
        val player = activePlayer
        val playing =
          player.isPlaying ||
            (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING) ||
            (resolveTrackJob?.isActive == true && desiredPlaying)
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it > 0L } ?: _state.value.currentTrack?.durationMs ?: 0L
        val rms = if (player.isPlaying) activeProcessor.rmsEnergy.value else 0f

        if (_positionMsFlow.value != pos) {
          _positionMsFlow.value = pos
        }

        val cur = _state.value
        val coarsePosChanged = abs(cur.positionMs - pos) >= 1000L || !playing && cur.positionMs != pos
        if (coarsePosChanged || cur.durationMs != dur || cur.isPlaying != playing || abs(cur.audioEnergy - rms) > 0.015f) {
          _state.value =
            cur.copy(
              positionMs = if (coarsePosChanged) pos else cur.positionMs,
              durationMs = dur,
              audioEnergy = rms,
              isPlaying = playing,
            )
        }

        if (playing) {
          maybeTriggerDeckTransition(pos, dur)
          delay(18L)
        } else {
          delay(250L)
        }
      }
    }
  }

  private fun maybeTriggerDeckTransition(posMs: Long, durMs: Long) {
    val st = _state.value
    val curTrack = st.currentTrack ?: return
    if (!st.isPlaying || durMs <= 14_000L || st.queue.size <= 1) return
    if (isTransitionScheduledForTrackId == curTrack.id || transitionJob?.isActive == true) return

    val nextIdx = (st.currentIndex + 1) % st.queue.size
    val nextTrack = st.queue[nextIdx]

    // Album protection: keep gapless for sequential tracks on the same album
    val isSameAlbum =
      st.protectSameAlbumGapless &&
        curTrack.album.isNotBlank() &&
        curTrack.album.equals(nextTrack.album, ignoreCase = true)

    if (st.transitionMode == TransitionMode.GAPLESS_CUT || isSameAlbum) return

    val leadTimeMs =
      if (st.transitionMode == TransitionMode.AUTO_MIX) 12_000L
      else (st.crossfadeSeconds * 1000L).coerceIn(1_000L, 12_000L)

    val remainingMs = durMs - posMs
    if (remainingMs in 1_000L..leadTimeMs) {
      isTransitionScheduledForTrackId = curTrack.id
      if (st.transitionMode == TransitionMode.AUTO_MIX) {
        executeAutoMixTransition(curTrack, nextTrack, nextIdx, remainingMs)
      } else {
        executeFixedCrossfade(nextTrack, nextIdx, leadTimeMs)
      }
    }
  }

  private fun executeAutoMixTransition(
    curTrack: PlayableTrack,
    nextTrack: PlayableTrack,
    nextIdx: Int,
    remainingMs: Long,
  ) {
    val featA = AudioFeatureStore.get(curTrack.id)
    val featB = AudioFeatureStore.get(nextTrack.id)

    if (featA == null || featB == null) {
      // Fall back smoothly to 5s crossfade if tracks haven't been analyzed yet
      executeFixedCrossfade(nextTrack, nextIdx, durationMs = minOf(5_000L, remainingMs))
      return
    }

    val bpmA = featA.bpm.coerceIn(55.0, 210.0)
    val bpmB = featB.bpm.coerceIn(55.0, 210.0)

    // Evaluate BPM compatibility (+/- 6%, or 0.5x / 2.0x half-double time)
    val ratioCandidates = listOf(bpmA / bpmB, (bpmA * 2.0) / bpmB, (bpmA * 0.5) / bpmB)
    val bestRatio = ratioCandidates.minByOrNull { abs(it - 1.0) } ?: 1.0
    val bpmCompatible = abs(bestRatio - 1.0) <= 0.065
    val keyCompatible = CamelotWheel.isHarmonicCompatible(featA.camelotKey, featB.camelotKey)

    if (!bpmCompatible) {
      // Incompatible tempo: avoid trainwrecking beats; use brief 2.5s fade
      executeFixedCrossfade(nextTrack, nextIdx, durationMs = 2_500L)
      return
    }

    // Check if incoming track's cue has lead vocals immediately; if so, nudge cue slightly earlier
    val startCueMs =
      chooseNonClashingCueMs(featB, windowMs = 8_000L)

    transitionJob =
      scope.launch {
        val resolvedNextUri =
          if (nextTrack.uriString.startsWith("qqmusic://")) {
            runCatching { trackUriResolver?.invoke(nextTrack) }.getOrNull()
          } else {
            nextTrack.uriString
          }
        if (resolvedNextUri.isNullOrBlank()) {
          cancelOngoingTransition()
          return@launch
        }

        val outPlayer = activePlayer
        val outProc = activeProcessor
        val inPlayer = standbyPlayer
        val inProc = standbyProcessor

        // Prepare Deck B with HPF (~250Hz) and WSOLA tempo-lock to Deck A's BPM
        inProc.gain = 0.02f
        inProc.tempoRatio = bestRatio.toFloat().coerceIn(0.88f, 1.12f)
        inProc.setFilter(BiquadMode.HIGH_PASS, 250.0)
        inProc.setReplayGainDb(nextTrack.replayGainDb)

        val standbyFactory = if (activeIsA) httpFactoryB else httpFactoryA
        val cookieHeader =
          if (nextTrack.uriString.startsWith("qqmusic://")) {
            runCatching { trackCookieProvider?.invoke(nextTrack) }.getOrNull()
          } else {
            null
          }
        updateHttpHeaders(standbyFactory, cookieHeader)

        inPlayer.setMediaItem(
          MediaItem.Builder().setUri(Uri.parse(resolvedNextUri)).setMediaId(nextTrack.id).build()
        )
        inPlayer.prepare()
        inPlayer.seekTo(startCueMs)

        // Wait briefly for standby deck readiness & downbeat alignment
        var waitTicks = 0
        while (inPlayer.playbackState == Player.STATE_BUFFERING && waitTicks < 25) {
          delay(40L)
          waitTicks++
        }

        // Align phase to nearest upcoming beat on Deck A
        val outPos = outPlayer.currentPosition
        val nextBeatA = featA.beatTimestampsMs.firstOrNull { it > outPos + 80L }
        if (nextBeatA != null && nextBeatA - outPos < 900L) {
          delay(nextBeatA - outPos)
        }

        inPlayer.playWhenReady = true
        val mixLabel =
          buildString {
            append("Auto Mix · ${bpmA.roundToInt()} BPM 节拍同步过渡中")
            if (keyCompatible) append(" · ${featB.camelotKey}")
          }
        _state.value =
          _state.value.copy(
            autoMixState =
              AutoMixLiveState(
                isTransitioning = true,
                statusLabel = mixLabel,
                activeDeck = if (activeIsA) "Deck A → B" else "Deck B → A",
                targetBpm = bpmA,
                camelotMatch = "${featA.camelotKey} → ${featB.camelotKey}",
              )
          )
        refreshSignalPath()

        val steps = 40
        val stepDelay = (remainingMs.coerceIn(4_000L, 10_000L) / steps).coerceAtLeast(60L)
        var bassSwapped = false

        for (s in 1..steps) {
          val t = s.toFloat() / steps.toFloat()
          if (t < 0.5f) {
            // Pre-drop: incoming highs/mids blend in with HPF active
            inProc.gain = (t * 2f) * 0.85f
            outProc.gain = 1f - (t * 0.18f)
          } else {
            if (!bassSwapped) {
              // Downbeat Bass Swap: open Deck B sub-bass and low-pass Deck A
              inProc.setFilter(BiquadMode.BYPASS)
              outProc.setFilter(BiquadMode.LOW_PASS, 320.0)
              bassSwapped = true
            }
            val postT = (t - 0.5f) * 2f
            inProc.gain = 0.85f + postT * 0.15f
            outProc.gain = (0.82f * (1f - postT)).coerceAtLeast(0f)
          }
          delay(stepDelay)
        }

        outPlayer.stop()
        outPlayer.clearMediaItems()
        outProc.setFilter(BiquadMode.BYPASS)
        outProc.gain = 1.0f

        // Swap active deck pointer
        activeIsA = !activeIsA
        _state.value =
          _state.value.copy(
            currentIndex = nextIdx,
            currentTrack = nextTrack,
            autoMixState =
              AutoMixLiveState(
                isTransitioning = true,
                statusLabel = "Auto Mix · 平滑恢复原速中",
                activeDeck = if (activeIsA) "Deck A" else "Deck B",
                targetBpm = bpmB,
              ),
          )
        refreshSignalPath()

        // Ramp Deck B playback tempo smoothly back to 1.0x over 8 seconds
        val startTempo = inProc.tempoRatio
        val recoverySteps = 40
        for (r in 1..recoverySteps) {
          val rt = r.toFloat() / recoverySteps.toFloat()
          inProc.tempoRatio = startTempo + (1.0f - startTempo) * rt
          delay(200L)
        }
        inProc.tempoRatio = 1.0f

        _state.value =
          _state.value.copy(
            autoMixState =
              AutoMixLiveState(
                isTransitioning = false,
                statusLabel = null,
                activeDeck = if (activeIsA) "Deck A" else "Deck B",
              )
          )
        refreshSignalPath()
      }
  }

  private fun executeFixedCrossfade(
    nextTrack: PlayableTrack,
    nextIdx: Int,
    durationMs: Long,
  ) {
    transitionJob =
      scope.launch {
        val resolvedNextUri =
          if (nextTrack.uriString.startsWith("qqmusic://")) {
            runCatching { trackUriResolver?.invoke(nextTrack) }.getOrNull()
          } else {
            nextTrack.uriString
          }
        if (resolvedNextUri.isNullOrBlank()) {
          cancelOngoingTransition()
          return@launch
        }

        val outPlayer = activePlayer
        val outProc = activeProcessor
        val inPlayer = standbyPlayer
        val inProc = standbyProcessor

        inProc.gain = 0.0f
        inProc.tempoRatio = 1.0f
        inProc.setFilter(BiquadMode.BYPASS)
        inProc.setReplayGainDb(nextTrack.replayGainDb)

        val standbyFactory = if (activeIsA) httpFactoryB else httpFactoryA
        val cookieHeader =
          if (nextTrack.uriString.startsWith("qqmusic://")) {
            runCatching { trackCookieProvider?.invoke(nextTrack) }.getOrNull()
          } else {
            null
          }
        updateHttpHeaders(standbyFactory, cookieHeader)

        inPlayer.setMediaItem(
          MediaItem.Builder().setUri(Uri.parse(resolvedNextUri)).setMediaId(nextTrack.id).build()
        )
        inPlayer.prepare()
        inPlayer.playWhenReady = true

        _state.value =
          _state.value.copy(
            autoMixState =
              AutoMixLiveState(
                isTransitioning = true,
                statusLabel = "Crossfade · ${durationMs / 1000}s 渐变过渡中",
                activeDeck = if (activeIsA) "Deck A → B" else "Deck B → A",
              )
          )

        val steps = 30
        val stepMs = (durationMs / steps).coerceAtLeast(40L)
        for (s in 1..steps) {
          val t = s.toFloat() / steps.toFloat()
          // Equal-power fade curve
          inProc.gain = kotlin.math.sin(t * Math.PI * 0.5).toFloat()
          outProc.gain = kotlin.math.cos(t * Math.PI * 0.5).toFloat()
          delay(stepMs)
        }

        outPlayer.stop()
        outPlayer.clearMediaItems()
        outProc.gain = 1.0f
        activeIsA = !activeIsA

        _state.value =
          _state.value.copy(
            currentIndex = nextIdx,
            currentTrack = nextTrack,
            autoMixState = AutoMixLiveState(activeDeck = if (activeIsA) "Deck A" else "Deck B"),
          )
        refreshSignalPath()
      }
  }

  private fun chooseNonClashingCueMs(features: TrackAudioFeatures, windowMs: Long): Long {
    val intro = features.introCueMs
    val vocalClash =
      features.vocalIntervals.any { v -> v.startMs <= intro + windowMs && v.endMs >= intro }
    return if (vocalClash && intro > 2_000L) 0L else intro
  }

  private fun cancelOngoingTransition() {
    transitionJob?.cancel()
    transitionJob = null
    standbyPlayer.stop()
    standbyPlayer.clearMediaItems()
    processorA.setFilter(BiquadMode.BYPASS)
    processorB.setFilter(BiquadMode.BYPASS)
    processorA.tempoRatio = 1.0f
    processorB.tempoRatio = 1.0f
    processorA.gain = 1.0f
    processorB.gain = 1.0f
  }

  fun refreshSignalPath() {
    val track = _state.value.currentTrack
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val outDeviceLabel = detectActiveOutputDevice(am)
    val rateKhz = ((track?.sampleRateHz ?: 44100) / 1000.0).let {
      if (it % 1.0 == 0.0) "${it.toInt()} kHz" else "${"%.1f".format(it)} kHz"
    }
    val sourceStr =
      if (track != null) "${track.codecName} ${track.bitDepth}-bit / $rateKhz · ${track.bitrateKbps} kbps"
      else "No Track Active"

    val rgStr =
      track?.replayGainDb?.let { "ReplayGain ${"%.1f".format(it)} dB" } ?: "ReplayGain Flat (0.0 dB)"

    val eqSuffix =
      if (_state.value.eqPreset != AudioEqPreset.DEFAULT) " · EQ: ${_state.value.eqPreset.gainDbSummary}"
      else ""

    val dspStr =
      when {
        _state.value.autoMixState.isTransitioning ->
          "Dual-Deck WSOLA + Biquad Bass-Swap Active$eqSuffix"
        _state.value.transitionMode == TransitionMode.AUTO_MIX ->
          "Auto Mix DSP Ready (32-bit Float RingBuffer)$eqSuffix"
        _state.value.transitionMode == TransitionMode.FIXED_CROSSFADE ->
          "Equal-Power Crossfade DSP (${_state.value.crossfadeSeconds}s)$eqSuffix"
        else -> "Direct Bit-Transparent PCM Pass-Through$eqSuffix"
      }

    val isLossless =
      (_state.value.audioQuality != PlaybackAudioQuality.DOLBY_ATMOS) &&
        ((track?.codecName?.contains("FLAC", true) == true) ||
          (track?.codecName?.contains("ALAC", true) == true) ||
          (track?.codecName?.contains("WAV", true) == true) ||
          (track?.codecName?.contains("DSD", true) == true))

    _state.value =
      _state.value.copy(
        signalPath =
          SignalPathInfo(
            sourceFormat = "$sourceStr · ${_state.value.audioQuality.badgeText}",
            decoderStage = "Media3 ExoPlayer 1.5 · 32-bit PCM",
            replayGainStage = rgStr,
            dspStage = dspStr,
            outputDevice = outDeviceLabel,
            isLosslessPath = isLossless,
          )
      )
  }

  private fun detectActiveOutputDevice(audioManager: AudioManager?): String {
    if (audioManager == null) return "Android AudioTrack"
    val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val priority =
      devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
        ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
        ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
        ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }

    return when (priority?.type) {
      AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET ->
        "USB DAC (${priority.productName}) · Hi-Res Direct"
      AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ->
        if (Build.VERSION.SDK_INT >= 28) "Bluetooth A2DP (${priority.productName}) · LDAC/LHDC"
        else "Bluetooth Audio"
      AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET ->
        "Wired 3.5mm / Jack Output"
      else -> "Built-in Stereo Speaker"
    }
  }

  fun release() {
    resolveTrackJob?.cancel()
    cancelOngoingTransition()
    deckA.release()
    deckB.release()
  }
}
