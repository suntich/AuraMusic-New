package com.example
import com.aura.audio.MediaTimeAnchor
import com.aura.lyrics.parser.LrcParser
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
}
