package com.example

import com.aura.music.data.LyricSession
import org.junit.Assert.*
import org.junit.Test

class LyricSessionTest {
  @Test fun staleResultsCannotCompleteLaterVisitToSameSong() {
    val session = LyricSession()
    val first = session.begin("A")
    val middle = session.begin("B")
    val current = session.begin("A")
    assertFalse(session.publish(first, "A", null))
    assertFalse(session.publish(middle, "A", null))
    assertFalse(session.publish(current, "B", null))
    assertTrue(session.state.value.loading)
    assertTrue(session.publish(current, "A", null, true))
    assertTrue(session.state.value.locked)
    session.begin(null)
    assertFalse(session.state.value.locked)
    assertFalse(session.state.value.loading)
  }

  @Test fun switchingTrackClearsOldLyricsAndRejectsLateRequests() {
    val session = LyricSession()
    val a = session.beginTrack("A")
    val parsedA = com.aura.lyrics.model.ParsedLyrics(
      lines = listOf(com.aura.lyrics.model.LyricLine("a", 0, 1000, "line A")),
      sourceType = com.aura.lyrics.model.LyricSourceType.SIDECAR_LRC,
      rawFormat = "LRC",
      rawContent = "[00:00.00]line A",
    )
    assertTrue(session.publish(a, "A", parsedA))
    val b = session.beginTrack("B")
    assertEquals("B", session.state.value.request.trackId)
    assertEquals(null, session.state.value.lyrics)
    assertTrue(session.state.value.loading)
    assertFalse(session.state.value.loaded)
    assertFalse(session.publish(a, "A", parsedA))
    assertFalse(session.publish(a, "B", parsedA))
    assertTrue(session.state.value.request == b)
    assertFalse(session.isCurrent(a, "B"))
    assertTrue(session.isCurrent(b, "B"))
  }

  @Test fun cancelledOrFailedLoadDoesNotOverwriteNewerOrSameTrackRequest() {
    val session = LyricSession()
    val first = session.beginTrack("A")
    assertTrue(session.invalidate(first))
    assertFalse(session.state.value.loading)
    assertTrue(session.invalidate(first)) // idempotent for the same request
    val second = session.beginTrack("A")
    assertFalse(session.invalidate(first))
    assertTrue(session.state.value.request == second)
    assertTrue(session.state.value.loading)
  }

  @Test fun rapidSwitchAtoBtoAOnlyPublishesLatestVisit() {
    val session = LyricSession()
    val a1 = session.beginTrack("A")
    val b1 = session.beginTrack("B")
    val a2 = session.beginTrack("A")
    assertFalse(session.publish(a1, "A", null))
    assertFalse(session.publish(b1, "A", null))
    assertTrue(session.publish(a2, "A", null))
    assertFalse(session.state.value.loading)
    assertTrue(session.state.value.loaded)
  }
}
