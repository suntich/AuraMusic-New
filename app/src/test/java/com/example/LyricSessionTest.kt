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
}
