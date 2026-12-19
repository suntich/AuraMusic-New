package com.aura.music.data

import com.aura.automix.TrackAudioFeatures
import kotlin.math.abs

internal data class DailyMix(val frequent:List<TrackEntity>,val rediscover:List<TrackEntity>,val similar:List<TrackEntity>)

/** Recent event IDs are newest first. No network, writes or fabricated listen durations. */
internal fun dailyMix(tracks:List<TrackEntity>,history:List<String>,analysis:Map<String,TrackAudioFeatures>,day:Long):DailyMix {
  val local=tracks.asSequence().filter { !it.isOnlineSource }.distinctBy { it.id }.toList()
  val byId=local.associateBy {it.id};val plays=history.mapNotNull(byId::get)
  val counts=plays.groupingBy {it.id}.eachCount();val recency=plays.map { it.id }.distinct().withIndex().associate { it.value to it.index }
  fun noise(t:TrackEntity):Int { var x=t.id.hashCode() xor day.toInt();x=(x xor (x ushr 16))*0x45d9f3b;return x xor (x ushr 16) }
  val stable=compareBy<TrackEntity>({noise(it)},{it.id})
  val frequent=local.filter { it.id in counts }.sortedWith(compareByDescending<TrackEntity>{ counts[it.id] }.then(stable)).take(25)
  val rediscover=local.sortedWith(compareByDescending<TrackEntity>{ recency[it.id] ?: Int.MAX_VALUE }.then(stable)).take(25)
  val seed=plays.firstOrNull() ?: local.minWithOrNull(stable)
  val similar=if(seed==null) emptyList() else {
    fun tempo(t:TrackEntity)= (analysis[t.id]?.bpm ?: t.bpm)?.takeIf { it.isFinite() && it in 40.0..220.0 }
    val bpm=tempo(seed);val energy=analysis[seed.id]?.avgEnergy
    fun score(t:TrackEntity):Double {
      var score=if(seed.genre.isNotBlank() && seed.genre.equals(t.genre,true)) 2.0 else 0.0
      val other=tempo(t);if(bpm!=null && other!=null) score+=(1.0-abs(bpm-other)/50.0).coerceAtLeast(0.0)
      val e=analysis[t.id]?.avgEnergy;if(e!=null && energy!=null && e.isFinite() && energy.isFinite())score+=(1.0-abs(e-energy)).coerceIn(0.0,1.0)
      return score
    }
    local.filter {it.id!=seed.id}.map{it to score(it)}.filter {it.second>0.0}.sortedWith(compareByDescending<Pair<TrackEntity,Double>>{it.second}.thenComparator{a,b->stable.compare(a.first,b.first)}).take(25).map{it.first}
  }
  return DailyMix(frequent,rediscover,similar)
}
