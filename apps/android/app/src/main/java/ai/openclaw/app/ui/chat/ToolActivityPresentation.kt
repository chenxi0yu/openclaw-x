package ai.openclaw.app.ui.chat

import ai.openclaw.app.chat.ChatToolActivity
import ai.openclaw.app.i18n.nativeString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal enum class CompletedToolKind {
  Command,
  Read,
  Edit,
  Write,
  Search,
  Fetch,
  WebSearch,
  Progress,
  Other,
}

/**
 * Exact names first, then substring rules.
 *
 * The substring pass matters more than it looks: MCP servers and per-agent
 * tools arrive with names nobody can enumerate (amap_weather, notion_search,
 * …). Exact matching alone funnelled almost all of them into [Other], which is
 * why every unfamiliar row used to render the same wrench with no name on it.
 */
internal fun completedToolKind(name: String): CompletedToolKind {
  val n = name.trim().lowercase()
  when (n) {
    "bash", "exec", "shell", "run_command", "run_terminal_cmd", "terminal", "exec_command" -> return CompletedToolKind.Command
    "read", "read_file", "readfile", "notebookread", "notebook_read" -> return CompletedToolKind.Read
    "edit", "edit_file", "multiedit", "multi_edit", "apply_patch", "applypatch", "patch" -> return CompletedToolKind.Edit
    "write", "write_file", "create_file" -> return CompletedToolKind.Write
    "grep", "find", "glob", "ls", "list", "codebase_search" -> return CompletedToolKind.Search
    "web_fetch", "webfetch", "fetch" -> return CompletedToolKind.Fetch
    "web_search", "websearch" -> return CompletedToolKind.WebSearch
    "progress_card" -> return CompletedToolKind.Progress
  }
  return when {
    n.contains("web_search") || n.contains("websearch") -> {
      CompletedToolKind.WebSearch
    }

    n.contains("search") && (n.contains("web") || n.contains("internet") || n.contains("google") || n.contains("bing")) -> {
      CompletedToolKind.WebSearch
    }

    n.contains("fetch") || n.contains("browse") || n.contains("scrape") || n.contains("crawl") || n.contains("http") -> {
      CompletedToolKind.Fetch
    }

    n.contains("search") || n.contains("grep") || n.contains("glob") || n.contains("query") -> {
      CompletedToolKind.Search
    }

    n.contains("read") || n.contains("cat") || n.contains("view_file") || n.contains("open") -> {
      CompletedToolKind.Read
    }

    n.contains("edit") || n.contains("patch") || n.contains("replace") || n.contains("modify") -> {
      CompletedToolKind.Edit
    }

    n.contains("write") || n.contains("create") || n.contains("append") || n.contains("save") -> {
      CompletedToolKind.Write
    }

    n.contains("exec") || n.contains("bash") || n.contains("shell") || n.contains("command") || n.contains("run_") -> {
      CompletedToolKind.Command
    }

    n.contains("progress") -> {
      CompletedToolKind.Progress
    }

    else -> {
      CompletedToolKind.Other
    }
  }
}

/** Verb used while the tool is still running, e.g. 正在写入 xxx. */
internal fun toolVerbInProgress(kind: CompletedToolKind): String =
  when (kind) {
    CompletedToolKind.Command -> "正在执行"
    CompletedToolKind.Read -> "正在读取"
    CompletedToolKind.Edit -> "正在编辑"
    CompletedToolKind.Write -> "正在写入"
    CompletedToolKind.Search -> "正在搜索"
    CompletedToolKind.Fetch -> "正在抓取"
    CompletedToolKind.WebSearch -> "正在搜索网页"
    CompletedToolKind.Progress -> "正在更新进度"
    CompletedToolKind.Other -> "正在使用"
  }

/** Verb used once the tool finished, e.g. 已写入 xxx. */
internal fun toolVerbDone(kind: CompletedToolKind): String =
  when (kind) {
    CompletedToolKind.Command -> "已执行"
    CompletedToolKind.Read -> "已读取"
    CompletedToolKind.Edit -> "已编辑"
    CompletedToolKind.Write -> "已写入"
    CompletedToolKind.Search -> "已搜索"
    CompletedToolKind.Fetch -> "已抓取"
    CompletedToolKind.WebSearch -> "已搜索网页"
    CompletedToolKind.Progress -> "已更新进度"
    CompletedToolKind.Other -> "已完成"
  }

/** File-backed tools show just the file name; the sheet keeps the full path. */
internal fun fileDisplayName(path: String): String {
  val name = path.substringAfterLast('/').substringAfterLast('\\').trim()
  return name.ifEmpty { path }
}

internal fun isFileToolKind(kind: CompletedToolKind): Boolean = kind == CompletedToolKind.Read || kind == CompletedToolKind.Edit || kind == CompletedToolKind.Write

/** Short object name shown after the verb, so a row reads 已写入 src/Main.kt. */
internal fun toolTargetLabel(
  args: JsonObject?,
  name: String,
): String? {
  val kind = completedToolKind(name)
  val raw =
    when (kind) {
      CompletedToolKind.Command -> {
        args.string("command")
          ?: args.string("cmd")
          ?: args.string("description")
          ?: args.string("title")
      }

      CompletedToolKind.WebSearch -> {
        args.string("query")
          ?: args.string("q")
          ?: args.string("search")
          ?: args.string("keywords")
      }

      else -> {
        args.string("path")
          ?: args.string("filePath")
          ?: args.string("file")
          ?: args.string("fileName")
          ?: args.string("query")
          ?: args.string("url")
          ?: args.string("target")
          ?: args.string("description")
          ?: args.string("title")
      }
    }
  return if (isFileToolKind(kind)) {
    raw?.let(::fileDisplayName)
  } else {
    raw
  }
}

