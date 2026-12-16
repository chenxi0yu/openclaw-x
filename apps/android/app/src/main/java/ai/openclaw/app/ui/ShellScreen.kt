package ai.openclaw.app.ui

import ai.openclaw.app.AppearanceStartupPage
import ai.openclaw.app.BuildConfig
import ai.openclaw.app.GatewayAgentSummary
import ai.openclaw.app.GatewayChannelsSummary
import ai.openclaw.app.GatewayConnectionDisplay
import ai.openclaw.app.GatewayConnectionProblem
import ai.openclaw.app.GatewayDreamingSummary
import ai.openclaw.app.GatewayNodeCapabilityApproval
import ai.openclaw.app.GatewayNodesDevicesSummary
import ai.openclaw.app.GatewayProfile
import ai.openclaw.app.GatewayProfileAvatarImage
import ai.openclaw.app.GatewayProfileState
import ai.openclaw.app.GatewaySkillSummary
import ai.openclaw.app.GatewaySkillWorkshopSummary
import ai.openclaw.app.GatewaySummaryState
import ai.openclaw.app.HomeDestination
import ai.openclaw.app.MainViewModel
import ai.openclaw.app.R
import ai.openclaw.app.chat.ChatSessionEntry
import ai.openclaw.app.currentAppLanguage
import ai.openclaw.app.firstGraphemeOrNull
import ai.openclaw.app.i18n.NativeText
import ai.openclaw.app.i18n.joinedNativeText
import ai.openclaw.app.i18n.nativeString
import ai.openclaw.app.i18n.nativeText
import ai.openclaw.app.i18n.resolveNativeTextResource
import ai.openclaw.app.i18n.verbatimText
import ai.openclaw.app.resolveAgentIdFromMainSessionKey
import ai.openclaw.app.systemagent.SystemAgentChatAccess
import ai.openclaw.app.ui.design.AgentAvatarSource
import ai.openclaw.app.ui.design.ClawAgentAvatar
import ai.openclaw.app.ui.design.ClawDesignTheme
import ai.openclaw.app.ui.design.ClawEmptyState
import ai.openclaw.app.ui.design.ClawGlassTopBarButton
import ai.openclaw.app.ui.design.ClawListItem
import ai.openclaw.app.ui.design.ClawPanel
import ai.openclaw.app.ui.design.ClawPlainIconButton
import ai.openclaw.app.ui.design.ClawPrimaryButton
import ai.openclaw.app.ui.design.ClawScaffold
import ai.openclaw.app.ui.design.ClawSecondaryButton
import ai.openclaw.app.ui.design.ClawSeparatedColumn
import ai.openclaw.app.ui.design.ClawStatus
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.ClawTopBarButtonTopInset
import ai.openclaw.app.ui.design.ClawTopBarContentHeight
import ai.openclaw.app.ui.design.LocalClawHapticsEnabled
import ai.openclaw.app.ui.design.OpenClawMascot
import ai.openclaw.app.ui.design.SIDEBAR_HANDOFF_MS
import ai.openclaw.app.ui.design.agentAvatarSource
import ai.openclaw.app.ui.design.clawBackdropTopBar
import ai.openclaw.app.ui.design.clawPageFade
import ai.openclaw.app.ui.design.clawPagePush
import ai.openclaw.app.ui.design.rememberClawBackdrop
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.layout.DisplayFeature
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

internal enum class Tab {
  Overview,
  Chat,
  Sessions,
  Settings,
  ProvidersModels,
  Files,
  Dashboard,
}

private fun startupTab(raw: String): Tab = runCatching { Tab.valueOf(raw) }.getOrDefault(Tab.Chat)

private fun startupSettingsRoute(raw: String): SettingsRoute = runCatching { SettingsRoute.valueOf(raw) }.getOrDefault(SettingsRoute.Home)

/**
 * Which sidebar page the shell is showing. Home owns the agent's main session
 * conversation only; any other chat keeps the pages list neutral.
 */
internal fun shellSidebarDestination(
  nav: ShellNavigation,
  homeActive: Boolean,
): SidebarDestination? =
  when {
    nav.activeTab == Tab.Settings && nav.settingsRoute != SettingsRoute.Skills -> SidebarDestination.Settings
    nav.activeTab == Tab.Overview -> SidebarDestination.Work
    nav.activeTab == Tab.Chat && homeActive -> SidebarDestination.Home
    nav.activeTab == Tab.Settings && nav.settingsRoute == SettingsRoute.Skills -> SidebarDestination.Skills
    nav.activeTab == Tab.Sessions -> SidebarDestination.Threads
    else -> null
  }

private val shellContentInsets: WindowInsets
  @Composable get() = WindowInsets.safeDrawing

private val overviewMetricTileMinHeight = 96.dp
private val overviewTalkPanelMinHeight = 72.dp
private val overviewListRowMinHeight = 54.dp
private const val overviewRecentSessionLimit = 50
private const val overviewRecentSessionVisibleLimit = 3

