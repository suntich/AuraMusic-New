package com.aura.audio

/** Previous is a track command, not a seek command. Remember actual random picks. */
class PreviousTrackNavigator {
  private val history = ArrayDeque<Pair<Int,String>>()
  fun clear() = history.clear()
  fun record(index:Int, id:String) {
    if(history.size == 128) history.removeFirst()
    history.addLast(index to id)
  }
  fun previous(queue:List<PlayableTrack>,current:Int,shuffle:Boolean):Int? {
    if(queue.isEmpty()) return null
    while(shuffle && history.isNotEmpty()) {
      val (index,id)=history.removeLast()
      if(index!=current && queue.getOrNull(index)?.id==id) return index
      val relocated=queue.indices.firstOrNull { it!=current && queue[it].id==id }
      if(relocated!=null) return relocated
    }
    return if(current in 1..queue.lastIndex) current-1 else queue.lastIndex
  }
}
