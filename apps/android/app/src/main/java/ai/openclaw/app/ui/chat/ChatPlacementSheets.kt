package ai.openclaw.app.ui.chat

import ai.openclaw.app.chat.ChatPlacementBranches
import ai.openclaw.app.chat.ChatPlacementDevice
import ai.openclaw.app.chat.ChatPlacementFolder
import ai.openclaw.app.chat.ChatPlacementFolders
import ai.openclaw.app.chat.ChatPlacementProject
import ai.openclaw.app.chat.ChatPlacementProjects
import ai.openclaw.app.chat.ChatPlacementRecent
import ai.openclaw.app.chat.ChatPlacementSelection
import ai.openclaw.app.chat.placementFolderName
import ai.openclaw.app.chat.placementWorktreeName
import ai.openclaw.app.chat.placementWorktreeNameValid
import ai.openclaw.app.ui.design.ClawTopBarBackIcon
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.clawBackdropTopBar
import ai.openclaw.app.ui.design.clawTopBarMetrics
import ai.openclaw.app.ui.design.rememberClawBackdrop
import ai.openclaw.app.ui.design.rememberClawHaptics
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add as MiuixAdd
import top.yukonga.miuix.kmp.icon.extended.All as MiuixAll
import top.yukonga.miuix.kmp.icon.extended.ChevronForward as MiuixChevronForward
import top.yukonga.miuix.kmp.icon.extended.Delete as MiuixDelete
import top.yukonga.miuix.kmp.icon.extended.Favorites as MiuixFavorites
import top.yukonga.miuix.kmp.icon.extended.Folder as MiuixFolder
import top.yukonga.miuix.kmp.icon.extended.Forward as MiuixForward
import top.yukonga.miuix.kmp.icon.extended.Home as MiuixHome
import top.yukonga.miuix.kmp.icon.extended.Layers as MiuixLayers
import top.yukonga.miuix.kmp.icon.extended.Link as MiuixLink
import top.yukonga.miuix.kmp.icon.extended.Merge as MiuixMerge
import top.yukonga.miuix.kmp.icon.extended.Messages as MiuixMessages
import top.yukonga.miuix.kmp.icon.extended.MindMap as MiuixMindMap
import top.yukonga.miuix.kmp.icon.extended.Notes as MiuixNotes
import top.yukonga.miuix.kmp.icon.extended.Ok as MiuixOk
import top.yukonga.miuix.kmp.icon.extended.Pin as MiuixPin
import top.yukonga.miuix.kmp.icon.extended.SearchDevice as MiuixSearchDevice
import top.yukonga.miuix.kmp.icon.extended.Tasks as MiuixTasks
import kotlin.math.abs
import kotlin.math.pow

/** The four places a New chat can be narrowed down from. */
internal enum class ChatPlacementKind {
  Category,
  Device,
  Workspace,
  Worktree,
}

private enum class PlacementRoute(val title: String) {
  Category("会话分类"),
  CategoryEdit("编辑分类"),
  Device("设备"),
  Workspace("工作区"),
  NewWorkspace("新建工作区"),
  Worktree("工作树"),
  BranchPicker("选择分支"),
}

private fun ChatPlacementKind.route(): PlacementRoute =
  when (this) {
    ChatPlacementKind.Category -> PlacementRoute.Category
    ChatPlacementKind.Device -> PlacementRoute.Device
    ChatPlacementKind.Workspace -> PlacementRoute.Workspace
    ChatPlacementKind.Worktree -> PlacementRoute.Worktree
  }

private val PlacementSheetHeaderHeight = 62.dp
private val PlacementPillHeight = 43.dp
private val PlacementSelectedBlue = Color(0xFF3478F6)
private val PlacementSelectedInk = Color(0xFFFFFFFF)

/** Device-local category glyph choices; keys persist in prefs, never on the Gateway. */
internal enum class PlacementCategoryIcon(
  val key: String,
  val label: String,
  val icon: ImageVector,
) {
  Layers("layers", "分类", MiuixIcons.Medium.MiuixLayers),
  Folder("folder", "文件夹", MiuixIcons.Medium.MiuixFolder),
  Favorites("favorites", "收藏", MiuixIcons.Medium.MiuixFavorites),
  Pin("pin", "置顶", MiuixIcons.Medium.MiuixPin),
  Notes("notes", "笔记", MiuixIcons.Medium.MiuixNotes),
  Tasks("tasks", "任务", MiuixIcons.Medium.MiuixTasks),
  Messages("messages", "消息", MiuixIcons.Medium.MiuixMessages),
  MindMap("mindmap", "脑图", MiuixIcons.Medium.MiuixMindMap),
}

internal fun placementCategoryIcon(key: String?): ImageVector =
  PlacementCategoryIcon.entries.firstOrNull { it.key == key }?.icon
    ?: MiuixIcons.Medium.MiuixLayers

private sealed interface PlacementLoad<out T> {
  data object Loading : PlacementLoad<Nothing>

  data class Ready<T>(val value: T) : PlacementLoad<T>

  data class Failed(val message: String) : PlacementLoad<Nothing>
}

@Composable
private fun <T> placementLoad(
  key: Any?,
  load: suspend () -> T,
): PlacementLoad<T> {
  var state by remember(key) { mutableStateOf<PlacementLoad<T>>(PlacementLoad.Loading) }
  LaunchedEffect(key) {
    state = PlacementLoad.Loading
    state =
      try {
        PlacementLoad.Ready(load())
      } catch (err: CancellationException) {
        throw err
      } catch (err: Throwable) {
        PlacementLoad.Failed(err.message?.takeIf { it.isNotBlank() } ?: "加载失败")
      }
  }
  return state
}

private fun <T> PlacementLoad<T>.readyOrNull(): T? = (this as? PlacementLoad.Ready<T>)?.value

private fun placementRepoRoot(selection: ChatPlacementSelection, agentWorkspace: String): String =
  selection.workspaceRepoRoot.ifBlank {
    selection.workspaceFolder.ifBlank { agentWorkspace }
  }

/** Folder-name-safe form of a workspace title; the display label keeps the raw text. */
/** Mirrors the Control UI's clone-entry detection; the Gateway stays authoritative. */
private fun isPlacementGitUrl(value: String): Boolean {
  val trimmed = value.trim()
  if (trimmed.isEmpty() || trimmed.startsWith("-") || trimmed.any(Char::isWhitespace)) return false
  return trimmed.startsWith("https://") ||
    trimmed.startsWith("ssh://git@") ||
    Regex("^git@[^:]+:").containsMatchIn(trimmed)
}

/**
 * The row of four pills directly above the composer on the New chat page.
 * It reveals as one blurred row when the draft page arrives.
 */
