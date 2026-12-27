package com.aura.music.data

import com.aura.lyrics.model.ParsedLyrics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Main-thread confined: repeated visits to the same media ID are different requests. */
class LyricSession {
  data class Request(val trackId: String?, val serial: Long)
  data class State(
    val request: Request,
    val lyrics: ParsedLyrics? = null,
    val loading: Boolean = false,
    val locked: Boolean = false,
    val loaded: Boolean = false,
  )
  private val mutable = MutableStateFlow(State(Request(null, 0)))
  val state = mutable.asStateFlow()
  fun begin(id: String?): Request = Request(id, mutable.value.request.serial + 1).also {
    mutable.value = State(it, loading = id != null)
  }
  fun publish(request: Request, playingId: String?, lyrics: ParsedLyrics?, locked: Boolean = false): Boolean {
    if (request != mutable.value.request || request.trackId != playingId) return false
    // A locked/manual publish may arrive after a same-track refresh; only exact
    // request identity wins, and the loading flag is cleared atomically.
    mutable.value = State(request, lyrics, loading = false, locked = locked, loaded = true)
    return true
  }

  /** Invalidate cancelled/failed work while keeping the loading state shape stable. */
  fun invalidate(request: Request): Boolean {
    if (request != mutable.value.request) return false
    mutable.value = mutable.value.copy(loading = false)
    return true
  }

  /** Clear old lyrics before starting a new track and mark the target loading. */
  fun beginTrack(id: String?): Request =
    Request(id, mutable.value.request.serial + 1).also {
      mutable.value = State(it, lyrics = null, loading = id != null, loaded = false, locked = false)
    }

  /**
   * Cancellation-safe helper for an in-flight request. A cancelled request must
   * never erase the state of a newer track, and a cache-only prefetch must never
   * replace the current request.
   */
  fun isCurrent(request: Request, playingId: String?): Boolean =
    request == mutable.value.request && request.trackId == playingId

}