/** Main post-onboarding shell that owns top-level Android navigation state. */
@Composable
fun ShellScreen(
  viewModel: MainViewModel,
  modifier: Modifier = Modifier,
  features: List<DisplayFeature> = emptyList(),
) {
  val appearanceThemeMode by viewModel.appearanceThemeMode.collectAsState()
  val appearanceThemeFamily by viewModel.appearanceThemeFamily.collectAsState()
  val appearanceAccentArgb by viewModel.appearanceAccentArgb.collectAsState()
  val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
  val gatewayAccentArgb by viewModel.gatewayAccentArgb.collectAsState()
  val shellDark = appearanceThemeMode.isDark(systemDark = isSystemInDarkTheme())
  OpenClawSystemBarAppearance(lightAppearance = !shellDark)
  ClawDesignTheme(dark = shellDark, family = appearanceThemeFamily, accentArgb = appearanceAccentArgb ?: gatewayAccentArgb) {
    CompositionLocalProvider(LocalClawHapticsEnabled provides hapticsEnabled) {
      val startupPage by viewModel.appearanceStartupPage.collectAsState()
      val nav =
        rememberSaveable(saver = ShellNavigation.Saver) {
          if (viewModel.appearanceStartupPage.value == AppearanceStartupPage.LastClosed) {
            ShellNavigation(
              activeTab = startupTab(viewModel.lastShellTab),
              settingsRoute = startupSettingsRoute(viewModel.lastShellSettingsRoute),
            )
          } else {
            ShellNavigation()
          }
        }
      // Keep the last visible page for the "上次关闭" startup choice. Writing only
      // on actual change avoids prefs churn while the shell recomposes.
      LaunchedEffect(nav.activeTab, nav.settingsRoute) {
        viewModel.rememberShellLocation(nav.activeTab.name, nav.settingsRoute.name)
      }
      var commandOpen by rememberSaveable { mutableStateOf(false) }
      var inboxOpen by rememberSaveable { mutableStateOf(false) }
      var peopleOpen by rememberSaveable { mutableStateOf(false) }
      var inboxWebPath by rememberSaveable { mutableStateOf<String?>(null) }
      var conversationScreenWasActive by rememberSaveable { mutableStateOf(false) }
      val pendingTrust by viewModel.pendingGatewayTrust.collectAsState()
      val pendingAppUpdate by viewModel.pendingAppUpdate.collectAsState()
      val inboxNotifications by viewModel.inboxNotifications.collectAsState()
      val gatewayPresence by viewModel.gatewayPresence.collectAsState()
      val sessionPeopleCounts by viewModel.sessionPeopleCounts.collectAsState()
      val controlPage by viewModel.gatewayControlPage.collectAsState()
      // Blinks the chat header's drawer button when presence changes or a new
      // notification lands; opening the sidebar acknowledges it.
      var sidebarAttention by remember { mutableStateOf(false) }
      var seenOnlineCount by remember { mutableStateOf<Int?>(null) }
      var seenInboxNewestId by remember { mutableStateOf<String?>(null) }
      var seenInboxCount by remember { mutableStateOf(0) }
      LaunchedEffect(gatewayPresence.onlineCount) {
        val count = gatewayPresence.onlineCount
        // Only roster changes while connected count; the 0 -> 1 connect ramp
        // (and the 1 -> 0 disconnect) must not blink.
        seenOnlineCount?.let { previous ->
          if (previous > 0 && count > 0 && count != previous) sidebarAttention = true
        }
        seenOnlineCount = count
      }
      LaunchedEffect(inboxNotifications.firstOrNull()?.id, inboxNotifications.size) {
        val newestId = inboxNotifications.firstOrNull()?.id
        val count = inboxNotifications.size
        // Arrivals grow the ledger or push it against the cap; deletions only shrink it.
        if (
          seenInboxNewestId != null &&
          newestId != null &&
          newestId != seenInboxNewestId &&
          count >= seenInboxCount
        ) {
          sidebarAttention = true
        }
        seenInboxNewestId = newestId
        seenInboxCount = count
      }
            // One launch-time update check, gated on the user's auto-check preference.
      // Reads the live pref at execution so a first-frame composition order can't
      // skip it; keyed on Unit so toggling the switch later never re-fires it.
      LaunchedEffect(Unit) {
        if (viewModel.appUpdateAutoCheck.value) {
          viewModel.refreshAppUpdate(automatic = true)
        }
      }
      FoldAwareContent(
        features = features,
        modifier = modifier.background(ClawTheme.colors.canvas),
        bookPanesEnabled = !commandOpen && pendingTrust == null,
        tabletopEnabled = nav.activeTab == Tab.Chat && !commandOpen && pendingTrust == null,
      ) { foldBounds ->
        val bookPanes = foldBounds.book
        val permanentSidebar = bookPanes != null
        // Mode changes discard modal operations and their drag state, not the two content slots.
        val sidebarDrawerState = key(permanentSidebar) { rememberDrawerState(initialValue = DrawerValue.Closed) }
        var sidebarRowDragging by remember(sidebarDrawerState) { mutableStateOf(false) }
        // The chat's share picker is modal: an edge swipe must not open the drawer
        // over it. ChatScreen publishes the lifecycle of that mode here.
        var chatSelectionMode by remember { mutableStateOf(false) }
        // Same for the share card, whose own layer turns the edge swipe into a
        // card dismissal instead of a drawer open.
        var chatSharePanelOpen by remember { mutableStateOf(false) }
        // A full-pane document preview also owns the left edge; nothing behind
        // it may be displaced by the drawer gesture.
        var chatDocumentPreviewOpen by remember { mutableStateOf(false) }
        val drawerScope = key(sidebarDrawerState) { rememberCoroutineScope() }
        val openSidebar: () -> Unit = {
          // The blink is an unread prompt: showing the drawer acknowledges it.
          sidebarAttention = false
          if (!permanentSidebar) drawerScope.launch { sidebarDrawerState.open() }
        }
        val closeSidebar: () -> Unit = {
          if (!permanentSidebar) drawerScope.launch { sidebarDrawerState.close() }
        }
        val requestedHomeDestination by viewModel.requestedHomeDestination.collectAsState()
        val runtimeInitialized by viewModel.runtimeInitialized.collectAsState()
        val gatewayAgents by viewModel.gatewayAgents.collectAsState()
        val gatewayDefaultAgentId by viewModel.gatewayDefaultAgentId.collectAsState()
        val chatSessionOwnerAgentId by viewModel.chatSessionOwnerAgentId.collectAsState()
        val chatSessions by viewModel.chatSessions.collectAsState()
        val chatSessionKey by viewModel.chatSessionKey.collectAsState()
        val chatMainSessionKey by viewModel.mainSessionKey.collectAsState()
        val chatLocalNewChatDraft by viewModel.chatLocalNewChatDraft.collectAsState()
        val gatewayConnectionDisplay by viewModel.gatewayConnectionDisplay.collectAsState()
        // "新对话" applies once per cold start. The draft is purely local: the
        // transcript is blanked without creating a gateway session, so the mask
        // only needs the runtime to exist and the first send creates the session.
        val startupNewChatPending by viewModel.startupNewChatPending.collectAsState()
        LaunchedEffect(runtimeInitialized, startupPage, startupNewChatPending) {
          if (
            runtimeInitialized &&
            startupNewChatPending &&
            startupPage == AppearanceStartupPage.NewChat
          ) {
            viewModel.startLocalNewChatDraft()
          }
        }

        LaunchedEffect(requestedHomeDestination) {
          val destination = requestedHomeDestination ?: return@LaunchedEffect
          // HomeDestination is a one-shot command from launch intents and settings
          // actions; consume it after translating to local shell state.
          nav.selectTab(
            when (destination) {
              HomeDestination.Connect -> Tab.Overview
              HomeDestination.Chat -> Tab.Chat
              HomeDestination.Voice -> Tab.Chat
              HomeDestination.Settings -> Tab.Settings
            },
          )
          // Screenshot scenes can target a settings detail route alongside the tab.
          viewModel.requestedSettingsRoute.value?.let { route ->
            nav.openSettingsRoute(route)
            viewModel.clearRequestedSettingsRoute()
          }
          closeSidebar()
          viewModel.clearRequestedHomeDestination()
        }

        // The agent list is shell-level: both the sidebar picker and the chat
        // header read it, so it cannot depend on the Overview tab having been
        // composed. Cold starts land on Chat, and without this the picker stays
        // hidden (no agents known) until a trip to Settings happens to refresh.
        LaunchedEffect(gatewayConnectionDisplay.isConnected) {
          if (gatewayConnectionDisplay.isConnected) {
            viewModel.refreshAgents()
          }
        }

        LaunchedEffect(nav.activeTab, runtimeInitialized) {
          val conversationScreenActive = nav.activeTab == Tab.Chat
          viewModel.setConversationScreenVisible(conversationScreenActive)
          if (conversationScreenActive || conversationScreenWasActive || runtimeInitialized) {
            viewModel.setVoiceScreenActive(conversationScreenActive)
          }
          conversationScreenWasActive = conversationScreenActive
        }

        BackHandler(
          enabled =
            !permanentSidebar &&
              sidebarDrawerState.currentValue == DrawerValue.Open,
        ) {
          closeSidebar()
        }

        BackHandler(
          enabled =
            (
              permanentSidebar ||
                (
                  sidebarDrawerState.currentValue == DrawerValue.Closed &&
                    sidebarDrawerState.targetValue == DrawerValue.Closed
                )
            ) &&
              nav.activeTab != Tab.Overview,
        ) {
          nav.back()
        }

        BackHandler(enabled = commandOpen) {
          commandOpen = false
        }

        LaunchedEffect(commandOpen, pendingTrust, sidebarDrawerState) {
          if (commandOpen || pendingTrust != null) closeSidebar()
        }

        val homeSessionActive =
          !chatLocalNewChatDraft &&
            isSidebarHomeSessionActive(chatSessionKey, chatMainSessionKey)
        val activeSidebarDestination = shellSidebarDestination(nav, homeActive = homeSessionActive)
        var handoffToken by remember { mutableIntStateOf(0) }
        val sidebarAnimationsEnabled = rememberSystemAnimationsEnabled()
        val selectSidebarDestination: (SidebarDestination) -> Unit = { destination ->
          when (destination) {
            SidebarDestination.Settings -> nav.openSettingsRoute(SettingsRoute.Home)
            SidebarDestination.Work -> nav.selectTab(Tab.Overview)
            SidebarDestination.Home -> {
              nav.selectTab(Tab.Chat)
              // Home is the agent's rolling main session: selecting it opens that
              // conversation instead of whichever chat the tab was showing.
              if (!homeSessionActive && chatMainSessionKey.isNotBlank()) {
                viewModel.switchChatSession(
                  chatMainSessionKey,
                  ownerAgentId = resolveAgentIdFromMainSessionKey(chatMainSessionKey),
                )
              }
            }
            SidebarDestination.Skills -> nav.openSettingsRoute(SettingsRoute.Skills)
            SidebarDestination.Threads -> nav.selectTab(Tab.Sessions)
          }
          handoffToken += 1
          // Ordered hand-off: the selection card travels, the page fades in while the drawer is
          // still open, and only then does the drawer retract. Closing early would reveal the
          // page mid-fade, which is the hard cut this sequence exists to remove.
          if (sidebarAnimationsEnabled) {
            drawerScope.launch {
              delay(SIDEBAR_HANDOFF_MS)
              closeSidebar()
            }
          } else {
            closeSidebar()
          }
        }

        Box(modifier = Modifier.fillMaxSize().background(ClawTheme.colors.canvas)) {
          SidebarNavigationShell(
            drawerState = sidebarDrawerState,
            bookPanes = bookPanes,
            sidebarBand = foldBounds.sidebarBand,
            gesturesEnabled = !sidebarRowDragging,
            edgeSwipeEnabled =
              nav.activeTab == Tab.Chat && !chatSelectionMode && !chatSharePanelOpen && !chatDocumentPreviewOpen,
            drawerContent = {
              OpenClawSidebar(
                viewModel = viewModel,
                rowHostBand = foldBounds.sidebarBand,
                agents = gatewayAgents,
                selectedAgentId = chatSessionOwnerAgentId ?: gatewayDefaultAgentId,
                sessions = chatSessions,
                activeSessionKey = chatSessionKey,
                homeSessionKey = chatMainSessionKey,
                activeDestination = activeSidebarDestination,
                connection = gatewayConnectionDisplay,
                visible =
                  !commandOpen && pendingTrust == null &&
                    (permanentSidebar || sidebarDrawerState.isOpen || sidebarDrawerState.targetValue == DrawerValue.Open),
                showCloseButton = !permanentSidebar,
                onClose = closeSidebar,
                onDragActiveChange = { sidebarRowDragging = it },
                onNewSession = {
                  viewModel.startNewChat(worktree = false)
                  nav.selectTab(Tab.Chat)
                  closeSidebar()
                },
                onSelectAgent = { agentId ->
                  viewModel.selectChatAgent(agentId)
                  nav.selectTab(Tab.Chat)
                  closeSidebar()
                },
                onSelectSession = { session ->
                  viewModel.switchChatSession(session.key, session.ownerAgentId)
                  nav.selectTab(Tab.Chat)
                  closeSidebar()
                },
                onSelectCatalogSession = { session ->
                  viewModel.continueSessionCatalogEntry(session) { continued ->
                    if (continued) {
                      nav.selectTab(Tab.Chat)
                      closeSidebar()
                    }
                  }
                },
                onCreateCatalogSession = { catalogId ->
                  nav.selectTab(Tab.Chat)
                  closeSidebar()
                  viewModel.createSessionCatalogEntry(catalogId)
                },
                onOpenInbox = {
                  viewModel.refreshChatInbox()
                  inboxOpen = true
                },
                onOpenPeople = {
                  viewModel.refreshChatPeople()
                  peopleOpen = true
                },
                onSelectDestination = selectSidebarDestination,
              )
            },
          ) {
            // Tab changes fade the arriving page in instead of sliding it: the sidebar drawer
            // already owns horizontal travel, and a second slide underneath it reads as two
            // panels fighting.
            AnimatedContent(
              targetState = nav.activeTab,
              modifier = Modifier.fillMaxSize(),
              transitionSpec = { clawPageFade() },
              label = "shell tab",
            ) { activeTab ->
              when (activeTab) {
                Tab.Overview -> {
                  OverviewScreen(
                    viewModel = viewModel,
                    showSidebarButton = !permanentSidebar,
                    onOpenSidebar = openSidebar,
                    onSelectTab = nav::selectTab,
                    onOpenSettingsRoute = nav::openSettingsRoute,
                    onOpenCommand = { commandOpen = true },
                  )
                }

                Tab.Chat -> {
                  UnifiedChatShellScreen(
                    viewModel = viewModel,
                    tabletopPanes = foldBounds.tabletop,
                    features = features,
                    showSidebarButton = !permanentSidebar,
                    sidebarAttention = sidebarAttention,
                    onOpenSidebar = openSidebar,
                    onOpenDashboard = nav::openSessionDashboard,
                    onOpenGatewaySettings = { nav.openSettingsRoute(SettingsRoute.Gateway) },
                    onOpenProvidersModels = { nav.openDetailTab(Tab.ProvidersModels) },
                    onSelectionModeChange = { active ->
                      chatSelectionMode = active
                      if (active) closeSidebar()
                    },
                    onSharePanelChange = { active -> chatSharePanelOpen = active },
                    onDocumentPreviewChange = { active -> chatDocumentPreviewOpen = active },
                  )
                }

                Tab.ProvidersModels -> {
                  ProvidersModelsScreen(
                    viewModel = viewModel,
                    onBack = nav::back,
                  )
                }

                Tab.Sessions -> {
                  SessionsScreen(
                    viewModel = viewModel,
                    showSidebarButton = !permanentSidebar,
                    onOpenSidebar = openSidebar,
                    onOpenChat = { nav.selectTab(Tab.Chat) },
                  )
                }

                Tab.Files -> {
                  WorkspaceFilesScreen(
                    viewModel = viewModel,
                    onBack = nav::back,
                  )
                }

                Tab.Dashboard -> {
                  SessionDashboardScreen(
                    viewModel = viewModel,
                    sessionKey = nav.dashboardSessionKey,
                    onBack = nav::back,
                  )
                }

                Tab.Settings -> {
                  SettingsShellScreen(
                    viewModel = viewModel,
                    route = nav.settingsRoute,
                    showSidebarButton = !permanentSidebar,
                    onOpenSidebar = openSidebar,
                    onRouteChange = nav::openSettingsRouteFromHome,
                    onBack = nav::back,
                    onOpenCommand = { commandOpen = true },
                  )
                }
              }
            }
          }

          if (commandOpen) {
            CommandPalette(
              viewModel = viewModel,
              onDismiss = { commandOpen = false },
              onOpen = { action ->
                when (action) {
                  CommandAction.Chat, CommandAction.Voice -> {
                    nav.selectTab(Tab.Chat)
                  }

                  CommandAction.Sessions -> {
                    nav.openDetailTab(Tab.Sessions)
                  }

                  is CommandAction.Settings -> {
                    when {
                      // Keep the provider command on its standalone screen; entering
                      // Settings detail would also start the Home summary refreshes.
                      action.route == SettingsRoute.ProvidersModels -> nav.openDetailTab(Tab.ProvidersModels)

                      action.route != SettingsRoute.Home && nav.activeTab == Tab.Settings && nav.settingsRoute == SettingsRoute.Home -> nav.openSettingsRouteFromHome(action.route)

                      else -> nav.openSettingsRoute(action.route)
                    }
                  }
                }
                commandOpen = false
              },
              onOpenSession = { sessionKey, ownerAgentId ->
                viewModel.switchChatSession(sessionKey, ownerAgentId)
                nav.selectTab(Tab.Chat)
                commandOpen = false
              },
            )
          }

          pendingTrust?.let { prompt ->
            // Gateway certificate trust is modal across the shell so navigation
            // cannot hide a changed TLS identity prompt.
            GatewayTrustDialog(
              prompt = prompt,
              confirmLabel = stringResource(R.string.trust_and_continue),
              cancelLabel = stringResource(R.string.cancel),
              onAccept = viewModel::acceptGatewayTrustPrompt,
              onUseSystemTrust = viewModel::useSystemGatewayTrustPrompt,
              onDecline = viewModel::declineGatewayTrustPrompt,
            )
          }

          pendingAppUpdate?.let { release ->
            // Shown shell-wide so a launch-time update prompt survives tab navigation.
            AppUpdateSheet(release = release, onDismiss = viewModel::dismissAppUpdate)
          }

          if (inboxOpen) {
            // Hosted at the shell root so the card covers the whole screen even
            // though its trigger lives inside the sidebar drawer.
            InboxSheetHost(
              notifications = inboxNotifications,
              onDismiss = { inboxOpen = false },
              onMarkRead = viewModel::markChatInboxRead,
              onOpenSession = { sessionKey, agentId ->
                // Navigation leaves the sidebar; hide it now under the sheet so
                // the destination never appears with the drawer still open.
                closeSidebar()
                drawerScope.launch {
                  // Let the card slide away before the destination replaces it.
                  delay(260)
                  viewModel.switchChatSession(sessionKey, agentId)
                  nav.selectTab(Tab.Chat)
                }
              },
              onOpenSettings = { route ->
                closeSidebar()
                drawerScope.launch {
                  delay(260)
                  nav.openSettingsRoute(route)
                }
              },
              onOpenWeb = { path ->
                closeSidebar()
                drawerScope.launch {
                  delay(260)
                  inboxWebPath = path
                }
              },
              onDelete = viewModel::dismissChatInboxNotification,
            )
          }

          inboxWebPath?.let { path ->
            InboxWebOverlay(
              path = path,
              page = controlPage,
              onBack = { inboxWebPath = null },
            )
          }

          if (peopleOpen) {
            PresenceSheetHost(
              presence = gatewayPresence,
              sessionCounts = sessionPeopleCounts,
              onDismiss = { peopleOpen = false },
              loadAvatar = viewModel::loadChatInboxPersonAvatar,
            )
          }

                  }
      }
    }
  }
}

