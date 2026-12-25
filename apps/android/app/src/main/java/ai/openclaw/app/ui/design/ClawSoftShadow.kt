package ai.openclaw.app.ui.design

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * Same light floating halo as the glass top-bar buttons, for pill/circle
 * surfaces (tab capsules, sidebar agent pill, new-session disc): a soft dark
 * gradient on every side, shifted down 3.5dp so the top is slightly lighter,
 * peaking around 6.5% black at the rim and fading out over a quarter of the
 * shape height. Drawn behind the glass; no stroke, no card elevation.
 *
 * Concentric expanded pills are layered from the outside in; each layer's
 * incremental alpha is chosen so cumulative coverage follows a smoothstep
 * falloff, which avoids hard edges without needing an offscreen blur layer.
 */
internal fun DrawScope.drawClawSoftPillShadow(
  alpha: Float,
  offsetY: Dp = 3.5.dp,
  peakAlpha: Float = 0.065f,
  spreadRatio: Float = 0.25f,
  layers: Int = 22,
) {
  val a = alpha.coerceIn(0f, 1f)
  if (a <= 0.001f) return
  val w = size.width
  val h = size.height
  if (w <= 0f || h <= 0f) return
  val peak = peakAlpha * a
  val spread = h * spreadRatio
  val centerX = w / 2f
  val centerY = h / 2f + offsetY.toPx()
  var previousTarget = 0f
  for (i in 1..layers) {
    val t = 1f - i / layers.toFloat()
    val expansion = spread * t
    val ease = 1f - t
    val target = peak * ease * ease * (3f - 2f * ease)
    val layerAlpha = 1f - (1f - target) / (1f - previousTarget)
    previousTarget = target
    if (layerAlpha <= 0.0005f) continue
    val rectWidth = w + expansion * 2f
    val rectHeight = h + expansion * 2f
    drawRoundRect(
      color = Color.Black.copy(alpha = layerAlpha),
      topLeft = Offset(centerX - rectWidth / 2f, centerY - rectHeight / 2f),
      size = Size(rectWidth, rectHeight),
      cornerRadius = CornerRadius(min(rectWidth, rectHeight) / 2f),
    )
  }
}
