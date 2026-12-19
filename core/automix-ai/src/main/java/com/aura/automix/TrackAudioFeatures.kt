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

  private val wheelCode = Regex("""(?:1[0-2]|[1-9])[AB]""")
  private val noteTag = Regex("""([A-Ga-g])([#♯b♭]?)\s*(major|minor|maj|min|m)?""",RegexOption.IGNORE_CASE)
  fun normalizeKeyTag(rawKey:String?):String? {
    val tag=rawKey?.trim() ?: return null
    val code=tag.uppercase(java.util.Locale.ROOT)
    if(wheelCode.matches(code))return code
    val match=noteTag.matchEntire(tag) ?: return null
    val (note,accidental,mode)=match.destructured
    val natural=when(note.uppercase(java.util.Locale.ROOT)){"C"->0;"D"->2;"E"->4;"F"->5;"G"->7;"A"->9;else->11}
    val shift=when(accidental){"#","♯"->1;""->0;else->-1}
    return fromPitchClass(natural+shift, mode!="m" && !mode.startsWith("min",ignoreCase=true))
  }

  fun isHarmonicCompatible(keyA: String, keyB: String): Boolean {
    val a=normalizeKeyTag(keyA) ?: return false
    val b=normalizeKeyTag(keyB) ?: return false
    val numA=a.dropLast(1).toInt(); val modeA=a.last()
    val numB=b.dropLast(1).toInt(); val modeB=b.last()
    if (numA == numB) return true // Same key or relative major/minor (8A <-> 8B)
    if (modeA == modeB) {
      val diff = abs(numA - numB)
      return diff == 1 || diff == 11 // Adjacent step on Camelot circle
    }
    return false
  }
}

