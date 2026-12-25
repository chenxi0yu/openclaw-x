package ai.openclaw.app.ui

import ai.openclaw.app.UsageAggregates
import ai.openclaw.app.UsageCreatorActor
import ai.openclaw.app.UsageCreatorUsage
import ai.openclaw.app.UsageDailyPoint
import ai.openclaw.app.UsageGroupTotals
import ai.openclaw.app.UsageReport
import ai.openclaw.app.UsageReportQuery
import ai.openclaw.app.UsageSessionEntry
import ai.openclaw.app.UsageTotals
import ai.openclaw.app.ui.chat.formatCompactTokenCount
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

internal enum class UsagePeriodMode {
  Day,
  Week,
  Month,
}

internal data class UsagePeriodRange(
  val start: LocalDate,
  val end: LocalDate,
)

internal data class UsageChartSlot(
  val tokens: Long,
  val axisLabel: String?,
  val tooltipTitle: String,
)

internal data class UsageCreatorRow(
  val key: String,
  val label: String,
  val identityType: String?,
  val identityId: String?,
  val totalTokens: Long,
  val fraction: Float,
)

internal data class UsageOverviewMetric(
  val title: String,
  val value: String,
)

internal data class UsageInsightItem(
  val label: String,
  val value: String,
  val sub: String?,
  val fraction: Float,
)

internal data class UsageInsightSection(
  val title: String,
  val emptyText: String,
  val items: List<UsageInsightItem>,
  val isError: Boolean = false,
)

internal fun usageCurrentPeriodAnchor(
  mode: UsagePeriodMode,
  today: LocalDate,
): LocalDate =
  when (mode) {
    UsagePeriodMode.Day -> today
    UsagePeriodMode.Week -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    UsagePeriodMode.Month -> today.withDayOfMonth(1)
  }

internal fun usagePeriodAnchor(
  mode: UsagePeriodMode,
  anchor: LocalDate,
  today: LocalDate,
): LocalDate {
  val current = usageCurrentPeriodAnchor(mode, today)
  return if (anchor > current) current else anchor
}

internal fun usagePeriodRange(
  mode: UsagePeriodMode,
  anchor: LocalDate,
  today: LocalDate,
): UsagePeriodRange {
  val safe = usagePeriodAnchor(mode, anchor, today)
  val start =
    when (mode) {
      UsagePeriodMode.Day -> safe
      UsagePeriodMode.Week -> safe
      UsagePeriodMode.Month -> safe.withDayOfMonth(1)
    }
  val nominalEnd =
    when (mode) {
      UsagePeriodMode.Day -> start
      UsagePeriodMode.Week -> start.plusDays(6)
      UsagePeriodMode.Month -> start.withDayOfMonth(start.lengthOfMonth())
    }
  return UsagePeriodRange(start = start, end = if (nominalEnd > today) today else nominalEnd)
}

internal fun usagePeriodShift(
  mode: UsagePeriodMode,
  anchor: LocalDate,
  steps: Int,
): LocalDate =
  when (mode) {
    UsagePeriodMode.Day -> anchor.plusDays(steps.toLong())
    UsagePeriodMode.Week -> anchor.plusWeeks(steps.toLong())
    UsagePeriodMode.Month -> anchor.plusMonths(steps.toLong())
  }

internal fun usagePeriodCanAdvance(
  mode: UsagePeriodMode,
  anchor: LocalDate,
  today: LocalDate,
): Boolean = anchor < usageCurrentPeriodAnchor(mode, today)

internal fun usagePeriodLabel(
  mode: UsagePeriodMode,
  anchor: LocalDate,
  today: LocalDate,
): String {
  val current = usageCurrentPeriodAnchor(mode, today)
  val safe = if (anchor > current) current else anchor
  return when (mode) {
    UsagePeriodMode.Day -> {
      if (safe == today) {
        "今日token使用量"
      } else {
        "${safe.monthValue}月${safe.dayOfMonth}日使用量"
      }
    }

    UsagePeriodMode.Week -> {
      if (safe == current) {
        "本周token使用量"
      } else {
        val range = usagePeriodRange(mode, safe, today)
        "${range.start.monthValue}月${range.start.dayOfMonth}日-${range.end.monthValue}月${range.end.dayOfMonth}日使用量"
      }
    }

    UsagePeriodMode.Month -> {
      if (safe == current) {
        "本月token使用量"
      } else {
        "${safe.monthValue}月使用量"
      }
    }
  }
}

