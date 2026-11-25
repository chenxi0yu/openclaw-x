package ai.openclaw.app.ui.chat

import ai.openclaw.app.chat.CHAT_IMAGE_MAX_BASE64_CHARS
import ai.openclaw.app.chat.ChatMessageContent
import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.ui.design.ClawPlainIconButton
import ai.openclaw.app.ui.design.ClawTheme
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.takeOrElse
import kotlinx.coroutines.launch
import org.commonmark.Extension
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Document
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser
import top.yukonga.miuix.kmp.icon.MiuixIcons
import java.net.URI
import java.util.Locale
import org.commonmark.node.Image as MarkdownImage
import org.commonmark.node.Text as MarkdownTextNode
import top.yukonga.miuix.kmp.icon.extended.Copy as MiuixCopy
import top.yukonga.miuix.kmp.icon.extended.Download as MiuixDownload

private const val LIST_INDENT_DP = 14
private const val DATA_IMAGE_HEADER_MAX_CHARS = 64
internal const val CHAT_MARKDOWN_DISCLOSURE_MAX_DEPTH = 32
private val dataImageRegex = Regex("^data:image/([a-zA-Z0-9+.-]+);base64,([A-Za-z0-9+/=\\n\\r]+)$")

/**
 * False inside a message bubble: the bubble owns selection and long-press, so nested code and
 * diagram text must not install their own system selection container.
 */
internal val LocalChatMarkdownNativeSelection = compositionLocalOf { true }

private val markdownParser: Parser by lazy {
  val extensions: List<Extension> =
    listOf(
      AutolinkExtension.create(),
      StrikethroughExtension.create(),
      TablesExtension.create(),
      TaskListItemsExtension.create(),
    )
  Parser
    .builder()
    .extensions(extensions)
    .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES)
    .build()
}

/**
 * Plain text closest to what the transcript paints for [source]. Used only for matching a
 * quoted snippet back to its source message, so it keeps link labels, inline code, and code
 * block literals while dropping markdown markers, markers for task boxes, and image alt text
 * that the bubble renders as media.
 */
internal fun chatMarkdownDisplayText(source: String): String {
  if (source.isBlank()) return ""
  val document = markdownParser.parse(source)
  val out = StringBuilder(source.length)

  fun newline() {
    if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
  }

  fun walk(node: Node) {
    when (node) {
      is MarkdownImage, is TaskListItemMarker -> {
        return
      }

      is MarkdownTextNode -> {
        out.append(node.literal)
      }

      is Code -> {
        out.append(node.literal)
      }

      is FencedCodeBlock -> {
        newline()
        out.append(node.literal.orEmpty())
        newline()
      }

      is IndentedCodeBlock -> {
        newline()
        out.append(node.literal.orEmpty())
        newline()
      }

      is SoftLineBreak, is HardLineBreak -> {
        out.append('\n')
      }

      is HtmlInline -> {
        out.append(node.literal)
      }

      is HtmlBlock -> {
        out.append(node.literal)
      }

    }
    var child = node.firstChild
    while (child != null) {
      val next = child.next
      walk(child)
      child = next
    }
    when (node) {
      is Paragraph,
      is Heading,
      is BlockQuote,
      is ListItem,
      is TableRow,
      is TableBlock,
      is TableHead,
      is TableBody,
      is ThematicBreak,
      -> newline()

      is TableCell -> out.append(' ')

      else -> Unit
    }
  }

  walk(document)
  return out.toString().trim()
}

/** Rendered plain text for a transcript message; used to match a quote to its source. */
internal fun chatMessageDisplayText(content: List<ChatMessageContent>): String =
  content
    .asSequence()
    .filter { it.type == "text" }
    .mapNotNull { part -> part.text?.takeIf(String::isNotBlank)?.let(::chatMarkdownDisplayText) }
    .filter(String::isNotBlank)
    .joinToString("\n\n")