internal fun completedToolDisplayName(name: String): String =
  when (name.trim().lowercase()) {
    "progress_card" -> "Progress Card"
    "cua_repl", "cua_repl.js" -> "Cua Repl.js"
    else -> readableToolName(name)
  }

/**
 * Gateways from 2026.12 send the short tool label ("Exec") as `title` and the
 * human description ("Run echo hi") as `meta`. Older Gateways used `title` for
 * the description itself, so only join when the title reads as the bare tool
 * name; otherwise the old description stays the row text.
 */
internal fun toolActivityHeadline(
  title: String?,
  meta: String?,
  name: String,
): String? {
  val label = title?.trim()?.takeIf(String::isNotEmpty)
  val detail = meta?.trim()?.takeIf(String::isNotEmpty)
  if (label == null) return detail
  if (detail == null) return label
  if (detail.equals(label, ignoreCase = true) || detail.startsWith("$label ", ignoreCase = true)) return detail
  val displayName = completedToolDisplayName(name)
  return if (label.equals(displayName, ignoreCase = true)) "$label · $detail" else label
}

internal fun completedToolGroupSummary(tools: List<ChatToolActivity>): String {
  val segments = mutableListOf<String>()
  val counts = mutableMapOf<CompletedToolKind, Int>()
  val others = mutableListOf<ChatToolActivity>()
  tools.forEach { tool ->
    val kind = completedToolKind(tool.name)
    counts[kind] = (counts[kind] ?: 0) + 1
    if (kind == CompletedToolKind.Progress || kind == CompletedToolKind.Other) others += tool
  }

  fun count(kind: CompletedToolKind) = counts[kind] ?: 0
  val commands = count(CompletedToolKind.Command)
  if (commands > 0) segments += if (commands == 1) nativeString("ran a command") else nativeString("ran \$count commands", commands)
  listOf(
    CompletedToolKind.Read to (nativeString("read a file") to { count: Int -> nativeString("read \$count files", count) }),
    CompletedToolKind.Edit to (nativeString("edited a file") to { count: Int -> nativeString("edited \$count files", count) }),
    CompletedToolKind.Write to (nativeString("created a file") to { count: Int -> nativeString("created \$count files", count) }),
    CompletedToolKind.Search to (nativeString("ran a search") to { count: Int -> nativeString("ran \$count searches", count) }),
    CompletedToolKind.Fetch to (nativeString("fetched a page") to { count: Int -> nativeString("fetched \$count pages", count) }),
  ).forEach { (kind, labels) ->
    val amount = count(kind)
    if (amount > 0) segments += if (amount == 1) labels.first else labels.second(amount)
  }
  if (others.isNotEmpty()) {
    val names = others.map { completedToolDisplayName(it.name) }.distinct()
    segments +=
      if (names.size <= 2) {
        val suffix = if (others.size > names.size) nativeString(" ×\$count", others.size) else ""
        nativeString("used \$names\$suffix", names.joinToString(", "), suffix)
      } else {
        nativeString("used \$count tools", others.size)
      }
  }
  if (segments.isEmpty()) return nativeString("Ran \$count tool calls", tools.size)
  return segments.joinToString(", ").replaceFirstChar { it.uppercase() }
}

internal fun completedCommandText(
  tool: ChatToolActivity,
  singleLine: Boolean = true,
): String? {
  val raw =
    tool.arguments.string("command")
      ?: tool.arguments.string("cmd")
      ?: tool.detail?.substringAfter(": ", tool.detail)
  var command = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
  command = command.replace(Regex("^(?:/bin/)?(?:bash|zsh|sh)\\s+-lc\\s+"), "").trim()
  if (command.length >= 2 && command.first() == command.last() && command.first() in charArrayOf('\'', '"')) {
    command = command.substring(1, command.lastIndex)
  }
  return if (singleLine) {
    command
      .lineSequence()
      .firstOrNull()
      ?.trim()
      ?.takeIf(String::isNotEmpty)
  } else {
    command
  }
}

internal data class CompletedToolResultPresentation(
  val expandable: Boolean,
  val output: String?,
  val outputLabel: String?,
  val outcome: String?,
)

internal fun completedToolResultPresentation(tool: ChatToolActivity): CompletedToolResultPresentation {
  val result = tool.result?.takeIf { it.isNotBlank() }
  val hasDetail =
    if (completedToolKind(tool.name) == CompletedToolKind.Command) {
      completedCommandText(tool, singleLine = false)?.isNotBlank() == true
    } else {
      tool.detail?.isNotBlank() == true
    }
  return CompletedToolResultPresentation(
    expandable = result != null || hasDetail || tool.isError,
    output = result ?: if (tool.isError) nativeString("No output — tool failed.") else null,
    outputLabel = if (tool.isError) nativeString("Tool error") else null,
    outcome = if (tool.isError) nativeString("Failed") else null,
  )
}

internal fun progressReceiptLabel(tool: ChatToolActivity): String {
  if (tool.isError) return nativeString("Progress update failed")
  val args = tool.arguments
  val steps = (args?.get("plan") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
  if (steps.isNotEmpty()) {
    val completed = steps.count { it.string("status") == "completed" }
    val current =
      steps.firstOrNull { it.string("status") == "in_progress" }
        ?: steps.firstOrNull { it.string("status") == "pending" }
        ?: steps.lastOrNull { it.string("status") == "completed" }
    return nativeString("Progress updated — \$completed/\$total · \$step", completed, steps.size, current?.string("step").orEmpty()).trimEnd(' ', '·')
  }
  return if (!args.string("markdown").isNullOrBlank()) nativeString("Progress note updated") else nativeString("Progress cleared")
}

private fun JsonObject?.string(key: String): String? = (this?.get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
