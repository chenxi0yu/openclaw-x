package ai.openclaw.app.ui

import ai.openclaw.app.ui.chat.ChatMarkdown
import ai.openclaw.app.ui.chat.chainRevealBlur
import ai.openclaw.app.ui.design.ClawTopBarBackIcon
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.clawBackdropTopBar
import ai.openclaw.app.ui.design.clawLiquidButton
import ai.openclaw.app.ui.design.rememberClawBackdrop
import ai.openclaw.app.ui.design.rememberClawHaptics
import ai.openclaw.app.update.AppUpdateDownloader
import ai.openclaw.app.update.AppUpdateRelease
import ai.openclaw.app.update.formatUpdateSize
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The sheet takes three quarters of the window, like the reference picker. */
private const val UPDATE_SHEET_HEIGHT = 0.75f

/** Handle strip plus the title row inside the sheet. */
private val UpdateSheetHeaderHeight = 62.dp

/**
 * 发现新版本时的更新抽屉：约四分之三屏的底部卡片，顶部圆角与抓手，左上玻璃返回钮，
 * 标题居中常驻。中部是版本卡片和发行说明（Markdown 排版），底部是主题色玻璃下载按钮。
 *
 * 下载由应用自己完成，进度就地显示，完成后直接交给系统安装器——不再经过系统下载器。
 */
@Composable
internal fun AppUpdateSheet(
  release: AppUpdateRelease,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val uriHandler = LocalUriHandler.current
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val scope = rememberCoroutineScope()
  val haptics = rememberClawHaptics()
  // One downloader per presented sheet; dismissing the sheet abandons its package.
  val downloader = remember { AppUpdateDownloader(context) }
  DisposableEffect(downloader) { onDispose { downloader.cancel() } }
  val download = downloader.state

  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { visible = true }
  var contentShown by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    // The face arrives after the surface has settled, blurred into place.
    delay(150)
    contentShown = true
  }
  val contentAlpha by
    animateFloatAsState(
      targetValue = if (contentShown) 1f else 0f,
      animationSpec = tween(durationMillis = 260),
      label = "updateSheetContent",
    )

  var installBlocked by remember { mutableStateOf(false) }
  var sizeBytes by remember { mutableStateOf<Long?>(null) }
  val downloadUrl = release.downloadUrl
  LaunchedEffect(downloadUrl) {
    if (downloadUrl != null) sizeBytes = downloader.probeSize(downloadUrl)
  }
  // The package is complete: hand it straight to the installer.
  LaunchedEffect(download.apk) {
    val apk = download.apk ?: return@LaunchedEffect
    installBlocked = !downloader.canInstallPackages()
    if (!installBlocked) downloader.install(apk)
  }

  // Granting "install unknown apps" happens in system settings; retry as soon
  // as the sheet is back in front instead of asking for the tap twice.
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  DisposableEffect(lifecycle, installBlocked) {
    val observer =
      LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME && installBlocked && downloader.canInstallPackages()) {
          installBlocked = false
          download.apk?.let(downloader::install)
        }
      }
    lifecycle.addObserver(observer)
    onDispose { lifecycle.removeObserver(observer) }
  }

  val scrollState = rememberScrollState()
  val chromeThreshold = with(LocalDensity.current) { 8.dp.toPx() }
  val chromeShown by remember(scrollState, chromeThreshold) { derivedStateOf { scrollState.value > chromeThreshold } }
  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (chromeShown) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "updateSheetChrome",
    )
  val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val backdrop = rememberClawBackdrop()
  val scrimInteraction = remember { MutableInteractionSource() }
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

  // Once the package is downloading the sheet owns the screen: neither the back
  // control nor system back may abandon it, so the run always ends in an install.
  val downloadLocked = download.running
  val closeSheet: () -> Unit = {
    if (!downloadLocked) {
      visible = false
      scope.launch {
        delay(240)
        onDismiss()
      }
    }
  }
  BackHandler(onBack = closeSheet)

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
            // Modal: taps must not reach the shell behind the drawer.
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
            .fillMaxHeight(UPDATE_SHEET_HEIGHT),
      ) {
        // Page layer: the header bar samples this, and the face fades in blurred.
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .clip(sheetShape)
              .layerBackdrop(backdrop)
              .background(
                Brush.verticalGradient(
                  0f to colors.canvas,
                  0.74f to colors.canvas,
                  1f to colors.primary.copy(alpha = if (dark) 0.16f else 0.08f),
                ),
              ),
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .graphicsLayer { alpha = contentAlpha }
                .chainRevealBlur(contentAlpha)
                .padding(bottom = 96.dp + navBarBottom),
          ) {
            Spacer(modifier = Modifier.height(UpdateSheetHeaderHeight + 14.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "OpenClaw",
                style =
                  ClawTheme.type.title.copy(
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                  ),
                color = colors.text,
              )
              Text(
                text = " X",
                style =
                  ClawTheme.type.title.copy(
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                  ),
                color = colors.primary,
              )
            }
            val versionLine =
              buildString {
                append(release.version)
                sizeBytes?.let { append("  |  ").append(formatUpdateSize(it)) }
              }
            Text(
              text = versionLine,
              style = ClawTheme.type.body.copy(fontSize = 15.sp),
              color = colors.textMuted,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 24.dp, end = 24.dp),
            )
            Spacer(modifier = Modifier.height(22.dp))
            NotesCard(notes = release.notes, dark = dark)
          }
        }

        // Progressive top bar scoped to the sheet: content slides underneath it,
        // and the back disc only turns opaque once that can happen.
        Box(
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(UpdateSheetHeaderHeight)
              .clip(sheetShape)
              .clawBackdropTopBar(backdrop),
        )
        // Header controls stay outside the rounded sheet clip so the glass disc
        // keeps its full drop shadow instead of having it cut off at the corner.
        Box(
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(UpdateSheetHeaderHeight),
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
            backdrop = backdrop,
            enabled = !downloadLocked,
            onClick = closeSheet,
            modifier =
              Modifier
                .align(Alignment.TopStart)
                .padding(top = 12.dp, start = 12.dp)
                .graphicsLayer { alpha = if (downloadLocked) 0.35f else 1f },
          ) {
            ClawTopBarBackIcon(tint = colors.text)
          }
        }

        Box(
          modifier =
            Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  0f to Color.Transparent,
                  0.42f to colors.canvas.copy(alpha = 0.92f),
                  1f to colors.canvas,
                ),
              )
              .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = navBarBottom + 14.dp),
        ) {
          UpdateSheetAction(
            backdrop = backdrop,
            downloadUrl = downloadUrl,
            running = download.running,
            progress = download.progress,
            failure = download.failure,
            installed = download.apk != null,
            installBlocked = installBlocked,
            onDownload = {
              haptics.tap()
              val url = downloadUrl
              if (url == null) {
                runCatching { uriHandler.openUri(release.pageUrl) }
              } else {
                downloader.download(release)
              }
            },
            onRetry = { downloader.download(release) },
            onInstallAgain = { download.apk?.let(downloader::install) },
            onOpenInstallSettings = downloader::openInstallSettings,
          )
        }
      }
    }
  }
}

