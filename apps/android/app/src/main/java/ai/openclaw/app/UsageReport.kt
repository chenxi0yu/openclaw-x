package ai.openclaw.app

import ai.openclaw.app.node.asObjectOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal const val USAGE_REPORT_SESSION_LIMIT = 1000
internal const val USAGE_REPORT_TIMEOUT_MS = 30_000L

internal data class UsageReportQuery(
  val startDate: String,
  val endDate: String,
  val timeZone: String,
  val utcOffset: String,
)

internal fun usageReportParamsJson(query: UsageReportQuery): String =
  buildJsonObject {
    put("startDate", query.startDate)
    put("endDate", query.endDate)
    put("mode", "specific")
    put("timeZone", query.timeZone)
    put("utcOffset", query.utcOffset)
    put("agentScope", "all")
    put("groupBy", "instance")
    put("limit", USAGE_REPORT_SESSION_LIMIT)
    put("includeContextWeight", false)
  }.toString()

internal data class UsageTotals(
  val input: Long = 0L,
  val output: Long = 0L,
  val cacheRead: Long = 0L,
  val cacheWrite: Long = 0L,
  val totalTokens: Long = 0L,
  val totalCost: Double = 0.0,
  val missingCostEntries: Long = 0L,
) {
  val cacheBase: Long
    get() = input + cacheRead + cacheWrite
}

internal data class UsageMessageCounts(
  val total: Int = 0,
  val user: Int = 0,
  val assistant: Int = 0,
  val toolCalls: Int = 0,
  val toolResults: Int = 0,
  val errors: Int = 0,
)

internal data class UsageToolCount(
  val name: String,
  val count: Int,
)

internal data class UsageGroupTotals(
  val name: String?,
  val provider: String? = null,
  val count: Int? = null,
  val totals: UsageTotals,
)

internal data class UsageCreatorActor(
  val type: String?,
  val id: String?,
  val identityType: String?,
  val identityId: String?,
  val label: String?,
)

internal data class UsageCreatorUsage(
  val key: String,
  val actor: UsageCreatorActor?,
  val totals: UsageTotals,
  val sessionCount: Int,
)

internal data class UsageDailyPoint(
  val date: String,
  val tokens: Long,
  val cost: Double,
  val messages: Int,
  val toolCalls: Int,
  val errors: Int,
)

internal data class UsageQuarterHourTokens(
  val date: String,
  val quarterIndex: Int,
  val totalTokens: Long,
)

internal data class UsageQuarterHourMessages(
  val date: String,
  val quarterIndex: Int,
  val total: Int,
  val errors: Int,
)

internal data class UsageSessionUsage(
  val totalTokens: Long,
  val totalCost: Double,
  val durationMs: Long,
  val quarterHourTokens: List<UsageQuarterHourTokens>,
  val quarterHourMessages: List<UsageQuarterHourMessages>,
)

internal data class UsageSessionEntry(
  val key: String,
  val label: String?,
  val agentId: String?,
  val creatorKey: String?,
  val createdActor: UsageCreatorActor?,
  val usage: UsageSessionUsage?,
)

internal data class UsageAggregates(
  val sessionCount: Int = 0,
  val messages: UsageMessageCounts = UsageMessageCounts(),
  val toolsTotalCalls: Int = 0,
  val uniqueTools: Int = 0,
  val tools: List<UsageToolCount> = emptyList(),
  val byModel: List<UsageGroupTotals> = emptyList(),
  val byProvider: List<UsageGroupTotals> = emptyList(),
  val byAgent: List<UsageGroupTotals> = emptyList(),
  val byChannel: List<UsageGroupTotals> = emptyList(),
  val byCreator: List<UsageCreatorUsage> = emptyList(),
  val daily: List<UsageDailyPoint> = emptyList(),
)

internal data class UsageReport(
  val startDate: String,
  val endDate: String,
  val totals: UsageTotals,
  val aggregates: UsageAggregates,
  val sessions: List<UsageSessionEntry>,
  val updatedAtMs: Long,
)

internal sealed interface UsageReportOutcome {
  data class Success(
    val report: UsageReport,
  ) : UsageReportOutcome

  data object Disconnected : UsageReportOutcome

  data class Failure(
    val message: String?,
  ) : UsageReportOutcome
}

