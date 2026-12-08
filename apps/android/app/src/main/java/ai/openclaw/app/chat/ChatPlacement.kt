package ai.openclaw.app.chat

import ai.openclaw.app.node.asStringOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * Where the next new chat should start: which gateway host or node runs it, which
 * workspace folder it reads, and whether it gets a fresh managed worktree.
 *
 * The selection is applied once, when the local New chat draft creates its first
 * gateway session. A blank [deviceId] means the Gateway host; a blank
 * [workspaceFolder] means the agent's own workspace.
 */
data class ChatPlacementSelection(
  val deviceId: String = "",
  val deviceLabel: String = "",
  val deviceIsNode: Boolean = false,
  val workspaceFolder: String = "",
  val workspaceLabel: String = "",
  val workspaceRepoRoot: String = "",
  val projectId: String = "",
  val worktree: Boolean = false,
  val worktreeBase: String = "",
  val worktreeName: String = "",
  val category: String = "",
)

data class ChatPlacementDevice(
  val id: String,
  val label: String,
  val detail: String?,
  val isNode: Boolean,
  val enabled: Boolean,
)

data class ChatPlacementProject(
  val id: String,
  val displayName: String,
  val repoRoot: String?,
  val source: String,
  val agentId: String?,
)

sealed interface ChatPlacementRecent {
  data class Folder(
    val name: String,
    val path: String,
  ) : ChatPlacementRecent

  data class Project(
    val name: String,
    val projectId: String,
  ) : ChatPlacementRecent
}

data class ChatPlacementProjects(
  val projects: List<ChatPlacementProject>,
  val recents: List<ChatPlacementRecent>,
)

data class ChatPlacementFolder(
  val name: String,
  val path: String,
  val hidden: Boolean,
)

data class ChatPlacementFolders(
  val path: String,
  val parent: String?,
  val home: String,
  val entries: List<ChatPlacementFolder>,
)

data class ChatPlacementBranch(
  val name: String,
  val local: Boolean,
)

data class ChatPlacementBranches(
  val branches: List<ChatPlacementBranch>,
  val defaultBranch: String?,
  val headBranch: String?,
  val repositoryStatus: String,
) {
  val isGit: Boolean get() = repositoryStatus == "git"
}

/** Last path segment, matching the Gateway's own folder labels. */
internal fun placementFolderName(folder: String): String {
  val trimmed = folder.trim().trimEnd('/', '\\')
  if (trimmed.isEmpty()) return ""
  return File(trimmed).name.ifEmpty { trimmed }
}

/** Gateway worktree names are branch-safe: lowercase, digits, and single hyphens. */
internal fun placementWorktreeName(value: String): String =
  value
    .trim()
    .lowercase()
    .replace(Regex("[^a-z0-9-]+"), "-")
    .trim('-')
    .take(64)

internal fun placementWorktreeNameValid(value: String): Boolean {
  val name = value.trim()
  return name.isEmpty() || Regex("^[a-z0-9][a-z0-9-]{0,63}$").matches(name)
}

