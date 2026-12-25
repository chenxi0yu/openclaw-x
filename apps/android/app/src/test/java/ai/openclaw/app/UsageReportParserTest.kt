package ai.openclaw.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageReportParserTest {
  @Test
  fun parsesRangeScopedUsageReportWithCreatorsAndQuarterHourBuckets() {
    val report =
      parseUsageReport(
        Json.parseToJsonElement(SAMPLE_REPORT).jsonObject,
      )

    assertNotNull(report)
    report!!
    assertEquals("2026-12-07", report.startDate)
    assertEquals("2026-12-07", report.endDate)
    assertEquals(13122L, report.totals.totalTokens)
    assertEquals(100L, report.totals.input)
    assertEquals(12L, report.totals.output)
    assertEquals(10010L, report.totals.cacheRead)
    assertEquals(0.25, report.totals.totalCost, 0.000001)
    assertEquals(11, report.aggregates.sessionCount)
    assertEquals(4, report.aggregates.messages.total)
    assertEquals(1, report.aggregates.messages.errors)
    assertEquals(2, report.aggregates.toolsTotalCalls)
    assertEquals(1, report.aggregates.uniqueTools)
    val toolStat = report.aggregates.tools.single()
    assertEquals("exec", toolStat.name)
    assertEquals(2, toolStat.count)

    val model = report.aggregates.byModel.single()
    assertEquals("deepseek-v4-flash", model.name)
    assertEquals("deepseek", model.provider)
    assertEquals(23, model.count)
    assertEquals(13122L, model.totals.totalTokens)

    val creator = report.aggregates.byCreator.single()
    assertEquals("[\"profile\",\"gateway-owner\"]", creator.key)
    assertEquals("赖曦曦", creator.actor?.label)
    assertEquals("profile", creator.actor?.identityType)
    assertEquals("gateway-owner", creator.actor?.identityId)
    assertEquals(13122L, creator.totals.totalTokens)
    assertEquals(1, creator.sessionCount)

    val day = report.aggregates.daily.single()
    assertEquals("2026-12-07", day.date)
    assertEquals(13122L, day.tokens)
    assertEquals(2, day.messages)
    assertEquals(0, day.errors)

    val session = report.sessions.single()
    assertEquals("agent:main:dashboard:1", session.key)
    assertEquals("打招呼", session.label)
    assertEquals("main", session.agentId)
    assertEquals("[\"profile\",\"gateway-owner\"]", session.creatorKey)
    assertEquals(13122L, session.usage?.totalTokens)
    assertEquals(2753L, session.usage?.durationMs)
    val quarter = session.usage?.quarterHourTokens?.single()
    assertEquals("2026-12-07", quarter?.date)
    assertEquals(59, quarter?.quarterIndex)
    assertEquals(13122L, quarter?.totalTokens)
    val quarterMessages = session.usage?.quarterHourMessages?.single()
    assertEquals(59, quarterMessages?.quarterIndex)
    assertEquals(2, quarterMessages?.total)
    assertEquals(0, quarterMessages?.errors)
  }

  @Test
  fun rejectsPayloadsWithoutUsageSections() {
    assertNull(parseUsageReport(Json.parseToJsonElement("{\"foo\":1}").jsonObject))
    assertNull(parseUsageReport(Json.parseToJsonElement("{}").jsonObject))
    assertTrue(parseUsageReport(Json.parseToJsonElement("{\"sessions\":[]}").jsonObject) != null)
  }

  @Test
  fun buildsSessionsUsageParamsLikeTheControlUi() {
    val params =
      Json
        .parseToJsonElement(
          usageReportParamsJson(
            UsageReportQuery(
              startDate = "2026-12-14",
              endDate = "2026-12-20",
              timeZone = "Asia/Shanghai",
              utcOffset = "UTC+8",
            ),
          ),
        ).jsonObject
    assertEquals("2026-12-14", params["startDate"]?.jsonPrimitive?.content)
    assertEquals("2026-12-20", params["endDate"]?.jsonPrimitive?.content)
    assertEquals("specific", params["mode"]?.jsonPrimitive?.content)
    assertEquals("Asia/Shanghai", params["timeZone"]?.jsonPrimitive?.content)
    assertEquals("UTC+8", params["utcOffset"]?.jsonPrimitive?.content)
    assertEquals("all", params["agentScope"]?.jsonPrimitive?.content)
    assertEquals("instance", params["groupBy"]?.jsonPrimitive?.content)
    assertEquals(1000, params["limit"]?.jsonPrimitive?.content?.toInt())
    assertFalse(params["includeContextWeight"]?.jsonPrimitive?.content?.toBoolean() ?: true)
  }

  private companion object {
    const val SAMPLE_REPORT =
      """
      {
        "sessions": [
          {
            "key": "agent:main:dashboard:1",
            "label": "打招呼",
            "sessionId": "0667d536",
            "scope": "instance",
            "updatedAt": 1796654751408,
            "agentId": "main",
            "creatorKey": "[\"profile\",\"gateway-owner\"]",
            "createdActor": {
              "type": "human",
              "id": "gateway-owner",
              "identity": {"type": "profile", "id": "gateway-owner", "label": "赖曦曦"},
              "label": "赖曦曦"
            },
            "chatType": "direct",
            "modelProvider": "deepseek",
            "model": "deepseek-v4-flash",
            "usage": {
              "durationMs": 2753,
              "utcQuarterHourTokenUsage": [
                {"date": "2026-12-07", "quarterIndex": 59, "totalTokens": 13122, "totalCost": 0.25}
              ],
              "utcQuarterHourMessageCounts": [
                {"date": "2026-12-07", "quarterIndex": 59, "total": 2, "errors": 0}
              ],
              "totalTokens": 13122,
              "totalCost": 0.25,
              "input": 100,
              "output": 12,
              "cacheRead": 10010,
              "cacheWrite": 0
            }
          }
        ],
        "totals": {
          "input": 100,
          "output": 12,
          "cacheRead": 10010,
          "cacheWrite": 0,
          "totalTokens": 13122,
          "totalCost": 0.25,
          "missingCostEntries": 0
        },
        "aggregates": {
          "sessionCount": 11,
          "messages": {"total": 4, "user": 1, "assistant": 3, "toolCalls": 2, "toolResults": 1, "errors": 1},
          "tools": {"totalCalls": 2, "uniqueTools": 1, "tools": [{"name": "exec", "count": 2}]},
          "byModel": [
            {"provider": "deepseek", "model": "deepseek-v4-flash", "count": 23, "totals": {"input": 100, "output": 12, "cacheRead": 10010, "totalTokens": 13122, "totalCost": 0.25}}
          ],
          "byProvider": [
            {"provider": "deepseek", "count": 23, "totals": {"totalTokens": 13122, "totalCost": 0.25}}
          ],
          "byAgent": [
            {"agentId": "main", "totals": {"totalTokens": 13122, "totalCost": 0.25}}
          ],
          "byChannel": [],
          "byCreator": [
            {
              "key": "[\"profile\",\"gateway-owner\"]",
              "actor": {
                "type": "human",
                "id": "gateway-owner",
                "identity": {"type": "profile", "id": "gateway-owner", "label": "赖曦曦"},
                "label": "赖曦曦"
              },
              "totals": {"totalTokens": 13122, "totalCost": 0.25},
              "sessionCount": 1
            }
          ],
          "daily": [
            {"date": "2026-12-07", "tokens": 13122, "cost": 0.25, "messages": 2, "toolCalls": 0, "errors": 0}
          ]
        },
        "updatedAt": 1797670579920,
        "startDate": "2026-12-07",
        "endDate": "2026-12-07"
      }
      """
  }
}