@Composable
internal fun ChatPlacementBar(
  selection: ChatPlacementSelection,
  categoryIcon: ImageVector,
  worktreeLabel: String,
  workspaceFallbackLabel: String,
  enabled: Boolean,
  onOpen: (ChatPlacementKind) -> Unit,
  modifier: Modifier = Modifier,
) {
  var revealed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { revealed = true }
  val reveal by
    animateFloatAsState(
      targetValue = if (revealed) 1f else 0f,
      animationSpec = tween(CHAIN_REVEAL_MS, easing = FastOutSlowInEasing),
      label = "placementBarReveal",
    )
  val revealModifier =
    if (reveal < 1f) {
      Modifier
        .graphicsLayer { alpha = reveal }
        .chainRevealBlur(reveal)
    } else {
      Modifier
    }
  val colors = ClawTheme.colors
  val categoryLabel = selection.category.ifBlank { "未分组" }
  val deviceLabel = selection.deviceLabel.ifBlank { "本机" }
  val workspaceLabel = selection.workspaceLabel.ifBlank { workspaceFallbackLabel }.ifBlank { "工作区" }
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 5.dp)
        .horizontalScroll(rememberScrollState())
        .then(revealModifier),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    PlacementPill(
      icon = categoryIcon,
      label = categoryLabel,
      contentDescription = "选择会话分类",
      enabled = enabled,
      onClick = { onOpen(ChatPlacementKind.Category) },
    )
    PlacementPill(
      icon = if (selection.deviceIsNode) MiuixIcons.Medium.MiuixSearchDevice else MiuixIcons.Medium.MiuixHome,
      label = deviceLabel,
      contentDescription = "选择设备",
      enabled = enabled,
      onClick = { onOpen(ChatPlacementKind.Device) },
    )
    PlacementPill(
      icon = MiuixIcons.Medium.MiuixFolder,
      label = workspaceLabel,
      contentDescription = "选择工作区",
      enabled = enabled,
      onClick = { onOpen(ChatPlacementKind.Workspace) },
    )
    PlacementPill(
      icon = MiuixIcons.Medium.MiuixMerge,
      label = worktreeLabel,
      contentDescription = "选择工作树",
      enabled = enabled,
      onClick = { onOpen(ChatPlacementKind.Worktree) },
    )
  }
}

@Composable
private fun PlacementPill(
  icon: ImageVector,
  label: String,
  contentDescription: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  val shape = RoundedCornerShape(percent = 50)
  Surface(
    onClick = {
      haptics.tap()
      onClick()
    },
    enabled = enabled,
    shape = shape,
    color = colors.surfacePressed,
    contentColor = colors.text,
    modifier = modifier.height(PlacementPillHeight).widthIn(max = 220.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 0.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = colors.textMuted,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = label,
        style = ClawTheme.type.body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
        color = colors.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 160.dp),
      )
      Icon(
        imageVector = Icons.Default.UnfoldMore,
        contentDescription = contentDescription,
        tint = colors.textSubtle,
        modifier = Modifier.size(13.dp),
      )
    }
  }
}

/**
 * Bottom-sheet stack for the New chat placement controls. The frame copies the
 * app-update sheet: three-quarter height, glass back/action controls over a
 * progressive-blur bar, and a body that arrives blurred into focus.
 *
 * Nested pages (new workspace, folder picker, branch picker) replace the body in
 * the same card; back pops one level and the sheet only animates away at the root.
 */
