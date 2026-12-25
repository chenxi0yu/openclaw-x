package ai.openclaw.app.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import ai.openclaw.app.ui.design.rememberClawMorphTrigger
import ai.openclaw.app.ui.design.rememberClawMorphMenuState
import ai.openclaw.app.ui.design.MiuixValueRow
import ai.openclaw.app.ui.design.ClawMorphMenuOverlay
import ai.openclaw.app.ui.design.ClawGlassMenuItem
import ai.openclaw.app.ui.chat.PlacementSheetFrame
import ai.openclaw.app.CronEditorDraftState
import ai.openclaw.app.GatewayCronActionState
import ai.openclaw.app.GatewayCronJobDetail
import ai.openclaw.app.GatewayCronJobDetailState
import ai.openclaw.app.GatewayCronJobEdit
import ai.openclaw.app.GatewayCronJobSummary
import ai.openclaw.app.GatewayCronNoticeKind
import ai.openclaw.app.GatewayCronPayloadEdit
import ai.openclaw.app.GatewayCronRunHistoryState
import ai.openclaw.app.GatewayCronRunSummary
import ai.openclaw.app.GatewayCronScheduleEdit
import ai.openclaw.app.MainViewModel
import ai.openclaw.app.reconcileRestoredAction
import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.i18n.resolveNativeText
import ai.openclaw.app.i18n.resolveNativeTextResource
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawPrimaryButton
import ai.openclaw.app.ui.design.ClawSecondaryButton
import ai.openclaw.app.ui.design.ClawSegmentedControl
import ai.openclaw.app.ui.design.ClawSlidingTabs
import ai.openclaw.app.ui.design.ClawTextField
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.ClawTopBarBackIcon
import ai.openclaw.app.ui.design.ClawTopBarButtonTopInset
import ai.openclaw.app.ui.design.ClawTopBarContentHeight
import ai.openclaw.app.ui.design.MiuixGroup
import ai.openclaw.app.ui.design.MiuixGroupLabel
import ai.openclaw.app.ui.design.MiuixSwitchRow
import ai.openclaw.app.ui.design.clawBackdropTopBar
import ai.openclaw.app.ui.design.clawTopBarLargeTitleStyle
import ai.openclaw.app.ui.design.clawTopBarMetrics
import ai.openclaw.app.ui.design.clawTopBarTitleStyle
import ai.openclaw.app.ui.design.rememberClawBackdrop
import ai.openclaw.app.ui.design.rememberClawHaptics
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Refresh as MiuixRefresh

private enum class AutomationTab(
  val label: String,
) {
  Jobs("我的自动化"),
  Runs("运行记录"),
}

private val AutomationCardShape = RoundedCornerShape(24.dp)

@Composable
internal fun AutomationSettingsScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
) {
  var selectedJobId by rememberSaveable { mutableStateOf<String?>(null) }
  val cronJobs by viewModel.cronJobs.collectAsState()
  Box(modifier = Modifier.fillMaxSize()) {
    AutomationLandingScreen(
      viewModel = viewModel,
      onBack = onBack,
      onOpenJob = { selectedJobId = it },
    )
    selectedJobId?.let { jobId ->
      AutomationJobEditorSheet(
        viewModel = viewModel,
        jobId = jobId,
        jobName = cronJobs.firstOrNull { it.id == jobId }?.name,
        onDismiss = { selectedJobId = null },
      )
    }
  }
}

