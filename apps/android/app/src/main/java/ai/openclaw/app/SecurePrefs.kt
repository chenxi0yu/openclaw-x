@file:Suppress("DEPRECATION")

package ai.openclaw.app

import ai.openclaw.app.gateway.GatewayBootstrapHandoff
import ai.openclaw.app.gateway.GatewayCustomHeaders
import ai.openclaw.app.gateway.GatewayRegistryStore
import ai.openclaw.app.gateway.GatewayStoreMigration
import ai.openclaw.app.node.parseHexColorArgb
import ai.openclaw.app.ui.design.DEFAULT_APP_TEXT_SCALE
import ai.openclaw.app.ui.design.MAX_APP_TEXT_SCALE
import ai.openclaw.app.ui.design.MIN_APP_TEXT_SCALE
import ai.openclaw.app.update.AppUpdateSource
import ai.openclaw.app.voice.VoiceWakePreferences
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID

data class AppearancePreferenceScope(
  val gatewayStableId: String,
  val profileId: String?,
) {
  init {
    require(gatewayStableId.isNotBlank())
    require(profileId == null || profileId.isNotBlank())
  }
}

@Serializable
private data class PendingAppearancePreference(
  val gatewayStableId: String? = null,
  val profileId: String? = null,
  val key: String,
  val value: String? = null,
)

@Serializable
data class GatewayCredentials(
  val token: String? = null,
  val bootstrapToken: String? = null,
  val password: String? = null,
) {
  internal fun normalized(): GatewayCredentials =
    copy(
      token = token?.trim()?.takeIf { it.isNotEmpty() },
      bootstrapToken = bootstrapToken?.trim()?.takeIf { it.isNotEmpty() },
      password = password?.trim()?.takeIf { it.isNotEmpty() },
    )
}

/** Last successfully loaded agents.list snapshot for one gateway. */
@Serializable
internal data class CachedAgentCatalog(
  val defaultAgentId: String? = null,
  val agents: List<GatewayAgentSummary> = emptyList(),
)

internal val defaultSidebarPageOrder = listOf("settings", "work", "home", "usage", "automation", "skills", "threads")
internal val defaultSidebarVisiblePages = defaultSidebarPageOrder

/** Navigation anchors the sidebar refuses to hide; only ordering is user-owned. */
internal val alwaysVisibleSidebarPages = setOf("settings", "home")

internal fun sanitizeSidebarPageOrder(pageIds: List<String>): List<String> {
  val knownIds = defaultSidebarPageOrder.toSet()
  val supplied =
    pageIds.map(String::trim).filter { it in knownIds }.distinct()
  return supplied + defaultSidebarPageOrder.filterNot(supplied::contains)
}

internal fun sanitizeSidebarVisiblePages(pageIds: List<String>): List<String> {
  val knownIds = defaultSidebarPageOrder.toSet()
  val supplied = pageIds.map(String::trim).filter { it in knownIds }.toSet()
  // An empty persisted set can only come from corrupt or external state and
  // recovers to defaults. Settings and Home are navigation anchors: a persisted
  // set that dropped them (old build, corruption) gets them back here.
  if (supplied.isEmpty()) return defaultSidebarVisiblePages
  return defaultSidebarPageOrder.filter { it in supplied || it in alwaysVisibleSidebarPages }
}

/**
 * Reactive settings facade for Android node preferences and encrypted gateway credentials.
 */
