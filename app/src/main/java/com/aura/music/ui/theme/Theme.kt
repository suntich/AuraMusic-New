package com.aura.music.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.music.data.AppearanceMode
import com.example.R

val PlusJakartaSansFamily =
  FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
  )

val JetBrainsMonoFamily =
  FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
  )

val AuraTypography =
  Typography(
    displaySmall =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
      ),
  )

@Composable
fun resolveIsDarkTheme(mode: AppearanceMode): Boolean =
  when (mode) {
    AppearanceMode.OBSIDIAN_DARK -> true
    AppearanceMode.FROSTED_LIGHT -> false
    AppearanceMode.FOLLOW_SYSTEM -> isSystemInDarkTheme()
  }

private fun ensureContrastAccent(raw: Color, isDark: Boolean): Color {
  val lum = raw.luminance()
  return if (isDark) {
    if (lum < 0.14f) lerp(raw, Color.White, 0.38f) else raw
  } else {
    if (lum > 0.62f) lerp(raw, Color(0xFF141824), 0.42f) else raw
  }
}

@Composable
fun AuraMusicTheme(
  appearanceMode: AppearanceMode = AppearanceMode.OBSIDIAN_DARK,
  albumPalette: AlbumMeshPalette = AlbumMeshPalette(),
  dynamicAlbumTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val isDark = resolveIsDarkTheme(appearanceMode)

  val targetPrimary =
    if (dynamicAlbumTheme) ensureContrastAccent(albumPalette.primary, isDark)
    else if (isDark) Color(0xFFFF2D55) else Color(0xFFFA243C)

  val targetSecondary =
    if (dynamicAlbumTheme) ensureContrastAccent(albumPalette.secondary, isDark)
    else if (isDark) Color(0xFF6366F1) else Color(0xFF4F46E5)

  val targetTertiary =
    if (dynamicAlbumTheme) ensureContrastAccent(albumPalette.tertiary, isDark)
    else if (isDark) Color(0xFF22D3EE) else Color(0xFF0891B2)

  val primary by animateColorAsState(targetPrimary, tween(700), label = "themePrimary")
  val secondary by animateColorAsState(targetSecondary, tween(700), label = "themeSecondary")
  val tertiary by animateColorAsState(targetTertiary, tween(700), label = "themeTertiary")

  val scheme =
    if (isDark) {
      val tintedSurface = lerp(Color(0xFF121520), primary, 0.08f)
      val tintedVariant = lerp(Color(0xFF1B2030), secondary, 0.14f)
      darkColorScheme(
        primary = primary,
        onPrimary = AdaptiveLuminance.adaptiveForeground(primary),
        primaryContainer = lerp(Color(0xFF201824), primary, 0.28f),
        onPrimaryContainer = Color(0xFFF5F7FA),
        secondary = secondary,
        onSecondary = AdaptiveLuminance.adaptiveForeground(secondary),
        tertiary = tertiary,
        background = Color(0xFF090A0F),
        onBackground = Color(0xFFF5F7FA),
        surface = tintedSurface,
        onSurface = Color(0xFFF5F7FA),
        surfaceVariant = tintedVariant,
        onSurfaceVariant = Color(0xFFB3BACB),
      )
    } else {
      val tintedSurface = lerp(Color(0xFFFFFFFF), primary, 0.04f)
      val tintedVariant = lerp(Color(0xFFE7ECF5), secondary, 0.08f)
      lightColorScheme(
        primary = primary,
        onPrimary = AdaptiveLuminance.adaptiveForeground(primary),
        primaryContainer = lerp(Color(0xFFFFE5EA), primary, 0.18f),
        onPrimaryContainer = Color(0xFF111318),
        secondary = secondary,
        onSecondary = AdaptiveLuminance.adaptiveForeground(secondary),
        tertiary = tertiary,
        background = Color(0xFFF3F5FA),
        onBackground = Color(0xFF111318),
        surface = tintedSurface,
        onSurface = Color(0xFF111318),
        surfaceVariant = tintedVariant,
        onSurfaceVariant = Color(0xFF565E70),
      )
    }

  MaterialTheme(
    colorScheme = scheme,
    typography = AuraTypography,
    content = content,
  )
}