@Composable
private fun AutomationLandingScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
  onOpenJob: (String) -> Unit,
) {
  val colors = ClawTheme.colors
  val isConnected by viewModel.isConnected.collectAsState()
  val cronJobs by viewModel.cronJobs.collectAsState()
  val cronRefreshing by viewModel.cronRefreshing.collectAsState()
  val cronErrorText by viewModel.cronErrorText.collectAsState()
  val allRunsState by viewModel.cronAllRunsState.collectAsState()
  val actionState by viewModel.cronActionState.collectAsState()
  val operatorAdminScopeAvailable by viewModel.operatorAdminScopeAvailable.collectAsState()
  val busy = actionState is GatewayCronActionState.Running
  var tabName by rememberSaveable { mutableStateOf(AutomationTab.Jobs.name) }
  val tab = AutomationTab.valueOf(tabName)
  val jobsListState = rememberLazyListState()
  val runsListState = rememberLazyListState()
  val backdrop = rememberClawBackdrop()
  val metrics = clawTopBarMetrics()
  val density = LocalDensity.current
  val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topBarHeight = statusBarHeight + ClawTopBarContentHeight
  val landingTitleHeight = metrics.largeTitleLineHeightDp
  val landingHeaderBlockHeight = landingTitleHeight + 14.dp + 42.dp
  val landingContentTop = topBarHeight + landingHeaderBlockHeight + 14.dp
  val capsuleRestTop = landingTitleHeight + 14.dp
  val landingHeaderBlockPx = with(density) { landingHeaderBlockHeight.toPx() }
  val capsuleDockTravelPx = with(density) { (capsuleRestTop - 4.dp).toPx() }
  val collapsePx = with(density) { 54.dp.toPx() }
  val chromeOffsetThreshold = with(density) { 8.dp.toPx() }

  LaunchedEffect(isConnected) {
    if (isConnected) viewModel.refreshCronJobs()
  }
  LaunchedEffect(isConnected, tab) {
    if (isConnected && tab == AutomationTab.Runs) viewModel.refreshAllCronRunHistory()
  }

  val activeListState = if (tab == AutomationTab.Jobs) jobsListState else runsListState
  val scrollOffsetPx by
    remember(activeListState) {
      derivedStateOf {
        if (activeListState.firstVisibleItemIndex > 0) Int.MAX_VALUE / 4 else activeListState.firstVisibleItemScrollOffset
      }
    }
  val scrollProgress = (scrollOffsetPx / collapsePx).coerceIn(0f, 1f)
  val bigTitleAlpha = (1f - scrollProgress / 0.5f).coerceIn(0f, 1f)
  val chromeShown = scrollOffsetPx > chromeOffsetThreshold
  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (chromeShown) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "automationTopChrome",
    )
  val topTitleAlpha by
    animateFloatAsState(
      targetValue = if (scrollProgress > 0.42f) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "automationTopTitle",
    )
  val landingTitleOffsetPx = -minOf(scrollOffsetPx.toFloat(), landingHeaderBlockPx).roundToInt()
  val landingCapsuleOffsetPx = -minOf(scrollOffsetPx.toFloat(), capsuleDockTravelPx).roundToInt()
  val refreshing = if (tab == AutomationTab.Jobs) cronRefreshing else allRunsState.loading
  val onRefresh: () -> Unit = {
    if (tab == AutomationTab.Jobs) viewModel.refreshCronJobs() else viewModel.refreshAllCronRunHistory()
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .layerBackdrop(backdrop)
          .background(colors.canvas),
    ) {
      val tabTransition = updateTransition(targetState = tab, label = "automationTabTransition")
      tabTransition.AnimatedContent(
        modifier = Modifier.fillMaxSize().clipToBounds(),
        transitionSpec = { automationTabTransition(targetState.ordinal > initialState.ordinal) },
      ) { pageTab ->
        val pageBlurProgress by
          tabTransition.animateFloat(
            transitionSpec = { tween(durationMillis = 260, easing = FastOutSlowInEasing) },
            label = "automationTabBlur",
          ) { state -> if (state == pageTab) 0f else 1f }
        val pageBlur = pageBlurProgress.coerceIn(0f, 1f) * 8f
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .then(if (pageBlur > 0.25f) Modifier.blur(pageBlur.dp) else Modifier),
        ) {
          when (pageTab) {
            AutomationTab.Jobs ->
              AutomationJobsPage(
                isConnected = isConnected,
                jobs = cronJobs,
                refreshing = cronRefreshing,
                errorText = cronErrorText,
                actionState = actionState,
                toggleEnabled = operatorAdminScopeAvailable && !busy,
                contentTop = landingContentTop,
                listState = jobsListState,
                onOpenJob = { onOpenJob(it.id) },
                onToggleJob = { job -> viewModel.setCronJobEnabled(job.id, !job.enabled) },
              )

            AutomationTab.Runs ->
              AutomationRunsPage(
                isConnected = isConnected,
                runsState = allRunsState,
                jobs = cronJobs,
                contentTop = landingContentTop,
                listState = runsListState,
              )
          }
        }
      }
    }

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(topBarHeight + 46.dp)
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
          text = "自动化",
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
            options = AutomationTab.entries.map(AutomationTab::label),
            selectedIndex = tab.ordinal,
            onSelect = { index -> tabName = AutomationTab.entries[index].name },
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
        ClawTopBarBackIcon(tint = colors.text)
      }
      ClawGlassTopBarButton(
        contentDescription = if (refreshing) nativeString("Refreshing") else nativeString("Refresh"),
        chromeAlpha = chromeAlpha,
        backdrop = backdrop,
        onClick = onRefresh,
        enabled = isConnected && !refreshing,
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(top = statusBarHeight + ClawTopBarButtonTopInset, end = metrics.buttonInset),
      ) {
        if (refreshing) {
          CircularProgressIndicator(
            modifier = Modifier.size(17.dp),
            color = colors.textMuted,
            strokeWidth = 2.dp,
          )
        } else {
          Icon(
            imageVector = MiuixIcons.Medium.MiuixRefresh,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (isConnected) colors.text else colors.textSubtle,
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
          text = "自动化",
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
}

private fun automationTabTransition(forward: Boolean): ContentTransform {
  val direction = if (forward) 1 else -1
  val slide = tween<IntOffset>(durationMillis = 300, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))
  return (slideInHorizontally(animationSpec = slide) { width -> width * direction } + fadeIn(tween(200))) togetherWith
    (slideOutHorizontally(animationSpec = slide) { width -> -width * direction } + fadeOut(tween(160)))
}

@Composable
private fun AutomationJobsPage(
  isConnected: Boolean,
  jobs: List<GatewayCronJobSummary>,
  refreshing: Boolean,
  errorText: String?,
  actionState: GatewayCronActionState,
  toggleEnabled: Boolean,
  contentTop: androidx.compose.ui.unit.Dp,
  listState: LazyListState,
  onOpenJob: (GatewayCronJobSummary) -> Unit,
  onToggleJob: (GatewayCronJobSummary) -> Unit,
) {
  val colors = ClawTheme.colors
  val notice = actionState as? GatewayCronActionState.Notice
  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (!isConnected) {
      item(key = "disconnected") {
        AutomationNoticeCard(text = "连接网关后才能查看自动化。")
      }
    }
    errorText?.let { error ->
      item(key = "error") {
        AutomationNoticeCard(text = error, color = colors.warning)
      }
    }
    notice?.let { value ->
      item(key = "notice") {
        AutomationNoticeCard(
          text = value.message.resolveNativeText(),
          color =
            when (value.kind) {
              GatewayCronNoticeKind.Success -> colors.success
              GatewayCronNoticeKind.Warning -> colors.warning
              GatewayCronNoticeKind.Error -> colors.danger
            },
        )
      }
    }
    if (isConnected && jobs.isEmpty() && !refreshing) {
      item(key = "empty") {
        AutomationEmptyCard(title = "暂无自动化任务", body = "网关定时任务会自动显示在这里。")
      }
    }
    items(jobs, key = { it.id }) { job ->
      AutomationJobCard(
        job = job,
        refreshing = refreshing,
        toggleEnabled = toggleEnabled,
        onClick = { onOpenJob(job) },
        onToggle = { onToggleJob(job) },
      )
    }
  }
}

