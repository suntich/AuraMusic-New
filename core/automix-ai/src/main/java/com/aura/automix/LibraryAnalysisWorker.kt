package com.aura.automix

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aura.taglib.TagLibHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

enum class BackgroundAnalysisStrategy(val displayName: String, val subtitle: String) {
  QUEUE_PRIORITY(
    "智能队列按需优先 (推荐)",
    "仅在播放时后台轻量分析当前与接下来 2 首曲目，零卡顿、低功耗、不抢占解码资源",
  ),
  CHARGING_ONLY(
    "仅充电闲置时全库分析",
    "仅在设备连接电源且系统闲置时自动分析全部歌曲的 BPM 与 Camelot 和声",
  ),
  MANUAL_ONLY(
    "仅手动触发",
    "关闭一切自动后台音频解码，仅在点击「分析」按钮时手动运行",
  ),
}

/**
 * Shared persistent feature cache + WorkManager background analyzer with debounced persistence.
 */
object AudioFeatureStore {
  private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
  private val _features = MutableStateFlow<Map<String, TrackAudioFeatures>>(emptyMap())
  val features: StateFlow<Map<String, TrackAudioFeatures>> = _features.asStateFlow()

  private var storeFile: File? = null
  private var dirtyCount = 0

  fun init(context: Context) {
    val file = File(context.filesDir, "automix_features.json")
    storeFile = file
    if (file.exists() && _features.value.isEmpty()) {
      runCatching {
        val list = json.decodeFromString<List<TrackAudioFeatures>>(file.readText())
        _features.value = list.associateBy { it.trackId }
      }
    }
  }

  fun put(feature: TrackAudioFeatures, persistNow: Boolean = true) {
    val next = _features.value + (feature.trackId to feature)
    _features.value = next
    dirtyCount++
    if (persistNow || dirtyCount >= 5) {
      flush()
    }
  }

  fun flush() {
    val snapshot = _features.value
    dirtyCount = 0
    storeFile?.let { file ->
      runCatching { file.writeText(json.encodeToString(snapshot.values.toList())) }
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

  private val queueMutex = Mutex()
  private val _isAnalyzing = MutableStateFlow(false)
  val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

  private val _progress = MutableStateFlow(0 to 0)
  val progress: StateFlow<Pair<Int, Int>> = _progress.asStateFlow()

  internal fun updateProgress(done: Int, total: Int, running: Boolean) {
    _progress.value = done to total
    _isAnalyzing.value = running
  }

  fun enqueue(context: Context, requiresCharging: Boolean = false) {
    val constraints =
      Constraints.Builder()
        .setRequiresCharging(requiresCharging)
        .setRequiresBatteryNotLow(true)
        .build()
    val req =
      OneTimeWorkRequestBuilder<LibraryAnalysisWorker>()
        .setConstraints(constraints)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
      "aura_automix_library_analysis",
      ExistingWorkPolicy.KEEP,
      req,
    )
  }

  fun cancelAll(context: Context) {
    WorkManager.getInstance(context).cancelUniqueWork("aura_automix_library_analysis")
    _isAnalyzing.value = false
  }

  /**
   * On-demand analyzer for current + next queued tracks (including forced next-track analysis
   * independent of background strategy). Wraps all decode/inference steps in error guards so
   * failures log and never interrupt active playback.
   */
  suspend fun analyzeQueueSlice(context: Context, tracks: List<PendingAnalysisTrack>) =
    withContext(Dispatchers.IO) {
      val missing = tracks.filter { AudioFeatureStore.get(it.trackId) == null }.take(3)
      if (missing.isEmpty()) return@withContext
      runCatching {
        queueMutex.withLock {
          AudioFeatureStore.init(context)
          val modelManager = ModelDownloadManager(context)
          val analyzer = OnnxAudioAnalyzer(context, modelManager)
          for (item in missing) {
            if (AudioFeatureStore.get(item.trackId) != null) continue
            runCatching {
              val uri = Uri.parse(item.uriString)
              val feature =
                analyzer.analyzeTrack(
                  trackId = item.trackId,
                  uri = uri,
                  embeddedBpm = item.embeddedBpm,
                  embeddedKey = item.embeddedKey,
                  knownDurationMs = item.durationMs,
                )
              AudioFeatureStore.put(feature, persistNow = false)
            }.onFailure { err ->
              runCatching { android.util.Log.w("AuraAutoMix", "Queue track analysis failed for ${item.trackId}: ${err.message}") }
            }
          }
          AudioFeatureStore.flush()
        }
      }.onFailure { err ->
        runCatching { android.util.Log.w("AuraAutoMix", "analyzeQueueSlice failed safely: ${err.message}") }
      }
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
        AudioFeatureStore.flush()
        LibraryAnalysisScheduler.updateProgress(idx, candidates.size, false)
        return Result.retry()
      }
      val uri = Uri.parse(item.uriString)
      val tagBpm =
        item.embeddedBpm ?: if (uri.scheme == "content") {
          TagLibHelper.readMetadata(applicationContext, uri, readPictures = false)?.bpm
        } else null
      val tagKey =
        item.embeddedKey ?: if (uri.scheme == "content") {
          TagLibHelper.readMetadata(applicationContext, uri, readPictures = false)?.initialKey
        } else null

      val feature =
        analyzer.analyzeTrack(
          trackId = item.trackId,
          uri = uri,
          embeddedBpm = tagBpm,
          embeddedKey = tagKey,
          knownDurationMs = item.durationMs,
        )
      AudioFeatureStore.put(feature, persistNow = false)
      LibraryAnalysisScheduler.updateProgress(idx + 1, candidates.size, true)
    }

    AudioFeatureStore.flush()
    LibraryAnalysisScheduler.updateProgress(candidates.size, candidates.size, false)
    return Result.success()
  }
}
