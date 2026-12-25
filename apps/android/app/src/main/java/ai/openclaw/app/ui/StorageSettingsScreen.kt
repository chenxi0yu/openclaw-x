package ai.openclaw.app.ui

import ai.openclaw.app.MainViewModel
import ai.openclaw.app.StorageCacheSummary
import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.ui.design.ClawTopBarBackIcon
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawScaffold
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.ClawTopBarButtonTopInset
import ai.openclaw.app.ui.design.ClawTopBarContentHeight
import ai.openclaw.app.ui.design.clawTopBarLargeTitleStyle
import ai.openclaw.app.ui.design.clawTopBarMetrics
import ai.openclaw.app.ui.design.clawTopBarTitleStyle
import ai.openclaw.app.ui.design.clawBackdropTopBar
import ai.openclaw.app.ui.design.rememberClawBackdrop
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete as MiuixDelete

private enum class StorageCacheGroup {
  Avatars,
  Photos,
}

internal fun storageSizeLabel(bytes: Long): String =
  when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024f)
    else -> "%.1f MB".format(bytes / (1024f * 1024f))
  }

internal fun storageGroupSummaryLabel(count: Int, sizeBytes: Long): String =
  if (count <= 0) "暂无缓存" else "$count 项 · ${storageSizeLabel(sizeBytes)}"

/**
 * Storage settings: what the app actually keeps on disk, split into the avatar
 * cache and the message photo cache, each removable as a whole.
 */
@Composable
internal fun StorageSettingsScreen(
  viewModel: MainViewModel,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val backdrop = rememberClawBackdrop()
  val listState = rememberLazyGridState()
  var summary by remember { mutableStateOf(StorageCacheSummary()) }
  var loading by remember { mutableStateOf(true) }
  var confirmTarget by remember { mutableStateOf<StorageCacheGroup?>(null) }
  var deleting by remember { mutableStateOf(false) }

  suspend fun refreshSummary() {
    summary = viewModel.loadStorageCacheSummary()
    loading = false
  }

  LaunchedEffect(Unit) { refreshSummary() }

  val collapsePx = with(density) { 72.dp.toPx() }
  val scrollProgress by
    remember(listState, collapsePx) {
      derivedStateOf {
        val offset =
          if (listState.firstVisibleItemIndex > 0) collapsePx else listState.firstVisibleItemScrollOffset.toFloat()
        (offset / collapsePx).coerceIn(0f, 1f)
      }
    }
  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (scrollProgress > 0.1f) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "storageTopChrome",
    )
  val topTitleAlpha by
    animateFloatAsState(
      targetValue = if (scrollProgress > 0.55f) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "storageTopTitle",
    )
  val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topBarHeight = statusBarHeight + ClawTopBarContentHeight
  val topBarMetrics = clawTopBarMetrics()

  val avatarBytes = summary.avatars.sumOf { it.sizeBytes }
  val photoBytes = summary.photos.sumOf { it.sizeBytes }

  Box(modifier = Modifier.fillMaxSize()) {
    // The top bar samples this layer, so the bar stays a sibling below instead
    // of a child: a sampler inside its own layer recurses through the RenderNode
    // tree.
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .layerBackdrop(backdrop)
          .background(ClawTheme.colors.canvas),
    ) {
      ClawScaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        contentPadding = PaddingValues(start = 14.dp, top = 0.dp, end = 14.dp, bottom = 0.dp),
      ) {
        LazyVerticalGrid(
          columns = GridCells.Fixed(3),
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(top = topBarHeight + 8.dp, bottom = 32.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
              text = "储存",
              style = clawTopBarLargeTitleStyle(),
              color = ClawTheme.colors.text,
              modifier =
                Modifier
                  .padding(
                    start = (topBarMetrics.largeTitleInset - 14.dp).coerceAtLeast(0.dp),
                    top = 8.dp,
                    bottom = 18.dp,
                  )
                  .graphicsLayer {
                    alpha = (1f - scrollProgress / 0.6f).coerceIn(0f, 1f)
                    translationY = -scrollProgress * 14.dp.toPx()
                  },
            )
          }

          item(span = { GridItemSpan(maxLineSpan) }) {
            StorageGroupHeader(
              title = "头像缓存",
              summary = if (loading) "统计中…" else storageGroupSummaryLabel(summary.avatars.size, avatarBytes),
              deleteEnabled = !loading && summary.avatars.isNotEmpty(),
              onDelete = { confirmTarget = StorageCacheGroup.Avatars },
            )
          }
          if (summary.avatars.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              StorageEmptyRow(if (loading) "读取中…" else "暂无头像缓存")
            }
          } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
              StorageAvatarStrip(viewModel = viewModel, summary = summary)
            }
          }

          item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(14.dp)) }

          item(span = { GridItemSpan(maxLineSpan) }) {
            StorageGroupHeader(
              title = "图片缓存",
              summary = if (loading) "统计中…" else storageGroupSummaryLabel(summary.photos.size, photoBytes),
              deleteEnabled = !loading && summary.photos.isNotEmpty(),
              onDelete = { confirmTarget = StorageCacheGroup.Photos },
            )
          }
          if (summary.photos.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              StorageEmptyRow(if (loading) "读取中…" else "暂无图片缓存")
            }
          } else {
            items(summary.photos, key = { it.source }) { photo ->
              StoragePhotoCell(viewModel = viewModel, source = photo.source)
            }
          }

          item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.height(20.dp))
          }
          item(span = { GridItemSpan(maxLineSpan) }) {
            StorageEmptyRow("图片与头像按需重新下载；删除不会影响聊天记录。")
          }
        }
      }
    }

    Box(
      modifier = Modifier.fillMaxWidth().height(topBarHeight).clawBackdropTopBar(backdrop),
    ) {
      ClawGlassTopBarButton(
        contentDescription = "返回",
        chromeAlpha = chromeAlpha,
        backdrop = backdrop,
        onClick = onBack,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .padding(top = statusBarHeight + ClawTopBarButtonTopInset, start = topBarMetrics.buttonInset),
      ) {
        ClawTopBarBackIcon(tint = ClawTheme.colors.text)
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
          text = "储存",
          style = clawTopBarTitleStyle(),
          color = ClawTheme.colors.text,
          modifier =
            Modifier.graphicsLayer {
              alpha = topTitleAlpha
              translationY = (1f - topTitleAlpha) * 8.dp.toPx()
            },
          maxLines = 1,
        )
      }
    }
  }

  confirmTarget?.let { target ->
    val isAvatars = target == StorageCacheGroup.Avatars
    val count = if (isAvatars) summary.avatars.size else summary.photos.size
    val sizeBytes = if (isAvatars) avatarBytes else photoBytes
    AlertDialog(
      onDismissRequest = { if (!deleting) confirmTarget = null },
      containerColor = ClawTheme.colors.surfaceRaised,
      title = {
        Text(
          if (isAvatars) "删除全部头像缓存？" else "删除全部图片缓存？",
          style = ClawTheme.type.section,
          color = ClawTheme.colors.text,
        )
      },
      text = {
        Text(
          "共 $count 项（${storageSizeLabel(sizeBytes)}）。删除后需要时重新下载。",
          style = ClawTheme.type.body,
          color = ClawTheme.colors.textMuted,
        )
      },
      confirmButton = {
        TextButton(
          enabled = !deleting,
          onClick = {
            scope.launch {
              deleting = true
              if (isAvatars) viewModel.deleteAvatarImageCache() else viewModel.deletePhotoImageCache()
              refreshSummary()
              deleting = false
              confirmTarget = null
              Toast.makeText(
                context,
                if (isAvatars) "已删除头像缓存" else "已删除图片缓存",
                Toast.LENGTH_SHORT,
              ).show()
            }
          },
        ) {
          Text(nativeString("Delete"), color = ClawTheme.colors.danger)
        }
      },
      dismissButton = {
        TextButton(enabled = !deleting, onClick = { confirmTarget = null }) {
          Text(nativeString("Cancel"))
        }
      },
    )
  }
}

