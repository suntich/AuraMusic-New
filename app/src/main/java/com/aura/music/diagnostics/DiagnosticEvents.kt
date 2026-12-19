package com.aura.music.diagnostics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Event(val level: String) { START("INFO"), FOREGROUND("INFO"), BACKGROUND("INFO"), JANK("WARN"), FAILURE("ERROR") }

/** No free-form input: URLs, plugin messages, file paths and headers cannot enter the buffer. */
class EventBuffer {
  private val data = MutableStateFlow<List<String>>(emptyList())
  val lines = data.asStateFlow()
  @Synchronized fun record(event: Event, time: Long = System.currentTimeMillis()) {
    data.value = (data.value + "$time ${event.level} ${event.name}").takeLast(200)
  }
  @Synchronized fun clear() { data.value = emptyList() }
}

internal fun safeTrace(error: Throwable): String = buildString {
  var current: Throwable? = error
  repeat(8) {
    val e = current ?: return@buildString
    appendLine(e.javaClass.name)
    for (frame in e.stackTrace.take(80)) {
      // File names and exception messages may contain user input. Only keep JVM identifiers.
      if (frame.className.matches(symbol) && frame.methodName.matches(symbol))
        appendLine("  ${frame.className}.${frame.methodName}:${frame.lineNumber}")
    }
    current = e.cause
  }
}
private val symbol = Regex("[a-zA-Z0-9_.$<>-]{1,200}")