@Composable
private fun OverviewScreen(
  viewModel: MainViewModel,
  showSidebarButton: Boolean,
  onOpenSidebar: () -> Unit,
  onSelectTab: (Tab) -> Unit,
  onOpenSettingsRoute: (SettingsRoute) -> Unit,
  onOpenCommand: () -> Unit,
) {
  val sessions by viewModel.chatSessions.collectAsState()
  val pendingRunCount by viewModel.pendingRunCount.collectAsState()
  val gatewayConnectionDisplay by viewModel.gatewayConnectionDisplay.collectAsState()
  val isConnected = gatewayConnectionDisplay.isConnected
  val models by viewModel.providerModelCatalog.collectAsState()
  val providers by viewModel.modelAuthProviders.collectAsState()
  val approvalInbox by viewModel.execApprovalInbox.collectAsState()
  val pendingToolCalls by viewModel.chatPendingToolCalls.collectAsState()
  val cronStatus by viewModel.cronStatus.collectAsState()
  val nodesDevicesSummary by viewModel.nodesDevicesSummary.collectAsState()
  val channelsState by viewModel.channelsState.collectAsState()
  val channelsSummary = channelsState.summary
  val agents by viewModel.gatewayAgents.collectAsState()
  val defaultAgentId by viewModel.gatewayDefaultAgentId.collectAsState()
  val providerRows = providerRows(providers = providers, models = models)
  val readyProviderCount = providerRows.count { it.ready }
  val unknownProviderCount = providerRows.count { it.availability == ProviderAvailability.Unknown }
  val pendingApprovalsCount = approvalInbox.approvals.size + pendingToolCalls.size
  val attentionRows =
    homeAttentionRows(
      isConnected = isConnected,
      pendingApprovals = pendingApprovalsCount,
      channelsSummary = channelsSummary,
      nodesDevicesSummary = nodesDevicesSummary,
      readyProviderCount = readyProviderCount,
      unknownProviderCount = unknownProviderCount,
    )
  val secondaryAttentionRows =
    if (nodesDevicesSummary.hasNodeCapabilityApprovalPending()) {
      attentionRows.filterNot { it.settingsRoute == SettingsRoute.NodesDevices }
    } else {
      attentionRows
    }
  val headerState = overviewHeaderState(isConnected = isConnected, hasAttention = attentionRows.isNotEmpty())
  val headerRoute = overviewHeaderRoute(attentionRows)
  val activeAgentName = overviewAgentName(agents = agents, defaultAgentId = defaultAgentId)
  val activeAgentBadge = overviewAgentBadgeText(agents = agents, defaultAgentId = defaultAgentId)
  val activeAgentAvatar = overviewAgentAvatar(agents = agents, defaultAgentId = defaultAgentId)
  val overviewSessions = overviewRecentSessions(sessions)
  val overviewSessionCount = overviewSessions.size
  val candidateRecentRows =
    remember(overviewSessions, channelsSummary) {
      overviewRecentSessionRows(sessions = overviewSessions, channelsSummary = channelsSummary)
    }
  var recentRows by remember { mutableStateOf<List<RecentSessionListItem>>(emptyList()) }
  val visibleRecentRows = recentRows.ifEmpty { candidateRecentRows }
  val metricCards =
    overviewMetricCardSpecs(
      isConnected = isConnected,
      hasAttention = attentionRows.isNotEmpty(),
      nodesDevicesSummary = nodesDevicesSummary,
      pendingApprovals = pendingApprovalsCount,
      sessionCount = overviewSessionCount,
    )

  LaunchedEffect(candidateRecentRows) {
    recentRows =
      stableOverviewRecentRows(
        previousRows = recentRows,
        candidateRows = candidateRecentRows,
      )
  }

  LaunchedEffect(isConnected) {
    if (isConnected) {
      viewModel.refreshChatSessions(limit = 20)
      viewModel.refreshAgents()
      viewModel.refreshModelCatalog()
      viewModel.refreshProviderModels()
      viewModel.refreshCronJobs()
      viewModel.refreshNodesDevices()
      viewModel.refreshChannels()
      viewModel.refreshExecApprovals()
    }
  }

  ClawScaffold(
    contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 4.dp),
    contentWindowInsets = shellContentInsets,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 6.dp)) {
        item {
          OverviewHeader(
            status = headerState,
            showSidebarButton = showSidebarButton,
            onOpenSidebar = onOpenSidebar,
            onOpenStatus = { onOpenSettingsRoute(headerRoute) },
            onOpenCommand = onOpenCommand,
          )
        }

        item {
          Text(
            text = nativeString("Overview"),
            style = ClawTheme.type.display.copy(fontSize = 24.sp, lineHeight = 28.sp),
            color = ClawTheme.colors.text,
          )
        }

        item {
          OverviewPrimaryPanel(
            agentName = activeAgentName,
            agentBadge = activeAgentBadge,
            agentAvatarSource = activeAgentAvatar,
            statusText = gatewaySummary(gatewayConnectionDisplay),
            isConnected = gatewayConnectionDisplay.isConnected,
            pendingRunCount = pendingRunCount,
            sessionCount = overviewSessionCount,
            cronJobCount = cronStatus.jobs,
            onOpenChat = { onSelectTab(Tab.Chat) },
            onOpenVoice = { onSelectTab(Tab.Chat) },
            onOpenAgent = { onOpenSettingsRoute(SettingsRoute.Agents) },
            onOpenGateway = { onOpenSettingsRoute(SettingsRoute.Gateway) },
          )
        }

        item {
          OverviewMetricGrid(
            cards = metricCards,
            onOpen = { card ->
              val route = card.settingsRoute
              if (route == null) {
                onSelectTab(card.tab)
              } else {
                onOpenSettingsRoute(route)
              }
            },
          )
        }

        item {
          TalkEntryPanel(onOpenVoice = { onSelectTab(Tab.Chat) }, onOpenVoiceSettings = { onOpenSettingsRoute(SettingsRoute.Voice) })
        }

        item { RecentSessionsHeader(onOpenSessions = { onSelectTab(Tab.Sessions) }) }

        if (visibleRecentRows.isEmpty()) {
          item {
            ClawEmptyState(
              title = nativeString("No recent threads"),
              body = nativeString("Start a chat and your active OpenClaw conversations will appear here."),
              action = { ClawPrimaryButton(text = nativeString("Start Chat"), onClick = { onSelectTab(Tab.Chat) }) },
            )
          }
        } else {
          item {
            RecentSessionList(
              rows = visibleRecentRows,
              onOpen = { sessionKey, ownerAgentId ->
                viewModel.switchChatSession(sessionKey, ownerAgentId)
                onSelectTab(Tab.Chat)
              },
            )
          }
        }

        if (secondaryAttentionRows.isNotEmpty()) {
          item {
            HomeAttentionPanel(rows = secondaryAttentionRows, onSelectTab = onSelectTab, onOpenSettingsRoute = onOpenSettingsRoute)
          }
        }
      }
    }
  }
}

@Composable
private fun OverviewHeader(
  status: OverviewHeaderState,
  showSidebarButton: Boolean,
  onOpenSidebar: () -> Unit,
  onOpenStatus: () -> Unit,
  onOpenCommand: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (showSidebarButton) {
      ClawPlainIconButton(
        icon = Icons.Default.Menu,
        contentDescription = nativeString("Show Sidebar"),
        onClick = onOpenSidebar,
        modifier = Modifier.testTag("sidebar-open-overview"),
      )
    }
    OpenClawMascot(modifier = Modifier.size(25.dp))
    Text(
      text = nativeString("OpenClaw"),
      style = ClawTheme.type.title.copy(fontSize = 17.sp, lineHeight = 21.sp),
      color = ClawTheme.colors.text,
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    OverviewStatusPill(status = status, onClick = onOpenStatus)
    ClawPlainIconButton(icon = Icons.Default.Search, contentDescription = nativeString("Search"), onClick = onOpenCommand)
  }
}

@Composable
private fun OverviewStatusPill(
  status: OverviewHeaderState,
  onClick: () -> Unit,
) {
  val colors = ClawTheme.colors
  val (dotColor, backgroundColor) =
    when (status.status) {
      ClawStatus.Success -> colors.success to colors.successSoft
      ClawStatus.Warning -> colors.warning to colors.warningSoft
      ClawStatus.Danger -> colors.danger to colors.dangerSoft
      ClawStatus.Neutral -> colors.textSubtle to colors.surfaceRaised
    }
  Surface(
    onClick = onClick,
    modifier = Modifier.heightIn(min = ClawTheme.spacing.touchTarget),
    shape = RoundedCornerShape(ClawTheme.radii.control),
    color = backgroundColor.copy(alpha = 0.82f),
    border = BorderStroke(1.dp, ClawTheme.colors.border.copy(alpha = 0.32f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
      Text(text = nativeString(status.label), style = ClawTheme.type.caption.copy(fontSize = 13.sp, lineHeight = 17.sp), color = ClawTheme.colors.text, maxLines = 1)
      Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(15.dp), tint = ClawTheme.colors.textMuted)
    }
  }
}

