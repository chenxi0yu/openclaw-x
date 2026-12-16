package ai.openclaw.app

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Gateway and node attention events rendered in the Inbox sheet and mirrored to
 * Android notifications. The Gateway tab covers Gateway-side attention
 * (approvals, agent questions, scheduled-task failures, gateway updates); the
 * Node tab only holds messages the agent sends to this device. Reply-completed
 * notifications are intentionally not produced: finished replies stay in chat.
 */
@Serializable
enum class InboxNotificationKind {
  Approval,

  /** Legacy stored rows only; reply-complete notifications are no longer produced. */
  Finished,
  Question,

  /** Legacy stored rows only; current Gateways no longer expose the task ledger. */
  TaskFailed,
  CronFailed,
  CronOverdue,
  NodeMessage,
  Update,
}

/** Where the event came from: Gateway attention or a node.invoke system.notify. */
@Serializable
enum class InboxNotificationSource {
  Gateway,
  Node,
}

/** Categories the Inbox still delivers; Finished/TaskFailed exist only for stored rows. */
internal fun InboxNotificationKind.isInboxDeliverableKind(): Boolean =
  this != InboxNotificationKind.Finished && this != InboxNotificationKind.TaskFailed

@Serializable
data class InboxNotification(
  val id: String,
  val kind: InboxNotificationKind,
  val title: String,
  val detail: String,
  val timestampMs: Long,
  val source: InboxNotificationSource = InboxNotificationSource.Gateway,
  val read: Boolean = false,
  val sessionKey: String? = null,
  val agentId: String? = null,
)

internal const val maxInboxNotifications = 50

/** Newest first, deduped by stable id, capped; returns the same list when seen. */
internal fun mergeInboxNotifications(
  current: List<InboxNotification>,
  incoming: InboxNotification,
  limit: Int = maxInboxNotifications,
): List<InboxNotification> {
  if (current.any { it.id == incoming.id }) return current
  return (listOf(incoming) + current).take(limit)
}

internal fun markInboxNotificationsRead(current: List<InboxNotification>): List<InboxNotification> {
  if (current.all(InboxNotification::read)) return current
  return current.map { it.copy(read = true) }
}

private val inboxTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val inboxDateFormatter = DateTimeFormatter.ofPattern("yyyy/M/d")

/** HyperOS-style stamp: clock for today, calendar date for older items. */
internal fun inboxNotificationTimeLabel(
  timestampMs: Long,
  nowMs: Long = System.currentTimeMillis(),
  zone: ZoneId = ZoneId.systemDefault(),
): String {
  val time = Instant.ofEpochMilli(timestampMs).atZone(zone)
  val now = Instant.ofEpochMilli(nowMs).atZone(zone)
  return if (time.toLocalDate() == now.toLocalDate()) {
    inboxTimeFormatter.format(time)
  } else {
    inboxDateFormatter.format(time)
  }
}

/** The Gateway accepts ISO timestamps or epoch millis in task summaries. */
internal fun parseInboxTimestampMs(value: String?): Long? {
  val raw = value?.trim().orEmpty()
  if (raw.isEmpty()) return null
  raw.toLongOrNull()?.let { millis -> return millis.takeIf { it > 0 } }
  return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
}