/** Release notes card; keeps the same Markdown renderer as chat. */
@Composable
private fun NotesCard(
  notes: String,
  dark: Boolean,
) {
  val colors = ClawTheme.colors
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(if (dark) colors.surfaceRaised else colors.surface)
        .padding(horizontal = 16.dp, vertical = 16.dp),
  ) {
    Text(
      text = "更新内容",
      style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
      color = colors.text,
      modifier = Modifier.padding(bottom = 8.dp),
    )
    if (notes.isNotBlank()) {
      SelectionContainer {
        ChatMarkdown(text = notes, textColor = colors.text)
      }
    } else {
      Text(
        text = "这条 Release 没有填写更新说明。",
        style = ClawTheme.type.caption,
        color = colors.textMuted,
      )
    }
  }
}

@Composable
private fun UpdateSheetAction(
  backdrop: Backdrop,
  downloadUrl: String?,
  running: Boolean,
  progress: Float,
  failure: String?,
  installed: Boolean,
  installBlocked: Boolean,
  onDownload: () -> Unit,
  onRetry: () -> Unit,
  onInstallAgain: () -> Unit,
  onOpenInstallSettings: () -> Unit,
) {
  val colors = ClawTheme.colors
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    when {
      running -> DownloadProgressBar(progress = progress, backdrop = backdrop)
      installBlocked -> {
        Text(
          text = "安装需要允许「安装未知应用」，安装包已经留在本地。",
          style = ClawTheme.type.caption,
          color = colors.warning,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )
        GlassActionPill(text = "去设置允许安装", backdrop = backdrop, onClick = onOpenInstallSettings)
      }
      installed -> {
        Text(
          text = "安装包已就绪，系统安装器没有打开的话可以再试一次。",
          style = ClawTheme.type.caption,
          color = colors.textMuted,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )
        GlassActionPill(text = "重新安装", backdrop = backdrop, onClick = onInstallAgain)
      }
      else -> {
        failure?.let { message ->
          Text(
            text = "下载失败：$message",
            style = ClawTheme.type.caption,
            color = colors.danger,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
          )
        }
        val label =
          when {
            failure != null -> "重试下载"
            downloadUrl == null -> "打开发布页"
            else -> "下载更新"
          }
        GlassActionPill(
          text = label,
          backdrop = backdrop,
          onClick = if (failure != null && downloadUrl != null) onRetry else onDownload,
        )
      }
    }
  }
}

/**
 * Primary action as colored glass: the theme color at partial alpha over the
 * blurred sheet content, with the liquid button's lens bending its edges.
 */
@Composable
private fun GlassActionPill(
  text: String,
  backdrop: Backdrop,
  onClick: () -> Unit,
) {
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(52.dp)
        .clip(RoundedCornerShape(percent = 50))
        .clawLiquidButton(
          backdrop = backdrop,
          surface = colors.surfaceRaised,
          dark = dark,
        ).clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = ClawTheme.type.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
      color = colors.text,
    )
  }
}

/**
 * Download progress on the same glass as the action pill: the track is the
 * neutral glass and the filled part is the theme color at partial alpha, so the
 * readout keeps the button's material instead of flipping to a flat slider.
 */
@Composable
private fun DownloadProgressBar(
  progress: Float,
  backdrop: Backdrop,
) {
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val fraction = progress.coerceIn(0f, 1f)
  val shape = RoundedCornerShape(percent = 50)
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(52.dp)
        .clip(shape)
        .clawLiquidButton(
          backdrop = backdrop,
          surface = colors.surfaceRaised,
          dark = dark,
        ),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth(fraction)
          .height(52.dp)
          .background(colors.primary.copy(alpha = if (dark) 0.42f else 0.30f)),
    )
    Text(
      text = "已下载 ${(fraction * 100).toInt()}%",
      style = ClawTheme.type.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
      color = colors.text,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().align(Alignment.Center),
    )
  }
}
