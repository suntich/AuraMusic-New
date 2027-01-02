package com.example

import com.aura.music.qq.*
import org.junit.Assert.*
import org.junit.Test

class QqQuickSearchTest {
  @Test fun resultsStayInTheirOwnCategory() {
    val raw="""{"code":0,"data":{"album":{"itemlist":[{"mid":"A1","name":"Blue"}]},"song":{"itemlist":[{"mid":"S1","name":"Blue","singer":"Test"}]},"singer":{"itemlist":[{"mid":"P1","name":"Blue"}]}}}"""
    assertEquals("S1",parseQuickSearch(raw,QqSearchType.SONG).single().track!!.songMid)
    assertEquals("A1",parseQuickSearch(raw,QqSearchType.ALBUM).single().mid)
    assertNull(parseQuickSearch(raw,QqSearchType.ARTIST).single().track)
  }
}
