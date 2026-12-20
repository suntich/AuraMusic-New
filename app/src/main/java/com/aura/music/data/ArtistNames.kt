package com.aura.music.data

import java.util.Locale

/** One direct alias per line. Reject conflicting/cyclic mappings rather than partially saving. */
internal fun parseArtistAliases(text:String):Map<String,String>? {
  val map=linkedMapOf<String,String>()
  for(line in text.lineSequence().filter { it.isNotBlank() }) {
    val pair=line.split('='); if(pair.size!=2) return null
    val key=pair[0].trim().lowercase(Locale.ROOT);val name=pair[1].trim()
    if(key.isEmpty() || name.isEmpty() || '|' in line || key.length>200 || name.length>200) return null
    if(map.put(key,name)?.let { it!=name }==true) return null
  }
  return map.takeUnless { m->m.any { (key,name)->name.lowercase(Locale.ROOT).let { it!=key && it in m } } }
}
internal fun TrackEntity.artistNames()=splitArtistsPipe.split('|').filter(String::isNotBlank).ifEmpty { listOf(artist) }
