package com.aura.music.comments

interface CommentProvider {
  val source: CommentSource

  suspend fun searchTracks(
    keyword: String,
    limit: Int = 15,
    debugLogging: Boolean = false,
  ): Result<List<SongMatchCandidate>>

  suspend fun fetchComments(
    remoteId: String,
    sort: CommentSort,
    page: Int,
    pageSize: Int = 20,
    debugLogging: Boolean = false,
  ): Result<CommentPagePayload>

  suspend fun fetchReplies(
    remoteId: String,
    parentCommentId: String,
    debugLogging: Boolean = false,
  ): Result<List<CommentReply>>
}

data class CommentPagePayload(
  val items: List<CommentItem>,
  val totalCount: Int,
  val hasMore: Boolean,
)

class CommentProviderException(val error: CommentError) : RuntimeException(error.rawDetail)
