package ai.openclaw.app.ui

import ai.openclaw.app.GatewayProfileAvatarImage
import ai.openclaw.app.MainViewModel
import ai.openclaw.app.UsageAggregates
import ai.openclaw.app.UsageReport
import ai.openclaw.app.UsageReportOutcome
import ai.openclaw.app.UsageReportQuery
import ai.openclaw.app.UsageTotals
import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.ui.design.ClawTopBarBackIcon
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawScaffold
import ai.openclaw.app.ui.design.ClawSlidingTabs
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.ClawTopBarButtonTopInset
import ai.openclaw.app.ui.design.ClawTopBarContentHeight
import ai.openclaw.app.ui.design.clawTopBarLargeTitleStyle
import ai.openclaw.app.ui.design.clawTopBarMetrics
import ai.openclaw.app.ui.design.clawTopBarTitleStyle
import ai.openclaw.app.ui.design.clawBackdropTopBar
import ai.openclaw.app.ui.design.rememberClawBackdrop
import ai.openclaw.app.ui.design.rememberClawHaptics
import ai.openclaw.app.ui.image.decodeRemoteImageBitmap
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.icon.extended.Refresh as MiuixRefresh

private val UsageBlue = Color(0xFF2C84FA)
private val UsageCreatorTilePalette =
  listOf(
    Color(0xFF4F80F2),
    Color(0xFF7769F0),
    Color(0xFF2FB3A6),
    Color(0xFFF2A93B),
    Color(0xFFF0783C),
    Color(0xFF62CB53),
    Color(0xFFE44E41),
  )
private val UsageCreatorUnknownTile = Color(0xFF8E8E93)

private val EmptyUsageReport =
  UsageReport(
    startDate = "",
    endDate = "",
    totals = UsageTotals(),
    aggregates = UsageAggregates(),
    sessions = emptyList(),
    updatedAtMs = 0L,
  )

private const val UsageSwapOutMs = 150
private const val UsageSwapInMs = 320
private val UsageSwapInEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private const val UsageContentMaxBlurDp = 7f
private const val UsagePageMaxBlurDp = 7f
private const val UsageModeSlideMs = 260

// Landing header geometry, matching the Settings root tabs (title + docked capsule).
private val UsageLandingTitleCapsuleGap = 14.dp
private val UsageLandingCapsuleContentGap = 14.dp
private val UsageLandingCapsuleHeight = 42.dp
private val UsageDockedCapsuleTopInset = 4.dp
private val UsageDockedCapsuleBlurExtent = 46.dp

private val UsageChartTooltipZone = 56.dp
private val UsageChartGap = 6.dp
private val UsageChartPlotHeight = 176.dp
private val UsageChartAxisHeight = 22.dp
private val UsageChartRightGutter = 48.dp
private val UsageChartTotalHeight = UsageChartTooltipZone + UsageChartGap + UsageChartPlotHeight + UsageChartAxisHeight

private data class UsageShownReport(
  val report: UsageReport,
  val mode: UsagePeriodMode,
  val anchor: LocalDate,
)

