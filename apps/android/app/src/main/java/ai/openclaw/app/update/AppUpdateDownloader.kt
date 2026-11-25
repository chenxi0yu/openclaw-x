package ai.openclaw.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
private const val UPDATE_DIR = "updates"
private const val PROGRESS_EMIT_INTERVAL_MS = 80L

/**
 * One in-app package download shown by the update sheet: the app owns progress
 * and the hand-off to the installer instead of leaving both to the system
 * downloader's notification.
 */
internal data class AppUpdateDownloadState(
  val running: Boolean = false,
  /** 0..1; zero while the response has no usable length yet. */
  val progress: Float = 0f,
  val downloadedBytes: Long = 0L,
  val totalBytes: Long? = null,
  /** Set once the package is complete and can be installed. */
  val apk: File? = null,
  /** User-facing failure text; the sheet offers a retry. */
  val failure: String? = null,
)

/**
 * Downloads a release APK into the cache and launches the system installer.
 *
 * Streamed to a `.part` file and renamed on completion so a half-written package
 * can never be handed to the installer. The state is Compose state owned by the
 * shell-level instance, which keeps progress alive across sheet recompositions.
 */
internal class AppUpdateDownloader(
  private val context: Context,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val client =
    OkHttpClient
      .Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .build()
  private var job: Job? = null

  var state by mutableStateOf(AppUpdateDownloadState())
    private set

  fun download(release: AppUpdateRelease) {
    val url = release.downloadUrl ?: return
    if (state.running) return
    job?.cancel()
    state = AppUpdateDownloadState(running = true)
    job =
      scope.launch {
        val dir = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
        val target = File(dir, apkDownloadFileName(url))
        // One package is enough: drop whatever an earlier attempt left behind.
        dir.listFiles()?.forEach { stale -> if (stale.name != target.name) stale.delete() }
        val part = File(dir, "${target.name}.part")
        try {
          part.delete()
          client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body
            val total = body.contentLength().takeIf { it > 0 }
            state = AppUpdateDownloadState(running = true, totalBytes = total)
            body.byteStream().use { input ->
              part.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var written = 0L
                var lastEmit = 0L
                while (true) {
                  val read = input.read(buffer)
                  if (read == -1) break
                  output.write(buffer, 0, read)
                  written += read
                  val now = System.currentTimeMillis()
                  if (now - lastEmit >= PROGRESS_EMIT_INTERVAL_MS) {
                    lastEmit = now
                    state =
                      AppUpdateDownloadState(
                        running = true,
                        progress = total?.let { (written.toFloat() / it).coerceIn(0f, 1f) } ?: 0f,
                        downloadedBytes = written,
                        totalBytes = total,
                      )
                  }
                }
              }
            }
          }
          if (!part.renameTo(target)) throw IOException("cannot finish the package")
          val size = target.length()
          state = AppUpdateDownloadState(progress = 1f, downloadedBytes = size, totalBytes = size, apk = target)
        } catch (cancelled: CancellationException) {
          part.delete()
          throw cancelled
        } catch (err: Throwable) {
          part.delete()
          state = AppUpdateDownloadState(failure = err.message?.takeIf(String::isNotBlank) ?: "下载失败")
        }
      }
  }

  fun cancel() {
    job?.cancel()
    job = null
    state = AppUpdateDownloadState()
  }

  /** Best-effort size probe for the sheet's version line; null when unavailable. */
  suspend fun probeSize(url: String): Long? =
    kotlinx.coroutines.withContext(Dispatchers.IO) {
      runCatching {
        client.newCall(Request.Builder().url(url).head().build()).execute().use { response ->
          if (!response.isSuccessful) return@use null
          response.body.contentLength().takeIf { it > 0 }
        }
      }.getOrNull()
    }

  fun canInstallPackages(): Boolean = context.packageManager.canRequestPackageInstalls()

  /** Hands the finished package to the system installer. */
  fun install(apk: File): Boolean =
    runCatching {
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
      val intent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(uri, APK_MIME_TYPE)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
    }.isSuccess

  /** Opens the per-app "install unknown apps" switch; installing needs it granted. */
  fun openInstallSettings() {
    runCatching {
      context.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    }
  }
}

/** Compact size for the update sheet: "46.2 MB", "1.2 GB". */
internal fun formatUpdateSize(bytes: Long): String {
  val mb = bytes / (1024.0 * 1024.0)
  return if (mb >= 1024) String.format(java.util.Locale.US, "%.1f GB", mb / 1024) else String.format(java.util.Locale.US, "%.1f MB", mb)
}