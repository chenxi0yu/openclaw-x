package ai.openclaw.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatInlineMathScaleTest {
  @Test
  fun tallInlineFractionFitsLineHeight() {
    assertEquals(0.5f, inlineChatMathScale(120, 200, maxWidthPx = null, maxHeightPx = 100f), 0.0001f)
  }

  @Test
  fun widthAndHeightCapsUseTheTighterScale() {
    assertEquals(0.4f, inlineChatMathScale(200, 100, maxWidthPx = 80f, maxHeightPx = 60f), 0.0001f)
  }

  @Test
  fun ordinaryInlineMathKeepsItsNaturalSize() {
    assertEquals(1f, inlineChatMathScale(40, 24, maxWidthPx = 100f, maxHeightPx = 32f), 0.0001f)
  }

  @Test
  fun invalidLayoutDoesNotScale() {
    assertEquals(1f, inlineChatMathScale(0, 0, maxWidthPx = 10f, maxHeightPx = 10f), 0.0001f)
  }
}