@Composable
private fun AutomationJobCard(
  job: GatewayCronJobSummary,
  refreshing: Boolean,
  toggleEnabled: Boolean,
  onClick: () -> Unit,
  onToggle: () -> Unit,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  val interaction = remember { MutableInteractionSource() }
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(AutomationCardShape)
        .background(colors.surface)
        .clickable(interactionSource = interaction, indication = null) {
          haptics.tap()
          onClick()
        }.padding(16.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        AutomationReveal(
          contentKey = listOf(job.name, job.enabled, job.scheduleLabel, job.lastRunAtMs, job.nextRunAtMs),
          refreshing = refreshing,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = job.name,
              style = ClawTheme.type.body.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
              color = colors.text,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "执行时间：${job.lastRunAtMs?.let(::formatCronTimestamp) ?: job.scheduleLabel.resolveNativeText()}",
              style = ClawTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
              color = colors.textMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "下次执行：${job.nextRunAtMs?.let { time -> "${formatCronTimestamp(time)}（${formatCronWake(time)}）" } ?: nativeString("None")}",
              style = ClawTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
              color = colors.textMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
      Switch(
        checked = job.enabled,
        onCheckedChange = { onToggle() },
        enabled = toggleEnabled,
      )
    }
  }
}

@Composable
private fun AutomationRunsPage(
  isConnected: Boolean,
  runsState: ai.openclaw.app.GatewayCronAllRunsState,
  jobs: List<GatewayCronJobSummary>,
  contentTop: androidx.compose.ui.unit.Dp,
  listState: LazyListState,
) {
  val colors = ClawTheme.colors
  val jobNames = remember(jobs) { jobs.associate { it.id to it.name } }
  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (!isConnected) {
      item(key = "disconnected") {
        AutomationNoticeCard(text = "连接网关后才能查看运行记录。")
      }
    }
    runsState.error?.let { error ->
      item(key = "error") {
        AutomationNoticeCard(text = error, color = colors.warning)
      }
    }
    if (isConnected && runsState.runs.isEmpty() && runsState.loading) {
      item(key = "loading") { AutomationNoticeCard(text = "正在加载运行记录…") }
    }
    if (isConnected && runsState.runs.isEmpty() && !runsState.loading && runsState.error == null) {
      item(key = "empty") {
        AutomationEmptyCard(title = "暂无运行记录", body = "自动化执行完成后会显示在这里。")
      }
    }
    items(
      items = runsState.runs,
      key = { run -> "${run.runId ?: run.ts}-${run.jobId.orEmpty()}-${run.ts}" },
    ) { run ->
      AutomationRunCard(
        run = run,
        jobName = run.jobName?.takeIf { it.isNotBlank() } ?: run.jobId?.let(jobNames::get),
        refreshing = runsState.loading,
      )
    }
  }
}

