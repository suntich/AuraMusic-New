package com.example

import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.ui.VocalFocusIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlapVoiceTest {
  @Test fun anchorSurvivesConcurrentHarmonyAndSeek() {
    val index=VocalFocusIndex(listOf(LyricLine("a",0,3500,"lead"),LyricLine("b",1000,2000,"echo"),LyricLine("c",1500,4200,"duet")))
    for(t in listOf(0L,1500L,2700L)) assertEquals(0,index.at(t))
    assertEquals(2,index.at(3500));assertEquals(0,index.at(1600))
  }
}
