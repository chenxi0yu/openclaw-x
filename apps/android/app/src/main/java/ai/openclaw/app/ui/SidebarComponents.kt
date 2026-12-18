package ai.openclaw.app.ui

import ai.openclaw.app.chat.ChatSessionEntry
import ai.openclaw.app.chat.isSessionRunActive
import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.ui.design.ClawGlassMenuDefaults
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.LocalClawMorphMenuHost
import ai.openclaw.app.ui.design.clawLiquidGlassMaterial
import ai.openclaw.app.ui.design.clawMorphTrigger
import ai.openclaw.app.ui.design.rememberClawHaptics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.CancellationException
import top.yukonga.miuix.kmp.icon.MiuixIcons
import kotlin.math.abs
import top.yukonga.miuix.kmp.icon.extended.ChevronForward as MiuixChevronForward
import top.yukonga.miuix.kmp.icon.extended.Close as MiuixClose
import top.yukonga.miuix.kmp.icon.extended.Lock as MiuixLock
import top.yukonga.miuix.kmp.icon.extended.Ok as MiuixOk
import top.yukonga.miuix.kmp.icon.extended.Pin as MiuixPin
import top.yukonga.miuix.kmp.icon.extended.Report as MiuixReport
import top.yukonga.miuix.kmp.icon.extended.Search as MiuixSearch
import top.yukonga.miuix.kmp.icon.extended.Timer as MiuixTimer

/** Matches the chat header's controls (ClawTheme.spacing.touchTarget = 48dp). */
internal val SidebarControlHeight = 48.dp

internal val SidebarBottomControlHeight = 48.dp

/** Frosted-glass tuning shared by the sidebar's top and bottom glass controls. */
private val SidebarGlassBlurRadius = 8.dp

@Composable
internal fun Modifier.clawSidebarFrostedGlass(
  backdrop: Backdrop?,
  dark: Boolean,
  shape: Shape,
): Modifier =
  clawLiquidGlassMaterial(
    backdrop = backdrop,
    dark = dark,
    shape = shape,
    blurRadius = SidebarGlassBlurRadius,
    tintAlpha = if (dark) 0.22f else 0.28f,
    scrimAlpha = if (dark) 0.08f else 0.14f,
  )

@Composable
internal fun sidebarSearchLabel(): String = nativeString("Search sessions")

@Composable
internal fun SidebarSearchField(
  query: String,
  onQueryChange: (String) -> Unit,
  palette: SidebarPalette,
  modifier: Modifier = Modifier,
  backdrop: Backdrop? = null,
  controlHeight: Dp = SidebarControlHeight,
) {
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val shape = remember { RoundedCornerShape(percent = 50) }
  val keyboard = LocalSoftwareKeyboardController.current
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(controlHeight)
        .graphicsLayer { applyClawGlassCapsuleShadow(1f, shape, dark) }
        .clip(shape)
        .then(
          if (backdrop != null) {
            Modifier.clawSidebarFrostedGlass(backdrop, dark, shape)
          } else {
            Modifier.background(palette.elevated)
          },
        ).padding(horizontal = 14.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    BasicTextField(
      value = query,
      onValueChange = onQueryChange,
      modifier = modifier.fillMaxWidth().testTag("sidebar-search"),
      singleLine = true,
      textStyle = ClawTheme.type.body.copy(fontSize = 15.sp, color = palette.text),
      cursorBrush = SolidColor(palette.text),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
      decorationBox = { innerTextField ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = MiuixIcons.Medium.MiuixSearch,
            contentDescription = null,
            tint = palette.muted,
            modifier = Modifier.size(20.dp),
          )
          Box(
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (query.isEmpty()) {
              Text(
                text = sidebarSearchLabel(),
                style = ClawTheme.type.body.copy(fontSize = 15.sp),
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            innerTextField()
          }
          if (query.isNotEmpty()) {
            Box(
              modifier =
                Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .clickable(role = Role.Button) { onQueryChange("") },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = MiuixIcons.Medium.MiuixClose,
                contentDescription = nativeString("Clear session search"),
                tint = palette.muted,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      },
    )
  }
}

/**
 * Frosted shadow shared by the sidebar's glass capsules and buttons: the same
 * elevation and colour pair as the chat header capsule, with a caller-supplied
 * alpha so a top-bar pill's shadow fades alongside its scroll-driven glass.
 */
internal fun GraphicsLayerScope.applyClawGlassCapsuleShadow(
  alpha: Float,
  shape: Shape,
  dark: Boolean,
) {
  this.alpha = alpha
  this.shape = shape
  clip = false
  shadowElevation = 8.dp.toPx()
  ambientShadowColor = Color.Black.copy(alpha = if (dark) 0.34f else 0.16f)
  spotShadowColor = Color.Black.copy(alpha = if (dark) 0.58f else 0.30f)
}

private val SidebarCardBleed = 6.dp
private val SidebarCardShape = RoundedCornerShape(ClawGlassMenuDefaults.CornerRadius + SidebarCardBleed)

/**
 * Lets the card extend past the list column by one inset on each side while its
 * rows keep the original page width. The 6dp bleed plus the 6dp inner padding
 * makes the 26dp row capsule corners concentric with the 32dp card corners.
 */
private fun Modifier.sidebarCardBleed(bleed: Dp): Modifier =
  layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
      val placeable = measurable.measure(constraints)
      return@layout layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }
    val bleedPx = bleed.roundToPx()
    val expandedWidth = constraints.maxWidth + bleedPx * 2
    val placeable = measurable.measure(constraints.copy(minWidth = expandedWidth, maxWidth = expandedWidth))
    layout(constraints.maxWidth, placeable.height) {
      placeable.placeRelative(-bleedPx, 0)
    }
  }

/** Rounded white card that groups the sidebar pages or one thread category. */
@Composable
internal fun SidebarCard(
  palette: SidebarPalette,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier =
      Modifier
        .sidebarCardBleed(SidebarCardBleed)
        .then(modifier)
        .clip(SidebarCardShape)
        .background(palette.elevated)
        .padding(horizontal = SidebarCardBleed),
    content = content,
  )
}