internal fun usageReportQuery(
  range: UsagePeriodRange,
  zone: ZoneId = ZoneId.systemDefault(),
  now: ZonedDateTime = ZonedDateTime.now(zone),
): UsageReportQuery =
  UsageReportQuery(
    startDate = range.start.toString(),
    endDate = range.end.toString(),
    timeZone = zone.id,
    utcOffset = formatUsageUtcOffset(now.offset),
  )

internal fun formatUsageUtcOffset(offset: ZoneOffset): String {
  val totalMinutes = offset.totalSeconds / 60
  val sign = if (totalMinutes >= 0) "+" else "-"
  val absolute = abs(totalMinutes)
  val hours = absolute / 60
  val minutes = absolute % 60
  return if (minutes == 0) {
    "UTC$sign$hours"
  } else {
    "UTC$sign$hours:${minutes.toString().padStart(2, '0')}"
  }
}

internal fun usageQuarterHourLocalDateTime(
  date: String,
  quarterIndex: Int,
  zone: ZoneId,
): LocalDateTime? {
  if (quarterIndex !in 0..95) return null
  val utcDate = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
  val instant = utcDate.atStartOfDay(ZoneOffset.UTC).toInstant().plusSeconds(quarterIndex * 900L)
  return instant.atZone(zone).toLocalDateTime()
}

internal fun buildUsageChartSlots(
  report: UsageReport,
  mode: UsagePeriodMode,
  anchor: LocalDate,
  today: LocalDate,
  zone: ZoneId,
): List<UsageChartSlot> =
  when (mode) {
    UsagePeriodMode.Day -> buildUsageHourlySlots(report, usagePeriodAnchor(mode, anchor, today), zone)
    UsagePeriodMode.Week -> buildUsageWeekSlots(report, usagePeriodAnchor(mode, anchor, today))
    UsagePeriodMode.Month -> buildUsageMonthSlots(report, usagePeriodAnchor(mode, anchor, today))
  }

private fun buildUsageHourlySlots(
  report: UsageReport,
  date: LocalDate,
  zone: ZoneId,
): List<UsageChartSlot> {
  val hourly = LongArray(24)
  report.sessions.forEach { entry ->
    entry.usage?.quarterHourTokens?.forEach { point ->
      val local = usageQuarterHourLocalDateTime(point.date, point.quarterIndex, zone) ?: return@forEach
      if (local.toLocalDate() == date) {
        hourly[local.hour] += point.totalTokens.coerceAtLeast(0L)
      }
    }
  }
  return (0 until 24).map { hour ->
    UsageChartSlot(
      tokens = hourly[hour],
      axisLabel = null,
      tooltipTitle = "${twoDigits(hour)}:00-${twoDigits(hour + 1)}:00 token使用量",
    )
  }
}

private fun buildUsageWeekSlots(
  report: UsageReport,
  anchor: LocalDate,
): List<UsageChartSlot> {
  val start = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
  val daily = report.dailyTokensByDate()
  return (0 until 7).map { offset ->
    val date = start.plusDays(offset.toLong())
    UsageChartSlot(
      tokens = daily[date.toString()] ?: 0L,
      axisLabel = usageWeekDayLabel(offset),
      tooltipTitle = "${date.monthValue}月${date.dayOfMonth}日 token使用量",
    )
  }
}

private fun buildUsageMonthSlots(
  report: UsageReport,
  anchor: LocalDate,
): List<UsageChartSlot> {
  val start = anchor.withDayOfMonth(1)
  val daily = report.dailyTokensByDate()
  val days = start.lengthOfMonth()
  val labeledDays = setOf(1, 7, 14, 21, days)
  return (1..days).map { dayOfMonth ->
    val date = start.withDayOfMonth(dayOfMonth)
    UsageChartSlot(
      tokens = daily[date.toString()] ?: 0L,
      axisLabel = if (dayOfMonth in labeledDays) "${dayOfMonth}日" else null,
      tooltipTitle = "${date.monthValue}月${date.dayOfMonth}日 token使用量",
    )
  }
}

private fun UsageReport.dailyTokensByDate(): Map<String, Long> {
  val totals = mutableMapOf<String, Long>()
  aggregates.daily.forEach { day ->
    totals[day.date] = (totals[day.date] ?: 0L) + day.tokens.coerceAtLeast(0L)
  }
  return totals
}

private fun usageWeekDayLabel(offset: Int): String = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[offset.coerceIn(0, 6)]

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

