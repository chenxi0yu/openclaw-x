package ai.openclaw.app.gateway

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GatewayPresenceTest {
  @Test
  fun `projection includes self and unions watched sessions per user`() {
    val payload =
      Json.parseToJsonElement(
        """
        {"presence":[
          {"instanceId":"self","ts":1,"user":{"id":"me","name":"Me"},"watchedSessions":["s:1"]},
          {"instanceId":"a1","ts":2,"user":{"id":"u1","name":"Alice","avatarUrl":"https://x/a.png"},"watchedSessions":["s:1","s:2"]},
          {"instanceId":"a2","ts":3,"user":{"id":"u1","name":"Alice"},"watchedSessions":["s:2","s:3"]},
          {"instanceId":"b1","ts":4,"user":{"id":"u2","email":"bob@example.com"},"watchedSessions":[]},
          {"instanceId":"a3","ts":5,"user":{"id":"u1"},"reason":"disconnect"}
        ]}
        """.trimIndent(),
      )

    val summary = parseGatewayPresence(payload)

    assertNotNull(summary)
    requireNotNull(summary)
    assertEquals(3, summary.onlineCount)
    assertEquals(
      listOf("Alice", "bob@example.com", "Me"),
      summary.people.map(GatewayPresencePerson::label),
    )
    val alice = summary.people.first()
    assertEquals(3, alice.sessionCount)
    assertEquals("https://x/a.png", alice.avatarUrl)
    val self = summary.people.first { it.label == "Me" }
    assertEquals(1, self.sessionCount)
  }

  @Test
  fun `a bare snapshot array is accepted`() {
    val payload =
      Json.parseToJsonElement(
        """[{"instanceId":"other","ts":1,"user":{"id":"u1","name":"Alice"},"watchedSessions":[]}]""",
      )
    val summary = parseGatewayPresence(payload)
    requireNotNull(summary)
    assertEquals(1, summary.onlineCount)
  }
}