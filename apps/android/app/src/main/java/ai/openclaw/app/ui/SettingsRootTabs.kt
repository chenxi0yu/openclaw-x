package ai.openclaw.app.ui

import ai.openclaw.app.MainViewModel
import ai.openclaw.app.NodeRuntime
import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.ui.design.ClawTopBarBackIcon
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawSlidingTabs
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.ClawTopBarButtonTopInset
import ai.openclaw.app.ui.design.ClawTopBarContentHeight
import ai.openclaw.app.ui.design.ClawTopBarMenuIcon
import ai.openclaw.app.ui.design.clawBackdropTopBar
import ai.openclaw.app.ui.design.clawTopBarLargeTitleStyle
import ai.openclaw.app.ui.design.clawTopBarMetrics
import ai.openclaw.app.ui.design.clawTopBarTitleStyle
import ai.openclaw.app.ui.design.rememberClawBackdrop
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlin.math.roundToInt

/** Top-level pages of the Settings tab: native settings and Control UI settings. */
internal enum class SettingsRootTab(
  val label: String,
) {
  Nodes("节点"),
  Gateway("网关"),
}

/** Gap between the large title and the tab capsule. */
private val LandingTitleCapsuleGap = 14.dp

/** Gap between the tab capsule and the page content. */
private val LandingCapsuleContentGap = 14.dp

/** Tab capsule height (matches ClawSlidingTabs default). */
private val LandingCapsuleHeight = 42.dp

/** Docked capsule offset below the top bar once the header collapses. */
private val DockedCapsuleTopInset = 4.dp

/** Extra height the top chrome blur covers below the top bar for the docked capsule. */
private val DockedCapsuleBlurExtent = 46.dp

/**
 * Settings landing root: one shared native header (large title + tab capsule)
 * serves both tabs. The title and capsule ride up with the page scroll, the
 * title fades into the centered top-bar title, and the capsule docks under the
 * top bar and stays pinned while the page keeps scrolling beneath it. The Nodes
 * list blurs natively; the gateway WebView paints the same progressive blur
 * strip in CSS because native backdrop sampling cannot capture WebView pixels.
 */