internal fun buildUsageCreatorRows(report: UsageReport): List<UsageCreatorRow> {
  val source =
    report.aggregates.byCreator.ifEmpty { usageCreatorsFromSessions(report.sessions) }
  val visible = source.filter { it.totals.totalTokens > 0L }
  val total = visible.sumOf { it.totals.totalTokens }.coerceAtLeast(1L)
  return visible
    .sortedWith(
      compareByDescending<UsageCreatorUsage> { it.totals.totalTokens }
        .thenBy { it.key },
    ).map { creator ->
      UsageCreatorRow(
        key = creator.key,
        label = usageCreatorLabel(creator.actor),
        identityType = creator.actor?.identityType,
        identityId = creator.actor?.identityId,
        totalTokens = creator.totals.totalTokens,
        fraction = (creator.totals.totalTokens.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f),
      )
    }
}

private fun usageCreatorsFromSessions(sessions: List<UsageSessionEntry>): List<UsageCreatorUsage> {
  val grouped = LinkedHashMap<String, CreatorAccumulator>()
  sessions.forEach { entry ->
    val key = entry.creatorKey?.takeIf { it.isNotBlank() } ?: "unknown"
    val accumulator = grouped.getOrPut(key) { CreatorAccumulator(key = key, actor = entry.createdActor) }
    if (accumulator.actor == null) accumulator.actor = entry.createdActor
    accumulator.totalTokens += (entry.usage?.totalTokens ?: 0L).coerceAtLeast(0L)
    accumulator.sessionCount += 1
  }
  return grouped.values.map { accumulator ->
    UsageCreatorUsage(
      key = accumulator.key,
      actor = accumulator.actor,
      totals = UsageTotals(totalTokens = accumulator.totalTokens),
      sessionCount = accumulator.sessionCount,
    )
  }
}

private class CreatorAccumulator(
  val key: String,
  var actor: UsageCreatorActor?,
) {
  var totalTokens: Long = 0L
  var sessionCount: Int = 0
}

internal fun usageCreatorLabel(actor: UsageCreatorActor?): String {
  if (actor == null) return "未记录"
  val label = actor.label?.trim()?.takeIf { it.isNotEmpty() }
  if (label != null) return label
  val identityId = actor.identityId?.trim()?.takeIf { it.isNotEmpty() }
  if (actor.identityType == "profile" && identityId != null) return identityId
  if (actor.type == "system") return "系统"
  val actorId = actor.id?.trim()?.takeIf { it.isNotEmpty() }
  return actorId ?: identityId ?: "未知"
}

internal fun buildUsageOverviewMetrics(report: UsageReport): List<UsageOverviewMetric> {
  val totals = report.totals
  val aggregates = report.aggregates
  val messages = aggregates.messages
  val durationSumMs =
    report.sessions.sumOf { entry ->
      (entry.usage?.durationMs ?: 0L).coerceAtLeast(0L)
    }
  val throughputPerMinute =
    if (durationSumMs > 0L) {
      totals.totalTokens.toDouble() / (durationSumMs / 60_000.0)
    } else {
      null
    }
  val cacheBase = totals.cacheBase
  val cacheHitRate = if (cacheBase > 0L) totals.cacheRead.toDouble() / cacheBase.toDouble() else null
  val errorRatePercent =
    if (messages.total > 0) messages.errors.toDouble() / messages.total.toDouble() * 100.0 else 0.0
  val avgTokens =
    if (messages.total > 0) {
      (totals.totalTokens.toDouble() / messages.total.toDouble()).roundToLong()
    } else {
      0L
    }
  val avgCost = if (messages.total > 0) totals.totalCost / messages.total.toDouble() else 0.0
  return listOf(
    UsageOverviewMetric("消息", messages.total.toString()),
    UsageOverviewMetric(
      "吞吐量",
      throughputPerMinute?.let { "${formatUsageTokensCompact(it.roundToLong())} token/分钟" } ?: "—",
    ),
    UsageOverviewMetric("工具调用", aggregates.toolsTotalCalls.toString()),
    UsageOverviewMetric("平均 Token / 条消息", formatUsageTokensCompact(avgTokens)),
    UsageOverviewMetric("缓存命中率", cacheHitRate?.let { formatUsagePercent(it * 100.0, 1) } ?: "—"),
    UsageOverviewMetric("错误率", formatUsagePercent(errorRatePercent, 2)),
    UsageOverviewMetric("平均成本 / 条消息", formatUsageCost(avgCost)),
    UsageOverviewMetric("会话", aggregates.sessionCount.toString()),
    UsageOverviewMetric("错误", messages.errors.toString()),
  )
}