internal fun parsePlacementEnvironments(root: JsonElement): List<ChatPlacementDevice> {
  val environments = (root as? JsonObject)?.get("environments") as? JsonArray ?: return emptyList()
  val devices = mutableListOf<ChatPlacementDevice>()
  var hostAdded = false
  for (element in environments) {
    val environment = element as? JsonObject ?: continue
    val id = environment["id"].asStringOrNull()?.trim().orEmpty()
    val type = environment["type"].asStringOrNull()?.trim().orEmpty()
    val status = environment["status"].asStringOrNull()?.trim().orEmpty()
    val label = environment["label"].asStringOrNull()?.trim().orEmpty()
    val platform = environment["platform"].asStringOrNull()?.trim().orEmpty()
    if (type == "local") {
      if (hostAdded) continue
      hostAdded = true
      devices +=
        ChatPlacementDevice(
          id = "",
          label = "本机",
          detail = platform.ifEmpty { label.ifEmpty { null } },
          isNode = false,
          enabled = true,
        )
      continue
    }
    if (type != "node" || !id.startsWith("node:")) continue
    val deviceId = id.removePrefix("node:").trim()
    if (deviceId.isEmpty()) continue
    val sessionHost = (environment["sessionHost"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull() == true
    val available = status == "available"
    devices +=
      ChatPlacementDevice(
        id = deviceId,
        label = label.ifEmpty { deviceId.take(8) },
        detail =
          when {
            !available -> "设备离线"
            !sessionHost -> "未开启会话托管"
            else -> platform.ifEmpty { null }
          },
        isNode = true,
        enabled = available && sessionHost,
      )
  }
  if (!hostAdded) {
    devices.add(0, ChatPlacementDevice(id = "", label = "本机", detail = null, isNode = false, enabled = true))
  }
  return devices
}

private fun parsePlacementProjectRecord(project: JsonObject): ChatPlacementProject? {
  val id = project["id"].asStringOrNull()?.trim().orEmpty()
  if (id.isEmpty()) return null
  return ChatPlacementProject(
    id = id,
    displayName = project["displayName"].asStringOrNull()?.trim().orEmpty().ifEmpty { id },
    repoRoot = project["repoRoot"].asStringOrNull()?.trim()?.ifEmpty { null },
    source = project["source"].asStringOrNull()?.trim().orEmpty(),
    agentId = project["agentId"].asStringOrNull()?.trim()?.ifEmpty { null },
  )
}

/** Parses one `projects.add` result (a ProjectRecord) into the picker model. */
internal fun parsePlacementProject(root: JsonElement): ChatPlacementProject? =
  parsePlacementProjectRecord(root as? JsonObject ?: return null)

internal fun parsePlacementProjects(root: JsonElement): ChatPlacementProjects {
  val objectRoot = root as? JsonObject ?: return ChatPlacementProjects(emptyList(), emptyList())
  val projects =
    (objectRoot["projects"] as? JsonArray).orEmpty().mapNotNull { element ->
      parsePlacementProjectRecord(element as? JsonObject ?: return@mapNotNull null)
    }
  val recents =
    (objectRoot["recents"] as? JsonArray).orEmpty().mapNotNull { element ->
      val recent = element as? JsonObject ?: return@mapNotNull null
      when (recent["kind"].asStringOrNull()) {
        "project" -> {
          val projectId = recent["projectId"].asStringOrNull()?.trim().orEmpty()
          if (projectId.isEmpty()) {
            null
          } else {
            ChatPlacementRecent.Project(
              name = recent["displayName"].asStringOrNull()?.trim().orEmpty().ifEmpty { projectId },
              projectId = projectId,
            )
          }
        }

        "folder" -> {
          val folder = recent["folder"].asStringOrNull()?.trim().orEmpty()
          if (folder.isEmpty()) {
            null
          } else {
            ChatPlacementRecent.Folder(
              name = recent["displayName"].asStringOrNull()?.trim().orEmpty().ifEmpty { placementFolderName(folder) },
              path = folder,
            )
          }
        }

        else -> null
      }
    }
  return ChatPlacementProjects(projects = projects, recents = recents)
}

internal fun parsePlacementFolders(root: JsonElement): ChatPlacementFolders {
  val objectRoot = root as? JsonObject ?: return ChatPlacementFolders("", null, "", emptyList())
  val entries =
    (objectRoot["entries"] as? JsonArray).orEmpty().mapNotNull { element ->
      val entry = element as? JsonObject ?: return@mapNotNull null
      val path = entry["path"].asStringOrNull()?.trim().orEmpty()
      if (path.isEmpty()) return@mapNotNull null
      ChatPlacementFolder(
        name = entry["name"].asStringOrNull()?.trim().orEmpty().ifEmpty { placementFolderName(path) },
        path = path,
        hidden = (entry["hidden"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull() == true,
      )
    }
  return ChatPlacementFolders(
    path = objectRoot["path"].asStringOrNull()?.trim().orEmpty(),
    parent = objectRoot["parent"].asStringOrNull()?.trim()?.ifEmpty { null },
    home = objectRoot["home"].asStringOrNull()?.trim().orEmpty(),
    entries = entries,
  )
}

internal fun parsePlacementBranches(root: JsonElement): ChatPlacementBranches {
  val objectRoot = root as? JsonObject ?: return ChatPlacementBranches(emptyList(), null, null, "unavailable")
  val branches =
    (objectRoot["branches"] as? JsonArray).orEmpty().mapNotNull { element ->
      val branch = element as? JsonObject ?: return@mapNotNull null
      val name = branch["name"].asStringOrNull()?.trim().orEmpty()
      if (name.isEmpty()) return@mapNotNull null
      ChatPlacementBranch(
        name = name,
        local = branch["kind"].asStringOrNull() != "remote",
      )
    }
  return ChatPlacementBranches(
    branches = branches,
    defaultBranch = objectRoot["defaultBranch"].asStringOrNull()?.trim()?.ifEmpty { null },
    headBranch = objectRoot["headBranch"].asStringOrNull()?.trim()?.ifEmpty { null },
    repositoryStatus = objectRoot["repositoryStatus"].asStringOrNull()?.trim().orEmpty().ifEmpty { "git" },
  )
}

/** Placement params appended to sessions.create when the draft is finally created. */
internal fun placementCreateParams(selection: ChatPlacementSelection): Map<String, String> {
  val params = mutableMapOf<String, String>()
  val projectId = selection.projectId.trim()
  val folder = selection.workspaceFolder.trim()
  if (projectId.isNotEmpty()) {
    params["projectId"] = projectId
  } else if (folder.isNotEmpty()) {
    params["cwd"] = folder
  }
  if (selection.worktree) {
    params["worktree"] = "true"
    selection.worktreeBase.trim().takeIf(String::isNotEmpty)?.let { params["worktreeBaseRef"] = it }
    selection.worktreeName.trim().takeIf(String::isNotEmpty)?.let { params["worktreeName"] = it }
  }
  selection.category.trim().takeIf(String::isNotEmpty)?.let { params["category"] = it }
  return params
}

/**
 * Category picker options: the Gateway catalog leads (it owns the sidebar section
 * order) and locally remembered names fill gaps when their registration failed.
 * Names are unique case-insensitively, matching the Gateway's group table.
 */
internal fun mergePlacementCategories(
  gatewayGroups: List<String>,
  storedGroups: List<String>,
): List<String> {
  val seen = mutableSetOf<String>()
  val merged = mutableListOf<String>()
  for (raw in gatewayGroups + storedGroups) {
    val name = raw.trim()
    if (name.isEmpty() || !seen.add(name.lowercase())) continue
    merged += name
  }
  return merged
}
