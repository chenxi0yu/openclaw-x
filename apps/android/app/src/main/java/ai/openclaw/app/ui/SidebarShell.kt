package ai.openclaw.app.ui

import ai.openclaw.app.ui.design.ClawGlassHost
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.LocalClawMorphMenuHost
import ai.openclaw.app.ui.design.rememberClawBackdrop
import ai.openclaw.app.ui.design.rememberClawHaptics
import ai.openclaw.app.ui.design.rememberClawMorphMenuState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.window.layout.DisplayFeature
import androidx.window.layout.FoldingFeature
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.roundToInt

internal data class BookPaneBounds(
  val start: IntRect,
  val end: IntRect,
)

private val SidebarDrawerMaxWidth = 360.dp

// The page card shrinks by this fraction of its size at full drawer reveal:
// enough to read as "behind the drawer" without competing with the drawer's own
// horizontal motion.
private const val SidebarPageShrink = 0.04f

// Deliberately larger than the global 26dp card radius so the sheet's right
// corners read at a glance; the shadow silhouette is stamped from the same
// shape so the falloff follows the corner curvature.
private val SidebarCornerRadius = 40.dp

// Soft shade the drawer sheet casts onto the pushed page. Deliberately light:
// it only separates the two opaque canvas surfaces, it is not an elevation.
// The width/alpha pair is the visible falloff; the shadow is painted as thin
// steps of the sheet silhouette so the falloff follows the sheet's corner
// curvature instead of a straight bar.
private val SidebarDrawerShadowWidth = 16.dp
private const val SidebarDrawerShadowAlpha = 0.12f
private const val SidebarDrawerShadowSteps = 14

internal fun bookPaneBounds(
  host: IntRect,
  features: List<DisplayFeature>,
  direction: LayoutDirection,
  density: Density,
): BookPaneBounds? {
  val separator =
    features.filterIsInstance<FoldingFeature>().singleOrNull {
      (it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL) &&
        it.orientation == FoldingFeature.Orientation.VERTICAL &&
        it.bounds.left > host.left && it.bounds.right < host.right &&
        it.bounds.top <= host.top && it.bounds.bottom >= host.bottom
    } ?: return null
  val left = host.copy(right = separator.bounds.left)
  val right = host.copy(left = separator.bounds.right)
  val panes = if (direction == LayoutDirection.Ltr) BookPaneBounds(left, right) else BookPaneBounds(right, left)
  with(density) {
    if (panes.start.width < 280.dp.roundToPx() || panes.end.width < 320.dp.roundToPx() || host.height < 320.dp.roundToPx()) return null
  }
  if (foldSafeRegion(left, features, direction) != left || foldSafeRegion(right, features, direction) != right) return null
  return panes
}