/** Renders gateway/chat Markdown using the restricted mobile-safe feature set. */
@Composable
fun ChatMarkdown(
  text: String,
  textColor: Color,
  isStreaming: Boolean = false,
  bodyStyle: TextStyle = ClawTheme.type.body,
  progressBars: Boolean = false,
  contentAlignment: Alignment.Horizontal = Alignment.Start,
  /** Non-null on the live row: keeps the block reveal wrappers mounted. */
  blockRevealKey: String? = null,
  /** True only for the live tail; frozen phases keep the wrappers static. */
  blockRevealAnimate: Boolean = true,
) {
  val blocks = remember(text, isStreaming) { segmentChatMarkdown(text, isStreaming) }
  // Parsed nodes survive theme changes; span caches must also key on these styles.
  val inlineStyles =
    InlineStyles(
      inlineCodeBg = ClawTheme.colors.codeBg,
      inlineCodeColor = ClawTheme.colors.codeText,
      linkColor = textColor,
      baseCallout = bodyStyle,
    )

  Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = contentAlignment) {
    blocks.forEachIndexed { sourceIndex, block ->
      // Wrapper keys stay mounted for every live block; only the newest one is
      // allowed to animate. Removing a wrapper when the next block arrives
      // would remount the block that just settled.
      val revealPrefix = blockRevealKey?.let { "$it:$sourceIndex" }
      val revealLastBlock = sourceIndex == blocks.lastIndex
      key(sourceIndex) {
        when (block) {
          is ChatMarkdownSourceBlock.Markdown -> {
            // CommonMark resolves backslash escapes before inline math is cut out;
            // protecting the formula first keeps `\\` row breaks intact.
            val documentBlocks = remember(block.source) { parseChatMarkdownBlocks(protectChatInlineMath(block.source)) }
            RenderMarkdownBlocks(
              blocks = documentBlocks,
              textColor = textColor,
              inlineStyles = inlineStyles,
              listDepth = 0,
              isStreaming = isStreaming,
              progressBars = progressBars,
              revealKeyPrefix = revealPrefix,
              revealLastBlock = revealLastBlock,
              revealAnimate = blockRevealAnimate,
            )
          }

          is ChatMarkdownSourceBlock.Math -> {
            if (revealPrefix != null) {
              ChatTextBlockReveal(
                revealKey = "$revealPrefix:math",
                animate = blockRevealAnimate && revealLastBlock,
                contentChars = block.latex.length,
              ) {
                ChatMathBlock(latex = block.latex, textColor = textColor)
              }
            } else {
              ChatMathBlock(latex = block.latex, textColor = textColor)
            }
          }

          is ChatMarkdownSourceBlock.MathFallback -> {
            if (revealPrefix != null) {
              ChatTextBlockReveal(
                revealKey = "$revealPrefix:math-fallback",
                animate = blockRevealAnimate && revealLastBlock,
                contentChars = block.latex.length,
              ) {
                ChatMathFallback(latex = block.latex)
              }
            } else {
              ChatMathFallback(latex = block.latex)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RenderMarkdownBlocks(
  blocks: List<ChatMarkdownRenderBlock>,
  textColor: Color,
  inlineStyles: InlineStyles,
  listDepth: Int,
  isStreaming: Boolean,
  progressBars: Boolean,
  revealKeyPrefix: String? = null,
  revealLastBlock: Boolean = false,
  revealAnimate: Boolean = true,
) {
  blocks.forEachIndexed { index, block ->
    val content: @Composable () -> Unit = {
      when (block) {
        is ChatMarkdownRenderBlock.CommonMark -> {
          RenderCommonMarkBlock(
            current = block.node,
            textColor = textColor,
            inlineStyles = inlineStyles,
            listDepth = listDepth,
            isStreaming = isStreaming,
            progressBars = progressBars,
          )
        }

        is ChatMarkdownRenderBlock.LiteralHtml -> {
          RenderLiteralHtml(block.source, textColor)
        }

        is ChatMarkdownRenderBlock.Disclosure -> {
          RenderMarkdownDisclosure(
            disclosure = block,
            textColor = textColor,
            inlineStyles = inlineStyles,
            listDepth = listDepth,
            isStreaming = isStreaming,
            progressBars = progressBars,
          )
        }
      }
    }
    val revealKey = revealKeyPrefix?.let { "$it:$index" }
    if (revealKey != null) {
      ChatTextBlockReveal(
        revealKey = revealKey,
        animate = revealAnimate && revealLastBlock && index == blocks.lastIndex,
        contentChars = chatMarkdownRenderBlockChars(block),
      ) { content() }
    } else {
      content()
    }
  }
}

/**
 * Entrance tiering is sized on the block's own text, not the whole answer:
 * a paragraph fades with blur, a full table or long block only fades alpha.
 * Node literals cover paragraphs, list items, code and table cells.
 */
private fun chatMarkdownRenderBlockChars(block: ChatMarkdownRenderBlock): Int =
  when (block) {
    is ChatMarkdownRenderBlock.CommonMark -> chatMarkdownNodeChars(block.node)
    is ChatMarkdownRenderBlock.LiteralHtml -> block.source.length
    is ChatMarkdownRenderBlock.Disclosure -> block.blocks.sumOf(::chatMarkdownRenderBlockChars)
  }

private fun chatMarkdownNodeChars(node: Node): Int {
  var total =
    when (node) {
      is MarkdownTextNode -> node.literal.orEmpty().length
      is Code -> node.literal.orEmpty().length
      is HtmlBlock -> node.literal.orEmpty().length
      is FencedCodeBlock -> node.literal.orEmpty().length
      is IndentedCodeBlock -> node.literal.orEmpty().length
      else -> 0
    }
  var child = node.firstChild
  while (child != null) {
    total += chatMarkdownNodeChars(child)
    child = child.next
  }
  return total
}

@Composable
private fun RenderCommonMarkBlock(
  current: Node,
  textColor: Color,
  inlineStyles: InlineStyles,
  listDepth: Int,
  isStreaming: Boolean,
  progressBars: Boolean,
) {
  if (progressBars) {
    val progress = remember(current) { parseChatProgressElement(current) }
    if (progress != null) {
      ChatProgressBar(progress)
      return
    }
  }
  when (current) {
    is Paragraph -> {
      RenderParagraph(current, textColor = textColor, inlineStyles = inlineStyles, progressBars = progressBars)
    }

    is Heading -> {
      val headingText = remember(current, inlineStyles) { buildInlineMarkdown(current.firstChild, inlineStyles) }
      val anchor = rememberChatReaderAnchor()
      val level = current.level.coerceIn(1, 6)
      // Apple HIG: headings need breathing room. More space before large headings.
      val topSpacing =
        when {
          level <= 2 -> 16.dp
          level <= 4 -> 12.dp
          else -> 8.dp
        }
      // Headings carry LaTeX too; the shared renderer keeps the formula inline
      // at the heading's own size instead of printing the raw `$...$`.
      RenderChatInlineText(
        text = headingText,
        style = headingStyle(current.level, inlineStyles.baseCallout),
        textColor = textColor,
        modifier = (anchor?.modifier ?: Modifier).padding(top = topSpacing),
        onTextLayout = anchor?.onTextLayout,
      )
    }

    is FencedCodeBlock -> {
      when {
        isChatMermaidFence(current, isStreaming) -> {
          ChatMermaidBlock(current.literal.orEmpty())
        }

        isChatTextDiagramFence(current, isStreaming) -> {
          ChatTextDiagramBlock(current.literal.orEmpty())
        }

        else -> {
          ChatCodeBlock(
            code = current.literal.orEmpty(),
            language = current.info?.trim()?.ifEmpty { null },
            // Streaming fences remain plain until closed. Finalized messages may validly
            // end at EOF without a closing fence under CommonMark.
            isComplete = !isStreaming || current.closingFenceLength != null,
          )
        }
      }
    }

    is IndentedCodeBlock -> {
      ChatCodeBlock(code = current.literal.orEmpty(), language = null)
    }

    is BlockQuote -> {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Box(
          modifier =
            Modifier
              .width(2.dp)
              .fillMaxHeight()
              .background(ClawTheme.colors.textMuted.copy(alpha = 0.35f)),
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          RenderMarkdownBlocks(
            blocks = commonMarkBlocks(current.firstChild),
            textColor = textColor,
            inlineStyles = inlineStyles,
            listDepth = listDepth,
            isStreaming = isStreaming,
            progressBars = progressBars,
          )
        }
      }
    }

    is BulletList -> {
      RenderBulletList(
        list = current,
        textColor = textColor,
        inlineStyles = inlineStyles,
        listDepth = listDepth,
        isStreaming = isStreaming,
        progressBars = progressBars,
      )
    }

    is OrderedList -> {
      RenderOrderedList(
        list = current,
        textColor = textColor,
        inlineStyles = inlineStyles,
        listDepth = listDepth,
        isStreaming = isStreaming,
        progressBars = progressBars,
      )
    }

    is TableBlock -> {
      RenderTableBlock(
        table = current,
        textColor = textColor,
        inlineStyles = inlineStyles,
      )
    }

    is ThematicBreak -> {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ClawTheme.colors.textMuted.copy(alpha = 0.25f)),
      )
    }

    is HtmlBlock -> {
      RenderLiteralHtml(current.literal.orEmpty(), textColor)
    }
  }
}

@Composable
private fun RenderLiteralHtml(
  source: String,
  textColor: Color,
) {
  val literal = source.trim()
  if (literal.isNotEmpty()) {
    val anchor = rememberChatReaderAnchor()
    val hit = rememberChatTextHitTarget()
    Text(
      text = literal,
      style = ClawTheme.type.body.copy(fontFamily = FontFamily.Monospace),
      color = textColor,
      modifier = (anchor?.modifier ?: Modifier).then(hit.modifier),
      onTextLayout = {
        hit.onTextLayout(it)
        anchor?.onTextLayout?.invoke(it)
      },
    )
  }
}

@Composable
private fun RenderMarkdownDisclosure(
  disclosure: ChatMarkdownRenderBlock.Disclosure,
  textColor: Color,
  inlineStyles: InlineStyles,
  listDepth: Int,
  isStreaming: Boolean,
  progressBars: Boolean,
) {
  var isExpanded by rememberSaveable { mutableStateOf(disclosure.isExpanded) }
  val summarySource = chatMarkdownDisclosureSummarySource(disclosure.summary) { nativeString("Details") }
  val summary =
    remember(summarySource, inlineStyles.linkColor) {
      buildChatInlineMarkdown(summarySource, linkColor = inlineStyles.linkColor)
    }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Surface(
      onClick = { isExpanded = !isExpanded },
      shape = RoundedCornerShape(8.dp),
      color = ClawTheme.colors.surfaceRaised.copy(alpha = 0.72f),
      contentColor = ClawTheme.colors.textMuted,
      border = BorderStroke(1.dp, ClawTheme.colors.border.copy(alpha = 0.6f)),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isExpanded) "▾" else "▸",
          style = ClawTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
          text = summary,
          style = ClawTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
          color = textColor,
        )
      }
    }

    if (isExpanded) {
      Column(
        modifier = Modifier.padding(start = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        RenderMarkdownBlocks(
          blocks = disclosure.blocks,
          textColor = textColor,
          inlineStyles = inlineStyles,
          listDepth = listDepth,
          isStreaming = isStreaming,
          progressBars = progressBars,
        )
      }
    }
  }
}

