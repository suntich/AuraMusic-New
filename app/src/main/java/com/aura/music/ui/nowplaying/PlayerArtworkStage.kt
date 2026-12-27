package com.aura.music.ui.nowplaying

import com.aura.music.ui.theme.auraPalette
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aura.liquidglass.GlassControlStyles
import com.aura.liquidglass.liquidGlass
import com.aura.lyrics.model.ParsedLyrics
import com.aura.music.ui.components.transitionCover
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LyricsFloatingOverlayActions(
  activeLyrics: ParsedLyrics?,
  showTranslation: Boolean,
  isTranslatingLyrics: Boolean,
  fg: Color,
  liquidCircleTint: Color,
  liquidCircleRim: Color,
  isDarkTheme: Boolean,
  onToggleTranslation: () -> Unit,
  onOpenLyricCustomization: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = LocalAuraStrings.current
  val hasAnyTranslation = activeLyrics?.lines?.any { !it.translation.isNullOrBlank() } == true
  val translateHighlighted = showTranslation && hasAnyTranslation

  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    LiquidGlassSquircleButton(
      onClick = onToggleTranslation,
      tintColor = if (translateHighlighted) fg.copy(alpha = 0.28f) else liquidCircleTint,
      rimColor = if (translateHighlighted) com.aura.music.ui.theme.AuraColorTokens.PlayerRimActive else liquidCircleRim,
      isDarkTheme = isDarkTheme,
      contentDescription = s.translateLyricsAction,
      modifier = Modifier.testTag("lyrics_floating_translate_btn"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Translate,
        contentDescription = null,
        tint = if (isTranslatingLyrics) MaterialTheme.colorScheme.primary else fg,
        modifier = Modifier.size(20.dp),
      )
    }

    LiquidGlassSquircleButton(
      onClick = onOpenLyricCustomization,
      tintColor = liquidCircleTint,
      rimColor = liquidCircleRim,
      isDarkTheme = isDarkTheme,
      contentDescription = s.lyricCustomizationMenu,
      modifier = Modifier.testTag("lyrics_floating_sing_btn"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Mic,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
internal fun LiquidGlassSquircleButton(
  onClick: () -> Unit,
  tintColor: Color,
  rimColor: Color,
  isDarkTheme: Boolean,
  contentDescription: String,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.90f else 1f,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
    label = "squircleScale",
  )
  val shape = RoundedCornerShape(14.dp)
  Box(
    modifier =
      modifier
        .size(48.dp)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClickLabel = contentDescription,
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(42.dp)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          }
          .liquidGlass(
            style = GlassControlStyles.squircle(
              tintColor = tintColor,
              rimHighlightColor = rimColor,
              isDarkBehind = isDarkTheme,
            ),
            shape = shape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ImmersiveCoverGestureZone(
  onTogglePlayback: () -> Unit,
  onDismiss: () -> Unit,
  trackId: String?,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onDragDistance: (Float) -> Unit,
  gesturesEnabled: Boolean = true,
  onDoubleTapFavorite: (() -> Unit)? = null,
) {
  var swipeAccumX by remember { mutableFloatStateOf(0f) }
  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .combinedClickable(
          enabled = trackId != null,
          onClick = onTogglePlayback,
          onDoubleClick = onDoubleTapFavorite ?: onTogglePlayback,
        )
        .playerDismissDrag(trackId, onDragDistance, onDismiss)
        .pointerInput(trackId, gesturesEnabled) {
          if (!gesturesEnabled) return@pointerInput
          detectHorizontalDragGestures(
            onDragStart = { swipeAccumX = 0f },
            onHorizontalDrag = { _, dragAmount -> swipeAccumX += dragAmount },
            onDragEnd = {
              if (swipeAccumX < -120f) onSkipNext()
              else if (swipeAccumX > 120f) onSkipPrevious()
              swipeAccumX = 0f
            },
          )
        },
  )
}

@Composable
internal fun TopGrabberPill(
  isImmersive: Boolean,
  fg: Color,
  onDismiss: () -> Unit,
  onDragDistance: (Float) -> Unit,
) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(30.dp)
        .playerDismissDrag(Unit, onDragDistance, onDismiss)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button,
          onClick = onDismiss,
        )
        .testTag("now_playing_dismiss"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .width(38.dp)
          .height(5.dp)
          .clip(CircleShape)
          .background(fg.copy(alpha = if (isImmersive) 0.45f else 0.30f)),
    )
  }
}