@Composable
internal fun ChatPlacementSheetHost(
  initial: ChatPlacementKind?,
  selection: ChatPlacementSelection,
  agentWorkspace: String,
  onUpdate: (ChatPlacementSelection) -> Unit,
  onDismiss: () -> Unit,
  loadDevices: suspend () -> List<ChatPlacementDevice>,
  loadProjects: suspend () -> ChatPlacementProjects,
  loadBranches: suspend (String) -> ChatPlacementBranches,
  loadFolders: suspend (String?) -> ChatPlacementFolders,
  cloneProject: suspend (String) -> ChatPlacementProject,
  loadGroups: suspend () -> List<String>,
  categoryIcons: Map<String, String>,
  setCategoryIcon: (String, String?) -> Unit,
  createGroup: (String) -> Unit,
  renameGroup: suspend (String, String) -> Unit,
  deleteGroup: suspend (String) -> Unit,
  gitUrlDraft: String,
  onGitUrlDraftChange: (String) -> Unit,
  draftFolders: List<ChatPlacementFolder>,
  onFolderSelected: (ChatPlacementFolder) -> Unit,
) {
  if (initial == null) return
  val root = initial.route()
  var stack by remember(initial) { mutableStateOf(listOf(root)) }
  val route = stack.last()
  val haptics = rememberClawHaptics()
  val scope = rememberCoroutineScope()
  var dismissSignal by remember(initial) { mutableIntStateOf(0) }
  // Bumped when a pick returns to the Workspace home so its body blur-fades in
  // instead of swapping in at full opacity behind the popped card.
  var homeReveal by remember(initial) { mutableIntStateOf(0) }

  val repoRoot = placementRepoRoot(selection, agentWorkspace)
  val parentWorkspace = agentWorkspace.ifBlank { selection.workspaceFolder }
  var pageRetry by remember(initial) { mutableIntStateOf(0) }
  val pageKey = initial to pageRetry

  var folderTrail by remember(initial) { mutableStateOf(listOf(parentWorkspace)) }
  val folderPath = folderTrail.last()
  var folderListing by remember(initial) { mutableStateOf<PlacementLoad<ChatPlacementFolders>?>(null) }
  var folderRetry by remember(initial) { mutableIntStateOf(0) }
  var cloning by remember(initial) { mutableStateOf(false) }
  var cloneError by remember(initial) { mutableStateOf<String?>(null) }
  // Category picker/editor draft. The name field edits one category at a time;
  // null [categoryEditingOriginal] means the editor is creating a new one.
  var categoryRetry by remember(initial) { mutableIntStateOf(0) }
  var categoryOptions by remember(initial) { mutableStateOf<List<String>>(emptyList()) }
  var categoryName by remember(initial) { mutableStateOf("") }
  var categoryEditingOriginal by remember(initial) { mutableStateOf<String?>(null) }
  var categoryError by remember(initial) { mutableStateOf<String?>(null) }
  var categoryBusy by remember(initial) { mutableStateOf(false) }
  var categoryIconKey by remember(initial) { mutableStateOf(PlacementCategoryIcon.Layers.key) }
  LaunchedEffect(route, folderPath, folderRetry) {
    if (route != PlacementRoute.NewWorkspace) {
      return@LaunchedEffect
    }
    folderListing = PlacementLoad.Loading
    folderListing =
      try {
        PlacementLoad.Ready(loadFolders(folderPath))
      } catch (err: CancellationException) {
        throw err
      } catch (err: Throwable) {
        PlacementLoad.Failed(err.message?.takeIf { it.isNotBlank() } ?: "加载失败")
      }
  }

  // Worktree form draft.
  var worktreeDraft by remember(initial) { mutableStateOf(selection.worktree) }
  var worktreeName by remember(initial) { mutableStateOf(selection.worktreeName) }
  var worktreeBase by remember(initial) { mutableStateOf(selection.worktreeBase) }
  var worktreeError by remember(initial) { mutableStateOf<String?>(null) }

  fun push(next: PlacementRoute) {
    stack = stack + next
  }

  fun pop() {
    if (stack.size > 1) stack = stack.dropLast(1)
  }

  fun requestClose() {
    dismissSignal += 1
  }

  fun openNewWorkspace() {
    cloneError = null
    folderTrail = listOf(parentWorkspace)
    folderListing = null
    folderRetry = 0
    push(PlacementRoute.NewWorkspace)
  }

  fun parentFolderListing(): ChatPlacementFolders? = folderListing?.readyOrNull()

  fun enterFolder(folder: ChatPlacementFolder) {
    haptics.tap()
    folderTrail = folderTrail + folder.path
  }

  fun folderUp(): Boolean {
    if (folderTrail.size <= 1) return false
    folderTrail = folderTrail.dropLast(1)
    return true
  }

  fun navigateFolderTrail(index: Int) {
    if (index < 0 || index >= folderTrail.lastIndex) return
    haptics.tap()
    folderTrail = folderTrail.take(index + 1)
  }

  fun handleBack() {
    if (route == PlacementRoute.NewWorkspace && folderUp()) return
    pop()
  }

  fun applyFolder(folder: ChatPlacementFolder) {
    haptics.tap()
    onFolderSelected(folder)
    onUpdate(
      selection.copy(
        projectId = "",
        workspaceFolder = folder.path,
        workspaceLabel = folder.name,
        workspaceRepoRoot = folder.path,
        worktree = selection.deviceIsNode,
        worktreeBase = "",
        worktreeName = "",
      ),
    )
    homeReveal += 1
    pop()
  }

  fun applyProject(project: ChatPlacementProject) {
    haptics.tap()
    val folder = project.repoRoot.orEmpty()
    onUpdate(
      selection.copy(
        projectId = project.id,
        workspaceFolder = folder,
        workspaceLabel = project.displayName,
        workspaceRepoRoot = folder,
        worktree = selection.deviceIsNode,
        worktreeBase = "",
        worktreeName = "",
      ),
    )
    // The newly cloned project must show in 本地项目 without reopening the sheet.
    pageRetry += 1
    homeReveal += 1
    pop()
  }

  fun openCategoryEditor(original: String?) {
    categoryEditingOriginal = original
    categoryName = original.orEmpty()
    categoryIconKey = categoryIcons[original.orEmpty()] ?: PlacementCategoryIcon.Layers.key
    categoryError = null
    push(PlacementRoute.CategoryEdit)
  }

  fun confirmCategory() {
    if (categoryBusy) return
    val name = categoryName.trim()
    if (name.isEmpty()) {
      categoryError = "请填写分类名称。"
      return
    }
    val original = categoryEditingOriginal
    val duplicate =
      categoryOptions.any { option ->
        !option.equals(original, ignoreCase = true) && option.equals(name, ignoreCase = true)
      }
    if (duplicate) {
      categoryError = "已有同名分类。"
      return
    }
    haptics.tap()
    if (original == null) {
      createGroup(name)
      setCategoryIcon(name, categoryIconKey)
      pop()
      return
    }
    if (name == original) {
      setCategoryIcon(name, categoryIconKey)
      pop()
      return
    }
    categoryBusy = true
    scope.launch {
      try {
        renameGroup(original, name)
        setCategoryIcon(name, categoryIconKey)
        // The selected category is a live filter for the next create; follow the
        // rename so it never resurrects the retired name as a new group.
        if (selection.category.equals(original, ignoreCase = true)) {
          onUpdate(selection.copy(category = name))
        }
        pop()
      } finally {
        categoryBusy = false
      }
    }
  }

  fun deleteCategory() {
    val original = categoryEditingOriginal ?: return
    if (categoryBusy) return
    haptics.tap()
    categoryBusy = true
    scope.launch {
      try {
        deleteGroup(original)
        if (selection.category.equals(original, ignoreCase = true)) {
          onUpdate(selection.copy(category = ""))
        }
        pop()
      } finally {
        categoryBusy = false
      }
    }
  }

  fun submitGitUrl() {
    if (cloning) return
    val url = gitUrlDraft.trim()
    if (!isPlacementGitUrl(url)) {
      cloneError = "粘贴 Git 仓库地址（https:// 或 git@）"
      return
    }
    cloning = true
    cloneError = null
    scope.launch {
      try {
        applyProject(cloneProject(url))
      } catch (err: Throwable) {
        cloneError =
          err.message?.takeIf { it.isNotBlank() } ?: "克隆失败，请检查地址或网关权限。"
      } finally {
        cloning = false
      }
    }
  }

  fun confirmWorktree() {
    if (!worktreeDraft) {
      haptics.tap()
      onUpdate(selection.copy(worktree = false, worktreeBase = "", worktreeName = ""))
      requestClose()
      return
    }
    val raw = worktreeName.trim()
    val name = placementWorktreeName(raw)
    if (raw.isNotEmpty() && name.isEmpty()) {
      worktreeError = "工作树名称只能使用小写字母、数字和连字符。"
      return
    }
    if (!placementWorktreeNameValid(name)) {
      worktreeError = "工作树名称只能使用小写字母、数字和连字符。"
      return
    }
    haptics.tap()
    onUpdate(
      selection.copy(
        worktree = true,
        worktreeBase = worktreeBase.trim(),
        worktreeName = name,
      ),
    )
    worktreeError = null
    requestClose()
  }

  val actionIcon: ImageVector? =
    when (route) {
      PlacementRoute.Category -> MiuixIcons.Medium.MiuixAdd
      PlacementRoute.CategoryEdit -> MiuixIcons.Medium.MiuixOk
      PlacementRoute.Workspace -> MiuixIcons.Medium.MiuixAdd
      PlacementRoute.Worktree -> MiuixIcons.Medium.MiuixOk
      else -> null
    }
  val actionDescription: String? =
    when (route) {
      PlacementRoute.Category -> "新建分类"
      PlacementRoute.CategoryEdit -> "确认"
      PlacementRoute.Workspace -> "新建工作区"
      PlacementRoute.Worktree -> "确定"
      else -> null
    }
  val onAction: (() -> Unit)? =
    when (route) {
      PlacementRoute.Category -> ({ haptics.tap(); openCategoryEditor(null) })
      PlacementRoute.CategoryEdit -> ::confirmCategory
      PlacementRoute.Workspace -> ({ haptics.tap(); openNewWorkspace() })
      PlacementRoute.Worktree -> ::confirmWorktree
      else -> null
    }
  val actionEnabled =
    if (route == PlacementRoute.CategoryEdit) {
      categoryName.isNotBlank() && !categoryBusy
    } else {
      true
    }

  PlacementSheetFrame(
    contentKey = "${route.name}:$homeReveal",
    title =
      if (route == PlacementRoute.CategoryEdit && categoryEditingOriginal == null) {
        "新建分类"
      } else {
        route.title
      },
    canGoBack = stack.size > 1,
    onBack = ::handleBack,
    onDismiss = onDismiss,
    dismissSignal = dismissSignal,
    actionIcon = actionIcon,
    actionDescription = actionDescription,
    actionEnabled = actionEnabled,
    actionLoading = route == PlacementRoute.CategoryEdit && categoryBusy,
    onAction = onAction,
  ) {
    when (route) {
      PlacementRoute.Category -> {
        val groupsLoad = placementLoad("$pageKey|categories|$categoryRetry") { loadGroups() }
        LaunchedEffect(groupsLoad) {
          val ready = groupsLoad as? PlacementLoad.Ready ?: return@LaunchedEffect
          categoryOptions = ready.value
          // The remembered category may have been renamed or dissolved on another
          // client; drop it once the catalog proves it is gone.
          val current = selection.category.trim()
          if (current.isNotEmpty() && ready.value.none { it.equals(current, ignoreCase = true) }) {
            onUpdate(selection.copy(category = ""))
          }
        }
        PlacementCategoryPage(
          selection = selection,
          groupsLoad = groupsLoad,
          categoryIcons = categoryIcons,
          onSelect = { category ->
            haptics.tap()
            onUpdate(selection.copy(category = category))
            // A picked category is the whole point of this card; return to the draft.
            requestClose()
          },
          onEdit = { openCategoryEditor(it) },
          onRetry = { categoryRetry += 1 },
        )
      }

      PlacementRoute.CategoryEdit -> {
        PlacementCategoryEditorPage(
          name = categoryName,
          error = categoryError,
          iconKey = categoryIconKey,
          onNameChange = {
            categoryName = it
            categoryError = null
          },
          onIconKeyChange = { categoryIconKey = it },
          onConfirm = ::confirmCategory,
          onDelete = if (categoryEditingOriginal != null) ::deleteCategory else null,
        )
      }

      PlacementRoute.Device -> {
        val devicesLoad = placementLoad(pageKey) { loadDevices() }
        val branchesLoad = placementLoad("$repoRoot|$pageRetry") { loadBranches(repoRoot) }
        PlacementDevicePage(
          selection = selection,
          devicesLoad = devicesLoad,
          gitStatus = branchesLoad.readyOrNull()?.repositoryStatus,
          onUpdate = onUpdate,
          onRetry = { pageRetry += 1 },
        )
      }

      PlacementRoute.Workspace -> {
        val projectsLoad = placementLoad(pageKey) { loadProjects() }
        PlacementProjectPage(
          selection = selection,
          agentWorkspace = agentWorkspace,
          projectsLoad = projectsLoad,
          draftFolders = draftFolders,
          onUpdate = onUpdate,
          onRetry = { pageRetry += 1 },
        )
      }

      PlacementRoute.NewWorkspace -> {
        val listing = parentFolderListing()
        val folders = listing?.entries?.filterNot { it.hidden }.orEmpty()
        PlacementNewWorkspacePage(
          gitUrlDraft = gitUrlDraft,
          onGitUrlDraftChange = onGitUrlDraftChange,
          folders = folders,
          selectedFolder = selection.workspaceFolder,
          trail = folderTrail,
          onNavigateCrumb = ::navigateFolderTrail,
          listingLoad = folderListing,
          cloning = cloning,
          cloneError = cloneError,
          onClone = ::submitGitUrl,
          onRetry = { folderRetry += 1 },
          onSelectFolder = { applyFolder(it) },
          onEnterFolder = { enterFolder(it) },
        )
      }

      PlacementRoute.Worktree -> {
        val branchesLoad = placementLoad("$repoRoot|$pageRetry") { loadBranches(repoRoot) }
        PlacementWorktreePage(
          selection = selection,
          repoRoot = repoRoot,
          draftEnabled = worktreeDraft,
          onDraftEnabledChange = {
            worktreeDraft = it
            worktreeError = null
          },
          name = worktreeName,
          onNameChange = {
            worktreeName = it
            worktreeDraft = true
            worktreeError = null
          },
          base = worktreeBase,
          branchesLoad = branchesLoad,
          error = worktreeError,
          onOpenBranchPicker = {
            worktreeDraft = true
            worktreeError = null
            push(PlacementRoute.BranchPicker)
          },
        )
      }

      PlacementRoute.BranchPicker -> {
        val branchesLoad = placementLoad("$repoRoot|$pageRetry") { loadBranches(repoRoot) }
        PlacementBranchPickerPage(
          selected = worktreeBase,
          load = branchesLoad,
          onRetry = { pageRetry += 1 },
          onSelect = { branch ->
            haptics.tap()
            worktreeBase = branch
            worktreeDraft = true
            worktreeError = null
            pop()
          },
        )
      }
    }
  }
}

