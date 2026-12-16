package com.aura.music.comments

import com.aura.music.data.CommentDao
import com.aura.music.data.SongMatchEntity
import com.aura.taglib.SmartArtistSplitter
import kotlin.math.abs

object TrackMatchScorer {
  private val bracketNoiseRegex = Regex("[(\\[（【][^)\\]）】]*(live|remix|inst\\.?|伴奏|remaster|ver\\.?|edition|acoustic|现场|消音)[^)\\]）】]*[)\\]）】]", RegexOption.IGNORE_CASE)
  private val punctRegex = Regex("[^\\p{L}\\p{Nd}\\s]+")
  private val spaceRegex = Regex("\\s+")

  fun normalizeTitle(raw: String): String {
    val stripped = bracketNoiseRegex.replace(raw, " ")
    return punctRegex.replace(stripped.lowercase(), " ").replace(spaceRegex, " ").trim()
  }

  fun normalizeTokens(raw: String): Set<String> =
    normalizeTitle(raw)
      .split(' ')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .toSet()

  fun scoreCandidate(
    trackTitle: String,
    trackArtist: String,
    trackDurationMs: Long,
    candidate: SongMatchCandidate,
  ): Int {
    val qTitle = normalizeTitle(trackTitle)
    val cTitle = normalizeTitle(candidate.title)
    var score = 0

    when {
      qTitle.isNotEmpty() && qTitle == cTitle -> score += 55
      qTitle.isNotEmpty() && (cTitle.contains(qTitle) || qTitle.contains(cTitle)) -> score += 38
      else -> {
        val qt = normalizeTokens(trackTitle)
        val ct = normalizeTokens(candidate.title)
        if (qt.isNotEmpty() && ct.isNotEmpty()) {
          val overlap = qt.intersect(ct).size.toFloat() / maxOf(qt.size, ct.size).toFloat()
          score += (overlap * 42f).toInt()
        }
      }
    }

    val trackArtists = SmartArtistSplitter.split(trackArtist).map { normalizeTitle(it) }.filter { it.isNotEmpty() }.toSet()
    val candArtists = SmartArtistSplitter.split(candidate.artist).map { normalizeTitle(it) }.filter { it.isNotEmpty() }.toSet()
    val rawTrackArtist = normalizeTitle(trackArtist)
    val rawCandArtist = normalizeTitle(candidate.artist)
    when {
      rawTrackArtist.isNotEmpty() && rawTrackArtist == rawCandArtist -> score += 30
      trackArtists.any { ta -> candArtists.any { ca -> ta == ca || ca.contains(ta) || ta.contains(ca) } } -> score += 24
      rawTrackArtist.isNotEmpty() && (rawCandArtist.contains(rawTrackArtist) || rawTrackArtist.contains(rawCandArtist)) -> score += 18
    }

    if (trackDurationMs > 0L && candidate.durationMs > 0L) {
      val diff = abs(trackDurationMs - candidate.durationMs)
      when {
        diff <= 3_000L -> score += 20
        diff <= 8_000L -> score += 10
        diff > 20_000L -> score -= 15
      }
    }

    return score.coerceIn(0, 100)
  }

  fun classifyConfidence(score: Int, isManualOverride: Boolean = false): MatchConfidence =
    if (isManualOverride || score >= HIGH_CONFIDENCE_THRESHOLD) MatchConfidence.HIGH
    else MatchConfidence.UNCERTAIN

  const val HIGH_CONFIDENCE_THRESHOLD = 65
}

class TrackMatcher(private val commentDao: CommentDao) {
  fun matchKey(trackId: String, source: CommentSource): String = "${trackId}_${source.name}"

  suspend fun getSavedMatch(trackId: String, source: CommentSource): SongMatchEntity? =
    runCatching { commentDao.getSongMatch(matchKey(trackId, source)) }.getOrNull()

  suspend fun saveMatch(
    trackId: String,
    source: CommentSource,
    candidate: SongMatchCandidate,
    isManualOverride: Boolean,
  ): SongMatchEntity {
    val compositeRemoteId =
      if (candidate.secondaryId.isNotBlank() && source == CommentSource.QQ) {
        "${candidate.remoteId}|${candidate.secondaryId}"
      } else {
        candidate.remoteId
      }
    val entity =
      SongMatchEntity(
        matchKey = matchKey(trackId, source),
        trackId = trackId,
        source = source.name,
        remoteId = compositeRemoteId,
        matchedTitle = candidate.title,
        matchedArtist = candidate.artist,
        matchedAlbum = candidate.album,
        confidence = (candidate.matchScore / 100f).coerceIn(0f, 1f),
        isManualOverride = isManualOverride,
        updatedAtMs = System.currentTimeMillis(),
      )
    runCatching { commentDao.upsertSongMatch(entity) }
    return entity
  }

  fun rankCandidates(
    trackTitle: String,
    trackArtist: String,
    trackDurationMs: Long,
    rawCandidates: List<SongMatchCandidate>,
  ): List<SongMatchCandidate> =
    rawCandidates
      .map { cand ->
        cand.copy(
          matchScore = TrackMatchScorer.scoreCandidate(trackTitle, trackArtist, trackDurationMs, cand)
        )
      }
      .sortedByDescending { it.matchScore }
}