@Composable
private fun AutomationRunCard(
  run: GatewayCronRunSummary,
  jobName: String?,
  refreshing: Boolean,
) {
  val colors = ClawTheme.colors
  val statusColor =
    when (run.status?.lowercase()) {
      "ok" -> colors.success
      "error" -> colors.danger
      "skipped" -> colors.warning
      else -> colors.textSubtle
    }
  val title = "${jobName ?: "自动化"} · ${automationRunStatusLabel(run.status)}"
  val detail = run.error?.trim()?.takeIf { it.isNotEmpty() } ?: run.summary?.trim()?.takeIf { it.isNotEmpty() }
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(colors.surface)
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(
        modifier =
          Modifier
            .padding(top = 7.dp)
            .size(8.dp)
            .clip(CircleShape)
            .background(statusColor),
      )
      AutomationReveal(
        contentKey = listOf(run.ts, run.status, run.durationMs, run.deliveryStatus, run.summary, run.error),
        refreshing = refreshing,
        modifier = Modifier.weight(1f),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = title,
              style = ClawTheme.type.body.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
              color = colors.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = automationRunClock(run.ts),
              style = ClawTheme.type.caption.copy(fontSize = 13.sp),
              color = colors.textMuted,
              maxLines = 1,
            )
          }
          val overview = automationRunOverview(run)
          if (overview.isNotEmpty()) {
            Text(
              text = overview,
              style = ClawTheme.type.body.copy(fontSize = 14.sp, lineHeight = 19.sp),
              color = colors.textMuted,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (detail != null) {
            Text(
              text = detail,
              style = ClawTheme.type.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
              color = colors.text,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AutomationNoticeCard(
  text: String,
  color: Color = ClawTheme.colors.textMuted,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(ClawTheme.colors.surface)
        .padding(horizontal = 16.dp, vertical = 14.dp),
  ) {
    Text(text = text, style = ClawTheme.type.body, color = color)
  }
}

@Composable
private fun AutomationEmptyCard(
  title: String,
  body: String,
) {
  val colors = ClawTheme.colors
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(AutomationCardShape)
        .background(colors.surface)
        .padding(horizontal = 16.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = title,
      style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
      color = colors.text,
    )
    Text(text = body, style = ClawTheme.type.body.copy(fontSize = 14.sp), color = colors.textMuted)
  }
}

@Composable
private fun AutomationReveal(
  contentKey: Any?,
  refreshing: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val reveal = remember { Animatable(1f) }
  LaunchedEffect(contentKey) {
    reveal.snapTo(0f)
    reveal.animateTo(1f, animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing))
  }
  val refreshBlur by
    animateFloatAsState(
      targetValue = if (refreshing) 3f else 0f,
      animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
      label = "automationCardRefreshBlur",
    )
  val alpha = if (refreshing) 0.72f else reveal.value
  val blurDp = maxOf((1f - reveal.value) * 6f, refreshBlur)
  Box(
    modifier =
      modifier
        .graphicsLayer { this.alpha = alpha }
        .then(if (blurDp > 0.25f) Modifier.blur(blurDp.dp) else Modifier),
  ) {
    content()
  }
}

@Composable
private fun AutomationJobEditorSheet(
  viewModel: MainViewModel,
  jobId: String,
  jobName: String?,
  onDismiss: () -> Unit,
) {
  fun leaveDetail() {
    viewModel.cronEditorDraftMemory.clear(jobId)
    viewModel.dismissCronActionNotice(jobId)
    onDismiss()
  }
  val colors = ClawTheme.colors
  val detailState by viewModel.cronJobDetailState.collectAsState()
  val actionState by viewModel.cronActionState.collectAsState()
  val pendingCronRunJobIds by viewModel.pendingCronRunJobIds.collectAsState()
  val operatorAdminScopeAvailable by viewModel.operatorAdminScopeAvailable.collectAsState()
  val isConnected by viewModel.isConnected.collectAsState()
  val activity = LocalActivity.current
  val wakeMenuState = rememberClawMorphMenuState()
  val wakeTrigger = rememberClawMorphTrigger(wakeMenuState)

  DisposableEffect(activity, viewModel, jobId) {
    onDispose {
      viewModel.clearCronJobDetail()
      if (cronDetailDisposalClearsTransientState(activity?.isChangingConfigurations == true)) {
        viewModel.cronEditorDraftMemory.clear(jobId)
        viewModel.dismissCronActionNotice(jobId)
      }
    }
  }
  LaunchedEffect(isConnected, jobId) {
    if (isConnected) viewModel.loadCronJobDetail(jobId)
  }

  val current = (detailState as? GatewayCronJobDetailState.Loaded)?.job?.takeIf { it.id == jobId }
  var editorDraft by remember(viewModel, jobId) { mutableStateOf(viewModel.cronEditorDraftMemory.get(jobId)) }
  var restoredDraftNeedsActionCheck by remember(viewModel, jobId) {
    mutableStateOf(editorDraft?.savePending == true)
  }
  fun updateEditorDraft(value: CronEditorDraftState?) {
    editorDraft = value
    viewModel.cronEditorDraftMemory.set(jobId, value)
  }
  LaunchedEffect(isConnected, actionState, restoredDraftNeedsActionCheck) {
    if (restoredDraftNeedsActionCheck) {
      updateEditorDraft(
        editorDraft?.reconcileRestoredAction(
          isConnected = isConnected,
          jobId = jobId,
          actionState = actionState,
        ),
      )
      restoredDraftNeedsActionCheck = false
    }
  }
  LaunchedEffect(isConnected) {
    if (!isConnected) updateEditorDraft(editorDraft?.saveAborted())
  }
  LaunchedEffect(current) {
    current?.let { job -> updateEditorDraft(editorDraft?.observeJob(job) ?: CronEditorDraftState.from(job)) }
  }
  LaunchedEffect(actionState, current) {
    val notice = actionState as? GatewayCronActionState.Notice
    if (notice?.id == jobId) {
      val observed = editorDraft?.observeSaveNotice(notice.kind)
      updateEditorDraft(
        current?.let { job -> observed?.observeJob(job) ?: CronEditorDraftState.from(job) } ?: observed,
      )
    }
  }
  val loading = (detailState as? GatewayCronJobDetailState.Loading)?.id == jobId
  val errorText = (detailState as? GatewayCronJobDetailState.Error)?.takeIf { it.id == jobId }?.message
  val deleted = (actionState as? GatewayCronActionState.Notice)?.takeIf { it.id == jobId }?.deleted == true

  val busy = actionState is GatewayCronActionState.Running
  val draft = editorDraft ?: current?.let(CronEditorDraftState::from)
  val editorEnabled =
    current != null &&
      operatorAdminScopeAvailable &&
      !busy &&
      draft?.savePending != true &&
      draft?.saveSucceeded != true
  val actionEnabled = operatorAdminScopeAvailable && !busy && draft?.requiresResolution != true
  val canConfirm =
    current != null &&
      draft != null &&
      editorEnabled &&
      draft.isDirty &&
      !draft.hasIncomingConflict &&
      !draft.savePending &&
      !draft.saveSucceeded
  val runPending = jobId in pendingCronRunJobIds
  val commandCwdLocked = current?.payloadCommandCwd != null

  val onEditorDraftChange: (CronEditorDraftState) -> Unit = { updateEditorDraft(it) }
  var showDeleteConfirmation by remember(jobId) { mutableStateOf(false) }
  var promptEditorOpen by remember(jobId) { mutableStateOf(false) }
  var promptDraft by remember(jobId) { mutableStateOf("") }
  var payloadEditorOpen by remember(jobId) { mutableStateOf(false) }
  var modelDraft by remember(jobId) { mutableStateOf("") }
  var thinkingDraft by remember(jobId) { mutableStateOf("") }
  var cwdDraft by remember(jobId) { mutableStateOf("") }

  PlacementSheetFrame(
    contentKey = "automation-edit-$jobId",
    title = "编辑自动化",
    canGoBack = false,
    onBack = {},
    onDismiss = ::leaveDetail,
    dismissSignal = if (deleted) 1 else 0,
    actionIcon = Icons.Default.Check,
    actionDescription = "确定",
    actionEnabled = canConfirm,
    actionLoading = draft?.savePending == true,
    onAction = {
      val job = current
      val activeDraft = draft
      if (job != null && activeDraft != null && canConfirm) {
        updateEditorDraft(activeDraft.saveStarted())
        viewModel.updateCronJob(original = job, edit = activeDraft.edit)
      }
    },
    overlayContent = { sheetBackdrop ->
      ClawMorphMenuOverlay(
        state = wakeMenuState,
        onDismissRequest = { wakeMenuState.dismiss() },
        backdrop = sheetBackdrop,
        modifier = Modifier.fillMaxSize(),
      )
    },
  ) {
    when {
      !isConnected -> {
        AutomationNoticeCard(text = "连接网关后才能编辑自动化。")
      }

      errorText != null -> {
        AutomationNoticeCard(text = errorText.resolveNativeTextResource(), color = colors.warning)
      }

      current == null || draft == null -> {
        AutomationNoticeCard(text = if (loading) "正在加载自动化…" else "自动化未加载。")
      }

      else -> {
        val edit = draft.edit
        val notice = (actionState as? GatewayCronActionState.Notice)?.takeIf { it.id == current.id }
        notice?.let { value ->
          AutomationNoticeCard(
            text = value.message.resolveNativeText(),
            color =
              when (value.kind) {
                GatewayCronNoticeKind.Success -> colors.success
                GatewayCronNoticeKind.Warning -> colors.warning
                GatewayCronNoticeKind.Error -> colors.danger
              },
          )
        }
        if (!operatorAdminScopeAvailable) {
          AutomationNoticeCard(
            text = "需要管理员权限（operator.admin）才能修改自动化。请使用网关共享令牌重新连接，或从已有的管理员客户端批准权限升级。",
            color = colors.warning,
          )
        }
        if (draft.requiresResolution) {
          AutomationNoticeCard(
            text =
              if (draft.hasIncomingConflict) {
                "编辑期间此自动化已在网关更新。请恢复到最新的网关版本后再保存。"
              } else {
                "运行、删除或刷新前，请先保存或恢复你的修改。"
              },
            color = colors.warning,
          )
        }

        AutomationNameCard(
          value = edit.name,
          enabled = editorEnabled,
          onValueChange = { onEditorDraftChange(draft.withEdit(edit.copy(name = it))) },
        )

        MiuixGroup {
          MiuixSwitchRow(
            title = "启用",
            checked = edit.enabled,
            onCheckedChange = { onEditorDraftChange(draft.withEdit(edit.copy(enabled = it))) },
            reserveIconSpace = false,
            enabled = editorEnabled,
          )
          if (edit.schedule is GatewayCronScheduleEdit.At) {
            MiuixSwitchRow(
              title = "运行后删除",
              checked = edit.deleteAfterRun,
              onCheckedChange = { onEditorDraftChange(draft.withEdit(edit.copy(deleteAfterRun = it))) },
              reserveIconSpace = false,
              enabled = editorEnabled,
            )
          }
        }

        MiuixGroup {
          when (val schedule = edit.schedule) {
            is GatewayCronScheduleEdit.At -> {
              AutomationValueFieldRow(
                title = "运行时间",
                value = schedule.at,
                placeholder = "ISO 时间",
                enabled = editorEnabled,
                onValueChange = { onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(at = it)))) },
              )
            }

            is GatewayCronScheduleEdit.Every -> {
              AutomationValueFieldRow(
                title = "间隔（毫秒）",
                value = schedule.everyMs,
                placeholder = "毫秒",
                enabled = editorEnabled,
                digitsOnly = true,
                onValueChange = { onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(everyMs = it)))) },
              )
              AutomationValueFieldRow(
                title = "锚点（可选）",
                value = schedule.anchorMs,
                placeholder = "毫秒",
                enabled = editorEnabled,
                digitsOnly = true,
                onValueChange = { onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(anchorMs = it)))) },
              )
            }

            is GatewayCronScheduleEdit.Cron -> {
              AutomationValueFieldRow(
                title = "Cron 表达式",
                value = schedule.expression,
                placeholder = "0 9 * * *",
                enabled = editorEnabled,
                onValueChange = {
                  onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(expression = it))))
                },
              )
              AutomationValueFieldRow(
                title = "时区",
                value = schedule.timezone,
                placeholder = "Asia/Shanghai",
                enabled = editorEnabled,
                onValueChange = { onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(timezone = it)))) },
              )
              AutomationValueFieldRow(
                title = "错峰（毫秒）",
                value = schedule.staggerMs,
                placeholder = "0",
                enabled = editorEnabled,
                digitsOnly = true,
                onValueChange = {
                  onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(staggerMs = it))))
                },
              )
            }

            is GatewayCronScheduleEdit.OnExit -> {
              AutomationValueFieldRow(
                title = "监控命令",
                value = schedule.command,
                placeholder = "命令",
                enabled = editorEnabled,
                onValueChange = { onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(command = it)))) },
              )
              AutomationValueFieldRow(
                title = "工作目录",
                value = schedule.cwd,
                placeholder = "可选路径",
                enabled = editorEnabled,
                onValueChange = { onEditorDraftChange(draft.withEdit(edit.withSchedule(schedule.copy(cwd = it)))) },
              )
            }
          }
          val wakeModeOptions = cronWakeModeOptions()
          MiuixValueRow(
            title = "唤醒方式",
            value = cronWakeModeLabel(edit.wakeMode),
            reserveIconSpace = false,
            trailingIcon = Icons.Default.UnfoldMore,
            trailingModifier = wakeTrigger.modifier,
            onClick =
              if (editorEnabled) {
                {
                  wakeTrigger.open(origin = TransformOrigin(1f, 0f), panelWidth = 200.dp) {
                    wakeModeOptions.forEach { option ->
                      ClawGlassMenuItem(
                        label = option.label,
                        selected = option.code == edit.wakeMode,
                        onClick = { onEditorDraftChange(draft.withEdit(edit.copy(wakeMode = option.code))) },
                      )
                    }
                  }
                }
              } else {
                null
              },
          )
          AutomationValueFieldRow(
            title = "会话目标",
            value = edit.sessionTarget,
            placeholder = "main / isolated",
            enabled = editorEnabled,
            onValueChange = { onEditorDraftChange(draft.withEdit(edit.copy(sessionTarget = it))) },
          )
        }

        AutomationDescriptionCard(
          value = edit.description,
          enabled = editorEnabled,
          onValueChange = { onEditorDraftChange(draft.withEdit(edit.copy(description = it))) },
        )

        MiuixGroup {
          val promptTitle = automationPromptRowTitle(edit.payload)
          val promptText = automationPayloadText(edit.payload)
          AutomationPromptRow(
            title = promptTitle,
            text = promptText,
            enabled = editorEnabled,
            onClick = {
              promptDraft = promptText
              promptEditorOpen = true
            },
          )
          if (edit.payload is GatewayCronPayloadEdit.AgentTurn) {
            val payload = edit.payload
            AutomationPromptRow(
              title = "载荷 · 智能体回合",
              text = "模型：${payload.model.ifBlank { "默认" }}\n思考：${payload.thinking.ifBlank { "默认" }}",
              enabled = editorEnabled,
              onClick = {
                modelDraft = payload.model
                thinkingDraft = payload.thinking
                payloadEditorOpen = true
              },
            )
          } else if (edit.payload is GatewayCronPayloadEdit.Command) {
            val payload = edit.payload
            AutomationPromptRow(
              title = "载荷 · 命令",
              text = "工作目录：${payload.cwd.ifBlank { "未设置" }}",
              enabled = editorEnabled,
              onClick = {
                cwdDraft = payload.cwd
                payloadEditorOpen = true
              },
            )
          }
        }

        AutomationActionRow(
          title = if (runPending) "等待运行" else "立即运行",
          icon = Icons.Default.PlayArrow,
          enabled = actionEnabled && !runPending,
          onClick = { viewModel.runCronJob(current.id) },
        )
        if (draft.requiresResolution) {
          AutomationActionRow(
            title = "恢复修改",
            icon = Icons.Default.Refresh,
            enabled = !busy && !draft.savePending && !draft.saveSucceeded,
            onClick = { onEditorDraftChange(CronEditorDraftState.from(current)) },
          )
        }
        AutomationActionRow(
          title = "删除自动化",
          icon = Icons.Default.Delete,
          enabled = actionEnabled,
          tint = colors.danger,
          onClick = { showDeleteConfirmation = true },
        )
      }
    }
  }

  if (showDeleteConfirmation && current != null) {
    FoldAwarePrompt(
      onDismissRequest = { showDeleteConfirmation = false },
      title = "删除自动化？",
      text = {
        Text(
          text = "这会从网关永久移除此自动化及其调度计划。",
          style = ClawTheme.type.body,
          color = ClawTheme.colors.textMuted,
        )
      },
      actions = {
        ClawSecondaryButton(text = "取消", onClick = { showDeleteConfirmation = false })
        ClawPrimaryButton(
          text = "删除",
          onClick = {
            showDeleteConfirmation = false
            viewModel.deleteCronJob(current.id)
          },
        )
      },
    )
  }
  if (promptEditorOpen && draft != null) {
    val edit = draft.edit
    val readOnlyPrompt = edit.payload is GatewayCronPayloadEdit.ReadOnlyScript
    FoldAwarePrompt(
      onDismissRequest = { promptEditorOpen = false },
      title = automationPromptRowTitle(edit.payload),
      text = {
        ClawTextField(
          value = promptDraft,
          onValueChange = { promptDraft = it },
          placeholder = "输入提示词",
          enabled = editorEnabled && !readOnlyPrompt,
          minLines = 5,
          modifier = Modifier.fillMaxWidth(),
        )
        if (readOnlyPrompt) {
          Text(
            text = "脚本载荷保持原样。请使用 CLI 编辑此脚本。",
            style = ClawTheme.type.caption,
            color = ClawTheme.colors.textMuted,
          )
        }
      },
      actions = {
        ClawSecondaryButton(text = "取消", onClick = { promptEditorOpen = false })
        ClawPrimaryButton(
          text = "完成",
          enabled = editorEnabled && !readOnlyPrompt,
          onClick = {
            onEditorDraftChange(
              draft.withEdit(edit.copy(payload = automationPayloadWithText(edit.payload, promptDraft))),
            )
            promptEditorOpen = false
          },
        )
      },
    )
  }
  if (payloadEditorOpen && draft != null) {
    val edit = draft.edit
    val isCommand = edit.payload is GatewayCronPayloadEdit.Command
    FoldAwarePrompt(
      onDismissRequest = { payloadEditorOpen = false },
      title = if (isCommand) "载荷 · 命令" else "载荷 · 智能体回合",
      text = {
        if (isCommand) {
          ClawTextField(
            value = cwdDraft,
            onValueChange = { cwdDraft = it },
            placeholder = "可选工作目录",
            enabled = editorEnabled && !commandCwdLocked,
            modifier = Modifier.fillMaxWidth(),
          )
        } else {
          ClawTextField(
            value = modelDraft,
            onValueChange = { modelDraft = it },
            placeholder = "可选模型覆盖",
            enabled = editorEnabled,
            modifier = Modifier.fillMaxWidth(),
          )
          ClawTextField(
            value = thinkingDraft,
            onValueChange = { thinkingDraft = it },
            placeholder = "可选思考级别覆盖",
            enabled = editorEnabled,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      actions = {
        ClawSecondaryButton(text = "取消", onClick = { payloadEditorOpen = false })
        ClawPrimaryButton(
          text = "完成",
          enabled = editorEnabled,
          onClick = {
            val payload =
              when (val currentPayload = edit.payload) {
                is GatewayCronPayloadEdit.AgentTurn ->
                  currentPayload.copy(model = modelDraft.trim(), thinking = thinkingDraft.trim())
                is GatewayCronPayloadEdit.Command ->
                  currentPayload.copy(
                    cwd = if (!commandCwdLocked) cwdDraft.trim() else currentPayload.cwd,
                  )
                else -> currentPayload
              }
            onEditorDraftChange(draft.withEdit(edit.copy(payload = payload)))
            payloadEditorOpen = false
          },
        )
      },
    )
  }
}


@Composable
private fun AutomationNameCard(
  value: String,
  enabled: Boolean,
  onValueChange: (String) -> Unit,
) {
  val colors = ClawTheme.colors
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(colors.surface)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(modifier = Modifier.weight(1f)) {
      if (value.isEmpty()) {
        Text(
          text = "自动化名称",
          style = ClawTheme.type.body.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
          color = colors.textSubtle,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        textStyle =
          ClawTheme.type.body.copy(
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) colors.text else colors.textSubtle,
          ),
        cursorBrush = SolidColor(colors.text),
      )
    }
    if (value.isNotEmpty() && enabled) {
      val haptics = rememberClawHaptics()
      Box(
        modifier =
          Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(colors.surfacePressed)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {
              haptics.tap()
              onValueChange("")
            },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "清除名称",
          modifier = Modifier.size(15.dp),
          tint = colors.textMuted,
        )
      }
    }
  }
}

