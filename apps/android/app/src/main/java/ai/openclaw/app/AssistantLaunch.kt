package ai.openclaw.app

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import java.util.Locale

/** Android Assistant entry point used by manifest-declared app actions. */
const val actionAskOpenClaw = "ai.openclaw.app.action.ASK_OPENCLAW"

/** Debug action that opens the Voice tab directly for Android E2E automation. */
val actionOpenVoiceE2e = "${BuildConfig.APPLICATION_ID}.OPEN_VOICE_E2E"

/** Intent extra that carries an optional assistant prompt for app actions. */
const val extraAssistantPrompt = "prompt"

/**
 * Top-level home destinations that external actions may request.
 */
enum class HomeDestination {
  Connect,
  Chat,
  Voice,
  Settings,
}

/**
 * Normalized launch request from Android Assistant or explicit app actions.
 */
data class AssistantLaunchRequest(
  val source: String,
  val prompt: String?,
  val autoSend: Boolean,
)

/** Shared content staged in chat for user review before sending. */
data class ShareLaunchRequest(
  val text: String?,
  val attachments: List<SharedAttachment>,
  val droppedAttachmentCount: Int,
)

enum class SharedAttachmentKind {
  Image,
  Audio,
  Video,
  Document,
}

data class SharedAttachment(
  val uri: Uri,
  val kind: SharedAttachmentKind,
  val mimeType: String,
)

private data class SharedAttachmentSelection(
  val attachments: List<SharedAttachment>,
  val droppedCount: Int,
)

internal val SHARED_ATTACHMENT_MIME_ALLOWLIST =
  setOf(
    "image/*",
    "audio/*",
    "video/*",
    "application/pdf",
    "application/zip",
    "application/x-zip-compressed",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "text/csv",
    "text/markdown",
    "text/x-markdown",
    "text/plain",
    "application/json",
  )

/**
 * DocumentsUI filters by the provider's declared MIME type. Many file managers
 * report `.md` (and other files they only know by extension) as
 * `application/octet-stream`, so the filter must offer it; the picked URI is
 * then re-typed from its file name instead of trusting the blanket type.
 */
internal val SHARED_AUDIO_DOCUMENT_MIME_TYPES =
  (SHARED_ATTACHMENT_MIME_ALLOWLIST.filterNot { it == "image/*" || it == "video/*" } + "application/octet-stream")
    .toTypedArray()
internal val SHARED_VIDEO_MIME_TYPES = arrayOf("video/*")

/** Providers that cannot name a file fall back to this; never stage it as-is. */
private val GENERIC_SHARED_ATTACHMENT_MIME_TYPES =
  setOf("application/octet-stream", "binary/octet-stream", "application/unknown")

private val SHARED_ATTACHMENT_EXTENSION_MIME_TYPES =
  mapOf(
    "md" to "text/markdown",
    "markdown" to "text/markdown",
    "txt" to "text/plain",
    "log" to "text/plain",
    "csv" to "text/csv",
    "json" to "application/json",
    "pdf" to "application/pdf",
    "zip" to "application/zip",
    "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
  )

/**
 * Resolves the type actually used for staging. A concrete provider type wins;
 * a generic `application/octet-stream` is replaced with the extension's type so
 * a Markdown file picked from DocumentsUI is not silently rejected.
 */
internal fun resolveSharedAttachmentMimeType(
  providerMimeType: String?,
  displayName: String?,
): String? {
  val normalized = normalizeSharedAttachmentMimeType(providerMimeType)
  if (normalized != null && normalized !in GENERIC_SHARED_ATTACHMENT_MIME_TYPES) return normalized
  val extension = displayName?.substringAfterLast('.', "")?.trim()?.lowercase(Locale.US)
  return extension?.let(SHARED_ATTACHMENT_EXTENSION_MIME_TYPES::get) ?: normalized
}

/** Reads the provider display name without opening the file. */
internal fun querySharedAttachmentDisplayName(
  resolver: ContentResolver,
  uri: Uri,
): String? =
  try {
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (!cursor.moveToFirst()) return@use null
      val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (index < 0 || cursor.isNull(index)) null else cursor.getString(index)?.trim()?.takeIf(String::isNotEmpty)
    }
  } catch (_: Exception) {
    null
  }

/**
 * Parses app-owned navigation actions that should open a specific home tab.
 */
fun parseHomeDestinationIntent(intent: Intent?): HomeDestination? {
  val action = intent?.action ?: return null
  return when {
    // Debug-only shortcut keeps E2E navigation out of release builds.
    BuildConfig.DEBUG && action == actionOpenVoiceE2e -> HomeDestination.Voice

    else -> null
  }
}

/**
 * Parse external assistant entry points without starting any UI side effects.
 */
