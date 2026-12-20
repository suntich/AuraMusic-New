package com.aura.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aura.music.data.AccentChoice
import com.aura.music.data.AppearanceMode

private fun type(size: Int, weight: FontWeight = FontWeight.Normal, heading: Boolean = false) = TextStyle(
  fontFamily = FontFamily.SansSerif, fontWeight = weight, fontSize = size.sp,
  lineHeight = (size * 1.35f).sp, letterSpacing = (if (heading) size * -0.003f else 0f).sp,
  fontFeatureSettings = "tnum",
)
val AuraTypography = Typography(
  displaySmall = type(34, FontWeight.Bold, true), headlineLarge = type(28, FontWeight.Bold, true),
  headlineMedium = type(22, FontWeight.Bold, true), titleLarge = type(20, FontWeight.SemiBold, true),
  titleMedium = type(17, FontWeight.SemiBold), bodyLarge = type(17), bodyMedium = type(16),
  titleSmall = type(15), bodySmall = type(13), labelMedium = type(12),
)


class AuraPalette(private val dark: Boolean) {
  val background = if (dark) Color.Black else Color.White
  val grouped = if (dark) background else Color(0xFFF2F2F7)
  val surface = if (dark) Color(0xFF1C1C1E) else Color.White
  val raised = if (dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
  val separator = if (dark) Color(0xFF38383A) else Color(0xFFC6C6C8)
  val ink = if (dark) Color.White else Color.Black
  private val label = if (dark) Color(0xFFEBEBF5) else Color(0xFF3C3C43)
  val secondaryInk = label.copy(alpha = 0.6f)
  val tertiaryInk = label.copy(alpha = 0.3f)
  val blue = if (dark) Color(0xFF0A84FF) else Color(0xFF007AFF)
  val classicRed = Color(0xFFFA2D48)
  val danger = if (dark) Color(0xFFFF453A) else Color(0xFFB42318)
  val success = if (dark) Color(0xFF30D158) else Color(0xFF187538)
  val warning = if (dark) Color(0xFFFF9F0A) else Color(0xFF854600)
}
private val night = AuraPalette(true)
private val day = AuraPalette(false)
fun auraPalette(dark: Boolean) = if (dark) night else day

@Composable
fun resolveIsDarkTheme(mode: AppearanceMode): Boolean =
  when (mode) {
    AppearanceMode.OBSIDIAN_DARK -> true
    AppearanceMode.FROSTED_LIGHT -> false
    AppearanceMode.FOLLOW_SYSTEM -> isSystemInDarkTheme()
  }

@Composable
fun AuraTheme(appearanceMode: AppearanceMode = AppearanceMode.OBSIDIAN_DARK, accentChoice: AccentChoice = AccentChoice.BLUE, customRgb: Int = 0x007AFF, appFont:String = DEFAULT_FONT, content: @Composable () -> Unit) {
  val dark = resolveIsDarkTheme(appearanceMode)
  val p = auraPalette(dark)
  val base = if (dark) darkColorScheme() else lightColorScheme()
  val accent = when (accentChoice) {
    AccentChoice.RED -> p.classicRed
    AccentChoice.CUSTOM -> Color((customRgb and 0xffffff) or (0xff shl 24))
    else -> p.blue // Artwork tint is restricted to artwork surfaces, never global ink.
  }
  val onAccent = if (accent.luminance() > 0.179f) Color.Black else Color.White
  val context=LocalContext.current.applicationContext
  val face by produceState<android.graphics.Typeface?>(null,appFont){
    value=if(appFont==DEFAULT_FONT)null else withContext(Dispatchers.IO){runCatching {AppFonts.resolve(context,appFont)}.getOrNull()}
  }
  val typography=remember(face,appFont){
    val family=face?.let { FontFamily(it) } ?: FontFamily.Default
    fun font(style:TextStyle)=style.copy(fontFamily=family,fontWeight=if(appFont==PINGFANG_FONT && face!=null) FontWeight.Bold else style.fontWeight)
    with(AuraTypography){copy(
      displayLarge=font(displayLarge),
      displayMedium=font(displayMedium),
      displaySmall=font(displaySmall),
      headlineLarge=font(headlineLarge),
      headlineMedium=font(headlineMedium),
      headlineSmall=font(headlineSmall),
      titleLarge=font(titleLarge),
      titleMedium=font(titleMedium),
      titleSmall=font(titleSmall),
      bodyLarge=font(bodyLarge),
      bodyMedium=font(bodyMedium),
      bodySmall=font(bodySmall),
      labelLarge=font(labelLarge),
      labelMedium=font(labelMedium),
      labelSmall=font(labelSmall)
    )}
  }
  MaterialTheme(colorScheme = base.copy(primary = accent, onPrimary = onAccent,
    secondary = accent, onSecondary = onAccent, tertiary = accent, onTertiary = onAccent,
    background = p.background, onBackground = p.ink, surface = p.surface, onSurface = p.ink,
    surfaceContainer = p.surface, surfaceContainerHigh = p.raised, surfaceVariant = p.raised,
    primaryContainer = p.raised, onPrimaryContainer = p.ink, outlineVariant = p.separator,
    onSurfaceVariant = p.secondaryInk, error = p.danger), typography = typography) {
    CompositionLocalProvider(LocalContentColor provides p.ink, content = content)
  }
}

fun artworkTint(color: Color, dark: Boolean): Color {
  val hsv = FloatArray(3)
  android.graphics.Color.colorToHSV(color.toArgb(), hsv)
  val tint = Color.hsv(hsv[0].coerceIn(0f, 360f), hsv[1].coerceIn(0f, 0.6f), hsv[2].coerceIn(0f, if (dark) 0.55f else 1f))
  return androidx.compose.ui.graphics.lerp(auraPalette(dark).surface, tint, 0.18f)
}