@Composable
internal fun UsageSettingsScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val isConnected by viewModel.isConnected.collectAsState()
  val haptics = rememberClawHaptics()
  val zone = remember { ZoneId.systemDefault() }
  val today = LocalDate.now()
  var modeName by rememberSaveable { mutableStateOf(UsagePeriodMode.Day.name) }
  val mode = UsagePeriodMode.valueOf(modeName)
  var dayAnchorEpoch by rememberSaveable {
    mutableLongStateOf(usageCurrentPeriodAnchor(UsagePeriodMode.Day, today).toEpochDay())
  }
  var weekAnchorEpoch by rememberSaveable {
    mutableLongStateOf(usageCurrentPeriodAnchor(UsagePeriodMode.Week, today).toEpochDay())
  }
  var monthAnchorEpoch by rememberSaveable {
    mutableLongStateOf(usageCurrentPeriodAnchor(UsagePeriodMode.Month, today).toEpochDay())
  }

  fun anchorFor(targetMode: UsagePeriodMode): LocalDate =
    usagePeriodAnchor(
      targetMode,
      LocalDate.ofEpochDay(
        when (targetMode) {
          UsagePeriodMode.Day -> dayAnchorEpoch
          UsagePeriodMode.Week -> weekAnchorEpoch
          UsagePeriodMode.Month -> monthAnchorEpoch
        },
      ),
      today,
    )

  fun storeAnchor(
    targetMode: UsagePeriodMode,
    anchor: LocalDate,
  ) {
    when (targetMode) {
      UsagePeriodMode.Day -> dayAnchorEpoch = anchor.toEpochDay()
      UsagePeriodMode.Week -> weekAnchorEpoch = anchor.toEpochDay()
      UsagePeriodMode.Month -> monthAnchorEpoch = anchor.toEpochDay()
    }
  }

  fun shiftAnchor(
    targetMode: UsagePeriodMode,
    steps: Int,
  ) {
    val current = anchorFor(targetMode)
    val next = usagePeriodAnchor(targetMode, usagePeriodShift(targetMode, current, steps), today)
    if (next != current) storeAnchor(targetMode, next)
  }

  val activeAnchor = anchorFor(mode)
  val activeRange = usagePeriodRange(mode, activeAnchor, today)
  val activeQuery = remember(activeRange, zone) { usageReportQuery(activeRange, zone) }
  val reports = remember { mutableStateMapOf<UsageReportQuery, UsageReport>() }
  var lastShown by remember { mutableStateOf<UsageShownReport?>(null) }
  var reloadKey by remember { mutableIntStateOf(0) }
  var loading by remember { mutableStateOf(false) }
  var disconnectedNoticeShown by remember { mutableStateOf(false) }
  val loadGeneration = remember { IntArray(1) }

  LaunchedEffect(isConnected, activeQuery, reloadKey) {
    val generation = ++loadGeneration[0]
    if (!isConnected) {
      if (loadGeneration[0] == generation) loading = false
      if (!disconnectedNoticeShown) {
        disconnectedNoticeShown = true
        Toast.makeText(context, "连接网关后才能查看用量", Toast.LENGTH_SHORT).show()
      }
      return@LaunchedEffect
    }
    disconnectedNoticeShown = false
    loading = true
    try {
      when (val outcome = viewModel.loadUsageReport(activeQuery)) {
        is UsageReportOutcome.Success -> {
          reports[activeQuery] = outcome.report
          lastShown = UsageShownReport(outcome.report, mode, activeAnchor)
        }

        UsageReportOutcome.Disconnected -> {
          // Keep the last rendered report on screen; the spinner just stops.
        }

        is UsageReportOutcome.Failure -> {
          val detail = outcome.message
          Toast
            .makeText(
              context,
              if (detail != null) "加载用量失败：$detail" else "加载用量失败，请稍后重试",
              Toast.LENGTH_SHORT,
            ).show()
        }
      }
    } finally {
      if (loadGeneration[0] == generation) loading = false
    }
  }

  val listState = rememberLazyListState()
  val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topBarHeight = statusBarHeight + ClawTopBarContentHeight
  val backdrop = rememberClawBackdrop()
  val metrics = clawTopBarMetrics()
  val density = LocalDensity.current
  val landingTitleHeight = metrics.largeTitleLineHeightDp
  val landingHeaderBlockHeight =
    landingTitleHeight + UsageLandingTitleCapsuleGap + UsageLandingCapsuleHeight
  val landingContentTop = topBarHeight + landingHeaderBlockHeight + UsageLandingCapsuleContentGap
  val capsuleRestTop = landingTitleHeight + UsageLandingTitleCapsuleGap
  val landingHeaderBlockPx = with(density) { landingHeaderBlockHeight.toPx() }
  val capsuleDockTravelPx = with(density) { (capsuleRestTop - UsageDockedCapsuleTopInset).toPx() }
  val collapsePx = with(density) { 54.dp.toPx() }
  val chromeOffsetThreshold = with(density) { 8.dp.toPx() }
  val scrollOffsetPx by
    remember(listState) {
      derivedStateOf {
        if (listState.firstVisibleItemIndex > 0) {
          Int.MAX_VALUE / 4
        } else {
          listState.firstVisibleItemScrollOffset
        }
      }
    }
  val scrollProgress = (scrollOffsetPx / collapsePx).coerceIn(0f, 1f)
  val bigTitleAlpha = (1f - scrollProgress / 0.5f).coerceIn(0f, 1f)
  val chromeShown = scrollOffsetPx > chromeOffsetThreshold
  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (chromeShown) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "usageTopChrome",
    )
  val topTitleAlpha by
    animateFloatAsState(
      targetValue = if (scrollProgress > 0.42f) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "usageTopTitle",
    )
  val landingTitleOffsetPx = -minOf(scrollOffsetPx.toFloat(), landingHeaderBlockPx).roundToInt()
  val landingCapsuleOffsetPx = -minOf(scrollOffsetPx.toFloat(), capsuleDockTravelPx).roundToInt()

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .layerBackdrop(backdrop)
          .background(ClawTheme.colors.canvas),
    ) {
      ClawScaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        contentPadding = PaddingValues(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 8.dp),
      ) {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(top = landingContentTop, bottom = 24.dp),
        ) {
          item(key = "usage-content") {
            val modeTransition = updateTransition(targetState = mode, label = "usageModeTransition")
            modeTransition.AnimatedContent(
              transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val slide = tween<IntOffset>(durationMillis = UsageModeSlideMs, easing = FastOutSlowInEasing)
                val enter =
                  slideInHorizontally(animationSpec = slide) { width -> if (forward) width else -width } +
                    fadeIn(tween(durationMillis = 180, easing = LinearOutSlowInEasing))
                val exit =
                  slideOutHorizontally(animationSpec = slide) { width -> if (forward) -width else width } +
                    fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing))
                enter togetherWith exit
              },
            ) { pageMode ->
              val pageBlurProgress by
                modeTransition.animateFloat(
                  transitionSpec = { tween(durationMillis = 220, easing = FastOutSlowInEasing) },
                  label = "usageModeBlur",
                ) { state -> if (state == pageMode) 0f else 1f }
              val pageBarLevel by
                modeTransition.animateFloat(
                  transitionSpec = { tween(durationMillis = UsageModeSlideMs, easing = FastOutSlowInEasing) },
                  label = "usageModeBars",
                ) { state -> if (state == pageMode) 1f else 0f }
              val pageAnchor = anchorFor(pageMode)
              val pageRange = usagePeriodRange(pageMode, pageAnchor, today)
              val pageQuery = remember(pageMode, pageRange, zone) { usageReportQuery(pageRange, zone) }
              UsageModePage(
                mode = pageMode,
                anchor = pageAnchor,
                today = today,
                zone = zone,
                query = pageQuery,
                targetReport = reports[pageQuery],
                fallback = lastShown,
                pageBlurProgress = pageBlurProgress,
                pageBarLevel = pageBarLevel,
                onShift = { steps ->
                  haptics.tap()
                  shiftAnchor(pageMode, steps)
                },
                loadAvatar = viewModel::loadChatInboxPersonAvatar,
              )
            }
          }
        }
      }
    }
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(topBarHeight + UsageDockedCapsuleBlurExtent)
          .clawBackdropTopBar(backdrop),
    )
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
          text = "用量",
          style = clawTopBarLargeTitleStyle(),
          color = ClawTheme.colors.text,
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
            options = listOf("日", "周", "月"),
            selectedIndex = mode.ordinal,
            onSelect = { index -> modeName = UsagePeriodMode.entries[index].name },
            backdrop = backdrop,
            glassAlpha = chromeAlpha,
            modifier = Modifier.fillMaxWidth().graphicsLayer { translationY = landingCapsuleOffsetPx.toFloat() },
          )
        }
      }
    }
    Box(modifier = Modifier.fillMaxWidth().height(topBarHeight)) {
      ClawGlassTopBarButton(
        contentDescription = nativeString("Back"),
        chromeAlpha = chromeAlpha,
        backdrop = backdrop,
        onClick = onBack,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .padding(top = statusBarHeight + ClawTopBarButtonTopInset, start = metrics.buttonInset),
      ) {
        ClawTopBarBackIcon(tint = ClawTheme.colors.text)
      }
      ClawGlassTopBarButton(
        contentDescription = nativeString("Refresh"),
        chromeAlpha = chromeAlpha,
        backdrop = backdrop,
        onClick = { reloadKey += 1 },
        enabled = isConnected && !loading,
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(top = statusBarHeight + ClawTopBarButtonTopInset, end = metrics.buttonInset),
      ) {
        if (loading) {
          CircularProgressIndicator(
            modifier = Modifier.size(17.dp),
            color = ClawTheme.colors.textMuted,
            strokeWidth = 2.dp,
          )
        } else {
          Icon(
            imageVector = MiuixIcons.Medium.MiuixRefresh,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (isConnected) ClawTheme.colors.text else ClawTheme.colors.textSubtle,
          )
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
          text = "用量",
          style = clawTopBarTitleStyle(),
          color = ClawTheme.colors.text,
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
}

@Composable
private fun UsageModePage(
  mode: UsagePeriodMode,
  anchor: LocalDate,
  today: LocalDate,
  zone: ZoneId,
  query: UsageReportQuery,
  targetReport: UsageReport?,
  fallback: UsageShownReport?,
  pageBlurProgress: Float,
  pageBarLevel: Float,
  onShift: (Int) -> Unit,
  loadAvatar: suspend (String) -> GatewayProfileAvatarImage?,
) {
  val swapPhase = remember { Animatable(0f) }
  val initialReport =
    targetReport
      ?: fallback?.report
      ?: EmptyUsageReport
  val initialAnchor =
    if (targetReport == null && fallback != null) {
      fallback.anchor
    } else {
      anchor
    }
  var shownReport by remember { mutableStateOf(initialReport) }
  var shownAnchor by remember { mutableStateOf(initialAnchor) }

  LaunchedEffect(query, targetReport, anchor) {
    if (targetReport == null) {
      if (swapPhase.value > 0f) {
        swapPhase.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = UsageSwapInMs, easing = UsageSwapInEasing),
        )
      }
      return@LaunchedEffect
    }
    if (targetReport === shownReport) {
      shownAnchor = anchor
      if (swapPhase.value > 0f) {
        swapPhase.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = UsageSwapInMs, easing = UsageSwapInEasing),
        )
      }
      return@LaunchedEffect
    }
    swapPhase.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = UsageSwapOutMs, easing = FastOutSlowInEasing),
    )
    shownReport = targetReport
    shownAnchor = anchor
    swapPhase.animateTo(
      targetValue = 0f,
      animationSpec = tween(durationMillis = UsageSwapInMs, easing = UsageSwapInEasing),
    )
  }

  val swap = swapPhase.value.coerceIn(0f, 1f)
  val pageLevel = pageBarLevel.coerceIn(0f, 1f)
  val barScale = ((1f - swap) * pageLevel).coerceIn(0f, 1f)
  val contentAlpha = 1f - swap
  val contentBlurDp = swap * UsageContentMaxBlurDp
  val pageBlurDp = pageBlurProgress.coerceIn(0f, 1f) * UsagePageMaxBlurDp
  val periodLabel = usagePeriodLabel(mode, anchor, today)
  val canAdvance = usagePeriodCanAdvance(mode, anchor, today)

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (pageBlurDp > 0.3f) Modifier.blur(pageBlurDp.dp) else Modifier),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
      UsagePeriodAdjuster(
        label = periodLabel,
        canAdvance = canAdvance,
        onPrev = { onShift(-1) },
        onNext = { onShift(1) },
      )
    }
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = contentAlpha }
          .then(if (contentBlurDp > 0.3f) Modifier.blur(contentBlurDp.dp) else Modifier),
    ) {
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        UsageChartCard(
          report = shownReport,
          mode = mode,
          anchor = shownAnchor,
          today = today,
          zone = zone,
          barScale = barScale,
        )
        UsageCreatorsCard(
          report = shownReport,
          loadAvatar = loadAvatar,
          barScale = barScale,
        )
        UsageOverviewCard(
          report = shownReport,
          zone = zone,
          barScale = barScale,
        )
      }
    }
  }
}