@Composable
internal fun SettingsRootTabsScreen(
  viewModel: MainViewModel,
  selectedTab: SettingsRootTab,
  onSelectTab: (SettingsRootTab) -> Unit,
  gatewayDetailPath: String?,
  gatewayDetailTitle: String?,
  onOpenGatewayDetail: (String, String) -> Unit,
  onCloseGatewayDetail: () -> Unit,
  showSidebarButton: Boolean,
  onOpenSidebar: () -> Unit,
  onRouteChange: (SettingsRoute) -> Unit,
  onOpenCommand: () -> Unit,
  listState: LazyListState,
) {
  val colors = ClawTheme.colors
  val context = LocalContext.current
  val density = LocalDensity.current
  val controlPage by viewModel.gatewayControlPage.collectAsState()
  val isConnected by viewModel.isConnected.collectAsState()
  val skinCss = remember(context) { loadControlUiMiuixSkinCss(context) }

  val backdrop = rememberClawBackdrop()
  val metrics = clawTopBarMetrics()
  val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topBarHeight = statusBarHeight + ClawTopBarContentHeight
  val landingTitleHeight = metrics.largeTitleLineHeightDp
  val landingHeaderBlockHeight = landingTitleHeight + LandingTitleCapsuleGap + LandingCapsuleHeight
  val landingContentTop = topBarHeight + landingHeaderBlockHeight + LandingCapsuleContentGap
  val capsuleRestTop = landingTitleHeight + LandingTitleCapsuleGap
  // CSS pixels inside the WebView map to density-independent pixels, not physical pixels.
  val bottomInsetPx =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value.roundToInt()
  val topBarInsetPx = topBarHeight.value.roundToInt()
  val landingTopInsetPx = landingContentTop.value.roundToInt()
  val chromeBlurHeightPx = (topBarHeight + DockedCapsuleBlurExtent).value.roundToInt()
  val landingHeaderBlockPx = with(density) { landingHeaderBlockHeight.toPx() }
  val capsuleDockTravelPx = with(density) { (capsuleRestTop - DockedCapsuleTopInset).toPx() }
  val collapsePx = with(density) { 54.dp.toPx() }
  val chromeOffsetThreshold = with(density) { 8.dp.toPx() }

  val nodesScrollOffsetPx by
    remember(listState) {
      derivedStateOf {
        if (listState.firstVisibleItemIndex > 0) {
          Int.MAX_VALUE / 4
        } else {
          listState.firstVisibleItemScrollOffset
        }
      }
    }

  // Gateway scroll: reported by the WebViews through their scroll listeners.
  var gatewayListScrollY by remember { mutableIntStateOf(0) }
  val isGatewayDetail = selectedTab == SettingsRootTab.Gateway && gatewayDetailPath != null
  var gatewayDetailScrollY by remember(gatewayDetailPath) { mutableIntStateOf(0) }

  val activeScrollOffsetPx =
    when {
      isGatewayDetail -> gatewayDetailScrollY
      selectedTab == SettingsRootTab.Nodes -> nodesScrollOffsetPx
      else -> gatewayListScrollY
    }
  val landingProgress = if (isGatewayDetail) 1f else (activeScrollOffsetPx / collapsePx).coerceIn(0f, 1f)
  val chromeShown = activeScrollOffsetPx > chromeOffsetThreshold
  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (chromeShown) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "settingsRootChrome",
    )
  val topTitleAlpha by
    animateFloatAsState(
      targetValue = if (isGatewayDetail || landingProgress > 0.42f) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "settingsRootTopTitle",
    )
  // Cross-fade: the large title is gone before the top-bar title finishes fading in.
  val bigTitleAlpha = if (isGatewayDetail) 0f else (1f - landingProgress / 0.5f).coerceIn(0f, 1f)
  val landingTitleOffsetPx = -minOf(activeScrollOffsetPx.toFloat(), landingHeaderBlockPx).roundToInt()
  val landingCapsuleOffsetPx = -minOf(activeScrollOffsetPx.toFloat(), capsuleDockTravelPx).roundToInt()
  val topTitle =
    when {
      isGatewayDetail -> gatewayDetailTitle.orEmpty()
      selectedTab == SettingsRootTab.Nodes -> nativeString("Settings")
      else -> "网关"
    }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .layerBackdrop(backdrop)
          .background(colors.canvas),
    ) {
      AnimatedContent(
        targetState = selectedTab,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = { settingsRootTabTransition(targetState.ordinal > initialState.ordinal) },
        label = "settingsRootTab",
      ) { tab ->
        when (tab) {
          SettingsRootTab.Nodes -> {
            SettingsHomeContent(
              viewModel = viewModel,
              onRouteChange = onRouteChange,
              onOpenCommand = onOpenCommand,
              listState = listState,
              contentTopPadding = landingContentTop,
            )
          }

          SettingsRootTab.Gateway -> {
            GatewaySettingsTabContent(
              page = controlPage,
              isConnected = isConnected,
              detailPath = gatewayDetailPath,
              onOpenDetail = onOpenGatewayDetail,
              onCloseDetail = onCloseGatewayDetail,
              onListScrollY = { gatewayListScrollY = it },
              onDetailScrollY = { gatewayDetailScrollY = it },
              listTopInsetPx = landingTopInsetPx,
              listBlurHeightPx = chromeBlurHeightPx,
              detailTopInsetPx = topBarInsetPx,
              detailBlurHeightPx = topBarInsetPx,
              bottomInsetPx = bottomInsetPx,
              skinCss = skinCss,
              backgroundArgb = colors.canvas.toArgb(),
            )
          }
        }
      }
    }

    // Top chrome: the node list blurs natively; the gateway WebView paints its
    // own progressive blur strip in CSS (native backdrop cannot sample WebView
    // pixels), so the chrome area stays transparent above the web content.
    if (selectedTab == SettingsRootTab.Nodes) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(topBarHeight + DockedCapsuleBlurExtent)
            .clawBackdropTopBar(backdrop, maxBlurRadius = 16.dp),
      )
    }

    // Shared landing header (large title + tab capsule) for both tabs: rides up
    // with the page scroll, hands the title off to the centered top-bar title,
    // and docks the capsule under the top bar where it stays pinned.
    if (!isGatewayDetail) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(top = topBarHeight)
            .height(landingHeaderBlockHeight + 20.dp)
            .clipToBounds(),
      ) {
        Box(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = topTitle,
            style = clawTopBarLargeTitleStyle(),
            color = colors.text,
            modifier =
              Modifier
                .align(Alignment.TopStart)
                .padding(start = metrics.largeTitleInset)
                .graphicsLayer {
                  translationY = landingTitleOffsetPx.toFloat()
                  alpha = bigTitleAlpha
                },
          )
          Box(
            modifier =
              Modifier
                .align(Alignment.TopStart)
                .padding(top = capsuleRestTop)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
          ) {
            ClawSlidingTabs(
              options = SettingsRootTab.entries.map(SettingsRootTab::label),
              selectedIndex = selectedTab.ordinal,
              onSelect = { index -> onSelectTab(SettingsRootTab.entries[index]) },
              backdrop = if (selectedTab == SettingsRootTab.Nodes) backdrop else null,
              glassAlpha = chromeAlpha,
              modifier =
                Modifier.fillMaxWidth().graphicsLayer { translationY = landingCapsuleOffsetPx.toFloat() },
            )
          }
        }
      }
    }

    val buttonBackdrop = if (selectedTab == SettingsRootTab.Nodes) backdrop else null

    if (isGatewayDetail) {
      ClawGlassTopBarButton(
        contentDescription = nativeString("Back"),
        chromeAlpha = chromeAlpha,
        backdrop = buttonBackdrop,
        onClick = onCloseGatewayDetail,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .padding(top = statusBarHeight + ClawTopBarButtonTopInset, start = metrics.buttonInset)
            .testTag("gateway-settings-back"),
      ) {
        ClawTopBarBackIcon(tint = colors.text)
      }
    } else if (showSidebarButton) {
      ClawGlassTopBarButton(
        contentDescription = nativeString("Show Sidebar"),
        chromeAlpha = chromeAlpha,
        backdrop = buttonBackdrop,
        onClick = onOpenSidebar,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .padding(top = statusBarHeight + ClawTopBarButtonTopInset, start = metrics.buttonInset)
            .testTag(
              if (selectedTab == SettingsRootTab.Nodes) "sidebar-open-settings" else "sidebar-open-settings-gateway",
            ),
      ) {
      ClawTopBarMenuIcon(tint = colors.text)
      }
    }

    Box(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .padding(top = statusBarHeight)
          .height(ClawTopBarContentHeight)
          .fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = topTitle,
        style = clawTopBarTitleStyle(),
        color = colors.text,
        modifier =
          Modifier.graphicsLayer {
            alpha = topTitleAlpha
            translationY = (1f - topTitleAlpha) * 8.dp.toPx()
          },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Inbox-style tab page swap without a fade: WebViews sit inside an animated
 * alpha group badly (they flicker), so the arriving page simply slides over
 * the leaving one, which stays put for the duration.
 */
private fun settingsRootTabTransition(forward: Boolean): ContentTransform =
  slidePageTransition(forward = forward, durationMs = 280)

private fun slidePageTransition(
  forward: Boolean,
  durationMs: Int,
): ContentTransform {
  val direction = if (forward) 1 else -1
  val slide = tween<IntOffset>(durationMillis = durationMs, easing = FastOutSlowInEasing)
  return slideInHorizontally(animationSpec = slide) { width -> width * direction } togetherWith
    slideOutHorizontally(animationSpec = slide) { _ -> 0 }
}

@Composable
private fun GatewaySettingsTabContent(
  page: NodeRuntime.GatewayControlPage?,
  isConnected: Boolean,
  detailPath: String?,
  onOpenDetail: (String, String) -> Unit,
  onCloseDetail: () -> Unit,
  onListScrollY: (Int) -> Unit,
  onDetailScrollY: (Int) -> Unit,
  listTopInsetPx: Int,
  listBlurHeightPx: Int,
  detailTopInsetPx: Int,
  detailBlurHeightPx: Int,
  bottomInsetPx: Int,
  skinCss: String,
  backgroundArgb: Int,
  modifier: Modifier = Modifier,
) {
  val colors = ClawTheme.colors
  BackHandler(enabled = detailPath != null) { onCloseDetail() }
  val connectedPage = page
  if (!isConnected || connectedPage == null) {
    GatewaySettingsDisconnected(topInsetPx = listTopInsetPx, modifier = modifier)
    return
  }
  val listCss =
    remember(colors, listTopInsetPx, listBlurHeightPx, bottomInsetPx) {
      controlUiMiuixTokensCss(
        colors,
        listTopInsetPx,
        bottomInsetPx,
        blurHeightPx = listBlurHeightPx,
      )
    }
  val detailCss =
    remember(colors, detailTopInsetPx, detailBlurHeightPx, bottomInsetPx, skinCss, connectedPage.baseUrl) {
      controlUiMiuixTokensCss(
        colors,
        detailTopInsetPx,
        bottomInsetPx,
        controlUiGatewayFontBaseUrl(connectedPage.baseUrl),
        detailBlurHeightPx,
      ) + "\n" + skinCss
    }
  AnimatedContent(
    targetState = detailPath,
    modifier = modifier,
    transitionSpec = { slidePageTransition(forward = targetState != null, durationMs = 300) },
    label = "gatewaySettingsRoute",
  ) { path ->
    if (path == null) {
      ControlUiMiuixWebView(
        page = connectedPage,
        url = CONTROL_UI_GATEWAY_INDEX_URL,
        css = listCss,
        gatewayIndex = true,
        backgroundArgb = backgroundArgb,
        onScrollY = onListScrollY,
        onOpenGatewayPage = onOpenDetail,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      key(path) {
        ControlUiMiuixWebView(
          page = connectedPage,
          url = controlUiGatewayPageUrl(connectedPage.baseUrl, path),
          css = detailCss,
          gatewayIndex = false,
          backgroundArgb = backgroundArgb,
          onScrollY = onDetailScrollY,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun GatewaySettingsDisconnected(
  topInsetPx: Int,
  modifier: Modifier = Modifier,
) {
  val topInset = topInsetPx.dp
  Column(
    modifier = modifier.fillMaxSize().padding(top = topInset + 12.dp, start = 32.dp, end = 32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = "网关设置需要连接网关",
      style = ClawTheme.type.section,
      color = ClawTheme.colors.text,
    )
    Text(
      text = "连接网关后即可在这里打开 Control UI 设置。",
      style = ClawTheme.type.body,
      color = ClawTheme.colors.textMuted,
    )
  }
}
