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

enum class AutoMixTransitionStrategy {
  PHRASE_BEAT_MATCH,
  FILTERED_FADE,
  BEAT_CUT,
  SHORT_CROSSFADE,
  FIXED_CROSSFADE,
  GAPLESS,
}

data class AutoMixPlan(
  val strategy: AutoMixTransitionStrategy,
  val durationMs: Long,
  val incomingCueMs: Long = 0L,
  val tempoRatio: Float = 1.0f,
  val targetBpm: Double? = null,
  val keyCompatible: Boolean = true,
  val camelotLabel: String? = null,
  val statusLabel: String,
  val downgradeReason: String? = null,
)

object AutoMixPlanner {
  fun chooseDownbeatCueMs(features: TrackAudioFeatures?, windowMs: Long = 8_000L): Long {
    if (features == null) return 0L
    val intro = chooseNonClashingCueMs(features, windowMs)
    val beats = features.beatTimestampsMs
    val downbeats = features.downbeatIndices
    if (beats.isEmpty() || downbeats.isEmpty()) return intro.coerceAtLeast(0L)
    val nearestDownbeatMs =
      downbeats
        .mapNotNull { idx -> beats.getOrNull(idx) }
        .filter { it in 0L..16_000L }
        .minByOrNull { abs(it - intro) }
    return (nearestDownbeatMs ?: intro).coerceAtLeast(0L)
  }

  fun chooseNonClashingCueMs(features: TrackAudioFeatures, windowMs: Long): Long {
    val intro = features.introCueMs.coerceAtLeast(0L)
    val vocalClash =
      features.vocalIntervals.any { v -> v.startMs <= intro + windowMs && v.endMs >= intro }
    return if (vocalClash && intro > 2_000L) 0L else intro
  }

  fun plan(
    curTrack: PlayableTrack,
    nextTrack: PlayableTrack,
    featA: TrackAudioFeatures?,
    featB: TrackAudioFeatures?,
    transitionMode: TransitionMode,
    crossfadeSeconds: Int,
    protectSameAlbumGapless: Boolean,
    remainingMs: Long,
  ): AutoMixPlan {
    val safeRemaining = remainingMs.coerceAtLeast(800L)
    val isSameAlbum =
      protectSameAlbumGapless &&
        curTrack.album.isNotBlank() &&
        curTrack.album.equals(nextTrack.album, ignoreCase = true)

    if (isSameAlbum || transitionMode == TransitionMode.GAPLESS_CUT) {
      val reason = if (isSameAlbum) "同专辑连播保护，已保持无缝直切" else null
      return AutoMixPlan(
        strategy = AutoMixTransitionStrategy.GAPLESS,
        durationMs = 0L,
        statusLabel = reason ?: "无缝直切 (Gapless)",
        downgradeReason = reason,
      )
    }

    if (transitionMode == TransitionMode.FIXED_CROSSFADE) {
      val dur = (crossfadeSeconds * 1000L).coerceIn(1_000L, 12_000L).coerceAtMost(safeRemaining)
      return AutoMixPlan(
        strategy = AutoMixTransitionStrategy.FIXED_CROSSFADE,
        durationMs = dur,
        statusLabel = "Crossfade · ${(dur / 1000L).coerceAtLeast(1L)}s 渐变过渡中",
      )
    }

    val validA = featA != null && featA.hasReliableBpm && featA.bpm in 50.0..215.0
    val validB = featB != null && featB.hasReliableBpm && featB.bpm in 50.0..215.0

    if (featA == null || featB == null || !validA || !validB) {
      val reason =
        when {
          !validA && !validB -> "未找到当前与下一首 BPM，已降级为淡入淡出"
          !validA -> "未找到当前曲目 BPM，已降级为淡入淡出"
          else -> "未找到下一首 BPM，已降级为滤波淡出"
        }
      return if (validA && featA != null && featA.beatTimestampsMs.size >= 4) {
        AutoMixPlan(
          strategy = AutoMixTransitionStrategy.FILTERED_FADE,
          durationMs = minOf(safeRemaining, 3_500L).coerceAtLeast(1_000L),
          incomingCueMs = 0L,
          statusLabel = reason,
          downgradeReason = reason,
        )
      } else {
        AutoMixPlan(
          strategy = AutoMixTransitionStrategy.SHORT_CROSSFADE,
          durationMs = minOf(safeRemaining, 2_500L).coerceAtLeast(800L),
          incomingCueMs = 0L,
          statusLabel = if (!validA && !validB) "未找到 BPM，已降级为淡入淡出" else reason,
          downgradeReason = reason,
        )
      }
    }

    val a = featA
    val b = featB
    val bpmA = a.bpm.coerceIn(55.0, 210.0)
    val bpmB = b.bpm.coerceIn(55.0, 210.0)
    val ratioCandidates = listOf(bpmA / bpmB, (bpmA * 2.0) / bpmB, (bpmA * 0.5) / bpmB)
    val bestRatio = ratioCandidates.minByOrNull { abs(it - 1.0) } ?: 1.0
    val bpmDiff = abs(bestRatio - 1.0)
    val keyCompatible = CamelotWheel.isHarmonicCompatible(a.camelotKey, b.camelotKey)
    val camelotStr = "${a.camelotKey} → ${b.camelotKey}"
    val hasBeatGrids = a.beatTimestampsMs.size >= 4 && b.beatTimestampsMs.size >= 4

    // Priority 1: Phrase-aligned beat-matched mix
    if (bpmDiff <= 0.065 && hasBeatGrids) {
      val cueMs = chooseDownbeatCueMs(b, windowMs = 8_000L)
      val mixLabel =
        buildString {
          append("Auto Mix · 乐句节拍同步 ${bpmA.roundToInt()} BPM")
          if (keyCompatible) append(" · ${b.camelotKey}")
        }
      return AutoMixPlan(
        strategy = AutoMixTransitionStrategy.PHRASE_BEAT_MATCH,
        durationMs = safeRemaining.coerceIn(4_000L, 10_000L),
        incomingCueMs = cueMs,
        tempoRatio = bestRatio.toFloat().coerceIn(0.935f, 1.065f),
        targetBpm = bpmA,
        keyCompatible = keyCompatible,
        camelotLabel = camelotStr,
        statusLabel = mixLabel,
      )
    }

    // Priority 2: Filtered fade-out (when BPM delta is moderate or beat grid is partial)
    if (bpmDiff <= 0.14) {
      val reason =
        if (!hasBeatGrids) {
          "缺少完整节拍网格，已降级为滤波淡出"
        } else {
          "BPM 差值 (${bpmA.roundToInt()}→${bpmB.roundToInt()}) 过大，已降级为滤波淡出"
        }
      return AutoMixPlan(
        strategy = AutoMixTransitionStrategy.FILTERED_FADE,
        durationMs = minOf(safeRemaining, 4_500L).coerceAtLeast(2_000L),
        incomingCueMs = chooseNonClashingCueMs(b, windowMs = 6_000L),
        tempoRatio = 1.0f,
        targetBpm = bpmB,
        keyCompatible = keyCompatible,
        camelotLabel = camelotStr,
        statusLabel = reason,
        downgradeReason = reason,
      )
    }

    // Priority 3: Beat-aligned cut (when BPMs differ widely but both tracks have reliable beat grids)
    if (hasBeatGrids) {
      val reason = "BPM 跨度过大 (${bpmA.roundToInt()}→${bpmB.roundToInt()})，已降级为节拍对齐切换"
      return AutoMixPlan(
        strategy = AutoMixTransitionStrategy.BEAT_CUT,
        durationMs = 360L,
        incomingCueMs = chooseDownbeatCueMs(b, windowMs = 4_000L),
        tempoRatio = 1.0f,
        targetBpm = bpmB,
        keyCompatible = keyCompatible,
        camelotLabel = camelotStr,
        statusLabel = reason,
        downgradeReason = reason,
      )
    }

    // Priority 4: Short crossfade
    val reason = "BPM 跨度过大且无节拍网格，已降级为淡入淡出"
    return AutoMixPlan(
      strategy = AutoMixTransitionStrategy.SHORT_CROSSFADE,
      durationMs = minOf(safeRemaining, 2_500L).coerceAtLeast(800L),
      incomingCueMs = 0L,
      tempoRatio = 1.0f,
      targetBpm = bpmB,
      keyCompatible = keyCompatible,
      camelotLabel = camelotStr,
      statusLabel = reason,
      downgradeReason = reason,
    )
  }
}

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
  private var pendingSeekTargetMs: Long = -1L
  private var pendingSeekSetElapsedMs: Long = 0L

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

  fun enqueue(track: PlayableTrack, next: Boolean) {
    val st = _state.value
    val index = if (next) (st.currentIndex + 1).coerceIn(0, st.queue.size) else st.queue.size
    _state.value = st.copy(queue = st.queue.toMutableList().apply { add(index, track) })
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
    pendingSeekTargetMs = clamped
    pendingSeekSetElapsedMs = android.os.SystemClock.elapsedRealtime()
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

  private fun maybeTriggerDeckTransition(posMs: Long, durMs: Long) {
    runCatching {
      val st = _state.value
      val curTrack = st.currentTrack ?: return
      if (!st.isPlaying || durMs <= 14_000L || st.queue.size <= 1) return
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
            curTrack.album.equals(nextTrack.album, ignoreCase = true)
        if (st.transitionMode == TransitionMode.GAPLESS_CUT || isSameAlbum) return
        val leadTimeMs = (st.crossfadeSeconds * 1000L).coerceIn(1_000L, 12_000L)
        if (remainingMs <= leadTimeMs) {
          isTransitionScheduledForTrackId = curTrack.id
          executeFixedCrossfade(nextTrack, nextIdx, leadTimeMs)
        }
        return
      }

      val previewPlan =
        AutoMixPlanner.plan(
          curTrack = curTrack,
          nextTrack = nextTrack,
          featA = AudioFeatureStore.get(curTrack.id),
          featB = AudioFeatureStore.get(nextTrack.id),
          transitionMode = st.transitionMode,
          crossfadeSeconds = st.crossfadeSeconds,
          protectSameAlbumGapless = st.protectSameAlbumGapless,
          remainingMs = remainingMs,
        )
      if (previewPlan.strategy == AutoMixTransitionStrategy.GAPLESS) return

      val triggerWindowMs =
        when (previewPlan.strategy) {
          AutoMixTransitionStrategy.PHRASE_BEAT_MATCH -> 12_000L
          AutoMixTransitionStrategy.FILTERED_FADE -> 5_500L
          AutoMixTransitionStrategy.BEAT_CUT -> 2_800L
          AutoMixTransitionStrategy.SHORT_CROSSFADE -> 3_000L
          AutoMixTransitionStrategy.FIXED_CROSSFADE -> previewPlan.durationMs.coerceIn(1_000L, 12_000L)
          AutoMixTransitionStrategy.GAPLESS -> 0L
        }
      if (remainingMs <= triggerWindowMs) {
        isTransitionScheduledForTrackId = curTrack.id
        executeAutoMixTransition(curTrack, nextTrack, nextIdx, remainingMs)
      }
    }.onFailure { err ->
      runCatching { Log.w("AuraAutoMix", "maybeTriggerDeckTransition error guarded: ${err.message}") }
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
    val st = _state.value
    val plan =
      AutoMixPlanner.plan(
        curTrack = curTrack,
        nextTrack = nextTrack,
        featA = featA,
        featB = featB,
        transitionMode = st.transitionMode,
        crossfadeSeconds = st.crossfadeSeconds,
        protectSameAlbumGapless = st.protectSameAlbumGapless,
        remainingMs = remainingMs,
      )

    if (plan.downgradeReason != null) {
      runCatching { Log.w("AuraAutoMix", "AutoMix downgraded to ${plan.strategy}: ${plan.downgradeReason}") }
    } else {
      runCatching { Log.i("AuraAutoMix", "AutoMix executing ${plan.strategy}: ${plan.statusLabel}") }
    }

    when (plan.strategy) {
      AutoMixTransitionStrategy.GAPLESS -> {
        isTransitionScheduledForTrackId = null
        return
      }
      AutoMixTransitionStrategy.FIXED_CROSSFADE,
      AutoMixTransitionStrategy.SHORT_CROSSFADE -> {
        executeCrossfadeWithPlan(nextTrack, nextIdx, plan)
      }
      AutoMixTransitionStrategy.FILTERED_FADE -> {
        executeFilteredFadeTransition(nextTrack, nextIdx, plan)
      }
      AutoMixTransitionStrategy.BEAT_CUT -> {
        executeBeatAlignedCutTransition(featA, nextTrack, nextIdx, plan)
      }
      AutoMixTransitionStrategy.PHRASE_BEAT_MATCH -> {
        executePhraseBeatMatchedMix(featA, featB, nextTrack, nextIdx, plan)
      }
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
    return inPlayer to inProc
  }

  private suspend fun alignToNextBeatOrDownbeat(
    outPlayer: ExoPlayer,
    featA: TrackAudioFeatures?,
    preferDownbeat: Boolean,
  ) {
    if (featA == null || featA.beatTimestampsMs.isEmpty()) return
    val outPos = outPlayer.currentPosition.coerceAtLeast(0L)
    val candidate =
      if (preferDownbeat && featA.downbeatIndices.isNotEmpty()) {
        featA.downbeatIndices
          .mapNotNull { featA.beatTimestampsMs.getOrNull(it) }
          .firstOrNull { it > outPos + 80L }
      } else {
        null
      } ?: featA.beatTimestampsMs.firstOrNull { it > outPos + 80L }
    if (candidate != null) {
      val waitMs = candidate - outPos
      if (waitMs in 20L..900L) {
        delay(waitMs)
      }
    }
  }

  private fun executePhraseBeatMatchedMix(
    featA: TrackAudioFeatures?,
    featB: TrackAudioFeatures?,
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
              tempoRatio = plan.tempoRatio,
              enableIncomingHpf = true,
            )
          if (prepared == null) {
            cancelOngoingTransition()
            return@launch
          }

          val outPlayer = activePlayer
          val outProc = activeProcessor
          val (inPlayer, inProc) = prepared

          alignToNextBeatOrDownbeat(outPlayer, featA, preferDownbeat = true)

          inPlayer.playWhenReady = true
          _state.value =
            _state.value.copy(
              autoMixState =
                AutoMixLiveState(
                  isTransitioning = true,
                  statusLabel = plan.statusLabel,
                  activeDeck = if (activeIsA) "Deck A → B" else "Deck B → A",
                  targetBpm = plan.targetBpm,
                  camelotMatch = plan.camelotLabel,
                )
            )
          refreshSignalPath()

          val steps = 40
          val stepDelay = (plan.durationMs.coerceIn(4_000L, 10_000L) / steps).coerceAtLeast(60L)
          var bassSwapped = false

          for (s in 1..steps) {
            val t = s.toFloat() / steps.toFloat()
            if (t < 0.5f) {
              // First half: incoming plays with ~250Hz HPF so sub-bass doesn't clash
              inProc.gain = (t * 2f) * 0.85f
              outProc.gain = 1f - (t * 0.18f)
            } else {
              if (!bassSwapped) {
                // Downbeat Bass-Swap: open Deck B sub-bass and apply 320Hz LPF on Deck A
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

          activeIsA = !activeIsA
          val recoveredBpm = featB?.bpm?.takeIf { it > 0.0 } ?: plan.targetBpm
          _state.value =
            _state.value.copy(
              currentIndex = nextIdx,
              currentTrack = nextTrack,
              autoMixState =
                AutoMixLiveState(
                  isTransitioning = true,
                  statusLabel = "Auto Mix · 平滑恢复原速中",
                  activeDeck = if (activeIsA) "Deck A" else "Deck B",
                  targetBpm = recoveredBpm,
                ),
            )
          refreshSignalPath()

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
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          runCatching { Log.e("AuraAutoMix", "Phrase beat-match failed, canceling cleanly: ${t.message}", t) }
          cancelOngoingTransition()
        }
      }
  }

  private fun executeFilteredFadeTransition(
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
              enableIncomingHpf = true,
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
                  targetBpm = plan.targetBpm,
                  camelotMatch = plan.camelotLabel,
                )
            )
          refreshSignalPath()

          val steps = 32
          val stepMs = (plan.durationMs.coerceIn(1_000L, 6_000L) / steps).coerceAtLeast(40L)
          var halfSwitched = false
          for (s in 1..steps) {
            val t = s.toFloat() / steps.toFloat()
            if (t >= 0.48f && !halfSwitched) {
              inProc.setFilter(BiquadMode.BYPASS)
              outProc.setFilter(BiquadMode.LOW_PASS, 360.0)
              halfSwitched = true
            }
            inProc.gain = kotlin.math.sin(t * Math.PI * 0.5).toFloat()
            outProc.gain = kotlin.math.cos(t * Math.PI * 0.5).toFloat()
            delay(stepMs)
          }

          outPlayer.stop()
          outPlayer.clearMediaItems()
          outProc.setFilter(BiquadMode.BYPASS)
          outProc.gain = 1.0f
          activeIsA = !activeIsA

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
          runCatching { Log.e("AuraAutoMix", "Filtered fade failed, canceling cleanly: ${t.message}", t) }
          cancelOngoingTransition()
        }
      }
  }

  private fun executeBeatAlignedCutTransition(
    featA: TrackAudioFeatures?,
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

          alignToNextBeatOrDownbeat(outPlayer, featA, preferDownbeat = true)

          inPlayer.playWhenReady = true
          _state.value =
            _state.value.copy(
              autoMixState =
                AutoMixLiveState(
                  isTransitioning = true,
                  statusLabel = plan.statusLabel,
                  activeDeck = if (activeIsA) "Deck A → B" else "Deck B → A",
                  targetBpm = plan.targetBpm,
                ),
            )
          refreshSignalPath()

          val steps = 8
          val stepMs = (plan.durationMs.coerceIn(160L, 800L) / steps).coerceAtLeast(20L)
          for (s in 1..steps) {
            val t = s.toFloat() / steps.toFloat()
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
          runCatching { Log.e("AuraAutoMix", "Beat cut failed, canceling cleanly: ${t.message}", t) }
          cancelOngoingTransition()
        }
      }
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

          val steps = 30
          val stepMs = (plan.durationMs.coerceAtLeast(600L) / steps).coerceAtLeast(25L)
          for (s in 1..steps) {
            val t = s.toFloat() / steps.toFloat()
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
