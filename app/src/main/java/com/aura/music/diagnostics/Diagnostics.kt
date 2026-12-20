package com.aura.music.diagnostics

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.AtomicFile
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Diagnostics {
  val events = EventBuffer()
  private val crashing = AtomicBoolean()
  private fun report(c: Context) = File(c.noBackupFilesDir, "last-crash.txt")
  private fun marker(c: Context) = File(c.noBackupFilesDir, "crash-notice")
  fun install(c: Context) {
    val previous = Thread.getDefaultUncaughtExceptionHandler() ?: return
    val writer = Executors.newSingleThreadExecutor { Thread(it,"aura-crash-writer").apply { isDaemon=true } }
    events.record(Event.START)
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
      try {
        if (crashing.compareAndSet(false,true)) writer.submit {
          capture(c,error)
        }.get(1200,TimeUnit.MILLISECONDS)
      } catch (_: Throwable) { /* Crash capture must not prevent the OS crash handler. */ }
      finally { previous.uncaughtException(thread,error) }
    }
  }
  /** Worker-thread only: no arbitrary exception messages enter this file. */
  internal fun capture(c:Context,error:Throwable) {
    events.record(Event.FAILURE)
    val file = AtomicFile(report(c)); val out = file.startWrite()
    try {
      val text = buildString {
        appendLine("${System.currentTimeMillis()} ERROR ${Build.MODEL} Android ${Build.VERSION.SDK_INT} ${BuildConfig.VERSION_NAME} ${BuildConfig.REVISION}")
        append(safeTrace(error)); events.lines.value.forEach { appendLine(it) }
      }; out.write(text.toByteArray()); file.finishWrite(out); marker(c).createNewFile()
    } catch(t: Throwable) { file.failWrite(out); throw t }
  }
  suspend fun pending(c: Context) = withContext(Dispatchers.IO) { marker(c).isFile && report(c).isFile }
  suspend fun acknowledge(c: Context) = withContext(Dispatchers.IO) { marker(c).delete() }
  suspend fun last(c: Context) = withContext(Dispatchers.IO) {
    val file = report(c); if(file.isFile && file.length() in 1..512_000) file.readText() else ""
  }
  suspend fun clear(c: Context) = withContext(Dispatchers.IO) {
    for (f in listOf(report(c),marker(c)) + File(c.cacheDir,"diagnostic-share").listFiles().orEmpty().filter { it.isFile }) check(!f.exists() || f.delete())
    events.clear()
  }
  internal suspend fun archive(c:Context) = withContext(Dispatchers.IO) {
      val dir = File(c.cacheDir,"diagnostic-share"); check(dir.isDirectory || dir.mkdirs())
      // A grant for an earlier export must never expose a later crash report.
      dir.listFiles().orEmpty().filter { it.isFile }.sortedByDescending { it.lastModified() }.drop(3).forEach { it.delete() }
      val archive = File.createTempFile("aura-", ".zip", dir)
      ZipOutputStream(archive.outputStream()).use { zip ->
        val crash=last(c)
        if(crash.isNotBlank()){ zip.putNextEntry(ZipEntry("last-crash.txt"));zip.write(crash.toByteArray());zip.closeEntry() }
        zip.putNextEntry(ZipEntry("events.txt"));zip.write(events.lines.value.joinToString("\n").toByteArray());zip.closeEntry()
      }
      archive
  }
  suspend fun share(c: Context) {
    val uri = withContext(Dispatchers.IO) { FileProvider.getUriForFile(c,"${c.packageName}.diagnostics",archive(c)) }
    val send=Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM,uri)
      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData=android.content.ClipData.newRawUri("diagnostics",uri)
    c.startActivity(Intent.createChooser(send,null))
  }
}
