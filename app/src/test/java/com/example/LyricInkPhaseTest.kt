package com.example

import com.aura.lyrics.ui.*
import org.junit.Assert.*
import org.junit.Test

class LyricInkPhaseTest {
  @Test fun focusDoesNotKeepEndedLineBrightAndSeekReversesColor() {
    val times=listOf(99L,100L,299L,300L,500L,210L,0L)
    assertEquals(listOf(LyricInkPhase.UPCOMING,LyricInkPhase.ACTIVE,LyricInkPhase.ACTIVE,LyricInkPhase.PAST,LyricInkPhase.PAST,LyricInkPhase.ACTIVE,LyricInkPhase.UPCOMING), times.map {lyricInkPhase(100,300,it,true)})
    assertEquals(LyricInkPhase.ACTIVE,lyricInkPhase(0,0,500,false))
    for(d in 0..8) assertTrue(lyricLineOpacity(LyricInkPhase.PAST,d)<lyricLineOpacity(LyricInkPhase.UPCOMING,d) && lyricLineOpacity(LyricInkPhase.UPCOMING,d)<1f)
  }
}