@Composable
internal fun SidebarChevron(
  expanded: Boolean,
  palette: SidebarPalette,
  modifier: Modifier = Modifier,
) {
  // One right-pointing chevron, rotated down when expanded. Miuix's ExpandMore
  // glyph reads as a maximize control, so it is deliberately not used here.
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  Icon(
    imageVector = MiuixIcons.Medium.MiuixChevronForward,
    contentDescription = null,
    tint = palette.muted,
    modifier =
      modifier.size(18.dp).graphicsLayer {
        rotationZ =
          when {
            expanded -> 90f
            rtl -> 180f
            else -> 0f
          }
      },
  )
}

/**
 * Experimental session glyph: a neutral gray circle holding a white message
 * bubble whose horizontal lines stand in for the thread content.
 */
@Composable
private fun SidebarSessionGlyph(
  palette: SidebarPalette,
  modifier: Modifier = Modifier,
) {
  val circleColor =
    if (palette.background.luminance() < 0.5f) Color(0xFF5F6370) else Color(0xFF9B9EA8)
  Canvas(modifier = modifier) {
    drawCircle(color = circleColor)
    val bubbleWidth = size.width * 0.56f
    val bubbleHeight = size.height * 0.44f
    val bubbleLeft = (size.width - bubbleWidth) / 2f
    val bubbleTop = (size.height - bubbleHeight) / 2f
    drawRoundRect(
      color = Color.White,
      topLeft = Offset(bubbleLeft, bubbleTop),
      size = Size(bubbleWidth, bubbleHeight),
      cornerRadius = CornerRadius(bubbleHeight * 0.34f, bubbleHeight * 0.34f),
    )
    val strokeWidth = size.height * 0.065f
    val lineInset = bubbleWidth * 0.2f
    val firstLineY = bubbleTop + bubbleHeight * 0.36f
    val secondLineY = bubbleTop + bubbleHeight * 0.64f
    drawLine(
      color = circleColor,
      start = Offset(bubbleLeft + lineInset, firstLineY),
      end = Offset(bubbleLeft + bubbleWidth - lineInset, firstLineY),
      strokeWidth = strokeWidth,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = circleColor,
      start = Offset(bubbleLeft + lineInset, secondLineY),
      end = Offset(bubbleLeft + bubbleWidth - lineInset * 1.8f, secondLineY),
      strokeWidth = strokeWidth,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
internal fun SidebarSectionTitle(
  label: String,
  palette: SidebarPalette,
  modifier: Modifier = Modifier,
  /**
   * Shows a small spinner after the label. A refresh in flight is a badge next to
   * the heading, never a row of its own: a dedicated "Loading" row above the list
   * appears and disappears again a moment later, which shifts every thread down
   * and back up and reads as a flicker while the drawer is still opening.
   */
  loading: Boolean = false,
) {
  Row(
    modifier = modifier.semantics { heading() }.padding(horizontal = 12.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = label,
      style = ClawTheme.type.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
      color = palette.muted,
      maxLines = 1,
    )
    // Fading in place keeps the heading still: the spinner only ever claims space
    // to the right of the text, so nothing below it moves.
    AnimatedVisibility(
      visible = loading,
      enter = fadeIn(animationSpec = tween(durationMillis = 150)),
      exit = fadeOut(animationSpec = tween(durationMillis = 150)),
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(12.dp),
        color = palette.muted,
        strokeWidth = 1.6.dp,
      )
    }
  }
}

@Composable
internal fun SidebarCollapsibleHeader(
  label: String,
  expanded: Boolean,
  palette: SidebarPalette,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  iconPainter: Painter? = null,
  iconContent: (@Composable () -> Unit)? = null,
  iconTint: Color = palette.text,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 44.dp)
        .clip(RoundedCornerShape(ClawGlassMenuDefaults.CornerRadius))
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SidebarChevron(expanded = expanded, palette = palette)
    iconContent?.invoke()
    icon?.let {
      Icon(
        imageVector = it,
        contentDescription = null,
        tint = palette.text,
        modifier = Modifier.size(18.dp),
      )
    }
    iconPainter?.let {
      Icon(
        painter = it,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(18.dp),
      )
    }
    Text(
      text = label,
      style = ClawTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
      color = palette.text,
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    trailingContent?.invoke()
  }
}

@Composable
internal fun SidebarActionRow(
  label: String,
  icon: ImageVector,
  palette: SidebarPalette,
  onClick: () -> Unit,
  iconRotationZ: Float = 0f,
) {
  SidebarRowSurface(selected = null, palette = palette, onClick = onClick) {
    Spacer(modifier = Modifier.size(28.dp))
    Text(
      text = label,
      style = ClawTheme.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
      color = palette.muted,
      modifier = Modifier.weight(1f),
      maxLines = 1,
    )
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = palette.muted,
      modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = iconRotationZ },
    )
  }
}