internal fun buildUsageOverviewSections(
  report: UsageReport,
  zone: ZoneId,
): List<UsageInsightSection> {
  val aggregates = report.aggregates
  val providers =
    aggregates.byProvider
      .groupBy { (it.name ?: "").trim().lowercase(Locale.ROOT) }
      .map { (_, group) ->
        UsageGroupTotals(
          name =
            group.firstNotNullOfOrNull { item ->
              val rawName = item.name?.trim()
              rawName?.takeIf(String::isNotEmpty)
            },
          count = group.sumOf { it.count ?: 0 },
          totals = sumUsageTotals(group.map { it.totals }),
        )
      }
  return listOf(
    UsageInsightSection(
      title = "热门模型",
      emptyText = "暂无模型数据。",
      items =
        buildUsageGroupInsightItems(
          entries = aggregates.byModel,
          limit = 5,
          includeProvider = true,
          includeCount = true,
          labelOf = { it.name ?: "未知" },
        ),
    ),
    UsageInsightSection(
      title = "提供商排行",
      emptyText = "暂无提供商数据。",
      items =
        buildUsageGroupInsightItems(
          entries = providers,
          limit = 5,
          includeProvider = false,
          includeCount = true,
          labelOf = { it.name ?: "未知" },
        ),
    ),
    UsageInsightSection(
      title = "工具排行",
      emptyText = "暂无工具调用。",
      items = buildUsageToolInsightItems(aggregates),
    ),
    UsageInsightSection(
      title = "热门智能体",
      emptyText = "暂无智能体数据。",
      items =
        buildUsageGroupInsightItems(
          entries = aggregates.byAgent,
          limit = 5,
          includeProvider = false,
          includeCount = false,
          labelOf = { it.name ?: "未知" },
        ),
    ),
    UsageInsightSection(
      title = "热门渠道",
      emptyText = "暂无渠道数据。",
      items =
        buildUsageGroupInsightItems(
          entries = aggregates.byChannel,
          limit = 5,
          includeProvider = false,
          includeCount = false,
          labelOf = { it.name ?: "未知" },
        ),
    ),
    UsageInsightSection(
      title = "错误高峰日期",
      emptyText = "暂无错误数据。",
      items = buildUsageErrorDayItems(aggregates.daily),
      isError = true,
    ),
    UsageInsightSection(
      title = "错误高峰时段",
      emptyText = "暂无错误数据。",
      items = buildUsageErrorHourItems(report, zone),
      isError = true,
    ),
  )
}

private fun buildUsageGroupInsightItems(
  entries: List<UsageGroupTotals>,
  limit: Int,
  includeProvider: Boolean,
  includeCount: Boolean,
  labelOf: (UsageGroupTotals) -> String,
): List<UsageInsightItem> {
  val visible =
    entries
      .filter { it.totals.totalTokens > 0L || it.totals.totalCost > 0.0 }
      .sortedWith(
        compareByDescending<UsageGroupTotals> { it.totals.totalCost }
          .thenByDescending { it.totals.totalTokens },
      ).take(limit)
  val maxWeight = visible.maxOfOrNull { usageGroupWeight(it.totals) } ?: 0.0
  return visible.map { entry ->
    val subParts =
      buildList {
        if (includeProvider) {
          val provider = entry.provider?.trim()
          if (!provider.isNullOrEmpty()) add(provider)
        }
        add(formatUsageTokensCompact(entry.totals.totalTokens))
        if (includeCount) {
          entry.count?.let { add("$it 条消息") }
        }
      }
    UsageInsightItem(
      label = labelOf(entry),
      value = formatUsageGroupCost(entry.totals),
      sub = subParts.joinToString(" · "),
      fraction = usageFraction(usageGroupWeight(entry.totals), maxWeight),
    )
  }
}

private fun buildUsageToolInsightItems(aggregates: UsageAggregates): List<UsageInsightItem> {
  val tools = aggregates.tools.sortedByDescending { it.count }.take(6)
  val maxCount = tools.maxOfOrNull { it.count } ?: 0
  return tools.map { tool ->
    UsageInsightItem(
      label = tool.name,
      value = "${tool.count} 次调用",
      sub = null,
      fraction = if (maxCount > 0) tool.count.toFloat() / maxCount.toFloat() else 0f,
    )
  }
}

private fun buildUsageErrorDayItems(daily: List<UsageDailyPoint>): List<UsageInsightItem> {
  val candidates =
    daily
      .filter { it.messages > 0 && it.errors > 0 }
      .map { day ->
        UsageErrorCandidate(
          label = formatUsageDateLabel(day.date),
          rate = day.errors.toDouble() / day.messages.toDouble(),
          errors = day.errors,
          messages = day.messages,
          tokens = day.tokens,
        )
      }
  val top =
    candidates
      .sortedWith(compareByDescending<UsageErrorCandidate> { it.rate }.thenByDescending { it.errors })
      .take(5)
  val maxRate = top.maxOfOrNull { it.rate } ?: 0.0
  return top.map { candidate ->
    UsageInsightItem(
      label = candidate.label,
      value = formatUsagePercent(candidate.rate * 100.0, 2),
      sub = errorCandidateSub(candidate, includeTokens = true),
      fraction = usageFraction(candidate.rate, maxRate),
    )
  }
}

