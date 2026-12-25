package ai.openclaw.app

import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.ui.LocalResolvedAppearanceIsDark
import ai.openclaw.app.ui.OpenClawTheme
import ai.openclaw.app.ui.RootScreen
import ai.openclaw.app.ui.design.ClawDesignTheme
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.ProvideAppTextScale
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Main Android activity that owns Compose UI attachment and runtime UI wiring.
 */
class MainActivity : AppCompatActivity() {
  private val viewModel: MainViewModel by viewModels()
  private val permissionRequester: PermissionRequester
    get() = (application as NodeApp).permissionRequester
  private var initializedViewModel: MainViewModel? = null
  private var didStartViewModelCollectors = false
  private var foreground = false
  private val pendingIntentRouter = MainActivityPendingIntentRouter()
  private val runtimeUiStarter = MainActivityRuntimeUiStarter()
  private var screenshotScene: AndroidScreenshotScene? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    pendingIntentRouter.setInitialIntent(intent)
    WindowCompat.setDecorFitsSystemWindows(window, false)
    // Keep the gesture/navigation strip transparent instead of letting the
    // system paint its contrast scrim over the chat background.
    window.isNavigationBarContrastEnforced = false
    permissionRequester.attach(this)
    if (BuildConfig.DEBUG) {
      WebView.setWebContentsDebuggingEnabled(true)
      screenshotScene = parseAndroidScreenshotModeIntent(intent)
      if (screenshotScene != null) hideScreenshotModeStatusBar()
    }