@Composable
internal fun SidebarNavigationRow(
  destination: SidebarDestination,
  rowHost: SidebarRowHost,
  pinned: Boolean? = null,
  // Navigation anchors (Settings, Home) show a lock instead of a pin: they can
  // be reordered but never hidden.
  locked: Boolean = false,
  // Home replaces the main session's list row, so its attention travels here.
  activity: SidebarSessionActivity? = null,
  palette: SidebarPalette,
  // The list paints the traveling selection card, so a row only ever draws its own drag lift.
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
  onMove: (Int) -> Unit,
  onDragActiveChange: (Boolean) -> Unit,
) {
  val thresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
  val haptics = rememberClawHaptics()
  val currentOnMove by rememberUpdatedState(onMove)
  val currentOnDragActiveChange by rememberUpdatedState(onDragActiveChange)
  val pinStateDescription =
    pinned?.let { nativeString(if (it) "Pinned" else "Not pinned") }
  var dragOffset by remember(destination) { mutableFloatStateOf(0f) }
  var dragging by remember(destination) { mutableStateOf(false) }
  var dragGeneration by remember(destination) { mutableLongStateOf(0L) }
  // The traveling selection card is the press feedback. A ripple would wash the row the card is
  // about to land on with a second, faster gray that reads as a separate event.
  val rowInteractionSource = remember { MutableInteractionSource() }
  val visualDragging = dragging && dragGeneration == rowHost.generation
  val finishDrag = {
    dragOffset = 0f
    if (dragging) {
      dragging = false
      currentOnDragActiveChange(false)
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .zIndex(if (visualDragging) 1f else 0f)
        .graphicsLayer {
          translationY = if (visualDragging) dragOffset else 0f
          scaleX = if (visualDragging) 1.015f else 1f
          scaleY = if (visualDragging) 1.015f else 1f
          shadowElevation = if (visualDragging) 10.dp.toPx() else 0f
        }.semantics {
          if (pinStateDescription != null) stateDescription = pinStateDescription
        }.pointerInput(destination, thresholdPx) {
          detectSidebarRowDrag(
            rowHost = rowHost,
            onDragStart = { generation ->
              dragOffset = 0f
              dragGeneration = generation
              dragging = true
              haptics.longPress()
              currentOnDragActiveChange(true)
            },
            onDragEnd = finishDrag,
            onDragCancel = finishDrag,
          ) { change, dragAmount ->
            change.consume()
            dragOffset += dragAmount.y
            if (abs(dragOffset) >= thresholdPx) {
              val direction = if (dragOffset < 0f) -1 else 1
              currentOnMove(direction)
              dragOffset -= direction * thresholdPx
            }
          }
        },
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(ClawGlassMenuDefaults.CornerRadius))
          .background(if (visualDragging) palette.elevated else Color.Transparent)
          .clickable(
            interactionSource = rowInteractionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick,
          ).padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = destination.icon,
        contentDescription = null,
        modifier = Modifier.size(22.dp),
        tint = palette.text,
      )
      Text(
        text = destination.localizedLabel(),
        style = ClawTheme.type.body.copy(fontSize = 16.sp, lineHeight = 22.sp),
        modifier = Modifier.weight(1f),
        maxLines = 1,
      )
      activity?.let {
        SidebarSessionActivityIndicator(activity = it, palette = palette)
      }
      if (locked) {
        Icon(
          imageVector = MiuixIcons.Medium.MiuixLock,
          contentDescription = nativeString("Pinned"),
          tint = palette.muted,
          modifier = Modifier.size(16.dp),
        )
      } else if (pinned == true) {
        Icon(
          imageVector = MiuixIcons.Medium.MiuixOk,
          contentDescription = nativeString("Pinned"),
          tint = palette.text,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    if (visualDragging) {
      HorizontalDivider(
        color = ClawTheme.colors.primary,
        thickness = 2.dp,
        modifier = Modifier.align(if (dragOffset < 0f) Alignment.TopCenter else Alignment.BottomCenter),
      )
    }
  }
}

internal enum class SidebarSessionActivity {
  Queued,
  Running,
  Unread,
  Failed,
}

internal fun sidebarSessionActivity(
  status: String?,
  lastRunError: String?,
  hasActiveRun: Boolean?,
  unread: Boolean,
  continuing: Boolean = false,
): SidebarSessionActivity? {
  val normalizedStatus = status?.trim()?.lowercase()
  val active = isSessionRunActive(hasActiveRun, normalizedStatus)
  return when {
    !lastRunError.isNullOrBlank() ||
      normalizedStatus == "failed" ||
      normalizedStatus == "timeout" ||
      normalizedStatus == "killed" ||
      normalizedStatus == "error" -> SidebarSessionActivity.Failed

    normalizedStatus == "queued" && active -> SidebarSessionActivity.Queued

    continuing || active -> SidebarSessionActivity.Running

    unread -> SidebarSessionActivity.Unread

    else -> null
  }
}

@Composable
internal fun SidebarSessionActivityIndicator(
  activity: SidebarSessionActivity,
  palette: SidebarPalette,
) {
  when (activity) {
    SidebarSessionActivity.Queued -> {
      Icon(
        imageVector = MiuixIcons.Medium.MiuixTimer,
        contentDescription = nativeString("Queued"),
        modifier = Modifier.size(15.dp),
        tint = palette.muted,
      )
    }

    SidebarSessionActivity.Running -> {
      CircularProgressIndicator(
        modifier = Modifier.size(15.dp).clearAndSetSemantics { stateDescription = nativeString("Working") },
        color = ClawTheme.colors.primary,
        strokeWidth = 2.dp,
      )
    }

    SidebarSessionActivity.Unread -> {
      Box(
        modifier =
          Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(ClawTheme.colors.primary)
            .clearAndSetSemantics { stateDescription = nativeString("Needs attention") },
      )
    }

    SidebarSessionActivity.Failed -> {
      Icon(
        imageVector = MiuixIcons.Medium.MiuixReport,
        contentDescription = nativeString("Run failed"),
        modifier = Modifier.size(16.dp),
        tint = ClawTheme.colors.danger,
      )
    }
  }
}

@Composable
internal fun SidebarSessionRow(
  session: ChatSessionEntry,
  selected: Boolean,
  palette: SidebarPalette,
  onClick: () -> Unit,
  menuContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
  val activity =
    sidebarSessionActivity(
      status = session.status,
      lastRunError = session.lastRunError,
      hasActiveRun = session.hasActiveRun,
      unread = session.unread == true,
    )
  val sessionStateDescription =
    when (activity) {
      SidebarSessionActivity.Failed -> nativeString("Run failed")
      SidebarSessionActivity.Queued -> nativeString("Queued")
      SidebarSessionActivity.Running -> nativeString("Working")
      SidebarSessionActivity.Unread -> nativeString("Needs attention")
      null -> nativeString("Selected").takeIf { selected }
    }
  SidebarRowSurface(
    selected = selected,
    stateDescription = sessionStateDescription,
    palette = palette,
    onClick = onClick,
    menuContent = menuContent,
  ) {
    SidebarSessionGlyph(palette = palette, modifier = Modifier.size(22.dp))
    Text(
      text = sidebarSessionTitle(session),
      style = ClawTheme.type.body.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
      color = palette.text,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    activity?.let {
      SidebarSessionActivityIndicator(activity = it, palette = palette)
    }
    if (session.pinned == true) {
      Icon(
        imageVector = MiuixIcons.Medium.MiuixPin,
        contentDescription = nativeString("Pinned"),
        modifier = Modifier.size(16.dp),
        tint = palette.muted,
      )
    }
  }
}

@Composable
internal fun SidebarRowSurface(
  selected: Boolean?,
  stateDescription: String? = null,
  palette: SidebarPalette,
  enabled: Boolean = true,
  onClick: () -> Unit,
  // Supplying a menu is what arms the long-press gesture: rows without actions
  // keep their plain tap behavior and never consume a long press.
  menuContent: (@Composable ColumnScope.() -> Unit)? = null,
  contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val haptics = rememberClawHaptics()
  val density = LocalDensity.current
  val rowTrigger = clawMorphTrigger(LocalClawMorphMenuHost.current)
  val drillHost = LocalSidebarDrillHost.current

  /**
   * Long press condenses the row itself into the action card: the anchor is the
   * row's bounds, inset the same way the old popup was offset, so the glass
   * starts where the row is rather than appearing next to it.
   */
  fun openRowMenu() {
    val bounds = rowTrigger.anchor ?: return
    val menu = menuContent ?: return
    drillHost?.prepareOpen()
    val insetX = with(density) { 10.dp.roundToPx() }
    val insetY = with(density) { (-6).dp.roundToPx() }
    rowTrigger.open(
      // Wide enough for a label plus its current group on the right; the panel
      // grows from the row's right edge, so the extra width lands to the right.
      panelWidth = 248.dp,
      overrideAnchor =
        Rect(
          Offset(bounds.left + insetX, bounds.top + insetY),
          Offset(bounds.right + insetX, bounds.bottom + insetY),
        ),
      content = menu,
    )
  }

  val interactionModifier =
    if (menuContent == null) {
      if (selected == null) {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      } else {
        Modifier.selectable(enabled = enabled, selected = selected, role = Role.Button, onClick = onClick)
      }
    } else {
      // combinedClickable is the only gesture that suppresses the tap after a long
      // press, so selection state moves into semantics instead of Modifier.selectable.
      Modifier.combinedClickable(
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
        onLongClick = {
          haptics.longPress()
          openRowMenu()
        },
        onLongClickLabel = nativeString("Session actions"),
      )
    }
  Box(modifier = Modifier.fillMaxWidth().then(rowTrigger.anchorModifier)) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(ClawGlassMenuDefaults.CornerRadius))
          .background(if (selected == true) palette.selection else Color.Transparent)
          .then(interactionModifier)
          .then(
            if (selected == null || menuContent == null) {
              Modifier
            } else {
              Modifier.semantics { this.selected = selected }
            },
          ).then(
            if (stateDescription == null) {
              Modifier
            } else {
              Modifier.semantics { this.stateDescription = stateDescription }
            },
          ).padding(contentPadding),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      content = content,
    )
  }
}

