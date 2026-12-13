package com.aura.music.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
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
      ),
  )

private val ObsidianDarkScheme =
  darkColorScheme(
    primary = Color(0xFFFF2D55),
    onPrimary = Color.White,
    secondary = Color(0xFF6366F1),
    tertiary = Color(0xFF22D3EE),
    background = Color(0xFF090A0F),
    onBackground = Color(0xFFF5F7FA),
    surface = Color(0xFF131620),
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFF1C2030),
    onSurfaceVariant = Color(0xFF9CA3B4),
  )

private val FrostedLightScheme =
  lightColorScheme(
    primary = Color(0xFFFA243C),
    onPrimary = Color.White,
    secondary = Color(0xFF4F46E5),
    tertiary = Color(0xFF0891B2),
    background = Color(0xFFF3F5FA),
    onBackground = Color(0xFF111318),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111318),
    surfaceVariant = Color(0xFFE6EAF3),
    onSurfaceVariant = Color(0xFF5D6475),
  )

@Composable
fun resolveIsDarkTheme(mode: AppearanceMode): Boolean =
  when (mode) {
    AppearanceMode.OBSIDIAN_DARK -> true
    AppearanceMode.FROSTED_LIGHT -> false
    AppearanceMode.FOLLOW_SYSTEM -> isSystemInDarkTheme()
  }

@Composable
fun AuraMusicTheme(
  appearanceMode: AppearanceMode = AppearanceMode.OBSIDIAN_DARK,
  useDynamicAccent: Boolean = false,
  content: @Composable () -> Unit,
) {
  val isDark = resolveIsDarkTheme(appearanceMode)
  val context = LocalContext.current
  val scheme =
    when {
      useDynamicAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      isDark -> ObsidianDarkScheme
      else -> FrostedLightScheme
    }

  MaterialTheme(
    colorScheme = scheme,
    typography = AuraTypography,
    content = content,
  )
}
