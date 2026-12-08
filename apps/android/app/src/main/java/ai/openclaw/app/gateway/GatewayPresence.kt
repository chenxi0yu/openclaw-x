package ai.openclaw.app.gateway

import ai.openclaw.app.node.asObjectOrNull
import ai.openclaw.app.node.asStringOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** One Gateway-visible person, grouped across that person's connections. */
data class GatewayPresencePerson(
  val id: String,
  val label: String,
  val avatarUrl: String?,
  val sessionCount: Int,
)

data class GatewayPresenceSummary(
  val onlineCount: Int = 0,
  val people: List<GatewayPresencePerson> = emptyList(),
)

/**
 * Projects the Gateway's presence records the same way the Control UI's roster
 * does: one row per user, including the operator's own connections, with the
 * row's session count taken from the union of `watchedSessions`.
 */
internal fun parseGatewayPresence(payload: JsonElement?): GatewayPresenceSummary? {
  val entries =
    when (payload) {
      is JsonArray -> payload
      is JsonObject -> payload["presence"] as? JsonArray
      else -> null
    } ?: return null
  val records = entries.mapNotNull { it.asObjectOrNull() }

  data class Acc(
    var label: String? = null,
    var avatarUrl: String? = null,
    val sessions: MutableSet<String> = mutableSetOf(),
  )

  val grouped = LinkedHashMap<String, Acc>()
  records.forEach { entry ->
    if (entry.asString("reason") == "disconnect") return@forEach
    val user = entry["user"].asObjectOrNull() ?: return@forEach
    val id = user.asString("id")?.trim()?.takeIf(String::isNotEmpty) ?: return@forEach
    val acc = grouped.getOrPut(id) { Acc() }
    if (acc.label == null) {
      acc.label =
        user.asString("name")?.trim()?.takeIf(String::isNotEmpty)
          ?: user.asString("email")?.trim()?.takeIf(String::isNotEmpty)
          ?: id
    }
    if (acc.avatarUrl == null) {
      acc.avatarUrl = user.asString("avatarUrl")?.trim()?.takeIf(String::isNotEmpty)
    }
    (entry["watchedSessions"] as? JsonArray).orEmpty().forEach { key ->
      key.asStringOrNull()?.trim()?.takeIf(String::isNotEmpty)?.let(acc.sessions::add)
    }
  }
  val people =
    grouped
      .map { (id, acc) ->
        GatewayPresencePerson(
          id = id,
          label = acc.label ?: id,
          avatarUrl = acc.avatarUrl,
          sessionCount = acc.sessions.size,
        )
      }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
  return GatewayPresenceSummary(onlineCount = people.size, people = people)
}

private fun JsonObject.asString(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull