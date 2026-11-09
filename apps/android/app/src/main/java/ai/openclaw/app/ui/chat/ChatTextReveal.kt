package ai.openclaw.app.ui.chat

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Blur/alpha entrance for the newest live Markdown block. */
internal const val CHAT_TEXT_REVEAL_MS = 180

private const val CHAT_TEXT_REVEAL_BLUR_DP = 6f
private const val CHAT_TEXT_REVEAL_START_ALPHA = 0.65f

/**
 * Fades and sharpens one newly arrived live block. The wrapper only exists
 * while the block is the newest one, so a growing paragraph keeps its settled
 * state and fully opaque history never replays the entrance.
 */
@Composable
internal fun ChatTextBlockReveal(
  revealKey: String,
  animate: Boolean,
  content: @Composable () -> Unit,
) {
  var revealed by remember(revealKey) { mutableStateOf(!animate) }
  LaunchedEffect(revealKey) { if (!revealed) revealed = true }
  val progress by animateFloatAsState(
    targetValue = if (revealed) 1f else 0f,
    animationSpec = tween(CHAT_TEXT_REVEAL_MS, easing = FastOutSlowInEasing),
    label = "textBlockReveal",
  )
  // The layer is mounted only while the entrance runs. Keeping it attached
  // afterwards would leave every answer block on its own offscreen buffer.
  val revealModifier =
    if (progress < 1f) {
      Modifier
        .graphicsLayer {
          alpha = CHAT_TEXT_REVEAL_START_ALPHA + (1f - CHAT_TEXT_REVEAL_START_ALPHA) * progress
        }
        .textBlockRevealBlur(progress)
    } else {
      Modifier
    }
  Box(modifier = revealModifier) {
    content()
  }
}

/** Blur needs RenderEffect, i.e. API 31+; older devices just get the fade. */
private fun Modifier.textBlockRevealBlur(progress: Float): Modifier {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
  val radius = (1f - progress.coerceIn(0f, 1f)) * CHAT_TEXT_REVEAL_BLUR_DP
  return if (radius >= 0.5f) blur(radius.dp) else this
}