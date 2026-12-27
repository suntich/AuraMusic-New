package com.aura.liquidglass

import kotlin.math.roundToInt

internal class DockRelease(val position: Float)

/** Position measured along the row's start-to-end axis and expressed in tab widths. */
internal fun dockFingerIndex(x: Float, width: Float, cell: Float, rtl: Boolean, last: Int): Float {
  if (!x.isFinite() || !width.isFinite() || !cell.isFinite() || cell <= 0f || last <= 0) return 0f
  val along = if (rtl) width - x else x
  return (along / cell - 0.5f).coerceIn(0f, last.toFloat())
}

internal fun dockNearestTab(position: Float, last: Int): Int =
  if (position.isFinite() && last > 0) position.roundToInt().coerceIn(0, last) else 0