@Composable
private fun AutomationDescriptionCard(
  value: String,
  enabled: Boolean,
  onValueChange: (String) -> Unit,
) {
  val colors = ClawTheme.colors
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(colors.surface)
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(text = "描述", style = ClawTheme.type.caption, color = colors.textMuted)
    Box(modifier = Modifier.fillMaxWidth()) {
      if (value.isEmpty()) {
        Text(
          text = "请输入描述",
          style = ClawTheme.type.body.copy(fontSize = 17.sp),
          color = colors.textSubtle,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        textStyle =
          ClawTheme.type.body.copy(
            fontSize = 17.sp,
            color = if (enabled) colors.text else colors.textSubtle,
          ),
        cursorBrush = SolidColor(colors.text),
      )
    }
  }
}

@Composable
private fun AutomationValueFieldRow(
  title: String,
  value: String,
  placeholder: String,
  enabled: Boolean,
  onValueChange: (String) -> Unit,
  digitsOnly: Boolean = false,
) {
  val colors = ClawTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = title,
      style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
      color = if (enabled) colors.text else colors.textSubtle,
      maxLines = 1,
      modifier = Modifier.weight(1f),
    )
    Box(
      modifier =
        Modifier
          .widthIn(min = 88.dp, max = 200.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.canvas)
          .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      if (value.isEmpty()) {
        Text(
          text = placeholder,
          style = ClawTheme.type.body.copy(fontSize = 15.sp, textAlign = TextAlign.End),
          color = colors.textSubtle,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      BasicTextField(
        value = value,
        onValueChange = { next -> onValueChange(if (digitsOnly) next.filter(Char::isDigit) else next) },
        enabled = enabled,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        textStyle =
          ClawTheme.type.body.copy(
            fontSize = 15.sp,
            textAlign = TextAlign.End,
            color = if (enabled) colors.text else colors.textSubtle,
          ),
        cursorBrush = SolidColor(colors.text),
      )
    }
  }
}