@Composable
private fun UsagePeriodAdjuster(
  label: String,
  canAdvance: Boolean,
  onPrev: () -> Unit,
  onNext: () -> Unit,
) {
  val colors = ClawTheme.colors
  Row(
    modifier =
      Modifier
        .clip(RoundedCornerShape(percent = 50))
        .background(colors.surface)
        .border(1.dp, colors.borderStrong, RoundedCornerShape(percent = 50))
        .padding(horizontal = 4.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    UsageAdjustArrow(
      icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
      contentDescription = "上一周期",
      enabled = true,
      onClick = onPrev,
    )
    Text(
      text = label,
      style = ClawTheme.type.body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
      color = colors.text,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 3.dp),
    )
    UsageAdjustArrow(
      icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = "下一周期",
      enabled = canAdvance,
      onClick = onNext,
    )
  }
}

@Composable
private fun UsageAdjustArrow(
  icon: ImageVector,
  contentDescription: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val colors = ClawTheme.colors
  Box(
    modifier =
      Modifier
        .size(28.dp)
        .clip(CircleShape)
        .clickable(
          enabled = enabled,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ).semantics {
          role = Role.Button
          this.contentDescription = contentDescription
        },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      modifier = Modifier.size(18.dp),
      tint = if (enabled) colors.textMuted else colors.textSubtle.copy(alpha = 0.4f),
    )
  }
}

