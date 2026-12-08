package ai.openclaw.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class InboxNotificationsTest {
  private val zone = ZoneId.of("Asia/Shanghai")

  private fun at(
    year: Int,
    month: Int,
    day: Int,
    hour: Int = 12,
    minute: Int = 0,
  ): Long =
    ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

  private fun notification(id: String, timestampMs: Long = 0L): InboxNotification =
    InboxNotification(
      id = id,
      kind = InboxNotificationKind.Finished,
      title = "回复完成",
      detail = "done",
      timestampMs = timestampMs,
    )

  @Test
  fun `merge puts the newest first and drops seen ids`() {
    val first = notification("finished:a", 1L)
    val second = notification("finished:b", 2L)
    val merged = mergeInboxNotifications(listOf(first), second)
    assertEquals(listOf(second, first), merged)

    assertSame(merged, mergeInboxNotifications(merged, second.copy(detail = "changed")))
  }

  @Test
  fun `merge caps the ledger`() {
    val current = (1..3).map { notification("n:$it") }
    val merged = mergeInboxNotifications(current, notification("n:new"), limit = 3)
    assertEquals(listOf("n:new", "n:1", "n:2"), merged.map(InboxNotification::id))
  }

  @Test
  fun `time label uses a clock today and a calendar date before that`() {
    val today = at(2026, 12, 8, 9, 1)
    assertEquals("09:01", inboxNotificationTimeLabel(today, nowMs = at(2026, 12, 8, 12, 0), zone = zone))
    val yesterday = at(2026, 12, 7, 23, 30)
    assertEquals("2026/12/7", inboxNotificationTimeLabel(yesterday, nowMs = at(2026, 12, 8, 12, 0), zone = zone))
  }

  @Test
  fun `mark read flips every entry once`() {
    val items = listOf(notification("n:a"), notification("n:b"))
    val read = markInboxNotificationsRead(items)
    assertTrue(read.all(InboxNotification::read))
    assertSame(read, markInboxNotificationsRead(read))
  }

  @Test
  fun `timestamps accept iso strings and epoch millis`() {
    assertEquals(1_765_158_600_000L, parseInboxTimestampMs("1765158600000"))
    assertEquals(1_765_158_600_000L, parseInboxTimestampMs("2025-12-08T01:50:00Z"))
    assertEquals(null, parseInboxTimestampMs(""))
    assertEquals(null, parseInboxTimestampMs("nope"))
  }
}
