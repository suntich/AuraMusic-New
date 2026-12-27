package com.aura.lyrics

import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricGalleryState
import com.aura.lyrics.model.lyricGalleryFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricGalleryFixturesTest {
  @Test fun allStatesProduceDeterministicSideEffectFreeData() {
    for (state in LyricGalleryState.entries) {
      val first = lyricGalleryFixture(state)
      val second = lyricGalleryFixture(state)
      assertEquals(first, second)
      if (state == LyricGalleryState.NO_LYRICS) {
        assertNull(first)
      } else {
        assertTrue(state.name, first!!.lines.isNotEmpty())
        assertTrue(state.name, first.isSynced)
      }
    }
  }

  @Test fun longLyricFixtureExercisesAtLeastTwoHundredRows() {
    val fixture = lyricGalleryFixture(LyricGalleryState.LONG_LYRICS)!!
    assertTrue(fixture.lines.size >= 200)
    assertEquals("long-0", fixture.lines.first().id)
    assertTrue(fixture.lines.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
  }

  @Test fun duetAndBackgroundFixturePreservesAgentsAndWordFlags() {
    val fixture = lyricGalleryFixture(LyricGalleryState.DUET_BACKGROUND)!!
    val last = fixture.lines.last()
    assertEquals(LyricAgent.DUET_OPPOSITE, last.agent)
    assertEquals("ah ah", last.backingText)
    assertTrue(last.backingWords.isNotEmpty())
    assertTrue(last.backingWords.all { it.isBackground })
    assertTrue(last.backingVocals.isNotEmpty())
  }

  @Test fun interludeFixtureExposesSevenSecondGap() {
    val fixture = lyricGalleryFixture(LyricGalleryState.INTERLUDE)!!
    val gap = fixture.lines[1].startMs - fixture.lines[0].endMs
    assertTrue(gap >= 7_000L)
  }
}