@Composable
private fun OverviewPrimaryPanel(
  agentName: String,
  agentBadge: String,
  agentAvatarSource: AgentAvatarSource?,
  statusText: String,
  isConnected: Boolean,
  pendingRunCount: Int,
  sessionCount: Int,
  cronJobCount: Int,
  onOpenChat: () -> Unit,
  onOpenVoice: () -> Unit,
  onOpenAgent: () -> Unit,
  onOpenGateway: () -> Unit,
) {
  OverviewLayeredPanel(contentPadding = PaddingValues(ClawTheme.spacing.sm), elevated = true) {
    Column(verticalArrangement = Arrangement.spacedBy(ClawTheme.spacing.xs)) {
      Text(text = nativeString("ACTIVE AGENT"), style = ClawTheme.type.caption.copy(fontSize = 12.sp, lineHeight = 15.sp), color = ClawTheme.colors.textMuted)
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        OverviewAgentBadge(text = agentBadge, active = isConnected, avatarSource = agentAvatarSource)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(text = if (pendingRunCount > 0) nativeString("\$agentName is working", agentName) else agentName, style = ClawTheme.type.title.copy(fontSize = 19.sp, lineHeight = 23.sp), color = ClawTheme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
          }
          Text(text = overviewAgentActivityText(isConnected = isConnected, pendingRunCount = pendingRunCount, sessionCount = sessionCount, cronJobCount = cronJobCount, statusText = statusText), style = ClawTheme.type.caption.copy(fontSize = 13.5.sp, lineHeight = 17.sp), color = ClawTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ClawSecondaryButton(text = nativeString("View"), onClick = onOpenAgent)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OverviewStateChip(label = nativeString("Runs"), value = if (pendingRunCount > 0) nativeString("\$pendingRunCount active", pendingRunCount) else nativeString("Idle"), modifier = Modifier.weight(1f))
        OverviewStateChip(label = nativeString("Threads"), value = if (sessionCount == 0) nativeString("None") else nativeString("\$sessionCount recent", sessionCount), modifier = Modifier.weight(1f))
        OverviewStateChip(label = nativeString("Cron"), value = cronJobsSummary(cronJobCount), modifier = Modifier.weight(1f))
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OverviewActionPill(text = nativeString("Chat"), icon = Icons.Outlined.ChatBubbleOutline, emphasized = true, onClick = onOpenChat, modifier = Modifier.weight(1f))
        OverviewActionPill(text = nativeString("Talk"), icon = Icons.Outlined.MicNone, emphasized = false, onClick = onOpenVoice, modifier = Modifier.weight(1f))
      }
      if (!isConnected) {
        ClawSecondaryButton(text = nativeString("Reconnect gateway"), icon = Icons.Default.Cloud, onClick = onOpenGateway, modifier = Modifier.fillMaxWidth())
      }
    }
  }
}

