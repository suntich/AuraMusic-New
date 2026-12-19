package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aura.music.diagnostics.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class DiagnosticStorageTest {
  @Test fun captureAcknowledgeExportAndClear() = runBlocking {
    val c=ApplicationProvider.getApplicationContext<Context>();Diagnostics.clear(c)
    assertFalse(Diagnostics.pending(c)); Diagnostics.capture(c, IllegalArgumentException("token=secret"))
    assertTrue(Diagnostics.pending(c));Diagnostics.acknowledge(c);assertFalse(Diagnostics.pending(c))
    val exported=Diagnostics.archive(c)
    ZipFile(exported).use { zip ->
      assertEquals(setOf("last-crash.txt","events.txt"),zip.entries().toList().map { it.name }.toSet())
      val report=zip.getInputStream(zip.getEntry("last-crash.txt")).bufferedReader().readText()
      assertTrue(report.contains("IllegalArgumentException"));assertFalse(report.contains("secret"))
    }
    val nextExport=Diagnostics.archive(c);assertNotEquals(exported,nextExport)
    Diagnostics.clear(c);assertFalse(nextExport.exists());assertEquals("",Diagnostics.last(c));assertFalse(exported.exists())
  }
  @Test fun independentFlagsRemainOffUntilEnabled() = runBlocking {
    val c=ApplicationProvider.getApplicationContext<Context>();assertFalse(c.flag(DebugFlag.RECORD_JANK).first());c.setFlag(DebugFlag.FRAME_OVERLAY,true)
    assertTrue(c.flag(DebugFlag.FRAME_OVERLAY).first());assertFalse(c.flag(DebugFlag.RECORD_JANK).first());c.setFlag(DebugFlag.FRAME_OVERLAY,false)
  }
}