/**
 * Full-Bleed Blurred Immersive Cover Hero:
 * - Edge-to-edge full-width static or animated (.mp4/.m3u8) cover preserving exact natural aspect ratio
 * - Smooth progressive optical blur extension dissolving behind Title/Artist & Scrubber (`blur(44.dp)` + `DstIn`)
 */
@Composable
internal fun ImmersiveBlurredCoverHero(
  trackId: String?,
  staticCoverPath: String?,
  animatedCoverPath: String?,
  animatedCoverUrl: String?,
  isPlaying: Boolean,
  isDarkTheme: Boolean,
  bottomEdgeMeshColor: Color,
  reduced: Boolean,
  modifier: Modifier = Modifier,
) {
  var detectedAspectRatio by remember(trackId) { mutableFloatStateOf(1f) }
  val scale by animateFloatAsState(if (isPlaying || reduced) 1f else .88f,
    animationSpec = spring(dampingRatio = .86f, stiffness = 400f), label = "coverScale")
  val surface = auraPalette(isDarkTheme).background
  val bottom = androidx.compose.ui.graphics.lerp(surface, bottomEdgeMeshColor, if (reduced) 0f else .32f)
  BoxWithConstraints(
    modifier
      .clip(androidx.compose.ui.graphics.RectangleShape)
      .graphicsLayer {
        // T4.3: background and cover share an explicit offscreen layer; the
        // cover's DstIn feather then reveals that layer without a hard seam.
        compositingStrategy = CompositingStrategy.Offscreen
        clip = false
      }
      .background(if (reduced) bottom else surface.copy(alpha = .54f)),
  ) {
    if (!reduced && android.os.Build.VERSION.SDK_INT >= 31) TrackArtworkBox(
      coverPath = staticCoverPath, contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.3f; scaleY = 1.3f; alpha = .42f }.blur(40.dp))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to com.aura.music.ui.theme.AuraColorTokens.Transparent, .65f to com.aura.music.ui.theme.AuraColorTokens.Transparent, 1f to bottom)))
    val ratio = detectedAspectRatio.takeIf { it.isFinite() }?.coerceIn(.45f, 2.2f) ?: 1f
    val width = minOf(maxWidth, 560.dp, maxHeight * .68f * ratio).coerceAtLeast(1.dp)
    Box(Modifier.align(Alignment.TopCenter).width(width).aspectRatio(ratio).transitionCover(trackId).graphicsLayer {
      compositingStrategy = CompositingStrategy.Offscreen
      scaleX = scale.coerceIn(.85f, 1f); scaleY = scaleX
    }.drawWithContent {
      drawContent()
      drawRect(Brush.verticalGradient(
        0f to com.aura.music.ui.theme.AuraColorTokens.Transparent,
        .045f to com.aura.music.ui.theme.AuraColorTokens.PlayerShadow,
        .65f to com.aura.music.ui.theme.AuraColorTokens.PlayerShadow,
        .82f to com.aura.music.ui.theme.AuraColorTokens.PlayerShadow.copy(alpha = .54f),
        1f to com.aura.music.ui.theme.AuraColorTokens.Transparent,
      ), blendMode = BlendMode.DstIn)
      drawRect(Brush.horizontalGradient(0f to com.aura.music.ui.theme.AuraColorTokens.Transparent, .06f to com.aura.music.ui.theme.AuraColorTokens.PlayerShadow, .94f to com.aura.music.ui.theme.AuraColorTokens.PlayerShadow,
        1f to com.aura.music.ui.theme.AuraColorTokens.Transparent), blendMode = BlendMode.DstIn)
    }) {
      AnimatedAlbumArtwork(
        staticCoverPath = staticCoverPath,
        animatedCoverPath = animatedCoverPath,
        animatedCoverUrl = animatedCoverUrl,
        isPlaying = isPlaying,
        preserveAspectRatio = true,
        onAspectRatioDetected = { ratio -> detectedAspectRatio = ratio },
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Status bar contrast protection
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(92.dp)
          .align(Alignment.TopCenter)
          .background(
            Brush.verticalGradient(
              listOf(
                if (isDarkTheme) com.aura.music.ui.theme.AuraColorTokens.PlayerShadow.copy(alpha = 0.30f) else com.aura.music.ui.theme.AuraColorTokens.PlayerInk.copy(alpha = 0.22f),
                com.aura.music.ui.theme.AuraColorTokens.Transparent,
              )
            )
          ),
    )
  }
}

