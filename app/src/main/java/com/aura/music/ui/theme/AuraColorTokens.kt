package com.aura.music.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Global semantic color tokens for UI chrome, overlays, placeholders and
 * settings glyphs. Pages should reference these (or AuraPalette) instead of
 * embedding literal ARGB values.
 */
object AuraColorTokens {
  val Transparent = Color.Transparent
  val PlayerInk = Color.White
  val PlayerShadow = Color.Black
  val Scrim: Color = Color(0x6B000000)
  val ScrimLight: Color = Color(0x3D000000)
  val DividerLight: Color = Color(0x17FFFFFF)
  val DividerDark: Color = Color(0x0F000000)
  val PlaceholderRail: Color = Color(0x47000000)
  val PlaceholderRailLight: Color = Color(0x8CFFFFFF)
  val RailTrack: Color = Color(0x3DFFFFFF)
  val RailActive: Color = Color(0xC4FFFFFF)
  val GuideScrim: Color = Color(0x66000000)
  val GuideScrimLight: Color = Color(0x38000000)
  val SearchGlowLight: Color = Color(0xE6FFFFFF)
  val SearchGlowDark: Color = Color(0xB8FFFFFF)
  val TierRed: Color = Color(0xFFE3534E)
  val TierPurple: Color = Color(0xFFAC4EAA)
  val TierIndigo: Color = Color(0xFF546AC4)
  val TierBlue: Color = Color(0xFF377FC3)
  val TierAmber: Color = Color(0xFFCA8B25)
  val TierGreen: Color = Color(0xFF398568)
  val TierViolet: Color = Color(0xFF865ABA)
  val TierTeal: Color = Color(0xFF378B9A)
  val TierSlate: Color = Color(0xFF6D7784)
  val TierGraphite: Color = Color(0xFF76777E)
  val WhiteSurface = Color(0xFFFFFFFF)
  val PlayerRimActive = Color(0xE0FFFFFF)
  val PlayerRimDim = Color(0x4DFFFFFF)
  val PlayerSurfaceDim = Color(0x8CFFFFFF)
  val PlayerShadowSoft = Color(0x57000000)
  val PlayerShadowStrong = Color(0x8A000000)
  val LyricsScrimTop = Color(0xF0181B22)
  val LyricsScrimMid = Color(0xAD181D24)
  val LyricsScrimClear = Color(0x20101818)
  val LyricsScrimBottom = Color(0x40101818)
  val LyricsSelectedInk = Color(0xFF182421)

  fun divider(dark: Boolean): Color = if (dark) DividerLight else DividerDark
  fun scrim(dark: Boolean): Color = if (dark) Scrim else ScrimLight
  fun qrBackground(): Color = WhiteSurface
}