@Composable
private fun RenderParagraph(
  paragraph: Paragraph,
  textColor: Color,
  inlineStyles: InlineStyles,
  progressBars: Boolean,
) {
  val standaloneImage = remember(paragraph) { standaloneDataImage(paragraph) }
  if (standaloneImage != null) {
    // Render a paragraph that is only a data image as media, not as an inline alt label.
    InlineBase64Image(base64 = standaloneImage.base64, mimeType = standaloneImage.mimeType)
    return
  }

  var start = paragraph.firstChild
  if (progressBars) {
    while (start != null) {
      val progress = findChatInlineProgress(start) ?: break
      var textEnd = progress.start
      while (textEnd !== start && (textEnd.previous is SoftLineBreak || textEnd.previous is HardLineBreak)) {
        textEnd = textEnd.previous
      }
      RenderInlineMarkdownRange(start, textEnd, textColor, inlineStyles)
      ChatProgressBar(progress.element)
      start = progress.after
      while (start is SoftLineBreak || start is HardLineBreak) start = start.next
    }
  }
  RenderInlineMarkdownRange(start, null, textColor, inlineStyles)
}

@Composable
private fun RenderInlineMarkdownRange(
  start: Node?,
  endExclusive: Node?,
  textColor: Color,
  inlineStyles: InlineStyles,
) {
  val annotated = remember(start, endExclusive, inlineStyles) { buildInlineMarkdown(start, inlineStyles, endExclusive) }
  if (annotated.text.trimEnd().isEmpty()) {
    return
  }
  val anchor = rememberChatReaderAnchor()
  RenderChatInlineText(
    text = annotated,
    style = inlineStyles.baseCallout,
    textColor = textColor,
    modifier = anchor?.modifier ?: Modifier,
    onTextLayout = anchor?.onTextLayout,
  )
}

private const val INLINE_MATH_MAX_HEIGHT_EM = 2f
private val InlineMathLineGap = 2.dp

/**
 * One text run that may contain inline formulas. The marked-up text is copied
 * around each formula so bold, inline code, and links survive; a formula the TeX
 * engine cannot lay out degrades to its source without the `$` delimiters.
 */
@Composable
private fun RenderChatInlineText(
  text: AnnotatedString,
  style: TextStyle,
  textColor: Color,
  modifier: Modifier,
  mathMaxWidth: Dp? = null,
  onTextLayout: ((androidx.compose.ui.text.TextLayoutResult) -> Unit)? = null,
) {
  // Inline code renders monospace; some devices' monospace font has no
  // super/subscript glyphs, so that range is retargeted at the app font.
  val fallbackFamily = ClawTheme.type.body.fontFamily
  val styled = remember(text, fallbackFamily) { text.withScriptGlyphFallback(fallbackFamily) }
  val segments =
    remember(styled.text) {
      // Bare TeX (a formula the model never wrapped in `$`) is recovered inside
      // splitInlineLatex, so this cannot be gated on a delimiter check.
      splitInlineLatex(styled.text)
    }
  val mathSegments = segments.filterIsInstance<InlineLatexSegment.Math>()
  val hit = rememberChatTextHitTarget()
  val targetModifier = modifier.then(hit.modifier)
  val layoutCallback: (androidx.compose.ui.text.TextLayoutResult) -> Unit = {
    hit.onTextLayout(it)
    onTextLayout?.invoke(it)
  }

  if (mathSegments.isEmpty()) {
    Text(
      text = styled,
      style = style,
      color = textColor,
      modifier = targetModifier,
      onTextLayout = layoutCallback,
    )
    return
  }

  val density = LocalDensity.current
  val maxWidthPx = mathMaxWidth?.let { with(density) { it.toPx() } }
  val mathSize = style.fontSize.takeOrElse { 16.sp }
  val mathHeightCapPx = with(density) { mathSize.toPx() } * INLINE_MATH_MAX_HEIGHT_EM
  val layouts = mathSegments.map { segment -> rememberInlineChatMath(segment.latex, mathSize, textColor) }
  val resolved = mathSegments.mapIndexedNotNull { index, segment -> layouts[index]?.let { segment.latex to it } }.toMap()
  val inlineContent =
    resolved.mapValues { (_, layout) ->
      layout.asInlineMathContent(maxWidthPx = maxWidthPx, maxHeightPx = mathHeightCapPx)
    }
  // A fraction is taller than the surrounding line box. Cap the formula and grow
  // only this run's line height, so tall inline TeX cannot paint over neighbours.
  val formulaHeightPx = resolved.values.maxOfOrNull { it.heightPx.toFloat().coerceAtMost(mathHeightCapPx) }
  val mathStyle =
    if (formulaHeightPx == null) {
      style
    } else {
      with(density) {
        val currentLineHeight = if (style.lineHeight == TextUnit.Unspecified) 0f else style.lineHeight.toPx()
        style.copy(
          lineHeight =
            maxOf(currentLineHeight, formulaHeightPx + InlineMathLineGap.toPx()).toSp(),
        )
      }
    }
  val literal =
    buildAnnotatedString {
      segments.forEach { segment ->
        when (segment) {
          is InlineLatexSegment.Text -> {
            append(styled.subSequence(segment.start, segment.end))
          }

          is InlineLatexSegment.Math -> {
            if (resolved.containsKey(segment.latex)) {
              appendInlineContent(segment.latex, segment.latex)
            } else {
              // Not resolved yet (or failed): keep the source visible so the sentence
              // never collapses while the renderer catches up. The delimiters stay out
              // of the prose.
              append(segment.latex)
            }
          }
        }
      }
    }

  Text(
    text = literal,
    style = mathStyle,
    color = textColor,
    inlineContent = inlineContent,
    modifier = targetModifier,
    onTextLayout = layoutCallback,
  )
}