/** Scroll state of the enclosing placement sheet body, for scroll-linked chrome inside it. */
internal val LocalPlacementSheetScrollState =
  androidx.compose.runtime.compositionLocalOf<androidx.compose.foundation.ScrollState?> { null }

@Composable
internal fun PlacementSheetFrame(
  contentKey: String,
  title: String,
  canGoBack: Boolean,
  onBack: () -> Unit,
  onDismiss: () -> Unit,
  dismissSignal: Int,
  actionIcon: ImageVector?,
  actionDescription: String?,
  actionEnabled: Boolean = true,
  actionLoading: Boolean = false,
  onAction: (() -> Unit)?,
  /** Body space reserved below the sheet header for a [pinnedContent] bar. */
  pinnedHeight: Dp = 0.dp,
  /** Fixed bar under the sheet header that stays put while the body scrolls under it. */
  pinnedContent: (@Composable () -> Unit)? = null,
  /** Root-level overlay drawn above the sheet with access to its backdrop (e.g. morph menus). */
  overlayContent: (@Composable (Backdrop) -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val topBarMetrics = clawTopBarMetrics()
  val scope = rememberCoroutineScope()
  val backdrop = rememberClawBackdrop()
  val sheetScrollState = rememberScrollState()
  LaunchedEffect(contentKey) { sheetScrollState.scrollTo(0) }
  val scrimInteraction = remember { MutableInteractionSource() }
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { visible = true }
  val closeSheet: () -> Unit = {
    visible = false
    scope.launch {
      delay(240)
      onDismiss()
    }
  }
  LaunchedEffect(dismissSignal) {
    if (dismissSignal > 0 && visible) closeSheet()
  }
  val goBack: () -> Unit = {
    if (canGoBack) onBack() else closeSheet()
  }
  BackHandler(onBack = goBack)
  val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val density = LocalDensity.current
  val sheetChromeThreshold = with(density) { 8.dp.toPx() }
  val sheetChromeAlpha by
    animateFloatAsState(
      targetValue = if (sheetScrollState.value > sheetChromeThreshold) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "placementSheetChrome",
    )
  var contentHeightPx by remember(contentKey) { mutableIntStateOf(0) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val screenHeight = maxHeight
    val upperBound = (screenHeight * 0.92f).coerceAtLeast(280.dp)
    val lowerBound = (screenHeight * 0.32f).coerceAtLeast(240.dp).coerceAtMost(upperBound)
    val contentHeight = with(density) { contentHeightPx.toDp() }
    val fittedHeight = (contentHeight + 96.dp).coerceIn(lowerBound, upperBound)
    val snapStops =
      remember(fittedHeight, lowerBound, upperBound, screenHeight) {
        listOf(
          fittedHeight,
          (screenHeight * 0.68f).coerceIn(lowerBound, upperBound),
          upperBound,
        ).distinct().sorted()
      }
    var sheetHeight by remember { mutableStateOf(fittedHeight) }
    LaunchedEffect(fittedHeight) {
      // Grows to fit new content, but never shrinks on a route push: the card
      // must keep its top edge when drilling into a shorter form.
      if (fittedHeight > sheetHeight) {
        animate(sheetHeight.value, fittedHeight.value, animationSpec = tween(260, easing = FastOutSlowInEasing)) { value, _ ->
          sheetHeight = value.dp
        }
      }
    }
    fun snapSheetHeight() {
      val target = snapStops.minBy { abs(it.value - sheetHeight.value) }
      scope.launch {
        animate(sheetHeight.value, target.value, animationSpec = tween(240, easing = FastOutSlowInEasing)) { value, _ ->
          sheetHeight = value.dp
        }
      }
    }
    val resizeDrag =
      rememberDraggableState { deltaPx ->
        val next = sheetHeight.value - deltaPx / density.density
        sheetHeight = next.coerceIn(lowerBound.value, upperBound.value).dp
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
            .background(Color.Black.copy(alpha = if (dark) 0.5f else 0.28f))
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
            .height(sheetHeight),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .clip(sheetShape)
              .background(colors.canvas),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(
                  Brush.verticalGradient(
                    0f to colors.canvas,
                    0.82f to colors.canvas,
                    1f to colors.primary.copy(alpha = if (dark) 0.14f else 0.06f),
                  ),
                ),
          ) {
            PlacementSheetBody(
              contentKey = contentKey,
              bottomInset = navBarBottom,
              scrollState = sheetScrollState,
              topExtraInset = if (pinnedContent != null) pinnedHeight else 0.dp,
              onMeasured = { contentHeightPx = it },
              content = content,
            )
          }
          Box(
            modifier =
              Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(PlacementSheetHeaderHeight)
                .clawBackdropTopBar(backdrop),
          )
          if (pinnedContent != null) {
            Box(
              modifier =
                Modifier
                  .align(Alignment.TopCenter)
                  .fillMaxWidth()
                  .padding(top = PlacementSheetHeaderHeight + 16.dp, start = 16.dp, end = 16.dp),
            ) {
              androidx.compose.runtime.CompositionLocalProvider(
                LocalPlacementSheetScrollState provides sheetScrollState,
              ) {
                pinnedContent()
              }
            }
          }
        }
        // Header controls stay outside the rounded sheet clip so the glass discs
        // keep their full drop shadow instead of having it cut off at the corner.
        Box(
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(PlacementSheetHeaderHeight),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(34.dp)
                .draggable(
                  state = resizeDrag,
                  orientation = Orientation.Vertical,
                  onDragStopped = { snapSheetHeight() },
                ),
            contentAlignment = Alignment.TopCenter,
          ) {
            Box(
              modifier =
                Modifier
                  .padding(top = 8.dp)
                  .width(36.dp)
                  .height(4.dp)
                  .clip(RoundedCornerShape(percent = 50))
                  .background(colors.borderStrong),
            )
          }
          Crossfade(
            targetState = title,
            animationSpec = tween(durationMillis = 240),
            label = "placementSheetTitle",
            modifier =
              Modifier
                .align(Alignment.Center)
                .padding(horizontal = 66.dp),
          ) { currentTitle ->
            Text(
              text = currentTitle,
              style =
                ClawTheme.type.section.copy(
                  fontSize = topBarMetrics.titleSize,
                  fontWeight = FontWeight.SemiBold,
                ),
              color = colors.text,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          ClawGlassTopBarButton(
            contentDescription = "返回",
            chromeAlpha = sheetChromeAlpha,
            backdrop = backdrop,
            onClick = goBack,
            pressFeedback = true,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 10.dp, start = 10.dp),
          ) {
            ClawTopBarBackIcon(tint = colors.text)
          }
          if (actionIcon != null && onAction != null) {
            ClawGlassTopBarButton(
              contentDescription = actionDescription.orEmpty(),
              chromeAlpha = sheetChromeAlpha,
              backdrop = backdrop,
              enabled = actionEnabled,
              onClick = onAction,
              pressFeedback = true,
              modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp),
            ) {
              if (actionLoading) {
                CircularProgressIndicator(
                  color = colors.text,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(20.dp),
                )
              } else {
                Icon(
                  imageVector = actionIcon,
                  contentDescription = null,
                  modifier = Modifier.size(22.dp),
                  tint = if (actionEnabled) colors.text else colors.textSubtle,
                )
              }
            }
          }
        }
      }
    }
      overlayContent?.invoke(backdrop)
  }
  }
}

