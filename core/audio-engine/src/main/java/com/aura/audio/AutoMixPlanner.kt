package com.aura.audio

import com.aura.automix.*
import kotlin.math.abs

enum class AutoMixTransitionStrategy {
  PHRASE_BEAT_MATCH,
  FILTERED_FADE,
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
  val confidence: Double = 0.0,
  val deltaPercent: Double? = null,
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
    stretchPercent: Int = 4,
    minSeconds: Int = 3,
    maxSeconds: Int = 12,
    economy: Boolean = false,
  ): AutoMixPlan {
    val safeRemaining = minOf(remainingMs.coerceAtLeast(0L), nextTrack.durationMs.takeIf { it > 0 } ?: 12_000L)
    val isSameAlbum =
      protectSameAlbumGapless &&
        curTrack.album.isNotBlank() &&
        curTrack.album.equals(nextTrack.album, ignoreCase = true) && curTrack.albumArtist.equals(nextTrack.albumArtist, ignoreCase=true)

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

    val lo = minSeconds.coerceIn(3,12)*1000L
    val hi = maxSeconds.coerceIn(minSeconds.coerceIn(3,12),12)*1000L
    val a = featA?.takeIf { !economy && it.tailBpm in 40.0..220.0 && it.tailConfidence in .2..1.0 && it.tailBeats.size >= 4 }
    val b = featB?.takeIf { !economy && it.bpm in 40.0..220.0 && it.confidence in .2..1.0 && it.beatTimestampsMs.size >= 4 }
    val ratio = if (a != null && b != null) listOf(.5,1.0,2.0).map { it*a.tailBpm/b.bpm }.minByOrNull { abs(it-1.0) } else null
    val delta = ratio?.let { (it-1.0)*100 }
    val room = listOfNotNull(featA?.outroCueMs?.takeIf { it in 1 until curTrack.durationMs }?.let { curTrack.durationMs-it },
      featB?.introCueMs?.takeIf { it>0 }).minOrNull() ?: (crossfadeSeconds*1000L)
    val fade = room.coerceIn(lo,hi).coerceAtMost(safeRemaining)
    if (a==null && b==null) {
      val reason = if (economy) "Power budget" else "Insufficient beat evidence"
      return AutoMixPlan(AutoMixTransitionStrategy.SHORT_CROSSFADE,fade,statusLabel="T3 · Equal-power",downgradeReason=reason)
    }
    val phrase = a!=null && b!=null && a.tailConfidence>=.55 && b.confidence>=.55 && a.tailDownbeats.isNotEmpty() &&
      b.downbeatIndices.any { it in b.beatTimestampsMs.indices } && delta!=null && abs(delta)<=stretchPercent.coerceIn(0,4)+1e-8
    // Search paired exit/entry anchors. Keep the opening vocal intact, then
    // prefer less vocal exposure and a musical window close to the user's range.
    val compatible = a!=null && b!=null && CamelotWheel.isHarmonicCompatible(a.camelotKey,b.camelotKey)
    val wanted = if(phrase) ((if(compatible) 16 else 8)*60_000/a.tailBpm).toLong().coerceIn(lo,hi) else fade
    val anchors = if(phrase) a.tailDownbeats else a?.tailBeats.orEmpty()
    val durations = anchors.asSequence().filter { it >= 0 }.map { curTrack.durationMs-it }
      .filter { it in lo..minOf(hi,safeRemaining) }.distinct().take(32).toList()
    val entries = when {
      b==null -> emptyList()
      phrase -> b.downbeatIndices.mapNotNull { b.beatTimestampsMs.getOrNull(it) }
      else -> b.beatTimestampsMs
    }.asSequence().filter { it in 0..6000L }.distinct().take(32).toList()
    val firstVoice = b?.vocalIntervals?.filter { it.endMs > it.startMs }?.minOfOrNull { it.startMs }
    var duration = fade
    var cue = 0L
    var best = Double.POSITIVE_INFINITY
    for (length in durations.ifEmpty { listOf(fade) }) for (entry in entries) {
      val mediaLength = kotlin.math.ceil(length * (if(phrase) ratio!! else 1.0)).toLong()
      if (nextTrack.durationMs > 0 && entry+mediaLength > nextTrack.durationMs) continue
      if (firstVoice!=null && entry>firstVoice) continue
      val vocals=b?.vocalIntervals.orEmpty().sumOf { v -> (minOf(entry+mediaLength,v.endMs)-maxOf(entry,v.startMs)).coerceAtLeast(0) }
      val score=abs(length-wanted) + .35*abs(entry-(b?.introCueMs ?: 0L)) + 1.5*vocals
      if(score<best) { best=score; duration=length; cue=entry }
    }
    val matched = phrase && best.isFinite() && duration in durations
    val reason = if(matched) null else "Uncertain grid or stretch limit"
    return AutoMixPlan(if(matched) AutoMixTransitionStrategy.PHRASE_BEAT_MATCH else AutoMixTransitionStrategy.FILTERED_FADE,
      duration.coerceIn(0L,safeRemaining),cue,if(matched) ratio.toFloat().coerceIn(.96f,1.04f) else 1f,
      a?.tailBpm ?: b?.bpm, compatible, statusLabel=if(matched) "T1 · phrase" else "T2 · EQ",downgradeReason=reason,
      confidence=if(matched) minOf(a.tailConfidence,b.confidence) else maxOf(a?.tailConfidence ?: 0.0,b?.confidence ?: 0.0),deltaPercent=delta)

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