/**
 * Wraps a laid-out expression as inline content. The TeX box is already sized in
 * device pixels for the font size it was laid out at, so it converts straight to
 * `sp` and stays aligned with the words around it at any surrounding style size.
 * A table cell passes [maxWidthPx] so an oversized matrix shrinks to the cell
 * instead of spilling into its neighbour.
 */
@Composable
private fun ChatMathLayout.asInlineMathContent(
  maxWidthPx: Float? = null,
  maxHeightPx: Float? = null,
): InlineTextContent {
  val density = LocalDensity.current
  val scale = inlineChatMathScale(widthPx, heightPx, maxWidthPx, maxHeightPx)
  val width = with(density) { (widthPx * scale).toDp().toSp() }
  val height = with(density) { (heightPx * scale).toDp().toSp() }
  return InlineTextContent(
    Placeholder(
      width = width,
      height = height,
      placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
    ),
  ) {
    ChatMathCanvas(this@asInlineMathContent, scale = scale)
  }
}

/**
 * A single formula fit inside both the available cell width and the inline line
 * height. Tall fractions shrink as a whole instead of spilling into the lines
 * above and below.
 */
internal fun inlineChatMathScale(
  widthPx: Int,
  heightPx: Int,
  maxWidthPx: Float?,
  maxHeightPx: Float?,
): Float {
  if (widthPx <= 0 || heightPx <= 0) return 1f
  val widthScale =
    if (maxWidthPx != null && maxWidthPx > 0f && widthPx > maxWidthPx) {
      maxWidthPx / widthPx
    } else {
      1f
    }
  val heightScale =
    if (maxHeightPx != null && maxHeightPx > 0f && heightPx > maxHeightPx) {
      maxHeightPx / heightPx
    } else {
      1f
    }
  return minOf(widthScale, heightScale).coerceIn(0.1f, 1f)
}

@Composable
private fun RenderBulletList(
  list: BulletList,
  textColor: Color,
  inlineStyles: InlineStyles,
  listDepth: Int,
  isStreaming: Boolean,
  progressBars: Boolean,
) {
  Column(
    modifier = Modifier.padding(start = (LIST_INDENT_DP * listDepth).dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    var item = list.firstChild
    while (item != null) {
      if (item is ListItem) {
        RenderListItem(
          item = item,
          markerText = "•",
          textColor = textColor,
          inlineStyles = inlineStyles,
          listDepth = listDepth,
          isStreaming = isStreaming,
          progressBars = progressBars,
        )
      }
      item = item.next
    }
  }
}

@Composable
private fun RenderOrderedList(
  list: OrderedList,
  textColor: Color,
  inlineStyles: InlineStyles,
  listDepth: Int,
  isStreaming: Boolean,
  progressBars: Boolean,
) {
  Column(
    modifier = Modifier.padding(start = (LIST_INDENT_DP * listDepth).dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    var index = list.markerStartNumber ?: 1
    var item = list.firstChild
    while (item != null) {
      if (item is ListItem) {
        RenderListItem(
          item = item,
          markerText = "$index.",
          textColor = textColor,
          inlineStyles = inlineStyles,
          listDepth = listDepth,
          isStreaming = isStreaming,
          progressBars = progressBars,
        )
        index += 1
      }
      item = item.next
    }
  }
}

@Composable
private fun RenderListItem(
  item: ListItem,
  markerText: String,
  textColor: Color,
  inlineStyles: InlineStyles,
  listDepth: Int,
  isStreaming: Boolean,
  progressBars: Boolean,
) {
  var contentStart = item.firstChild
  var marker = markerText
  val task = contentStart as? TaskListItemMarker
  if (task != null) {
    marker = if (task.isChecked) "☑" else "☐"
    contentStart = task.next
  }
  val markerHit = rememberChatTextHitTarget()

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = marker,
      style = inlineStyles.baseCallout.copy(fontWeight = FontWeight.SemiBold),
      color = textColor,
      modifier = Modifier.width(24.dp).then(markerHit.modifier),
      onTextLayout = markerHit::onTextLayout,
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      RenderMarkdownBlocks(
        blocks = commonMarkBlocks(contentStart),
        textColor = textColor,
        inlineStyles = inlineStyles,
        listDepth = listDepth + 1,
        isStreaming = isStreaming,
        progressBars = progressBars,
      )
    }
  }
}

