package com.aura.lyrics.ui

import com.aura.lyrics.model.LyricLine

/** Accessible announcement text for the current line (plus optional translation). */
fun lyricAccessibilityLineText(
  lines: List<LyricLine>,
  activeIndex: Int,
  emptyLabel: String,
): String {
  val current = if (activeIndex in lines.indices) lines[activeIndex] else null
  return current?.let { line ->
    buildString {
      append(line.text)
      line.translation?.takeIf { it.isNotBlank() }?.let { append(". ").append(it) }
    }
  } ?: emptyLabel
}
