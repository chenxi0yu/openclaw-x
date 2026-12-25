package ai.openclaw.app

import ai.openclaw.app.chat.ChatRunActivityPhase
import ai.openclaw.app.i18n.nativeLocaleChanges
import ai.openclaw.app.i18n.nativeString
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.ServiceStartNotAllowedException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Foreground service that keeps the Android node connection and voice capture visible to the OS. */
class NodeForegroundService : Service() {
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private var notificationJob: Job? = null
  private var voiceCaptureMode = VoiceCaptureMode.Off

  // Live-run content is only re-posted on phase changes; re-posting the same
  // state on unrelated flow emissions makes the island/spot redraw for nothing.
  private var lastLiveRunPhase: ChatRunActivityPhase? = null

  // Latest run phase for voice-mode transitions, which must repaint the shared
  // row instead of clobbering it with a transient status notification.
  @Volatile
  private var latestRunPhase: ChatRunActivityPhase? = null

  /**
   * Whether this process currently holds a foreground promotion.
   *
   * An idle transition drops it, and the next `startForegroundService()` still obliges the
   * service to promote again within seconds — see [onStartCommand].
   */
  private var foregroundActive = false

  override fun onCreate() {
    super.onCreate()
    running = true
    ensureChannel()
    val initial =
      buildNotification(
        title = nativeString("OpenClaw Node"),
        text = nativeString("Starting…"),
      )
    startForegroundWithTypes(notification = initial)
  }

  private fun observeRuntime(startId: Int) {
    // Every startService/resume command lands here; restarting the collector
    // cancels and re-emits the current notification row (on Xiaomi that repaints
    // the super island twice). Keep one collector alive while the service lives.
    if (notificationJob?.isActive == true) return
    val app = application as NodeApp
    notificationJob =
      scope.launch {
        val runtime =
          try {
            withContext(Dispatchers.Default) {
              if (!app.nodeServiceStartAllowed) return@withContext null
              app.ensureBackgroundRuntime()
            }
          } catch (err: CancellationException) {
            throw err
          } catch (err: Throwable) {
            Log.e("OpenClawNodeService", "Failed to restore node runtime", err)
            stopSelfResult(startId)
            return@launch
          } ?: return@launch
        if (app.nodeServiceStartAllowed) collectNotificationState(runtime)
      }
  }

  private suspend fun collectNotificationState(runtime: NodeRuntime) {
    // Keep the connection tuple atomic, then split connection and capture work so notification text
    // can update without restarting runtime-owned connection work.
    val notificationStates =
      combine(
        combine(
          runtime.gatewayConnectionDisplay,
          runtime.serverName,
          runtime.voiceCaptureMode,
          runtime.locationMode,
          runtime.chatRunActivityPhase,
        ) { connection, server, mode, _, runPhase ->
          VoiceNotificationBase(
            status = connection.statusText,
            server = server,
            connected = connection.isConnected,
            mode = mode,
            runPhase = runPhase,
          )
        },
        combine(
          runtime.micEnabled,
          runtime.micIsListening,
          runtime.talkModeListening,
          runtime.talkModeSpeaking,
        ) { micEnabled, micListening, talkListening, talkSpeaking ->
          VoiceNotificationCapture(
            micEnabled = micEnabled,
            micListening = micListening,
            talkListening = talkListening,
            talkSpeaking = talkSpeaking,
          )
        },
      ) { base, capture ->
        VoiceNotificationState(base = base, capture = capture)
      }
    refreshNotificationOnLocaleChanges(
      states = notificationStates,
      localeChanges = nativeLocaleChanges,
    ).collect { update ->
      ensureChannelForLocaleRevision(update.localeRevision)
      val state = update.state
      voiceCaptureMode = state.mode
      requestedVoiceCaptureMode = state.mode
      val captureSuffix =
        voiceNotificationSuffix(
          mode = state.mode,
          manualMicEnabled = state.capture.micEnabled,
          manualMicListening = state.capture.micListening,
          talkListening = state.capture.talkListening,
          talkSpeaking = state.capture.talkSpeaking,
        )
      val runPhase = state.runPhase
      latestRunPhase = runPhase
      when {
        runPhase != null -> {
          // The run live-update row IS the foreground notification while a run
          // is active: one row, promoted for Live Update rendering, keep-alive
          // for the duration of the reply.
          if (runPhase != lastLiveRunPhase) {
            lastLiveRunPhase = runPhase
            ensureAgentRunChannel(this)
            postForegroundNotification(
              notification =
                buildAgentRunNotification(
                  this,
                  runPhase,
                  textSuffix = captureSuffix + backgroundLocationNotificationSuffix(isBackgroundLocationActive()),
                ),
            )
          }
        }

        state.mode != VoiceCaptureMode.Off || isBackgroundLocationActive() -> {
          lastLiveRunPhase = null
          val title =
            when {
              state.connected && state.mode == VoiceCaptureMode.TalkMode -> {
                nativeString("OpenClaw Node · Talk")
              }

              state.connected -> {
                nativeString("OpenClaw Node · Connected")
              }

              else -> {
                nativeString("OpenClaw Node")
              }
            }
          val displayStatus = gatewayConnectionStatusForDisplay(state.status)
          val text =
            (state.server?.let { nativeString("\$status · \$server", displayStatus, it) } ?: displayStatus) +
              captureSuffix
          postForegroundNotification(
            notification = buildNotification(title = title, text = text),
          )
        }

        state.status == "Connecting…" || state.status == "Reconnecting…" -> {
          // Keep-alive only while the connection is being (re)established.
          lastLiveRunPhase = null
          postForegroundNotification(
            notification =
              buildNotification(
                title = nativeString("OpenClaw Node"),
                text = gatewayConnectionStatusForDisplay(state.status),
              ),
          )
        }

        else -> {
          // Idle: no foreground keep-alive and no notification. The runtime
          // keeps running as an ordinary background process until the system
          // reclaims it; runs and recoveries re-promote above.
          lastLiveRunPhase = null
          stopForeground(STOP_FOREGROUND_REMOVE)
          foregroundActive = false
          runCatching { notificationManager().cancel(NOTIFICATION_ID) }
        }
      }
    }
  }