@Composable
private fun RenderTableBlock(
  table: TableBlock,
  textColor: Color,
  inlineStyles: InlineStyles,
) {
  val rows = remember(table, inlineStyles) { buildTableRows(table, inlineStyles) }
  if (rows.isEmpty()) return

  val maxCols = rows.maxOf { row -> row.cells.size }.coerceAtLeast(1)
  val scrollState = rememberScrollState()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colors = ClawTheme.colors
  val cardShape = RoundedCornerShape(16.dp)
  val separatorColor = colors.border.copy(alpha = 0.85f)
  val tableMarkdown = remember(rows) { chatTableMarkdown(rows, maxCols) }
  val tableCsv = remember(rows) { chatTableCsv(rows, maxCols) }

  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    // Columns split the available width by their longest cell, with a floor so
    // wide tables keep readable cells and scroll horizontally instead.
    val columnWidths = chatTableColumnWidths(rows, maxCols, maxWidth)
    val tableWidth = columnWidths.fold(0.dp) { total, width -> total + width }
    Box(modifier = Modifier.fillMaxWidth().horizontalScroll(scrollState)) {
      Column(
        modifier =
          Modifier
            .width(tableWidth)
            .clip(cardShape)
            .background(colors.surface)
            .border(1.dp, colors.border, cardShape),
      ) {
        rows.forEachIndexed { rowIndex, row ->
          // Intrinsic height makes every cell in a row share the row's box;
          // otherwise a tall formula cell left its neighbours with shorter cells.
          Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            for (index in 0 until maxCols) {
              val cell = row.cells.getOrNull(index) ?: AnnotatedString("")
              val anchor = rememberChatReaderAnchor()
              val cellStyle =
                if (row.isHeader) ClawTheme.type.section else inlineStyles.baseCallout
              Box(
                modifier =
                  Modifier
                    .then(anchor?.modifier ?: Modifier)
                    .width(columnWidths[index])
                    .fillMaxHeight()
                    .background(if (row.isHeader) colors.surfacePressed else Color.Transparent)
                    .drawBehind {
                      if (index > 0) {
                        drawLine(
                          color = separatorColor,
                          start = Offset(0f, 0f),
                          end = Offset(0f, size.height),
                          strokeWidth = 0.75.dp.toPx(),
                        )
                      }
                    }.padding(horizontal = 14.dp, vertical = 11.dp),
              ) {
                // Cells carry inline math constantly (condition tables), so they get
                // the same inline renderer the paragraph path uses.
                RenderChatInlineText(
                  text = cell,
                  style = cellStyle,
                  textColor = textColor,
                  modifier = Modifier.fillMaxWidth(),
                  mathMaxWidth = (columnWidths[index] - 28.dp).coerceAtLeast(24.dp),
                  onTextLayout = anchor?.onTextLayout,
                )
              }
            }
          }
          if (rowIndex != rows.lastIndex) {
            Box(Modifier.fillMaxWidth().height(0.75.dp).background(separatorColor))
          }
        }
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(separatorColor))
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(colors.surface)
              .padding(horizontal = 4.dp, vertical = 1.dp),
          horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ClawPlainIconButton(
            icon = MiuixIcons.Medium.MiuixCopy,
            contentDescription = "复制表格",
            onClick = { copyChatText(context, tableMarkdown, toastLabel = "表格已复制") },
            modifier = Modifier.size(34.dp),
          )
          ClawPlainIconButton(
            icon = MiuixIcons.Medium.MiuixDownload,
            contentDescription = "下载表格",
            onClick = {
              scope.launch {
                val saved = runCatching { saveChatTableCsv(context, tableCsv) }.isSuccess
                Toast
                  .makeText(
                    context,
                    if (saved) "表格已保存到下载" else "表格保存失败",
                    Toast.LENGTH_SHORT,
                  ).show()
              }
            },
            modifier = Modifier.size(34.dp),
          )
        }
      }
    }
  }
}

private val chatTableMinColumnWidth = 96.dp

/**
 * Every column starts at the readable floor; leftover width is then shared by
 * how much text each column carries. A table whose floors already exceed the
 * bubble keeps those widths and scrolls horizontally.
 */
private fun chatTableColumnWidths(
  rows: List<TableRenderRow>,
  maxCols: Int,
  availableWidth: Dp,
): List<Dp> {
  if (maxCols <= 0) return emptyList()
  val floor = chatTableMinColumnWidth.value
  val available = availableWidth.value
  if (floor * maxCols >= available) return List(maxCols) { floor.dp }
  val weights =
    (0 until maxCols).map { index ->
      val longest =
        rows.maxOfOrNull { row ->
          row.cells
            .getOrNull(index)
            ?.text
            ?.length ?: 0
        } ?: 0
      longest.coerceIn(4, 64).toFloat()
    }
  val totalWeight = weights.sum().takeIf { it > 0f } ?: maxCols.toFloat()
  val extra = available - floor * maxCols
  return weights.map { weight -> (floor + extra * weight / totalWeight).dp }
}

private fun chatTableMarkdown(
  rows: List<TableRenderRow>,
  maxCols: Int,
): String {
  val headerRows = rows.filter { it.isHeader }.ifEmpty { listOf(rows.first()) }
  val bodyRows = rows.drop(headerRows.size)
  return buildString {
    headerRows.forEach { append(chatTableMarkdownRow(it, maxCols)).append('\n') }
    append("| ").append(List(maxCols) { "---" }.joinToString(" | ")).append(" |\n")
    bodyRows.forEach { append(chatTableMarkdownRow(it, maxCols)).append('\n') }
  }.trimEnd()
}

private fun chatTableMarkdownRow(
  row: TableRenderRow,
  maxCols: Int,
): String =
  (0 until maxCols).joinToString(" | ", prefix = "| ", postfix = " |") { index ->
    row.cells
      .getOrNull(index)
      ?.text
      .orEmpty()
      .replace("\n", "<br>")
      .replace("|", "\\|")
  }

private fun chatTableCsv(
  rows: List<TableRenderRow>,
  maxCols: Int,
): String =
  buildString {
    // Excel needs the BOM to read UTF-8 Chinese correctly.
    append('\uFEFF')
    rows.forEach { row ->
      for (index in 0 until maxCols) {
        if (index > 0) append(',')
        append(
          chatTableCsvField(
            row.cells
              .getOrNull(index)
              ?.text
              .orEmpty(),
          ),
        )
      }
      append("\r\n")
    }
  }

private fun chatTableCsvField(value: String): String {
  val normalized = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
  return if (normalized.any { it == ',' || it == '"' }) {
    "\"" + normalized.replace("\"", "\"\"") + "\""
  } else {
    normalized
  }
}

private fun buildTableRows(
  table: TableBlock,
  inlineStyles: InlineStyles,
): List<TableRenderRow> {
  val rows = mutableListOf<TableRenderRow>()
  var child = table.firstChild
  while (child != null) {
    when (child) {
      is TableHead -> rows.addAll(readTableSection(child, isHeader = true, inlineStyles = inlineStyles))
      is TableBody -> rows.addAll(readTableSection(child, isHeader = false, inlineStyles = inlineStyles))
      is TableRow -> rows.add(readTableRow(child, isHeader = false, inlineStyles = inlineStyles))
    }
    child = child.next
  }
  return rows
}

private fun readTableSection(
  section: Node,
  isHeader: Boolean,
  inlineStyles: InlineStyles,
): List<TableRenderRow> {
  val rows = mutableListOf<TableRenderRow>()
  var row = section.firstChild
  while (row != null) {
    if (row is TableRow) {
      rows.add(readTableRow(row, isHeader = isHeader, inlineStyles = inlineStyles))
    }
    row = row.next
  }
  return rows
}

private fun readTableRow(
  row: TableRow,
  isHeader: Boolean,
  inlineStyles: InlineStyles,
): TableRenderRow {
  val cells = mutableListOf<AnnotatedString>()
  var cellNode = row.firstChild
  while (cellNode != null) {
    if (cellNode is TableCell) {
      cells.add(buildInlineMarkdown(cellNode.firstChild, inlineStyles))
    }
    cellNode = cellNode.next
  }
  return TableRenderRow(isHeader = isHeader, cells = cells)
}

private fun buildInlineMarkdown(
  start: Node?,
  inlineStyles: InlineStyles,
  endExclusive: Node? = null,
): AnnotatedString =
  buildAnnotatedString {
    appendInlineNode(
      node = start,
      endExclusive = endExclusive,
      inlineCodeBg = inlineStyles.inlineCodeBg,
      inlineCodeColor = inlineStyles.inlineCodeColor,
      linkColor = inlineStyles.linkColor,
    )
  }

