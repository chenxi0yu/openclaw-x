package ai.openclaw.app

import ai.openclaw.app.chat.ChatQuestionPrompt
import ai.openclaw.app.gateway.GatewayUpdateAvailableSummary
import ai.openclaw.app.node.asObjectOrNull
import ai.openclaw.app.node.asStringOrNull
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

private const val inboxChannelId = "openclaw.inbox"
private const val inboxLaunchRequestCode = 4
private const val inboxDetailMaxChars = 180

/**
 * Turns Gateway attention events (the same five families that drive Web Push and
 * the Control UI Inbox) into a device-local notification ledger. The ledger is
 * the catch-up record: events observed while the app is away are re-derived from
 * Gateway state on the next connect and only new ids surface.
 */
internal class InboxNotificationRecorder(
  private val context: Context,
  private val prefs: SecurePrefs,
  private val json: Json,
) {
  fun observeApprovals(approvals: List<GatewayExecApprovalSummary>) {
    val now = System.currentTimeMillis()
    approvals.forEach { approval ->
      val detail =
        approval.commandPreview
          ?.trim()
          ?.takeIf(String::isNotEmpty)
          ?.take(inboxDetailMaxChars)
          ?: "有一条执行请求等待审批。"
      record(
        InboxNotification(
          id = "approval:${approval.id}",
          kind = InboxNotificationKind.Approval,
          title = "执行审批请求",
          detail = detail,
          timestampMs = approval.createdAtMs ?: now,
        ),
        notify = true,
      )
    }
  }

  fun observeQuestions(prompts: List<ChatQuestionPrompt>) {
    prompts.forEach { prompt ->
      val record = prompt.record
      if (record.status != "pending") return@forEach
      val question = record.questions.firstOrNull()
      record(
        InboxNotification(
          id = "question:${record.id}",
          kind = InboxNotificationKind.Question,
          title = question?.header?.trim()?.takeIf(String::isNotEmpty) ?: "需要你的回答",
          detail =
            question?.question
              ?.trim()
              ?.takeIf(String::isNotEmpty)
              ?.take(inboxDetailMaxChars)
              ?: "智能体有一个问题等待回答。",
          timestampMs = record.createdAtMs,
          sessionKey = record.sessionKey?.trim()?.takeIf(String::isNotEmpty),
          agentId = record.agentId?.trim()?.takeIf(String::isNotEmpty),
        ),
        notify = true,
      )
    }
  }

  /** Recorded for the Inbox history only; the reply notifier owns the real pop. */
  fun recordFinishedReply(
    sessionKey: String,
    agentId: String?,
    runId: String,
    text: String,
  ) {
    val id = runId.trim().takeIf(String::isNotEmpty) ?: return
    record(
      InboxNotification(
        id = "finished:$id",
        kind = InboxNotificationKind.Finished,
        title = "回复完成",
        detail =
          text
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(120)
            .ifEmpty { "回复已完成。" },
        timestampMs = System.currentTimeMillis(),
        sessionKey = sessionKey.trim().takeIf(String::isNotEmpty),
        agentId = agentId?.trim()?.takeIf(String::isNotEmpty),
      ),
      notify = false,
    )
  }

  fun handleGatewayEvent(
    event: String,
    payloadJson: String?,
  ) {
    if (payloadJson.isNullOrBlank()) return
    val payload =
      runCatching { json.parseToJsonElement(payloadJson).asObjectOrNull() }
        .getOrNull()
        ?: return
    when (event) {
      "task" -> recordTaskEvent(payload)
      "cron" -> recordCronEvent(payload)
    }
  }

  fun recordTaskFailure(
    taskId: String,
    title: String?,
    detail: String?,
    timestampMs: Long,
  ) {
    val id = taskId.trim().takeIf(String::isNotEmpty) ?: return
    record(
      InboxNotification(
        id = "task:$id",
        kind = InboxNotificationKind.TaskFailed,
        title = title?.trim()?.takeIf(String::isNotEmpty) ?: "后台任务失败",
        detail =
          detail
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            ?.takeIf(String::isNotEmpty)
            ?.take(inboxDetailMaxChars)
            ?: "后台任务失败，需要处理。",
        timestampMs = timestampMs,
      ),
      notify = true,
    )
  }

  fun recordCronAttention(
    jobId: String,
    name: String?,
    timestampMs: Long,
    overdue: Boolean,
  ) {
    val id = jobId.trim().takeIf(String::isNotEmpty) ?: return
    val overdueKey = if (overdue) "cron-overdue:$id:$timestampMs" else "cron:$id:$timestampMs"
    record(
      InboxNotification(
        id = overdueKey,
        kind = if (overdue) InboxNotificationKind.CronOverdue else InboxNotificationKind.CronFailed,
        title = name?.trim()?.takeIf(String::isNotEmpty) ?: "定时任务",
        detail = "需要关注",
        timestampMs = timestampMs,
      ),
      notify = true,
    )
  }

  /**
   * A node.invoke system.notify already posted its own Android notification via
   * SystemHandler; this only files it under the 节点 tab.
   */
  fun recordNodeNotification(
    title: String,
    body: String,
  ) {
    val now = System.currentTimeMillis()
    record(
      InboxNotification(
        id = "node:${now}:${java.util.UUID.randomUUID()}",
        kind = InboxNotificationKind.NodeMessage,
        title = title.trim().ifEmpty { "节点通知" },
        detail = body.trim().ifEmpty { "收到一条节点通知。" }.take(inboxDetailMaxChars),
        timestampMs = now,
        source = InboxNotificationSource.Node,
      ),
      notify = false,
    )
  }

  /** Gateway hello/update.available carries the release the operator can install. */
  fun observeGatewayUpdate(update: GatewayUpdateAvailableSummary?) {
    val latest = update?.latestVersion?.trim()?.takeIf(String::isNotEmpty) ?: return
    val current = update.currentVersion?.trim().orEmpty()
    val channel = update.channel?.trim().orEmpty()
    val detail =
      buildString {
        if (current.isNotEmpty()) append(current).append(" → ")
        append(latest)
        if (channel.isNotEmpty()) append(" · ").append(channel)
      }
    record(
      InboxNotification(
        id = "gateway-update:$latest",
        kind = InboxNotificationKind.Update,
        title = "网关有可用更新",
        detail = detail,
        timestampMs = System.currentTimeMillis(),
      ),
      notify = true,
    )
  }

  private fun record(
    notification: InboxNotification,
    notify: Boolean,
  ) {
    val added = prefs.recordInboxNotification(notification)
    if (added && notify) postInboxNotification(context, notification)
  }

  private fun recordTaskEvent(payload: JsonObject) {
    if (payload.string("action")?.trim()?.lowercase() != "upserted") return
    val task = payload["task"].asObjectOrNull() ?: return
    val status = task.string("status")?.trim()?.lowercase() ?: return
    if (status != "failed" && status != "timed_out") return
    val taskId = task.string("id")?.trim().orEmpty()
    if (taskId.isEmpty()) return
    val timestampMs =
      parseInboxTimestampMs(task.string("endedAt"))
        ?: parseInboxTimestampMs(task.string("updatedAt"))
        ?: System.currentTimeMillis()
    recordTaskFailure(
      taskId = taskId,
      title = task.string("title"),
      detail = task.string("error") ?: task.string("terminalSummary") ?: task.string("progressSummary"),
      timestampMs = timestampMs,
    )
  }

  private fun recordCronEvent(payload: JsonObject) {
    if (payload.string("action")?.trim()?.lowercase() != "finished") return
    if (payload.string("status")?.trim()?.lowercase() != "error") return
    val jobId = payload.string("jobId")?.trim().orEmpty()
    if (jobId.isEmpty()) return
    val job = payload["job"].asObjectOrNull()
    val state = job?.get("state").asObjectOrNull()
    val timestampMs =
      state?.long("lastRunAtMs")
        ?: parseInboxTimestampMs(payload.string("finishedAt"))
        ?: System.currentTimeMillis()
    recordCronAttention(
      jobId = jobId,
      name = job?.string("name"),
      timestampMs = timestampMs,
      overdue = false,
    )
  }
}

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject?.long(key: String): Long? = (this?.get(key) as? JsonPrimitive)?.longOrNull

/** Real Android notification for a newly observed Gateway event. */
internal fun postInboxNotification(
  context: Context,
  notification: InboxNotification,
) {
  if (
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
    PackageManager.PERMISSION_GRANTED
  ) {
    return
  }
  ensureInboxNotificationChannel(context)
  val builder =
    NotificationCompat
      .Builder(context, inboxChannelId)
      .setSmallIcon(R.mipmap.ic_launcher_monochrome)
      .setContentTitle(notification.title)
      .setContentText(notification.detail)
      .setStyle(NotificationCompat.BigTextStyle().bigText(notification.detail))
      .setWhen(notification.timestampMs)
      .setShowWhen(true)
      .setAutoCancel(true)
      .setCategory(NotificationCompat.CATEGORY_STATUS)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setContentIntent(mainActivityPendingIntent(context, inboxLaunchRequestCode))
  context
    .getSystemService(NotificationManager::class.java)
    .notify(notification.id.hashCode(), builder.build())
}

internal fun ensureInboxNotificationChannel(context: Context) {
  val channel =
    NotificationChannel(
      inboxChannelId,
      "收件箱",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "网关通知"
      lockscreenVisibility = Notification.VISIBILITY_PRIVATE
      setShowBadge(true)
    }
  context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}