private fun buildUsageErrorHourItems(
  report: UsageReport,
  zone: ZoneId,
): List<UsageInsightItem> {
  val hourErrors = IntArray(24)
  val hourMessages = IntArray(24)
  report.sessions.forEach { entry ->
    entry.usage?.quarterHourMessages?.forEach { point ->
      val local = usageQuarterHourLocalDateTime(point.date, point.quarterIndex, zone) ?: return@forEach
      hourErrors[local.hour] += point.errors.coerceAtLeast(0)
      hourMessages[local.hour] += point.total.coerceAtLeast(0)
    }
  }
  val candidates =
    (0 until 24).mapNotNull { hour ->
      val errors = hourErrors[hour]
      val total = hourMessages[hour]
      if (total <= 0 || errors <= 0) {
        null
      } else {
        UsageErrorCandidate(
          label = "${twoDigits(hour)}:00-${twoDigits(hour + 1)}:00",
          rate = errors.toDouble() / total.toDouble(),
          errors = errors,
          messages = total,
          tokens = 0L,
        )
      }
    }
  val top =
    candidates
      .sortedWith(compareByDescending<UsageErrorCandidate> { it.rate }.thenByDescending { it.errors })
      .take(5)
  val maxRate = top.maxOfOrNull { it.rate } ?: 0.0
  return top.map { candidate ->
    UsageInsightItem(
      label = candidate.label,
      value = formatUsagePercent(candidate.rate * 100.0, 2),
      sub = errorCandidateSub(candidate, includeTokens = false),
      fraction = usageFraction(candidate.rate, maxRate),
    )
  }
}

private data class UsageErrorCandidate(
  val label: String,
  val rate: Double,
  val errors: Int,
  val messages: Int,
  val tokens: Long,
)

private fun errorCandidateSub(
  candidate: UsageErrorCandidate,
  includeTokens: Boolean,
): String =
  buildList {
    add("${candidate.errors} 条错误")
    add("${candidate.messages} 条消息")
    if (includeTokens) add(formatUsageTokensCompact(candidate.tokens))
  }.joinToString(" · ")

private fun usageFraction(
  weight: Double,
  maxWeight: Double,
): Float = if (maxWeight > 0.0) (weight / maxWeight).toFloat().coerceIn(0f, 1f) else 0f

private fun usageGroupWeight(totals: UsageTotals): Double = if (totals.totalCost > 0.0) totals.totalCost else totals.totalTokens / 1_000_000_000.0

private fun formatUsageGroupCost(totals: UsageTotals): String =
  if (totals.totalCost == 0.0 && totals.missingCostEntries > 0L) {
    "未定价"
  } else {
    formatUsageCost(totals.totalCost)
  }

private fun sumUsageTotals(items: List<UsageTotals>): UsageTotals =
  items.fold(UsageTotals()) { acc, item ->
    UsageTotals(
      input = acc.input + item.input,
      output = acc.output + item.output,
      cacheRead = acc.cacheRead + item.cacheRead,
      cacheWrite = acc.cacheWrite + item.cacheWrite,
      totalTokens = acc.totalTokens + item.totalTokens,
      totalCost = acc.totalCost + item.totalCost,
      missingCostEntries = acc.missingCostEntries + item.missingCostEntries,
    )
  }

internal fun formatUsageTokensCompact(count: Long): String = formatCompactTokenCount(count.coerceAtLeast(0L), Locale.getDefault())

internal fun formatUsageCost(value: Double): String {
  val magnitude = abs(value)
  val decimals =
    when {
      magnitude == 0.0 || magnitude >= 0.01 -> 2
      magnitude >= 0.0001 -> 4
      else -> 6
    }
  return "$" + String.format(Locale.US, "%.${decimals}f", value)
}

internal fun formatUsagePercent(
  value: Double,
  decimals: Int,
): String = String.format(Locale.US, "%.${decimals}f%%", value)

internal fun formatUsageDateLabel(rawDate: String): String {
  val date = runCatching { LocalDate.parse(rawDate) }.getOrNull() ?: return rawDate
  return "${date.monthValue}月${date.dayOfMonth}日"
}