class SecurePrefs(
  context: Context,
  private val securePrefsOverride: SharedPreferences? = null,
) {
  private val gatewayCredentialLock = Any()
  private val gatewayCredentialRevisions = mutableMapOf<String, Long>()

  companion object {
    private const val displayNameKey = "node.displayName"
    private const val locationModeKey = "location.enabledMode"
    private const val plainPrefsName = "openclaw.node"
    private const val securePrefsName = "openclaw.node.secure"
    private const val notificationsForwardingEnabledKey = "notifications.forwarding.enabled"
    private const val defaultNotificationForwardingEnabled = false
    private const val notificationsForwardingModeKey = "notifications.forwarding.mode"
    private const val notificationsForwardingPackagesKey = "notifications.forwarding.packages"
    private const val notificationsForwardingQuietHoursEnabledKey =
      "notifications.forwarding.quietHoursEnabled"
    private const val notificationsForwardingQuietStartKey = "notifications.forwarding.quietStart"
    private const val notificationsForwardingQuietEndKey = "notifications.forwarding.quietEnd"
    private const val notificationsForwardingMaxEventsPerMinuteKey =
      "notifications.forwarding.maxEventsPerMinute"
    private const val notificationsForwardingSessionKeyPrefix = "notifications.forwarding.sessionKey"
    private const val installedAppsSharingEnabledKey = "device.apps.sharing.enabled"
    private const val installedAppsDisclosureConsentVersionKey =
      "device.apps.prominentDisclosure.consentVersion"
    private const val currentInstalledAppsDisclosureConsentVersion = 1
    private const val accessibilityControlEnabledKey = "mobileUi.accessibilityControl.enabled"
    private const val cameraEnabledKey = "camera.enabled"
    private const val preferredCameraFacingKey = "camera.preferredFacing"
    private const val voiceMicEnabledKey = "voice.micEnabled"
    private const val preferredAudioInputDeviceKey = "voice.preferredAudioInputDevice"
    private const val voiceWakeEnabledKey = "voiceWake.enabled"
    private const val voiceWakeWordsKey = "voiceWake.triggerWords"
    private const val appearanceThemeModeKey = "appearance.themeMode"
    private const val appearanceThemeFamilyKey = "appearance.themeFamily"
    private const val appearanceAccentArgbKey = "appearance.accentArgb"
    private const val appearanceTextScaleKey = "appearance.textScale"
    private const val appearanceProcessPreviewLinesKey = "appearance.processPreviewLines"
    private const val hapticsEnabledKey = "appearance.hapticsEnabled"
    private const val appearanceStartupPageKey = "appearance.startupPage"
    private const val appearanceLastShellTabKey = "appearance.lastShellTab"
    private const val appearanceLastSettingsRouteKey = "appearance.lastSettingsRoute"
    private const val appearanceStartupNewChatDraftKey = "appearance.startupNewChatDraftKey"
    private const val chatLiveTalkVisibleKey = "chat.liveTalkVisible"
    private const val chatVoiceInputVisibleKey = "chat.voiceInputVisible"
    private const val composerBarStyleKey = "chat.composerBarStyle"
    private const val appearancePendingPreferencesKey = "appearance.pendingPreferences"
    private const val appearanceLocalOnlyKeysKey = "appearance.localOnlyKeys"
    private const val appearanceSyncMigrationVersionKey = "appearance.syncMigrationVersion"
    private const val currentAppearanceSyncMigrationVersion = 1
    private const val chatModelFavoritesKey = "chat.modelFavorites"
    private const val chatModelRecentsKey = "chat.modelRecents"
    private const val sessionCustomGroupsKey = "sessions.customGroups"
    private const val sessionNewChatCategoryKey = "sessions.newChatCategory"
    private const val sessionCategoryIconsKey = "sessions.categoryIcons"
    private const val sessionCustomGroupsByScopeKey = "sessions.customGroupsByScope"
    private const val sessionNewChatCategoryByScopeKey = "sessions.newChatCategoryByScope"
    private const val sessionCategoryIconsByScopeKey = "sessions.categoryIconsByScope"
    private const val inboxNotificationsKey = "inbox.notifications"
    private const val inboxDismissedIdsKey = "inbox.dismissedIds"
    private const val sessionPinnedKeysPrefix = "sessions.pinned."
    private const val gatewayProfileCachePrefix = "gateway.profile."
    private const val agentCatalogCachePrefix = "agentCatalog."
    private const val cachedAgentAvatarMaxChars = 2 * 1024 * 1024
    private const val sidebarPageOrderKey = "sidebar.pageOrder"
    private const val sidebarVisiblePagesKey = "sidebar.visiblePages"
    private const val sidebarUsageDefaultAddedKey = "sidebar.usageDefaultAdded"
    private const val sidebarAutomationDefaultAddedKey = "sidebar.automationDefaultAdded"
    private const val sidebarCollapsedGroupsByScopeKey = "sidebar.collapsedGroupsByScope"

    // App update settings: which release mirror to query and whether to check on
    // launch. The mirror owns its repository, so there is no user-editable URL.
    private const val appUpdateSourceKey = "appUpdate.source"
    private const val appUpdateAutoCheckKey = "appUpdate.autoCheck"
    private val appearanceSyncKeys = setOf("ui.theme", "ui.themeMode", "ui.accent")
    private const val maxChatModelRecents = 5
    private const val gatewayCustomHeadersKeyPrefix = "gateway.customHeaders."
    private val PROCESS_PREVIEW_LINE_OPTIONS = listOf(4, 6, 8, 10)
    private const val DEFAULT_PROCESS_PREVIEW_LINES = 4
  }

  private val appContext = context.applicationContext
  private val json = Json { ignoreUnknownKeys = true }

  // Non-secret UI/runtime preferences stay readable for migration and backup behavior.
  private val plainPrefs: SharedPreferences =
    appContext.getSharedPreferences(plainPrefsName, Context.MODE_PRIVATE)
  private val hadPlainPrefsBeforeInit = plainPrefs.all.isNotEmpty()

  // Gateway credentials and arbitrary secret strings are isolated behind EncryptedSharedPreferences.
  private val masterKey by lazy {
    MasterKey
      .Builder(appContext)
      .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
      .build()
  }
  private val securePrefs: SharedPreferences by lazy { securePrefsOverride ?: createSecurePrefs(appContext, securePrefsName) }

  private val _instanceId = MutableStateFlow(loadOrCreateInstanceId())
  val instanceId: StateFlow<String> = _instanceId

  // Lazy so plain-preference reads never touch the encrypted store (Robolectric
  // has no AndroidKeyStore); the one-time legacy migration runs before the first
  // gateway-state read, which is the earliest the registry can be observed.
  val gatewayRegistry: GatewayRegistryStore by lazy {
    GatewayStoreMigration(this).run()
    GatewayRegistryStore(this, ::handleActiveGatewayChanged)
  }

  private val _displayName =
    MutableStateFlow(loadOrMigrateDisplayName(context = context))
  val displayName: StateFlow<String> = _displayName

  private val _cameraEnabled = MutableStateFlow(loadCameraEnabled())
  val cameraEnabled: StateFlow<Boolean> = _cameraEnabled

  private val _locationMode = MutableStateFlow(loadLocationMode())
  val locationMode: StateFlow<LocationMode> = _locationMode

  private val _locationPreciseEnabled =
    MutableStateFlow(plainPrefs.getBoolean("location.preciseEnabled", true))
  val locationPreciseEnabled: StateFlow<Boolean> = _locationPreciseEnabled

  private val _preventSleep = MutableStateFlow(plainPrefs.getBoolean("screen.preventSleep", true))
  val preventSleep: StateFlow<Boolean> = _preventSleep

  private val _manualEnabled =
    MutableStateFlow(plainPrefs.getBoolean("gateway.manual.enabled", false))
  val manualEnabled: StateFlow<Boolean> = _manualEnabled

  private val _manualHost =
    MutableStateFlow(plainPrefs.getString("gateway.manual.host", "") ?: "")
  val manualHost: StateFlow<String> = _manualHost

  private val _manualPort =
    MutableStateFlow(plainPrefs.getInt("gateway.manual.port", 18789))
  val manualPort: StateFlow<Int> = _manualPort

  private val _manualTls =
    MutableStateFlow(plainPrefs.getBoolean("gateway.manual.tls", true))
  val manualTls: StateFlow<Boolean> = _manualTls

  private val _onboardingCompleted =
    MutableStateFlow(plainPrefs.getBoolean("onboarding.completed", false))
  val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted

  private val _lastDiscoveredStableId =
    MutableStateFlow(
      plainPrefs.getString("gateway.lastDiscoveredStableID", "") ?: "",
    )
  val lastDiscoveredStableId: StateFlow<String> = _lastDiscoveredStableId

  private val _installedAppsSharingEnabled =
    MutableStateFlow(loadInstalledAppsSharingEnabled())
  val installedAppsSharingEnabled: StateFlow<Boolean> = _installedAppsSharingEnabled

  private val _accessibilityControlEnabled =
    MutableStateFlow(plainPrefs.getBoolean(accessibilityControlEnabledKey, false))
  val accessibilityControlEnabled: StateFlow<Boolean> = _accessibilityControlEnabled

  private val _notificationForwardingEnabled =
    MutableStateFlow(plainPrefs.getBoolean(notificationsForwardingEnabledKey, defaultNotificationForwardingEnabled))
  val notificationForwardingEnabled: StateFlow<Boolean> = _notificationForwardingEnabled

  private val _notificationForwardingMode =
    MutableStateFlow(
      NotificationPackageFilterMode.fromRawValue(
        plainPrefs.getString(notificationsForwardingModeKey, null),
      ),
    )
  val notificationForwardingMode: StateFlow<NotificationPackageFilterMode> = _notificationForwardingMode

  private val _notificationForwardingPackages = MutableStateFlow(loadNotificationForwardingPackages())
  val notificationForwardingPackages: StateFlow<Set<String>> = _notificationForwardingPackages

  private val storedQuietStart =
    normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietStartKey, "22:00").orEmpty())
      ?: "22:00"
  private val storedQuietEnd =
    normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietEndKey, "07:00").orEmpty())
      ?: "07:00"
  private val storedQuietHoursEnabled =
    plainPrefs.getBoolean(notificationsForwardingQuietHoursEnabledKey, false) &&
      normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietStartKey, "22:00").orEmpty()) != null &&
      normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietEndKey, "07:00").orEmpty()) != null

  private val _notificationForwardingQuietHoursEnabled =
    MutableStateFlow(storedQuietHoursEnabled)
  val notificationForwardingQuietHoursEnabled: StateFlow<Boolean> = _notificationForwardingQuietHoursEnabled

  private val _notificationForwardingQuietStart = MutableStateFlow(storedQuietStart)
  val notificationForwardingQuietStart: StateFlow<String> = _notificationForwardingQuietStart

  private val _notificationForwardingQuietEnd = MutableStateFlow(storedQuietEnd)
  val notificationForwardingQuietEnd: StateFlow<String> = _notificationForwardingQuietEnd

  private val _notificationForwardingMaxEventsPerMinute =
    MutableStateFlow(plainPrefs.getInt(notificationsForwardingMaxEventsPerMinuteKey, 20).coerceAtLeast(1))
  val notificationForwardingMaxEventsPerMinute: StateFlow<Int> = _notificationForwardingMaxEventsPerMinute

  private val _notificationForwardingSessionKey by lazy {
    MutableStateFlow(loadNotificationForwardingSessionKey(gatewayRegistry.activeStableId.value))
  }
  val notificationForwardingSessionKey: StateFlow<String?> get() = _notificationForwardingSessionKey

  private val _voiceMicEnabled = MutableStateFlow(plainPrefs.getBoolean(voiceMicEnabledKey, false))
  val voiceMicEnabled: StateFlow<Boolean> = _voiceMicEnabled

  private val _voiceWakeEnabled = MutableStateFlow(plainPrefs.getBoolean(voiceWakeEnabledKey, false))
  val voiceWakeEnabled: StateFlow<Boolean> = _voiceWakeEnabled

  private val _voiceWakeWords = MutableStateFlow(loadVoiceWakeWords())
  val voiceWakeWords: StateFlow<List<String>> = _voiceWakeWords

  private val _speakerEnabled = MutableStateFlow(plainPrefs.getBoolean("voice.speakerEnabled", true))
  val speakerEnabled: StateFlow<Boolean> = _speakerEnabled

  private val _preferredCameraFacing =
    MutableStateFlow(plainPrefs.getString(preferredCameraFacingKey, null).takeIf { it == "back" } ?: "front")
  val preferredCameraFacing: StateFlow<String> = _preferredCameraFacing

  private val _preferredAudioInputDevice =
    MutableStateFlow(plainPrefs.getString(preferredAudioInputDeviceKey, null)?.takeIf(String::isNotBlank))
  val preferredAudioInputDevice: StateFlow<String?> = _preferredAudioInputDevice

  private val _appearanceThemeMode =
    MutableStateFlow(AppearanceThemeMode.fromRawValue(plainPrefs.getString(appearanceThemeModeKey, null)))
  val appearanceThemeMode: StateFlow<AppearanceThemeMode> = _appearanceThemeMode

  private val _appearanceThemeFamily =
    MutableStateFlow(AppearanceThemeFamily.fromRawValue(plainPrefs.getString(appearanceThemeFamilyKey, null)))
  val appearanceThemeFamily: StateFlow<AppearanceThemeFamily> = _appearanceThemeFamily

  private val _appearanceAccentArgb = MutableStateFlow(plainPrefs.takeIf { it.contains(appearanceAccentArgbKey) }?.getLong(appearanceAccentArgbKey, 0L))
  val appearanceAccentArgb: StateFlow<Long?> = _appearanceAccentArgb

  // Text scale is a per-device readability setting, deliberately kept out of
  // appearanceSyncKeys so one phone's zoom never follows the account to a tablet.
  private val _appearanceTextScale =
    MutableStateFlow(loadAppearanceTextScale())
  val appearanceTextScale: StateFlow<Float> = _appearanceTextScale

  private val _appearanceProcessPreviewLines =
    MutableStateFlow(loadAppearanceProcessPreviewLines())
  val appearanceProcessPreviewLines: StateFlow<Int> = _appearanceProcessPreviewLines

  // Haptics are a device feel, not an account preference: like text scale it stays
  // local so a phone that buzzes never makes a tablet buzz.
  private val _hapticsEnabled = MutableStateFlow(plainPrefs.getBoolean(hapticsEnabledKey, true))
  val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled

  private fun loadAppearanceTextScale(): Float {
    val raw = plainPrefs.getFloat(appearanceTextScaleKey, DEFAULT_APP_TEXT_SCALE)
    if (!raw.isFinite()) return DEFAULT_APP_TEXT_SCALE
    return raw.coerceIn(MIN_APP_TEXT_SCALE, MAX_APP_TEXT_SCALE)
  }

  fun setAppearanceTextScale(value: Float) {
    val clamped = if (value.isFinite()) value.coerceIn(MIN_APP_TEXT_SCALE, MAX_APP_TEXT_SCALE) else DEFAULT_APP_TEXT_SCALE
    plainPrefs.edit { putFloat(appearanceTextScaleKey, clamped) }
    _appearanceTextScale.value = clamped
  }

  private fun loadAppearanceProcessPreviewLines(): Int {
    return PROCESS_PREVIEW_LINE_OPTIONS
      .firstOrNull { it == plainPrefs.getInt(appearanceProcessPreviewLinesKey, DEFAULT_PROCESS_PREVIEW_LINES) }
      ?: DEFAULT_PROCESS_PREVIEW_LINES
  }

  fun setAppearanceProcessPreviewLines(value: Int) {
    val normalized =
      PROCESS_PREVIEW_LINE_OPTIONS.firstOrNull { it == value } ?: DEFAULT_PROCESS_PREVIEW_LINES
    plainPrefs.edit { putInt(appearanceProcessPreviewLinesKey, normalized) }
    _appearanceProcessPreviewLines.value = normalized
  }

  fun setHapticsEnabled(enabled: Boolean) {
    plainPrefs.edit { putBoolean(hapticsEnabledKey, enabled) }
    _hapticsEnabled.value = enabled
  }

  private val _appearanceStartupPage =
    MutableStateFlow(AppearanceStartupPage.fromRawValue(plainPrefs.getString(appearanceStartupPageKey, null)))
  val appearanceStartupPage: StateFlow<AppearanceStartupPage> = _appearanceStartupPage

  fun setAppearanceStartupPage(page: AppearanceStartupPage) {
    plainPrefs.edit { putString(appearanceStartupPageKey, page.rawValue) }
    _appearanceStartupPage.value = page
  }

  /**
   * Key of the empty gateway draft an older build created for the "新对话" startup
   * preference. Startup drafts are now purely local; the persisted key only exists
   * so one launch can delete that leftover empty session from the gateway.
   */
  val startupNewChatDraftKey: String?
    get() = plainPrefs.getString(appearanceStartupNewChatDraftKey, null)?.takeIf(String::isNotBlank)

  fun clearStartupNewChatDraftKey() {
    plainPrefs.edit { remove(appearanceStartupNewChatDraftKey) }
  }

  val lastShellTab: String
    get() = plainPrefs.getString(appearanceLastShellTabKey, null).orEmpty()

  val lastShellSettingsRoute: String
    get() = plainPrefs.getString(appearanceLastSettingsRouteKey, null).orEmpty()

  /** Records the visible shell page so "last closed" can reopen it after a cold start. */
  fun rememberShellLocation(
    tab: String,
    settingsRoute: String,
  ) {
    if (lastShellTab == tab && lastShellSettingsRoute == settingsRoute) return
    plainPrefs.edit {
      putString(appearanceLastShellTabKey, tab)
      putString(appearanceLastSettingsRouteKey, settingsRoute)
    }
  }

  // Composer visibility is a device preference, not gateway state: a phone that
  // hides the live-talk button should not hide it on a tablet.
  private val _chatLiveTalkVisible = MutableStateFlow(plainPrefs.getBoolean(chatLiveTalkVisibleKey, false))
  val chatLiveTalkVisible: StateFlow<Boolean> = _chatLiveTalkVisible

  private val _chatVoiceInputVisible = MutableStateFlow(plainPrefs.getBoolean(chatVoiceInputVisibleKey, true))
  val chatVoiceInputVisible: StateFlow<Boolean> = _chatVoiceInputVisible

  fun setChatLiveTalkVisible(enabled: Boolean) {
    plainPrefs.edit { putBoolean(chatLiveTalkVisibleKey, enabled) }
    _chatLiveTalkVisible.value = enabled
  }

  fun setChatVoiceInputVisible(enabled: Boolean) {
    plainPrefs.edit { putBoolean(chatVoiceInputVisibleKey, enabled) }
    _chatVoiceInputVisible.value = enabled
  }

  // The input bar style is a device feel, so it stays local like the composer
  // visibility switches instead of following the account to another device.
  private val _composerBarStyle =
    MutableStateFlow(ComposerBarStyle.fromRawValue(plainPrefs.getString(composerBarStyleKey, null)))
  val composerBarStyle: StateFlow<ComposerBarStyle> = _composerBarStyle

  fun setComposerBarStyle(style: ComposerBarStyle) {
    plainPrefs.edit { putString(composerBarStyleKey, style.rawValue) }
    _composerBarStyle.value = style
  }

  // Update checks run against public release APIs, never the gateway, so these stay
  // plain prefs: nothing here is secret and they must survive cold starts.
  private val _appUpdateSource =
    MutableStateFlow(AppUpdateSource.fromStorage(plainPrefs.getString(appUpdateSourceKey, null)))
  internal val appUpdateSource: StateFlow<AppUpdateSource> = _appUpdateSource

  private val _appUpdateAutoCheck = MutableStateFlow(plainPrefs.getBoolean(appUpdateAutoCheckKey, true))
  val appUpdateAutoCheck: StateFlow<Boolean> = _appUpdateAutoCheck

  internal fun setAppUpdateSource(source: AppUpdateSource) {
    plainPrefs.edit { putString(appUpdateSourceKey, source.name) }
    _appUpdateSource.value = source
  }

  fun setAppUpdateAutoCheck(enabled: Boolean) {
    plainPrefs.edit { putBoolean(appUpdateAutoCheckKey, enabled) }
    _appUpdateAutoCheck.value = enabled
  }

  private var pendingAppearancePreferences: List<PendingAppearancePreference> = loadPendingAppearancePreferences()
  private var localOnlyAppearancePreferenceKeys: Set<String> = loadLocalOnlyAppearancePreferenceKeys()
  private val appearancePreferenceRevisions = appearanceSyncKeys.associateWith { 0L }.toMutableMap()

  init {
    migrateAppearancePreferenceSyncState()
  }

  private val _modelFavorites = MutableStateFlow(loadChatModelRefs(chatModelFavoritesKey))
  val modelFavorites: StateFlow<List<String>> = _modelFavorites

  private val _modelRecents = MutableStateFlow(loadChatModelRefs(chatModelRecentsKey))
  val modelRecents: StateFlow<List<String>> = _modelRecents

  // Session groups belong to one agent on one gateway. The Gateway catalog is
  // shared by every agent, so names, glyphs and the New chat default are kept per
  // scope here and another agent's groups never reach this agent's sections,
  // pickers or drafts. Membership itself still lives on each session's category.
  private val _sessionCustomGroupsByScope = MutableStateFlow(loadScopedGroupNames())
  val sessionCustomGroupsByScope: StateFlow<Map<String, List<String>>> = _sessionCustomGroupsByScope

  private val _newChatCategoryByScope = MutableStateFlow(loadScopedNewChatCategories())
  val newChatCategoryByScope: StateFlow<Map<String, String>> = _newChatCategoryByScope

  private val _categoryIconsByScope = MutableStateFlow(loadScopedCategoryIcons())
  val categoryIconsByScope: StateFlow<Map<String, Map<String, String>>> = _categoryIconsByScope

  fun setSessionCustomGroups(
    scope: String,
    groups: List<String>,
  ) {
    val key = scope.trim().takeIf(String::isNotEmpty) ?: return
    val sanitized = groups.map(String::trim).filter { it.isNotEmpty() }.distinct()
    val current = _sessionCustomGroupsByScope.value
    val next = if (sanitized.isEmpty()) current - key else current + (key to sanitized)
    if (next == current) return
    persistScopedGroupNames(next)
    _sessionCustomGroupsByScope.value = next
  }

  /** Last category picked on the New chat page, remembered for this agent only. */
  fun setNewChatCategory(
    scope: String,
    value: String,
  ) {
    val key = scope.trim().takeIf(String::isNotEmpty) ?: return
    val trimmed = value.trim()
    val current = _newChatCategoryByScope.value
    val next = if (trimmed.isEmpty()) current - key else current + (key to trimmed)
    if (next == current) return
    persistScopedNewChatCategories(next)
    _newChatCategoryByScope.value = next
  }

  // Category glyphs are presentation-only, so they stay device-local keyed by
  // the group name within one scope; nothing about them is sent over the protocol.
  fun setCategoryIcon(
    scope: String,
    category: String,
    iconKey: String?,
  ) {
    val key = scope.trim().takeIf(String::isNotEmpty) ?: return
    val name = category.trim()
    if (name.isEmpty()) return
    val current = _categoryIconsByScope.value
    val scoped = current[key].orEmpty()
    val glyph = iconKey?.trim().orEmpty()
    val nextScoped = if (glyph.isEmpty()) scoped - name else scoped + (name to glyph)
    val next = if (nextScoped.isEmpty()) current - key else current + (key to nextScoped)
    if (next == current) return
    persistScopedCategoryIcons(next)
    _categoryIconsByScope.value = next
  }

  /** Renames carry the chosen glyph along; the group name is the only key. */
  fun renameCategoryIcon(
    scope: String,
    from: String,
    to: String,
  ) {
    val key = scope.trim().takeIf(String::isNotEmpty) ?: return
    val fromName = from.trim()
    val toName = to.trim()
    if (fromName.isEmpty() || toName.isEmpty() || fromName == toName) return
    val current = _categoryIconsByScope.value
    val scoped = current[key] ?: return
    val iconKey = scoped[fromName] ?: return
    val next = current + (key to ((scoped - fromName) + (toName to iconKey)))
    persistScopedCategoryIcons(next)
    _categoryIconsByScope.value = next
  }

  fun removeCategoryIcon(
    scope: String,
    category: String,
  ) {
    val key = scope.trim().takeIf(String::isNotEmpty) ?: return
    val name = category.trim()
    if (name.isEmpty()) return
    val current = _categoryIconsByScope.value
    val scoped = current[key] ?: return
    if (name !in scoped) return
    val nextScoped = scoped - name
    val next = if (nextScoped.isEmpty()) current - key else current + (key to nextScoped)
    persistScopedCategoryIcons(next)
    _categoryIconsByScope.value = next
  }

  /**
   * The pre-scope lists were device-wide. The first agent that resolves a scope
   * inherits them once so nothing the user created disappears; every other agent
   * starts with its own sessions' categories only.
   */
  fun adoptLegacySessionGroupScope(scope: String) {
    val key = scope.trim().takeIf(String::isNotEmpty) ?: return
    val legacyGroups = loadChatModelRefs(sessionCustomGroupsKey)
    val legacyIcons = loadCategoryIcons()
    val legacyCategory = plainPrefs.getString(sessionNewChatCategoryKey, "").orEmpty().trim()
    if (legacyGroups.isEmpty() && legacyIcons.isEmpty() && legacyCategory.isEmpty()) return
    if (legacyGroups.isNotEmpty() && key !in _sessionCustomGroupsByScope.value) {
      setSessionCustomGroups(key, legacyGroups)
    }
    if (legacyIcons.isNotEmpty() && key !in _categoryIconsByScope.value) {
      val next = _categoryIconsByScope.value + (key to legacyIcons)
      persistScopedCategoryIcons(next)
      _categoryIconsByScope.value = next
    }
    if (legacyCategory.isNotEmpty() && key !in _newChatCategoryByScope.value) {
      setNewChatCategory(key, legacyCategory)
    }
    plainPrefs.edit {
      remove(sessionCustomGroupsKey)
      remove(sessionCategoryIconsKey)
      remove(sessionNewChatCategoryKey)
    }
  }

  // Gateway attention events kept as the Inbox ledger; see InboxNotificationRecorder.
  private val _inboxNotifications = MutableStateFlow(loadInboxNotifications())
  val inboxNotifications: StateFlow<List<InboxNotification>> = _inboxNotifications

  // Deleted ids stay tombstoned so catch-up cannot resurrect a swiped notification.
  private val _inboxDismissedIds = MutableStateFlow(loadInboxDismissedIds())

  /** Returns true when the id was new; already-seen ids are dropped silently. */
  fun recordInboxNotification(notification: InboxNotification): Boolean {
    if (notification.id in _inboxDismissedIds.value) return false
    val current = _inboxNotifications.value
    val next = mergeInboxNotifications(current, notification)
    if (next == current) return false
    persistInboxNotifications(next)
    _inboxNotifications.value = next
    return true
  }

  fun markInboxNotificationsRead() {
    val current = _inboxNotifications.value
    val next = markInboxNotificationsRead(current)
    if (next == current) return
    persistInboxNotifications(next)
    _inboxNotifications.value = next
  }

  fun dismissInboxNotification(id: String) {
    val key = id.trim()
    if (key.isEmpty()) return
    val current = _inboxNotifications.value
    val next = current.filterNot { it.id == key }
    if (next.size != current.size) {
      persistInboxNotifications(next)
      _inboxNotifications.value = next
    }
    val dismissed = _inboxDismissedIds.value
    if (key in dismissed) return
    val bounded = (dismissed + key).takeLast(200)
    persistInboxDismissedIds(bounded)
    _inboxDismissedIds.value = bounded
  }

  private val _sidebarPageOrder = MutableStateFlow(loadSidebarPageOrder())
  val sidebarPageOrder: StateFlow<List<String>> = _sidebarPageOrder

  private val _sidebarVisiblePages = MutableStateFlow(loadSidebarVisiblePages())
  val sidebarVisiblePages: StateFlow<List<String>> = _sidebarVisiblePages

  // Collapsed session-group headers belong to the same (gateway, agent) scope as
  // the per-agent group names; a killed process must not reopen them.
  private val _sidebarCollapsedGroupsByScope = MutableStateFlow(loadScopedCollapsedGroups())
  val sidebarCollapsedGroupsByScope: StateFlow<Map<String, List<String>>> = _sidebarCollapsedGroupsByScope

  fun setLastDiscoveredStableId(value: String) {
    val trimmed = value.trim()
    plainPrefs.edit { putString("gateway.lastDiscoveredStableID", trimmed) }
    _lastDiscoveredStableId.value = trimmed
  }

  /**
   * Last chat agent the user picked, keyed per gateway so reconnecting to a
   * different gateway never resurrects an agent id that does not exist there.
   * Plain prefs (not secure): the id is not a secret, it just has to survive
   * a cold start.
   */
  fun getLastChatAgentId(stableId: String?): String? =
    stableId
      ?.let { plainPrefs.getString("chat.lastAgentId.$it", null) }
      ?.trim()
      ?.takeIf { it.isNotEmpty() }

  fun setLastChatAgentId(
    stableId: String?,
    agentId: String,
  ) {
    val key = stableId ?: return
    val trimmed = agentId.trim()
    if (trimmed.isEmpty()) return
    plainPrefs.edit { putString("chat.lastAgentId.$key", trimmed) }
  }

  fun setDisplayName(value: String) {
    val trimmed = value.trim()
    plainPrefs.edit { putString(displayNameKey, trimmed) }
    _displayName.value = trimmed
  }

  fun setCameraEnabled(value: Boolean) {
    plainPrefs.edit { putBoolean(cameraEnabledKey, value) }
    _cameraEnabled.value = value
  }

  fun setLocationMode(mode: LocationMode) {
    plainPrefs.edit { putString(locationModeKey, mode.rawValue) }
    _locationMode.value = mode
  }

  fun setLocationPreciseEnabled(value: Boolean) {
    plainPrefs.edit { putBoolean("location.preciseEnabled", value) }
    _locationPreciseEnabled.value = value
  }

  fun setPreventSleep(value: Boolean) {
    plainPrefs.edit { putBoolean("screen.preventSleep", value) }
    _preventSleep.value = value
  }

  fun setManualEnabled(value: Boolean) {
    plainPrefs.edit { putBoolean("gateway.manual.enabled", value) }
    _manualEnabled.value = value
  }

  fun setManualHost(value: String) {
    val trimmed = value.trim()
    plainPrefs.edit { putString("gateway.manual.host", trimmed) }
    _manualHost.value = trimmed
  }

  fun setManualPort(value: Int) {
    plainPrefs.edit { putInt("gateway.manual.port", value) }
    _manualPort.value = value
  }

  fun setManualTls(value: Boolean) {
    plainPrefs.edit { putBoolean("gateway.manual.tls", value) }
    _manualTls.value = value
  }

  fun setOnboardingCompleted(value: Boolean) {
    plainPrefs.edit { putBoolean("onboarding.completed", value) }
    _onboardingCompleted.value = value
  }

  fun grantInstalledAppsDisclosureConsent() {
    plainPrefs.edit {
      putBoolean(installedAppsSharingEnabledKey, true)
      putInt(installedAppsDisclosureConsentVersionKey, currentInstalledAppsDisclosureConsentVersion)
    }
    _installedAppsSharingEnabled.value = true
  }

  fun revokeInstalledAppsDisclosureConsent() {
    plainPrefs.edit {
      putBoolean(installedAppsSharingEnabledKey, false)
      remove(installedAppsDisclosureConsentVersionKey)
    }
    _installedAppsSharingEnabled.value = false
  }

  fun setAccessibilityControlEnabled(value: Boolean) {
    plainPrefs.edit { putBoolean(accessibilityControlEnabledKey, value) }
    _accessibilityControlEnabled.value = value
  }

  private fun loadInstalledAppsSharingEnabled(): Boolean {
    val enabled = plainPrefs.getBoolean(installedAppsSharingEnabledKey, false)
    val consentVersion = plainPrefs.getInt(installedAppsDisclosureConsentVersionKey, 0)
    if (enabled && consentVersion == currentInstalledAppsDisclosureConsentVersion) return true

    // A shipped opt-in without this disclosure version cannot authorize package-inventory access.
    // Canonicalize both keys so every later enable starts with fresh affirmative consent.
    if (enabled || consentVersion != 0) {
      plainPrefs.edit {
        putBoolean(installedAppsSharingEnabledKey, false)
        remove(installedAppsDisclosureConsentVersionKey)
      }
    }
    return false
  }

  internal fun getNotificationForwardingPolicy(appPackageName: String): NotificationForwardingPolicy {
    val modeRaw = plainPrefs.getString(notificationsForwardingModeKey, null)
    val mode = NotificationPackageFilterMode.fromRawValue(modeRaw)

    val configuredPackages = loadNotificationForwardingPackages()
    val normalizedAppPackage = appPackageName.trim()
    // Always block OpenClaw's own notifications in blocklist mode to prevent forwarding loops.
    val defaultBlockedPackages =
      if (normalizedAppPackage.isNotEmpty()) setOf(normalizedAppPackage) else emptySet()

    val packages =
      when (mode) {
        NotificationPackageFilterMode.Allowlist -> configuredPackages
        NotificationPackageFilterMode.Blocklist -> configuredPackages + defaultBlockedPackages
      }

    val maxEvents = plainPrefs.getInt(notificationsForwardingMaxEventsPerMinuteKey, 20)
    val quietStart =
      normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietStartKey, "22:00").orEmpty())
        ?: "22:00"
    val quietEnd =
      normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietEndKey, "07:00").orEmpty())
        ?: "07:00"
    // NotificationListenerService owns a separate SecurePrefs facade, so resolve the persisted
    // pointer per event rather than trusting that facade's process-local registry flow.
    val sessionKey = loadNotificationForwardingSessionKey(gatewayRegistry.storedActiveStableId())

    val quietHoursEnabled =
      plainPrefs.getBoolean(notificationsForwardingQuietHoursEnabledKey, false) &&
        normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietStartKey, "22:00").orEmpty()) != null &&
        normalizeLocalHourMinute(plainPrefs.getString(notificationsForwardingQuietEndKey, "07:00").orEmpty()) != null

    return NotificationForwardingPolicy(
      enabled = plainPrefs.getBoolean(notificationsForwardingEnabledKey, defaultNotificationForwardingEnabled),
      mode = mode,
      packages = packages,
      quietHoursEnabled = quietHoursEnabled,
      quietStart = quietStart,
      quietEnd = quietEnd,
      maxEventsPerMinute = maxEvents.coerceAtLeast(1),
      sessionKey = sessionKey,
      selfPackageName = normalizedAppPackage,
    )
  }

  internal fun setNotificationForwardingEnabled(value: Boolean) {
    plainPrefs.edit { putBoolean(notificationsForwardingEnabledKey, value) }
    _notificationForwardingEnabled.value = value
  }

  internal fun setNotificationForwardingMode(mode: NotificationPackageFilterMode) {
    plainPrefs.edit { putString(notificationsForwardingModeKey, mode.rawValue) }
    _notificationForwardingMode.value = mode
  }

  internal fun setNotificationForwardingPackages(packages: List<String>) {
    val sanitized =
      packages
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
        .toList()
        .sorted()
    // Persist deterministic JSON so settings diffs and state restoration are stable.
    val encoded = JsonArray(sanitized.map { JsonPrimitive(it) }).toString()
    plainPrefs.edit { putString(notificationsForwardingPackagesKey, encoded) }
    _notificationForwardingPackages.value = sanitized.toSet()
  }

  internal fun setNotificationForwardingQuietHours(
    enabled: Boolean,
    start: String,
    end: String,
  ): Boolean {
    if (!enabled) {
      plainPrefs.edit { putBoolean(notificationsForwardingQuietHoursEnabledKey, false) }
      _notificationForwardingQuietHoursEnabled.value = false
      return true
    }
    val normalizedStart = normalizeLocalHourMinute(start) ?: return false
    val normalizedEnd = normalizeLocalHourMinute(end) ?: return false
    plainPrefs.edit {
      putBoolean(notificationsForwardingQuietHoursEnabledKey, enabled)
      putString(notificationsForwardingQuietStartKey, normalizedStart)
      putString(notificationsForwardingQuietEndKey, normalizedEnd)
    }
    _notificationForwardingQuietHoursEnabled.value = enabled
    _notificationForwardingQuietStart.value = normalizedStart
    _notificationForwardingQuietEnd.value = normalizedEnd
    return true
  }

  internal fun setNotificationForwardingMaxEventsPerMinute(value: Int) {
    val normalized = value.coerceAtLeast(1)
    plainPrefs.edit {
      putInt(notificationsForwardingMaxEventsPerMinuteKey, normalized)
    }
    _notificationForwardingMaxEventsPerMinute.value = normalized
  }

  internal fun setNotificationForwardingSessionKey(value: String?) {
    val stableId = gatewayRegistry.activeStableId.value ?: return
    val normalized = value?.trim()?.takeIf { it.isNotEmpty() }
    plainPrefs.edit {
      putString(notificationForwardingSessionKeyKey(stableId), normalized.orEmpty())
    }
    _notificationForwardingSessionKey.value = normalized
  }

  fun loadGatewayCredentials(stableId: String): GatewayCredentials {
    // The lazy migration can write credentials; initialize it before taking the
    // credential lock so concurrent first access cannot invert those locks.
    gatewayRegistry
    return synchronized(gatewayCredentialLock) {
      val raw = securePrefs.getString(gatewayCredentialsKey(stableId), null) ?: return GatewayCredentials()
      return runCatching { json.decodeFromString<GatewayCredentials>(raw).normalized() }.getOrDefault(GatewayCredentials())
    }
  }

  fun saveGatewayCredentials(
    stableId: String,
    credentials: GatewayCredentials,
  ) {
    synchronized(gatewayCredentialLock) {
      val key = gatewayCredentialsKey(stableId)
      gatewayCredentialRevisions[key] = (gatewayCredentialRevisions[key] ?: 0L) + 1L
      securePrefs.edit { putString(key, json.encodeToString(credentials.normalized())) }
    }
  }

  fun saveGatewayCredentials(
    stableId: String,
    token: String? = null,
    bootstrapToken: String? = null,
    password: String? = null,
  ) {
    saveGatewayCredentials(stableId, GatewayCredentials(token, bootstrapToken, password))
  }

  fun clearGatewayCredentials(stableId: String) {
    synchronized(gatewayCredentialLock) {
      val key = gatewayCredentialsKey(stableId)
      gatewayCredentialRevisions[key] = (gatewayCredentialRevisions[key] ?: 0L) + 1L
      securePrefs.edit { remove(key) }
    }
  }

  internal fun prepareGatewayBootstrapHandoff(
    stableId: String,
    bootstrapToken: String,
    allowStoredTokenRecovery: Boolean,
  ): GatewayBootstrapHandoff {
    gatewayRegistry
    return synchronized(gatewayCredentialLock) {
      val key = gatewayCredentialsKey(stableId)
      val revision = gatewayCredentialRevisions[key]
      val credentials = loadGatewayCredentials(stableId)
      GatewayBootstrapHandoff(allowStoredTokenRecovery) {
        synchronized(gatewayCredentialLock) {
          when {
            gatewayCredentialRevisions[key] != revision -> false
            credentials.bootstrapToken == null -> true
            credentials.bootstrapToken != bootstrapToken.trim() -> false
            else -> commitSecureStrings(mapOf(key to json.encodeToString(credentials.copy(bootstrapToken = null))))
          }
        }
      }
    }
  }

  /**
   * Custom proxy headers are per-gateway credentials (Cloudflare Access-style service tokens).
   * They live in the encrypted store like the other gateway secrets and are read at connect
   * time; never log their values.
   */
  fun loadGatewayCustomHeaders(stableId: String): Map<String, String> {
    val raw = securePrefs.getString(gatewayCustomHeadersKey(stableId), null) ?: return emptyMap()
    val stored =
      runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrElse { return emptyMap() }
    return GatewayCustomHeaders.sanitized(stored)
  }

  fun saveGatewayCustomHeaders(
    stableId: String,
    headers: Map<String, String>,
  ) {
    val key = gatewayCustomHeadersKey(stableId)
    val sanitized = GatewayCustomHeaders.sanitized(headers)
    if (sanitized.isEmpty()) {
      securePrefs.edit { remove(key) }
      return
    }
    securePrefs.edit { putString(key, json.encodeToString(sanitized)) }
  }

  /** Forgets one gateway's proxy credentials; forgetting a gateway is the removal boundary. */
  fun clearGatewayCustomHeaders(stableId: String) {
    securePrefs.edit { remove(gatewayCustomHeadersKey(stableId)) }
  }

  private fun gatewayCustomHeadersKey(stableId: String) = "$gatewayCustomHeadersKeyPrefix${stableId.trim()}"

  /** Loads the pinned gateway TLS fingerprint for a discovered/manual stable endpoint id. */
  fun loadGatewayTlsFingerprint(stableId: String): String? {
    val key = "gateway.tls.$stableId"
    return plainPrefs.getString(key, null)?.trim()?.takeIf { it.isNotEmpty() }
  }

  /** Persists the gateway TLS fingerprint captured through TOFU or explicit trust. */
  fun saveGatewayTlsFingerprint(
    stableId: String,
    fingerprint: String,
  ) {
    val key = "gateway.tls.$stableId"
    plainPrefs.edit { putString(key, fingerprint.trim()) }
  }

  fun clearGatewayTlsFingerprint(stableId: String) {
    plainPrefs.edit { remove("gateway.tls.$stableId") }
  }

  fun clearNotificationForwardingSessionKey(stableId: String) {
    plainPrefs.edit { remove(notificationForwardingSessionKeyKey(stableId)) }
    if (gatewayRegistry.activeStableId.value == stableId) {
      _notificationForwardingSessionKey.value = null
    }
  }

  fun getString(key: String): String? = securePrefs.getString(key, null)

  fun putString(
    key: String,
    value: String,
  ) {
    securePrefs.edit { putString(key, value) }
  }

  // KTX edit(commit = true) discards commit's Boolean; the identity migration fails closed on it.
  @Suppress("UseKtx")
  internal fun putStringSynchronously(
    key: String,
    value: String,
  ): Boolean = securePrefs.edit().putString(key, value).commit()

  internal fun commitSecureStrings(values: Map<String, String>): Boolean =
    synchronized(securePrefs) {
      val previous = values.keys.associateWith { securePrefs.getString(it, null) }
      val editor = securePrefs.edit()
      values.forEach { (key, value) -> editor.putString(key, value) }
      val committed = runCatching { editor.commit() }.getOrDefault(false)
      if (!committed) {
        // commit(false) can still publish its changes in memory. Keep failed handoffs
        // from looking complete to a later reconnect in this process.
        securePrefs.edit {
          previous.forEach { (key, value) -> if (value == null) remove(key) else putString(key, value) }
        }
      }
      return committed
    }

  fun remove(key: String) {
    securePrefs.edit { remove(key) }
  }

  internal fun containsSecureKey(key: String): Boolean = securePrefs.contains(key)

  internal fun secureKeys(): Set<String> = securePrefs.all.keys

  internal fun removeSecureKeys(keys: List<String>) {
    securePrefs.edit { keys.forEach { remove(it) } }
  }

  internal fun moveSecureString(
    sourceKey: String,
    destinationKey: String?,
  ) {
    val value = securePrefs.getString(sourceKey, null)
    securePrefs.edit {
      if (destinationKey != null && value != null) putString(destinationKey, value)
      remove(sourceKey)
    }
  }

  internal fun getPlainString(key: String): String? = plainPrefs.getString(key, null)

  internal fun getPlainBoolean(
    key: String,
    defaultValue: Boolean,
  ): Boolean = plainPrefs.getBoolean(key, defaultValue)

  internal fun getPlainInt(
    key: String,
    defaultValue: Int,
  ): Int = plainPrefs.getInt(key, defaultValue)

  internal fun movePlainString(
    sourceKey: String,
    destinationKey: String?,
  ) {
    val value = plainPrefs.getString(sourceKey, null)?.trim()?.takeIf { it.isNotEmpty() }
    plainPrefs.edit(commit = true) {
      if (destinationKey != null && value != null) putString(destinationKey, value)
      remove(sourceKey)
    }
  }

  private fun gatewayCredentialsKey(stableId: String): String {
    val normalized = stableId.trim()
    require(normalized.isNotEmpty()) { "Gateway stable id cannot be empty" }
    return "gateway.credentials.$normalized"
  }

  private fun notificationForwardingSessionKeyKey(stableId: String): String = "$notificationsForwardingSessionKeyPrefix.$stableId"

  private fun loadNotificationForwardingSessionKey(stableId: String?): String? =
    stableId
      ?.let(::notificationForwardingSessionKeyKey)
      ?.let { plainPrefs.getString(it, null) }
      ?.trim()
      ?.takeIf { it.isNotEmpty() }

  private fun handleActiveGatewayChanged(stableId: String?) {
    _notificationForwardingSessionKey.value = loadNotificationForwardingSessionKey(stableId)
  }

  private fun createSecurePrefs(
    context: Context,
    name: String,
  ): SharedPreferences =
    EncryptedSharedPreferences.create(
      context,
      name,
      masterKey,
      EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
      EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

  private fun loadOrCreateInstanceId(): String {
    val existing = plainPrefs.getString("node.instanceId", null)?.trim()
    if (!existing.isNullOrBlank()) return existing
    // Instance id is not secret; it scopes local credentials and survives display-name changes.
    val fresh = UUID.randomUUID().toString()
    plainPrefs.edit { putString("node.instanceId", fresh) }
    return fresh
  }

  private fun loadOrMigrateDisplayName(context: Context): String {
    val existing = plainPrefs.getString(displayNameKey, null)?.trim().orEmpty()
    if (existing.isNotEmpty() && existing != "Android Node") return existing

    // Replace the historical generic name with a device-specific default once.
    val candidate = DeviceNames.bestDefaultNodeName(context).trim()
    val resolved = candidate.ifEmpty { "Android Node" }

    plainPrefs.edit { putString(displayNameKey, resolved) }
    return resolved
  }

  fun setVoiceMicEnabled(value: Boolean) {
    if (_voiceMicEnabled.value == value) return
    plainPrefs.edit { putBoolean(voiceMicEnabledKey, value) }
    _voiceMicEnabled.value = value
  }

  fun setVoiceWakeEnabled(value: Boolean) {
    plainPrefs.edit { putBoolean(voiceWakeEnabledKey, value) }
    _voiceWakeEnabled.value = value
  }

  fun setVoiceWakeWords(words: List<String>) {
    val sanitized = VoiceWakePreferences.sanitizeTriggerWords(words)
    plainPrefs.edit { putString(voiceWakeWordsKey, JsonArray(sanitized.map(::JsonPrimitive)).toString()) }
    _voiceWakeWords.value = sanitized
  }

  fun setSpeakerEnabled(value: Boolean) {
    plainPrefs.edit { putBoolean("voice.speakerEnabled", value) }
    _speakerEnabled.value = value
  }

  fun setPreferredCameraFacing(value: String) {
    val facing = value.takeIf { it == "back" } ?: "front"
    plainPrefs.edit { putString(preferredCameraFacingKey, facing) }
    _preferredCameraFacing.value = facing
  }

  fun setPreferredAudioInputDevice(value: String?) {
    val key = value?.takeIf(String::isNotBlank)
    plainPrefs.edit {
      if (key == null) remove(preferredAudioInputDeviceKey) else putString(preferredAudioInputDeviceKey, key)
    }
    _preferredAudioInputDevice.value = key
  }

  private fun loadVoiceWakeWords(): List<String> {
    val stored = plainPrefs.getString(voiceWakeWordsKey, null) ?: return VoiceWakePreferences.defaultTriggerWords
    val decoded =
      runCatching {
        (json.parseToJsonElement(stored) as? JsonArray)
          ?.mapNotNull { (it as? JsonPrimitive)?.content }
      }.getOrNull()
    return VoiceWakePreferences.sanitizeTriggerWords(decoded.orEmpty())
  }

  private fun loadPendingAppearancePreferences(): List<PendingAppearancePreference> {
    val stored = plainPrefs.getString(appearancePendingPreferencesKey, null)
    val decoded =
      stored?.let {
        runCatching { json.decodeFromString<List<PendingAppearancePreference>>(it) }.getOrNull()
      }
    if (decoded != null) {
      return deduplicatePendingAppearancePreferences(
        decoded.filter { preference ->
          preference.key in appearanceSyncKeys &&
            !preference.gatewayStableId.isNullOrBlank() &&
            !preference.profileId.isNullOrBlank()
        },
      )
    }
    return emptyList()
  }

  @Synchronized
  fun setAppearanceThemeMode(
    mode: AppearanceThemeMode,
    pendingSync: Boolean = false,
    pendingScope: AppearancePreferenceScope? = null,
    retainLocal: Boolean = false,
  ) {
    editAppearancePreference("ui.themeMode", mode.rawValue, pendingSync, pendingScope, retainLocal) {
      putString(appearanceThemeModeKey, mode.rawValue)
    }
    _appearanceThemeMode.value = mode
  }

  @Synchronized
  fun setAppearanceThemeFamily(
    family: AppearanceThemeFamily,
    pendingSync: Boolean = false,
    pendingScope: AppearancePreferenceScope? = null,
    retainLocal: Boolean = false,
  ) {
    editAppearancePreference("ui.theme", family.rawValue, pendingSync, pendingScope, retainLocal) {
      putString(appearanceThemeFamilyKey, family.rawValue)
    }
    _appearanceThemeFamily.value = family
  }

  @Synchronized
  fun setAppearanceAccentArgb(
    argb: Long?,
    pendingSync: Boolean = false,
    pendingScope: AppearancePreferenceScope? = null,
    retainLocal: Boolean = false,
  ) {
    editAppearancePreference("ui.accent", appearanceAccentPreferenceValue(argb), pendingSync, pendingScope, retainLocal) {
      if (argb == null) {
        remove(appearanceAccentArgbKey)
      } else {
        putLong(appearanceAccentArgbKey, argb)
      }
    }
    _appearanceAccentArgb.value = argb
  }

  private fun editAppearancePreference(
    key: String,
    value: String?,
    pendingSync: Boolean,
    pendingScope: AppearancePreferenceScope?,
    retainLocal: Boolean,
    writeValue: SharedPreferences.Editor.() -> Unit,
  ) {
    require(!pendingSync || !retainLocal)
    // Device-local edits have no profile owner and cannot retire any profile's queued writes.
    val nextPending =
      if (pendingSync) enqueuePendingAppearancePreference(key, value, pendingScope) else pendingAppearancePreferences
    val nextLocalOnly = updatedLocalOnlyAppearancePreferenceKeys(key, pendingSync, retainLocal)
    plainPrefs.edit {
      writeValue()
      if (pendingSync || retainLocal) {
        persistPendingAppearancePreferences(this, nextPending)
        persistLocalOnlyAppearancePreferenceKeys(this, nextLocalOnly)
      }
    }
    if (pendingSync || retainLocal) {
      pendingAppearancePreferences = nextPending
      localOnlyAppearancePreferenceKeys = nextLocalOnly
      incrementAppearancePreferenceRevision(key)
    }
  }

  @Synchronized
  internal fun applyAppearanceThemeModeFromGateway(
    mode: AppearanceThemeMode,
    expectedRevision: Long,
  ): Boolean {
    if (!gatewayAppearancePreferenceMayApply("ui.themeMode", expectedRevision)) return false
    plainPrefs.edit { putString(appearanceThemeModeKey, mode.rawValue) }
    _appearanceThemeMode.value = mode
    return true
  }

  @Synchronized
  internal fun applyAppearanceThemeFamilyFromGateway(
    family: AppearanceThemeFamily,
    expectedRevision: Long,
  ): Boolean {
    if (!gatewayAppearancePreferenceMayApply("ui.theme", expectedRevision)) return false
    plainPrefs.edit { putString(appearanceThemeFamilyKey, family.rawValue) }
    _appearanceThemeFamily.value = family
    return true
  }

  @Synchronized
  internal fun applyAppearanceAccentArgbFromGateway(
    argb: Long?,
    expectedRevision: Long,
  ): Boolean {
    if (!gatewayAppearancePreferenceMayApply("ui.accent", expectedRevision)) return false
    plainPrefs.edit {
      if (argb == null) {
        remove(appearanceAccentArgbKey)
      } else {
        putLong(appearanceAccentArgbKey, argb)
      }
    }
    _appearanceAccentArgb.value = argb
    return true
  }

  private fun gatewayAppearancePreferenceMayApply(
    key: String,
    expectedRevision: Long,
  ): Boolean =
    appearancePreferenceRevisions[key] == expectedRevision &&
      key !in localOnlyAppearancePreferenceKeys

  @Synchronized
  internal fun isAppearancePreferenceLocalOnly(key: String): Boolean = key in localOnlyAppearancePreferenceKeys

  @Synchronized
  internal fun pendingAppearancePreferenceKeysForGateway(gatewayStableId: String): Set<String> =
    pendingAppearancePreferences
      .asSequence()
      .filter { preference -> preference.gatewayStableId == gatewayStableId }
      .mapTo(mutableSetOf(), PendingAppearancePreference::key)

  @Synchronized
  internal fun pendingAppearancePreferenceEntries(
    scope: AppearancePreferenceScope,
  ): Map<String, String?> =
    pendingAppearancePreferences
      .filter { it.matches(scope) }
      .associate { it.key to it.value }

  @Synchronized
  internal fun completePendingAppearancePreferenceWrite(
    key: String,
    expectedValue: String?,
    scope: AppearancePreferenceScope,
  ): Boolean {
    val current =
      pendingAppearancePreferences.lastOrNull { preference ->
        preference.key == key && preference.matches(scope)
      } ?: return false
    if (current.value != expectedValue) return false
    val next =
      pendingAppearancePreferences.filterNot { preference ->
        preference.key == key && preference.matches(scope)
      }
    // A profile acknowledgement retires its queue entry, not a newer device-local choice.
    val applyLocally = key !in localOnlyAppearancePreferenceKeys
    when (key) {
      "ui.theme" -> {
        val family =
          AppearanceThemeFamily.entries.firstOrNull { it.rawValue == expectedValue }
            ?: return false
        plainPrefs.edit {
          if (applyLocally) putString(appearanceThemeFamilyKey, family.rawValue)
          persistPendingAppearancePreferences(this, next)
        }
        if (applyLocally) _appearanceThemeFamily.value = family
      }

      "ui.themeMode" -> {
        val mode =
          AppearanceThemeMode.entries.firstOrNull { it.rawValue == expectedValue }
            ?: return false
        plainPrefs.edit {
          if (applyLocally) putString(appearanceThemeModeKey, mode.rawValue)
          persistPendingAppearancePreferences(this, next)
        }
        if (applyLocally) _appearanceThemeMode.value = mode
      }

      "ui.accent" -> {
        val argb =
          when {
            expectedValue == null -> null
            else -> parseHexColorArgb(expectedValue) ?: return false
          }
        plainPrefs.edit {
          if (applyLocally) {
            if (argb == null) {
              remove(appearanceAccentArgbKey)
            } else {
              putLong(appearanceAccentArgbKey, argb)
            }
          }
          persistPendingAppearancePreferences(this, next)
        }
        if (applyLocally) _appearanceAccentArgb.value = argb
      }

      else -> {
        return false
      }
    }
    pendingAppearancePreferences = next
    incrementAppearancePreferenceRevision(key)
    return true
  }

  @Synchronized
  internal fun appearancePreferenceRevision(key: String): Long = appearancePreferenceRevisions[key] ?: 0L

  private fun enqueuePendingAppearancePreference(
    key: String,
    value: String?,
    scope: AppearancePreferenceScope?,
  ): List<PendingAppearancePreference> {
    require(scope?.profileId != null) { "Appearance sync requires a confirmed profile" }
    return deduplicatePendingAppearancePreferences(
      pendingAppearancePreferences +
        PendingAppearancePreference(
          gatewayStableId = scope.gatewayStableId,
          profileId = scope.profileId,
          key = key,
          value = value,
        ),
    )
  }

  private fun deduplicatePendingAppearancePreferences(
    preferences: List<PendingAppearancePreference>,
  ): List<PendingAppearancePreference> =
    preferences
      .associateBy { Triple(it.gatewayStableId, it.profileId, it.key) }
      .values
      .toList()

  private fun PendingAppearancePreference.matches(scope: AppearancePreferenceScope): Boolean = gatewayStableId == scope.gatewayStableId && profileId == scope.profileId

  private fun loadLocalOnlyAppearancePreferenceKeys(): Set<String> =
    plainPrefs
      .getStringSet(appearanceLocalOnlyKeysKey, emptySet())
      .orEmpty()
      .filterTo(mutableSetOf(), appearanceSyncKeys::contains)

  private fun migrateAppearancePreferenceSyncState() {
    val storedVersion = plainPrefs.getInt(appearanceSyncMigrationVersionKey, 0)
    if (storedVersion >= currentAppearanceSyncMigrationVersion) return
    val shouldKeepThemeModeLocal =
      plainPrefs.contains(appearanceThemeModeKey) &&
        pendingAppearancePreferences.none { it.key == "ui.themeMode" } &&
        "ui.themeMode" !in localOnlyAppearancePreferenceKeys
    val nextLocalOnly =
      if (shouldKeepThemeModeLocal) {
        localOnlyAppearancePreferenceKeys + "ui.themeMode"
      } else {
        localOnlyAppearancePreferenceKeys
      }
    plainPrefs.edit {
      if (nextLocalOnly != localOnlyAppearancePreferenceKeys) {
        persistLocalOnlyAppearancePreferenceKeys(this, nextLocalOnly)
      }
      putInt(appearanceSyncMigrationVersionKey, currentAppearanceSyncMigrationVersion)
    }
    localOnlyAppearancePreferenceKeys = nextLocalOnly
  }

  private fun updatedLocalOnlyAppearancePreferenceKeys(
    key: String,
    pendingSync: Boolean,
    retainLocal: Boolean,
  ): Set<String> =
    when {
      pendingSync -> localOnlyAppearancePreferenceKeys - key
      retainLocal -> localOnlyAppearancePreferenceKeys + key
      else -> localOnlyAppearancePreferenceKeys
    }

  private fun persistPendingAppearancePreferences(
    editor: SharedPreferences.Editor,
    preferences: List<PendingAppearancePreference>,
  ) {
    if (preferences.isEmpty()) {
      editor.remove(appearancePendingPreferencesKey)
    } else {
      editor.putString(appearancePendingPreferencesKey, json.encodeToString(preferences))
    }
  }

  private fun persistLocalOnlyAppearancePreferenceKeys(
    editor: SharedPreferences.Editor,
    keys: Set<String>,
  ) {
    if (keys.isEmpty()) {
      editor.remove(appearanceLocalOnlyKeysKey)
    } else {
      editor.putStringSet(appearanceLocalOnlyKeysKey, keys)
    }
  }

  private fun incrementAppearancePreferenceRevision(key: String) {
    appearancePreferenceRevisions[key] = (appearancePreferenceRevisions[key] ?: 0L) + 1L
  }

  fun toggleModelFavorite(ref: String) {
    val trimmed = ref.trim()
    if (trimmed.isEmpty()) return
    val next =
      if (trimmed in _modelFavorites.value) {
        _modelFavorites.value - trimmed
      } else {
        _modelFavorites.value + trimmed
      }
    persistChatModelRefs(chatModelFavoritesKey, next)
    _modelFavorites.value = next
  }

  fun recordModelRecent(ref: String) {
    val trimmed = ref.trim()
    if (trimmed.isEmpty()) return
    val next = (listOf(trimmed) + _modelRecents.value.filterNot { it == trimmed }).take(maxChatModelRecents)
    persistChatModelRefs(chatModelRecentsKey, next)
    _modelRecents.value = next
  }

  // Cold-start ordering hint: transcript cache rows do not carry pin metadata, so the
  // last authoritative pin set is kept here until the first live sessions.list lands.
  fun cachedPinnedSessionKeys(
    gatewayId: String,
    agentId: String,
  ): Set<String> {
    val key = sessionPinnedKeysPrefKey(gatewayId, agentId) ?: return emptySet()
    return plainPrefs.getStringSet(key, emptySet()).orEmpty().toSet()
  }

  fun storePinnedSessionKeys(
    gatewayId: String,
    agentId: String,
    sessionKeys: Set<String>,
  ) {
    val key = sessionPinnedKeysPrefKey(gatewayId, agentId) ?: return
    val sanitized = sessionKeys.map(String::trim).filter(String::isNotEmpty).toSet()
    plainPrefs.edit {
      if (sanitized.isEmpty()) remove(key) else putStringSet(key, sanitized)
    }
  }

  private fun sessionPinnedKeysPrefKey(
    gatewayId: String,
    agentId: String,
  ): String? {
    val gateway = gatewayId.trim().takeIf(String::isNotEmpty) ?: return null
    val agent = agentId.trim().takeIf(String::isNotEmpty) ?: return null
    return "$sessionPinnedKeysPrefix$gateway.$agent"
  }

  internal fun loadCachedGatewayProfile(gatewayId: String): CachedGatewayProfile? {
    val key = gatewayProfileCacheKey(gatewayId) ?: return null
    val raw = plainPrefs.getString(key, null)?.trim()?.takeIf(String::isNotEmpty) ?: return null
    return runCatching { json.decodeFromString<CachedGatewayProfile>(raw) }.getOrNull()
  }

  internal fun saveCachedGatewayProfile(profile: CachedGatewayProfile) {
    val key = gatewayProfileCacheKey(profile.gatewayId) ?: return
    plainPrefs.edit { putString(key, json.encodeToString(profile)) }
  }

  private fun gatewayProfileCacheKey(gatewayId: String): String? {
    val gateway = gatewayId.trim().takeIf(String::isNotEmpty) ?: return null
    return "$gatewayProfileCachePrefix$gateway"
  }

  internal fun loadCachedAgentCatalog(stableId: String?): CachedAgentCatalog? {
    val key = agentCatalogCacheKey(stableId) ?: return null
    val raw = plainPrefs.getString(key, null)?.trim()?.takeIf(String::isNotEmpty) ?: return null
    return runCatching { json.decodeFromString<CachedAgentCatalog>(raw) }.getOrNull()
  }

  internal fun saveCachedAgentCatalog(
    stableId: String?,
    defaultAgentId: String?,
    agents: List<GatewayAgentSummary>,
  ) {
    val key = agentCatalogCacheKey(stableId) ?: return
    val sanitized =
      agents.distinctBy(GatewayAgentSummary::id).map { agent ->
        // Oversized inline avatars are dropped from the on-disk snapshot only; the
        // live catalog keeps them and the picker still renders the current run.
        val avatar = agent.avatar?.takeIf { it.length <= cachedAgentAvatarMaxChars }
        val avatarUrl = agent.avatarUrl?.takeIf { it.length <= cachedAgentAvatarMaxChars }
        if (avatar === agent.avatar && avatarUrl === agent.avatarUrl) {
          agent
        } else {
          agent.copy(avatar = avatar, avatarUrl = avatarUrl)
        }
      }
    val payload =
      CachedAgentCatalog(
        defaultAgentId = defaultAgentId?.trim()?.takeIf(String::isNotEmpty),
        agents = sanitized,
      )
    plainPrefs.edit { putString(key, json.encodeToString(payload)) }
  }

  private fun agentCatalogCacheKey(stableId: String?): String? {
    val gateway = stableId?.trim()?.takeIf(String::isNotEmpty) ?: return null
    return "$agentCatalogCachePrefix$gateway"
  }

  fun setSidebarPageOrder(pageIds: List<String>) {
    val sanitized = sanitizeSidebarPageOrder(pageIds)
    persistChatModelRefs(sidebarPageOrderKey, sanitized)
    _sidebarPageOrder.value = sanitized
  }

  fun setSidebarVisiblePages(pageIds: List<String>) {
    val sanitized = sanitizeSidebarVisiblePages(pageIds)
    persistChatModelRefs(sidebarVisiblePagesKey, sanitized)
    _sidebarVisiblePages.value = sanitized
  }

  fun setSidebarCollapsedGroups(
    scope: String,
    groups: List<String>,
  ) {
    val key = scope.trim().takeIf(String::isNotEmpty) ?: return
    val sanitized = groups.map(String::trim).filter { it.isNotEmpty() }.distinct()
    val current = _sidebarCollapsedGroupsByScope.value
    val next = if (sanitized.isEmpty()) current - key else current + (key to sanitized)
    if (next == current) return
    persistScopedCollapsedGroups(next)
    _sidebarCollapsedGroupsByScope.value = next
  }

  private fun persistChatModelRefs(
    key: String,
    refs: List<String>,
  ) {
    val encoded = JsonArray(refs.map(::JsonPrimitive)).toString()
    plainPrefs.edit { putString(key, encoded) }
  }

  private fun loadCategoryIcons(): Map<String, String> {
    val raw = plainPrefs.getString(sessionCategoryIconsKey, null)?.trim().orEmpty()
    if (raw.isEmpty()) return emptyMap()
    return runCatching { json.decodeFromString<Map<String, String>>(raw) }
      .getOrDefault(emptyMap())
      .mapNotNull { (name, iconKey) ->
        val trimmedName = name.trim()
        val trimmedKey = iconKey.trim()
        if (trimmedName.isEmpty() || trimmedKey.isEmpty()) null else trimmedName to trimmedKey
      }.toMap()
  }

  private fun loadScopedGroupNames(): Map<String, List<String>> {
    val raw = plainPrefs.getString(sessionCustomGroupsByScopeKey, null)?.trim().orEmpty()
    if (raw.isEmpty()) return emptyMap()
    return runCatching { json.decodeFromString<Map<String, List<String>>>(raw) }
      .getOrDefault(emptyMap())
      .mapNotNull { (scope, names) ->
        val key = scope.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
        key to names.map(String::trim).filter { it.isNotEmpty() }.distinct()
      }.toMap()
  }

  private fun persistScopedGroupNames(scoped: Map<String, List<String>>) {
    if (scoped.isEmpty()) {
      plainPrefs.edit { remove(sessionCustomGroupsByScopeKey) }
      return
    }
    plainPrefs.edit { putString(sessionCustomGroupsByScopeKey, json.encodeToString(scoped)) }
  }

  private fun loadScopedCollapsedGroups(): Map<String, List<String>> {
    val raw = plainPrefs.getString(sidebarCollapsedGroupsByScopeKey, null)?.trim().orEmpty()
    if (raw.isEmpty()) return emptyMap()
    return runCatching { json.decodeFromString<Map<String, List<String>>>(raw) }
      .getOrDefault(emptyMap())
      .mapNotNull { (scope, names) ->
        val key = scope.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
        key to names.map(String::trim).filter { it.isNotEmpty() }.distinct()
      }.toMap()
  }

  private fun persistScopedCollapsedGroups(scoped: Map<String, List<String>>) {
    if (scoped.isEmpty()) {
      plainPrefs.edit { remove(sidebarCollapsedGroupsByScopeKey) }
      return
    }
    plainPrefs.edit { putString(sidebarCollapsedGroupsByScopeKey, json.encodeToString(scoped)) }
  }

  private fun loadScopedNewChatCategories(): Map<String, String> {
    val raw = plainPrefs.getString(sessionNewChatCategoryByScopeKey, null)?.trim().orEmpty()
    if (raw.isEmpty()) return emptyMap()
    return runCatching { json.decodeFromString<Map<String, String>>(raw) }
      .getOrDefault(emptyMap())
      .mapNotNull { (scope, category) ->
        val key = scope.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
        val name = category.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
        key to name
      }.toMap()
  }

  private fun persistScopedNewChatCategories(scoped: Map<String, String>) {
    if (scoped.isEmpty()) {
      plainPrefs.edit { remove(sessionNewChatCategoryByScopeKey) }
      return
    }
    plainPrefs.edit { putString(sessionNewChatCategoryByScopeKey, json.encodeToString(scoped)) }
  }

  private fun loadScopedCategoryIcons(): Map<String, Map<String, String>> {
    val raw = plainPrefs.getString(sessionCategoryIconsByScopeKey, null)?.trim().orEmpty()
    if (raw.isEmpty()) return emptyMap()
    return runCatching { json.decodeFromString<Map<String, Map<String, String>>>(raw) }
      .getOrDefault(emptyMap())
      .mapNotNull { (scope, icons) ->
        val key = scope.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
        val scoped =
          icons
            .mapNotNull { (name, iconKey) ->
              val trimmedName = name.trim()
              val trimmedKey = iconKey.trim()
              if (trimmedName.isEmpty() || trimmedKey.isEmpty()) null else trimmedName to trimmedKey
            }.toMap()
        if (scoped.isEmpty()) null else key to scoped
      }.toMap()
  }

  private fun persistScopedCategoryIcons(scoped: Map<String, Map<String, String>>) {
    if (scoped.isEmpty()) {
      plainPrefs.edit { remove(sessionCategoryIconsByScopeKey) }
      return
    }
    plainPrefs.edit { putString(sessionCategoryIconsByScopeKey, json.encodeToString(scoped)) }
  }

  private fun loadInboxNotifications(): List<InboxNotification> {
    val raw = plainPrefs.getString(inboxNotificationsKey, null)?.trim().orEmpty()
    if (raw.isEmpty()) return emptyList()
    return runCatching { json.decodeFromString<List<InboxNotification>>(raw) }
      .getOrDefault(emptyList())
      // Decode keeps the legacy enum values alive; delivery hides retired
      // categories (reply-complete and the removed task ledger).
      .filter { it.id.isNotBlank() && it.kind.isInboxDeliverableKind() }
      .take(maxInboxNotifications)
  }

  private fun persistInboxNotifications(notifications: List<InboxNotification>) {
    if (notifications.isEmpty()) {
      plainPrefs.edit { remove(inboxNotificationsKey) }
      return
    }
    plainPrefs.edit { putString(inboxNotificationsKey, json.encodeToString(notifications)) }
  }

  private fun loadInboxDismissedIds(): List<String> {
    val raw = plainPrefs.getString(inboxDismissedIdsKey, null)?.trim().orEmpty()
    if (raw.isEmpty()) return emptyList()
    return runCatching { json.decodeFromString<List<String>>(raw) }
      .getOrDefault(emptyList())
      .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
      .takeLast(200)
  }

  private fun persistInboxDismissedIds(ids: List<String>) {
    if (ids.isEmpty()) {
      plainPrefs.edit { remove(inboxDismissedIdsKey) }
      return
    }
    plainPrefs.edit { putString(inboxDismissedIdsKey, json.encodeToString(ids)) }
  }

  private fun loadNotificationForwardingPackages(): Set<String> {
    val raw = plainPrefs.getString(notificationsForwardingPackagesKey, null)?.trim()
    if (raw.isNullOrEmpty()) {
      return emptySet()
    }
    return try {
      val element = json.parseToJsonElement(raw)
      val array = element as? JsonArray ?: return emptySet()
      array
        .mapNotNull { item ->
          when (item) {
            is JsonNull -> null
            is JsonPrimitive -> item.content.trim().takeIf { it.isNotEmpty() }
            else -> null
          }
        }.toSet()
    } catch (_: Throwable) {
      emptySet()
    }
  }

  private fun loadLocationMode(): LocationMode {
    val raw = plainPrefs.getString(locationModeKey, "off")
    val stored = LocationMode.fromRawValue(raw)
    val resolved =
      if (stored == LocationMode.Always && !SensitiveFeatureConfig.backgroundLocationEnabled) {
        LocationMode.WhileUsing
      } else {
        stored
      }
    if (resolved != stored) {
      plainPrefs.edit { putString(locationModeKey, resolved.rawValue) }
    }
    return resolved
  }

  private fun loadCameraEnabled(): Boolean {
    if (plainPrefs.contains(cameraEnabledKey)) {
      return plainPrefs.getBoolean(cameraEnabledKey, false)
    }
    val migratedValue = hadPlainPrefsBeforeInit
    plainPrefs.edit { putBoolean(cameraEnabledKey, migratedValue) }
    return migratedValue
  }

  private fun loadSidebarPageOrder(): List<String> = sanitizeSidebarPageOrder(loadChatModelRefs(sidebarPageOrderKey))

  private fun loadSidebarVisiblePages(): List<String> {
    val stored =
      if (!plainPrefs.contains(sidebarVisiblePagesKey)) {
        defaultSidebarVisiblePages
      } else {
        sanitizeSidebarVisiblePages(loadChatModelRefs(sidebarVisiblePagesKey))
      }
    // Existing installs predate the Usage page: join it to their saved visible
    // set once, then leave hiding it entirely to the user.
    var current = stored
    if (!plainPrefs.getBoolean(sidebarUsageDefaultAddedKey, false)) {
      current = sanitizeSidebarVisiblePages(current + "usage")
      plainPrefs.edit { putBoolean(sidebarUsageDefaultAddedKey, true) }
    }
    if (!plainPrefs.getBoolean(sidebarAutomationDefaultAddedKey, false)) {
      current = sanitizeSidebarVisiblePages(current + "automation")
      plainPrefs.edit { putBoolean(sidebarAutomationDefaultAddedKey, true) }
    }
    if (current != stored) persistChatModelRefs(sidebarVisiblePagesKey, current)
    return current
  }

  private fun loadChatModelRefs(key: String): List<String> {
    val raw = plainPrefs.getString(key, null)?.trim()
    if (raw.isNullOrEmpty()) return emptyList()
    return try {
      val array = json.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
      array
        .mapNotNull { item ->
          when (item) {
            is JsonNull -> null
            is JsonPrimitive -> item.content.trim().takeIf { it.isNotEmpty() }
            else -> null
          }
        }.distinct()
    } catch (_: Throwable) {
      emptyList()
    }
  }
}
