package com.example

import com.aura.music.diagnostics.*
import org.junit.Assert.*
import org.junit.Test

class DiagnosticsTest {
  @Test fun boundedHistoryAndClear() {
    val b=EventBuffer(); repeat(230){b.record(Event.JANK,it.toLong())}
    assertEquals(200,b.lines.value.size);assertEquals("30 WARN JANK",b.lines.value.first()); b.clear();assertTrue(b.lines.value.isEmpty())
  }
  @Test fun reportNeverIncludesExceptionMessagesOrPaths() {
    val e=IllegalStateException("Bearer secret",IllegalArgumentException("Cookie=secret"));e.stackTrace=arrayOf(StackTraceElement("a.Safe","play","/home/person/example",12))
    val trace=safeTrace(e);assertTrue(trace.contains("a.Safe.play:12"));assertFalse(trace.contains("secret"));assertFalse(trace.contains("person"));assertTrue(trace.contains("IllegalArgumentException"))
  }
}