@Composable
private fun UsageChartCard(
  report: UsageReport,
  mode: UsagePeriodMode,
  anchor: LocalDate,
  today: LocalDate,
  zone: ZoneId,
  barScale: Float,
) {
  val colors = ClawTheme.colors
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(smoothCardShape(28.dp))
        .background(colors.surface)
        .padding(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "${formatUsageTokensCompact(report.totals.totalTokens)} token",
      style =
        ClawTheme.type.display.copy(
          fontSize = 30.sp,
          lineHeight = 36.sp,
          fontWeight = FontWeight.Bold,
        ),
      color = colors.text,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    val slots =
      remember(report, mode, anchor, today, zone) {
        buildUsageChartSlots(report, mode, anchor, today, zone)
      }
    UsageBarChart(slots = slots, mode = mode, anchor = anchor, barScale = barScale)
  }
}

@Composable
private fun UsageBarChart(
  slots: List<UsageChartSlot>,
  mode: UsagePeriodMode,
  anchor: LocalDate,
  barScale: Float,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  val axisStyle =
    ClawTheme.type.caption.copy(
      fontSize = 11.sp,
      fontWeight = FontWeight.Normal,
      color = colors.textMuted,
    )
  val tooltipLabelStyle =
    ClawTheme.type.caption.copy(
      fontSize = 12.sp,
      lineHeight = 16.sp,
      fontWeight = FontWeight.Normal,
      color = colors.textMuted,
    )
  val tooltipValueStyle =
    ClawTheme.type.body.copy(
      fontSize = 17.sp,
      lineHeight = 22.sp,
      fontWeight = FontWeight.SemiBold,
      color = colors.text,
    )
  val emptyStyle =
    ClawTheme.type.body.copy(fontSize = 13.sp, color = colors.textMuted)
  var selectedIndex by remember(mode, anchor, slots) { mutableStateOf<Int?>(null) }
  val slotCount = slots.size
  val maxValue = slots.maxOfOrNull { it.tokens } ?: 0L
  val gutterPx = with(density) { UsageChartRightGutter.toPx() }
  val plotTopPx = with(density) { (UsageChartTooltipZone + UsageChartGap).toPx() }
  val plotBottomPx = with(density) { (UsageChartTooltipZone + UsageChartGap + UsageChartPlotHeight).toPx() }
  val totalHeightPx = with(density) { UsageChartTotalHeight.toPx() }

  Canvas(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(UsageChartTotalHeight)
        .pointerInput(slotCount, gutterPx, plotTopPx, totalHeightPx) {
          detectTapGestures { position ->
            val plotRight = size.width.toFloat() - gutterPx
            if (
              slotCount <= 0 ||
              plotRight <= 0f ||
              position.x < 0f ||
              position.x > plotRight ||
              position.y < plotTopPx ||
              position.y > totalHeightPx
            ) {
              selectedIndex = null
              return@detectTapGestures
            }
            val slotWidth = plotRight / slotCount.toFloat()
            val index = (position.x / slotWidth).toInt().coerceIn(0, slotCount - 1)
            selectedIndex = if (selectedIndex == index) null else index
            haptics.tap()
          }
        },
  ) {
    val width = size.width
    val plotLeft = 0f
    val plotRight = (width - gutterPx).coerceAtLeast(1f)
    val plotTop = plotTopPx
    val plotBottom = plotBottomPx
    val midY = (plotTop + plotBottom) / 2f
    val slotWidth = if (slotCount > 0) plotRight / slotCount.toFloat() else plotRight
    val gridColor = colors.border
    val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    val strokeWidth = 1.dp.toPx()
    val minBarPx = 3.dp.toPx()
    val maxBarWidthPx = 11.dp.toPx()
    val labelTop = plotBottom + 6.dp.toPx()
    val scale = barScale.coerceIn(0f, 1f)

    val selectedSlot = selectedIndex?.takeIf { it in slots.indices }
    val tooltip =
      if (selectedSlot != null && maxValue > 0L && scale > 0.2f) {
        val slot = slots[selectedSlot]
        val centerX = slotWidth * (selectedSlot + 0.5f)
        val labelLayout =
          measurer.measure(slot.tooltipTitle, style = tooltipLabelStyle, maxLines = 1, softWrap = false)
        val valueLayout =
          measurer.measure(
            "${formatUsageTokensCompact(slot.tokens)} token",
            style = tooltipValueStyle,
            maxLines = 1,
            softWrap = false,
          )
        val padH = 12.dp.toPx()
        val padV = 8.dp.toPx()
        val lineGap = 2.dp.toPx()
        val boxWidth = maxOf(labelLayout.size.width, valueLayout.size.width) + padH * 2f
        val boxHeight = labelLayout.size.height + valueLayout.size.height + lineGap + padV * 2f
        val boxLeft = (centerX - boxWidth / 2f).coerceIn(0f, (width - boxWidth).coerceAtLeast(0f))
        val boxTop = (UsageChartTooltipZone.toPx() - boxHeight).coerceAtLeast(0f)
        UsageChartTooltip(
          centerX = centerX,
          boxLeft = boxLeft,
          boxTop = boxTop,
          boxWidth = boxWidth,
          boxHeight = boxHeight,
          padH = padH,
          padV = padV,
          valueOffsetY = padV + labelLayout.size.height + lineGap,
          label = labelLayout,
          value = valueLayout,
        )
      } else {
        null
      }

    val verticalBoundaries =
      when (mode) {
        UsagePeriodMode.Day -> listOf(0, 6, 12, 18)
        UsagePeriodMode.Week -> emptyList()
        UsagePeriodMode.Month -> listOf(0, 6, 13, 20)
      }
    verticalBoundaries.forEach { boundary ->
      val x = plotLeft + slotWidth * boundary.toFloat()
      if (x > plotLeft && x < plotRight) {
        drawLine(
          color = gridColor,
          start = Offset(x, plotTop),
          end = Offset(x, plotBottom),
          strokeWidth = strokeWidth,
          pathEffect = dashedEffect,
        )
      }
    }

    drawLine(gridColor, Offset(plotLeft, plotTop), Offset(plotRight, plotTop), strokeWidth = strokeWidth)
    drawLine(gridColor, Offset(plotLeft, midY), Offset(plotRight, midY), strokeWidth = strokeWidth)
    drawLine(gridColor, Offset(plotLeft, plotBottom), Offset(plotRight, plotBottom), strokeWidth = strokeWidth)

    if (tooltip != null) {
      drawLine(
        color = colors.borderStrong.copy(alpha = 0.75f),
        start = Offset(tooltip.centerX, tooltip.boxTop + tooltip.boxHeight),
        end = Offset(tooltip.centerX, plotBottom),
        strokeWidth = strokeWidth,
      )
    }

    if (maxValue > 0L && scale > 0f) {
      slots.forEachIndexed { index, slot ->
        if (slot.tokens <= 0L) return@forEachIndexed
        val fraction = slot.tokens.toDouble() / maxValue.toDouble()
        val fullHeight = ((plotBottom - plotTop) * fraction.toFloat()).coerceAtLeast(minBarPx)
        val barHeight = fullHeight * scale
        if (barHeight < 0.5f) return@forEachIndexed
        val barWidth = min(slotWidth * 0.42f, maxBarWidthPx).coerceAtLeast(2.dp.toPx())
        val centerX = slotWidth * (index + 0.5f)
        drawRoundRect(
          color = UsageBlue,
          topLeft = Offset(centerX - barWidth / 2f, plotBottom - barHeight),
          size = Size(barWidth, barHeight),
          cornerRadius = CornerRadius(barWidth / 2f, min(barWidth / 2f, barHeight / 2f)),
        )
      }
    } else if (maxValue == 0L && slotCount > 0) {
      val layout = measurer.measure("暂无数据", style = emptyStyle, maxLines = 1, softWrap = false)
      drawText(
        textLayoutResult = layout,
        topLeft =
          Offset(
            (plotLeft + plotRight) / 2f - layout.size.width / 2f,
            (plotTop + plotBottom) / 2f - layout.size.height / 2f,
          ),
      )
    }

    fun drawYAxisLabel(
      text: String,
      lineY: Float,
    ) {
      val layout = measurer.measure(text, style = axisStyle, maxLines = 1, softWrap = false)
      val top = (lineY - layout.size.height / 2f).coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f))
      drawText(textLayoutResult = layout, topLeft = Offset(width - layout.size.width, top))
    }
    drawYAxisLabel("0", plotBottom)
    if (maxValue > 0L) {
      drawYAxisLabel(formatUsageTokensCompact((maxValue / 2.0).roundToLong()), midY)
      drawYAxisLabel(formatUsageTokensCompact(maxValue), plotTop)
    }

    if (mode == UsagePeriodMode.Day) {
      val ticks =
        listOf(
          Triple(0, "00:00", 0),
          Triple(6, "06:00", 1),
          Triple(12, "12:00", 1),
          Triple(18, "18:00", 1),
          Triple(23, "23:00", 2),
        )
      ticks.forEach { (hour, text, align) ->
        val layout = measurer.measure(text, style = axisStyle, maxLines = 1, softWrap = false)
        val anchorX = slotWidth * hour.toFloat()
        val x =
          when (align) {
            0 -> anchorX
            2 -> plotRight - layout.size.width
            else -> anchorX - layout.size.width / 2f
          }
        drawText(
          textLayoutResult = layout,
          topLeft = Offset(x.coerceIn(0f, (plotRight - layout.size.width).coerceAtLeast(0f)), labelTop),
        )
      }
    } else {
      slots.forEachIndexed { index, slot ->
        val label = slot.axisLabel ?: return@forEachIndexed
        val layout = measurer.measure(label, style = axisStyle, maxLines = 1, softWrap = false)
        val centerX = slotWidth * (index + 0.5f)
        val x = (centerX - layout.size.width / 2f).coerceIn(0f, (plotRight - layout.size.width).coerceAtLeast(0f))
        drawText(textLayoutResult = layout, topLeft = Offset(x, labelTop))
      }
    }

    if (tooltip != null) {
      drawRoundRect(
        color = colors.surfacePressed,
        topLeft = Offset(tooltip.boxLeft, tooltip.boxTop),
        size = Size(tooltip.boxWidth, tooltip.boxHeight),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
      )
      drawText(
        textLayoutResult = tooltip.label,
        topLeft = Offset(tooltip.boxLeft + tooltip.padH, tooltip.boxTop + tooltip.padV),
      )
      drawText(
        textLayoutResult = tooltip.value,
        topLeft = Offset(tooltip.boxLeft + tooltip.padH, tooltip.boxTop + tooltip.valueOffsetY),
      )
    }
  }
}

