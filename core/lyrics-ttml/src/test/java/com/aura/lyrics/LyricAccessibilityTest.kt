package com.aura.lyrics

import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.ui.lyricAccessibilityLineText
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricAccessibilityTest {
  private val lines = listOf(
    LyricLine("a", 0, 1000, "First line"),
    LyricLine("b", 1000, 2000, "Second line", translation = "第二行"),
  )

  @Test fun announcesActiveLineAndTranslation() {
    assertEquals("First line", lyricAccessibilityLineText(lines, 0, "无歌词"))
    assertEquals("Second line. 第二行", lyricAccessibilityLineText(lines, 1, "无歌词"))
  }

  @Test fun fallsBackWhenIndexIsOutOfRangeOrBlank() {
    assertEquals("无歌词", lyricAccessibilityLineText(emptyList(), 0, "无歌词"))
    assertEquals("无歌词", lyricAccessibilityLineText(lines, -1, "无歌词"))
    assertEquals("无歌词", lyricAccessibilityLineText(lines, 2, "无歌词"))
    val blankTranslation = listOf(LyricLine("c", 0, 1000, "Line", translation = "   "))
    assertEquals("Line", lyricAccessibilityLineText(blankTranslation, 0, "无歌词"))
  }
}