@Composable
private fun AutomationActionRow(
  title: String,
  icon: ImageVector,
  enabled: Boolean,
  tint: Color = ClawTheme.colors.text,
  onClick: () -> Unit,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(colors.surface)
        .clickable(
          enabled = enabled,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {
          haptics.tap()
          onClick()
        }.padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      modifier = Modifier.size(20.dp),
      tint = if (enabled) tint else colors.textSubtle,
    )
    Text(
      text = title,
      style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
      color = if (enabled) tint else colors.textSubtle,
    )
  }
}

@Composable
private fun AutomationPromptRow(
  title: String,
  text: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val colors = ClawTheme.colors
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = title,
        style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
        color = if (enabled) colors.text else colors.textSubtle,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = text.ifBlank { "未设置" },
        style = ClawTheme.type.body.copy(fontSize = 14.sp, lineHeight = 19.sp),
        color = colors.textMuted,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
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

private fun automationPromptRowTitle(payload: GatewayCronPayloadEdit): String =
  when (payload) {
    is GatewayCronPayloadEdit.AgentTurn -> "智能体提示词"
    is GatewayCronPayloadEdit.SystemEvent -> "载荷文本"
    is GatewayCronPayloadEdit.Command -> "载荷 · 命令参数"
    is GatewayCronPayloadEdit.ReadOnlyScript -> "载荷 · 脚本"
  }

private fun automationPayloadText(payload: GatewayCronPayloadEdit): String =
  when (payload) {
    is GatewayCronPayloadEdit.AgentTurn -> payload.message
    is GatewayCronPayloadEdit.SystemEvent -> payload.text
    is GatewayCronPayloadEdit.Command -> payload.argvJson
    is GatewayCronPayloadEdit.ReadOnlyScript -> payload.script
  }

private fun automationPayloadWithText(
  payload: GatewayCronPayloadEdit,
  text: String,
): GatewayCronPayloadEdit =
  when (payload) {
    is GatewayCronPayloadEdit.AgentTurn -> payload.copy(message = text)
    is GatewayCronPayloadEdit.SystemEvent -> payload.copy(text = text)
    is GatewayCronPayloadEdit.Command -> payload.copy(argvJson = text)
    is GatewayCronPayloadEdit.ReadOnlyScript -> payload
  }

private fun automationRunStatusLabel(status: String?): String =
  when (status?.lowercase()) {
    "ok" -> "已完成"
    "error" -> "失败"
    "skipped" -> "已跳过"
    else -> "未知"
  }

private fun automationRunClock(ts: Long): String = formatCronClock(ts)

private fun formatCronClock(ts: Long): String =
  SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))

private fun automationRunOverview(run: GatewayCronRunSummary): String =
  buildList {
      run.durationMs?.let { ms ->
        add(
          if (ms >= 1000L) {
            if (ms % 1000L == 0L) "${ms / 1000L}秒" else String.format(Locale.US, "%.1f秒", ms / 1000.0)
          } else {
            "${ms}毫秒"
          },
        )
      }
      run.deliveryStatus?.takeIf { it.isNotBlank() }?.let { add(cronDeliveryStatusLabel(it)) }
      run.deliverySuppressionReason?.takeIf { it.isNotBlank() }?.let { add("投递已抑制: $it") }
      run.model?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    .joinToString(" · ")