@Composable
private fun PlacementSheetBody(
  contentKey: String,
  bottomInset: androidx.compose.ui.unit.Dp,
  scrollState: androidx.compose.foundation.ScrollState,
  topExtraInset: androidx.compose.ui.unit.Dp,
  onMeasured: (Int) -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  key(contentKey) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
      delay(60)
      shown = true
    }
    val reveal by
      animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "placementSheetContent",
      )
    // Blur-first entry with a small rise: swapping pages reads as a soft focus
    // pull instead of a hard cut behind the popped card.
    val revealModifier =
      if (reveal < 1f) {
        Modifier
          .graphicsLayer {
            alpha = reveal
            translationY = (1f - reveal) * 14.dp.toPx()
            val scale = 0.982f + 0.018f * reveal
            scaleX = scale
            scaleY = scale
          }
          .chainRevealBlur(reveal, maxBlurDp = 18f)
      } else {
        Modifier
      }
    androidx.compose.runtime.CompositionLocalProvider(
      LocalPlacementSheetScrollState provides scrollState,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .then(revealModifier)
              .padding(
                start = 16.dp,
                end = 16.dp,
                top = PlacementSheetHeaderHeight + 16.dp + topExtraInset,
                bottom = bottomInset + 28.dp,
              )
              .onSizeChanged { onMeasured(it.height) },
          verticalArrangement = Arrangement.spacedBy(10.dp),
          content = content,
        )
      }
    }
  }
}

@Composable
private fun PlacementSectionLabel(text: String) {
  Text(
    text = text,
    style = ClawTheme.type.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    color = ClawTheme.colors.textMuted,
    modifier = Modifier.padding(start = 6.dp, top = 2.dp),
  )
}

@Composable
private fun PlacementCard(content: @Composable ColumnScope.() -> Unit) {
  val colors = ClawTheme.colors
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(smoothCornerShape(PlacementPillHeight / 2))
        .background(colors.surface),
    content = content,
  )
}