private fun AnnotatedString.Builder.appendInlineNode(
  node: Node?,
  inlineCodeBg: Color,
  inlineCodeColor: Color,
  linkColor: Color,
  endExclusive: Node? = null,
) {
  var current = node
  while (current != null && current !== endExclusive) {
    when (current) {
      is MarkdownTextNode -> {
        append(current.literal)
      }

      is SoftLineBreak -> {
        append('\n')
      }

      is HardLineBreak -> {
        append('\n')
      }

      is Code -> {
        withStyle(
          SpanStyle(
            fontFamily = FontFamily.Monospace,
            background = inlineCodeBg,
            color = inlineCodeColor,
          ),
        ) {
          append(current.literal)
        }
      }

      is Emphasis -> {
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
          appendInlineNode(
            current.firstChild,
            inlineCodeBg = inlineCodeBg,
            inlineCodeColor = inlineCodeColor,
            linkColor = linkColor,
          )
        }
      }

      is StrongEmphasis -> {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
          appendInlineNode(
            current.firstChild,
            inlineCodeBg = inlineCodeBg,
            inlineCodeColor = inlineCodeColor,
            linkColor = linkColor,
          )
        }
      }

      is Strikethrough -> {
        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
          appendInlineNode(
            current.firstChild,
            inlineCodeBg = inlineCodeBg,
            inlineCodeColor = inlineCodeColor,
            linkColor = linkColor,
          )
        }
      }

      is Link -> {
        appendLinkNode(
          link = current,
          inlineCodeBg = inlineCodeBg,
          inlineCodeColor = inlineCodeColor,
          linkColor = linkColor,
        )
      }

      is MarkdownImage -> {
        val alt = buildPlainText(current.firstChild)
        if (alt.isNotBlank()) {
          append(alt)
        } else {
          append("image")
        }
      }

      is HtmlInline -> {
        if (!current.literal.isNullOrBlank()) {
          append(current.literal)
        }
      }

      else -> {
        appendInlineNode(
          current.firstChild,
          inlineCodeBg = inlineCodeBg,
          inlineCodeColor = inlineCodeColor,
          linkColor = linkColor,
        )
      }
    }
    current = current.next
  }
}

private fun AnnotatedString.Builder.appendLinkNode(
  link: Link,
  inlineCodeBg: Color,
  inlineCodeColor: Color,
  linkColor: Color,
) {
  val destination = link.destination?.trim().orEmpty()
  val linkStyle =
    SpanStyle(
      color = linkColor,
      textDecoration = TextDecoration.Underline,
    )
  if (destination.isEmpty() || !isSafeMarkdownLinkDestination(destination)) {
    // Drop unsafe schemes while preserving visible link text.
    appendInlineNode(
      link.firstChild,
      inlineCodeBg = inlineCodeBg,
      inlineCodeColor = inlineCodeColor,
      linkColor = linkColor,
    )
    return
  }

  withLink(LinkAnnotation.Url(url = destination, styles = TextLinkStyles(style = linkStyle))) {
    appendInlineNode(
      link.firstChild,
      inlineCodeBg = inlineCodeBg,
      inlineCodeColor = inlineCodeColor,
      linkColor = linkColor,
    )
  }
}

internal fun isSafeMarkdownLinkDestination(destination: String): Boolean {
  val scheme =
    runCatching { URI(destination).scheme?.lowercase(Locale.US) }
      .getOrNull()
      ?: return false
  // Chat markdown links are user/model supplied; keep navigation limited to
  // browser-safe web URLs instead of custom Android intents or file URLs.
  return scheme == "http" || scheme == "https"
}

/** Builds styled inline markdown for compact chat labels and preview text. */
internal fun buildChatInlineMarkdown(
  text: String,
  linkColor: Color = Color.Blue,
): AnnotatedString {
  val document = parseChatMarkdown(text)
  val paragraph = document.firstChild as? Paragraph ?: return AnnotatedString("")
  return buildInlineMarkdown(
    paragraph.firstChild,
    InlineStyles(
      inlineCodeBg = Color.Transparent,
      inlineCodeColor = Color.Unspecified,
      linkColor = linkColor,
      baseCallout = TextStyle.Default,
    ),
  )
}

internal fun parseChatMarkdown(text: String): Document = markdownParser.parse(text) as Document

internal sealed interface ChatMarkdownRenderBlock {
  data class CommonMark(
    val node: Node,
  ) : ChatMarkdownRenderBlock

  data class LiteralHtml(
    val source: String,
  ) : ChatMarkdownRenderBlock

  data class Disclosure(
    val summary: String?,
    val isExpanded: Boolean,
    val blocks: List<ChatMarkdownRenderBlock>,
  ) : ChatMarkdownRenderBlock
}

internal fun chatMarkdownDisclosureSummarySource(
  authoredSummary: String?,
  localizedDefault: () -> String,
): String = authoredSummary ?: localizedDefault()

internal fun parseChatMarkdownBlocks(text: String): List<ChatMarkdownRenderBlock> {
  val document = parseChatMarkdown(text)
  val tokenizer = DisclosureTokenizer()
  val tokens = mutableListOf<DisclosureToken>()
  var node = document.firstChild
  while (node != null) {
    val current = node
    if (current is HtmlBlock && tokenizer.shouldTokenize(current.literal.orEmpty())) {
      tokens += tokenizer.tokenize(current.literal.orEmpty())
    } else {
      tokens += DisclosureToken.Block(ChatMarkdownRenderBlock.CommonMark(current))
    }
    node = current.next
  }
  return foldDisclosureTokens(tokens)
}

private fun commonMarkBlocks(start: Node?): List<ChatMarkdownRenderBlock> {
  val blocks = mutableListOf<ChatMarkdownRenderBlock>()
  var node = start
  while (node != null) {
    blocks += ChatMarkdownRenderBlock.CommonMark(node)
    node = node.next
  }
  return blocks
}

private sealed interface DisclosureToken {
  data class Block(
    val block: ChatMarkdownRenderBlock,
  ) : DisclosureToken

  data class Open(
    val isExpanded: Boolean,
  ) : DisclosureToken

  data class Summary(
    val source: String,
  ) : DisclosureToken

  data object Close : DisclosureToken
}

private class DisclosureTokenizer {
  private data class BalanceFrame(
    val isStructural: Boolean,
    var hasSummary: Boolean = false,
  )

  private enum class TagKind {
    DETAILS_OPEN,
    DETAILS_OPEN_EXPANDED,
    DETAILS_CLOSE,
    SUMMARY_OPEN,
    SUMMARY_CLOSE,
    UNSUPPORTED_DETAILS_OPEN,
    UNSUPPORTED_DETAILS_CLOSE,
    UNSUPPORTED_SUMMARY,
  }

  private data class Tag(
    val range: IntRange,
    val raw: String,
    val kind: TagKind,
  )

