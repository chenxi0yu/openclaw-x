package ai.openclaw.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate

/**
 * Bare back chevron matching the 53dp top-bar reference: a 25dp-tall "<" with
 * round caps/joins and a stroke 10% of its height. Drawn edge to edge so the
 * visible glyph, not a padded icon viewport, carries the height.
 */
@Composable
internal fun ClawTopBarBackIcon(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  val metrics = clawTopBarMetrics()
  // ClawGlassTopBarButton scales the content density by iconContentScale, so
  // divide the target glyph height by it to keep the exact 25dp@480 size.
  val drawHeight = metrics.backGlyphHeight / metrics.iconContentScale
  val drawWidth = drawHeight * 0.553f
  Canvas(modifier = modifier.size(width = drawWidth, height = drawHeight)) {
    val stroke = size.height * 0.10f
    val inset = stroke / 2f
    val path =
      Path().apply {
        moveTo(size.width - inset, inset)
        lineTo(inset, size.height / 2f)
        lineTo(size.width - inset, size.height - inset)
      }
    // Optical centering: the open side of "<" makes the geometric box read
    // slightly right-heavy; nudge left ~5% of the glyph width.
    translate(left = -size.width * 0.05f) {
      drawPath(
        path = path,
        color = tint,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
    }
  }
}

/**
 * Two-line sidebar glyph from the reference: a full-width upper bar with a
 * shorter lower bar, both left-aligned with round caps. Drawn box is 22dp wide
 * x 12.4dp tall at 480dp (matching a 53dp button), stroke 20% of the height
 * and lower bar 66% of the upper bar's width.
 */
@Composable
internal fun ClawTopBarMenuIcon(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  val metrics = clawTopBarMetrics()
  val drawWidth = metrics.menuGlyphWidth / metrics.iconContentScale
  val drawHeight = metrics.menuGlyphHeight / metrics.iconContentScale
  Canvas(modifier = modifier.size(width = drawWidth, height = drawHeight)) {
    val stroke = size.height * 0.20f
    val half = stroke / 2f
    val topY = half
    val bottomY = size.height - half
    drawLine(
      color = tint,
      start = Offset(half, topY),
      end = Offset(size.width - half, topY),
      strokeWidth = stroke,
      cap = StrokeCap.Round,
    )
    val lowerWidth = size.width * 0.661f
    drawLine(
      color = tint,
      start = Offset(half, bottomY),
      end = Offset(lowerWidth - half, bottomY),
      strokeWidth = stroke,
      cap = StrokeCap.Round,
    )
  }
}
