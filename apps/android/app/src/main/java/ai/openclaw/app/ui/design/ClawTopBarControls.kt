package ai.openclaw.app.ui.design

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

/** Design draft width the top-bar proportions are derived from. */
private const val ClawTopBarDesignWidthDp = 480f

/** Gap between the status-bar foot and the glass button's top edge. */
internal val ClawTopBarButtonTopInset: Dp = 18.dp

/**
 * Shared top-bar geometry scaled from the page width (design draft 480dp):
 * button 0.111W, button inset 0.028W, large title 0.083W / line 0.10W with a
 * 0.083W left inset, centered title 0.048W.
 */
@Immutable
internal data class ClawTopBarMetrics(
  val widthDp: Float,
) {
  val buttonSize: Dp get() = (0.111f * widthDp).dp
  val buttonInset: Dp get() = (0.028f * widthDp).dp
  val contentHeight: Dp get() = buttonSize + ClawTopBarButtonTopInset * 2
  val largeTitleSize: TextUnit get() = (0.083f * widthDp).sp
  val largeTitleLineHeight: TextUnit get() = (0.10f * widthDp).sp
  val largeTitleLineHeightDp: Dp get() = (0.10f * widthDp).dp
  val largeTitleInset: Dp get() = (0.083f * widthDp).dp
  val titleSize: TextUnit get() = (0.048f * widthDp).sp

  /** Visible glyph height of the back chevron: 25dp at the 480dp design width. */
  val backGlyphHeight: Dp get() = (25f / ClawTopBarDesignWidthDp * widthDp).dp

  /** Two-bar sidebar glyph box from the 53dp reference: 22 x 12.4dp at 480. */
  val menuGlyphWidth: Dp get() = (22f / ClawTopBarDesignWidthDp * widthDp).dp
  val menuGlyphHeight: Dp get() = (12.42f / ClawTopBarDesignWidthDp * widthDp).dp

  /** 22dp baseline glyphs scale to a ~24dp box at the 480dp design width. */
  val iconContentScale: Float get() = (0.0503f * widthDp) / 22f
}

@Composable
internal fun clawTopBarMetrics(): ClawTopBarMetrics {
  val widthDp = LocalConfiguration.current.screenWidthDp
  return remember(widthDp) {
    ClawTopBarMetrics((if (widthDp > 0) widthDp else ClawTopBarDesignWidthDp.toInt()).toFloat())
  }
}

/** Height of the top-bar content area below the status bar (button + symmetric insets). */
internal val ClawTopBarContentHeight: Dp
  @Composable get() = clawTopBarMetrics().contentHeight

internal val ClawTopBarButtonSize: Dp
  @Composable get() = clawTopBarMetrics().buttonSize

@Composable
internal fun clawTopBarLargeTitleStyle(): TextStyle {
  val metrics = clawTopBarMetrics()
  return ClawTheme.type.display.copy(
    fontSize = metrics.largeTitleSize,
    lineHeight = metrics.largeTitleLineHeight,
    fontWeight = FontWeight.Bold,
  )
}

@Composable
internal fun clawTopBarTitleStyle(): TextStyle {
  val metrics = clawTopBarMetrics()
  return ClawTheme.type.title.copy(
    fontSize = metrics.titleSize,
    fontWeight = FontWeight.Medium,
  )
}

/**
 * HyperOS top-bar control used by the Settings landing, About and Share pages:
 * a bare icon that fades a circular liquid-glass disc in behind itself once
 * content can slide under the progressive-blur bar. Pressing swells the disc
 * and dragging stretches it with a finger-tracked glow.
 */
@Composable
internal fun ClawGlassTopBarButton(
  contentDescription: String,
  chromeAlpha: Float,
  backdrop: Backdrop?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  /** Press-and-drag material feedback, matching the sidebar's glass controls. */
  pressFeedback: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val metrics = clawTopBarMetrics()
  val density = LocalDensity.current
  val haptics = rememberClawHaptics()
  val indication = if (pressFeedback) null else LocalIndication.current
  val pressDrag = rememberClawPressDrag(glow = dark)
  val interaction = remember { MutableInteractionSource() }
  Box(
    modifier =
      modifier
        .then(if (pressFeedback) Modifier.clawPressDrag(pressDrag) else Modifier)
        .size(metrics.buttonSize)
        .drawBehind { drawClawTopBarGlassShadow(chromeAlpha) }
        .clickable(
          enabled = enabled,
          interactionSource = interaction,
          indication = indication,
          role = Role.Button,
        ) {
          haptics.tap()
          onClick()
        }.semantics {
          role = Role.Button
          this.contentDescription = contentDescription
        }.then(if (enabled && pressFeedback) pressDrag.modifier.then(pressDrag.gestureModifier) else Modifier),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .graphicsLayer { alpha = chromeAlpha }
          .clip(CircleShape)
          .clawLiquidButton(backdrop, colors.surfaceRaised, dark),
    )
    CompositionLocalProvider(
      LocalDensity provides Density(density.density * metrics.iconContentScale, density.fontScale),
    ) {
      content()
    }
  }
}

/**
 * Very light floating shadow for glass top-bar buttons: a soft halo on every
 * side (slightly lighter on top), shifted down 3.5dp, peak ~6.5% black at the
 * rim and fading out over a quarter of the button diameter. Replaces rim
 * strokes and card-style elevation so only the circular outline lifts.
 */
private fun DrawScope.drawClawTopBarGlassShadow(chromeAlpha: Float) {
  val alpha = chromeAlpha.coerceIn(0f, 1f)
  if (alpha <= 0.001f) return
  val extent = size.width * 0.75f
  val center = Offset(size.width / 2f, size.height / 2f + 3.5.dp.toPx())
  val peak = 0.065f * alpha
  val brush =
    Brush.radialGradient(
      0f to Color.Black.copy(alpha = peak),
      0.60f to Color.Black.copy(alpha = peak),
      0.667f to Color.Black.copy(alpha = peak * 0.82f),
      0.78f to Color.Black.copy(alpha = peak * 0.35f),
      1f to Color.Transparent,
      center = center,
      radius = extent,
    )
  drawCircle(brush = brush, radius = extent, center = center)
}