  // Disclosure scanning pauses inside CommonMark raw HTML block types 1-5;
  // their contents stay literal until the matching terminator.
  private sealed interface RawHtmlContext {
    fun closes(line: String): Boolean

    data object Comment : RawHtmlContext {
      override fun closes(line: String): Boolean = line.contains("-->")
    }

    data object ProcessingInstruction : RawHtmlContext {
      override fun closes(line: String): Boolean = line.contains("?>")
    }

    data object Declaration : RawHtmlContext {
      override fun closes(line: String): Boolean = line.contains('>')
    }

    data object Cdata : RawHtmlContext {
      override fun closes(line: String): Boolean = line.contains("]]>")
    }

    data class Element(
      val tag: String,
    ) : RawHtmlContext {
      override fun closes(line: String): Boolean = line.lowercase(Locale.US).contains("</$tag>")
    }

    companion object {
      fun opening(line: String): RawHtmlContext? {
        val trimmed = line.trimStart()
        val lowercased = trimmed.lowercase(Locale.US)
        if (trimmed.startsWith("<!--")) return Comment
        if (trimmed.startsWith("<?")) return ProcessingInstruction
        if (trimmed.startsWith("<![CDATA[")) return Cdata
        if (trimmed.length > 2 && trimmed.startsWith("<!") && trimmed[2] in 'A'..'Z') return Declaration
        for (tag in listOf("pre", "script", "style", "textarea")) {
          val prefix = "<$tag"
          if (!lowercased.startsWith(prefix)) continue
          val boundary = lowercased.getOrNull(prefix.length)
          if (boundary == null || boundary.isWhitespace() || boundary == '>') return Element(tag)
        }
        return null
      }
    }
  }

  private val balanceStack = mutableListOf<BalanceFrame>()

  fun shouldTokenize(source: String): Boolean = balanceStack.isNotEmpty() || startsWithCandidateLine(source)

  fun tokenize(source: String): List<DisclosureToken> {
    val lines = source.split('\n')
    val tokens = mutableListOf<DisclosureToken>()
    val pendingSource = StringBuilder()
    var rawHtmlContext: RawHtmlContext? = null

    fun flushSource() {
      val markdown = pendingSource.toString()
      pendingSource.clear()
      if (markdown.isBlank()) return
      val document = parseChatMarkdown(markdown)
      var child = document.firstChild
      while (child != null) {
        tokens += DisclosureToken.Block(ChatMarkdownRenderBlock.CommonMark(child))
        child = child.next
      }
    }

    fun appendLiteral(raw: String) {
      flushSource()
      tokens += DisclosureToken.Block(ChatMarkdownRenderBlock.LiteralHtml(raw))
    }

    fun appendSourceLine(
      line: String,
      index: Int,
    ) {
      pendingSource.append(line)
      if (index < lines.lastIndex) pendingSource.append('\n')
    }

    lines.forEachIndexed { lineIndex, line ->
      rawHtmlContext?.let { context ->
        appendSourceLine(line, lineIndex)
        if (context.closes(line)) rawHtmlContext = null
        return@forEachIndexed
      }
      RawHtmlContext.opening(line)?.let { context ->
        appendSourceLine(line, lineIndex)
        if (!context.closes(line)) rawHtmlContext = context
        return@forEachIndexed
      }
      val tags = tags(line)
      if (tags == null) {
        appendSourceLine(line, lineIndex)
        return@forEachIndexed
      }

      var cursor = 0
      var index = 0
      while (index < tags.size) {
        val tag = tags[index]
        pendingSource.append(line, cursor, tag.range.first)
        when (tag.kind) {
          TagKind.DETAILS_OPEN,
          TagKind.DETAILS_OPEN_EXPANDED,
          -> {
            flushSource()
            val isStructural = balanceStack.size < CHAT_MARKDOWN_DISCLOSURE_MAX_DEPTH
            if (isStructural) {
              tokens += DisclosureToken.Open(tag.kind == TagKind.DETAILS_OPEN_EXPANDED)
            } else {
              appendLiteral(tag.raw)
            }
            balanceStack += BalanceFrame(isStructural = isStructural)
          }

          TagKind.UNSUPPORTED_DETAILS_OPEN -> {
            appendLiteral(tag.raw)
            balanceStack += BalanceFrame(isStructural = false)
          }

          TagKind.DETAILS_CLOSE,
          TagKind.UNSUPPORTED_DETAILS_CLOSE,
          -> {
            val frame = balanceStack.removeLastOrNull()
            if (frame == null) {
              appendLiteral(tag.raw)
            } else {
              flushSource()
              if (frame.isStructural && tag.kind == TagKind.DETAILS_CLOSE) {
                tokens += DisclosureToken.Close
              } else {
                appendLiteral(tag.raw)
              }
            }
          }

          TagKind.SUMMARY_OPEN -> {
            // The web block rule also pairs summary tags within one line;
            // multiline summaries deliberately remain literal on every surface.
            // Reference definitions resolve in bodies, not standalone summaries;
            // keeping fragments isolated avoids cross-document splicing.
            val closeIndex = ((index + 1) until tags.size).firstOrNull { tags[it].kind == TagKind.SUMMARY_CLOSE }
            val frame = balanceStack.lastOrNull()
            if (closeIndex != null && frame?.isStructural == true && !frame.hasSummary) {
              flushSource()
              val close = tags[closeIndex]
              val summary = line.substring(tag.range.last + 1, close.range.first)
              if (summary.isNotBlank()) tokens += DisclosureToken.Summary(summary)
              frame.hasSummary = true
              cursor = close.range.last + 1
              index = closeIndex + 1
              continue
            }
            appendLiteral(tag.raw)
          }

          TagKind.SUMMARY_CLOSE,
          TagKind.UNSUPPORTED_SUMMARY,
          -> {
            appendLiteral(tag.raw)
          }
        }
        cursor = tag.range.last + 1
        index += 1
      }
      pendingSource.append(line, cursor, line.length)
      if (lineIndex < lines.lastIndex) pendingSource.append('\n')
    }

    flushSource()
    return tokens
  }