@Composable
private fun PlacementRow(
  icon: ImageVector,
  title: String,
  detail: String? = null,
  selected: Boolean,
  enabled: Boolean = true,
  restingBackground: Color = Color.Transparent,
  openButtonBackground: Color? = null,
  onOpenFolder: (() -> Unit)? = null,
  openDescription: String = "进入文件夹",
  onClick: () -> Unit,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  val background by
    animateColorAsState(
      targetValue = if (selected) PlacementSelectedBlue else restingBackground,
      animationSpec = tween(durationMillis = 190),
      label = "placementRowBackground",
    )
  val ink by
    animateColorAsState(
      targetValue = if (selected) PlacementSelectedInk else colors.text,
      animationSpec = tween(durationMillis = 190),
      label = "placementRowInk",
    )
  val mutedInk by
    animateColorAsState(
      targetValue = if (selected) PlacementSelectedInk.copy(alpha = 0.82f) else colors.textMuted,
      animationSpec = tween(durationMillis = 190),
      label = "placementRowMutedInk",
    )
  val shape = smoothCornerShape(PlacementPillHeight / 2)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 54.dp)
        .clip(shape)
        .background(background)
        .clickable(enabled = enabled) {
          haptics.tap()
          onClick()
        }
        .padding(horizontal = 14.dp, vertical = 9.dp)
        .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (selected) ink else colors.textMuted,
      modifier = Modifier.size(20.dp),
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = title,
        style = ClawTheme.type.body.copy(fontSize = 15.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
        color = ink,
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
      )
      detail?.takeIf { it.isNotBlank() }?.let {
        Text(
          text = it,
          style = ClawTheme.type.caption,
          color = mutedInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (onOpenFolder != null) {
      Box(
        modifier =
          Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(
              if (selected) {
                Color.White.copy(alpha = 0.18f)
              } else {
                openButtonBackground ?: colors.surface
              },
            )
            .clickable {
              haptics.tap()
              onOpenFolder()
            },
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = MiuixIcons.Medium.MiuixChevronForward,
          contentDescription = openDescription,
          tint = if (selected) ink else colors.textMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun PlacementStateCard(
  message: String,
  loading: Boolean = false,
  onRetry: (() -> Unit)? = null,
) {
  val colors = ClawTheme.colors
  PlacementCard {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (loading) {
        CircularProgressIndicator(color = colors.primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
      }
      Text(
        text = message,
        style = ClawTheme.type.body,
        color = colors.textMuted,
        textAlign = TextAlign.Center,
      )
      if (onRetry != null && !loading) {
        Text(
          text = "重试",
          style = ClawTheme.type.body.copy(fontWeight = FontWeight.Medium),
          color = colors.primary,
          modifier =
            Modifier
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onRetry)
              .padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }
    }
  }
}

@Composable
private fun PlacementDevicePage(
  selection: ChatPlacementSelection,
  devicesLoad: PlacementLoad<List<ChatPlacementDevice>>,
  gitStatus: String?,
  onUpdate: (ChatPlacementSelection) -> Unit,
  onRetry: () -> Unit,
) {
  when (devicesLoad) {
    PlacementLoad.Loading -> PlacementStateCard(message = "正在加载设备…", loading = true)
    is PlacementLoad.Failed -> PlacementStateCard(message = devicesLoad.message, onRetry = onRetry)
    is PlacementLoad.Ready -> {
      val repoNeedsGit = gitStatus == "not_git"
      val repoUnknown = gitStatus == "unavailable"
      devicesLoad.value.forEach { device ->
        val nodeBlocked = device.isNode && (repoNeedsGit || repoUnknown) && device.enabled
        val enabled = device.enabled && !nodeBlocked
        val detail =
          when {
            nodeBlocked && repoNeedsGit -> "当前工作区不是 Git 仓库，无法在设备上运行"
            nodeBlocked -> "无法确认当前工作区，暂不能在设备上运行"
            else -> device.detail
          }
        PlacementRow(
          icon = if (device.isNode) MiuixIcons.Medium.MiuixSearchDevice else MiuixIcons.Medium.MiuixHome,
          title = device.label,
          detail = detail,
          selected =
            if (device.isNode) {
              selection.deviceIsNode && selection.deviceId == device.id
            } else {
              !selection.deviceIsNode && selection.deviceId.isBlank()
            },
          enabled = enabled,
          onClick = {
            onUpdate(
              if (device.isNode) {
                selection.copy(
                  deviceId = device.id,
                  deviceLabel = device.label,
                  deviceIsNode = true,
                  worktree = true,
                )
              } else {
                selection.copy(deviceId = "", deviceLabel = "", deviceIsNode = false)
              },
            )
          },
        )
      }
    }
  }
}

@Composable
private fun PlacementProjectPage(
  selection: ChatPlacementSelection,
  agentWorkspace: String,
  projectsLoad: PlacementLoad<ChatPlacementProjects>,
  draftFolders: List<ChatPlacementFolder>,
  onUpdate: (ChatPlacementSelection) -> Unit,
  onRetry: () -> Unit,
) {
  when (projectsLoad) {
    PlacementLoad.Loading -> PlacementStateCard(message = "正在加载工作区…", loading = true)
    is PlacementLoad.Failed -> PlacementStateCard(message = projectsLoad.message, onRetry = onRetry)
    is PlacementLoad.Ready -> {
      val projects = projectsLoad.value.projects
      val recents = projectsLoad.value.recents
      val gatewayFolderPaths =
        recents.filterIsInstance<ChatPlacementRecent.Folder>().mapTo(mutableSetOf()) { it.path }
      // Folders picked in this draft stay here until the new-session page closes.
      val transientFolders = draftFolders.filterNot { it.path in gatewayFolderPaths }
      val hasRecents = transientFolders.isNotEmpty() || recents.isNotEmpty()
      if (hasRecents) {
        PlacementSectionLabel("最近")
        PlacementCard {
          transientFolders.forEach { folder ->
            PlacementRow(
              icon = MiuixIcons.Medium.MiuixFolder,
              title = folder.name,
              selected = selection.projectId.isBlank() && selection.workspaceFolder == folder.path,
              onClick = {
                onUpdate(
                  selection.copy(
                    projectId = "",
                    workspaceFolder = folder.path,
                    workspaceLabel = folder.name,
                    workspaceRepoRoot = folder.path,
                    worktree = selection.deviceIsNode,
                    worktreeBase = "",
                    worktreeName = "",
                  ),
                )
              },
            )
          }
          recents.forEach { recent ->
            when (recent) {
              is ChatPlacementRecent.Folder ->
                PlacementRow(
                  icon = MiuixIcons.Medium.MiuixFolder,
                  title = recent.name,
                  selected = selection.projectId.isBlank() && selection.workspaceFolder == recent.path,
                  onClick = {
                    onUpdate(
                      selection.copy(
                        projectId = "",
                        workspaceFolder = recent.path,
                        workspaceLabel = recent.name,
                        workspaceRepoRoot = recent.path,
                        worktree = selection.deviceIsNode,
                        worktreeBase = "",
                        worktreeName = "",
                      ),
                    )
                  },
                )

              is ChatPlacementRecent.Project -> {
                val project = projects.firstOrNull { it.id == recent.projectId }
                PlacementRow(
                  icon = MiuixIcons.Medium.MiuixMerge,
                  title = recent.name,
                  selected = selection.projectId == recent.projectId,
                  onClick = {
                    onUpdate(
                      selection.copy(
                        projectId = recent.projectId,
                        workspaceFolder = placementProjectFolder(project, agentWorkspace),
                        workspaceLabel = recent.name,
                        workspaceRepoRoot = placementProjectFolder(project, agentWorkspace),
                        worktree = selection.deviceIsNode,
                        worktreeBase = "",
                        worktreeName = "",
                      ),
                    )
                  },
                )
              }
            }
          }
        }
      }
      PlacementSectionLabel("本地项目")
      PlacementCard {
        if (projects.isEmpty()) {
          Text(
            text = "还没有本地项目。用右上角的 ＋ 新建工作区。",
            style = ClawTheme.type.body,
            color = ClawTheme.colors.textMuted,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
          )
        } else {
          projects.forEach { project ->
            val projectFolder = placementProjectFolder(project, agentWorkspace)
            val isSelected =
              if (selection.projectId.isNotBlank()) {
                selection.projectId == project.id
              } else {
                project.source == "workspace" && selection.workspaceFolder == projectFolder
              }
            PlacementRow(
              icon = if (project.source == "workspace") MiuixIcons.Medium.MiuixFolder else MiuixIcons.Medium.MiuixMerge,
              title = project.displayName,
              selected = isSelected,
              onClick = {
                onUpdate(
                  selection.copy(
                    projectId = project.id,
                    workspaceFolder = projectFolder,
                    workspaceLabel = project.displayName,
                    workspaceRepoRoot = projectFolder,
                    worktree = selection.deviceIsNode,
                    worktreeBase = "",
                    worktreeName = "",
                  ),
                )
              },
            )
          }
        }
      }
    }
  }
}

private fun placementProjectFolder(
  project: ChatPlacementProject?,
  agentWorkspace: String,
): String =
  project?.repoRoot ?: if (project?.source == "workspace") agentWorkspace else ""

@Composable
private fun PlacementCategoryPage(
  selection: ChatPlacementSelection,
  groupsLoad: PlacementLoad<List<String>>,
  categoryIcons: Map<String, String>,
  onSelect: (String) -> Unit,
  onEdit: (String) -> Unit,
  onRetry: () -> Unit,
) {
  val colors = ClawTheme.colors
  when (groupsLoad) {
    PlacementLoad.Loading -> PlacementStateCard(message = "正在加载分类…", loading = true)
    is PlacementLoad.Failed -> PlacementStateCard(message = groupsLoad.message, onRetry = onRetry)
    is PlacementLoad.Ready -> {
      PlacementSectionLabel("选择分类")
      // Each category is its own card, like the system device list: one tap target,
      // one blue selected surface, and a round edit affordance on the right.
      PlacementRow(
        icon = MiuixIcons.Medium.MiuixAll,
        title = "未分组",
        selected = selection.category.isBlank(),
        restingBackground = colors.surface,
        onClick = { onSelect("") },
      )
      groupsLoad.value.forEach { category ->
        PlacementRow(
          icon = placementCategoryIcon(categoryIcons[category]),
          title = category,
          selected = selection.category.equals(category, ignoreCase = true),
          restingBackground = colors.surface,
          openButtonBackground = colors.surfacePressed,
          onOpenFolder = { onEdit(category) },
          openDescription = "编辑分类",
          onClick = { onSelect(category) },
        )
      }
      if (groupsLoad.value.isEmpty()) {
        Text(
          text = "还没有分类。用右上角的 ＋ 新建分类。",
          style = ClawTheme.type.body,
          color = colors.textMuted,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }
  }
}

@Composable
private fun PlacementCategoryEditorPage(
  name: String,
  error: String?,
  iconKey: String,
  onNameChange: (String) -> Unit,
  onIconKeyChange: (String) -> Unit,
  onConfirm: () -> Unit,
  onDelete: (() -> Unit)?,
) {
  val colors = ClawTheme.colors
  val keyboard = LocalSoftwareKeyboardController.current
  val focusRequester = remember { FocusRequester() }
  // Let the page's blur reveal land before the IME takes over the screen.
  LaunchedEffect(Unit) {
    delay(160)
    focusRequester.requestFocus()
  }
  PlacementCard {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 56.dp)
          .clip(smoothCornerShape(PlacementPillHeight / 2))
          .clickable { focusRequester.requestFocus() }
          .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "分类名称",
        style = ClawTheme.type.body.copy(fontSize = 15.sp),
        color = colors.text,
      )
      BasicTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        textStyle = TextStyle(color = colors.text, fontSize = 15.sp, textAlign = TextAlign.End),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions =
          KeyboardActions(onDone = {
            keyboard?.hide()
            onConfirm()
          }),
        cursorBrush = SolidColor(colors.primary),
        modifier = Modifier.weight(1f).focusRequester(focusRequester),
        decorationBox = { inner ->
          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            if (name.isEmpty()) {
              Text(
                text = "必填",
                style = ClawTheme.type.body.copy(fontSize = 15.sp),
                color = colors.textSubtle,
                textAlign = TextAlign.End,
              )
            }
            inner()
          }
        },
      )
    }
  }
  error?.let {
    Text(
      text = it,
      style = ClawTheme.type.caption,
      color = colors.warning,
      modifier = Modifier.padding(horizontal = 8.dp),
    )
  }
  PlacementCategoryIconPicker(iconKey = iconKey, onIconKeyChange = onIconKeyChange)
  if (onDelete != null) {
    PlacementCard {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(smoothCornerShape(PlacementPillHeight / 2))
            .clickable {
              keyboard?.hide()
              onDelete()
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = MiuixIcons.Medium.MiuixDelete,
          contentDescription = null,
          tint = colors.danger,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "删除分类",
          style = ClawTheme.type.body.copy(fontSize = 15.sp),
          color = colors.danger,
        )
      }
    }
  }
}