    setContent {
      var activeViewModel by remember { mutableStateOf<MainViewModel?>(null) }

      LaunchedEffect(Unit) {
        withFrameNanos { }
        withContext(Dispatchers.Default) {
          (application as NodeApp).prefs
        }
        val readyViewModel = viewModel
        screenshotScene?.let(readyViewModel::enterScreenshotFixtureMode)
        activateViewModel(readyViewModel)
        activeViewModel = readyViewModel
      }

      val currentViewModel = activeViewModel
      // "新对话" startups hold the mask until the local draft is applied; without
      // this the shell paints the old conversation for a beat and then jumps.
      // Seed from the flow's current value when the ViewModel arrives so the mask
      // never drops for a frame between composition and the first emission.
      val startupPendingFlow = currentViewModel?.startupNewChatPending
      var startupNewChatPending by remember(startupPendingFlow) {
        mutableStateOf(startupPendingFlow?.value == true)
      }
      LaunchedEffect(startupPendingFlow) {
        startupPendingFlow?.collect { startupNewChatPending = it }
      }
      Box(modifier = Modifier.fillMaxSize().dismissTextToolbarOnPress()) {
        if (currentViewModel != null) {
          val appearanceThemeMode by currentViewModel.appearanceThemeMode.collectAsState()
          val appearanceTextScale by currentViewModel.appearanceTextScale.collectAsState()
          OpenClawTheme(themeMode = appearanceThemeMode) {
            // Applied at the single app root so onboarding, the shell, and every
            // nested screen share one text scale.
            ProvideAppTextScale(scale = appearanceTextScale) {
              RootScreen(viewModel = currentViewModel)
            }
          }
        }
        // The mask layers above the content instead of swapping with it: it fades out over the
        // canvas-colored shell, so warm-up ends in one continuous reveal and nothing the shell
        // draws (embedded WebViews included) gets pushed into an alpha group.
        StartupMask(visible = currentViewModel == null || startupNewChatPending)
      }
    }
  }

  private fun hideScreenshotModeStatusBar() {
    WindowCompat
      .getInsetsController(window, window.decorView)
      .apply {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.statusBars())
      }
  }

  override fun onStart() {
    super.onStart()
    foreground = true
    initializedViewModel?.setForeground(true)
  }

  override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
    super.onTopResumedActivityChanged(isTopResumedActivity)
    // minSdk 31 guarantees this callback and lets multi-resume select the actually interactive task.
    updateTopResumedPermissionHost(
      isTopResumedActivity = isTopResumedActivity,
      activate = { permissionRequester.activate(this) },
      deactivate = { permissionRequester.deactivate(this) },
      refreshPermissionSurface = { initializedViewModel?.refreshNodePermissionSurface() },
    )
  }

  override fun onStop() {
    // Top-resumed ownership normally clears first; this also covers abnormal lifecycle ordering.
    permissionRequester.deactivate(this)
    foreground = false
    if (shouldNotifyRuntimeBackgrounded(isChangingConfigurations)) {
      initializedViewModel?.setForeground(false)
    }
    super.onStop()
  }

  override fun onDestroy() {
    permissionRequester.detach(this)
    super.onDestroy()
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val accepted =
      pendingIntentRouter.onNewIntent(intent) { routedIntent ->
        initializedViewModel?.let { handleLaunchIntent(viewModel = it, intent = routedIntent) }
      }
    if (!accepted) return
  }

  override fun onRequestPermissionsResult(
    requestCode: Int,
    permissions: Array<String>,
    grantResults: IntArray,
  ) {
    // AppCompatActivity marks this callback @CallSuper; it preserves Fragment and ActivityResult dispatch.
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    permissionRequester.onRequestPermissionsResult(requestCode, permissions, grantResults)
    initializedViewModel?.refreshNodePermissionSurface()
  }

  /**
   * Wires MainViewModel only after Activity first draw and background prefs warm-up.
   */
  private fun activateViewModel(readyViewModel: MainViewModel) {
    if (initializedViewModel != null) return
    initializedViewModel = readyViewModel
    readyViewModel.setForeground(foreground)
    startViewModelCollectors(readyViewModel)
    if (!readyViewModel.claimInitialIntentRouting()) {
      pendingIntentRouter.discardInitialIntent()
    }
    pendingIntentRouter.activate { initialIntent ->
      handleLaunchIntent(viewModel = readyViewModel, intent = initialIntent)
    }
    readyViewModel.reportShareLaunchOverflow(pendingIntentRouter.takeShareOverflowCount())
  }

  /**
   * Starts lifecycle collectors after ViewModel construction so they cannot force early startup.
   */
  private fun startViewModelCollectors(readyViewModel: MainViewModel) {
    if (didStartViewModelCollectors) return
    didStartViewModelCollectors = true

    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        readyViewModel.preventSleep.collect { enabled ->
          if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          }
        }
      }
    }

    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        readyViewModel.runtimeInitialized.collect { ready ->
          runtimeUiStarter.onRuntimeInitialized(
            ready = ready,
            startRuntimeUi = screenshotScene == null,
            attachRuntimeUi = {
              // Runtime UI helpers need an Activity owner, so attach once after NodeRuntime is ready.
              readyViewModel.attachRuntimeUi(owner = this@MainActivity, permissionRequester = permissionRequester)
            },
            startNodeService = {
              NodeForegroundService.start(this@MainActivity)
            },
          )
        }
      }
    }

    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        readyViewModel.shareLaunchOverflowRevision.collect { revision ->
          if (revision == 0L) return@collect
          repeat(readyViewModel.takeShareLaunchOverflowCount()) {
            Toast
              .makeText(
                this@MainActivity,
                nativeString("Too many shares are waiting to be added."),
                Toast.LENGTH_SHORT,
              ).show()
          }
        }
      }
    }
  }

  /**
   * Routes assistant/app-action intents into ViewModel state without recreating the activity.
   */
  private fun handleLaunchIntent(
    viewModel: MainViewModel,
    intent: Intent?,
  ) {
    if (intent?.isShareLaunchIntent() == true) {
      viewModel.handleShareLaunchIntent(intent)
      return
    }
    parseConversationNotificationLaunchIntent(
      intent = intent,
      takeTarget = (application as NodeApp).conversationNotificationLaunchStore::take,
    )?.let { target ->
      viewModel.openConversationNotification(target)
      return
    }
    parseHomeDestinationIntent(intent)?.let { destination ->
      viewModel.requestHomeDestination(destination)
      return
    }
    val request = parseAssistantLaunchIntent(intent) ?: return
    viewModel.handleAssistantLaunch(request)
  }
}

/** Queues shares until ViewModel activation while retaining only the latest ordinary launch intent. */
internal class MainActivityPendingIntentRouter {
  private data class PendingLaunchIntent(
    val sequence: Long,
    val intent: Intent,
    val initial: Boolean,
  )

  private var activated = false
  private var sequence = 0L
  private val pendingShareIntents = ArrayDeque<PendingLaunchIntent>()
  private var pendingNonShareIntent: PendingLaunchIntent? = null
  private var shareOverflowCount = 0

  fun setInitialIntent(intent: Intent?) {
    if (!activated && intent != null) store(intent = intent, initial = true)
  }

  fun onNewIntent(
    intent: Intent,
    routeIntent: (Intent) -> Unit,
  ): Boolean {
    if (activated) {
      routeIntent(intent)
      return true
    }
    return store(intent = intent, initial = false)
  }

  fun discardInitialIntent() {
    if (activated) return
    pendingShareIntents.removeAll { it.initial }
    if (pendingNonShareIntent?.initial == true) pendingNonShareIntent = null
  }

