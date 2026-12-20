package com.aura.music.data

import kotlin.math.abs

enum class LibrarySourceTab {
  LOCAL,
  ONLINE,
  ALL,
}

enum class LibrarySortOption {
  ADDED_AT_DESC,
  TITLE_ASC,
  ARTIST_ASC,
  ALBUM_ASC,
  DURATION_ASC,
}

data class LibraryDisplayTrack(
  val track: TrackEntity,
  val hasLocal: Boolean,
  val hasOnline: Boolean,
)

object TrackDedupHelper {
  private val bracketSuffixRegex = Regex("[（(【\\[][^()（）【】\\[\\]]*[)）】\\]]")
  private val featSuffixRegex = Regex("\\s+(feat\\.|ft\\.|featuring|with)\\s+.*$", RegexOption.IGNORE_CASE)
  private val nonWordRegex = Regex("[\\s\\p{Punct}\\p{IsPunctuation}　]+")

  fun normalizeText(raw: String): String {
    if (raw.isBlank()) return ""
    val halfWidth =
      buildString(raw.length) {
        for (ch in raw) {
          when (ch) {
            in '\uFF01'..'\uFF5E' -> append((ch.code - 0xFEE0).toChar())
            '\u3000' -> append(' ')
            else -> append(ch)
          }
        }
      }
    val stripped =
      halfWidth
        .replace(bracketSuffixRegex, " ")
        .replace(featSuffixRegex, "")
        .lowercase()
    return stripped.replace(nonWordRegex, "").trim()
  }

  /**
   * 全部歌曲页合并去重：
   * 规范化 title + artist，且时长差在 ±3000ms 内视为同一首歌，
   * 合并为一条记录并保留本地/在线双源标识，优先使用本地音源播放。
   */
  fun deduplicateAllTracks(tracks: List<TrackEntity>): List<LibraryDisplayTrack> {
    if (tracks.isEmpty()) return emptyList()
    val groups = LinkedHashMap<String, MutableList<TrackEntity>>(tracks.size)
    val buckets = ArrayList<MutableList<TrackEntity>>(tracks.size)

    for (track in tracks) {
      val normTitle = normalizeText(track.title)
      val normArtist = normalizeText(track.artist)
      val baseKey = "$normTitle|$normArtist"
      val existing = groups[baseKey]
      if (existing == null) {
        val group = mutableListOf(track)
        groups[baseKey] = group
        buckets.add(group)
      } else {
        val durationMatches =
          existing.any { candidate ->
            track.durationMs <= 0L ||
              candidate.durationMs <= 0L ||
              abs(track.durationMs - candidate.durationMs) <= 3000L
          }
        if (durationMatches) {
          existing.add(track)
        } else {
          // Different duration (>3s): keep separate under disambiguated key
          val durBucketKey = "$baseKey|${track.durationMs / 4000L}"
          val sub = groups[durBucketKey]
          if (sub == null) {
            val group = mutableListOf(track)
            groups[durBucketKey] = group
            buckets.add(group)
          } else {
            sub.add(track)
          }
        }
      }
    }

    return buckets.map { group ->
      var hasLocal = false
      var hasOnline = false
      var localBest: TrackEntity? = null
      var onlineBest: TrackEntity? = null
      for (t in group) {
        if (t.isOnlineSource) {
          hasOnline = true
          if (onlineBest == null) onlineBest = t
        } else {
          hasLocal = true
          if (localBest == null) localBest = t
        }
      }
      val primary = localBest ?: onlineBest ?: group.first()
      LibraryDisplayTrack(
        track = primary,
        hasLocal = hasLocal,
        hasOnline = hasOnline,
      )
    }
  }

  fun filterAndSort(
    tracks: List<TrackEntity>,
    sourceTab: LibrarySourceTab,
    sortOption: LibrarySortOption,
    sortKey:(String)->String = { it.lowercase() },
  ): List<LibraryDisplayTrack> {
    val displayList =
      when (sourceTab) {
        LibrarySourceTab.LOCAL ->
          tracks.filter { it.sourceType == TrackSourceType.LOCAL }
            .map { LibraryDisplayTrack(track = it, hasLocal = true, hasOnline = false) }
        LibrarySourceTab.ONLINE ->
          tracks.filter { it.sourceType == TrackSourceType.ONLINE }
            .map { LibraryDisplayTrack(track = it, hasLocal = false, hasOnline = true) }
        LibrarySourceTab.ALL -> deduplicateAllTracks(tracks)
      }

    return when (sortOption) {
      LibrarySortOption.ADDED_AT_DESC -> displayList.sortedByDescending { it.track.addedAtMs }
      LibrarySortOption.TITLE_ASC -> displayList.sortedBy { sortKey(it.track.title) }
      LibrarySortOption.ARTIST_ASC -> displayList.sortedBy { sortKey(it.track.artist) }
      LibrarySortOption.ALBUM_ASC -> displayList.sortedBy { sortKey(it.track.album) }
      LibrarySortOption.DURATION_ASC -> displayList.sortedBy { it.track.durationMs }
    }
  }

  fun indexInitialFor(text: String): Char {
    val first = text.trim().firstOrNull() ?: return '#'
    val upper = first.uppercaseChar()
    return if (upper in 'A'..'Z') upper else '#'
  }
}
