package com.aura.audio

import kotlin.math.*

/** Shared sample-peak gain avoids independent L/R hard clipping on correlated crossfades. */
class StereoPeakGuard(rate:Int) {
  private val release=1-exp(-1.0/(rate.coerceAtLeast(1)*.060))
  private var current=1.0
  fun gain(left:Double,right:Double):Double {
    val peak=max(abs(left),abs(right))
    val ceiling=if(peak>1) 1/peak else 1.0
    current=min(ceiling,current+(1-current)*release)
    return current
  }
}
