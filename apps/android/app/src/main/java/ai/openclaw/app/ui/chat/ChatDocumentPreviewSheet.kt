package ai.openclaw.app.ui.chat

import ai.openclaw.app.GatewayAssistantMedia
import ai.openclaw.app.MainViewModel
import ai.openclaw.app.ui.design.ClawEmptyState
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawTheme
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/** One document opened from a `MEDIA:` card or a gateway attachment part. */
internal data class ChatDocumentPreviewTarget(
  val sourcePath: String,
  val displayName: String,
  /** Gateway-served URL when the reply carried a structured attachment part. */
  val url: String? = null,
) {
  val extension: String
    get() = displayName.substringAfterLast('.', "").lowercase(Locale.US)
}

/** What the viewer script should do with the bytes. */
internal enum class DocumentPreviewFormat(
  val jsName: String,
) {
  Markdown("md"),
  Text("text"),
  Csv("csv"),
  Docx("docx"),
  Xlsx("xlsx"),
  Pptx("pptx"),
  Pdf("pdf"),
  Unsupported(""),
}

internal fun documentPreviewFormat(extension: String): DocumentPreviewFormat =
  when (extension.lowercase(Locale.US)) {
    "md", "markdown" -> DocumentPreviewFormat.Markdown
    "txt", "log", "json", "xml", "yaml", "yml", "toml", "ini", "conf", "properties",
    "kt", "kts", "java", "js", "mjs", "cjs", "ts", "tsx", "jsx", "py", "rb", "go", "rs",
    "c", "h", "cpp", "hpp", "cs", "swift", "sh", "bash", "zsh", "ps1", "sql", "html", "css",
    -> DocumentPreviewFormat.Text
    "csv", "tsv" -> DocumentPreviewFormat.Csv
    "docx" -> DocumentPreviewFormat.Docx
    "xlsx" -> DocumentPreviewFormat.Xlsx
    "pptx" -> DocumentPreviewFormat.Pptx
    "pdf" -> DocumentPreviewFormat.Pdf
    else -> DocumentPreviewFormat.Unsupported
  }

private sealed interface PreviewLoadState {
  data object Loading : PreviewLoadState

  data class Ready(
    val media: GatewayAssistantMedia,
  ) : PreviewLoadState

  data class Failed(
    val message: String,
  ) : PreviewLoadState
}

private const val PREVIEW_SHEET_HEIGHT = 0.92f
private val PreviewSheetHeaderHeight = 62.dp
private const val MAX_PDF_PAGES = 30

/**
 * Bottom-sheet document viewer. Chrome matches the update sheet: slide-up
 * surface, grab handle and glass back/share discs. Pages stack in one scroll;
 * the top wash fades in once the document scrolls under the title.
 */
