package com.example

import com.aura.automix.BeatEvidence
import kotlin.math.abs
import org.junit.Test

class BeatEvidenceTest {
  @Test fun clickTracksAndInvalidPcm() {
    val rate=16000
    for (period in listOf(600,500,400)) {
      val pcm=FloatArray(rate*12) { i -> if(i%(rate*period/1000)<160) .8f else 0f }
      val grid=BeatEvidence.measure(pcm,rate)
      check(abs(grid.bpm-60000.0/period)<1 && grid.confidence>.55) { "$period ms: $grid" }
      check(grid.downbeats.isNotEmpty() && grid.beats.zipWithNext().all { (a,b) -> b>a })
    }
    for (pcm in listOf(floatArrayOf(),FloatArray(200){1f},FloatArray(rate*8),FloatArray(rate*8){Float.NaN})) {
      check(BeatEvidence.measure(pcm,rate).confidence==0.0)
    }
  }
}
