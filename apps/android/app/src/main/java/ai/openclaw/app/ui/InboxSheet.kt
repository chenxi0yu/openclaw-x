package ai.openclaw.app.ui

import ai.openclaw.app.InboxNotification
import ai.openclaw.app.InboxNotificationKind
import ai.openclaw.app.InboxNotificationSource
import ai.openclaw.app.NodeRuntime
import ai.openclaw.app.inboxNotificationTimeLabel
import ai.openclaw.app.ui.chat.PlacementSheetFrame
import ai.openclaw.app.ui.design.ClawPlainIconButton
import ai.openclaw.app.ui.design.ClawScaffold
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.clawPressDrag
import ai.openclaw.app.ui.design.rememberClawHaptics
import ai.openclaw.app.ui.design.rememberClawPressDrag
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Alarm as MiuixAlarm
import top.yukonga.miuix.kmp.icon.extended.Help as MiuixHelp
import top.yukonga.miuix.kmp.icon.extended.Lock as MiuixLock
import top.yukonga.miuix.kmp.icon.extended.Messages as MiuixMessages
import top.yukonga.miuix.kmp.icon.extended.Report as MiuixReport
import top.yukonga.miuix.kmp.icon.extended.SearchDevice as MiuixSearchDevice
import top.yukonga.miuix.kmp.icon.extended.Update as MiuixUpdate
import kotlin.math.abs
import kotlin.math.pow

private enum class InboxTab(
  val label: String,
  val source: InboxNotificationSource,
) {
  Gateway("网关", InboxNotificationSource.Gateway),
  Node("节点", InboxNotificationSource.Node),
}

private sealed interface InboxTarget {
  data class Session(val sessionKey: String, val agentId: String?) : InboxTarget

  data class Settings(val route: SettingsRoute) : InboxTarget

  data class Web(val path: String) : InboxTarget
}

/** The phone's own page first; missing surfaces fall back to the Control UI WebView. */
private fun InboxNotification.target(): InboxTarget =
  when (kind) {
    InboxNotificationKind.Approval -> InboxTarget.Settings(SettingsRoute.Approvals)
    InboxNotificationKind.CronFailed,
    InboxNotificationKind.CronOverdue,
    -> InboxTarget.Settings(SettingsRoute.CronJobs)

    InboxNotificationKind.Finished,
    InboxNotificationKind.Question,
    -> sessionKey
      ?.trim()
      ?.takeIf(String::isNotEmpty)
      ?.let { InboxTarget.Session(it, agentId) }
      ?: InboxTarget.Web("/activity")

    InboxNotificationKind.TaskFailed -> InboxTarget.Web("/tasks")
    InboxNotificationKind.NodeMessage -> InboxTarget.Web("/activity")
    InboxNotificationKind.Update -> InboxTarget.Web("/settings/updates")
  }

/**
 * Gateway and node attention notifications in a HyperOS-style list. The frame is
 * the same card stack the workspace picker uses: blurred reveal, glass back,
 * drag-resize. A segmented slider swaps the two sources with a page slide.
 */
