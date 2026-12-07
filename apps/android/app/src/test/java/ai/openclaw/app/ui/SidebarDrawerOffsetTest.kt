package ai.openclaw.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SidebarDrawerOffsetTest {
  @Test
  fun uninitializedOffsetRestsAtTheClosedPosition() {
    // A NaN translation in the pushed content layer poisons hit testing for the
    // entire shell until the drawer has been dragged once.
    assertEquals(-1080f, resolvedDrawerOffset(Float.NaN, 1080f), 0f)
  }

  @Test
  fun measuredOffsetsPassThrough() {
    assertEquals(-1080f, resolvedDrawerOffset(-1080f, 1080f), 0f)
    assertEquals(-240f, resolvedDrawerOffset(-240f, 1080f), 0f)
    assertEquals(0f, resolvedDrawerOffset(0f, 1080f), 0f)
  }
}