@Composable
private fun OverviewActionPill(
  text: String,
  icon: ImageVector,
  emphasized: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.heightIn(min = ClawTheme.spacing.touchTarget),
    shape = RoundedCornerShape(ClawTheme.radii.control),
    color =
      if (emphasized) {
        ClawTheme.colors.surfacePressed.copy(alpha = 0.9f)
      } else {
        ClawTheme.colors.surfaceRaised.copy(alpha = 0.72f)
      },
    contentColor = ClawTheme.colors.text,
    border =
      if (emphasized) {
        null
      } else {
        BorderStroke(1.dp, ClawTheme.colors.borderStrong.copy(alpha = 0.7f))
      },
    tonalElevation = if (emphasized) 2.dp else 0.dp,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(17.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(text = text, style = ClawTheme.type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun OverviewLayeredPanel(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(14.dp),
  elevated: Boolean = false,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(ClawTheme.radii.button),
    color = if (elevated) ClawTheme.colors.surfaceRaised.copy(alpha = 0.98f) else ClawTheme.colors.surfaceRaised.copy(alpha = 0.86f),
    contentColor = ClawTheme.colors.text,
    tonalElevation = if (elevated) 4.dp else 1.dp,
    shadowElevation = if (elevated) 9.dp else 2.dp,
  ) {
    Column(modifier = Modifier.padding(contentPadding)) {
      content()
    }
  }
}

@Composable
private fun OverviewAgentBadge(
  text: String,
  active: Boolean,
  avatarSource: AgentAvatarSource?,
) {
  Surface(
    modifier = Modifier.size(42.dp),
    shape = CircleShape,
    color = if (active) ClawTheme.colors.successSoft else ClawTheme.colors.surfacePressed,
    contentColor = if (active) ClawTheme.colors.success else ClawTheme.colors.textMuted,
    tonalElevation = if (active) 3.dp else 1.dp,
    shadowElevation = if (active) 5.dp else 1.dp,
  ) {
    ClawAgentAvatar(source = avatarSource, size = 42.dp) {
      Box(contentAlignment = Alignment.Center) {
        Text(
          text = text,
          style = ClawTheme.type.title.copy(fontSize = 16.sp, lineHeight = 20.sp),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun OverviewStateChip(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.heightIn(min = ClawTheme.spacing.touchTarget),
    shape = RoundedCornerShape(ClawTheme.radii.control),
    color = ClawTheme.colors.surfacePressed.copy(alpha = 0.58f),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(text = localizedUppercase(label, currentAppLanguage().languageTag), style = ClawTheme.type.caption.copy(fontSize = 10.5.sp, lineHeight = 13.sp), color = ClawTheme.colors.textSubtle, maxLines = 1)
      Text(text = value, style = ClawTheme.type.caption.copy(fontSize = 14.sp, lineHeight = 17.sp), color = ClawTheme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun OverviewMetricGrid(
  cards: List<OverviewMetricCardSpec>,
  onOpen: (OverviewMetricCardSpec) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    cards.chunked(2).forEach { row ->
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        row.forEach { card ->
          OverviewMetricTile(card = card, onClick = { onOpen(card) }, modifier = Modifier.weight(1f))
        }
        if (row.size == 1) {
          Box(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun OverviewMetricTile(
  card: OverviewMetricCardSpec,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tint =
    when (card.status) {
      ClawStatus.Success -> ClawTheme.colors.success
      ClawStatus.Warning -> ClawTheme.colors.warning
      ClawStatus.Danger -> ClawTheme.colors.danger
      ClawStatus.Neutral -> ClawTheme.colors.textMuted
    }
  Surface(
    onClick = onClick,
    modifier = modifier.heightIn(min = overviewMetricTileMinHeight),
    shape = RoundedCornerShape(ClawTheme.radii.button),
    color = ClawTheme.colors.surfaceRaised.copy(alpha = 0.84f),
    contentColor = ClawTheme.colors.text,
    tonalElevation = 2.dp,
    shadowElevation = 3.dp,
  ) {
    Column(modifier = Modifier.padding(ClawTheme.spacing.xs), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(imageVector = card.icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = tint)
        Text(text = localizedUppercase(card.title, currentAppLanguage().languageTag), style = ClawTheme.type.caption.copy(fontSize = 10.5.sp, lineHeight = 13.sp), color = ClawTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = nativeString("Open \${card.title}", card.title), modifier = Modifier.size(15.dp), tint = ClawTheme.colors.textMuted)
      }
      Text(text = card.value, style = ClawTheme.type.title.copy(fontSize = 22.sp, lineHeight = 25.sp), color = ClawTheme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(text = card.subtitle, style = ClawTheme.type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = ClawTheme.colors.textSubtle, maxLines = 2, overflow = TextOverflow.Ellipsis)
      card.progressFraction?.let { progress ->
        OverviewProgressBar(progress = progress, tint = tint)
      }
    }
  }
}

internal fun localizedUppercase(
  value: String,
  languageTag: String?,
  fallbackLocale: Locale = Locale.getDefault(),
): String = value.uppercase(languageTag?.let(Locale::forLanguageTag) ?: fallbackLocale)

internal fun localizedInitial(
  value: String,
  languageTag: String?,
  fallbackLocale: Locale = Locale.getDefault(),
): String? = value.firstGraphemeOrNull()?.let { localizedUppercase(it, languageTag, fallbackLocale) }

@Composable
private fun OverviewProgressBar(
  progress: Float,
  tint: Color,
) {
  val visualProgress =
    if (progress <= 0f) {
      0f
    } else {
      progress.coerceIn(0.16f, 1f)
    }
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(4.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(ClawTheme.colors.surfacePressed),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth(visualProgress)
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(tint),
    )
  }
}

@Composable
private fun TalkEntryPanel(
  onOpenVoice: () -> Unit,
  onOpenVoiceSettings: () -> Unit,
) {
  Surface(
    onClick = onOpenVoice,
    modifier = Modifier.fillMaxWidth().heightIn(min = overviewTalkPanelMinHeight),
    shape = RoundedCornerShape(ClawTheme.radii.button),
    color = ClawTheme.colors.surfaceRaised.copy(alpha = 0.9f),
    contentColor = ClawTheme.colors.text,
    tonalElevation = 2.dp,
    shadowElevation = 3.dp,
  ) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Surface(
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color = Color(0xFF1976D2),
        tonalElevation = 2.dp,
        shadowElevation = 5.dp,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(imageVector = Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(25.dp), tint = Color.White)
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = nativeString("Talk"), style = ClawTheme.type.caption.copy(fontSize = 12.sp, lineHeight = 15.sp), color = ClawTheme.colors.textMuted)
        Text(text = nativeString("Open Talk"), style = ClawTheme.type.body, color = ClawTheme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      ClawPlainIconButton(icon = Icons.Default.Tune, contentDescription = nativeString("Talk settings"), onClick = onOpenVoiceSettings)
    }
  }
}

@Composable
private fun RecentSessionsHeader(onOpenSessions: () -> Unit) {
  SectionLabel(
    title = nativeString("Recent Threads"),
    action = {
      Surface(
        onClick = onOpenSessions,
        modifier = Modifier.heightIn(min = ClawTheme.spacing.touchTarget),
        color = Color.Transparent,
        contentColor = ClawTheme.colors.textMuted,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = nativeString("View all"),
            style = ClawTheme.type.caption,
            color = ClawTheme.colors.textMuted,
          )
        }
      }
    },
  )
}

internal data class OverviewHeaderState(
  val label: String,
  val status: ClawStatus,
)

internal fun overviewHeaderState(
  isConnected: Boolean,
  hasAttention: Boolean,
): OverviewHeaderState =
  when {
    !isConnected -> OverviewHeaderState("Offline", ClawStatus.Neutral)
    hasAttention -> OverviewHeaderState("Needs attention", ClawStatus.Warning)
    else -> OverviewHeaderState("Online", ClawStatus.Success)
  }

internal fun overviewHeaderRoute(attentionRows: List<HomeAttentionRow>): SettingsRoute = attentionRows.firstNotNullOfOrNull { it.settingsRoute } ?: SettingsRoute.Gateway

internal fun overviewRecentSessionCount(sessions: List<ChatSessionEntry>): Int = overviewRecentSessions(sessions).size

internal fun overviewRecentSessions(sessions: List<ChatSessionEntry>): List<ChatSessionEntry> =
  sessions
    .withIndex()
    .groupBy { entry -> entry.value.key }
    .values
    .map { entries ->
      entries
        .sortedWith(
          compareByDescending<IndexedValue<ChatSessionEntry>> { entry -> entry.value.overviewRecentSessionRecencyMs() }
            .thenBy { entry -> entry.index },
        ).first()
    }.sortedWith(
      compareByDescending<IndexedValue<ChatSessionEntry>> { entry -> entry.value.overviewRecentSessionRecencyMs() }
        .thenBy { entry -> entry.value.key },
    ).take(overviewRecentSessionLimit)
    .map { entry -> entry.value }

private fun ChatSessionEntry.overviewRecentSessionRecencyMs(): Long = lastActivityAt ?: updatedAtMs ?: Long.MIN_VALUE

internal data class OverviewMetricCardSpec(
  val title: String,
  val value: String,
  val subtitle: String,
  val icon: ImageVector,
  val status: ClawStatus,
  val tab: Tab,
  val settingsRoute: SettingsRoute? = null,
  val progressFraction: Float? = null,
)

internal fun overviewMetricCardSpecs(
  isConnected: Boolean,
  hasAttention: Boolean,
  nodesDevicesSummary: GatewayNodesDevicesSummary,
  pendingApprovals: Int,
  sessionCount: Int,
): List<OverviewMetricCardSpec> {
  val onlineNodes = nodesDevicesSummary.nodes.count { it.connected }
  val nodeCount = nodesDevicesSummary.nodes.size
  return listOf(
    OverviewMetricCardSpec(
      title = nativeString("Gateway"),
      value = if (isConnected) nativeString("Online") else nativeString("Offline"),
      subtitle =
        when {
          !isConnected -> nativeString("Reconnect to continue")
          hasAttention -> nativeString("Review highlighted items")
          else -> nativeString("No highlighted items")
        },
      icon = Icons.Default.Favorite,
      status =
        when {
          !isConnected -> ClawStatus.Neutral
          hasAttention -> ClawStatus.Warning
          else -> ClawStatus.Success
        },
      tab = Tab.Settings,
      settingsRoute = SettingsRoute.Gateway,
    ),
    OverviewMetricCardSpec(
      title = nativeString("Nodes"),
      value = if (nodeCount == 0) nativeString("None") else nativeString("\$onlineNodes/\$nodeCount", onlineNodes, nodeCount),
      subtitle =
        if (nodesDevicesSummary.hasNodeCapabilityApprovalPending()) {
          nativeString("Review node access")
        } else if (nodeCount > 0) {
          nativeString(
            "\${nodeOnlinePercent(onlineNodes = onlineNodes, nodeCount = nodeCount)}% online",
            nodeOnlinePercent(onlineNodes = onlineNodes, nodeCount = nodeCount),
          )
        } else {
          nodesDevicesSummaryText(nodesDevicesSummary)
        },
      icon = Icons.Default.Cloud,
      status =
        when {
          nodesDevicesSummary.pendingDevices.isNotEmpty() || nodesDevicesSummary.hasNodeCapabilityApprovalPending() -> ClawStatus.Warning
          onlineNodes > 0 -> ClawStatus.Success
          else -> ClawStatus.Neutral
        },
      tab = Tab.Settings,
      settingsRoute = SettingsRoute.NodesDevices,
      progressFraction = if (nodeCount > 0) onlineNodes.toFloat() / nodeCount.toFloat() else null,
    ),
    OverviewMetricCardSpec(
      title = nativeString("Approvals"),
      value = pendingApprovals.toString(),
      subtitle = approvalsSummary(pendingApprovals),
      icon = Icons.Default.Security,
      status = if (pendingApprovals > 0) ClawStatus.Warning else ClawStatus.Neutral,
      tab = Tab.Settings,
      settingsRoute = SettingsRoute.Approvals,
    ),
    OverviewMetricCardSpec(
      title = nativeString("Threads"),
      value = sessionCount.toString(),
      subtitle = if (sessionCount == 0) nativeString("No recent threads") else nativeString("Recent conversations"),
      icon = Icons.Default.Groups,
      status = if (sessionCount > 0) ClawStatus.Success else ClawStatus.Neutral,
      tab = Tab.Sessions,
    ),
    OverviewMetricCardSpec(
      title = nativeString("Files"),
      value = if (isConnected) nativeString("Browse") else nativeString("Offline"),
      subtitle = nativeString("Agent workspace files"),
      icon = Icons.Outlined.Folder,
      status = if (isConnected) ClawStatus.Success else ClawStatus.Neutral,
      tab = Tab.Files,
    ),
  )
}

internal fun overviewAgentName(
  agents: List<GatewayAgentSummary>,
  defaultAgentId: String?,
): String {
  val agent = overviewAgent(agents = agents, defaultAgentId = defaultAgentId)
  return agent?.name?.takeIf { it.isNotBlank() } ?: agent?.id?.takeIf { it.isNotBlank() } ?: nativeString("OpenClaw")
}

internal fun overviewAgentBadgeText(
  agents: List<GatewayAgentSummary>,
  defaultAgentId: String?,
): String {
  val agent = overviewAgent(agents = agents, defaultAgentId = defaultAgentId)
  agent
    ?.emoji
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?.let { return it }
  if (agent == null) return "OC"
  val source = agent.name?.takeIf { it.isNotBlank() } ?: agent.id.takeIf { it.isNotBlank() } ?: nativeString("OpenClaw")
  return agentInitials(source)
}

internal fun overviewAgentAvatar(
  agents: List<GatewayAgentSummary>,
  defaultAgentId: String?,
): AgentAvatarSource? = overviewAgent(agents = agents, defaultAgentId = defaultAgentId)?.let(::agentAvatarSource)

private fun overviewAgent(
  agents: List<GatewayAgentSummary>,
  defaultAgentId: String?,
): GatewayAgentSummary? {
  val defaultId = defaultAgentId?.trim().orEmpty()
  return if (defaultId.isBlank()) {
    agents.firstOrNull()
  } else {
    agents.firstOrNull { it.id == defaultId } ?: agents.firstOrNull()
  }
}

internal fun overviewAgentActivityText(
  isConnected: Boolean,
  pendingRunCount: Int,
  sessionCount: Int,
  cronJobCount: Int,
  statusText: String,
): String {
  if (!isConnected) return statusText
  if (pendingRunCount > 0) {
    return if (pendingRunCount == 1) {
      nativeString("Working · 1 active run")
    } else {
      nativeString("Working · \$pendingRunCount active runs", pendingRunCount)
    }
  }
  return when {
    sessionCount == 1 -> nativeString("Monitoring · 1 thread")
    sessionCount > 1 -> nativeString("Monitoring · \$sessionCount threads", sessionCount)
    cronJobCount == 1 -> nativeString("Monitoring · 1 scheduled job")
    cronJobCount > 1 -> nativeString("Monitoring · \$cronJobCount scheduled jobs", cronJobCount)
    else -> statusText
  }
}

internal fun nodeOnlinePercent(
  onlineNodes: Int,
  nodeCount: Int,
): Int =
  if (nodeCount <= 0) {
    0
  } else {
    ((onlineNodes.coerceAtLeast(0) * 100) + (nodeCount / 2)) / nodeCount
  }

private fun agentInitials(name: String): String =
  name
    .split(' ', '-', '_')
    .filter { it.isNotBlank() }
    .take(2)
    .mapNotNull { part -> localizedInitial(part, currentAppLanguage().languageTag) }
    .joinToString("")
    .ifBlank { "OC" }

private val sessionSourceLabels =
  mapOf(
    "cron" to "Cron",
    "discord" to "Discord",
    "guildchat" to "Guildchat",
    "imessage" to "iMessage",
    "matrix" to "Matrix",
    "slack" to "Slack",
    "telegram" to "Telegram",
    "whatsapp" to "WhatsApp",
    "workspace" to "Workspace",
  )

internal fun sessionSourceKey(sessionKey: String): String? {
  val normalized = sessionKey.trim()
  val scopedKey =
    if (normalized.startsWith("agent:", ignoreCase = true)) {
      normalized.substringAfter(':', missingDelimiterValue = "").substringAfter(':', missingDelimiterValue = "")
    } else {
      normalized
    }
  if (!scopedKey.contains(':') && !scopedKey.contains('#')) return null
  return scopedKey.substringBefore(':').substringBefore('#').lowercase()
}

internal fun sessionSourceLabel(
  sessionKey: String,
  channelsSummary: GatewayChannelsSummary? = null,
): String {
  val source = sessionSourceKey(sessionKey) ?: return nativeString("OpenClaw")
  val channelLabel =
    channelsSummary
      ?.channels
      ?.firstOrNull { channel ->
        channel.id.equals(source, ignoreCase = true)
      }?.label
      ?.takeIf { it.isNotBlank() }
  if (channelLabel != null) return channelLabel
  return nativeString(sessionSourceLabels[source] ?: "OpenClaw")
}

internal data class HomeAttentionRow(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val tab: Tab,
  val settingsRoute: SettingsRoute? = null,
)

internal fun homeAttentionRows(
  isConnected: Boolean,
  pendingApprovals: Int,
  channelsSummary: GatewayChannelsSummary?,
  nodesDevicesSummary: GatewayNodesDevicesSummary,
  readyProviderCount: Int,
  unknownProviderCount: Int = 0,
): List<HomeAttentionRow> =
  listOfNotNull(
    if (!isConnected) {
      HomeAttentionRow(
        nativeString("Gateway"),
        nativeString("Connect before chat, voice, and live status."),
        Icons.Default.Cloud,
        Tab.Settings,
        SettingsRoute.Gateway,
      )
    } else {
      null
    },
    if (pendingApprovals > 0) {
      HomeAttentionRow(nativeString("Approvals"), approvalsSummary(pendingApprovals), Icons.Default.Lock, Tab.Settings, SettingsRoute.Approvals)
    } else {
      null
    },
    if (channelsSummary?.channels?.any { it.error != null } == true) {
      HomeAttentionRow(nativeString("Channels"), channelsSummaryText(channelsSummary), Icons.Default.Notifications, Tab.Settings, SettingsRoute.Channels)
    } else {
      null
    },
    if (nodesDevicesSummary.pendingDevices.isNotEmpty() || nodesDevicesSummary.hasNodeCapabilityApprovalPending()) {
      HomeAttentionRow(nativeString("Nodes & Devices"), nodesDevicesSummaryText(nodesDevicesSummary), Icons.Default.Cloud, Tab.Settings, SettingsRoute.NodesDevices)
    } else {
      null
    },
    if (isConnected && readyProviderCount == 0 && unknownProviderCount == 0) {
      HomeAttentionRow(nativeString("Providers"), nativeString("No ready providers"), Icons.Outlined.Inventory2, Tab.Settings, SettingsRoute.ProvidersModels)
    } else {
      null
    },
  )

@Composable
private fun HomeAttentionPanel(
  rows: List<HomeAttentionRow>,
  onSelectTab: (Tab) -> Unit,
  onOpenSettingsRoute: (SettingsRoute) -> Unit,
) {
  OverviewLayeredPanel(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(text = nativeString("Needs attention"), style = ClawTheme.type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = ClawTheme.colors.warning)
      rows.forEach { row ->
        HomeAttentionListRow(
          row = row,
          onClick = {
            val route = row.settingsRoute
            if (route == null) {
              onSelectTab(row.tab)
            } else {
              onOpenSettingsRoute(route)
            }
          },
        )
      }
    }
  }
}

@Composable
private fun SectionLabel(
  title: String,
  action: (@Composable () -> Unit)? = null,
) {
  val localizedTitle = nativeString(title)
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = localizedUppercase(localizedTitle, currentAppLanguage().languageTag),
      style = ClawTheme.type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
      color = ClawTheme.colors.textMuted,
    )
    action?.invoke()
  }
}

@Composable
private fun HomeAttentionListRow(
  row: HomeAttentionRow,
  onClick: () -> Unit,
) {
  val localizedTitle = nativeString(row.title)
  Surface(color = Color.Transparent, contentColor = ClawTheme.colors.text) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 54.dp)
          .clip(RoundedCornerShape(ClawTheme.radii.row))
          .clickable(onClick = onClick)
          .padding(horizontal = 0.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
      Icon(imageVector = row.icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = ClawTheme.colors.text)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = localizedTitle,
          style = ClawTheme.type.body,
          color = ClawTheme.colors.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(text = nativeString(row.subtitle), style = ClawTheme.type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = ClawTheme.colors.textSubtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = settingsRowDisclosureDescription(localizedTitle, opensRoute = true),
        modifier = Modifier.size(17.dp),
        tint = ClawTheme.colors.textMuted,
      )
    }
  }
}

internal data class RecentSessionListItem(
  val key: String,
  val title: String,
  val source: String,
  val metadata: String,
  val ownerAgentId: String? = null,
)

internal fun overviewRecentSessionRows(
  sessions: List<ChatSessionEntry>,
  channelsSummary: GatewayChannelsSummary?,
): List<RecentSessionListItem> =
  sessions
    .take(overviewRecentSessionVisibleLimit)
    .map { session ->
      val title = sessionPresentationTitle(session) { nativeString("Main thread") }
      RecentSessionListItem(
        key = session.key,
        ownerAgentId = session.ownerAgentId,
        title = title,
        source = sessionListSubtitle(session, sessionSourceLabel(session.key, channelsSummary)),
        metadata = (session.lastActivityAt ?: session.updatedAtMs)?.let(::relativeSessionTime) ?: "",
      )
    }

internal fun stableOverviewRecentRows(
  previousRows: List<RecentSessionListItem>,
  candidateRows: List<RecentSessionListItem>,
): List<RecentSessionListItem> {
  val previousRowsByKey = previousRows.associateBy { row -> row.key }
  return candidateRows.map { candidateRow ->
    val previousRow = previousRowsByKey[candidateRow.key]
    if (previousRow == null) candidateRow else candidateRow.withStableFieldsFrom(previousRow)
  }
}

private fun RecentSessionListItem.withStableFieldsFrom(previousRow: RecentSessionListItem): RecentSessionListItem =
  copy(
    title = title.ifBlank { previousRow.title },
    source = source.ifBlank { previousRow.source },
    metadata = metadata.ifBlank { previousRow.metadata },
  )

/** Recent sessions panel that preserves the session key behind display labels. */
@Composable
private fun RecentSessionList(
  rows: List<RecentSessionListItem>,
  onOpen: (String, String?) -> Unit,
) {
  OverviewLayeredPanel(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
    Column {
      rows.forEachIndexed { index, row ->
        RecentSessionRowContent(
          title = row.title,
          source = row.source,
          metadata = row.metadata,
          onClick = { onOpen(row.key, row.ownerAgentId) },
        )
        if (index != rows.lastIndex) {
          HorizontalDivider(color = ClawTheme.colors.border.copy(alpha = 0.48f), thickness = 1.dp)
        }
      }
    }
  }
}

@Composable
private fun RecentSessionRowContent(
  title: String,
  source: String,
  metadata: String,
  onClick: () -> Unit,
) {
  Surface(color = Color.Transparent, contentColor = ClawTheme.colors.text) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = overviewListRowMinHeight)
          .clip(RoundedCornerShape(ClawTheme.radii.row))
          .clickable(onClick = onClick)
          .padding(horizontal = 0.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        modifier = Modifier.size(30.dp),
        shape = CircleShape,
        color = ClawTheme.colors.canvas,
        border = BorderStroke(1.dp, ClawTheme.colors.border.copy(alpha = 0.7f)),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(imageVector = Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = ClawTheme.colors.text)
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(text = title, style = ClawTheme.type.body, color = ClawTheme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text = source, style = ClawTheme.type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = ClawTheme.colors.textSubtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Text(text = metadata, style = ClawTheme.type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = ClawTheme.colors.textMuted)
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = nativeString("Open thread"),
        modifier = Modifier.size(14.dp),
        tint = ClawTheme.colors.textMuted,
      )
    }
  }
}

@Composable
private fun SettingsShellScreen(
  viewModel: MainViewModel,
  route: SettingsRoute,
  showSidebarButton: Boolean,
  onOpenSidebar: () -> Unit,
  onRouteChange: (SettingsRoute) -> Unit,
  onBack: () -> Unit,
  onOpenCommand: () -> Unit,
) {
  val gatewayConnectionDisplay by viewModel.gatewayConnectionDisplay.collectAsState()
  val isConnected = gatewayConnectionDisplay.isConnected

  LaunchedEffect(isConnected) {
    if (isConnected) {
      viewModel.ensureGatewayProfileLoaded()
      viewModel.refreshAgents()
      viewModel.refreshModelCatalog()
      viewModel.refreshProviderModels()
      viewModel.refreshCronJobs()
      viewModel.refreshUsage()
      viewModel.refreshSkills()
      viewModel.refreshSkillWorkshopProposals()
      viewModel.refreshNodesDevices()
      viewModel.refreshChannels()
      viewModel.refreshDreaming()
      viewModel.refreshExecApprovals()
    }
  }

  // Hoisted out of the AnimatedContent: the home page leaves composition while a
  // detail route is open, so a state remembered inside it would restart at the top
  // on return. The shell outlives every push/pop, which is exactly the lifetime
  // the scroll position needs.
  val homeListState = rememberLazyListState()

  // Home and detail sit one push apart, so both render inside the same AnimatedContent: the page
  // being left has to stay composed while it slides away, which an early return cannot do.
  // System Back stays owned by the shell-level BackHandler, which unwinds cross-tab opens to
  // their originating tab via ShellNavigation. A local BackHandler here would shadow it and
  // strand cross-tab opens on Settings Home.
  AnimatedContent(
    targetState = route,
    transitionSpec = { clawPagePush(forward = targetState != SettingsRoute.Home) },
    label = "settings route",
  ) { targetRoute ->
    if (targetRoute == SettingsRoute.Home) {
      SettingsHomeScreen(
        viewModel = viewModel,
        showSidebarButton = showSidebarButton,
        onOpenSidebar = onOpenSidebar,
        onRouteChange = onRouteChange,
        onOpenCommand = onOpenCommand,
        listState = homeListState,
      )
    } else {
      SettingsDetailScreen(viewModel = viewModel, route = targetRoute, onBack = onBack)
    }
  }
}

@Composable
private fun SettingsHomeScreen(
  viewModel: MainViewModel,
  showSidebarButton: Boolean,
  onOpenSidebar: () -> Unit,
  onRouteChange: (SettingsRoute) -> Unit,
  onOpenCommand: () -> Unit,
  listState: LazyListState,
) {
  val gatewayProfileState by viewModel.gatewayProfile.collectAsState()
  val gatewayProfile = (gatewayProfileState as? GatewayProfileState.Ready)?.profile
  val activeGatewayStableId by viewModel.activeGatewayStableId.collectAsState()
  val gatewayConnectionDisplay by viewModel.gatewayConnectionDisplay.collectAsState()
  val isConnected = gatewayConnectionDisplay.isConnected

  LaunchedEffect(activeGatewayStableId) {
    viewModel.ensureGatewayProfileLoaded()
  }
  val systemAgentChatState by viewModel.systemAgentChatState.collectAsState()
  val models by viewModel.providerModelCatalog.collectAsState()
  val providers by viewModel.modelAuthProviders.collectAsState()
  val cameraEnabled by viewModel.cameraEnabled.collectAsState()
  val notificationForwardingEnabled by viewModel.notificationForwardingEnabled.collectAsState()
  val speakerEnabled by viewModel.speakerEnabled.collectAsState()
  val agents by viewModel.gatewayAgents.collectAsState()
  val approvalInbox by viewModel.execApprovalInbox.collectAsState()
  val pendingToolCalls by viewModel.chatPendingToolCalls.collectAsState()
  val cronStatus by viewModel.cronStatus.collectAsState()
  val usageState by viewModel.usageState.collectAsState()
  val usageSummary = usageState.summary
  val skillsState by viewModel.skillsState.collectAsState()
  val skillsSummary = skillsState.summary
  val skillWorkshopSummary by viewModel.skillWorkshopSummary.collectAsState()
  val nodesDevicesSummary by viewModel.nodesDevicesSummary.collectAsState()
  val channelsState by viewModel.channelsState.collectAsState()
  val channelsSummary = channelsState.summary
  val dreamingState by viewModel.dreamingState.collectAsState()
  val dreamingSummary = dreamingState.summary
  val desktopObserveAvailable by viewModel.desktopObserveAvailable.collectAsState()
  val appearanceThemeMode by viewModel.appearanceThemeMode.collectAsState()
  val pendingAppUpdate by viewModel.pendingAppUpdate.collectAsState()
  val providerRows = providerRows(providers = providers, models = models)
  val readyProviderCount = providerRows.count { it.ready }
  val unknownProviderCount = providerRows.count { it.availability == ProviderAvailability.Unknown }
  val pendingApprovalsCount = approvalInbox.approvals.size + pendingToolCalls.size

  val appLanguage = currentAppLanguage()

  val darkTheme = ClawTheme.colors.canvas.luminance() < 0.5f
  val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topBarHeight = statusBarHeight + ClawTopBarContentHeight
  val topBackdrop = rememberClawBackdrop()
  // The big Settings title scrolls away; the small centered title fades in as
  // it passes under the bar, HyperOS style.
  val scrollProgress by
    remember(listState) {
      derivedStateOf {
        if (listState.firstVisibleItemIndex > 0) {
          1f
        } else {
          val headerSize =
            listState.layoutInfo.visibleItemsInfo
              .firstOrNull { it.index == 0 }
              ?.size ?: 1
          (listState.firstVisibleItemScrollOffset / (headerSize * 0.5f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
      }
    }
  // Cross-fade: the large Settings title is gone by the time the top-bar title
  // finishes fading in, so the two never read as duplicates mid-scroll.
  val bigTitleAlphaState =
    remember(listState) {
      derivedStateOf {
        val progress =
          if (listState.firstVisibleItemIndex > 0) {
            1f
          } else {
            val headerSize =
              listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == 0 }
                ?.size ?: 1
            (listState.firstVisibleItemScrollOffset / (headerSize * 0.5f).coerceAtLeast(1f)).coerceIn(0f, 1f)
          }
        (1f - progress / 0.5f).coerceIn(0f, 1f)
      }
    }
  val chromeOffsetThreshold = with(LocalDensity.current) { 8.dp.toPx() }
  val chromeShown by
    remember(listState, chromeOffsetThreshold) {
      derivedStateOf {
        listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > chromeOffsetThreshold
      }
    }
  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (chromeShown) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "settingsTopChrome",
    )
  val topTitleAlpha by
    animateFloatAsState(
      targetValue = if (scrollProgress > 0.42f) 1f else 0f,
      animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
      label = "settingsTopTitle",
    )

  Box(modifier = Modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize().layerBackdrop(topBackdrop).background(ClawTheme.colors.canvas)) {
      ClawScaffold(
        containerColor = Color.Transparent,
        contentPadding = PaddingValues(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 4.dp),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
      ) {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          contentPadding = PaddingValues(top = topBarHeight, bottom = 8.dp),
        ) {
          item {
            Column(
              modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Text(
                text = nativeString("Settings"),
                style = ClawTheme.type.display.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
                color = ClawTheme.colors.text,
                modifier = Modifier.graphicsLayer { alpha = bigTitleAlphaState.value },
              )
              SettingsSearchPill(onClick = onOpenCommand)
            }
          }

          item {
            ProfilePanel(
              profile = gatewayProfile,
              loadAvatar = { viewModel.loadGatewayProfileAvatar() },
              onClick = { onRouteChange(SettingsRoute.Profile) },
              onAbout = { onRouteChange(SettingsRoute.About) },
            )
          }

          // Right-hand text is a status, never an explanation: at most ~3 glyphs.
          // Descriptive subtitles ("设置、状态和修复", "版本和更新") stay hidden.
          val gatewayShort =
            when {
              gatewayConnectionDisplay.isConnected -> "已连接"
              gatewayConnectionDisplay.statusText.contains("onnect", true) -> "连接中"
              gatewayConnectionDisplay.statusText.contains("air", true) -> "配对中"
              gatewayConnectionDisplay.statusText.contains("uth", true) -> "需认证"
              else -> "未连接"
            }
          val nodesShort =
            when {
              nodesDevicesSummary.pendingDevices.isNotEmpty() -> "待配对"
              nodesDevicesSummary.nodes.isNotEmpty() -> "${nodesDevicesSummary.nodes.count { it.connected }}/${nodesDevicesSummary.nodes.size}"
              nodesDevicesSummary.pairedDevices.isNotEmpty() -> "${nodesDevicesSummary.pairedDevices.size} 台"
              else -> "无"
            }
          val channelsShort =
            when {
              channelsState.errorText != null -> "异常"
              channelsSummary == null -> "—"
              channelsSummary.channels.isEmpty() -> "无"
              else -> "${channelsSummary.channels.count { it.connected || it.running }}/${channelsSummary.channels.size}"
            }
          val skillsShort =
            when {
              skillsState.errorText != null -> {
                "异常"
              }

              skillsSummary == null -> {
                "—"
              }

              skillsSummary.skills.isEmpty() -> {
                "无"
              }

              else -> {
                val ready =
                  skillsSummary.skills.count {
                    !it.disabled && it.eligible && !it.blockedByAllowlist && !it.blockedByAgentFilter && it.missingCount == 0
                  }
                when {
                  ready == skillsSummary.skills.size -> "就绪"
                  ready > 0 -> "部分"
                  else -> "异常"
                }
              }
            }
          val workshopPending = skillWorkshopSummary.proposals.count { it.status == "pending" }
          val workshopShort =
            when {
              workshopPending > 0 -> "$workshopPending 项"
              skillWorkshopSummary.proposals.any { it.status == "quarantined" || it.status == "stale" } -> "保留"
              skillWorkshopSummary.proposals.any { it.status == "applied" } -> "已应用"
              skillWorkshopSummary.proposals.isEmpty() -> "无"
              else -> "${skillWorkshopSummary.proposals.size} 项"
            }
          val usageShort =
            when {
              usageState.errorText != null -> "异常"
              usageSummary == null -> "—"
              usageSummary.providers.isEmpty() -> "无数据"
              else -> "${usageSummary.providers.size} 家"
            }

          val settingsRows =
            listOf(
              SettingsRow(
                SettingsRoute.Gateway,
                verbatimText(gatewayShort),
                status = gatewayConnectionDisplay.isConnected,
              ),
              SettingsRow(SettingsRoute.NodesDevices, verbatimText(nodesShort), status = nodesDevicesStatus(nodesDevicesSummary)),
              SettingsRow(SettingsRoute.Channels, verbatimText(channelsShort), status = if (channelsState.errorText != null) false else channelsSummary?.let(::channelsStatus)),
              SettingsRow(SettingsRoute.Agents, verbatimText(if (agents.isEmpty()) "无" else "${agents.size} 个"), status = agents.isNotEmpty()),
              SettingsRow(
                SettingsRoute.SystemAgent,
                verbatimText(""),
                status =
                  when (systemAgentChatState.access) {
                    SystemAgentChatAccess.Ready -> true
                    SystemAgentChatAccess.CheckingGateway -> null
                    else -> false
                  },
              ),
              SettingsRow(
                SettingsRoute.ProvidersModels,
                verbatimText(
                  when {
                    readyProviderCount > 0 -> "就绪"
                    unknownProviderCount > 0 -> "未知"
                    else -> "检查"
                  },
                ),
                status =
                  when {
                    !isConnected -> false
                    readyProviderCount > 0 -> true
                    unknownProviderCount > 0 -> null
                    else -> false
                  },
              ),
              SettingsRow(
                SettingsRoute.Approvals,
                verbatimText(if (pendingApprovalsCount == 0) "无" else "$pendingApprovalsCount 项"),
                status = approvalsStatus(pendingApprovalsCount),
              ),
              SettingsRow(
                SettingsRoute.CronJobs,
                verbatimText(
                  when {
                    cronStatus.jobs == 0 -> "无"
                    !cronStatus.enabled -> "关闭"
                    else -> "${cronStatus.jobs} 项"
                  },
                ),
                status = if (cronStatus.jobs > 0) cronStatus.enabled else null,
              ),
              SettingsRow(SettingsRoute.Usage, verbatimText(usageShort), status = if (usageState.errorText != null) false else true.takeIf { usageSummary?.providers?.isNotEmpty() == true }),
              SettingsRow(SettingsRoute.Share, verbatimText("")),
              SettingsRow(SettingsRoute.Skills, verbatimText(skillsShort), status = if (skillsState.errorText != null) false else skillsSummary?.skills?.let(::skillsStatus)),
              SettingsRow(
                SettingsRoute.SkillWorkshop,
                verbatimText(workshopShort),
                status = skillWorkshopStatus(skillWorkshopSummary),
              ),
              SettingsRow(
                SettingsRoute.Dreaming,
                verbatimText(
                  when {
                    dreamingSummary == null -> "—"
                    !dreamingSummary.storeHealthy || !dreamingSummary.phaseSignalHealthy -> "注意"
                    dreamingSummary.enabled -> "等待"
                    else -> "关闭"
                  },
                ),
                status = if (dreamingState.errorText != null) false else dreamingSummary?.let(::dreamingStatus),
              ),
              SettingsRow(SettingsRoute.Terminal, verbatimText(""), status = isConnected),
              SettingsRow(SettingsRoute.Desktop, verbatimText(""), status = isConnected),
              SettingsRow(SettingsRoute.Voice, verbatimText(if (speakerEnabled) "开启" else "静音")),
              SettingsRow(SettingsRoute.Notifications, verbatimText(if (notificationForwardingEnabled) "智能" else "关闭")),
              SettingsRow(SettingsRoute.PhoneCapabilities, verbatimText(if (cameraEnabled) "启用" else "锁定"), status = !cameraEnabled),
              SettingsRow(
                SettingsRoute.Appearance,
                verbatimText(appearanceThemeSummary(appearanceThemeMode)),
              ),
              SettingsRow(
                SettingsRoute.AppUpdate,
                verbatimText(if (pendingAppUpdate != null) "新版本" else ""),
                status = if (pendingAppUpdate != null) true else null,
              ),
              SettingsRow(SettingsRoute.Health, verbatimText(""), status = isConnected),
              SettingsRow(SettingsRoute.Storage, verbatimText("")),
            ).filter { it.route.isAvailable(desktopObserveAvailable) }

          settingsSections(settingsRows).forEach { section ->
            item {
              SettingsSectionTitle(section.title)
            }
            item {
              SettingsGroup(rows = section.rows, onOpen = onRouteChange)
            }
          }

          item {
            SettingsSectionTitle(nativeText("Account"))
          }
          item {
            SettingsHomeCard {
              SettingsListRow(
                title = nativeText("Sign Out"),
                value = nativeText(""),
                icon = Icons.AutoMirrored.Filled.ExitToApp,
                tint = SettingsTileGrey,
                opensRoute = false,
                onClick = viewModel::pairNewGateway,
              )
            }
          }

          item {
            SettingsSectionTitle(nativeText("Licenses"))
          }
          item {
            SettingsGroup(
              rows = listOf(SettingsRow(SettingsRoute.Licenses, verbatimText(""))),
              onOpen = onRouteChange,
            )
          }

          item {
            Text(
              modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
              text = nativeString("OpenClaw \${BuildConfig.VERSION_NAME} (\${BuildConfig.VERSION_CODE})", BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
              style = ClawTheme.type.caption.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
              color = ClawTheme.colors.textMuted,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
    Box(
      modifier = Modifier.fillMaxWidth().height(topBarHeight).clawBackdropTopBar(topBackdrop),
    ) {
      if (showSidebarButton) {
        SettingsTopBarMenuButton(
          chromeAlpha = chromeAlpha,
          backdrop = topBackdrop,
          onClick = onOpenSidebar,
          modifier =
            Modifier
              .align(Alignment.TopStart)
              .padding(top = statusBarHeight + ClawTopBarButtonTopInset, start = 16.dp)
              .testTag("sidebar-open-settings"),
        )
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
          text = nativeString("Settings"),
          style = ClawTheme.type.title.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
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

private fun approvalsSummary(count: Int): String =
  when (count) {
    0 -> nativeString("No pending approvals")
    1 -> nativeString("1 pending")
    else -> nativeString("\$count pending", count)
  }

private fun approvalsStatus(count: Int): Boolean? = if (count > 0) true else null

/** Summarizes scheduled gateway jobs for overview and settings rows. */
private fun cronJobsSummary(count: Int): String =
  when (count) {
    0 -> nativeString("No scheduled jobs")
    1 -> nativeString("1 scheduled")
    else -> nativeString("\$count scheduled", count)
  }

private fun <T> GatewaySummaryState<T>.summaryText(format: (T) -> String): NativeText =
  errorText ?: summary?.let { verbatimText(format(it)) }
    ?: if (refreshing) nativeText("Refreshing") else nativeText("Load from gateway")

private fun usageSummaryText(count: Int): String =
  when (count) {
    0 -> nativeString("No provider usage")
    1 -> nativeString("1 provider")
    else -> nativeString("\$count providers", count)
  }

/** Reports how many gateway skills are enabled, eligible, and dependency-complete. */
private fun skillsSummaryText(skills: List<GatewaySkillSummary>): String {
  val ready =
    skills.count {
      !it.disabled && it.eligible && !it.blockedByAllowlist && !it.blockedByAgentFilter && it.missingCount == 0
    }
  return if (skills.isEmpty()) {
    nativeString("No skills")
  } else {
    nativeString("\$ready/\${skills.size} ready", ready, skills.size)
  }
}

/** Converts gateway skill health into a tri-state settings status dot. */
private fun skillsStatus(skills: List<GatewaySkillSummary>): Boolean? =
  when {
    skills.isEmpty() -> null

    skills.any {
      it.blockedByAllowlist ||
        it.blockedByAgentFilter ||
        (!it.disabled && (!it.eligible || it.missingCount > 0))
    } -> false

    else -> true
  }

/** Mirrors the Skill Workshop review queue in one compact Settings row. */
internal fun skillWorkshopSummaryText(summary: GatewaySkillWorkshopSummary): String {
  val pending = summary.proposals.count { it.status == "pending" }
  if (pending > 0) return if (pending == 1) nativeString("1 pending") else nativeString("\$pending pending", pending)
  val held = summary.proposals.count { it.status == "quarantined" || it.status == "stale" }
  val applied = summary.proposals.count { it.status == "applied" }
  return when {
    summary.proposals.isEmpty() -> nativeString("No proposals")
    held > 0 -> if (held == 1) nativeString("1 held") else nativeString("\$held held", held)
    applied > 0 -> if (applied == 1) nativeString("1 applied") else nativeString("\$applied applied", applied)
    else -> nativeString("\${summary.proposals.size} proposals", summary.proposals.size)
  }
}

internal fun skillWorkshopStatus(summary: GatewaySkillWorkshopSummary): Boolean? =
  when {
    summary.proposals.any { it.status == "pending" } -> false
    summary.proposals.any { it.status == "quarantined" || it.status == "stale" } -> false
    summary.proposals.any { it.status == "applied" } -> true
    else -> null
  }

/** Prioritizes pending pairings over online counts for compact node/device summaries. */
private fun nodesDevicesSummaryText(summary: GatewayNodesDevicesSummary): String {
  val online = summary.nodes.count { it.connected }
  val devices = summary.pairedDevices.size
  return when {
    summary.pendingDevices.isNotEmpty() -> nativeString("\${summary.pendingDevices.size} pending", summary.pendingDevices.size)
    summary.hasNodeCapabilityApprovalPending() -> nativeString("Node approval pending")
    summary.nodes.isNotEmpty() -> nativeString("\$online/\${summary.nodes.size} online", online, summary.nodes.size)
    devices > 0 -> nativeString("\$devices paired", devices)
    else -> nativeString("No devices")
  }
}

/** Maps node/device state to a settings status dot, treating pending pairings as attention-needed. */
private fun nodesDevicesStatus(summary: GatewayNodesDevicesSummary): Boolean? =
  when {
    summary.pendingDevices.isNotEmpty() -> false
    summary.hasNodeCapabilityApprovalPending() -> false
    summary.nodes.any { it.connected } -> true
    summary.pairedDevices.isNotEmpty() -> true
    else -> null
  }

private fun GatewayNodesDevicesSummary.hasNodeCapabilityApprovalPending(): Boolean =
  nodes.any { node ->
    node.approvalState is GatewayNodeCapabilityApproval.PendingApproval ||
      node.approvalState is GatewayNodeCapabilityApproval.PendingReapproval ||
      node.approvalState == GatewayNodeCapabilityApproval.Unapproved
  }

/** Summarizes channel connection state, surfacing errors before connected counts. */
internal fun channelsSummaryText(summary: GatewayChannelsSummary): String {
  val connected = summary.channels.count { it.connected }
  val issueCount = summary.channels.count { it.error != null }
  return when {
    issueCount == 1 -> nativeString("1 issue")
    issueCount > 1 -> nativeString("\$issueCount issues", issueCount)
    summary.channels.isNotEmpty() -> nativeString("\$connected/\${summary.channels.size} connected", connected, summary.channels.size)
    else -> nativeString("No channels")
  }
}

/** Maps channel health to the settings status dot shown in the shell. */
private fun channelsStatus(summary: GatewayChannelsSummary): Boolean? =
  when {
    summary.channels.any { it.error != null } -> false
    summary.channels.any { it.connected || it.running } -> true
    summary.channels.any { it.configured || it.linked } -> true
    else -> null
  }

/** Summarizes dreaming memory health before enabled/off state. */
private fun dreamingSummaryText(summary: GatewayDreamingSummary): String =
  when {
    !summary.storeHealthy || !summary.phaseSignalHealthy -> nativeString("Needs attention")
    summary.enabled -> nativeString("\${summary.shortTermCount} waiting", summary.shortTermCount)
    else -> nativeString("Off")
  }

/** Maps dreaming store/phase health and enabled state to a settings status dot. */
private fun dreamingStatus(summary: GatewayDreamingSummary): Boolean? =
  when {
    !summary.storeHealthy || !summary.phaseSignalHealthy -> false
    summary.enabled -> true
    else -> null
  }

internal data class SettingsRow(
  val route: SettingsRoute,
  val value: NativeText,
  val status: Boolean? = null,
)

internal data class SettingsSection(
  val title: NativeText,
  val rows: List<SettingsRow>,
)

internal fun settingsSections(rows: List<SettingsRow>): List<SettingsSection> =
  SettingsCategory.entries.mapNotNull { category ->
    val sectionRows = rows.filter { row -> row.route.category == category }
    if (sectionRows.isEmpty()) null else SettingsSection(title = category.title, rows = sectionRows)
  }

@Composable
private fun SettingsSectionTitle(title: NativeText) {
  val localizedTitle = title.resolveNativeTextResource()
  Text(
    text = localizedUppercase(localizedTitle, currentAppLanguage().languageTag),
    style = ClawTheme.type.caption.copy(fontSize = 13.sp, lineHeight = 17.sp),
    color = ClawTheme.colors.textMuted,
    modifier = Modifier.padding(start = 6.dp),
  )
}

/** HyperOS-style search entry: a quiet grey pill that opens the command palette. */
@Composable
private fun SettingsSearchPill(onClick: () -> Unit) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(46.dp)
        .clip(RoundedCornerShape(23.dp))
        .background(ClawTheme.colors.surfacePressed)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Default.Search,
      contentDescription = null,
      modifier = Modifier.size(20.dp),
      tint = ClawTheme.colors.textMuted,
    )
    Text(
      text = nativeString("Search settings"),
      style = ClawTheme.type.body.copy(fontSize = 15.sp),
      color = ClawTheme.colors.textMuted,
    )
  }
}

/** Borderless 24dp card used by the Settings landing page only. */
@Composable
private fun SettingsHomeCard(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(horizontal = 6.dp, vertical = 5.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    color = ClawTheme.colors.surface,
  ) {
    Column(modifier = Modifier.padding(contentPadding), content = content)
  }
}

/** 42dp glass disc that stays on top of the blur bar; chrome fades in on scroll. */
@Composable
private fun SettingsTopBarMenuButton(
  chromeAlpha: Float,
  backdrop: Backdrop,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ClawGlassTopBarButton(
    contentDescription = nativeString("Show Sidebar"),
    chromeAlpha = chromeAlpha,
    backdrop = backdrop,
    onClick = onClick,
    modifier = modifier,
  ) {
    Icon(
      imageVector = Icons.Default.Menu,
      contentDescription = null,
      modifier = Modifier.size(22.dp),
      tint = ClawTheme.colors.text,
    )
  }
}

@Composable
private fun ProfilePanel(
  profile: GatewayProfile?,
  loadAvatar: suspend () -> GatewayProfileAvatarImage?,
  onClick: () -> Unit,
  onAbout: () -> Unit,
) {
  val displayName = profile?.displayName?.trim()?.takeIf(String::isNotEmpty) ?: "OpenClaw"
  SettingsHomeCard {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .clickable(onClick = onClick)
          .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // The avatar is wider than the 36dp leading tile used by rows below, but
      // it must share the same centre line so the About tile lines up under it.
      Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
        GatewayProfileAvatar(
          profile = profile,
          size = 44.dp,
          loadAvatar = loadAvatar,
        )
      }
      Text(
        text = displayName,
        modifier = Modifier.weight(1f),
        style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
        color = ClawTheme.colors.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = nativeString("Open profile"),
        modifier = Modifier.size(16.dp),
        tint = ClawTheme.colors.textSubtle,
      )
    }
    // About lives under the account row in this top card (HyperOS device card
    // pattern) instead of repeating down in the profile/device group.
    SettingsListRow(
      title = nativeText("About"),
      value = nativeText(""),
      icon = Icons.Default.Info,
      tint = SettingsTileGrey,
      onClick = onAbout,
    )
  }
}

@Composable
private fun SettingsGroup(
  rows: List<SettingsRow>,
  onOpen: (SettingsRoute) -> Unit,
) {
  SettingsHomeCard {
    rows.forEach { row ->
      SettingsListRow(
        title = row.route.title,
        value = row.value,
        icon = row.route.icon,
        tint = settingsRouteTint(row.route),
        status = row.status,
        onClick = { onOpen(row.route) },
      )
    }
  }
}

@Composable
private fun SettingsListRow(
  title: NativeText,
  value: NativeText,
  icon: ImageVector,
  tint: Color,
  status: Boolean? = null,
  opensRoute: Boolean = true,
  onClick: () -> Unit,
) {
  val localizedTitle = title.resolveNativeTextResource()
  val trailingValue = value.resolveNativeTextResource().takeIf { it.isNotBlank() }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(36.dp)
          .clip(RoundedCornerShape(11.dp))
          .background(tint),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(19.dp),
        tint = Color.White,
      )
    }
    Text(
      text = localizedTitle,
      style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
      color = ClawTheme.colors.text,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    status?.let { active ->
      Box(
        modifier =
          Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(if (active) ClawTheme.colors.success else ClawTheme.colors.textSubtle),
      )
    }
    trailingValue?.let {
      Text(
        text = it,
        style = ClawTheme.type.body.copy(fontSize = 14.sp),
        color = ClawTheme.colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 150.dp),
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = settingsRowDisclosureDescription(localizedTitle, opensRoute = opensRoute),
      modifier = Modifier.size(16.dp),
      tint = ClawTheme.colors.textSubtle,
    )
  }
}

/**
 * HyperOS settings only uses five verified tile colours:
 * blue #2C84FA (connections/security), green #19CE38 (network/battery/health),
 * red #F83728 (notifications/sound), purple #7663FD (personalization/AI),
 * yellow #F9BE06 (display/automation), plus neutral grey. Keep the home inside
 * that palette instead of inventing a hue per route.
 */
private val SettingsTileBlue = Color(0xFF2C84FA)
private val SettingsTileGreen = Color(0xFF19CE38)
private val SettingsTileRed = Color(0xFFF83728)
private val SettingsTilePurple = Color(0xFF7663FD)
private val SettingsTileYellow = Color(0xFFF9BE06)
private val SettingsTileGrey = Color(0xFF8E8E93)

private fun settingsRouteTint(route: SettingsRoute): Color =
  when (route) {
    SettingsRoute.Gateway,
    SettingsRoute.NodesDevices,
    SettingsRoute.Desktop,
    SettingsRoute.PhoneCapabilities,
    SettingsRoute.Share,
    -> SettingsTileBlue

    SettingsRoute.Channels,
    SettingsRoute.Notifications,
    SettingsRoute.Voice,
    SettingsRoute.Approvals,
    -> SettingsTileRed

    SettingsRoute.Agents,
    SettingsRoute.SystemAgent,
    SettingsRoute.Dreaming,
    SettingsRoute.Appearance,
    -> SettingsTilePurple

    SettingsRoute.ProvidersModels,
    SettingsRoute.Usage,
    SettingsRoute.Skills,
    SettingsRoute.SkillWorkshop,
    SettingsRoute.AppUpdate,
    SettingsRoute.Health,
    SettingsRoute.Storage,
    -> SettingsTileGreen

    SettingsRoute.CronJobs -> SettingsTileYellow

    else -> SettingsTileGrey
  }

internal fun settingsRowDisclosureDescription(
  localizedTitle: String,
  opensRoute: Boolean,
): String = if (opensRoute) nativeString("Open \${row.title}", localizedTitle) else localizedTitle

internal fun gatewaySummary(
  statusText: String,
  isConnected: Boolean,
  gatewayConnectionProblem: GatewayConnectionProblem? = null,
): String {
  if (isConnected) return if (statusText == "Connected (node offline)") gatewayStatusForDisplay(statusText) else nativeString("Online and ready")
  val status = statusText.trim().lowercase()
  return when {
    status.contains("connecting") || status.contains("reconnecting") -> nativeString("Connecting...")
    status.contains("pairing") -> nativeString("Waiting for pairing")
    status.contains("auth") || status.contains("device identity") -> gatewayAuthRecoveryLabel(gatewayConnectionProblem) ?: nativeString("Authentication needed")
    status.contains("fingerprint verification timed out") -> nativeString("TLS timed out")
    status.contains("no tls endpoint") -> nativeString("No TLS endpoint")
    status.contains("certificate") || status.contains("tls") -> nativeString("Certificate review needed")
    else -> nativeString("Not connected")
  }
}

internal fun gatewaySummary(display: GatewayConnectionDisplay): String = gatewaySummary(display.statusText, display.isConnected, display.problem)
