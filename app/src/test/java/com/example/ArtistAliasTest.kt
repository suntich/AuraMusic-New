package com.example

import com.aura.music.data.parseArtistAliases
import com.aura.taglib.SmartArtistSplitter
import org.junit.Assert.*
import org.junit.Test

class ArtistAliasTest {
  @Test fun canonicalCreditsPreserveBandNames(){
    val aliases=parseArtistAliases("Guest=艺人\nAC/DC=乐队")!!
    assertEquals(listOf("乐队","艺人"),SmartArtistSplitter.split("AC/DC FEAT. guest / 艺人",aliases=aliases))
  }
  @Test fun rejectAmbiguity(){ for(text in listOf("a=b\nb=a","a=b\nA=c","a=","a=b|c")) assertNull(parseArtistAliases(text)) }
}
