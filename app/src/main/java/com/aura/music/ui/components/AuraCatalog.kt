package com.aura.music.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.liquidglass.*
import com.aura.music.ui.i18n.LocalAuraStrings
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Navigation control; [label] is the localized accessibility name. */
@Composable fun GlassCircleButton(icon: ImageVector, label: String, dark: Boolean, onClick: () -> Unit) {
  IconButton(onClick, Modifier.size(48.dp).liquidGlass(GlassControlStyles.circular(
    tintColor = MaterialTheme.colorScheme.surface,
    rimHighlightColor = MaterialTheme.colorScheme.surface,
    isDarkBehind = dark,
    radius = 24.dp,
  ), shape = CircleShape)) {
    Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface)
  }
}

@Composable fun GlassCapsuleButton(label: String, dark: Boolean, onClick: () -> Unit) =
  LiquidGlassPillButton(label, isDarkTheme = dark, onClick = onClick)

@Composable fun PillButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Button(onClick, modifier.heightIn(min = 48.dp), shape = CircleShape) { Text(label) }
}

/** Flat card; caller controls grid width, sample media, and navigation. */
@Composable fun AlbumCard(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier, artwork: @Composable () -> Unit) {
  Column(modifier.clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(com.kyant.shapes.RoundedRectangle(12.dp))) { artwork() }
    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(subtitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
  }
}

@Composable fun ArtistCircle(name: String, onClick: () -> Unit, modifier: Modifier = Modifier, artwork: @Composable () -> Unit) {
  Column(modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape)) { artwork() }
    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
  }
}

@Composable fun SectionHeader(title: String, onSeeAll: () -> Unit, modifier: Modifier = Modifier) {
  Row(modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onSeeAll), verticalAlignment = Alignment.CenterVertically) {
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
    Text("›", style = MaterialTheme.typography.headlineMedium)
  }
}

@Composable fun EmptyState(title: String, detail: String, modifier: Modifier = Modifier) {
  Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(detail, style = MaterialTheme.typography.bodyMedium)
  }
}

/** Draw-only shimmer; reduced motion/transparency uses a static placeholder. */
@Composable fun SkeletonShimmer(modifier: Modifier = Modifier) {
  val base = MaterialTheme.colorScheme.surfaceVariant
  val highlight = MaterialTheme.colorScheme.surface
  val shape = RoundedCornerShape(8.dp)
  if (LocalGlassStyle.current.reduced) Box(modifier.background(base, shape)) else {
    val fraction = rememberInfiniteTransition(label = "skeleton").animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "sweep")
    Box(modifier.clip(shape).drawWithCache {
      val width = size.width.coerceAtLeast(1f)
      val brush = Brush.horizontalGradient(listOf(base, highlight, base), endX = width)
      onDrawBehind {
        drawRect(base)
        val left = width * (fraction.value * 2f - 1f)
        translate(left = left) { drawRect(brush) }
      }
    })
  }
}

/** Separate sheet content recording; never record and read the same modifier's layer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun GlassSheet(onDismiss: () -> Unit, dark: Boolean, content: @Composable ColumnScope.() -> Unit) {
  val state = rememberModalBottomSheetState(skipPartiallyExpanded = false)
  val expanded = state.currentValue == SheetValue.Expanded
  val shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
  val surface = MaterialTheme.colorScheme.surface
  val behind=LocalWindowBackdrop.current ?: LocalLiquidBackdrop.current
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, shape = shape, containerColor = com.aura.music.ui.theme.AuraColorTokens.Transparent, dragHandle = null) {
    val ownBackdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxWidth().padding(horizontal = if (expanded) 0.dp else 8.dp).clip(shape)) {
      val coating = if (expanded || behind==null) Modifier.background(surface) else Modifier.liquidGlass(GlassControlStyles.squircle(
        tintColor = surface,
        rimHighlightColor = MaterialTheme.colorScheme.surface,
        isDarkBehind = dark,
        cornerRadius = 24.dp,
      ), shape = shape, backdrop = behind)
      Column(Modifier.fillMaxWidth().layerBackdrop(ownBackdrop).then(coating).padding(16.dp)) {
        CompositionLocalProvider(LocalLiquidBackdrop provides null,LocalWindowBackdrop provides ownBackdrop) { content() }
      }
    }
  }
}

@Composable fun ConfirmationDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val s = LocalAuraStrings.current
  GlassDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(message) }, confirmButton = {
    TextButton(onConfirm) { Text(s.confirm) }
  }, dismissButton = { TextButton(onDismiss) { Text(s.cancel) } })
}

/** A single centered control surface; callers retain their business logic and localized actions. */
@Composable fun GlassDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit,
  modifier: Modifier = Modifier, title: @Composable () -> Unit, text: @Composable () -> Unit,
  dismissButton: (@Composable () -> Unit)? = null) {
  val behind=LocalWindowBackdrop.current ?: LocalLiquidBackdrop.current
  androidx.compose.ui.window.Dialog(onDismissRequest) {
    val tint = MaterialTheme.colorScheme.surface
    Column(modifier.fillMaxWidth().liquidGlass(GlassControlStyles.squircle(
      tintColor = tint,
      rimHighlightColor = MaterialTheme.colorScheme.surface,
      isDarkBehind = AdaptiveLuminance.isDarkColor(tint),
      cornerRadius = 28.dp,
    ),backdrop=behind).padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
      title(); Box(Modifier.weight(1f,fill=false)) { text() }
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) { dismissButton?.invoke(); confirmButton() }
    }
  }
}