internal fun parseUsageReport(root: JsonObject): UsageReport? {
  if (root["totals"] == null && root["sessions"] == null && root["aggregates"] == null) {
    return null
  }
  val sessions =
    (root["sessions"] as? JsonArray)
      ?.mapNotNull { item ->
        item.asObjectOrNull()?.let(::parseUsageSession)
      }.orEmpty()
  val messages = parseUsageMessages(root["aggregates"].asObjectOrNull()?.get("messages").asObjectOrNull())
  val aggregates =
    parseUsageAggregates(
      obj = root["aggregates"].asObjectOrNull(),
      messages = messages,
      fallbackSessionCount = sessions.size,
    )
  return UsageReport(
    startDate = root.stringOrNull("startDate").orEmpty(),
    endDate = root.stringOrNull("endDate").orEmpty(),
    totals = parseUsageTotals(root["totals"].asObjectOrNull()),
    aggregates = aggregates,
    sessions = sessions,
    updatedAtMs = root.longOrNull("updatedAt") ?: 0L,
  )
}

private fun parseUsageTotals(obj: JsonObject?): UsageTotals {
  if (obj == null) return UsageTotals()
  val input = obj.longOrZero("input")
  val output = obj.longOrZero("output")
  val cacheRead = obj.longOrZero("cacheRead")
  val cacheWrite = obj.longOrZero("cacheWrite")
  val totalTokens = obj.longOrNull("totalTokens") ?: (input + output + cacheRead + cacheWrite)
  return UsageTotals(
    input = input,
    output = output,
    cacheRead = cacheRead,
    cacheWrite = cacheWrite,
    totalTokens = totalTokens,
    totalCost = obj.doubleOrZero("totalCost"),
    missingCostEntries = obj.longOrZero("missingCostEntries"),
  )
}

private fun parseUsageMessages(obj: JsonObject?): UsageMessageCounts {
  if (obj == null) return UsageMessageCounts()
  return UsageMessageCounts(
    total = obj.intOrZero("total"),
    user = obj.intOrZero("user"),
    assistant = obj.intOrZero("assistant"),
    toolCalls = obj.intOrZero("toolCalls"),
    toolResults = obj.intOrZero("toolResults"),
    errors = obj.intOrZero("errors"),
  )
}

private fun parseUsageAggregates(
  obj: JsonObject?,
  messages: UsageMessageCounts,
  fallbackSessionCount: Int,
): UsageAggregates {
  if (obj == null) {
    return UsageAggregates(sessionCount = fallbackSessionCount, messages = messages)
  }
  val toolsObj = obj["tools"].asObjectOrNull()
  val tools =
    (toolsObj?.get("tools") as? JsonArray)
      ?.mapNotNull { item ->
        val tool = item.asObjectOrNull() ?: return@mapNotNull null
        val name = tool.stringOrNull("name") ?: return@mapNotNull null
        UsageToolCount(name = name, count = tool.intOrZero("count"))
      }.orEmpty()
  return UsageAggregates(
    sessionCount = obj.intOrNull("sessionCount") ?: fallbackSessionCount,
    messages = messages,
    toolsTotalCalls = toolsObj?.intOrNull("totalCalls") ?: messages.toolCalls,
    uniqueTools = toolsObj?.intOrNull("uniqueTools") ?: tools.size,
    tools = tools,
    byModel = parseUsageGroups(obj["byModel"] as? JsonArray, nameKey = "model"),
    byProvider = parseUsageGroups(obj["byProvider"] as? JsonArray, nameKey = "provider"),
    byAgent = parseUsageGroups(obj["byAgent"] as? JsonArray, nameKey = "agentId"),
    byChannel = parseUsageGroups(obj["byChannel"] as? JsonArray, nameKey = "channel"),
    byCreator = parseUsageCreators(obj["byCreator"] as? JsonArray),
    daily = parseUsageDaily(obj["daily"] as? JsonArray),
  )
}

private fun parseUsageGroups(
  array: JsonArray?,
  nameKey: String,
): List<UsageGroupTotals> =
  array
    ?.mapNotNull { item ->
      val obj = item.asObjectOrNull() ?: return@mapNotNull null
      val totalsObj = obj["totals"].asObjectOrNull() ?: return@mapNotNull null
      UsageGroupTotals(
        name = obj.stringOrNull(nameKey),
        provider = obj.stringOrNull("provider"),
        count = obj.intOrNull("count"),
        totals = parseUsageTotals(totalsObj),
      )
    }.orEmpty()

