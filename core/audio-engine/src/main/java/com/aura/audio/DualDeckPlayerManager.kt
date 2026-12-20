package com.aura.audio

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Log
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
import kotlinx.coroutines.CancellationException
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
  val mixStretch: Int = 4,
  val mixMin: Int = 3,
  val mixMax: Int = 12,
  val nextMixPlan: AutoMixPlan? = null,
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
  private var pendingSeekTargetMs: Long = -1L
  private var pendingSeekSetElapsedMs: Long = 0L

  var onActivePlayerChanged: ((ExoPlayer) -> Unit)? = null
  var trackUriResolver: (suspend (PlayableTrack) -> String?)? = null
  var trackCookieProvider: (suspend (PlayableTrack) -> String?)? = null
  var onStreamFailure: ((PlayableTrack) -> Unit)? = null

  private val _state = MutableStateFlow(PlayerPlaybackState())
  val state: StateFlow<PlayerPlaybackState> = _state.asStateFlow()

  // High-frequency (~50-60fps) clock updated independently so main UI tree never recomposes 60x/sec
  @Volatile private var lyricClock = MediaTimeAnchor()
  val liveMediaTimeMs: Long get() = lyricClock.positionAt(android.os.SystemClock.elapsedRealtime())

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
    if (mode != _state.value.transitionMode) abortPendingMix()
    _state.value = _state.value.copy(transitionMode = mode)
    refreshSignalPath()
  }

  fun setMixLimits(stretch: Int, min: Int, max: Int) {
    if (_state.value.mixStretch!=stretch || _state.value.mixMin!=min || _state.value.mixMax!=max) abortPendingMix()
    _state.value = _state.value.copy(mixStretch=stretch.coerceIn(0,4),mixMin=min.coerceIn(3,12),mixMax=max.coerceIn(min.coerceIn(3,12),12))
  }

  fun setCrossfadeSeconds(seconds: Int) {
    _state.value = _state.value.copy(crossfadeSeconds = seconds.coerceIn(1, 12))
  }

  fun setProtectSameAlbumGapless(enabled: Boolean) {
    _state.value = _state.value.copy(protectSameAlbumGapless = enabled)
  }

  private val backStack = PreviousTrackNavigator()

  fun toggleShuffle() {
    backStack.clear()
    abortPendingMix()
    _state.value = _state.value.copy(isShuffleEnabled = !_state.value.isShuffleEnabled)
  }

  fun cycleRepeatMode() {
    abortPendingMix()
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
    abortPendingMix()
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

  fun enqueue(track: PlayableTrack, next: Boolean) {
    abortPendingMix()
    val st = _state.value
    val index = if (next) (st.currentIndex + 1).coerceIn(0, st.queue.size) else st.queue.size
    _state.value = st.copy(queue = st.queue.toMutableList().apply { add(index, track) })
  }

  fun playQueue(tracks: List<PlayableTrack>, startIndex: Int = 0) {
    backStack.clear()
    startQueueItem(tracks,startIndex)
  }

  private fun startQueueItem(tracks: List<PlayableTrack>, startIndex: Int) {
    if (tracks.isEmpty()) return
    pendingSeekTargetMs = -1L
    val idx = startIndex.coerceIn(tracks.indices)
    cancelOngoingTransition()
    retriedStreamTrackIds.clear()

    val track = tracks[idx]
    lyricClock = MediaTimeAnchor()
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
    abortPendingMix()
    activePlayer.playWhenReady = false
    activePlayer.pause()
    standbyPlayer.playWhenReady = false
    standbyPlayer.pause()
    _state.value = _state.value.copy(isPlaying = false, audioEnergy = 0f)
  }

  fun seekTo(positionMs: Long) {
    abortPendingMix()
    val clamped = positionMs.coerceAtLeast(0L)
    pendingSeekTargetMs = clamped
    pendingSeekSetElapsedMs = android.os.SystemClock.elapsedRealtime()
    activePlayer.seekTo(clamped)
    lyricClock = MediaTimeAnchor(positionMs=clamped)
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
    if (st.isShuffleEnabled && nextIdx != st.currentIndex) st.currentTrack?.let { backStack.record(st.currentIndex,it.id) }
    startQueueItem(st.queue, nextIdx)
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
    val index = backStack.previous(st.queue,st.currentIndex,st.isShuffleEnabled) ?: return
    startQueueItem(st.queue,index)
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
            lyricClock = MediaTimeAnchor(player.currentPosition,android.os.SystemClock.elapsedRealtime(),player.playbackParameters.speed,isPlaying,player.duration)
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
            if (playbackState == Player.STATE_ENDED && transitionJob?.isActive != true) {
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
        val rawPos = player.currentPosition.coerceAtLeast(0L)
        val pendingTarget = pendingSeekTargetMs
        val pos =
          if (pendingTarget >= 0L) {
            val ageMs = android.os.SystemClock.elapsedRealtime() - pendingSeekSetElapsedMs
            if (abs(rawPos - pendingTarget) <= 350L || ageMs > 450L) {
              pendingSeekTargetMs = -1L
              rawPos
            } else {
              pendingTarget
            }
          } else {
            rawPos
          }
        val dur = player.duration.takeIf { it > 0L } ?: _state.value.currentTrack?.durationMs ?: 0L
        val rms = if (player.isPlaying) activeProcessor.rmsEnergy.value else 0f

        lyricClock = MediaTimeAnchor(pos,android.os.SystemClock.elapsedRealtime(),player.playbackParameters.speed,player.isPlaying && pendingSeekTargetMs<0,dur)
        if (_positionMsFlow.value != pos) {
          _positionMsFlow.value = pos
        }

        val cur = _state.value
        val coarsePosChanged = abs(cur.positionMs - pos) >= 1000L || (!playing && cur.positionMs != pos)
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

  private val renderLane = Dispatchers.IO.limitedParallelism(1)
  private var powerCheckedAt = -10_000L
  private var powerLimited = false
  private var renderJob: Job? = null
  private var rendered: StereoOverlap.Clip? = null
  private var renderKey: List<Any>? = null
  private var deferMixForSleep = false
  fun deferTransitionForSleep(value:Boolean) { deferMixForSleep=value; if(value) abortPendingMix() }

  private fun discardRender() {
    renderJob?.cancel(); renderJob=null; renderKey=null
    rendered?.file?.delete(); rendered=null
  }
  private fun preRender(a:PlayableTrack,b:PlayableTrack,plan:AutoMixPlan) {
    val key=listOf(a.id,b.id,plan)
    if(renderKey==key) return
    discardRender(); renderKey=key
    renderJob=scope.launch {
      var output:StereoOverlap.Clip?=null
      try {
        kotlinx.coroutines.withContext(renderLane) { output=StereoOverlap.render(context,a,b,plan) }
        val clip=output ?: return@launch
        if(renderKey!=key || _state.value.currentTrack?.id!=a.id) return@launch
        standbyProcessor.tempoRatio=1f; standbyProcessor.gain=1f; standbyProcessor.setFilter(BiquadMode.BYPASS)
        standbyProcessor.setReplayGainDb(null); standbyPlayer.playWhenReady=false
        standbyPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(clip.file))); standbyPlayer.prepare()
        rendered=clip; output=null
      } catch(cancel:CancellationException) { throw cancel } catch(e:Exception) { Log.w("AuraAutoMix","Render unavailable",e) }
      finally { output?.file?.delete() }
    }
  }

  /** B plays the prepared overlap while A prepares the incoming original, muted. No third player. */
  private fun playOverlap(clip:StereoOverlap.Clip,next:PlayableTrack,index:Int) {
    val bridge=standbyPlayer; val original=activePlayer; val plan=clip.plan
    transitionJob=scope.launch {
      try {
        val late=(original.currentPosition-clip.startMs).coerceIn(0L,250L)
        if(late>35) bridge.seekTo(late)
        standbyProcessor.gain=0f; bridge.play()
        val deadline=android.os.SystemClock.elapsedRealtime()+350
        while(!bridge.isPlaying && android.os.SystemClock.elapsedRealtime()<deadline) delay(10)
        if(!bridge.isPlaying) { bridge.stop(); return@launch }
        standbyProcessor.gain=1f; activeProcessor.gain=0f
        val cue=plan.incomingCueMs
        original.setMediaItem(MediaItem.Builder().setUri(Uri.parse(next.uriString)).setMediaId(next.id).build(),cue+(bridge.currentPosition*plan.tempoRatio).toLong())
        activeProcessor.setReplayGainDb(next.replayGainDb); original.setPlaybackSpeed(plan.tempoRatio); original.prepare(); original.play()
        _state.value=_state.value.copy(currentTrack=next,currentIndex=index,nextMixPlan=null,autoMixState=AutoMixLiveState(isTransitioning=true,statusLabel=plan.statusLabel))
        val timeout=android.os.SystemClock.elapsedRealtime()+plan.durationMs+500
        var lastSeek=0L
        while(bridge.playbackState!=Player.STATE_ENDED && android.os.SystemClock.elapsedRealtime()<timeout) {
          val pos=bridge.currentPosition; val expected=cue+(pos*plan.tempoRatio).toLong(); val error=expected-original.currentPosition
          if(original.playbackState==Player.STATE_READY) {
            if(abs(error)>100 && pos-lastSeek>450 && pos<plan.durationMs-350) { original.seekTo(expected); lastSeek=pos }
            else original.setPlaybackSpeed((plan.tempoRatio+(error*.00006).coerceIn(-.008,.008).toFloat()).coerceIn(.96f,1.04f))
            val handoff=((pos-plan.durationMs+120)/120f).coerceIn(0f,1f)
            activeProcessor.gain=handoff; standbyProcessor.gain=1f-handoff
          }; delay(25)
        }
      } catch(cancel:CancellationException) { throw cancel } catch(e:Exception) { Log.w("AuraAutoMix","Bridge failed",e) }
      finally {
        // Cleanup on explicit abort happens synchronously before another deck can be assigned.
        if(isActive) { bridge.stop(); bridge.clearMediaItems(); activeProcessor.gain=1f; standbyProcessor.gain=1f
          original.setPlaybackSpeed(_state.value.playbackSpeed); discardRender(); _state.value=_state.value.copy(autoMixState=AutoMixLiveState()); refreshSignalPath() }
      }
    }
  }

  private var lastPlanCheck = 0L
  private fun maybeTriggerDeckTransition(posMs: Long, durMs: Long) {
    runCatching {
      val st = _state.value
      val curTrack = st.currentTrack ?: return
      if (deferMixForSleep || !st.isPlaying || st.isShuffleEnabled || durMs <= 14_000L || st.queue.size <= 1) return
      if (st.repeatMode == RepeatMode.ONE) return
      if (st.repeatMode == RepeatMode.OFF && !st.isShuffleEnabled && st.currentIndex >= st.queue.lastIndex) return
      if (isTransitionScheduledForTrackId == curTrack.id || transitionJob?.isActive == true) return

      val nextIdx = (st.currentIndex + 1) % st.queue.size
      val nextTrack = st.queue[nextIdx]

      val remainingMs = durMs - posMs
      if (remainingMs < 1_000L) return

      if (st.transitionMode != TransitionMode.AUTO_MIX) {
        val isSameAlbum =
          st.protectSameAlbumGapless &&
            curTrack.album.isNotBlank() &&
            curTrack.album.equals(nextTrack.album, ignoreCase = true) && curTrack.albumArtist.equals(nextTrack.albumArtist, ignoreCase=true)
        if (st.transitionMode == TransitionMode.GAPLESS_CUT || isSameAlbum) return
        val leadTimeMs = (st.crossfadeSeconds * 1000L).coerceIn(1_000L, 12_000L)
        if (remainingMs <= leadTimeMs) {
          isTransitionScheduledForTrackId = curTrack.id
          executeFixedCrossfade(nextTrack, nextIdx, leadTimeMs)
        }
        return
      }

      val now = android.os.SystemClock.elapsedRealtime()
      val checkIntervalMs = if (remainingMs > 14_000L) 2_000L else 40L
      if (now - lastPlanCheck < checkIntervalMs) return
      lastPlanCheck = now
      if (now-powerCheckedAt >= 2000L) { powerLimited=com.aura.automix.LibraryAnalysisScheduler.conservePower(context); powerCheckedAt=now }
      val economy=powerLimited
      val previewPlan = AutoMixPlanner.plan(curTrack,nextTrack,AudioFeatureStore.get(curTrack.id),AudioFeatureStore.get(nextTrack.id),
        st.transitionMode,st.crossfadeSeconds,st.protectSameAlbumGapless,durMs,st.mixStretch,st.mixMin,st.mixMax,
        economy)
      if (!economy && remainingMs in (previewPlan.durationMs+1500)..30_000L && st.playbackSpeed==1f &&
        previewPlan.strategy!=AutoMixTransitionStrategy.GAPLESS && listOf(curTrack,nextTrack).all { Uri.parse(it.uriString).scheme in listOf("file","content") }) preRender(curTrack,nextTrack,previewPlan)
      if (previewPlan != st.nextMixPlan) _state.value = st.copy(nextMixPlan=previewPlan)
      if (previewPlan.strategy != AutoMixTransitionStrategy.GAPLESS && remainingMs <= previewPlan.durationMs) {
        isTransitionScheduledForTrackId = curTrack.id
        val clip=rendered
        if (!economy && clip!=null && clip.from==curTrack.id && clip.to==nextTrack.id && clip.plan==previewPlan &&
          abs(clip.startMs-posMs)<250 && standbyPlayer.playbackState==Player.STATE_READY) playOverlap(clip,nextTrack,nextIdx)
        else {
          discardRender()
          val fallback=previewPlan.copy(strategy=AutoMixTransitionStrategy.SHORT_CROSSFADE,incomingCueMs=0,tempoRatio=1f,
            statusLabel="T3 · Equal-power",downgradeReason=previewPlan.downgradeReason ?: "Render unavailable")
          _state.value=_state.value.copy(nextMixPlan=fallback)
          executeCrossfadeWithPlan(nextTrack,nextIdx,fallback)
        }
      }
    }.onFailure { err ->
      runCatching { Log.w("AuraAutoMix", "maybeTriggerDeckTransition error guarded: ${err.message}") }
    }
  }

  private suspend fun prepareStandbyDeckMuted(
    nextTrack: PlayableTrack,
    cueMs: Long,
    tempoRatio: Float,
    enableIncomingHpf: Boolean,
  ): Pair<ExoPlayer, AutoMixAudioProcessor>? {
    val resolvedNextUri =
      if (nextTrack.uriString.startsWith("qqmusic://")) {
        runCatching { trackUriResolver?.invoke(nextTrack) }.getOrNull()
      } else {
        nextTrack.uriString
      }
    if (resolvedNextUri.isNullOrBlank()) {
      runCatching { Log.w("AuraAutoMix", "Failed to resolve next URI for standby preload: ${nextTrack.title}") }
      return null
    }

    val inPlayer = standbyPlayer
    val inProc = standbyProcessor
    inProc.gain = 0.0f
    inProc.tempoRatio = tempoRatio.coerceIn(0.82f, 1.22f)
    if (enableIncomingHpf) {
      inProc.setFilter(BiquadMode.HIGH_PASS, 250.0)
    } else {
      inProc.setFilter(BiquadMode.BYPASS)
    }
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
    if (cueMs > 0L) {
      inPlayer.seekTo(cueMs.coerceAtLeast(0L))
    }

    var waitTicks = 0
    while (inPlayer.playbackState == Player.STATE_BUFFERING && waitTicks < 25) {
      delay(40L)
      waitTicks++
    }
    return if (inPlayer.playbackState == Player.STATE_READY) inPlayer to inProc else null
  }

  private fun executeCrossfadeWithPlan(
    nextTrack: PlayableTrack,
    nextIdx: Int,
    plan: AutoMixPlan,
  ) {
    transitionJob =
      scope.launch {
        try {
          val prepared =
            prepareStandbyDeckMuted(
              nextTrack = nextTrack,
              cueMs = plan.incomingCueMs,
              tempoRatio = 1.0f,
              enableIncomingHpf = false,
            )
          if (prepared == null) {
            cancelOngoingTransition()
            return@launch
          }

          val outPlayer = activePlayer
          val outProc = activeProcessor
          val (inPlayer, inProc) = prepared

          inPlayer.playWhenReady = true
          _state.value =
            _state.value.copy(
              autoMixState =
                AutoMixLiveState(
                  isTransitioning = true,
                  statusLabel = plan.statusLabel,
                  activeDeck = if (activeIsA) "Deck A → B" else "Deck B → A",
                )
            )
          refreshSignalPath()

          // Elapsed-time envelope: scheduler jitter no longer extends a fade and
          // 2x playback does not leave the next song muted after the outgoing EOF.
          val mediaLeft = (outPlayer.duration-outPlayer.currentPosition).takeIf { outPlayer.duration>0 } ?: plan.durationMs
          val fadeMs = (minOf(plan.durationMs,mediaLeft.coerceAtLeast(0L)) / outPlayer.playbackParameters.speed.coerceAtLeast(.1f)).toLong()
          val began = android.os.SystemClock.elapsedRealtime()
          while (true) {
            val elapsed = android.os.SystemClock.elapsedRealtime()-began
            val t = if(fadeMs<=0) 1.0 else (elapsed.toDouble()/fadeMs).coerceIn(0.0,1.0)
            inProc.gain = kotlin.math.sin(t * Math.PI * .5).toFloat()
            outProc.gain = kotlin.math.cos(t * Math.PI * .5).toFloat()
            if(t>=1.0) break
            delay(minOf(20L,(fadeMs-elapsed).coerceAtLeast(1)))
          }

          outPlayer.stop()
          outPlayer.clearMediaItems()
          outProc.gain = 1.0f
          activeIsA = !activeIsA
          onActivePlayerChanged?.invoke(activePlayer)

          _state.value =
            _state.value.copy(
              currentIndex = nextIdx,
              currentTrack = nextTrack,
              autoMixState =
                AutoMixLiveState(
                  isTransitioning = false,
                  statusLabel = plan.downgradeReason,
                  activeDeck = if (activeIsA) "Deck A" else "Deck B",
                ),
            )
          refreshSignalPath()
          if (plan.downgradeReason != null) {
            delay(2_400L)
            if (_state.value.autoMixState.statusLabel == plan.downgradeReason && !_state.value.autoMixState.isTransitioning) {
              _state.value =
                _state.value.copy(
                  autoMixState = _state.value.autoMixState.copy(statusLabel = null),
                )
            }
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          runCatching { Log.e("AuraAutoMix", "Crossfade failed, canceling cleanly: ${t.message}", t) }
          cancelOngoingTransition()
        }
      }
  }

  private fun executeFixedCrossfade(
    nextTrack: PlayableTrack,
    nextIdx: Int,
    durationMs: Long,
  ) {
    val safeDur = durationMs.coerceIn(800L, 12_000L)
    executeCrossfadeWithPlan(
      nextTrack = nextTrack,
      nextIdx = nextIdx,
      plan =
        AutoMixPlan(
          strategy = AutoMixTransitionStrategy.FIXED_CROSSFADE,
          durationMs = safeDur,
          statusLabel = "Crossfade · ${(safeDur / 1000L).coerceAtLeast(1L)}s 渐变过渡中",
        ),
    )
  }

  private fun abortPendingMix() {
    if (renderKey!=null && transitionJob?.isActive!=true) { standbyPlayer.stop(); standbyPlayer.clearMediaItems() }; discardRender()
    if (transitionJob?.isActive == true) cancelOngoingTransition()
    isTransitionScheduledForTrackId = null
    lastPlanCheck = 0L
    _state.value = _state.value.copy(nextMixPlan=null, autoMixState=AutoMixLiveState())
  }

  private fun cancelOngoingTransition() {
    discardRender()
    runCatching { activePlayer.setPlaybackSpeed(_state.value.playbackSpeed) }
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
