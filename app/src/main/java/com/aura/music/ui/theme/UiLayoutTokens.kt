package com.aura.music.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pure layout values for P6 pages; no page-local raw color/dimension literals. */
object UiLayoutTokens {
  val PageHorizontal = 16.dp
  val SectionSpacing = 24.dp
  val RowHeight = 64.dp
  val ArtworkSize = 48.dp
  val ArtworkRadius = 8.dp
  val GridRadius = 12.dp
  val CardRadius = 24.dp
  val SheetTopRadius = 34.dp
  val TouchTarget = 48.dp

  val PageTitleSize = 34.sp
  val Title1Size = 28.sp
  val Title2Size = 22.sp
  val Title3Size = 20.sp
  val HeadlineSize = 17.sp
  val BodySize = 17.sp
  val CalloutSize = 16.sp
  val SubheadSize = 15.sp
  val FootnoteSize = 13.sp
  val CaptionSize = 12.sp

  fun pagePadding() = PageHorizontal
  fun rowMinHeight() = RowHeight
  fun sheetRadius(): Dp = SheetTopRadius
  fun isPill(touchTarget: Dp) = touchTarget >= TouchTarget
  fun contentGlassAllowed(isControl: Boolean): Boolean = isControl
  fun tokenizeScrim(dark: Boolean): Color = if (dark) AuraColorTokens.Scrim else AuraColorTokens.ScrimLight
}
