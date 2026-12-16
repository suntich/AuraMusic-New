package com.aura.music.comments

import kotlinx.serialization.Serializable

@Serializable
enum class CommentSource {
  NETEASE,
  QQ,
}

enum class CommentSort {
  HOT,
  LATEST,
}

enum class MatchConfidence {
  HIGH,
  UNCERTAIN,
}

@Serializable
data class SongMatchCandidate(
  val source: CommentSource,
  val remoteId: String,
  val secondaryId: String = "",
  val title: String,
  val artist: String,
  val album: String = "",
  val durationMs: Long = 0L,
  val matchScore: Int = 0,
)

@Serializable
data class CommentReply(
  val id: String,
  val authorName: String,
  val authorAvatarUrl: String? = null,
  val content: String,
  val timeMs: Long = 0L,
  val likeCount: Int = 0,
)

@Serializable
data class CommentItem(
  val id: String,
  val source: CommentSource,
  val authorName: String,
  val authorAvatarUrl: String? = null,
  val content: String,
  val timeMs: Long = 0L,
  val likeCount: Int = 0,
  val ipLocation: String? = null,
  val isHot: Boolean = false,
  val replyCount: Int = 0,
  val replies: List<CommentReply> = emptyList(),
  val repliesLoaded: Boolean = false,
)

sealed class CommentError(val rawDetail: String) {
  class Network(detail: String) : CommentError(detail)
  class ApiChanged(detail: String) : CommentError(detail)
  class CookieRequired(detail: String) : CommentError(detail)
  class RateLimited(detail: String) : CommentError(detail)
}

data class CommentFetchResult(
  val source: CommentSource,
  val remoteId: String,
  val matchedTitle: String,
  val matchedArtist: String,
  val matchConfidence: MatchConfidence,
  val isManualOverride: Boolean,
  val isOfflineStale: Boolean,
  val totalCount: Int,
  val hasMore: Boolean,
  val items: List<CommentItem>,
)
