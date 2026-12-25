package ai.openclaw.app.ui

import ai.openclaw.app.UsageAggregates
import ai.openclaw.app.UsageCreatorActor
import ai.openclaw.app.UsageCreatorUsage
import ai.openclaw.app.UsageDailyPoint
import ai.openclaw.app.UsageGroupTotals
import ai.openclaw.app.UsageMessageCounts
import ai.openclaw.app.UsageQuarterHourMessages
import ai.openclaw.app.UsageQuarterHourTokens
import ai.openclaw.app.UsageReport
import ai.openclaw.app.UsageSessionEntry
import ai.openclaw.app.UsageSessionUsage
import ai.openclaw.app.UsageToolCount
import ai.openclaw.app.UsageTotals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class UsagePageLogicTest {
  private val today = LocalDate.of(2026, 12, 19)
  private val shanghai = ZoneId.of("Asia/Shanghai")

  @Test
  fun periodLabelsFollowTodayWeekMonthWording() {
    assertEquals(
      "今日token使用量",
      usagePeriodLabel(UsagePeriodMode.Day, today, today),
    )
    assertEquals(
      "12月7日使用量",
      usagePeriodLabel(UsagePeriodMode.Day, LocalDate.of(2026, 12, 7), today),
    )
    assertEquals(
      "本周token使用量",
      usagePeriodLabel(UsagePeriodMode.Week, LocalDate.of(2026, 12, 14), today),
    )
    assertEquals(
      "12月7日-12月13日使用量",
      usagePeriodLabel(UsagePeriodMode.Week, LocalDate.of(2026, 12, 7), today),
    )
    assertEquals(
      "本月token使用量",
      usagePeriodLabel(UsagePeriodMode.Month, LocalDate.of(2026, 12, 1), today),
    )
    assertEquals(
      "11月使用量",
      usagePeriodLabel(UsagePeriodMode.Month, LocalDate.of(2026, 11, 1), today),
    )
  }

  @Test
  fun periodRangesClampCurrentWeekAndMonthToToday() {
    assertEquals(
      UsagePeriodRange(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 19)),
      usagePeriodRange(UsagePeriodMode.Week, LocalDate.of(2026, 12, 14), today),
    )
    assertEquals(
      UsagePeriodRange(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13)),
      usagePeriodRange(UsagePeriodMode.Week, LocalDate.of(2026, 12, 7), today),
    )
    assertEquals(
      UsagePeriodRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 19)),
      usagePeriodRange(UsagePeriodMode.Month, LocalDate.of(2026, 12, 1), today),
    )
    assertEquals(
      UsagePeriodRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)),
      usagePeriodRange(UsagePeriodMode.Month, LocalDate.of(2026, 11, 1), today),
    )
    assertEquals(
      UsagePeriodRange(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 7)),
      usagePeriodRange(UsagePeriodMode.Day, LocalDate.of(2026, 12, 7), today),
    )
  }

  @Test
  fun periodNavigationStopsAtTheCurrentPeriod() {
    assertFalse(usagePeriodCanAdvance(UsagePeriodMode.Day, today, today))
    assertTrue(usagePeriodCanAdvance(UsagePeriodMode.Day, LocalDate.of(2026, 12, 18), today))
    assertFalse(usagePeriodCanAdvance(UsagePeriodMode.Week, LocalDate.of(2026, 12, 14), today))
    assertTrue(usagePeriodCanAdvance(UsagePeriodMode.Week, LocalDate.of(2026, 12, 7), today))
    assertFalse(usagePeriodCanAdvance(UsagePeriodMode.Month, LocalDate.of(2026, 12, 1), today))

    assertEquals(
      LocalDate.of(2026, 11, 1),
      usagePeriodShift(UsagePeriodMode.Month, LocalDate.of(2026, 12, 1), -1),
    )
    assertEquals(
      LocalDate.of(2026, 12, 15),
      usagePeriodShift(UsagePeriodMode.Day, today, -4),
    )
    assertEquals(
      usageCurrentPeriodAnchor(UsagePeriodMode.Week, today),
      usagePeriodAnchor(UsagePeriodMode.Week, today.plusWeeks(1), today),
    )
  }

  @Test
  fun reportQueryFormatsUtcOffsetsAndLocalDates() {
    val zone = ZoneId.of("Asia/Shanghai")
    val query =
      usageReportQuery(
        range = UsagePeriodRange(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 19)),
        zone = zone,
        now = ZonedDateTime.of(2026, 12, 19, 16, 38, 0, 0, zone),
      )
    assertEquals("2026-12-14", query.startDate)
    assertEquals("2026-12-19", query.endDate)
    assertEquals("Asia/Shanghai", query.timeZone)
    assertEquals("UTC+8", query.utcOffset)
    assertEquals("UTC+5:30", formatUsageUtcOffset(ZoneOffset.ofHoursMinutes(5, 30)))
    assertEquals("UTC-5", formatUsageUtcOffset(ZoneOffset.ofHours(-5)))
  }

  @Test
  fun quarterHourBucketsConvertFromUtcToTheDeviceZone() {
    assertEquals(
      LocalDateTime.of(2026, 12, 7, 22, 45),
      usageQuarterHourLocalDateTime("2026-12-07", 59, shanghai),
    )
    assertEquals(
      LocalDateTime.of(2026, 12, 7, 0, 0),
      usageQuarterHourLocalDateTime("2026-12-06", 64, shanghai),
    )
    assertNull(usageQuarterHourLocalDateTime("2026-12-07", 96, shanghai))
    assertNull(usageQuarterHourLocalDateTime("bad-date", 1, shanghai))
  }

  @Test
  fun dayChartBucketsSessionsByLocalHour() {
    val report =
      sampleReport(
        sessions =
          listOf(
            session(
              key = "s1",
              tokens = 300,
              quarterTokens =
                listOf(
                  UsageQuarterHourTokens("2026-12-06", 64, 100),
                  UsageQuarterHourTokens("2026-12-07", 29, 200),
                ),
              quarterMessages = emptyList(),
            ),
            session(
              key = "s2",
              tokens = 999,
              quarterTokens = listOf(UsageQuarterHourTokens("2026-12-08", 29, 999)),
              quarterMessages = emptyList(),
            ),
          ),
      )
    val slots =
      buildUsageChartSlots(
        report = report,
        mode = UsagePeriodMode.Day,
        anchor = LocalDate.of(2026, 12, 7),
        today = today,
        zone = shanghai,
      )
    assertEquals(24, slots.size)
    assertEquals(100L, slots[0].tokens)
    assertEquals(200L, slots[15].tokens)
    assertEquals(0L, slots[23].tokens)
    assertNull(slots[0].axisLabel)
    assertEquals("00:00-01:00 token使用量", slots[0].tooltipTitle)
    assertEquals("15:00-16:00 token使用量", slots[15].tooltipTitle)
    assertEquals("23:00-24:00 token使用量", slots[23].tooltipTitle)
  }

  @Test
  fun weekAndMonthChartsUseDailyTotals() {
    val report =
      sampleReport(
        daily =
          listOf(
            UsageDailyPoint("2026-12-14", 100, 0.01, 1, 0, 0),
            UsageDailyPoint("2026-12-16", 50, 0.02, 1, 0, 0),
            UsageDailyPoint("2026-11-03", 77, 0.03, 1, 0, 0),
          ),
      )
    val week =
      buildUsageChartSlots(
        report = report,
        mode = UsagePeriodMode.Week,
        anchor = LocalDate.of(2026, 12, 14),
        today = today,
        zone = shanghai,
      )
    assertEquals(listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日"), week.map { it.axisLabel })
    assertEquals(100L, week[0].tokens)
    assertEquals(50L, week[2].tokens)
    assertEquals(0L, week[6].tokens)
    assertEquals("12月14日 token使用量", week[0].tooltipTitle)

    val month =
      buildUsageChartSlots(
        report = report,
        mode = UsagePeriodMode.Month,
        anchor = LocalDate.of(2026, 11, 1),
        today = today,
        zone = shanghai,
      )
    assertEquals(30, month.size)
    assertEquals(77L, month[2].tokens)
    assertEquals("1日", month[0].axisLabel)
    assertEquals("7日", month[6].axisLabel)
    assertEquals("14日", month[13].axisLabel)
    assertEquals("21日", month[20].axisLabel)
    assertEquals("30日", month[29].axisLabel)
    assertNull(month[1].axisLabel)
  }

  @Test
  fun creatorRowsSortByTokensAndShowShareOfTotal() {
    val report =
      sampleReport(
        aggregates =
          UsageAggregates(
            byCreator =
              listOf(
                UsageCreatorUsage(
                  key = "[\"profile\",\"gateway-owner\"]",
                  actor =
                    UsageCreatorActor(
                      type = "human",
                      id = "gateway-owner",
                      identityType = "profile",
                      identityId = "gateway-owner",
                      label = "赖曦曦",
                    ),
                  totals = UsageTotals(totalTokens = 300),
                  sessionCount = 2,
                ),
                UsageCreatorUsage(
                  key = "[\"unknown\"]",
                  actor = null,
                  totals = UsageTotals(totalTokens = 100),
                  sessionCount = 1,
                ),
              ),
          ),
      )
    val rows = buildUsageCreatorRows(report)
    assertEquals(2, rows.size)
    assertEquals("赖曦曦", rows[0].label)
    assertEquals("profile", rows[0].identityType)
    assertEquals("gateway-owner", rows[0].identityId)
    assertEquals(300L, rows[0].totalTokens)
    assertEquals(0.75f, rows[0].fraction, 0.001f)
    assertEquals("未记录", rows[1].label)
    assertEquals(0.25f, rows[1].fraction, 0.001f)
  }

  @Test
  fun creatorRowsFallBackToSessionAttribution() {
    val report =
      sampleReport(
        aggregates = UsageAggregates(),
        sessions =
          listOf(
            session(
              key = "s1",
              tokens = 40,
              quarterTokens = emptyList(),
              quarterMessages = emptyList(),
              creatorKey = "[\"unknown\"]",
              createdActor = null,
            ),
            session(
              key = "s2",
              tokens = 60,
              quarterTokens = emptyList(),
              quarterMessages = emptyList(),
              creatorKey = "[\"unknown\"]",
              createdActor = null,
            ),
          ),
      )
    val rows = buildUsageCreatorRows(report)
    assertEquals(1, rows.size)
    assertEquals("未记录", rows.single().label)
    assertEquals(100L, rows.single().totalTokens)
    assertEquals(1f, rows.single().fraction, 0.001f)
  }

  @Test
  fun overviewMetricsMirrorControlUiRatios() {
    val report =
      sampleReport(
        totals =
          UsageTotals(
            input = 100,
            output = 50,
            cacheRead = 850,
            cacheWrite = 0,
            totalTokens = 1000,
            totalCost = 0.4,
          ),
        aggregates =
          UsageAggregates(
            sessionCount = 2,
            messages = UsageMessageCounts(total = 4, user = 1, assistant = 3, errors = 1),
            toolsTotalCalls = 2,
            uniqueTools = 1,
          ),
        sessions =
          listOf(
            session(key = "s1", tokens = 1000, durationMs = 60_000, quarterTokens = emptyList(), quarterMessages = emptyList()),
          ),
      )
    val metrics = buildUsageOverviewMetrics(report).associate { it.title to it.value }
    assertEquals("4", metrics["消息"])
    assertEquals("1k token/分钟", metrics["吞吐量"])
    assertEquals("2", metrics["工具调用"])
    assertEquals("250", metrics["平均 Token / 条消息"])
    assertEquals("89.5%", metrics["缓存命中率"])
    assertEquals("25.00%", metrics["错误率"])
    assertEquals("$0.10", metrics["平均成本 / 条消息"])
    assertEquals("2", metrics["会话"])
    assertEquals("1", metrics["错误"])
  }

  @Test
  fun overviewSectionsMatchControlUiInsightLists() {
    val report =
      sampleReport(
        aggregates =
          UsageAggregates(
            byModel =
              listOf(
                UsageGroupTotals(
                  name = "deepseek-v4-flash",
                  provider = "deepseek",
                  count = 23,
                  totals = UsageTotals(totalTokens = 393_000, totalCost = 0.0147),
                ),
                UsageGroupTotals(
                  name = "openclaw-mirror",
                  provider = "openclaw",
                  count = 3,
                  totals = UsageTotals(totalTokens = 0, totalCost = 0.0),
                ),
                UsageGroupTotals(
                  name = "unpriced-model",
                  provider = "openclaw",
                  count = 1,
                  totals = UsageTotals(totalTokens = 1000, totalCost = 0.0, missingCostEntries = 1),
                ),
              ),
            byProvider =
              listOf(
                UsageGroupTotals(name = "deepseek", count = 23, totals = UsageTotals(totalTokens = 393_000, totalCost = 0.0147)),
              ),
            tools = listOf(UsageToolCount("exec", 13)),
            byAgent =
              listOf(
                UsageGroupTotals(name = "main", totals = UsageTotals(totalTokens = 393_000, totalCost = 0.0147)),
              ),
            byChannel =
              listOf(
                UsageGroupTotals(name = "telegram", totals = UsageTotals(totalTokens = 100, totalCost = 0.0)),
              ),
            daily =
              listOf(
                UsageDailyPoint("2026-12-07", 393_000, 0.0147, 8, 0, 2),
              ),
          ),
        sessions =
          listOf(
            session(
              key = "s1",
              tokens = 393_000,
              quarterTokens = emptyList(),
              quarterMessages = listOf(UsageQuarterHourMessages("2026-12-07", 59, total = 4, errors = 1)),
            ),
          ),
      )
    val sections = buildUsageOverviewSections(report, shanghai).associateBy { it.title }

    val models = sections.getValue("热门模型").items
    assertEquals(listOf("deepseek-v4-flash", "unpriced-model"), models.map { it.label })
    assertEquals("$0.01", models[0].value)
    assertEquals("deepseek · 393k · 23 条消息", models[0].sub)
    assertEquals(1f, models[0].fraction, 0.001f)
    assertEquals("未定价", models[1].value)
    assertEquals("openclaw · 1k · 1 条消息", models[1].sub)

    val providerSummary = sections.getValue("提供商排行").items.single()
    assertEquals("393k · 23 条消息", providerSummary.sub)
    val tool = sections.getValue("工具排行").items.single()
    assertEquals("exec", tool.label)
    assertEquals("13 次调用", tool.value)
    assertEquals(1f, tool.fraction, 0.001f)
    val agentSummary = sections.getValue("热门智能体").items.single()
    assertEquals("393k", agentSummary.sub)
    val channelSummary = sections.getValue("热门渠道").items.single()
    assertEquals("100", channelSummary.sub)

    val errorDay = sections.getValue("错误高峰日期").items.single()
    assertEquals("12月7日", errorDay.label)
    assertEquals("25.00%", errorDay.value)
    assertEquals("2 条错误 · 8 条消息 · 393k", errorDay.sub)
    assertTrue(sections.getValue("错误高峰日期").isError)

    val errorHour = sections.getValue("错误高峰时段").items.single()
    assertEquals("22:00-23:00", errorHour.label)
    assertEquals("25.00%", errorHour.value)
    assertEquals("1 条错误 · 4 条消息", errorHour.sub)
    assertEquals(1f, errorHour.fraction, 0.001f)
  }

  @Test
  fun costAndDateFormattingMatchControlUiPrecision() {
    assertEquals("$0.00", formatUsageCost(0.0))
    assertEquals("$0.01", formatUsageCost(0.0123))
    assertEquals("$0.0012", formatUsageCost(0.00123))
    assertEquals("$0.000010", formatUsageCost(0.00001))
    assertEquals("12月7日", formatUsageDateLabel("2026-12-07"))
    assertEquals("raw", formatUsageDateLabel("raw"))
  }

  private fun sampleReport(
    totals: UsageTotals = UsageTotals(),
    aggregates: UsageAggregates = UsageAggregates(),
    sessions: List<UsageSessionEntry> = emptyList(),
    daily: List<UsageDailyPoint> = emptyList(),
  ): UsageReport =
    UsageReport(
      startDate = "2026-12-07",
      endDate = "2026-12-07",
      totals = totals,
      aggregates = if (daily.isEmpty()) aggregates else aggregates.copy(daily = daily),
      sessions = sessions,
      updatedAtMs = 0L,
    )

  private fun session(
    key: String,
    tokens: Long,
    quarterTokens: List<UsageQuarterHourTokens>,
    quarterMessages: List<UsageQuarterHourMessages>,
    durationMs: Long = 0L,
    creatorKey: String? = null,
    createdActor: UsageCreatorActor? = null,
  ): UsageSessionEntry =
    UsageSessionEntry(
      key = key,
      label = null,
      agentId = "main",
      creatorKey = creatorKey,
      createdActor = createdActor,
      usage =
        UsageSessionUsage(
          totalTokens = tokens,
          totalCost = 0.0,
          durationMs = durationMs,
          quarterHourTokens = quarterTokens,
          quarterHourMessages = quarterMessages,
        ),
    )
}
