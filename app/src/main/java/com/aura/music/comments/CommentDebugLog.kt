package com.aura.music.comments

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CommentDebugEntry(
  val timestampMs: Long,
  val source: String,
  val operation: String,
  val httpCode: Int?,
  val durationMs: Long,
  val message: String,
)

/**
 * Bounded diagnostic ring buffer for comment network calls.
 * Always scrubs cookies, tokens, Authorization headers, and API keys before recording.
 */
object CommentDebugLog {
  private const val MAX_ENTRIES = 80
  private val lock = Any()
  private val buffer = ArrayDeque<CommentDebugEntry>(MAX_ENTRIES)
  private val _entries = MutableStateFlow<List<CommentDebugEntry>>(emptyList())
  val entries: StateFlow<List<CommentDebugEntry>> = _entries.asStateFlow()

  private val bearerRegex = Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-]+")
  private val cookiePairRegex =
    Regex("(?i)(MUSIC_U|__csrf|qm_keyst|p_skey|skey|pt4_token|uin|Cookie|Authorization|x-api-key)\\s*[:=]\\s*[^;\\s,&]+")
  private val queryKeyRegex = Regex("(?i)([?&](?:key|api_key|token|cookie)=)[^&\\s]+")

  fun redactSensitive(raw: String): String {
    if (raw.isBlank()) return ""
    var out = bearerRegex.replace(raw, "Bearer [REDACTED]")
    out = cookiePairRegex.replace(out) { m -> "${m.groupValues[1]}=[REDACTED]" }
    out = queryKeyRegex.replace(out) { m -> "${m.groupValues[1]}[REDACTED]" }
    return out.take(360)
  }

  fun record(
    enabled: Boolean,
    source: String,
    operation: String,
    httpCode: Int?,
    durationMs: Long,
    rawMessage: String,
  ) {
    if (!enabled) return
    val entry =
      CommentDebugEntry(
        timestampMs = System.currentTimeMillis(),
        source = source,
        operation = operation,
        httpCode = httpCode,
        durationMs = durationMs.coerceAtLeast(0L),
        message = redactSensitive(rawMessage),
      )
    synchronized(lock) {
      while (buffer.size >= MAX_ENTRIES) {
        buffer.removeFirst()
      }
      buffer.addLast(entry)
      _entries.value = buffer.toList().asReversed()
    }
  }

  fun clear() {
    synchronized(lock) {
      buffer.clear()
      _entries.value = emptyList()
    }
  }
}
