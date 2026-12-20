package com.aura.audio

/** A decoder sample, never a playWhenReady estimate. A missing producer cannot run the UI clock indefinitely. */
data class MediaTimeAnchor(val positionMs:Long=0,val sampledAtMs:Long=0,val speed:Float=1f,val advancing:Boolean=false,val durationMs:Long=0) {
  fun positionAt(nowMs:Long):Long {
    val pos=positionMs.coerceAtLeast(0L)
    val elapsed=if(advancing && nowMs>=sampledAtMs && sampledAtMs>=0L) (nowMs-sampledAtMs).coerceAtMost(100L) else 0L
    val advance=(elapsed*speed.takeIf { it.isFinite() && it>=0 } .let {it ?: 0f}).toLong()
    val cap=durationMs.takeIf { it>0 } ?: Long.MAX_VALUE
    return (pos.coerceAtMost(Long.MAX_VALUE-advance)+advance).coerceAtMost(cap)
  }
}
