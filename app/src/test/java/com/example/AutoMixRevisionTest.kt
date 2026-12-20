package com.example

import com.aura.audio.*
import com.aura.automix.*
import org.junit.Assert.*
import org.junit.Test

class AutoMixRevisionTest {
  private fun track(id:String)=PlayableTrack(id,"file:///$id",id,"artist",id,durationMs=60000)
  @Test fun previousUsesQueueOrActualShuffleHistory() {
    val queue=listOf("a","b","c","d").map(::track); val nav=PreviousTrackNavigator()
    assertEquals(1,nav.previous(queue,2,false)); assertEquals(3,nav.previous(queue,0,false))
    nav.record(0,"a");nav.record(3,"d");assertEquals(3,nav.previous(queue,1,true)); assertEquals(0,nav.previous(queue,3,true))
    assertNull(nav.previous(emptyList(),0,false));assertEquals(0,nav.previous(queue.take(1),0,false))
  }
  @Test fun pairedCuesAvoidSkippingOpeningVocal() {
    val beats=(0..24).map { it*500L };val down=beats.indices.filter{it%4==0}
    val f=TrackAudioFeatures("a",120.0,"8A",beats,down,6000,52000,listOf(VocalInterval(1000,4500)),.6f,
      confidence=.9,tailBpm=120.0,tailConfidence=.9,tailBeats=beats.map{48000+it},tailDownbeats=down.map{48000+beats[it]})
    val plan=AutoMixPlanner.plan(track("a"),track("b"),f,f.copy(trackId="b"),TransitionMode.AUTO_MIX,6,false,12000)
    assertEquals(AutoMixTransitionStrategy.PHRASE_BEAT_MATCH,plan.strategy); assertEquals(0L,plan.incomingCueMs)
    assertTrue(60000L-plan.durationMs in f.tailDownbeats)
  }
  @Test fun correlatedPeakIsBoundedAndRecoveryIsSmooth() {
    val guard=StereoPeakGuard(48000);assertEquals(1.0,guard.gain(.2,-.4),0.0)
    val reduced=guard.gain(1.5,-.75);assertEquals(1.0,reduced*1.5,1e-9)
    val next=guard.gain(.2,.1);assertTrue(next>reduced && next<.68)
  }
}