@Composable
internal fun ChatDocumentPreviewSheet(
  target: ChatDocumentPreviewTarget,
  viewModel: MainViewModel,
  agentId: String,
  sessionKey: String?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val scope = rememberCoroutineScope()
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  val format = remember(target.displayName) { documentPreviewFormat(target.extension) }

  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { visible = true }
  // A WebView cannot ride the slide-in animation: its surface flashes while
  // the window is being transformed. Mount it only after the sheet settles,
  // and unmount it before the slide-out starts.
  var webViewMounted by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(360)
    webViewMounted = true
  }
  var state by remember(target.sourcePath, target.url) { mutableStateOf<PreviewLoadState>(PreviewLoadState.Loading) }
  var pdfPages by remember(target.sourcePath, target.url) { mutableStateOf(List(0) { "" }) }
  var scrolled by remember { mutableStateOf(false) }

  LaunchedEffect(target.sourcePath, target.url) {
    if (format == DocumentPreviewFormat.Unsupported) {
      state = PreviewLoadState.Failed("暂不支持预览这种格式，可以点右上角分享后用其他应用打开。")
      return@LaunchedEffect
    }
    state =
      try {
        val media =
          target.url
            ?.let { url -> viewModel.fetchAssistantMediaUrl(url, target.displayName) }
            ?: viewModel.fetchAssistantMedia(target.sourcePath, agentId, sessionKey)
        if (format == DocumentPreviewFormat.Pdf) {
          pdfPages = renderPdfPages(context, media.bytes)
        }
        PreviewLoadState.Ready(media)
      } catch (err: Exception) {
        PreviewLoadState.Failed(err.message?.takeIf(String::isNotBlank) ?: "文件读取失败。")
      }
  }

  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (scrolled) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "documentPreviewChrome",
    )
  val scrimInteraction = remember { MutableInteractionSource() }
  val closeSheet: () -> Unit = {
    visible = false
    scope.launch {
      delay(240)
      onDismiss()
    }
  }
  BackHandler(onBack = closeSheet)

  val ready = state as? PreviewLoadState.Ready
  val share: () -> Unit = {
    ready?.let { shareDocumentBytes(context, it.media, target.displayName) }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visible = visible,
      enter = fadeIn(animationSpec = tween(200)),
      exit = fadeOut(animationSpec = tween(160)),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (dark) 0.5f else 0.3f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = {}),
      )
    }
    AnimatedVisibility(
      visible = visible,
      modifier = Modifier.align(Alignment.BottomCenter),
      enter =
        slideInVertically(
          initialOffsetY = { height -> height },
          animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { height -> height },
          animationSpec = tween(durationMillis = 230, easing = FastOutLinearInEasing),
        ),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .fillMaxHeight(PREVIEW_SHEET_HEIGHT)
            .clip(sheetShape)
            .background(colors.canvas),
      ) {
        // Page layer. The top-bar blur lives inside the WebView itself (a fixed
        // backdrop-filter band), so nothing here has to be captured and the
        // WebView can stay on the hardware renderer.
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(colors.canvas),
        ) {
          when (val current = state) {
            is PreviewLoadState.Loading -> {
              Column(
                modifier = Modifier.fillMaxSize().padding(top = PreviewSheetHeaderHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                CircularProgressIndicator(color = colors.textMuted, strokeWidth = 2.dp)
                Text(
                  text = "正在载入…",
                  style = ClawTheme.type.caption,
                  color = colors.textMuted,
                  modifier = Modifier.padding(top = 10.dp),
                )
              }
            }

            is PreviewLoadState.Failed -> {
              Box(
                modifier = Modifier.fillMaxSize().padding(top = PreviewSheetHeaderHeight + 12.dp, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.Center,
              ) {
                ClawEmptyState(title = "无法预览", body = current.message)
              }
            }

            is PreviewLoadState.Ready -> {
              if (webViewMounted && visible) {
                DocumentPreviewWebView(
                  media = current.media,
                  format = format.jsName,
                  theme = documentPreviewTheme(dark),
                  pdfPages = pdfPages,
                  backgroundColor = colors.canvas.toArgb(),
                  modifier =
                    Modifier
                      .fillMaxSize()
                      .padding(bottom = navBarBottom + 6.dp),
                  onScrolled = { scrolled = it },
                )
              } else if (visible) {
                Column(
                  modifier = Modifier.fillMaxSize().padding(top = PreviewSheetHeaderHeight),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                ) {
                  CircularProgressIndicator(color = colors.textMuted, strokeWidth = 2.dp)
                }
              }
            }
          }
        }

        // Progressive wash behind the floating header: clear while the document
        // rests at the top, canvas colour once it scrolls under the title. Plain
        // gradient, no blur — sampling the WebView surface behind it is what
        // cost frames on real devices.
        Box(
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(PreviewSheetHeaderHeight + 30.dp)
              .background(
                Brush.verticalGradient(
                  0f to colors.canvas.copy(alpha = chromeAlpha),
                  0.55f to colors.canvas.copy(alpha = chromeAlpha * 0.92f),
                  1f to colors.canvas.copy(alpha = 0f),
                ),
              ),
        )

        Box(
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(PreviewSheetHeaderHeight),
        ) {
          Box(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .width(36.dp)
                  .height(4.dp)
                  .clip(RoundedCornerShape(percent = 50))
                  .background(colors.borderStrong),
            )
          }
          ClawGlassTopBarButton(
            contentDescription = "关闭",
            chromeAlpha = chromeAlpha,
            backdrop = null,
            pressFeedback = true,
            onClick = closeSheet,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 8.dp, start = 12.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
              tint = colors.text,
            )
          }
          ClawGlassTopBarButton(
            contentDescription = "分享文件",
            chromeAlpha = chromeAlpha,
            backdrop = null,
            enabled = ready != null,
            pressFeedback = true,
            onClick = share,
            modifier =
              Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 12.dp)
                .graphicsLayer { alpha = if (ready == null) 0.35f else 1f },
          ) {
            Icon(
              imageVector = Icons.Default.Share,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
              tint = colors.text,
            )
          }
          PreviewFileTitle(
            name = target.displayName,
            extension = target.extension,
            modifier = Modifier.align(Alignment.Center).padding(top = 8.dp).padding(horizontal = 68.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun PreviewFileTitle(
  name: String,
  extension: String,
  modifier: Modifier = Modifier,
) {
  val base = if (extension.isEmpty()) name else name.removeSuffix(".$extension").ifEmpty { name }
  val title =
    buildAnnotatedString {
      append(base)
      if (extension.isNotEmpty()) {
        withStyle(SpanStyle(color = ClawTheme.colors.textMuted)) {
          append(".")
          append(extension)
        }
      }
    }
  Text(
    text = title,
    style = ClawTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
    color = ClawTheme.colors.text,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    textAlign = TextAlign.Center,
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
private fun documentPreviewTheme(dark: Boolean): DocumentPreviewTheme {
  val colors = ClawTheme.colors
  fun css(color: Color): String = String.format("#%06X", color.toArgb() and 0xFFFFFF)
  return DocumentPreviewTheme(
    dark = dark,
    canvas = css(colors.canvas),
    text = css(colors.text),
    muted = css(colors.textMuted),
    subtle = css(colors.textSubtle),
    surface = css(colors.surface),
    border = css(colors.border),
    accent = css(colors.primary),
  )
}

/** Renders every PDF page to a JPEG so the WebView owns scroll and pinch zoom. */
private suspend fun renderPdfPages(
  context: Context,
  bytes: ByteArray,
): List<String> =
  withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "document-previews")
    dir.mkdirs()
    val file = File(dir, "preview-${UUID.randomUUID()}.pdf")
    try {
      file.writeBytes(bytes)
      ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
          (0 until renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)).map { index ->
            renderer.openPage(index).use { page ->
              val width = 1440
              val height = (page.height.toFloat() * width / page.width).roundToInt().coerceAtLeast(1)
              val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
              bitmap.eraseColor(AndroidColor.WHITE)
              page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              val output = ByteArrayOutputStream()
              bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
              bitmap.recycle()
              Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            }
          }
        }
      }
    } finally {
      file.delete()
    }
  }


/** Writes the bytes to cache and hands them to the system share sheet. */
private fun shareDocumentBytes(
  context: Context,
  media: GatewayAssistantMedia,
  displayName: String,
) {
  val directory = File(context.cacheDir, "document-previews/${UUID.randomUUID()}")
  try {
    directory.mkdirs()
    val safeName = displayName.substringAfterLast('/').substringAfterLast('\\').ifEmpty { "file" }
    val target = File(directory, safeName)
    target.writeBytes(media.bytes)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
    val send =
      Intent(Intent.ACTION_SEND).apply {
        type = media.mimeType?.takeIf(String::isNotBlank) ?: "application/octet-stream"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(send, safeName))
  } catch (_: Exception) {
    runCatching { directory.deleteRecursively() }
  }
}
