package com.aura.automix

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class BackgroundAnalysisStrategy(val displayName: String, val subtitle: String) {
  QUEUE_PRIORITY(
    "智能队列按需优先 (推荐)",
    "仅在播放时后台轻量分析当前与接下来 2 首曲目，零卡顿、低功耗、不抢占解码资源",
  ),
  CHARGING_ONLY(
    "充电时分析当前队列",
    "充电时分析当前与接下来两首歌曲",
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

  private var helper: android.database.sqlite.SQLiteOpenHelper? = null
  @Synchronized fun init(context: Context) {
    if (helper != null) return
    helper = object : android.database.sqlite.SQLiteOpenHelper(context.applicationContext,"automix-evidence.db",null,1) {
      override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
        db.execSQL("CREATE TABLE evidence(id TEXT PRIMARY KEY, fingerprint TEXT NOT NULL, payload TEXT NOT NULL)")
      }
      override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, old: Int, new: Int) = Unit
    }
  }
  private fun publish(f: TrackAudioFeatures) {
    _features.value = (_features.value.entries.filterNot { it.key == f.trackId }.takeLast(31).associate { it.toPair() }) + (f.trackId to f)
  }
  @Synchronized fun cached(id: String, fingerprint: String): Boolean {
    val payload = helper?.readableDatabase?.rawQuery("SELECT payload FROM evidence WHERE id=? AND fingerprint=?", arrayOf(id,fingerprint))?.use {
      if(it.moveToFirst()) it.getString(0) else null
    } ?: return false.also { _features.value = _features.value-id }
    publish(json.decodeFromString<TrackAudioFeatures>(payload)); return true
  }
  @Synchronized fun put(f: TrackAudioFeatures, fingerprint: String) {
    val db = helper?.writableDatabase ?: return
    db.execSQL("INSERT OR REPLACE INTO evidence VALUES(?,?,?)",arrayOf(f.trackId,fingerprint,json.encodeToString(f)))
    db.execSQL("DELETE FROM evidence WHERE rowid NOT IN (SELECT rowid FROM evidence ORDER BY rowid DESC LIMIT 256)")
    publish(f)
  }
  @Synchronized fun clear() { helper?.writableDatabase?.delete("evidence",null,null); _features.value=emptyMap() }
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
  fun conservePower(context: Context): Boolean = runCatching {
    val capacity = context.getSystemService(android.os.BatteryManager::class.java)?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
    context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true || (capacity ?: -1) in 1..15
  }.getOrDefault(true)

  private fun fingerprint(context: Context,item: PendingAnalysisTrack): String {
    val digest=java.security.MessageDigest.getInstance("SHA-256")
    digest.update("v1|${item.uriString}|${item.durationMs}".toByteArray())
    val uri=Uri.parse(item.uriString)
    if(uri.scheme in listOf("file","content")) runCatching {
      context.contentResolver.openAssetFileDescriptor(uri,"r")?.use { fd ->
        digest.update(fd.length.toString().toByteArray()); fd.createInputStream().use { input ->
          val buf=ByteArray(32768); val n=input.read(buf); if(n>0) digest.update(buf,0,n)
        }
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
  suspend fun clearCache() = withContext(Dispatchers.IO) { queueMutex.withLock { AudioFeatureStore.clear() } }
  suspend fun analyzeQueueSlice(context: Context, tracks: List<PendingAnalysisTrack>) = withContext(Dispatchers.IO) {
    queueMutex.withLock {
      if(conservePower(context)) return@withLock
      val slice = tracks.distinctBy { it.trackId }.take(3)
      val analyzer = OnnxAudioAnalyzer(context, ModelDownloadManager(context))
      AudioFeatureStore.init(context)
      var done=0
      try {
        for(item in slice) {
          kotlinx.coroutines.currentCoroutineContext().ensureActive(); if(conservePower(context)) break
          updateProgress(done,slice.size,true)
          try {
            val key=fingerprint(context,item)
            if(!AudioFeatureStore.cached(item.trackId,key)) {
              val uri=Uri.parse(item.uriString)
              val feature=if(uri.scheme in listOf("content","file")) analyzer.analyzeTrack(item.trackId,uri,item.embeddedBpm,item.embeddedKey,item.durationMs)
                else TrackAudioFeatures(item.trackId,0.0,"",emptyList(),emptyList(),0,0,emptyList(),0f,hasReliableBpm=false)
              kotlinx.coroutines.currentCoroutineContext().ensureActive()
              AudioFeatureStore.put(feature,key)
            }
          } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch(e:Exception) { android.util.Log.w("AuraAutoMix","Queue analysis failed",e) }
          done++
        }
      } finally { updateProgress(done,slice.size,false) }
    }
  }

}

class LibraryAnalysisWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result = try {
    LibraryAnalysisScheduler.analyzeQueueSlice(applicationContext,LibraryAnalysisScheduler.pendingTracksProvider())
    Result.success()
  } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel } catch(e:Exception) { Result.failure() }
}