private suspend fun PointerInputScope.detectSidebarRowDrag(
  rowHost: SidebarRowHost?,
  onDragStart: (Long) -> Unit,
  onDragEnd: () -> Unit,
  onDragCancel: () -> Unit,
  onDrag: (PointerInputChange, Offset) -> Unit,
) {
  awaitEachGesture {
    var claimed = false
    try {
      val down = awaitFirstDown(requireUnconsumed = false)
      val generation = rowHost?.generation ?: 0L
      val longPress = awaitLongPressOrCancellation(down.id)
      if (longPress != null) {
        claimed = generation == (rowHost?.generation ?: 0L)
        if (claimed) onDragStart(generation)
        // Retain consumption through release, even after the row loses mutation authority.
        val ended =
          drag(longPress.id) { change ->
            if (claimed && generation == (rowHost?.generation ?: 0L)) {
              onDrag(change, change.positionChange())
            }
            change.consume()
          }
        if (ended) currentEvent.changes.forEach { if (it.changedToUp()) it.consume() }
        if (claimed) {
          claimed = false
          if (ended && generation == (rowHost?.generation ?: 0L)) onDragEnd() else onDragCancel()
        }
      }
    } catch (cancel: CancellationException) {
      if (claimed) onDragCancel()
      throw cancel
    }
  }
}