private class UsageChartTooltip(
  val centerX: Float,
  val boxLeft: Float,
  val boxTop: Float,
  val boxWidth: Float,
  val boxHeight: Float,
  val padH: Float,
  val padV: Float,
  val valueOffsetY: Float,
  val label: TextLayoutResult,
  val value: TextLayoutResult,
)

@Composable
private fun UsageCreatorsCard(
  report: UsageReport,
  loadAvatar: suspend (String) -> GatewayProfileAvatarImage?,
  barScale: Float,
) {
  val colors = ClawTheme.colors
  val rows = remember(report) { buildUsageCreatorRows(report) }
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(smoothCardShape(28.dp))
        .background(colors.surface)
        .padding(horizontal = 18.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      text = "发起者使用量",
      style = ClawTheme.type.section.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
      color = colors.text,
    )
    if (rows.isEmpty()) {
      Text(
        text = "暂无发起者用量数据",
        style = ClawTheme.type.body.copy(fontSize = 14.sp),
        color = colors.textMuted,
      )
    } else {
      rows.forEach { row ->
        UsageCreatorRowItem(row = row, loadAvatar = loadAvatar, barScale = barScale)
      }
    }
  }
}

@Composable
private fun UsageCreatorRowItem(
  row: UsageCreatorRow,
  loadAvatar: suspend (String) -> GatewayProfileAvatarImage?,
  barScale: Float,
) {
  val colors = ClawTheme.colors
  val avatarProfileId = row.identityId?.takeIf { row.identityType == "profile" && it.isNotBlank() }
  var bitmap by remember(avatarProfileId) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(avatarProfileId) {
    bitmap = null
    val profileId = avatarProfileId ?: return@LaunchedEffect
    val image = loadAvatar(profileId) ?: return@LaunchedEffect
    bitmap =
      withContext(Dispatchers.Default) {
        decodeRemoteImageBitmap(
          bytes = image.bytes,
          maxDimension = 128,
          expectedContentType = image.mimeType,
        )
      }
  }
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(usageCreatorTileColor(row.key)),
      contentAlignment = Alignment.Center,
    ) {
      val resolved = bitmap
      if (resolved != null) {
        Image(
          bitmap = resolved.asImageBitmap(),
          contentDescription = null,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      } else {
        Text(
          text =
            row.label
              .trim()
              .take(1)
              .uppercase()
              .ifEmpty { "?" },
          style = ClawTheme.type.body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
          color = Color.White,
        )
      }
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = row.label,
          style = ClawTheme.type.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
          color = colors.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "${formatUsageTokensCompact(row.totalTokens)} token",
          style = ClawTheme.type.caption.copy(fontSize = 13.sp),
          color = colors.textMuted,
          maxLines = 1,
        )
      }
      UsageProgressBar(fraction = row.fraction * barScale.coerceIn(0f, 1f))
    }
  }
}

