package ai.openclaw.app.ui.chat

import ai.openclaw.app.chat.ChatMessageContent
import ai.openclaw.app.ui.design.ClawTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

/** One `MEDIA:` line or attachment part below an agent reply, resolved to the file it names. */
internal data class ChatDocumentLink(
  val sourcePath: String,
  val displayName: String,
  /** Gateway-served URL when the reply carried a structured attachment part. */
  val url: String? = null,
) {
  val extension: String
    get() = displayName.substringAfterLast('.', "").lowercase(Locale.US)
}

/** A text run and the document cards that interrupted it, in source order. */
internal sealed interface ChatTextChunk {
  data class Markdown(val text: String) : ChatTextChunk

  data class Document(val link: ChatDocumentLink) : ChatTextChunk
}

private val mediaLine = Regex("""^\s*MEDIA:\s*(.+?)\s*$""", RegexOption.IGNORE_CASE)

/**
 * Splits an assistant reply on its `MEDIA:` lines. The gateway keeps those
 * lines in the stored text while the Control UI turns them into file cards;
 * remote URLs stay plain text because the preview only serves workspace files.
 */
internal fun splitChatMediaLinks(text: String): List<ChatTextChunk> {
  if (!text.contains("MEDIA:", ignoreCase = true)) return listOf(ChatTextChunk.Markdown(text))
  val chunks = mutableListOf<ChatTextChunk>()
  val pending = StringBuilder()
  fun flushText() {
    val value = pending.toString().trim('\n')
    pending.setLength(0)
    if (value.isNotBlank()) chunks += ChatTextChunk.Markdown(value)
  }

  text.lineSequence().forEach { line ->
    val match = mediaLine.matchEntire(line)
    val path = match?.groupValues?.get(1)?.trim()?.trim('`', '"', '\'')
    val link = path?.takeIf(::isLocalMediaPath)?.let(::chatDocumentLink)
    if (link == null) {
      pending.append(line).append('\n')
    } else {
      flushText()
      chunks += ChatTextChunk.Document(link)
    }
  }
  flushText()
  return chunks.ifEmpty { listOf(ChatTextChunk.Markdown(text)) }
}

private fun isLocalMediaPath(path: String): Boolean {
  if (path.startsWith("media://", ignoreCase = true)) return false
  if (path.contains("://")) return false
  return path.isNotBlank()
}

private fun chatDocumentLink(path: String): ChatDocumentLink =
  ChatDocumentLink(
    sourcePath = path,
    displayName = path.substringAfterLast('/').substringAfterLast('\\').trim().ifEmpty { path },
  )

/**
 * Card link for a structured attachment part. Newer Gateways replace the
 * `MEDIA:` lines with attachment parts, so the label is all that is left; the
 * part URL is preferred and a bare label resolves against the agent workspace
 * when the preview fetches it. Formats the viewer cannot render keep the plain
 * attachment row instead of a card that dead-ends.
 */
internal fun attachmentDocumentLink(part: ChatMessageContent): ChatDocumentLink? {
  val name = part.fileName?.trim()?.takeIf(String::isNotEmpty) ?: return null
  val extension = name.substringAfterLast('.', "")
  if (documentPreviewFormat(extension) == DocumentPreviewFormat.Unsupported) return null
  val url =
    part.url
      ?.trim()
      ?.takeIf { it.startsWith("/") || it.startsWith("http://") || it.startsWith("https://") }
  return ChatDocumentLink(sourcePath = name, displayName = name, url = url)
}

/** File-type glyph and tint for a document card. */
internal fun documentIcon(extension: String): ImageVector =
  when (extension) {
    "pdf" -> Icons.Outlined.PictureAsPdf
    "doc", "docx", "rtf" -> Icons.Outlined.Description
    "xls", "xlsx", "csv" -> Icons.Outlined.TableChart
    "ppt", "pptx" -> Icons.Outlined.Slideshow
    "md", "markdown", "txt", "log" -> Icons.AutoMirrored.Outlined.Article
    "json", "xml", "yaml", "yml", "kt", "java", "js", "ts", "py", "sh" -> Icons.Outlined.Code
    else -> Icons.AutoMirrored.Outlined.InsertDriveFile
  }

internal fun documentTint(extension: String): Color =
  when (extension) {
    "pdf" -> Color(0xFFE2574C)
    "doc", "docx" -> Color(0xFF4A7FD6)
    "xls", "xlsx", "csv" -> Color(0xFF3E9C6B)
    "ppt", "pptx" -> Color(0xFFD8793E)
    "md", "markdown", "txt", "log" -> Color(0xFF6B7A90)
    else -> Color(0xFF7A8599)
  }

/** Tappable file card marking where the raw `MEDIA:` line used to sit. */
@Composable
internal fun ChatDocumentCard(
  link: ChatDocumentLink,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ClawTheme.colors
  val tint = documentTint(link.extension)
  Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = colors.surface,
    contentColor = colors.text,
    border = BorderStroke(0.5.dp, colors.border),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .size(38.dp)
            .background(tint.copy(alpha = 0.13f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = documentIcon(link.extension),
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(21.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = link.displayName,
          style = ClawTheme.type.body,
          color = colors.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (link.extension.isEmpty()) "文件" else link.extension.uppercase(Locale.US) + " · 点击预览",
          style = ClawTheme.type.caption,
          color = colors.textMuted,
          maxLines = 1,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = colors.textSubtle,
      )
    }
  }
}
