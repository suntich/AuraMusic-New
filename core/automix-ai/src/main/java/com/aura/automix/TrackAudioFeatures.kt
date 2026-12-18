package com.aura.automix

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class VocalInterval(
  val startMs: Long,
  val endMs: Long,
)

@Serializable
data class TrackAudioFeatures(
  val trackId: String,
  val bpm: Double,
  val camelotKey: String,
  val beatTimestampsMs: List<Long>,
  val downbeatIndices: List<Int>,
  val introCueMs: Long,
  val outroCueMs: Long,
  val vocalIntervals: List<VocalInterval>,
  val avgEnergy: Float,
  val usedOnnxVad: Boolean = false,
  val confidence: Double = 0.0,
  val tailBpm: Double = 0.0,
  val tailConfidence: Double = 0.0,
  val tailBeats: List<Long> = emptyList(),
  val tailDownbeats: List<Long> = emptyList(),
  val hasReliableBpm: Boolean = true,
)

/**
 * Camelot Wheel harmonic mixing helper (`1A`..`12B`).
 */
object CamelotWheel {
  // Pitch class (0=C, 1=C#, ..., 11=B) -> Major (B) and Minor (A) Camelot codes
  private val majorCamelot = arrayOf("8B", "3B", "10B", "5B", "12B", "7B", "2B", "9B", "4B", "11B", "6B", "1B")
  private val minorCamelot = arrayOf("5A", "12A", "7A", "2A", "9A", "4A", "11A", "6A", "1A", "8A", "3A", "10A")

  fun fromPitchClass(pitchClass: Int, isMajor: Boolean): String {
    val idx = ((pitchClass % 12) + 12) % 12
    return if (isMajor) majorCamelot[idx] else minorCamelot[idx]
  }

  fun normalizeKeyTag(rawKey: String?): String? {
    if (rawKey.isNullOrBlank()) return null
    val trimmed = rawKey.trim().uppercase()
    if (Regex("""^(1[0-2]|[1-9])[AB]$""").matches(trimmed)) return trimmed
    val rootMap =
      mapOf(
        "C" to 0, "C#" to 1, "DB" to 1, "D" to 2, "D#" to 3, "EB" to 3,
        "E" to 4, "F" to 5, "F#" to 6, "GB" to 6, "G" to 7, "G#" to 8,
        "AB" to 8, "A" to 9, "A#" to 10, "BB" to 10, "B" to 11,
      )
    val isMinor = trimmed.endsWith("M") || trimmed.contains("MIN")
    val root = trimmed.replace("MIN", "").replace("MAJ", "").replace("M", "").trim()
    val pc = rootMap[root] ?: return null
    return fromPitchClass(pc, !isMinor)
  }

  fun isHarmonicCompatible(keyA: String, keyB: String): Boolean {
    val numA = keyA.dropLast(1).toIntOrNull() ?: return true
    val modeA = keyA.lastOrNull() ?: return true
    val numB = keyB.dropLast(1).toIntOrNull() ?: return true
    val modeB = keyB.lastOrNull() ?: return true
    if (numA == numB) return true // Same key or relative major/minor (8A <-> 8B)
    if (modeA == modeB) {
      val diff = abs(numA - numB)
      return diff == 1 || diff == 11 // Adjacent step on Camelot circle
    }
    return false
  }
}