@Composable
internal fun InboxSheetHost(
  notifications: List<InboxNotification>,
  onDismiss: () -> Unit,
  onMarkRead: () -> Unit,
  onOpenSession: (String, String?) -> Unit,
  onOpenSettings: (SettingsRoute) -> Unit,
  onOpenWeb: (String) -> Unit,
  onDelete: (String) -> Unit,
) {
  var dismissSignal by remember { mutableIntStateOf(0) }

  fun open(target: InboxTarget) {
    dismissSignal += 1
    when (target) {
      is InboxTarget.Session -> onOpenSession(target.sessionKey, target.agentId)
      is InboxTarget.Settings -> onOpenSettings(target.route)
      is InboxTarget.Web -> onOpenWeb(target.path)
    }
  }

  PlacementSheetFrame(
    contentKey = "inbox",
    title = "收件箱",
    canGoBack = false,
    onBack = onDismiss,
    onDismiss = onDismiss,
    dismissSignal = dismissSignal,
    actionIcon = null,
    actionDescription = null,
    onAction = null,
  ) {
    var tab by rememberSaveable { mutableStateOf(InboxTab.Gateway) }
    // Opening the sheet (or a new arrival while it is open) clears the red dot.
    LaunchedEffect(notifications.firstOrNull()?.id) {
      if (notifications.any { !it.read }) onMarkRead()
    }
    InboxTabBar(selected = tab, onSelect = { tab = it })
    AnimatedContent(
      targetState = tab,
      transitionSpec = {
        val forward = targetState.ordinal > initialState.ordinal
        val slide =
          tween<IntOffset>(
            durationMillis = 280,
            easing = FastOutSlowInEasing,
          )
        (slideInHorizontally(animationSpec = slide) { width -> if (forward) width else -width } +
          fadeIn(tween(durationMillis = 200))) togetherWith
          (slideOutHorizontally(animationSpec = slide) { width -> if (forward) -width else width } +
            fadeOut(tween(durationMillis = 170)))
      },
      label = "inboxTabPage",
    ) { activeTab ->
      val items = notifications.filter { it.source == activeTab.source }
      val pageScope = rememberCoroutineScope()
      var removingIds by remember(activeTab) { mutableStateOf<Set<String>>(emptySet()) }
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (items.isEmpty()) {
          InboxEmptyCard(
            if (activeTab == InboxTab.Node) "节点暂无通知。" else "网关暂无通知。",
          )
        } else {
          items.forEach { notification ->
            AnimatedVisibility(
              visible = notification.id !in removingIds,
              exit =
                shrinkVertically(
                  animationSpec =
                    tween(
                      durationMillis = 260,
                      easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f),
                    ),
                ) + fadeOut(tween(durationMillis = 180)),
            ) {
              InboxNotificationCard(
                notification = notification,
                onClick = { notification.target().let(::open) },
                onSwipedAway = {
                  removingIds = removingIds + notification.id
                  pageScope.launch {
                    // Let the height collapse finish before the ledger drops the row.
                    delay(300)
                    onDelete(notification.id)
                  }
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun InboxTabBar(
  selected: InboxTab,
  onSelect: (InboxTab) -> Unit,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  BoxWithConstraints(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(42.dp)
        .clip(RoundedCornerShape(percent = 50))
        .background(colors.surface),
  ) {
    val thumbWidth = (maxWidth - 8.dp) / 2
    val thumbOffset by
      animateDpAsState(
        targetValue = if (selected == InboxTab.Gateway) 4.dp else 4.dp + thumbWidth,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "inboxTabThumb",
      )
    Box(
      modifier =
        Modifier
          .offset(x = thumbOffset, y = 4.dp)
          .width(thumbWidth)
          .height(34.dp)
          .clip(RoundedCornerShape(percent = 50))
          // 半透明滑块：底下白色的轨道微微透上来
          .background(colors.text.copy(alpha = 0.075f)),
    )
    Row(modifier = Modifier.fillMaxSize()) {
      InboxTab.entries.forEach { tab ->
        Box(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                haptics.tap()
                onSelect(tab)
              },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = tab.label,
            style =
              ClawTheme.type.body.copy(
                fontSize = 14.sp,
                fontWeight = if (selected == tab) FontWeight.SemiBold else FontWeight.Medium,
              ),
            color = if (selected == tab) colors.text else colors.textMuted,
          )
        }
      }
    }
  }
}

@Composable
private fun InboxEmptyCard(message: String) {
  val colors = ClawTheme.colors
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(smoothCardShape(28.dp))
        .background(colors.surface)
        .padding(horizontal = 16.dp, vertical = 30.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = message,
      style = ClawTheme.type.body,
      color = colors.textMuted,
    )
  }
}

@Composable
private fun InboxNotificationCard(
  notification: InboxNotification,
  onClick: () -> Unit,
  onSwipedAway: () -> Unit,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  val pressDrag = rememberClawPressDrag()
  val scope = rememberCoroutineScope()
  val dragOffset = remember { Animatable(0f) }
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .clawPressDrag(pressDrag)
          .graphicsLayer {
            translationX = dragOffset.value
            val progress =
              if (widthPx > 0f) (abs(dragOffset.value) / widthPx).coerceIn(0f, 1f) else 0f
            alpha = 1f - progress * 0.35f
          }
          .clip(smoothCardShape(28.dp))
          .background(colors.surface)
          .pointerInput(widthPx) {
            detectHorizontalDragGestures(
              onHorizontalDrag = { change, dragAmount ->
                change.consume()
                scope.launch { dragOffset.snapTo(dragOffset.value + dragAmount) }
              },
              onDragEnd = {
                val dismissed = abs(dragOffset.value) > widthPx * 0.28f
                val target =
                  if (dismissed) {
                    (if (dragOffset.value > 0f) 1f else -1f) * widthPx * 1.15f
                  } else {
                    0f
                  }
                scope.launch {
                  dragOffset.animateTo(
                    targetValue = target,
                    animationSpec =
                      tween(
                        durationMillis = if (dismissed) 200 else 240,
                        easing = FastOutSlowInEasing,
                      ),
                  )
                  if (dismissed) onSwipedAway()
                }
              },
              onDragCancel = {
                scope.launch {
                  dragOffset.animateTo(0f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
                }
              },
            )
          }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) {
            haptics.tap()
            onClick()
          }.then(pressDrag.modifier.then(pressDrag.gestureModifier))
          .padding(horizontal = 14.dp, vertical = 13.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(44.dp)
            .clip(smoothCardShape(18.dp))
            .background(notification.kind.tint()),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = notification.kind.glyph(),
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = notification.title,
            style = ClawTheme.type.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = inboxNotificationTimeLabel(notification.timestampMs),
            style = ClawTheme.type.caption.copy(fontSize = 12.sp),
            color = colors.textMuted,
            modifier = Modifier.padding(start = 8.dp),
          )
        }
        Text(
          text = notification.detail,
          style = ClawTheme.type.caption.copy(fontSize = 13.sp, lineHeight = 17.sp),
          color = colors.textMuted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/**
 * Full-screen Control UI fallback for notifications whose page has no native
 * Android surface (tasks, activity). Sits above the inbox card stack.
 */
@Composable
internal fun InboxWebOverlay(
  path: String,
  page: NodeRuntime.GatewayControlPage?,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  ClawScaffold(
    contentPadding =
      PaddingValues(
        start = ClawTheme.spacing.lg,
        top = 14.dp,
        end = ClawTheme.spacing.lg,
        bottom = 6.dp,
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().imePadding(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
      ) {
        ClawPlainIconButton(
          icon = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "返回",
          onClick = onBack,
        )
        Text(
          text = "Control UI",
          style = ClawTheme.type.title,
          color = ClawTheme.colors.text,
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
        val controlPage = page
        if (controlPage != null) {
          ControlUiWebView(
            page = controlPage,
            url = controlPage.baseUrl.trimEnd('/') + path,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
              text = "需要连接网关才能打开。",
              style = ClawTheme.type.body,
              color = ClawTheme.colors.textMuted,
            )
          }
        }
      }
    }
  }
}

private fun InboxNotificationKind.glyph(): ImageVector =
  when (this) {
    InboxNotificationKind.Approval -> MiuixIcons.Medium.MiuixLock
    InboxNotificationKind.Finished -> MiuixIcons.Medium.MiuixMessages
    InboxNotificationKind.Question -> MiuixIcons.Medium.MiuixHelp
    InboxNotificationKind.TaskFailed -> MiuixIcons.Medium.MiuixReport
    InboxNotificationKind.CronFailed -> MiuixIcons.Medium.MiuixAlarm
    InboxNotificationKind.CronOverdue -> MiuixIcons.Medium.MiuixAlarm
    InboxNotificationKind.NodeMessage -> MiuixIcons.Medium.MiuixSearchDevice
    InboxNotificationKind.Update -> MiuixIcons.Medium.MiuixUpdate
  }

private fun InboxNotificationKind.tint(): Color =
  when (this) {
    InboxNotificationKind.Approval -> Color(0xFFF2A93B)
    InboxNotificationKind.Finished -> Color(0xFF4F80F2)
    InboxNotificationKind.Question -> Color(0xFF7769F0)
    InboxNotificationKind.TaskFailed -> Color(0xFFE44E41)
    InboxNotificationKind.CronFailed -> Color(0xFFF0783C)
    InboxNotificationKind.CronOverdue -> Color(0xFFF2A93B)
    InboxNotificationKind.NodeMessage -> Color(0xFF2FB3A6)
    InboxNotificationKind.Update -> Color(0xFF62CB53)
  }

internal fun smoothCardShape(radius: Dp): Shape = InboxSmoothCornerShape(radius)

/** Same superellipse as the placement cards so both sheet families read as one system. */
private class InboxSmoothCornerShape(
  private val cornerRadius: Dp,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val radius =
      with(density) { cornerRadius.toPx() }
        .coerceIn(0f, minOf(size.width, size.height) / 2f)
    if (radius <= 0.5f) {
      return Outline.Rectangle(Rect(Offset.Zero, size))
    }
    val path = Path()
    fun superellipse(value: Float): Float =
      kotlin.math.sign(value) * abs(value).pow(0.5f)
    fun corner(
      cx: Float,
      cy: Float,
      startDeg: Float,
      endDeg: Float,
      first: Boolean,
    ) {
      val steps = 12
      for (index in 0..steps) {
        val angle =
          Math.toRadians(
            (startDeg + (endDeg - startDeg) * index / steps).toDouble(),
          ).toFloat()
        val x = cx + radius * superellipse(kotlin.math.cos(angle))
        val y = cy + radius * superellipse(kotlin.math.sin(angle))
        if (first && index == 0) path.moveTo(x, y) else path.lineTo(x, y)
      }
    }
    corner(radius, radius, -90f, -180f, true)
    path.lineTo(0f, size.height - radius)
    corner(radius, size.height - radius, 180f, 90f, false)
    path.lineTo(size.width - radius, size.height)
    corner(size.width - radius, size.height - radius, 90f, 0f, false)
    path.lineTo(size.width, radius)
    corner(size.width - radius, radius, 0f, -90f, false)
    path.close()
    return Outline.Generic(path)
  }
}