fun parseAssistantLaunchIntent(intent: Intent?): AssistantLaunchRequest? {
  val action = intent?.action ?: return null
  return when (action) {
    Intent.ACTION_ASSIST -> {
      AssistantLaunchRequest(
        source = "assist",
        prompt = null,
        autoSend = false,
      )
    }

    actionAskOpenClaw -> {
      val prompt = intent.getStringExtra(extraAssistantPrompt)?.trim()?.ifEmpty { null }
      AssistantLaunchRequest(
        source = "app_action",
        prompt = prompt,
        autoSend = false,
      )
    }

    else -> {
      null
    }
  }
}

/** Parses Android Sharesheet metadata without opening or reading shared payload bytes. */
fun parseShareLaunchIntent(
  intent: Intent?,
  resolveMimeType: (Uri) -> String?,
  resolveDisplayName: (Uri) -> String? = { null },
): ShareLaunchRequest? {
  val action = intent?.action ?: return null
  if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return null

  val indexedText =
    if (action == Intent.ACTION_SEND_MULTIPLE) intent.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT) else null
  val text =
    listOf(intent.getStringExtra(Intent.EXTRA_SUBJECT))
      .plus(indexedText ?: listOfNotNull(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)))
      .plus(intent.clipData?.run { (0 until itemCount).map { getItemAt(it).text } }.orEmpty())
      .mapNotNull { value -> value?.toString()?.trim()?.takeIf { it.isNotEmpty() } }
      .distinct()
      .joinToString(separator = "\n\n")
      .ifEmpty { null }
  val attachmentSelection = sharedAttachments(intent, action, resolveMimeType, resolveDisplayName)

  if (text == null && attachmentSelection.attachments.isEmpty() && attachmentSelection.droppedCount == 0) return null
  return ShareLaunchRequest(
    text = text,
    attachments = attachmentSelection.attachments,
    droppedAttachmentCount = attachmentSelection.droppedCount,
  )
}

private fun sharedAttachments(
  intent: Intent,
  action: String,
  resolveMimeType: (Uri) -> String?,
  resolveDisplayName: (Uri) -> String?,
): SharedAttachmentSelection {
  val streamUris =
    when (action) {
      Intent.ACTION_SEND -> {
        listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
      }

      Intent.ACTION_SEND_MULTIPLE -> {
        IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
      }

      else -> {
        emptyList()
      }
    }
  val clipUris =
    intent.clipData
      ?.let { clip ->
        (0 until clip.itemCount).mapNotNull { index -> clip.getItemAt(index).uri }
      }.orEmpty()

  // Only provider-backed content URIs use the sender's temporary read grant. Rejecting file://
  // prevents an external intent from turning OpenClaw into a reader for its own private files.
  val validUris =
    (streamUris + clipUris)
      .filter { uri -> uri.scheme.equals(ContentResolver.SCHEME_CONTENT, ignoreCase = true) }
      .distinct()
  val fallbackMimeType =
    normalizeSharedAttachmentMimeType(intent.type)
      ?.takeIf(::isStageableSharedAttachmentMimeType)
  val resolved = mutableListOf<SharedAttachment>()
  var droppedCount = 0
  for ((index, uri) in validUris.withIndex()) {
    if (resolved.size >= MAX_SHARED_ATTACHMENT_COUNT) {
      droppedCount += validUris.size - index
      break
    }
    val providerMimeType =
      try {
        resolveSharedAttachmentMimeType(resolveMimeType(uri), resolveDisplayName(uri))
      } catch (_: Exception) {
        null
      }
    val mimeType = providerMimeType ?: fallbackMimeType
    val kind = sharedAttachmentKindForMimeType(mimeType)
    if (!isStageableSharedAttachmentMimeType(mimeType) || kind == null) {
      droppedCount += 1
      continue
    }
    resolved += SharedAttachment(uri = uri, kind = kind, mimeType = requireNotNull(mimeType))
  }
  return SharedAttachmentSelection(
    attachments = resolved,
    droppedCount = droppedCount,
  )
}

internal fun sharedAttachmentKindForMimeType(mimeType: String?): SharedAttachmentKind? {
  val normalized = normalizeSharedAttachmentMimeType(mimeType) ?: return null
  return when {
    normalized.startsWith("image/") -> SharedAttachmentKind.Image
    normalized.startsWith("audio/") -> SharedAttachmentKind.Audio
    normalized.startsWith("video/") -> SharedAttachmentKind.Video
    normalized in SHARED_ATTACHMENT_MIME_ALLOWLIST -> SharedAttachmentKind.Document
    else -> null
  }
}

internal fun isStageableSharedAttachmentMimeType(mimeType: String?): Boolean {
  val normalized = normalizeSharedAttachmentMimeType(mimeType) ?: return false
  val kind = sharedAttachmentKindForMimeType(normalized) ?: return false
  return kind == SharedAttachmentKind.Image || !normalized.endsWith("/*")
}

internal fun normalizeSharedAttachmentMimeType(mimeType: String?): String? =
  mimeType
    ?.substringBefore(';')
    ?.trim()
    ?.lowercase(Locale.US)
    ?.takeIf { it.isNotEmpty() }

private const val MAX_SHARED_ATTACHMENT_COUNT = 8