  private var channelLocaleRevision: Long? = null

  private fun ensureChannelForLocaleRevision(localeRevision: Long) {
    if (channelLocaleRevision == localeRevision) return
    ensureChannel()
    channelLocaleRevision = localeRevision
  }

  override fun onStartCommand(
    intent: Intent?,
    flags: Int,
    startId: Int,
  ): Int {
    val app = application as NodeApp
    when (intent?.action) {
      ACTION_STOP -> {
        notificationJob?.cancel()
        app.updateNodeServiceIntent(allowStart = false) { stopSelfResult(startId) }
        return START_NOT_STICKY
      }

      ACTION_SET_VOICE_CAPTURE_MODE -> {
        val nextMode = intent.getStringExtra(EXTRA_VOICE_CAPTURE_MODE).toVoiceCaptureMode()
        val modeChanged = nextMode != voiceCaptureMode
        voiceCaptureMode = nextMode
        requestedVoiceCaptureMode = nextMode
        if (modeChanged) {
          // A voice-mode transition must never clobber the run live-update row:
          // the collector dedups unchanged phases and would not repaint over a
          // transient status, leaving e.g. a bare "Connected" row stuck in its
          // place while a run streams. Unchanged duplicate commands skip the
          // whole repaint instead of resetting the run phase.
          lastLiveRunPhase = null
          val runPhase = latestRunPhase
          postForegroundNotification(
            notification =
              if (runPhase != null) {
                buildAgentRunNotification(this, runPhase)
              } else {
                buildNotification(
                  title = nativeString("OpenClaw Node"),
                  text =
                    if (voiceCaptureMode == VoiceCaptureMode.TalkMode) {
                      nativeString("Talk mode active")
                    } else {
                      nativeString("Connected")
                    },
                )
              },
          )
        }
      }
    }
    if (!app.nodeServiceStartAllowed) {
      // A STOP can lose stopSelfResult to a newer queued start. Let the newest
      // start id close the service instead of leaving a disconnected FGS alive.
      stopSelfResult(startId)
      return START_NOT_STICKY
    }
    if (!foregroundActive) {
      // `startForegroundService()` obliges the service to promote within seconds. The idle
      // state drops the promotion, so a later notification tap (onNewIntent) restarts the
      // service that is already created and its collector finds "idle" again — without this
      // promotion the platform raised ForegroundServiceDidNotStartInTimeException and killed
      // the process. The collector decides right after whether to stay or drop it again.
      postForegroundNotification(
        buildNotification(
          title = nativeString("OpenClaw Node"),
          text = nativeString("Connected"),
        ),
      )
    }
    // START_STICKY recreates the service in a fresh process and calls this with a null intent.
    observeRuntime(startId)
    // Keep running; connection is managed by NodeRuntime (auto-reconnect + manual).
    return START_STICKY
  }