private fun usageCreatorTileColor(key: String): Color {
  if (key.contains("unknown")) return UsageCreatorUnknownTile
  return UsageCreatorTilePalette[(key.hashCode() and 0x7fffffff) % UsageCreatorTilePalette.size]
}

@Composable
private fun UsageProgressBar(
  fraction: Float,
  modifier: Modifier = Modifier,
  height: Dp = 6.dp,
  color: Color = UsageBlue,
) {
  val colors = ClawTheme.colors
  val clamped = fraction.coerceIn(0f, 1f)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(height)
        .clip(RoundedCornerShape(percent = 50))
        .background(colors.text.copy(alpha = 0.08f)),
  ) {
    if (clamped > 0f) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth(clamped)
            .fillMaxHeight()
            .clip(RoundedCornerShape(percent = 50))
            .background(color),
      )
    }
  }
}

@Composable
private fun UsageOverviewCard(
  report: UsageReport,
  zone: ZoneId,
  barScale: Float,
) {
  val colors = ClawTheme.colors
  val metrics = remember(report) { buildUsageOverviewMetrics(report) }
  val sections = remember(report, zone) { buildUsageOverviewSections(report, zone) }
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(smoothCardShape(28.dp))
        .background(colors.surface)
        .padding(horizontal = 18.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text(
      text = "用量概览",
      style = ClawTheme.type.section.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
      color = colors.text,
    )
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
      metrics.forEach { metric ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = metric.title,
            style = ClawTheme.type.body.copy(fontSize = 15.sp),
            color = colors.text,
          )
          Text(
            text = metric.value,
            style = ClawTheme.type.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    sections.forEach { section ->
      UsageInsightSectionView(section = section, barScale = barScale)
    }
  }
}

@Composable
private fun UsageInsightSectionView(
  section: UsageInsightSection,
  barScale: Float,
) {
  val colors = ClawTheme.colors
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = section.title,
      style = ClawTheme.type.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
      color = colors.textMuted,
    )
    if (section.items.isEmpty()) {
      Text(
        text = section.emptyText,
        style = ClawTheme.type.caption.copy(fontSize = 13.sp),
        color = colors.textSubtle,
      )
    } else {
      section.items.forEach { item ->
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = item.label,
              style = ClawTheme.type.body.copy(fontSize = 14.sp),
              color = colors.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = item.value,
              style = ClawTheme.type.body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
              color = colors.text,
              maxLines = 1,
            )
          }
          item.sub?.let { sub ->
            Text(
              text = sub,
              style = ClawTheme.type.caption.copy(fontSize = 12.sp),
              color = colors.textMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (item.fraction > 0f) {
            UsageProgressBar(
              fraction = item.fraction * barScale.coerceIn(0f, 1f),
              height = 4.dp,
              color = if (section.isError) colors.danger else UsageBlue,
            )
          }
        }
      }
    }
  }
}