@Composable
private fun StorageGroupHeader(
  title: String,
  summary: String,
  deleteEnabled: Boolean,
  onDelete: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 6.dp, end = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = ClawTheme.type.body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
        color = ClawTheme.colors.text,
        maxLines = 1,
      )
      Text(
        text = summary,
        style = ClawTheme.type.caption,
        color = ClawTheme.colors.textMuted,
        maxLines = 1,
      )
    }
    Box(
      modifier =
        Modifier
          .size(38.dp)
          .clip(CircleShape)
          .clickable(enabled = deleteEnabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onDelete),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = MiuixIcons.Medium.MiuixDelete,
        contentDescription = "删除$title",
        tint = if (deleteEnabled) ClawTheme.colors.danger else ClawTheme.colors.textMuted,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun StorageEmptyRow(text: String) {
  Text(
    text = text,
    style = ClawTheme.type.caption,
    color = ClawTheme.colors.textMuted,
    modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp),
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageAvatarStrip(
  viewModel: MainViewModel,
  summary: StorageCacheSummary,
) {
  FlowRow(
    modifier = Modifier.fillMaxWidth().padding(start = 6.dp, top = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    summary.avatars.forEach { avatar ->
      StorageCacheThumbnail(
        viewModel = viewModel,
        source = avatar.source,
        targetPx = 160,
        modifier = Modifier.size(52.dp).clip(CircleShape),
        contentScale = ContentScale.Crop,
      )
    }
  }
}

@Composable
private fun StoragePhotoCell(
  viewModel: MainViewModel,
  source: String,
) {
  StorageCacheThumbnail(
    viewModel = viewModel,
    source = source,
    targetPx = 360,
    modifier =
      Modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(RoundedCornerShape(12.dp)),
    contentScale = ContentScale.Crop,
  )
}

@Composable
private fun StorageCacheThumbnail(
  viewModel: MainViewModel,
  source: String,
  targetPx: Int,
  modifier: Modifier,
  contentScale: ContentScale,
) {
  var bitmap by remember(source) { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(source) {
    bitmap =
      withContext(Dispatchers.IO) {
        val bytes = viewModel.loadStorageImageBytes(source) ?: return@withContext null
        decodeStorageThumbnail(bytes, targetPx)
      }
  }
  Box(modifier = modifier.background(ClawTheme.colors.surfacePressed)) {
    bitmap?.let { image ->
      Image(
        bitmap = image,
        contentDescription = null,
        contentScale = contentScale,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

/** Sampled decode for storage thumbnails; the cached originals can be multi-MB. */
private fun decodeStorageThumbnail(
  bytes: ByteArray,
  targetPx: Int,
): ImageBitmap? {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
  if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
  var sample = 1
  while (
    bounds.outWidth / (sample * 2) >= targetPx &&
    bounds.outHeight / (sample * 2) >= targetPx
  ) {
    sample *= 2
  }
  val options = BitmapFactory.Options().apply { inSampleSize = sample }
  val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
  return decoded.asImageBitmap()
}