@Composable
internal fun SidebarNavigationShell(
  drawerState: DrawerState,
  bookPanes: BookPaneBounds? = null,
  sidebarBand: IntRect? = null,
  gesturesEnabled: Boolean = true,
  edgeSwipeEnabled: Boolean = true,
  drawerContent: @Composable () -> Unit,
  content: @Composable () -> Unit,
) {
  val currentSidebar by rememberUpdatedState(drawerContent)
  val sidebar = remember { movableContentOf { currentSidebar() } }
  val haptics = rememberClawHaptics()
  val density = LocalDensity.current

  LaunchedEffect(drawerState) {
    snapshotFlow { drawerState.currentValue }.distinctUntilChanged().drop(1).collect { value ->
      if (value == DrawerValue.Open) haptics.tap()
    }
  }

  if (bookPanes != null) {
    // --- Permanent sidebar (foldable/dual-screen) ---
    Box(modifier = Modifier.fillMaxSize()) {
      Layout(
        content = {
          Box(Modifier.fillMaxSize()) { content() }
          Box(Modifier.fillMaxSize().testTag("sidebar-permanent")) {
            SidebarMorphSurface(Modifier.fillMaxSize()) { sidebar() }
          }
        },
        modifier = Modifier.fillMaxSize(),
      ) { measurables, constraints ->
        val db = bookPanes.end
        val dp = measurables[0].measure(Constraints.fixed(db.width, db.height))
        val sp = measurables[1].measure(Constraints.fixed(bookPanes.start.width, bookPanes.start.height))
        layout(constraints.maxWidth, constraints.maxHeight) {
          dp.place(db.left, db.top)
          sp.place(bookPanes.start.left, bookPanes.start.top)
        }
      }
    }
  } else {
    val drawerWidthPx = with(density) { SidebarDrawerMaxWidth.toPx() }
    // The shadow silhouette is stamped from the sheet's corner radius; the page
    // card itself carries no corner clip (see the graphicsLayer comment below).
    val pageCornerPx = with(density) { SidebarCornerRadius.toPx() }
    val sheetShape = remember { smoothCardShape(SidebarCornerRadius) }

    // ModalNavigationDrawer handles ALL gestures natively:
    // - Edge swipe to open (left edge)
    // - Drag to close (when open)
    // - Tap on scrim to close
    // The `gesturesEnabled` flag controls whether drag gestures work at all.
    //
    // For push drawer effect: we use drawerState.offset (px from left, negative when
    // closed) to drive content translationX. When drawer is fully open (offset=0),
    // content is pushed right by drawerWidthPx.
    ModalNavigationDrawer(
      drawerState = drawerState,
      gesturesEnabled = gesturesEnabled && edgeSwipeEnabled,
      // No dim on purpose: the page card shrink is the only visual feedback.
      // The built-in canvas stays transparent so the push reads cleanly, but is
      // still present for tap-to-close outside the drawer.
      scrimColor = Color.Transparent,
      drawerContent = {
        ModalDrawerSheet(
          modifier = Modifier.width(SidebarDrawerMaxWidth),
          // The sheet's own clip is a content guard, not the visible corner
          // silhouette: the sheet is canvas-on-canvas, so the smooth outline is
          // carried by the shadow silhouette drawn below. Keep this clip on the
          // cheap RRect fast path — a generic path clip (superellipse Outline)
          // around the scrolling list forces a stencil/software clip on every
          // scroll frame, which is exactly the sidebar scroll jank.
          drawerShape = RoundedCornerShape(SidebarCornerRadius),
          drawerContainerColor = ClawTheme.colors.canvas,
          // The sidebar owns its top inset: its glass bar and content must reach
          // the status bar instead of starting below a second inset from the sheet.
          windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
          SidebarMorphSurface(
            modifier = Modifier.requiredWidth(SidebarDrawerMaxWidth).fillMaxHeight(),
            content = sidebar,
          )
        }
      },
    ) {
      // The drawer offset is read ONLY inside draw-phase lambdas below.
      // A composition-level read made this whole slot recompose on every
      // animation frame; a graphicsLayer block read invalidated placement each
      // frame, which re-ran the layout pass and re-dispatched onGloballyPositioned
      // for the whole page subtree (~9ms/frame). Drawing through a transform keeps
      // layout and global positions untouched and only re-records the draw pass.
      // resolvedDrawerOffset still guards the NaN-before-first-layout case: a
      // NaN translation poisons the layer's hit-test transform.
      // No dim layer: the shrink is the whole effect, so the gap around the
      // card shows the shell's own canvas. Add a black backing here if the
      // seam ever needs more contrast.
      Box(modifier = Modifier.fillMaxSize()) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .drawWithCache {
                onDrawWithContent {
                  val offset = resolvedDrawerOffset(drawerState.currentOffset, drawerWidthPx)
                  val fraction = ((offset + drawerWidthPx) / drawerWidthPx).coerceIn(0f, 1f)
                  // We want content translationX: 0 (closed) → drawerWidthPx (open),
                  // shrinking slightly about its centre as the drawer takes over.
                  val translation = drawerWidthPx + offset
                  val scale = 1f - SidebarPageShrink * fraction
                  withTransform({
                    translate(translation, 0f)
                    scale(scale, scale, pivot = Offset(size.width / 2f, size.height / 2f))
                  }) {
                    this@onDrawWithContent.drawContent()
                  }
                }
              }.clipToBounds(),
        ) {
          Box(Modifier.fillMaxSize()) { content() }
        }
        // Shadow cast by the drawer sheet's right edge: without it the sheet,
        // the revealed gap, and the pushed page all sit on the same canvas tone
        // and read as one block. A plain gradient bar would poke straight past
        // the sheet's rounded end corners, so the sheet silhouette is stamped
        // rightward in thin steps — the corner arcs carry through the falloff.
        // The strip starts one corner-radius left of the sheet edge; whatever
        // lands on the sheet itself is hidden by the sheet's higher layer.
        // Alpha rides the drawer offset so the shade fades with open/close.
        //
        // The falloff is baked into a bitmap once per strip size: replaying the
        // fourteen silhouette stamps (each a multi-thousand-pixel path) on
        // every window frame cost ~2ms of RenderThread time — enough to miss
        // the 120Hz budget on every sidebar scroll frame. The per-frame draw is
        // now a single cached blit.
        Box(
          modifier =
            Modifier
              .fillMaxHeight()
              .width(SidebarDrawerShadowWidth + SidebarCornerRadius)
              .graphicsLayer {
                val offset = resolvedDrawerOffset(drawerState.currentOffset, drawerWidthPx)
                val fraction = ((offset + drawerWidthPx) / drawerWidthPx).coerceIn(0f, 1f)
                translationX = drawerWidthPx + offset - pageCornerPx
                alpha = fraction
                clip = true
              },
        ) {
          Canvas(
            modifier =
              Modifier
                .fillMaxSize()
                .drawWithCache {
                  val cornerPx = SidebarCornerRadius.toPx()
                  val shadowPx = SidebarDrawerShadowWidth.toPx()
                  val bandAlpha = SidebarDrawerShadowAlpha / SidebarDrawerShadowSteps
                  // Stamp the very outline the sheet uses, shifted so the sheet's
                  // right edge lands one corner-radius into the strip.
                  val sheetOutline =
                    sheetShape.createOutline(Size(drawerWidthPx, size.height), LayoutDirection.Ltr, this)
                  val silhouette =
                    Path().apply {
                      val shift = Offset(cornerPx - drawerWidthPx, 0f)
                      when (sheetOutline) {
                        is Outline.Generic -> addPath(sheetOutline.path, shift)
                        is Outline.Rectangle -> addRect(sheetOutline.rect.translate(shift))
                        else -> addRect(Rect(shift, Size(drawerWidthPx, size.height)))
                      }
                    }
                  // Small per-step alpha: the stamps overlap, so their opacities
                  // accumulate into one soft falloff (~12% at the edge, 0 at
                  // the end).
                  val shadowBitmap =
                    ImageBitmap(
                      size.width.roundToInt().coerceAtLeast(1),
                      size.height.roundToInt().coerceAtLeast(1),
                    )
                  val shadowCanvas = GraphicsCanvas(shadowBitmap)
                  val stampPaint = Paint().apply { color = Color.Black }
                  repeat(SidebarDrawerShadowSteps) { index ->
                    val stepDx = shadowPx * (index + 1) / SidebarDrawerShadowSteps
                    stampPaint.alpha = bandAlpha
                    shadowCanvas.save()
                    shadowCanvas.translate(stepDx, 0f)
                    shadowCanvas.drawPath(silhouette, stampPaint)
                    shadowCanvas.restore()
                  }
                  onDrawBehind { drawImage(shadowBitmap) }
                },
          ) {}
        }
      }
    }
  }
}