  override fun onDestroy() {
    running = false
    requestedVoiceCaptureMode = VoiceCaptureMode.Off
    scope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?) = null

  private fun ensureChannel() {
    val mgr = getSystemService(NotificationManager::class.java)
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        nativeString("Connection"),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = nativeString("OpenClaw node connection status")
        setShowBadge(false)
      }
    mgr.createNotificationChannel(channel)
  }

  private fun buildNotification(
    title: String,
    text: String,
  ): Notification {
    val launchPending = mainActivityPendingIntent(this, requestCode = 1)
    val visibleText = text + backgroundLocationNotificationSuffix(isBackgroundLocationActive())

    val stopIntent = Intent(this, NodeForegroundService::class.java).setAction(ACTION_STOP)
    val stopPending =
      PendingIntent.getService(
        this,
        2,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat
      .Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher_monochrome)
      .setContentTitle(title)
      .setContentText(visibleText)
      .setContentIntent(launchPending)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
      .addAction(0, nativeString("Disconnect"), stopPending)
      .build()
  }

  private fun startForegroundWithTypes(notification: Notification) {
    val serviceTypes =
      foregroundServiceTypes(
        voiceMode = voiceCaptureMode,
        backgroundLocationActive = isBackgroundLocationActive(),
      )
    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceTypes)
    foregroundActive = true
  }

  /**
   * Foreground promotion from the background is refused on Android 12+; the
   * update then keeps the row as a plain notification instead of dying with the
   * collector (which would freeze every later notification state).
   */
  private fun postForegroundNotification(notification: Notification) {
    try {
      startForegroundWithTypes(notification)
    } catch (err: Exception) {
      Log.w("OpenClawNodeService", "Foreground promotion refused; posting plain notification", err)
      runCatching { notificationManager().notify(NOTIFICATION_ID, notification) }
      // A refused promotion leaves `startForegroundService()` unfulfilled, which the platform
      // answers by killing the process. Closing the service is the only safe exit.
      if (!foregroundActive) runCatching { stopSelf() }
    }
  }

  private fun notificationManager(): NotificationManager = getSystemService(NotificationManager::class.java)

  private fun isBackgroundLocationActive(): Boolean {
    if (!SensitiveFeatureConfig.backgroundLocationEnabled) return false
    if ((application as NodeApp).prefs.locationMode.value != LocationMode.Always) return false
    val fineGranted =
      ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarseGranted =
      ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val backgroundGranted =
      ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return (fineGranted || coarseGranted) && backgroundGranted
  }

  companion object {
    private const val CHANNEL_ID = "connection"
    private const val NOTIFICATION_ID = 1

    private const val ACTION_STOP = "ai.openclaw.app.action.STOP"
    private const val ACTION_RESUME = "ai.openclaw.app.action.RESUME"
    private const val ACTION_SET_VOICE_CAPTURE_MODE = "ai.openclaw.app.action.SET_VOICE_CAPTURE_MODE"
    private const val EXTRA_VOICE_CAPTURE_MODE = "ai.openclaw.app.extra.VOICE_CAPTURE_MODE"

    // Same-process service presence: a stopped service has no notification to update.
    @Volatile private var running = false

    // Last mode forwarded to the service; duplicate requests (notably the
    // unconditional Off sent when the app backgrounds) must not bounce through
    // onStartCommand and repaint the run notification.
    @Volatile private var requestedVoiceCaptureMode: VoiceCaptureMode = VoiceCaptureMode.Off

    fun start(context: Context) {
      if (!(context.applicationContext as NodeApp).nodeServiceStartAllowed) return
      val intent = Intent(context, NodeForegroundService::class.java)
      context.startForegroundService(intent)
    }

    fun stop(context: Context) {
      (context.applicationContext as NodeApp).updateNodeServiceIntent(allowStart = false) {
        context.stopService(Intent(context, NodeForegroundService::class.java))
      }
    }

    internal fun resume(
      context: Context,
      startNow: Boolean,
    ): () -> Boolean =
      (context.applicationContext as NodeApp).updateNodeServiceIntent(allowStart = true) {
        if (startNow) {
          val intent = Intent(context, NodeForegroundService::class.java).setAction(ACTION_RESUME)
          context.startForegroundService(intent)
        }
      }

    fun setVoiceCaptureMode(
      context: Context,
      mode: VoiceCaptureMode,
    ) {
      if (!(context.applicationContext as NodeApp).nodeServiceStartAllowed) return
      // Off is notification bookkeeping: a stopped service has nothing to update, and
      // starting it from the deferred onStop of a frozen background process is illegal
      // (BackgroundServiceStartNotAllowedException escapes the activity lifecycle).
      if (mode == VoiceCaptureMode.Off && !running) return
      if (mode == requestedVoiceCaptureMode) return
      val intent =
        Intent(context, NodeForegroundService::class.java)
          .setAction(ACTION_SET_VOICE_CAPTURE_MODE)
          .putExtra(EXTRA_VOICE_CAPTURE_MODE, mode.name)
      try {
        if (mode == VoiceCaptureMode.TalkMode) {
          // Microphone foreground service type must be declared before Talk capture starts.
          ContextCompat.startForegroundService(context, intent)
        } else {
          context.startService(intent)
        }
        requestedVoiceCaptureMode = mode
      } catch (err: ServiceStartNotAllowedException) {
        // The runtime already owns the new mode; a refused start only skips a
        // notification repaint that the next service run re-derives from the flow.
        Log.w("OpenClawNodeService", "Voice capture mode update refused in background", err)
      }
    }
  }
}

