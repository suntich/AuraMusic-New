package com.aura.automix

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aura.taglib.TagLibHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Shared persistent feature cache + WorkManager background analyzer for silent library indexing.
 */
object AudioFeatureStore {
  private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
  private val _features = MutableStateFlow<Map<String, TrackAudioFeatures>>(emptyMap())
  val features: StateFlow<Map<String, TrackAudioFeatures>> = _features.asStateFlow()

  private var storeFile: File? = null

  fun init(context: Context) {
    val file = File(context.filesDir, "automix_features.json")
    storeFile = file
    if (file.exists()) {
      runCatching {
        val list = json.decodeFromString<List<TrackAudioFeatures>>(file.readText())
        _features.value = list.associateBy { it.trackId }
      }
    }
  }

  fun put(feature: TrackAudioFeatures) {
    val next = _features.value + (feature.trackId to feature)
    _features.value = next
    storeFile?.let { file ->
      runCatching { file.writeText(json.encodeToString(next.values.toList())) }
    }
  }

  fun get(trackId: String): TrackAudioFeatures? = _features.value[trackId]
}

data class PendingAnalysisTrack(
  val trackId: String,
  val uriString: String,
  val embeddedBpm: Double? = null,
  val embeddedKey: String? = null,
  val durationMs: Long = 0L,
)

object LibraryAnalysisScheduler {
  @Volatile
  var pendingTracksProvider: () -> List<PendingAnalysisTrack> = { emptyList() }

  private val _isAnalyzing = MutableStateFlow(false)
  val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

  private val _progress = MutableStateFlow(0 to 0)
  val progress: StateFlow<Pair<Int, Int>> = _progress.asStateFlow()

  internal fun updateProgress(done: Int, total: Int, running: Boolean) {
    _progress.value = done to total
    _isAnalyzing.value = running
  }

  fun enqueue(context: Context) {
    val req = OneTimeWorkRequestBuilder<LibraryAnalysisWorker>().build()
    WorkManager.getInstance(context).enqueueUniqueWork(
      "aura_automix_library_analysis",
      ExistingWorkPolicy.KEEP,
      req,
    )
  }
}

class LibraryAnalysisWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    AudioFeatureStore.init(applicationContext)
    val modelManager = ModelDownloadManager(applicationContext)
    val analyzer = OnnxAudioAnalyzer(applicationContext, modelManager)
    val candidates =
      LibraryAnalysisScheduler.pendingTracksProvider().filter {
        AudioFeatureStore.get(it.trackId) == null
      }
    if (candidates.isEmpty()) {
      LibraryAnalysisScheduler.updateProgress(0, 0, false)
      return Result.success()
    }

    LibraryAnalysisScheduler.updateProgress(0, candidates.size, true)
    candidates.forEachIndexed { idx, item ->
      if (isStopped) {
        LibraryAnalysisScheduler.updateProgress(idx, candidates.size, false)
        return Result.retry()
      }
      val uri = Uri.parse(item.uriString)
      val tagBpm =
        item.embeddedBpm ?: if (uri.scheme == "content") {
          TagLibHelper.readMetadata(applicationContext, uri)?.bpm
        } else null
      val tagKey =
        item.embeddedKey ?: if (uri.scheme == "content") {
          TagLibHelper.readMetadata(applicationContext, uri)?.initialKey
        } else null

      val feature =
        analyzer.analyzeTrack(
          trackId = item.trackId,
          uri = uri,
          embeddedBpm = tagBpm,
          embeddedKey = tagKey,
          knownDurationMs = item.durationMs,
        )
      AudioFeatureStore.put(feature)
      LibraryAnalysisScheduler.updateProgress(idx + 1, candidates.size, true)
    }

    LibraryAnalysisScheduler.updateProgress(candidates.size, candidates.size, false)
    return Result.success()
  }
}
