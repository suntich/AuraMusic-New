package com.example

import com.aura.music.data.*
import org.junit.Assert.*
import org.junit.Test

class DailyMixTest {
  private fun track(id:String)=TrackEntity(id=id,uriString="file:///$id",folderTreeUri=null,title=id,artist="A",album="B",splitArtistsPipe="|A|",genre="Jazz",trackNumber=1,year=2026,isrc="",durationMs=10000,bitrateKbps=256,sampleRateHz=44100,channels=2,bitDepth=16,codecName="AAC",bpm=110.0,initialKey=null,replayGainDb=null,embeddedLyrics=null,coverPath=null)
  @Test fun independentOfQueryOrderAndNeverPlaysCloudIds() {
    val tracks=(0..50).map{track("t$it")}+track("cloud").copy(sourceType="ONLINE")
    val history=listOf("cloud","t1","t2","t1","removed")
    val a=dailyMix(tracks,history,emptyMap(),13);val b=dailyMix(tracks.reversed(),history,emptyMap(),13)
    assertEquals(a,b);assertEquals(listOf("t1","t2"),a.frequent.map{it.id});assertFalse(a.similar.any{it.id=="t1"})
    for(list in listOf(a.frequent,a.similar,a.rediscover)){assertTrue(list.size<=25);assertFalse(list.any{it.isOnlineSource});assertEquals(list.size,list.distinctBy{it.id}.size)}
    assertTrue(dailyMix(emptyList(),history,emptyMap(),13).rediscover.isEmpty())
  }
}
