package ai.openclaw.app.ui.chat

import org.commonmark.node.Code
import org.commonmark.node.Document
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Node
import org.commonmark.node.Paragraph
import org.commonmark.node.Image as MarkdownImage
import org.commonmark.node.Link as MarkdownLink

internal const val CHAT_MATH_MAX_BYTES = 5000

internal sealed interface ChatMarkdownSourceBlock {
  data class Markdown(
    val source: String,
  ) : ChatMarkdownSourceBlock

  data class Math(
    val latex: String,
  ) : ChatMarkdownSourceBlock

  data class MathFallback(
    val latex: String,
  ) : ChatMarkdownSourceBlock
}

/** Extracts top-level display math while CommonMark owns code/container boundaries. */
internal fun segmentChatMarkdown(
  source: String,
  isStreaming: Boolean,
): List<ChatMarkdownSourceBlock> {
  if (!source.contains("$$") && !source.contains("\\[")) {
    return listOf(ChatMarkdownSourceBlock.Markdown(source))
  }

  val document = parseChatMarkdown(source)
  val topLevelParagraphLines = mutableSetOf<Int>()
  val protectedInlineLines = mutableSetOf<Int>()
  var child = document.firstChild
  while (child != null) {
    if (child is Paragraph) {
      child.sourceSpans.forEach { span -> topLevelParagraphLines.add(span.lineIndex) }
      collectProtectedInlineLines(child.firstChild, protectedInlineLines)
    }
    child = child.next
  }

  val lines = source.split('\n')
  val extractions = mutableListOf<MathExtraction>()
  var lineIndex = 0
  while (lineIndex < lines.size) {
    val opener =
      if ((lineIndex in topLevelParagraphLines || lines[lineIndex].trimStart().startsWith(">")) &&
        lineIndex !in protectedInlineLines
      ) {
        MathDelimiter.parse(lines[lineIndex])
      } else {
        null
      }
    if (opener == null) {
      lineIndex += 1
      continue
    }

    if (opener.sameLineLatex != null) {
      extractions.add(MathExtraction(lineIndex..lineIndex, opener.sameLineLatex))
      lineIndex += 1
      continue
    }

    var closeIndex = lineIndex + 1
    while (
      closeIndex < lines.size &&
      (
        (closeIndex !in topLevelParagraphLines && !lines[closeIndex].trimStart().startsWith(">")) ||
          closeIndex in protectedInlineLines ||
          opener.closeContent(lines[closeIndex]) == null
      )
    ) {
      closeIndex += 1
    }
    val closed = closeIndex < lines.size
    if (!closed) {
      if (isStreaming) {
        // One unmatched opener owns the remaining stream; later delimiter-looking lines stay text.
        break
      }
      if (opener.leadingLatex.isNotBlank()) {
        // The opener already carries TeX on its own line; the chunk promoter
        // cannot reassemble that without it, so leave the source as text.
        lineIndex += 1
        continue
      }
      // Nothing ever closes this opener in a finished message. Swallowing every
      // following line would hide prose behind a parse failure, and leaving them
      // as plain text strands real formulas as raw source. Middle ground: promote
      // each blank-line separated chunk that is pure TeX, then hand control back
      // to the scan so a later well-formed block still extracts normally.
      lineIndex =
        promoteUnmatchedTexChunks(
          lines,
          lineIndex,
          isOpenerCandidate = { index ->
            index in topLevelParagraphLines &&
              index !in protectedInlineLines &&
              MathDelimiter.parse(lines[index]) != null
          },
          extractions = extractions,
        )
      continue
    }

    val latex =
      buildList {
          if (opener.leadingLatex.isNotBlank()) add(opener.leadingLatex)
          lines.subList(lineIndex + 1, closeIndex).forEach { add(MathDelimiter.stripBlockquotePrefix(it)) }
          opener.closeContent(lines[closeIndex])?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        .joinToString("\n")
        .trim()
    extractions.add(MathExtraction(lineIndex..closeIndex, latex))
    lineIndex = closeIndex + 1
  }

  if (extractions.isEmpty()) {
    return listOf(ChatMarkdownSourceBlock.Markdown(source))
  }
  if (containsReferenceStyleLink(document, source)) {
    // Splitting would separate a reference link from its definition and change CommonMark semantics.
    return listOf(ChatMarkdownSourceBlock.Markdown(source))
  }

  val blocks = mutableListOf<ChatMarkdownSourceBlock>()
  var proseStart = 0
  for (extraction in extractions) {
    appendMarkdownBlock(lines, proseStart, extraction.lines.first, blocks)
    blocks.add(
      if (extraction.latex.toByteArray(Charsets.UTF_8).size <= CHAT_MATH_MAX_BYTES) {
        ChatMarkdownSourceBlock.Math(extraction.latex)
      } else {
        ChatMarkdownSourceBlock.MathFallback(extraction.latex)
      },
    )
    proseStart = extraction.lines.last + 1
  }
  appendMarkdownBlock(lines, proseStart, lines.size, blocks)
  return blocks
}

private fun containsReferenceStyleLink(
  document: Document,
  source: String,
): Boolean {
  fun search(start: Node?): Boolean {
    var node = start
    while (node != null) {
      if (node is MarkdownLink || node is MarkdownImage) {
        val spans = node.sourceSpans
        val startIndex = spans.minOfOrNull { span -> span.inputIndex }
        val endIndex = spans.maxOfOrNull { span -> span.inputIndex + span.length }
        if (startIndex != null && endIndex != null && startIndex >= 0 && endIndex <= source.length) {
          if (source.substring(startIndex, endIndex).trimEnd().endsWith(']')) return true
        }
      }
      if (search(node.firstChild)) return true
      node = node.next
    }
    return false
  }
  return search(document.firstChild)
}

private fun collectProtectedInlineLines(
  start: Node?,
  lines: MutableSet<Int>,
) {
  var node = start
  while (node != null) {
    if (node is Code) {
      node.sourceSpans.forEach { span -> lines.add(span.lineIndex) }
    }
    if (node is HardLineBreak) {
      node.sourceSpans.forEach { span -> lines.add(span.lineIndex + 1) }
    }
    val spannedLines = node.sourceSpans.map { span -> span.lineIndex }.distinct()
    if (spannedLines.size > 1) {
      lines.addAll(checkNotNull(spannedLines.minOrNull())..checkNotNull(spannedLines.maxOrNull()))
    }
    collectProtectedInlineLines(node.firstChild, lines)
    node = node.next
  }
}

private fun appendMarkdownBlock(
  lines: List<String>,
  start: Int,
  end: Int,
  blocks: MutableList<ChatMarkdownSourceBlock>,
) {
  var contentStart = start
  var contentEnd = end
  while (contentStart < contentEnd && lines[contentStart].isBlank()) contentStart += 1
  while (contentEnd > contentStart && lines[contentEnd - 1].isBlank()) contentEnd -= 1
  if (contentStart < contentEnd) {
    blocks.add(ChatMarkdownSourceBlock.Markdown(lines.subList(contentStart, contentEnd).joinToString("\n")))
  }
}

private data class MathExtraction(
  val lines: IntRange,
  val latex: String,
)

private val chatTexCommand = Regex("\\\\[a-zA-Z]+")

/**
 * Recovers formulas from a finished message whose display-math opener never
 * closes. The remaining lines are cut into blank-line separated chunks; the
 * chunks that read as pure TeX become math blocks (the stray opener line is
 * consumed by the first one), prose and markdown-marked chunks stay text. Stops
 * at the next delimiter-looking line so a later well-formed block still goes
 * through the ordinary close-matched extraction. Returns the resume index.
 */
private fun promoteUnmatchedTexChunks(
  lines: List<String>,
  openerLine: Int,
  isOpenerCandidate: (Int) -> Boolean,
  extractions: MutableList<MathExtraction>,
): Int {
  var cursor = openerLine + 1
  var firstChunk = true
  while (cursor < lines.size) {
    if (isOpenerCandidate(cursor)) return cursor
    while (cursor < lines.size && lines[cursor].isBlank()) cursor += 1
    if (cursor >= lines.size) return lines.size
    if (isOpenerCandidate(cursor)) return cursor

    var chunkEnd = cursor + 1
    while (chunkEnd < lines.size && lines[chunkEnd].isNotBlank() && !isOpenerCandidate(chunkEnd)) {
      chunkEnd += 1
    }
    val chunk = lines.subList(cursor, chunkEnd)
    if (looksLikeTexChunk(chunk)) {
      val rangeStart = if (firstChunk) openerLine else cursor
      extractions.add(MathExtraction(rangeStart..(chunkEnd - 1), chunk.joinToString("\n").trim()))
    }
    firstChunk = false
    cursor = chunkEnd
  }
  return lines.size
}

/**
 * Conservative TeX probe for unmatched-opener recovery: TeX comments are
 * ignored, and any markdown marker or CJK prose line keeps the chunk as text.
 * A parse failure later still falls back to the raw source, so a false
 * positive costs formatting, never content.
 */
private fun looksLikeTexChunk(chunk: List<String>): Boolean {
  var hasCommand = false
  for (raw in chunk) {
    val line = raw.trim()
    if (line.isEmpty() || line.startsWith("%")) continue
    if (line.startsWith("#") || line.startsWith(">") || line.startsWith("-") ||
      line.startsWith("+") || line.startsWith("*") || line.startsWith("|")
    ) {
      return false
    }
    if (line.contains("**") || line.contains("](") || line.contains("~~")) return false
    if (chunkContainsCjk(line)) return false
    // A bare superscript or matrix alignment cell also marks TeX; simple
    // expressions like "x^2 + y^2" carry no backslash command at all.
    if (chatTexCommand.containsMatchIn(line) || line.contains('^') || line.contains('&')) {
      hasCommand = true
    }
  }
  return hasCommand
}

private fun chunkContainsCjk(line: String): Boolean =
  line.any { char ->
    val code = char.code
    code in 0x3000..0x30FF || code in 0x3400..0x9FFF || code in 0xF900..0xFAFF || code in 0xFF00..0xFFEF
  }

private data class MathDelimiter(
  val close: String,
  val sameLineLatex: String?,
  /** TeX that followed an opener whose fence closes on a later line. */
  val leadingLatex: String = "",
) {
  /**
   * Body carved out of a closing line, or null when the line does not close the
   * fence. A fence closes either on its own line ("$$") or behind the last TeX
   * line ("\end{aligned}$$"), which is how models usually close matrices.
   */
  fun closeContent(line: String): String? {
    val body = stripBlockquotePrefix(line).trim()
    if (body == close) return ""
    if (!body.endsWith(close)) return null
    return body.removeSuffix(close).trimEnd()
  }

  companion object {
    fun parse(line: String): MathDelimiter? {
      val indent = line.indexOfFirst { char -> char != ' ' }.let { index -> if (index == -1) line.length else index }
      if (indent > 3 || indent == line.length) return null
      val suffix = stripBlockquotePrefix(line.substring(indent))
      val (open, close) =
        when {
          suffix.startsWith("$$") -> "$$" to "$$"
          suffix.startsWith("\\[") -> "\\[" to "\\]"
          else -> return null
        }
      val remainder = suffix.removePrefix(open)
      if (remainder.isBlank()) return MathDelimiter(close = close, sameLineLatex = null)
      val closeIndex = remainder.lastIndexOf(close)
      if (closeIndex >= 0 && remainder.substring(closeIndex + close.length).isNotBlank()) return null
      if (closeIndex >= 0) {
        return MathDelimiter(close = close, sameLineLatex = remainder.substring(0, closeIndex).trim())
      }
      // "$$content" whose fence closes on a later line: the content is the
      // block's first TeX line, not a same-line formula.
      return MathDelimiter(close = close, sameLineLatex = null, leadingLatex = remainder.trim())
    }

    fun stripBlockquotePrefix(line: String): String {
      val trimmed = line.trimStart()
      return if (trimmed.startsWith(">")) trimmed.drop(1).removePrefix(" ") else line
    }
  }
}
