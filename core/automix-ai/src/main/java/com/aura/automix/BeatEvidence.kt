package com.aura.automix

import kotlin.math.*

/** Positive RMS onsets on a 10 ms clock. No metadata priors or generated beats count as evidence. */
object BeatEvidence {
  data class Grid(val bpm: Double = 0.0, val confidence: Double = 0.0,
    val beats: List<Long> = emptyList(), val downbeats: List<Int> = emptyList())

  fun measure(samples: FloatArray, rate: Int): Grid {
    if (rate !in 8000..192000) return Grid()
    val hop = rate / 100
    val n = min(4500, samples.size / hop)
    if (n < 400) return Grid()
    var previous = 0.0
    val onset = DoubleArray(n) { frame ->
      var energy = 0.0
      for (i in frame*hop until (frame+1)*hop) {
        val v = samples[i]; if (!v.isFinite()) return Grid()
        energy += v*v
      }
      val rms = sqrt(energy / hop)
      max(0.0, rms-previous).also { previous = rms }
    }
    if ((onset.maxOrNull() ?: 0.0) < .002) return Grid()
    val scores = DoubleArray(152)
    for (lag in 28..150) {
      var dot=0.0; var a=0.0; var b=0.0
      for (i in lag until n) { val x=onset[i]; val y=onset[i-lag]; dot+=x*y; a+=x*x; b+=y*y }
      scores[lag] = dot / max(1e-10,sqrt(a*b))
    }
    val peak = scores.maxOrNull() ?: return Grid()
    if (peak < .2) return Grid()
    val lag = (28..150).first { scores[it] >= peak*.96 }
    val curvature = 2*scores[lag]-scores[lag-1]-scores[lag+1]
    val period = lag + (if(curvature>1e-8) .5*(scores[lag+1]-scores[lag-1])/curvature else 0.0).coerceIn(-.5,.5)
    val phase = (0 until lag).maxByOrNull { offset ->
      var t=offset.toDouble(); var sum=0.0
      while(t.roundToInt()<n) { sum+=onset[t.roundToInt()]; t+=period }; sum
    } ?: return Grid()
    val ticks=generateSequence(phase.toDouble()) { it+period }.takeWhile { it.roundToInt()<n }.toList()
    if(ticks.size<6) return Grid()
    val strength = ticks.map { t -> val i=t.roundToInt(); (max(0,i-2)..min(n-1,i+2)).maxOf { onset[it] } }
    val threshold=(onset.average()*1.5).coerceAtLeast(.001)
    val confidence=(scores[lag]*strength.count { it>threshold }/ticks.size).coerceIn(0.0,1.0)
    val down=(0..3).maxByOrNull { p -> strength.filterIndexed { i,_ -> i%4==p }.average() } ?: 0
    return Grid(6000.0/period,confidence,ticks.map { (it*10).roundToLong() },ticks.indices.filter { it%4==down })
  }
}
