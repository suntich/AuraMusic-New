package com.aura.music.data

import com.aura.lyrics.model.ParsedLyrics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Main-thread confined: repeated visits to the same media ID are different requests. */
class LyricSession {
  data class Request(val trackId: String?, val serial: Long)
  data class State(val request: Request, val lyrics: ParsedLyrics? = null, val loading: Boolean = false, val locked: Boolean = false)
  private val mutable = MutableStateFlow(State(Request(null, 0)))
  val state = mutable.asStateFlow()
  fun begin(id: String?): Request = Request(id, mutable.value.request.serial + 1).also {
    mutable.value = State(it, loading = id != null)
  }
  fun publish(request: Request, playingId: String?, lyrics: ParsedLyrics?, locked: Boolean = false): Boolean {
    if (request != mutable.value.request || request.trackId != playingId) return false
    mutable.value = State(request, lyrics, locked = locked)
    return true
  }
}
