package ai.openclaw.app.ui.design

import ai.openclaw.app.ui.applyClawGlassCapsuleShadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

/**
 * HyperOS-style sliding tab capsule shared by the Inbox sheet, the Usage page
 * and the Settings landing tabs.
 *
 * Liquid-glass surface: when a [Backdrop] of the content behind is supplied the
 * capsule is blurred, lensed with chromatic edge dispersion and pressed with the
 * app's press-drag material feedback (swell + finger-tracked glow). Without a
 * backdrop (hosts that cannot expose one, such as over a WebView) it falls back
 * to a translucent frosted pill with a rim highlight so it still reads as glass.
 * [glassAlpha] gates the glass material, rim outline and drop shadow (matching
 * the top-bar glass buttons: bare at rest, glass once content scrolls under);
 * at 0 the capsule is a flat borderless track. The thumb slides under
 * equal-width labels inside the capsule.
 */
@Composable
internal fun ClawSlidingTabs(
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  height: Dp = 42.dp,
  backdrop: Backdrop? = null,
  glassAlpha: Float = 1f,
) {
  if (options.isEmpty()) return
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val haptics = rememberClawHaptics()
  val pressDrag = rememberClawPressDrag(glow = dark)
  val capsule = remember { RoundedCornerShape(percent = 50) }
  val inset = 4.dp
  val thumb = remember { RoundedCornerShape(percent = 50) }
  val rim = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.55f)
  val glass = glassAlpha.coerceIn(0f, 1f)
  BoxWithConstraints(
    modifier =
      modifier
        .clawPressDrag(pressDrag)
        .fillMaxWidth()
        .height(height)
        .drawBehind { drawClawSoftPillShadow(glass) }
        .then(pressDrag.gestureModifier),
  ) {
    // Resting track: flat borderless fill that fades out as the glass arrives.
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .graphicsLayer { alpha = 1f - glass }
          .background(colors.surface, capsule),
    )
    // Glass surface: blur + chromatic lens + rim outline + shadow.
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .graphicsLayer { alpha = glass }
          .clip(capsule)
          .then(
            if (backdrop != null) {
              Modifier.clawLiquidGlassMaterial(
                backdrop = backdrop,
                dark = dark,
                shape = capsule,
                blurRadius = 8.dp,
                tintAlpha = if (dark) 0.22f else 0.28f,
                scrimAlpha = if (dark) 0.08f else 0.14f,
              )
            } else {
              Modifier
                .background(
                  if (dark) Color(0xFF1C1F27).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.68f),
                  capsule,
                ).background(
                  Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.16f else 0.5f),
                    0.55f to Color.Transparent,
                  ),
                  capsule,
                )
            },
          ).border(0.5.dp, rim, capsule),
    )
    // Press-drag add-glow rides on top of the glass, under the labels.
    Box(modifier = Modifier.matchParentSize().then(pressDrag.modifier))
    val safeSelected = selectedIndex.coerceIn(0, options.lastIndex)
    val thumbWidth = (maxWidth - inset * 2) / options.size
    val thumbOffset by
      animateDpAsState(
        targetValue = inset + thumbWidth * safeSelected,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "clawSlidingTabsThumb",
      )
    Box(
      modifier =
        Modifier
          .offset(x = thumbOffset, y = inset)
          .width(thumbWidth)
          .height(height - inset * 2)
          .clip(thumb)
          .background(colors.text.copy(alpha = 0.08f), thumb),
    )
    Row(modifier = Modifier.fillMaxSize()) {
      options.forEachIndexed { index, label ->
        Box(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                haptics.tap()
                onSelect(index)
              },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style =
              ClawTheme.type.body.copy(
                fontSize = 14.sp,
                fontWeight = if (safeSelected == index) FontWeight.SemiBold else FontWeight.Medium,
              ),
            color = if (safeSelected == index) colors.text else colors.textMuted,
          )
        }
      }
    }
  }
}
