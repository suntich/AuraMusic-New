package com.example
import com.aura.audio.MediaTimeAnchor
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.ui.LyricClockAnchor
import com.aura.lyrics.ui.isLyricSeekSample
import org.junit.Assert.*
import org.junit.Test

class LyricClockBoundaryTest {
  @Test fun extrapolationHonorsPauseBufferRateAndSeek(){
    val clock=MediaTimeAnchor(500,100,2f,true,1000)
    assertEquals(540L,clock.positionAt(120));assertEquals(500L,clock.positionAt(80));assertEquals(700L,clock.positionAt(9000))
    assertEquals(500L,clock.copy(advancing=false).positionAt(180));assertEquals(80L,MediaTimeAnchor(80).positionAt(200))
    assertEquals(510L,clock.copy(durationMs=510).positionAt(200));assertEquals(500L,clock.copy(speed=Float.NaN).positionAt(200))
  }
  @Test fun shortWordsAndCloseLrcLinesAreNotStretched(){
    val y=LrcParser.parse("[130,10](130,10,0)B\n[100,25](100,25,0)A").lines.first()
    assertTrue(y.hasWordTiming);assertEquals(125L,y.syllables.single().endMs)
    val l=LrcParser.parse("[00:01.00]A\n[00:01.10]B").lines.first();assertFalse(l.hasWordTiming);assertEquals(1100L,l.endMs)
    val e=LrcParser.parse("[offset:100]\n[00:01.00]<00:01.00>Hello <00:01.02>world").lines.single()
    assertEquals(1100L,e.syllables.first().startMs);assertEquals(1120L,e.syllables.first().endMs);assertEquals("Hello world",e.text)
  }

  @Test fun lyricClockAnchorHandlesPauseRateCapAndNonFiniteValues() {
    val anchor = LyricClockAnchor(mediaMs = 1000, wallMs = 10_000, playing = true, speed = 1.5f, durationMs = 3000)
    assertEquals(2500L, anchor.positionAt(11_000))
    assertEquals(3000L, anchor.positionAt(20_000))
    val capped = anchor.copy(durationMs = 1800)
    assertEquals(1800L, capped.positionAt(11_000))
    assertEquals(1000L, anchor.copy(playing = false).positionAt(20_000))
    assertEquals(1000L, anchor.copy(speed = Float.NaN).positionAt(20_000))
    assertEquals(1000L, anchor.copy(speed = -1f).positionAt(20_000))
  }

  @Test fun explicitSeekIsDistinguishedFromAutoAdvanceAndPause() {
    // Normal one-second auto advance at 1x is not a seek.
    assertFalse(isLyricSeekSample(1000, 0, 2000, 1000, 1f))
    // Backward jump is always a seek.
    assertTrue(isLyricSeekSample(2000, 0, 500, 1000, 1f))
    // Forward jump beyond tolerance is a seek.
    assertTrue(isLyricSeekSample(1000, 0, 5000, 1000, 1f))
    // Buffering/paused repeated samples are not seeks.
    assertFalse(isLyricSeekSample(1000, 0, 1000, 1000, 1f))
    // A rate change must be classified against the expected media delta.
    assertFalse(isLyricSeekSample(1000, 0, 2500, 1000, 1.5f))
    assertTrue(isLyricSeekSample(1000, 0, 2000, 1000, 1.5f))
  }
}