/**
 * Kifranei/Halcyon 1:1 Square / Natural Rounded Cover Stage:
 * - Scales up when playing (`1.0f`) and shrinks gently when paused (`0.88f`) with spring physics.
 * - Casts rich diffuse primary-colored shadow underneath (`30.dp` -> `4.dp`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FloatingRoundedCoverStage(
  onTogglePlayback: () -> Unit,
  onDismiss: () -> Unit,
  trackId: String?,
  staticCoverPath: String?,
  animatedCoverPath: String?,
  animatedCoverUrl: String?,
  isPlaying: Boolean,
  primaryShadowColor: Color,
  maxWidthFraction: Float = 0.88f,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onDragDistance: (Float) -> Unit,
  gesturesEnabled: Boolean = true,
  onDoubleTapFavorite: (() -> Unit)? = null,
) {
  var swipeAccumX by remember { mutableFloatStateOf(0f) }
  var detectedAspectRatio by remember(trackId, staticCoverPath, animatedCoverPath, animatedCoverUrl) {
    mutableFloatStateOf(1f)
  }
  val smoothAspectRatio by animateFloatAsState(
    targetValue = detectedAspectRatio.coerceIn(0.45f, 2.2f),
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 280f),
    label = "coverNaturalAspectRatio",
  )

  BoxWithConstraints(
    modifier =
      Modifier
        .fillMaxSize()
        .combinedClickable(
          enabled = trackId != null,
          onClick = onTogglePlayback,
          onDoubleClick = onDoubleTapFavorite ?: onTogglePlayback,
        )
        .playerDismissDrag(trackId, onDragDistance, onDismiss)
        .pointerInput(trackId, gesturesEnabled) {
          if (!gesturesEnabled) return@pointerInput
          detectHorizontalDragGestures(
            onDragStart = { swipeAccumX = 0f },
            onHorizontalDrag = { _, dragAmount -> swipeAccumX += dragAmount },
            onDragEnd = {
              if (swipeAccumX < -120f) onSkipNext()
              else if (swipeAccumX > 120f) onSkipPrevious()
              swipeAccumX = 0f
            },
          )
        },
    contentAlignment = Alignment.Center,
  ) {
    val artScale by
      animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.88f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "amCoverScale",
      )
    val shadowElevRaw by
      animateDpAsState(
        targetValue = if (isPlaying) 30.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 300f),
        label = "amCoverShadow",
      )
    val shadowElev = shadowElevRaw.coerceAtLeast(0.dp)

    val maxW = maxWidth * maxWidthFraction
    val maxH = (maxHeight * 0.94f).coerceAtLeast(160.dp)
    val widthFromHeight = maxH * smoothAspectRatio
    val targetBaseW = minOf(maxW, widthFromHeight)
    val scaledW = (targetBaseW * artScale).coerceAtLeast(120.dp)

    Box(
      modifier =
        Modifier
          .width(scaledW)
          .aspectRatio(smoothAspectRatio)
          .transitionCover(trackId)
          .shadow(
            elevation = shadowElev,
            shape = RoundedCornerShape(18.dp),
            ambientColor = primaryShadowColor,
            spotColor = primaryShadowColor,
          )
          .clip(RoundedCornerShape(18.dp)),
    ) {
      AnimatedAlbumArtwork(
        staticCoverPath = staticCoverPath,
        animatedCoverPath = animatedCoverPath,
        animatedCoverUrl = animatedCoverUrl,
        isPlaying = isPlaying,
        preserveAspectRatio = true,
        onAspectRatioDetected = { ratio -> detectedAspectRatio = ratio },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
