package com.aura.music.ui.components

import com.aura.music.ui.theme.auraPalette
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.PlayableTrack
import com.aura.liquidglass.gelPress

/**
 * SwiftUI-inspired Inset Grouped Surface:
 * Replaces heavy stacked glass cards with crisp tonal surfaces, 0.5dp specular hairlines,
 * and clean interior spacing.
 */
@Composable
fun InsetGroupedList(
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 20.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val shape = com.kyant.shapes.RoundedRectangle(cornerRadius.value.takeIf { it.isFinite() }?.coerceIn(0f, 48f)?.dp ?: 20.dp)
  val bg = auraPalette(isDarkTheme).surface
  val hairline = auraPalette(isDarkTheme).separator

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(shape)
        .background(bg, shape)
        .border(width = 0.6.dp, color = hairline, shape = shape),
    content = content,
  )
}

@Composable
fun HairlineDivider(
  fg: Color,
  startPadding: Dp = 0.dp,
  modifier: Modifier = Modifier,
) {
  HorizontalDivider(
    modifier = modifier.padding(start = startPadding),
    thickness = 0.5.dp,
    color = MaterialTheme.colorScheme.outlineVariant,
  )
}

@Composable
fun SectionHeaderRow(
  title: String,
  fg: Color,
  trailingLabel: String? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      color = fg,
      fontSize = 18.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = (-0.25).sp,
    )
    if (!trailingLabel.isNullOrBlank()) {
      Text(
        text = trailingLabel,
        color = fg.copy(alpha = 0.54f),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        style = TextStyle(fontFeatureSettings = "tnum"),
      )
    }
  }
}

/**
 * Flat, high-legibility Apple Music track row intended for use inside [InsetGroupedList]
 * separated by [HairlineDivider] rather than individual heavy glass cards.
 */
@Composable
fun CleanTrackRow(
  track: PlayableTrack,
  isActive: Boolean,
  isDarkTheme: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitleOverride: String? = null,
  trailingActionIcon: ImageVector? = null,
  trailingActionContentDescription: String? = null,
  trailingActionTint: Color? = null,
  onTrailingActionClick: (() -> Unit)? = null,
) {
  val fg = auraPalette(isDarkTheme).ink
  val accent = MaterialTheme.colorScheme.primary
  val rowBg = if (isActive) accent.copy(alpha = if (isDarkTheme) 0.14f else 0.10f) else com.aura.music.ui.theme.AuraColorTokens.Transparent

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .background(rowBg)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isActive) {
      Box(
        modifier =
          Modifier
            .width(3.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(accent),
      )
      Spacer(Modifier.width(10.dp))
    }

    TrackArtworkBox(
      coverPath = track.coverPath,
      modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
    )

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = track.title,
        color = if (isActive) accent else fg,
        fontSize = 15.sp,
        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val subtitle =
        subtitleOverride
          ?: "${track.artist} · ${track.codecName} ${track.bitDepth}bit/${track.sampleRateHz / 1000}kHz"
      Text(
        text = subtitle,
        color = fg.copy(alpha = 0.58f),
        fontSize = 12.sp,
        style = TextStyle(fontFeatureSettings = "tnum"),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (trailingActionIcon != null && onTrailingActionClick != null) {
      IconButton(
        onClick = onTrailingActionClick,
        modifier = Modifier.size(44.dp),
      ) {
        Icon(
          imageVector = trailingActionIcon,
          contentDescription = trailingActionContentDescription,
          tint = trailingActionTint ?: fg.copy(alpha = 0.58f),
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
fun SettingsRow(
  icon: ImageVector,
  iconBgTint: Color,
  title: String,
  subtitle: String,
  fg: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  badgeText: String? = null,
  testTag: String? = null,
  searchTerm: String = "",
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .let { m -> if (testTag != null) m.testTag(testTag) else m }
        .gelPress(pressedScale = 0.985f, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(iconBgTint.copy(alpha = 0.16f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = iconBgTint,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = highlightMatch(title,searchTerm,iconBgTint),
        color = fg,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle.isNotBlank()) {
        Text(
          text = highlightMatch(subtitle,searchTerm,iconBgTint),
          color = fg.copy(alpha = 0.56f),
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (!badgeText.isNullOrBlank()) {
      Text(
        text = badgeText,
        color = fg.copy(alpha = 0.54f),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        style = TextStyle(fontFeatureSettings = "tnum"),
        modifier = Modifier.padding(end = 4.dp),
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = fg.copy(alpha = 0.36f),
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
fun GroupedToggleRow(
  icon: ImageVector,
  iconBgTint: Color,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  fg: Color,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(iconBgTint.copy(alpha = 0.16f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = iconBgTint,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = fg,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        color = fg.copy(alpha = 0.56f),
        fontSize = 12.sp,
        lineHeight = 16.sp,
      )
    }
    Spacer(Modifier.width(8.dp))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

private fun highlightMatch(label:String, query:String, accent:Color) = androidx.compose.ui.text.buildAnnotatedString {
  append(label)
  if(query.isNotBlank()) {
    var start=label.indexOf(query,ignoreCase=true)
    while(start>=0) {
      addStyle(androidx.compose.ui.text.SpanStyle(background=accent.copy(alpha=.22f),fontWeight=FontWeight.Bold),start,start+query.length)
      start=label.indexOf(query,start+query.length,ignoreCase=true)
    }
  }
}