  fun activate(routeIntent: (Intent) -> Unit): Boolean {
    if (activated) return false
    activated = true
    (pendingShareIntents + listOfNotNull(pendingNonShareIntent))
      .sortedBy(PendingLaunchIntent::sequence)
      .forEach { pending -> routeIntent(pending.intent) }
    pendingShareIntents.clear()
    pendingNonShareIntent = null
    return true
  }

  fun takeShareOverflowCount(): Int =
    shareOverflowCount.also {
      shareOverflowCount = 0
    }

  private fun store(
    intent: Intent,
    initial: Boolean,
  ): Boolean {
    val pending = PendingLaunchIntent(sequence = sequence++, intent = intent, initial = initial)
    if (!intent.isShareLaunchIntent()) {
      pendingNonShareIntent = pending
      return true
    }
    if (pendingShareIntents.size >= MAX_PENDING_CHAT_SHARES) {
      shareOverflowCount += 1
      return false
    }
    pendingShareIntents.addLast(pending)
    return true
  }
}

private fun Intent.isShareLaunchIntent(): Boolean = action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE

/** Keeps launch intents one-shot across same-process Activity recreation, but not process death. */
internal class MainActivityInitialIntentGate {
  private var claimed = false

  fun claim(): Boolean {
    if (claimed) return false
    claimed = true
    return true
  }
}

internal fun shouldNotifyRuntimeBackgrounded(isChangingConfigurations: Boolean): Boolean = !isChangingConfigurations

internal fun updateTopResumedPermissionHost(
  isTopResumedActivity: Boolean,
  activate: () -> Unit,
  deactivate: () -> Unit,
  refreshPermissionSurface: () -> Unit,
) {
  if (isTopResumedActivity) {
    activate()
    refreshPermissionSurface()
  } else {
    deactivate()
  }
}

/** Preserves one-shot runtime UI startup while allowing screenshot fixtures to skip side effects. */
internal class MainActivityRuntimeUiStarter {
  private var completed = false

  fun onRuntimeInitialized(
    ready: Boolean,
    startRuntimeUi: Boolean,
    attachRuntimeUi: () -> Unit,
    startNodeService: () -> Unit,
  ) {
    if (!ready || completed) return
    if (!startRuntimeUi) {
      completed = true
      return
    }
    attachRuntimeUi()
    completed = true
    startNodeService()
  }
}

/** Long enough to read as a hand-off, short enough that warm-up never feels like a wait. */
private const val STARTUP_MASK_FADE_MS = 600

/**
 * Closes the platform text-selection toolbar on the next press anywhere in the app.
 *
 * The toolbar is an action-mode popup owned by the text field, and it only goes away through
 * the field's own dismissal — which never runs for presses that land on the transcript, a
 * header, or the drawer, so a long-press menu on the composer stayed on screen until the
 * selection changed. Watching the Initial pass at the app root sees every press before any
 * child handles it: it hides a stale toolbar without consuming the event, and the press that
 * starts a new selection has not shown one yet.
 */
@Composable
private fun Modifier.dismissTextToolbarOnPress(): Modifier {
  val textToolbar = LocalTextToolbar.current
  return remember(textToolbar) {
    Modifier.pointerInput(textToolbar) {
      awaitPointerEventScope {
        while (true) {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          if (event.type == PointerEventType.Press) textToolbar.hide()
        }
      }
    }
  }
}

/** Startup mask that fades away once the real content composes underneath it. */
@Composable
private fun StartupMask(visible: Boolean) {
  AnimatedVisibility(
    visible = visible,
    // Cold start mounts the mask already visible, so the enter lane never plays. Stating it
    // keeps an Activity recreation (locale change) from fading a brand card back in first.
    enter = EnterTransition.None,
    exit = fadeOut(tween(durationMillis = STARTUP_MASK_FADE_MS, easing = FastOutSlowInEasing)),
    modifier = Modifier.fillMaxSize(),
  ) {
    StartupSurface()
  }
}

/**
 * Paints the mask from the same canvas/text tokens the shell draws with, resolved for the device
 * appearance, so the hand-off carries no color jump. The persisted appearance is only readable
 * once prefs are warm, which is exactly when this mask leaves.
 */
@Composable
private fun StartupSurface() {
  OpenClawTheme(themeMode = AppearanceThemeMode.System) {
    ClawDesignTheme(dark = LocalResolvedAppearanceIsDark.current) {
      // A plain Box, not a Material Surface: Surface carries an empty
      // pointerInput that swallows every touch for as long as this mask is
      // composed, so the first tap after cold start could die on the mask
      // instead of reaching the app.
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(ClawTheme.colors.canvas),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "OpenClawX",
          style = ClawTheme.type.display,
          color = ClawTheme.colors.text,
        )
      }
    }
  }
}