/** Local-only glyph matrix; the chosen key rides in prefs, never in sessions.groups. */
@Composable
private fun PlacementCategoryIconPicker(
  iconKey: String,
  onIconKeyChange: (String) -> Unit,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  PlacementCard {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "分类图标",
        style = ClawTheme.type.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        color = colors.textMuted,
      )
      PlacementCategoryIcon.entries.chunked(4).forEach { row ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          row.forEach { option ->
            val selected = option.key == iconKey
            val tileShape = smoothCornerShape(16.dp)
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clip(tileShape)
                  .background(colors.surfacePressed)
                  .then(
                    if (selected) {
                      Modifier.border(1.5.dp, PlacementSelectedBlue, tileShape)
                    } else {
                      Modifier
                    },
                  )
                  .clickable {
                    haptics.tap()
                    onIconKeyChange(option.key)
                  },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = option.icon,
                contentDescription = option.label,
                tint = if (selected) PlacementSelectedBlue else colors.textMuted,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Location trail above the folder rows: ancestor capsules jump back to that
 * directory, the trailing capsule is the current one. Scrolls to the deepest
 * segment when the path grows past the card width.
 */
@Composable
private fun PlacementFolderBreadcrumb(
  trail: List<String>,
  onNavigateCrumb: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ClawTheme.colors
  val haptics = rememberClawHaptics()
  val scroll = rememberScrollState()
  LaunchedEffect(trail, scroll.maxValue) {
    if (scroll.maxValue > 0) scroll.scrollTo(scroll.maxValue)
  }
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .horizontalScroll(scroll),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    trail.forEachIndexed { index, path ->
      if (index > 0) {
        Icon(
          imageVector = MiuixIcons.Medium.MiuixChevronForward,
          contentDescription = null,
          tint = colors.textSubtle,
          modifier = Modifier.padding(horizontal = 2.dp).size(13.dp),
        )
      }
      val current = index == trail.lastIndex
      val label = placementFolderName(path).ifBlank { path.ifBlank { "工作区" } }
      Box(
        modifier =
          Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(
              if (current) PlacementSelectedBlue.copy(alpha = 0.14f) else colors.surfacePressed,
            )
            .then(
              if (current) {
                Modifier
              } else {
                Modifier.clickable {
                  haptics.tap()
                  onNavigateCrumb(index)
                }
              },
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = ClawTheme.type.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
          color = if (current) PlacementSelectedBlue else colors.textMuted,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun PlacementNewWorkspacePage(
  gitUrlDraft: String,
  onGitUrlDraftChange: (String) -> Unit,
  folders: List<ChatPlacementFolder>,
  selectedFolder: String,
  trail: List<String>,
  onNavigateCrumb: (Int) -> Unit,
  listingLoad: PlacementLoad<ChatPlacementFolders>?,
  cloning: Boolean,
  cloneError: String?,
  onClone: () -> Unit,
  onRetry: () -> Unit,
  onSelectFolder: (ChatPlacementFolder) -> Unit,
  onEnterFolder: (ChatPlacementFolder) -> Unit,
) {
  val colors = ClawTheme.colors
  val keyboard = LocalSoftwareKeyboardController.current
  val gitFocus = remember { FocusRequester() }

  // Same entry as the Control UI project search: paste a Git URL to clone and
  // register a project. The gateway owns URL validation and the checkout.
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(48.dp)
        .clip(RoundedCornerShape(percent = 50))
        .background(colors.surfacePressed)
        .clickable { gitFocus.requestFocus() }
        .padding(start = 14.dp, end = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = MiuixIcons.Medium.MiuixLink,
      contentDescription = null,
      tint = colors.textMuted,
      modifier = Modifier.size(16.dp),
    )
    BasicTextField(
      value = gitUrlDraft,
      onValueChange = onGitUrlDraftChange,
      singleLine = true,
      textStyle = TextStyle(color = colors.text, fontSize = 14.sp),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions =
        KeyboardActions(onDone = {
          keyboard?.hide()
          if (!cloning) onClone()
        }),
      cursorBrush = SolidColor(colors.primary),
      modifier = Modifier.weight(1f).focusRequester(gitFocus),
      decorationBox = { inner ->
        Box {
          if (gitUrlDraft.isEmpty()) {
            Text(
              text = "粘贴 Git 仓库地址",
              style = ClawTheme.type.body.copy(fontSize = 14.sp),
              color = colors.textSubtle,
            )
          }
          inner()
        }
      },
    )
    Box(
      modifier =
        Modifier
          .size(34.dp)
          .clip(CircleShape)
          .clickable(enabled = !cloning) {
            keyboard?.hide()
            onClone()
          },
      contentAlignment = Alignment.Center,
    ) {
      if (cloning) {
        CircularProgressIndicator(color = colors.textMuted, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
      } else {
        Icon(
          imageVector = MiuixIcons.Medium.MiuixForward,
          contentDescription = "克隆",
          tint = colors.textMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
  cloneError?.let {
    Text(
      text = it,
      style = ClawTheme.type.caption,
      color = colors.warning,
      modifier = Modifier.padding(horizontal = 8.dp),
    )
  }

  Text(
    text = "选择文件夹",
    style = ClawTheme.type.caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    color = colors.textMuted,
    modifier = Modifier.padding(start = 6.dp, top = 2.dp),
  )
  PlacementFolderBreadcrumb(
    trail = trail,
    onNavigateCrumb = onNavigateCrumb,
    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
  )
  when {
    listingLoad is PlacementLoad.Failed ->
      PlacementStateCard(message = listingLoad.message, onRetry = onRetry)

    folders.isNotEmpty() ->
      folders.forEach { folder ->
        PlacementRow(
          icon = MiuixIcons.Medium.MiuixFolder,
          title = folder.name,
          selected = selectedFolder == folder.path,
          restingBackground = colors.surfacePressed,
          onOpenFolder = { onEnterFolder(folder) },
          onClick = { onSelectFolder(folder) },
        )
      }

    listingLoad is PlacementLoad.Loading || listingLoad == null ->
      PlacementStateCard(message = "正在加载文件夹…", loading = true)

    else ->
      Text(
        text = "这个工作区没有子文件夹。",
        style = ClawTheme.type.body,
        color = colors.textMuted,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      )
  }
}

@Composable
private fun PlacementWorktreePage(
  selection: ChatPlacementSelection,
  repoRoot: String,
  draftEnabled: Boolean,
  onDraftEnabledChange: (Boolean) -> Unit,
  name: String,
  onNameChange: (String) -> Unit,
  base: String,
  branchesLoad: PlacementLoad<ChatPlacementBranches>,
  error: String?,
  onOpenBranchPicker: () -> Unit,
) {
  val colors = ClawTheme.colors
  val keyboard = LocalSoftwareKeyboardController.current
  val focusRequester = remember { FocusRequester() }
  when (branchesLoad) {
    PlacementLoad.Loading -> PlacementStateCard(message = "正在检查工作区…", loading = true)
    is PlacementLoad.Failed -> PlacementStateCard(message = branchesLoad.message)
    is PlacementLoad.Ready -> {
      val branches = branchesLoad.value
      if (!branches.isGit) {
        PlacementCard {
          Text(
            text = "这个工作区不是 Git 仓库，不能创建或切换工作树。",
            style = ClawTheme.type.body,
            color = colors.textMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
          )
        }
      } else {
        PlacementSectionLabel("检出")
        PlacementCard {
          PlacementRow(
            icon = MiuixIcons.Medium.MiuixMerge,
            title = "当前检出",
            detail = branches.headBranch ?: repoRoot,
            selected = !draftEnabled,
            onClick = { onDraftEnabledChange(false) },
          )
        }
        PlacementSectionLabel("新建工作树")
        PlacementCard {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(smoothCornerShape(PlacementPillHeight / 2))
                .background(if (draftEnabled) colors.surfacePressed.copy(alpha = 0.4f) else Color.Transparent)
                .clickable {
                  onDraftEnabledChange(true)
                  focusRequester.requestFocus()
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("工作树名称", style = ClawTheme.type.body.copy(fontSize = 15.sp), color = colors.text)
            BasicTextField(
              value = name,
              onValueChange = onNameChange,
              singleLine = true,
              textStyle =
                TextStyle(
                  color = colors.text,
                  fontSize = 15.sp,
                  textAlign = TextAlign.End,
                ),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
              cursorBrush = SolidColor(colors.primary),
              modifier = Modifier.weight(1f).focusRequester(focusRequester),
              decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterEnd) {
                  if (name.isEmpty()) {
                    Text(
                      text = "留空则不新建",
                      style = ClawTheme.type.body.copy(fontSize = 15.sp),
                      color = colors.textSubtle,
                      textAlign = TextAlign.End,
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                  inner()
                }
              },
            )
          }
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onOpenBranchPicker)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("基础分支", style = ClawTheme.type.body.copy(fontSize = 15.sp), color = colors.text)
            Text(
              text = base.ifBlank { branches.defaultBranch ?: branches.headBranch ?: "默认分支" },
              style = ClawTheme.type.body.copy(fontSize = 14.sp),
              color = colors.textMuted,
              maxLines = 1,
              overflow = TextOverflow.MiddleEllipsis,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(1f),
            )
          }
        }
        Text(
          text = "新工作树会创建分支 openclaw/${name.ifBlank { "名称" }}，会话在独立副本里运行。",
          style = ClawTheme.type.caption,
          color = colors.textMuted,
          modifier = Modifier.padding(horizontal = 8.dp),
        )
        error?.let {
          Text(
            text = it,
            style = ClawTheme.type.caption,
            color = colors.warning,
            modifier = Modifier.padding(horizontal = 8.dp),
          )
        }
        if (selection.deviceIsNode) {
          Text(
            text = "已选择设备：新会话必须使用工作树。",
            style = ClawTheme.type.caption,
            color = colors.textMuted,
            modifier = Modifier.padding(horizontal = 8.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun PlacementBranchPickerPage(
  selected: String,
  load: PlacementLoad<ChatPlacementBranches>,
  onRetry: () -> Unit,
  onSelect: (String) -> Unit,
) {
  val colors = ClawTheme.colors
  when (load) {
    PlacementLoad.Loading -> PlacementStateCard(message = "正在加载分支…", loading = true)
    is PlacementLoad.Failed -> PlacementStateCard(message = load.message, onRetry = onRetry)
    is PlacementLoad.Ready -> {
      val branches = load.value
      PlacementCard {
        if (branches.branches.isEmpty()) {
          Text(
            text = "这个仓库还没有可用的分支。",
            style = ClawTheme.type.body,
            color = colors.textMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
          )
        } else {
          branches.branches.forEach { branch ->
            PlacementRow(
              icon = MiuixIcons.Medium.MiuixMerge,
              title = branch.name,
              detail =
                when {
                  branch.name == branches.defaultBranch -> "默认分支"
                  branch.local -> null
                  else -> "远程分支"
                },
              selected = selected == branch.name,
              onClick = { onSelect(branch.name) },
            )
          }
        }
      }
    }
  }
}

/** Continuous superellipse corners, so cards read softer than a quarter-circle box. */
private fun smoothCornerShape(radius: Dp): Shape = SmoothCornerShape(radius)

private class SmoothCornerShape(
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
    // |x|^n + |y|^n = 1 with n = 4; twelve samples per corner read as one smooth curve.
    fun superellipse(value: Float): Float =
      kotlin.math.sign(value) * abs(value).pow(0.5f)
    fun corner(cx: Float, cy: Float, startDeg: Float, endDeg: Float, first: Boolean) {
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