/**
 * Drawer offset before the first anchor layout is NaN. Feeding that into a
 * graphicsLayer translation breaks hit testing for every child, which reads as
 * a shell that only responds after the drawer has been dragged once.
 */
internal fun resolvedDrawerOffset(
  rawOffset: Float,
  drawerWidthPx: Float,
): Float = if (rawOffset.isNaN()) -drawerWidthPx else rawOffset

/**
 * The sidebar's glass surface together with its own morph menu host.
 *
 * Rows live in a scrolling list, and a menu drawn inside that list is clipped by
 * it — so the morph glass is drawn by a layer above the whole list, and the list
 * is what that layer samples. Same split the chat pane uses: the backdrop source
 * must be an ancestor of the content, never of the overlay that draws it.
 */
@Composable
private fun SidebarMorphSurface(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val morph = rememberClawMorphMenuState()
  val drill = remember(morph) { SidebarDrillState(morph) }
  val backdrop = rememberClawBackdrop()
  Box(modifier = modifier) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .layerBackdrop(backdrop)
          .background(ClawTheme.colors.canvas),
    ) {
      ClawGlassHost(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(
          LocalClawMorphMenuHost provides morph,
          LocalSidebarDrillHost provides drill,
          content = content,
        )
      }
    }
    SidebarDrillOverlay(
      state = drill,
      backdrop = backdrop,
      hazeState = null,
    )
  }
}
