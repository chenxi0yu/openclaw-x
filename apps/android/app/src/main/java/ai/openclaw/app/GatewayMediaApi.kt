package ai.openclaw.app

import ai.openclaw.app.gateway.GatewayTlsParams
import ai.openclaw.app.gateway.buildGatewayTlsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Hard cap for documents opened in the in-app preview. */
internal const val MAX_ASSISTANT_MEDIA_BYTES = 64L * 1024 * 1024

/**
 * Raw bytes of one agent-produced file, fetched through the Gateway's
 * authenticated assistant-media route. The workspace preview RPC caps files at
 * 256 KiB and rejects binary types, so document previews use this route.
 */
internal data class GatewayAssistantMedia(
  val bytes: ByteArray,
  val mimeType: String?,
  val fileName: String,
)

/** Gateway-served assistant media; the token stays in the header, never in the URL. */
internal suspend fun fetchGatewayAssistantMedia(
  page: NodeRuntime.GatewayControlPage,
  sourcePath: String,
  agentId: String,
  sessionKey: String? = null,
): GatewayAssistantMedia {
  val baseUrl =
    page.baseUrl.toHttpUrlOrNull()
      ?: throw IllegalStateException("gateway HTTP origin unavailable")
  val url =
    baseUrl
      .newBuilder()
      .addPathSegment("__openclaw__")
      .addPathSegment("assistant-media")
      .addQueryParameter("source", sourcePath)
      .addQueryParameter("agentId", agentId)
      .apply {
        sessionKey?.trim()?.takeIf(String::isNotEmpty)?.let { addQueryParameter("sessionKey", it) }
      }.build()
  return fetchGatewayMedia(page, url, mediaFileName(sourcePath))
}

/**
 * Fetches an attachment part through the URL the Gateway put on it. Newer
 * Gateways replace `MEDIA:` lines with attachment parts, so the reply no longer
 * carries a workspace path to rebuild a route from.
 */
internal suspend fun fetchGatewayAssistantMediaUrl(
  page: NodeRuntime.GatewayControlPage,
  mediaUrl: String,
  fileName: String,
): GatewayAssistantMedia {
  val target = mediaUrl.trim()
  val url =
    target.toHttpUrlOrNull()
      ?: page.baseUrl.toHttpUrlOrNull()?.resolve(target)
      ?: throw IllegalStateException("附件链接无法解析。")
  return fetchGatewayMedia(page, url, mediaFileName(fileName))
}

private suspend fun fetchGatewayMedia(
  page: NodeRuntime.GatewayControlPage,
  url: HttpUrl,
  fileName: String,
): GatewayAssistantMedia =
  withContext(Dispatchers.IO) {
    val request =
      Request
        .Builder()
        .url(url)
        .header("Accept", "*/*")
        .apply {
          val bearer = page.token?.trim()?.takeIf(String::isNotEmpty) ?: page.password?.trim()?.takeIf(String::isNotEmpty)
          if (bearer != null) header("Authorization", "Bearer $bearer")
        }.build()
    try {
      assistantMediaHttpClient(page).newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          throw IllegalStateException(assistantMediaFailureText(response.code))
        }
        val length = response.body.contentLength()
        if (length > MAX_ASSISTANT_MEDIA_BYTES) {
          throw IllegalStateException("文件太大，无法预览。")
        }
        val bytes = response.body.bytes()
        if (bytes.size > MAX_ASSISTANT_MEDIA_BYTES) {
          throw IllegalStateException("文件太大，无法预览。")
        }
        GatewayAssistantMedia(
          bytes = bytes,
          mimeType = response.header("Content-Type")?.substringBefore(';')?.trim()?.takeIf(String::isNotEmpty),
          fileName = fileName,
        )
      }
    } catch (err: IOException) {
      throw IllegalStateException("读取文件失败：${err.message ?: "网络错误"}")
    }
  }

private val WINDOWS_ABSOLUTE_PATH = Regex("^[A-Za-z]:[\\\\/]")

/**
 * `MEDIA:` lines and attachment labels may name a workspace-relative file; the
 * assistant-media route only serves absolute paths and answers 404 for a bare
 * label, so a relative path is anchored on the agent's workspace root.
 */
internal fun resolveAssistantMediaSource(
  sourcePath: String,
  workspace: String?,
): String {
  val path = sourcePath.trim()
  if (path.startsWith("/") || path.startsWith("~") || WINDOWS_ABSOLUTE_PATH.containsMatchIn(path)) return path
  val root = workspace?.trim()?.trimEnd('/')?.takeIf(String::isNotEmpty) ?: return path
  return "$root/${path.removePrefix("./")}"
}

private fun mediaFileName(path: String): String =
  path.substringAfterLast('/').substringAfterLast('\\').ifEmpty { "文件" }

private fun assistantMediaFailureText(code: Int): String =
  when (code) {
    401, 403 -> "网关拒绝了这次读取（登录已失效，HTTP $code）。"
    404 -> "网关找不到这个文件（可能已删除，或不在这个 agent 的工作区，HTTP 404）。"
    else -> "网关返回 HTTP $code。"
  }

private fun assistantMediaHttpClient(page: NodeRuntime.GatewayControlPage): OkHttpClient {
  val fingerprint = page.tlsFingerprintSha256?.trim()?.takeIf(String::isNotEmpty)
  val builder =
    OkHttpClient
      .Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .callTimeout(120, TimeUnit.SECONDS)
      .followRedirects(false)
      .followSslRedirects(false)
  if (fingerprint != null) {
    val tls =
      buildGatewayTlsConfig(
        GatewayTlsParams(
          required = true,
          expectedFingerprint = fingerprint,
          allowTOFU = false,
          stableId = "assistant-media",
        ),
      )
    if (tls != null) {
      builder.sslSocketFactory(tls.sslSocketFactory, tls.trustManager)
      builder.hostnameVerifier(tls.hostnameVerifier)
    }
  }
  return builder.build()
}