internal fun foregroundServiceTypes(
  voiceMode: VoiceCaptureMode,
  backgroundLocationActive: Boolean,
): Int {
  val base = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
  val voiceTypes =
    when (voiceMode) {
      VoiceCaptureMode.Off -> base

      VoiceCaptureMode.ManualMic,
      VoiceCaptureMode.TalkMode,
      -> base or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
    }
  return if (backgroundLocationActive) {
    voiceTypes or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
  } else {
    voiceTypes
  }
}

internal fun backgroundLocationNotificationSuffix(active: Boolean): String =
  if (active) {
    nativeString(" · Location: Always")
  } else {
    ""
  }

internal fun voiceNotificationSuffix(
  mode: VoiceCaptureMode,
  manualMicEnabled: Boolean,
  manualMicListening: Boolean,
  talkListening: Boolean,
  talkSpeaking: Boolean,
): String =
  when (mode) {
    VoiceCaptureMode.TalkMode -> {
      when {
        talkSpeaking -> nativeString(" · Talk: Speaking")
        talkListening -> nativeString(" · Talk: Listening")
        else -> nativeString(" · Talk: On")
      }
    }

    VoiceCaptureMode.ManualMic -> {
      if (manualMicEnabled) {
        if (manualMicListening) {
          nativeString(" · Mic: Listening")
        } else {
          nativeString(" · Mic: Pending")
        }
      } else {
        ""
      }
    }

    VoiceCaptureMode.Off -> {
      ""
    }
  }

private fun String?.toVoiceCaptureMode(): VoiceCaptureMode =
  VoiceCaptureMode.entries.firstOrNull {
    it.name == this
  } ?: VoiceCaptureMode.Off

/** Connection fields that drive foreground notification title/body text. */
private data class VoiceNotificationBase(
  val status: String,
  val server: String?,
  val connected: Boolean,
  val mode: VoiceCaptureMode,
  val runPhase: ChatRunActivityPhase?,
)

/** Voice capture fields that affect foreground-service type and suffix. */
private data class VoiceNotificationCapture(
  val micEnabled: Boolean,
  val micListening: Boolean,
  val talkListening: Boolean,
  val talkSpeaking: Boolean,
)

/** Aggregated notification state from runtime flows. */
private data class VoiceNotificationState(
  val base: VoiceNotificationBase,
  val capture: VoiceNotificationCapture,
) {
  val status: String
    get() = base.status
  val server: String?
    get() = base.server
  val connected: Boolean
    get() = base.connected
  val mode: VoiceCaptureMode
    get() = base.mode
  val runPhase: ChatRunActivityPhase?
    get() = base.runPhase
}

/** Re-emits stable runtime state when app-owned notification copy changes locale. */
internal data class LocaleAwareNotificationState<T>(
  val state: T,
  val localeRevision: Long,
)

internal fun <T> refreshNotificationOnLocaleChanges(
  states: Flow<T>,
  localeChanges: Flow<Long>,
): Flow<LocaleAwareNotificationState<T>> =
  combine(states, localeChanges) { state, localeRevision ->
    LocaleAwareNotificationState(state = state, localeRevision = localeRevision)
  }