private fun parseUsageCreators(array: JsonArray?): List<UsageCreatorUsage> =
  array
    ?.mapNotNull { item ->
      val obj = item.asObjectOrNull() ?: return@mapNotNull null
      val totalsObj = obj["totals"].asObjectOrNull() ?: return@mapNotNull null
      UsageCreatorUsage(
        key = obj.stringOrNull("key") ?: "unknown",
        actor = parseUsageCreatorActor(obj["actor"]),
        totals = parseUsageTotals(totalsObj),
        sessionCount = obj.intOrZero("sessionCount"),
      )
    }.orEmpty()

private fun parseUsageDaily(array: JsonArray?): List<UsageDailyPoint> =
  array
    ?.mapNotNull { item ->
      val obj = item.asObjectOrNull() ?: return@mapNotNull null
      val date = obj.stringOrNull("date") ?: return@mapNotNull null
      UsageDailyPoint(
        date = date,
        tokens = obj.longOrZero("tokens"),
        cost = obj.doubleOrZero("cost"),
        messages = obj.intOrZero("messages"),
        toolCalls = obj.intOrZero("toolCalls"),
        errors = obj.intOrZero("errors"),
      )
    }.orEmpty()

private fun parseUsageCreatorActor(element: JsonElement?): UsageCreatorActor? {
  val obj = element.asObjectOrNull() ?: return null
  val identity = obj["identity"].asObjectOrNull()
  return UsageCreatorActor(
    type = obj.stringOrNull("type"),
    id = obj.stringOrNull("id"),
    identityType = identity.stringOrNull("type"),
    identityId = identity.stringOrNull("id"),
    label = obj.stringOrNull("label") ?: identity.stringOrNull("label"),
  )
}

private fun parseUsageSession(obj: JsonObject): UsageSessionEntry? {
  val key = obj.stringOrNull("key") ?: return null
  val usageObj = obj["usage"].asObjectOrNull()
  val usage =
    usageObj?.let { raw ->
      UsageSessionUsage(
        totalTokens = raw.longOrZero("totalTokens"),
        totalCost = raw.doubleOrZero("totalCost"),
        durationMs = raw.longOrZero("durationMs").coerceAtLeast(0L),
        quarterHourTokens =
          (raw["utcQuarterHourTokenUsage"] as? JsonArray)
            ?.mapNotNull { item ->
              val point = item.asObjectOrNull() ?: return@mapNotNull null
              val date = point.stringOrNull("date") ?: return@mapNotNull null
              val quarterIndex = point.intOrNull("quarterIndex") ?: return@mapNotNull null
              if (quarterIndex !in 0..95) return@mapNotNull null
              UsageQuarterHourTokens(
                date = date,
                quarterIndex = quarterIndex,
                totalTokens = point.longOrZero("totalTokens"),
              )
            }.orEmpty(),
        quarterHourMessages =
          (raw["utcQuarterHourMessageCounts"] as? JsonArray)
            ?.mapNotNull { item ->
              val point = item.asObjectOrNull() ?: return@mapNotNull null
              val date = point.stringOrNull("date") ?: return@mapNotNull null
              val quarterIndex = point.intOrNull("quarterIndex") ?: return@mapNotNull null
              if (quarterIndex !in 0..95) return@mapNotNull null
              UsageQuarterHourMessages(
                date = date,
                quarterIndex = quarterIndex,
                total = point.intOrZero("total"),
                errors = point.intOrZero("errors"),
              )
            }.orEmpty(),
      )
    }
  return UsageSessionEntry(
    key = key,
    label = obj.stringOrNull("label"),
    agentId = obj.stringOrNull("agentId"),
    creatorKey = obj.stringOrNull("creatorKey"),
    createdActor = parseUsageCreatorActor(obj["createdActor"]),
    usage = usage,
  )
}

private fun JsonObject?.stringOrNull(key: String): String? {
  val primitive = this?.get(key) as? JsonPrimitive ?: return null
  val raw = primitive.contentOrNull ?: return null
  return raw.trim().takeIf { it.isNotEmpty() }
}

private fun JsonObject.longOrNull(key: String): Long? =
  (this[key] as? JsonPrimitive)
    ?.contentOrNull
    ?.trim()
    ?.let { raw -> raw.toLongOrNull() ?: raw.toDoubleOrNull()?.toLong() }

private fun JsonObject.longOrZero(key: String): Long = longOrNull(key) ?: 0L

private fun JsonObject.intOrNull(key: String): Int? = longOrNull(key)?.toInt()

private fun JsonObject.intOrZero(key: String): Int = intOrNull(key) ?: 0

private fun JsonObject.doubleOrZero(key: String): Double =
  (this[key] as? JsonPrimitive)
    ?.contentOrNull
    ?.trim()
    ?.toDoubleOrNull() ?: 0.0
