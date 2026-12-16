package com.aura.music.comments

import com.aura.music.data.CommentCacheEntity
import com.aura.music.data.CommentDao
import com.aura.music.data.TrackEntity
import com.aura.music.data.TrackSourceType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

class CommentRepository(
  private val commentDao: CommentDao,
  private val neteaseProvider: CommentProvider,
  private val qqProvider: CommentProvider,
) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }
  private val matcher = TrackMatcher(commentDao)
  private val memoryCache = ConcurrentHashMap<String, CommentCacheEntity>()

  private fun providerFor(source: CommentSource): CommentProvider =
    when (source) {
      CommentSource.NETEASE -> neteaseProvider
      CommentSource.QQ -> qqProvider
    }

  private fun cacheKey(
    source: CommentSource,
    remoteId: String,
    sort: CommentSort,
    page: Int,
  ): String = "${source.name}_${remoteId}_${sort.name}_$page"

  suspend fun searchCandidates(
    source: CommentSource,
    keyword: String,
    trackTitle: String,
    trackArtist: String,
    trackDurationMs: Long,
    debugLogging: Boolean = false,
  ): Result<List<SongMatchCandidate>> {
    val provider = providerFor(source)
    return provider.searchTracks(keyword = keyword, limit = 15, debugLogging = debugLogging).map { raw ->
      matcher.rankCandidates(trackTitle, trackArtist, trackDurationMs, raw)
    }
  }

  suspend fun applyManualMatch(
    trackId: String,
    source: CommentSource,
    candidate: SongMatchCandidate,
  ) {
    matcher.saveMatch(
      trackId = trackId,
      source = source,
      candidate = candidate,
      isManualOverride = true,
    )
  }

  suspend fun loadComments(
    track: TrackEntity,
    source: CommentSource,
    sort: CommentSort,
    page: Int,
    forceRefresh: Boolean = false,
    debugLogging: Boolean = false,
  ): Result<CommentFetchResult> {
    val provider = providerFor(source)
    val nowMs = System.currentTimeMillis()

    // 1. Resolve target remoteId for (track.id, source)
    var savedMatch = matcher.getSavedMatch(track.id, source)

    // Use existing track remoteId immediately if QQ track already comes from QQ source
    if (savedMatch == null && source == CommentSource.QQ &&
      track.sourceType == TrackSourceType.ONLINE &&
      !track.remoteId.isNullOrBlank()
    ) {
      val directCand =
        SongMatchCandidate(
          source = CommentSource.QQ,
          remoteId = track.remoteId,
          title = track.title,
          artist = track.artist,
          album = track.album,
          durationMs = track.durationMs,
          matchScore = 100,
        )
      savedMatch = matcher.saveMatch(track.id, source, directCand, isManualOverride = false)
    }

    if (savedMatch == null) {
      val keyword = "${track.title} ${track.artist}".trim()
      val searchRes = provider.searchTracks(keyword = keyword, limit = 10, debugLogging = debugLogging)
      val ranked =
        searchRes.getOrElse { err ->
          return Result.failure(wrapProviderError(err))
        }.let { matcher.rankCandidates(track.title, track.artist, track.durationMs, it) }

      val best = ranked.firstOrNull()
        ?: return Result.success(
          CommentFetchResult(
            source = source,
            remoteId = "",
            matchedTitle = track.title,
            matchedArtist = track.artist,
            matchConfidence = MatchConfidence.UNCERTAIN,
            isManualOverride = false,
            isOfflineStale = false,
            totalCount = 0,
            hasMore = false,
            items = emptyList(),
          )
        )
      savedMatch = matcher.saveMatch(track.id, source, best, isManualOverride = false)
    }

    val remoteId = savedMatch.remoteId
    val scorePct = (savedMatch.confidence * 100f).toInt()
    val confidence = TrackMatchScorer.classifyConfidence(scorePct, savedMatch.isManualOverride)
    val cKey = cacheKey(source, remoteId, sort, page)

    // 2. Check fresh 24h cache unless forceRefresh
    if (!forceRefresh) {
      val mem = memoryCache[cKey]
      if (mem != null && (nowMs - mem.fetchedAtMs) < CACHE_TTL_MS) {
        val items = runCatching { json.decodeFromString<List<CommentItem>>(mem.commentsJson) }.getOrNull()
        if (items != null) {
          return Result.success(
            CommentFetchResult(
              source = source,
              remoteId = remoteId,
              matchedTitle = savedMatch.matchedTitle,
              matchedArtist = savedMatch.matchedArtist,
              matchConfidence = confidence,
              isManualOverride = savedMatch.isManualOverride,
              isOfflineStale = false,
              totalCount = mem.totalCount,
              hasMore = mem.hasMore,
              items = items,
            )
          )
        }
      }

      val dbCached = runCatching { commentDao.getCommentCache(cKey) }.getOrNull()
      if (dbCached != null && (nowMs - dbCached.fetchedAtMs) < CACHE_TTL_MS) {
        val items = runCatching { json.decodeFromString<List<CommentItem>>(dbCached.commentsJson) }.getOrNull()
        if (items != null) {
          memoryCache[cKey] = dbCached
          return Result.success(
            CommentFetchResult(
              source = source,
              remoteId = remoteId,
              matchedTitle = savedMatch.matchedTitle,
              matchedArtist = savedMatch.matchedArtist,
              matchConfidence = confidence,
              isManualOverride = savedMatch.isManualOverride,
              isOfflineStale = false,
              totalCount = dbCached.totalCount,
              hasMore = dbCached.hasMore,
              items = items,
            )
          )
        }
      }
    }

    // 3. Fetch live comments from provider
    val netRes = provider.fetchComments(remoteId = remoteId, sort = sort, page = page, pageSize = 20, debugLogging = debugLogging)
    if (netRes.isSuccess) {
      val payload = netRes.getOrThrow()
      val entity =
        CommentCacheEntity(
          cacheKey = cKey,
          source = source.name,
          remoteId = remoteId,
          sortOrder = sort.name,
          page = page,
          commentsJson = json.encodeToString(payload.items),
          totalCount = payload.totalCount,
          hasMore = payload.hasMore,
          fetchedAtMs = nowMs,
        )
      memoryCache[cKey] = entity
      runCatching {
        commentDao.upsertCommentCache(entity)
        commentDao.pruneExpiredCaches(nowMs - CACHE_TTL_MS * 7L)
      }
      return Result.success(
        CommentFetchResult(
          source = source,
          remoteId = remoteId,
          matchedTitle = savedMatch.matchedTitle,
          matchedArtist = savedMatch.matchedArtist,
          matchConfidence = confidence,
          isManualOverride = savedMatch.isManualOverride,
          isOfflineStale = false,
          totalCount = payload.totalCount,
          hasMore = payload.hasMore,
          items = payload.items,
        )
      )
    }

    // 4. Network/API failed -> try stale offline cache before surfacing typed error
    val staleCached = memoryCache[cKey] ?: runCatching { commentDao.getCommentCache(cKey) }.getOrNull()
    if (staleCached != null) {
      val items = runCatching { json.decodeFromString<List<CommentItem>>(staleCached.commentsJson) }.getOrNull()
      if (items != null) {
        return Result.success(
          CommentFetchResult(
            source = source,
            remoteId = remoteId,
            matchedTitle = savedMatch.matchedTitle,
            matchedArtist = savedMatch.matchedArtist,
            matchConfidence = confidence,
            isManualOverride = savedMatch.isManualOverride,
            isOfflineStale = true,
            totalCount = staleCached.totalCount,
            hasMore = staleCached.hasMore,
            items = items,
          )
        )
      }
    }

    return Result.failure(wrapProviderError(netRes.exceptionOrNull()))
  }

  suspend fun loadReplies(
    source: CommentSource,
    remoteId: String,
    parentCommentId: String,
    debugLogging: Boolean = false,
  ): Result<List<CommentReply>> =
    providerFor(source).fetchReplies(remoteId, parentCommentId, debugLogging)

  suspend fun clearAllCaches() {
    memoryCache.clear()
    runCatching { commentDao.clearAllCommentCaches() }
  }

  private fun wrapProviderError(ex: Throwable?): CommentProviderException =
    when (ex) {
      is CommentProviderException -> ex
      else -> CommentProviderException(CommentError.Network(ex?.localizedMessage ?: "Network unavailable"))
    }

  companion object {
    const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L // 24 hours
  }
}
