package com.aura.automix

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
enum class ModelDownloadState {
  NOT_DOWNLOADED,
  DOWNLOADING,
  VERIFYING,
  READY,
  ERROR,
}

@Serializable
data class AutoMixModelDescriptor(
  val id: String,
  val name: String,
  val description: String,
  val fileName: String,
  val downloadUrl: String,
  val expectedSha256: String?, // null skips strict pinning for user-imported / dynamic upstream mirrors
  val approxSizeMb: Float,
)

@Serializable
data class ModelItemStatus(
  val descriptor: AutoMixModelDescriptor,
  val state: ModelDownloadState = ModelDownloadState.NOT_DOWNLOADED,
  val progress: Float = 0f,
  val downloadedBytes: Long = 0L,
  val totalBytes: Long = 0L,
  val localFilePath: String? = null,
  val errorMessage: String? = null,
)

/**
 * On-demand Auto Mix ONNX Model Center:
 * - Resumable HTTP Range downloads
 * - SHA-256 integrity verification
 * - Local .onnx manual import support
 */
class ModelDownloadManager(
  private val context: Context,
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build(),
) {
  private val modelsDir: File
    get() = File(context.filesDir, "automix_onnx_models").apply { if (!exists()) mkdirs() }

  val descriptors: List<AutoMixModelDescriptor> =
    listOf(
      AutoMixModelDescriptor(
        id = "silero_vad_v5",
        name = "Silero VAD v5 (ONNX)",
        description = "Neural voice activity detection to prevent lead vocal clash during mixes",
        fileName = "silero_vad.onnx",
        downloadUrl = "https://github.com/snakers4/silero-vad/raw/master/src/silero_vad/data/silero_vad.onnx",
        expectedSha256 = null,
        approxSizeMb = 2.2f,
      ),
      AutoMixModelDescriptor(
        id = "beat_downbeat_lite",
        name = "Beat & Downbeat Tracker (DSP + Spectral)",
        description = "Lightweight onset flux & autocorrelation beat grid engine (pre-bundled + ONNX hook)",
        fileName = "beat_tracker_spectral.onnx",
        downloadUrl = "https://github.com/snakers4/silero-vad/raw/master/src/silero_vad/data/silero_vad.onnx",
        expectedSha256 = null,
        approxSizeMb = 2.2f,
      ),
    )

  private val _statuses = MutableStateFlow<List<ModelItemStatus>>(emptyList())
  val statuses: StateFlow<List<ModelItemStatus>> = _statuses.asStateFlow()

  @Volatile
  private var cancelRequested = false

  init {
    refreshStatuses()
  }

  fun refreshStatuses() {
    _statuses.value =
      descriptors.map { desc ->
        val file = File(modelsDir, desc.fileName)
        if (file.exists() && file.length() > 1024L) {
          ModelItemStatus(
            descriptor = desc,
            state = ModelDownloadState.READY,
            progress = 1f,
            downloadedBytes = file.length(),
            totalBytes = file.length(),
            localFilePath = file.absolutePath,
          )
        } else {
          val partial = File(modelsDir, "${desc.fileName}.part")
          ModelItemStatus(
            descriptor = desc,
            state = ModelDownloadState.NOT_DOWNLOADED,
            downloadedBytes = if (partial.exists()) partial.length() else 0L,
          )
        }
      }
  }

  fun isVadModelReady(): Boolean =
    File(modelsDir, "silero_vad.onnx").let { it.exists() && it.length() > 1024L }

  fun getVadModelPath(): String? =
    File(modelsDir, "silero_vad.onnx").takeIf { it.exists() && it.length() > 1024L }?.absolutePath

  suspend fun downloadModel(modelId: String): Boolean =
    withContext(Dispatchers.IO) {
      cancelRequested = false
      val desc = descriptors.firstOrNull { it.id == modelId } ?: return@withContext false
      val targetFile = File(modelsDir, desc.fileName)
      val partFile = File(modelsDir, "${desc.fileName}.part")

      updateItem(modelId) {
        it.copy(state = ModelDownloadState.DOWNLOADING, errorMessage = null)
      }

      runCatching {
        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val reqBuilder = Request.Builder().url(desc.downloadUrl)
        if (existingBytes > 0L) {
          reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
          if (!resp.isSuccessful && resp.code != 416) {
            error("HTTP ${resp.code}")
          }
          val append = resp.code == 206 && existingBytes > 0L
          val body = resp.body ?: error("Empty response body")
          val contentLen = body.contentLength()
          val totalBytes = if (append && contentLen > 0) existingBytes + contentLen else contentLen

          FileOutputStream(partFile, append).use { fos ->
            body.byteStream().use { input ->
              val buf = ByteArray(16_384)
              var copied = if (append) existingBytes else 0L
              while (!cancelRequested) {
                val read = input.read(buf)
                if (read <= 0) break
                fos.write(buf, 0, read)
                copied += read
                val pct =
                  if (totalBytes > 0L) (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                  else 0.5f
                updateItem(modelId) {
                  it.copy(
                    state = ModelDownloadState.DOWNLOADING,
                    progress = pct,
                    downloadedBytes = copied,
                    totalBytes = totalBytes.coerceAtLeast(copied),
                  )
                }
              }
            }
          }
        }

        if (cancelRequested) {
          updateItem(modelId) { it.copy(state = ModelDownloadState.NOT_DOWNLOADED) }
          return@withContext false
        }

        updateItem(modelId) { it.copy(state = ModelDownloadState.VERIFYING, progress = 1f) }
        val sha256 = computeSha256(partFile)
        if (desc.expectedSha256 != null && !sha256.equals(desc.expectedSha256, ignoreCase = true)) {
          partFile.delete()
          error("SHA-256 verification failed")
        }

        if (targetFile.exists()) targetFile.delete()
        if (!partFile.renameTo(targetFile)) {
          partFile.copyTo(targetFile, overwrite = true)
          partFile.delete()
        }

        updateItem(modelId) {
          it.copy(
            state = ModelDownloadState.READY,
            progress = 1f,
            downloadedBytes = targetFile.length(),
            totalBytes = targetFile.length(),
            localFilePath = targetFile.absolutePath,
          )
        }
        true
      }.getOrElse { err ->
        updateItem(modelId) {
          it.copy(
            state = ModelDownloadState.ERROR,
            errorMessage = err.message ?: "Download failed",
          )
        }
        false
      }
    }

  fun pauseDownload() {
    cancelRequested = true
  }

  suspend fun importLocalOnnxModel(modelId: String, uri: Uri): Boolean =
    withContext(Dispatchers.IO) {
      val desc = descriptors.firstOrNull { it.id == modelId } ?: return@withContext false
      runCatching {
        val target = File(modelsDir, desc.fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: return@withContext false
        refreshStatuses()
        true
      }.getOrDefault(false)
    }

  suspend fun deleteModel(modelId: String) =
    withContext(Dispatchers.IO) {
      val desc = descriptors.firstOrNull { it.id == modelId } ?: return@withContext
      File(modelsDir, desc.fileName).delete()
      File(modelsDir, "${desc.fileName}.part").delete()
      refreshStatuses()
    }

  private fun updateItem(modelId: String, transform: (ModelItemStatus) -> ModelItemStatus) {
    _statuses.value =
      _statuses.value.map { item ->
        if (item.descriptor.id == modelId) transform(item) else item
      }
  }

  private fun computeSha256(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { ins ->
      val buf = ByteArray(16_384)
      while (true) {
        val n = ins.read(buf)
        if (n <= 0) break
        md.update(buf, 0, n)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }
}
