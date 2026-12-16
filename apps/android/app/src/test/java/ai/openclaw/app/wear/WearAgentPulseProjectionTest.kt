package ai.openclaw.app.wear

import ai.openclaw.app.WEAR_AGENT_PULSE_PHONE_BUDGET_MILLIS
import ai.openclaw.app.chat.ChatSwarmDot
import ai.openclaw.app.chat.ChatSwarmDotStatus
import ai.openclaw.app.chat.ChatSwarmGroup
import ai.openclaw.app.chat.ChatSwarmPhase
import ai.openclaw.app.readWearAgentPulseComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WearAgentPulseProjectionTest {
  @Test
  fun projectsOnlyBoundedAggregateFields() {
    val result =
      projectWearAgentPulse(
        gatewayConnected = true,
        swarmAvailable = true,
        swarmGroups =
          listOf(
            ChatSwarmGroup(
              groupId = "private-group",
              label = "private-label",
              running = 1,
              done = 2,
              failed = 3,
              narrator = "private-narrator",
              phases =
                listOf(
                  ChatSwarmPhase(
                    key = "private-phase",
                    title = "private-title",
                    dots =
                      listOf(
                        dot("queued", ChatSwarmDotStatus.Queued),
                        dot("running", ChatSwarmDotStatus.Running),
                        dot("done", ChatSwarmDotStatus.Done),
                        dot("failed", ChatSwarmDotStatus.Failed),
                      ),
                    hidden = 7,
                  ),
                ),
            ),
          ),
        pendingApprovalCount = 2,
        approvalsAvailable = true,
        approvalsRefreshing = false,
      )

    assertEquals(
      Json
        .parseToJsonElement(
          """{"tasks":{"state":"unavailable"},"swarm":{"state":"active","scope":"selected-session","groups":1,"running":1,"done":2,"failed":3,"phases":[{"queued":1,"running":1,"done":1,"failed":1,"hidden":7}],"morePhases":false},"approvals":{"state":"ready","pending":2}}""",
        ).jsonObject,
      result,
    )
    assertFalse(result.toString().contains("private-"))
  }

  @Test
  fun tasksSectionStaysUnavailableOnACurrentGatewayRoute() {
    val result =
      projectWearAgentPulse(
        gatewayConnected = true,
        swarmAvailable = true,
        swarmGroups = emptyList(),
        pendingApprovalCount = 0,
        approvalsAvailable = true,
        approvalsRefreshing = false,
      )

    assertEquals(
      "The watch task section has no supporting RPC and must stay unavailable",
      "unavailable",
      result["tasks"]?.jsonObject?.get("state")?.jsonPrimitive?.content,
    )
  }

  @Test
  fun makesEveryComponentUnavailableWhenTheGatewayRouteIsStale() {
    val result =
      projectWearAgentPulse(
        gatewayConnected = false,
        swarmAvailable = true,
        swarmGroups = emptyList(),
        pendingApprovalCount = 1,
        approvalsAvailable = true,
        approvalsRefreshing = true,
      )

    assertEquals(
      Json
        .parseToJsonElement(
          """{"tasks":{"state":"unavailable"},"swarm":{"state":"unavailable"},"approvals":{"state":"unavailable"}}""",
        ).jsonObject,
      result,
    )
  }

  @Test
  @OptIn(ExperimentalCoroutinesApi::class)
  fun pulseComponentBudgetKeepsTheCompletedReadAndBoundsTheSlowOne() =
    runTest {
      var startedAt = -1L
      val fast =
        readWearAgentPulseComponent {
          startedAt = currentTime
          "swarm"
        }
      assertEquals("swarm", fast)
      assertEquals(0L, startedAt)

      val slow =
        readWearAgentPulseComponent {
          delay(WEAR_AGENT_PULSE_PHONE_BUDGET_MILLIS * 2)
          "swarm"
        }
      assertEquals(null, slow)
      assertEquals(WEAR_AGENT_PULSE_PHONE_BUDGET_MILLIS, currentTime)
    }

  @Test
  fun pulseComponentBudgetPreservesCallerCancellation() =
    runTest {
      val failure =
        runCatching {
          readWearAgentPulseComponent {
            throw CancellationException("request retired")
          }
        }.exceptionOrNull()

      assertTrue(failure is CancellationException)
    }

  private fun dot(
    suffix: String,
    status: ChatSwarmDotStatus,
  ): ChatSwarmDot =
    ChatSwarmDot(
      key = "private-dot-$suffix",
      label = "private-child-$suffix",
      status = status,
    )
}
