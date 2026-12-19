package com.aura.music.ui.browse

import android.os.Build
import androidx.compose.runtime.*
import com.aura.music.data.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

internal data class SearchSpelling(val original:String,val roman:String,val initials:String) {
  fun matches(key:String)=original.contains(key) || roman.contains(key) || initials.startsWith(key)
}
internal fun foldSearch(input:String)=Normalizer.normalize(input,Normalizer.Form.NFKC).lowercase(Locale.ROOT).filterNot(Char::isWhitespace)

/** ICU is accessed by one worker per index, never by the scrolling UI or per keystroke. */
internal class SpellingBuilder {
  private val transliterate:(String)->String = if(Build.VERSION.SDK_INT>=29) icuConverter() else { value->value }
  @androidx.annotation.RequiresApi(29)
  private fun icuConverter():(String)->String {
    val icu=runCatching { android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
    return { value->icu?.transliterate(value) ?: value }
  }
  fun spelling(text:String):SearchSpelling {
    val bounded=text.take(1024)
    val latin=transliterate(Normalizer.normalize(bounded,Normalizer.Form.NFKC)).lowercase(Locale.ROOT)
    val initials=buildString { var first=true;for(c in latin){if(c.isLetterOrDigit()){if(first)append(c);first=false}else first=true} }
    return SearchSpelling(foldSearch(bounded),foldSearch(latin),initials)
  }
}

@Composable internal fun rememberPhonetics(tracks:List<TrackEntity>):Map<String,SearchSpelling> {
  val result by produceState<Map<String,SearchSpelling>>(emptyMap(),tracks){
    value=withContext(Dispatchers.Default){
      val builder=SpellingBuilder();val index=HashMap<String,SearchSpelling>()
      tracks.forEach { t->ensureActive();for(text in listOf(t.title,t.artist,t.album,t.splitArtistsPipe)) index.getOrPut(text){builder.spelling(text)} }
      index
    }
  }
  return result
}