  companion object {
    private val candidateLineRegex = Regex("^ {0,3}</?(?:details|summary)(?=[\\s>])", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("</?(?:details|summary)(?=[\\s>])[^>]*>", RegexOption.IGNORE_CASE)

    fun startsWithCandidateLine(source: String): Boolean = source.lineSequence().firstOrNull { it.isNotBlank() }?.let { tags(it) != null } ?: false

    private fun tags(line: String): List<Tag>? {
      if (!candidateLineRegex.containsMatchIn(line)) return null
      val codeRanges = inlineCodeRanges(line)
      val tags =
        tagRegex
          .findAll(line)
          .mapNotNull { match ->
            if (isEscaped(line, match.range.first) || codeRanges.any { match.range.first in it }) {
              null
            } else {
              Tag(range = match.range, raw = match.value, kind = kind(match.value))
            }
          }.toList()
      return tags.ifEmpty { null }
    }

    private fun kind(raw: String): TagKind =
      when (raw.lowercase(Locale.US)) {
        "<details>" -> {
          TagKind.DETAILS_OPEN
        }

        "<details open>" -> {
          TagKind.DETAILS_OPEN_EXPANDED
        }

        "</details>" -> {
          TagKind.DETAILS_CLOSE
        }

        "<summary>" -> {
          TagKind.SUMMARY_OPEN
        }

        "</summary>" -> {
          TagKind.SUMMARY_CLOSE
        }

        else -> {
          val lower = raw.lowercase(Locale.US)
          when {
            lower.startsWith("</details") -> TagKind.UNSUPPORTED_DETAILS_CLOSE
            lower.startsWith("<details") -> TagKind.UNSUPPORTED_DETAILS_OPEN
            else -> TagKind.UNSUPPORTED_SUMMARY
          }
        }
      }

    private fun isEscaped(
      line: String,
      index: Int,
    ): Boolean {
      var cursor = index - 1
      var count = 0
      while (cursor >= 0 && line[cursor] == '\\') {
        count += 1
        cursor -= 1
      }
      return count % 2 == 1
    }

    private fun inlineCodeRanges(line: String): List<IntRange> {
      val ranges = mutableListOf<IntRange>()
      var cursor = 0
      while (cursor < line.length) {
        if (line[cursor] != '`') {
          cursor += 1
          continue
        }
        val openerStart = cursor
        while (cursor < line.length && line[cursor] == '`') cursor += 1
        val runLength = cursor - openerStart
        var search = cursor
        var closeEnd = -1
        while (search < line.length) {
          if (line[search] != '`') {
            search += 1
            continue
          }
          val closeStart = search
          while (search < line.length && line[search] == '`') search += 1
          if (search - closeStart == runLength) {
            closeEnd = search
            break
          }
        }
        if (closeEnd >= 0) {
          ranges += openerStart until closeEnd
          cursor = closeEnd
        }
      }
      return ranges
    }
  }
}

private fun foldDisclosureTokens(tokens: List<DisclosureToken>): List<ChatMarkdownRenderBlock> {
  data class Frame(
    var summary: String? = null,
    val isExpanded: Boolean,
    val blocks: MutableList<ChatMarkdownRenderBlock> = mutableListOf(),
  )

  val result = mutableListOf<ChatMarkdownRenderBlock>()
  val stack = mutableListOf<Frame>()

  fun append(block: ChatMarkdownRenderBlock) {
    stack.lastOrNull()?.blocks?.add(block) ?: result.add(block)
  }

  fun closeTopFrame() {
    val frame = stack.removeLastOrNull() ?: return
    append(
      ChatMarkdownRenderBlock.Disclosure(
        summary = frame.summary,
        isExpanded = frame.isExpanded,
        blocks = frame.blocks,
      ),
    )
  }

  tokens.forEach { token ->
    when (token) {
      is DisclosureToken.Block -> append(token.block)
      is DisclosureToken.Open -> stack += Frame(isExpanded = token.isExpanded)
      is DisclosureToken.Summary -> stack.lastOrNull()?.summary = token.source
      DisclosureToken.Close -> closeTopFrame()
    }
  }

  // Streaming commonly ends before the closing tag; fold every open frame at
  // EOF so the partial body stays inside a stable expandable section.
  while (stack.isNotEmpty()) closeTopFrame()
  return result
}

private fun buildPlainText(start: Node?): String {
  val sb = StringBuilder()
  var node = start
  while (node != null) {
    when (node) {
      is MarkdownTextNode -> sb.append(node.literal)
      is SoftLineBreak, is HardLineBreak -> sb.append('\n')
      else -> sb.append(buildPlainText(node.firstChild))
    }
    node = node.next
  }
  return sb.toString()
}

private fun standaloneDataImage(paragraph: Paragraph): ParsedDataImage? {
  val only = paragraph.firstChild as? MarkdownImage ?: return null
  if (only.next != null) return null
  return parseDataImageDestination(only.destination)
}

/** Parses a data:image Markdown destination when it is safe to render inline. */
internal fun parseDataImageDestination(destination: String?): ParsedDataImage? {
  val raw = destination?.trim().orEmpty()
  if (raw.isEmpty()) return null
  // Bound the full URI before regex parsing so pasted data images cannot allocate huge match buffers.
  if (raw.length > CHAT_IMAGE_MAX_BASE64_CHARS + DATA_IMAGE_HEADER_MAX_CHARS) return null
  val match = dataImageRegex.matchEntire(raw) ?: return null
  val subtype =
    match.groupValues
      .getOrNull(1)
      ?.trim()
      ?.ifEmpty { "png" } ?: "png"
  val base64 =
    match.groupValues
      .getOrNull(2)
      ?.replace("\n", "")
      ?.replace("\r", "")
      ?.trim()
      .orEmpty()
  if (base64.isEmpty()) return null
  if (base64.length > CHAT_IMAGE_MAX_BASE64_CHARS) return null
  return ParsedDataImage(mimeType = "image/$subtype", base64 = base64)
}

private fun headingStyle(
  level: Int,
  baseCallout: TextStyle,
): TextStyle =
  when (level.coerceIn(1, 6)) {
    // MiSans Bold is heavier than PingFang Bold — use SemiBold for large headings
    // to match Apple's perceived weight. H3+ keep Bold since they're small enough.
    1 -> baseCallout.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp)

    2 -> baseCallout.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)

    3 -> baseCallout.copy(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)

    4 -> baseCallout.copy(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)

    5 -> baseCallout.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)

    else -> baseCallout.copy(fontWeight = FontWeight.SemiBold)
  }

private data class InlineStyles(
  val inlineCodeBg: Color,
  val inlineCodeColor: Color,
  val linkColor: Color,
  val baseCallout: TextStyle,
)

private data class TableRenderRow(
  val isHeader: Boolean,
  val cells: List<AnnotatedString>,
)

/**
 * Parsed bounded data-image payload for chat markdown rendering.
 */
internal data class ParsedDataImage(
  val mimeType: String,
  val base64: String,
)

@Composable
private fun InlineBase64Image(
  base64: String,
  mimeType: String?,
) {
  val imageState = rememberBase64ImageState(base64)
  val image = imageState.image

  if (image != null) {
    val anchor = rememberChatReaderAnchor(base64)
    Image(
      bitmap = image,
      contentDescription = mimeType ?: nativeString("Image"),
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxWidth().then(anchor?.modifier ?: Modifier),
    )
  } else if (imageState.failed) {
    Text(
      text = nativeString("Image unavailable"),
      modifier = Modifier.padding(vertical = 2.dp),
      style = ClawTheme.type.caption,
      color = ClawTheme.colors.textMuted,
    )
  }
}
