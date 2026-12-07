package ai.openclaw.app.ui.chat

import ai.openclaw.app.GatewayAssistantMedia
import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

internal data class DocumentPreviewTheme(
  val dark: Boolean,
  val canvas: String,
  val text: String,
  val muted: String,
  val subtle: String,
  val surface: String,
  val border: String,
  val accent: String,
) {
  fun toJson(): JSONObject =
    JSONObject()
      .put("dark", dark)
      .put("canvas", canvas)
      .put("text", text)
      .put("muted", muted)
      .put("subtle", subtle)
      .put("surface", surface)
      .put("border", border)
      .put("accent", accent)
}

/**
 * One WebView per previewed file. The document bytes stay on the Kotlin side
 * and are pulled in chunks by the viewer script, so multi-megabyte OOXML files
 * never have to be encoded into a single JavaScript string.
 */
@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
@Composable
internal fun DocumentPreviewWebView(
  media: GatewayAssistantMedia,
  format: String,
  theme: DocumentPreviewTheme,
  pdfPages: List<String> = emptyList(),
  backgroundColor: Int = android.graphics.Color.TRANSPARENT,
  modifier: Modifier = Modifier,
  onScrolled: (Boolean) -> Unit = {},
) {
  val currentOnScrolled by rememberUpdatedState(onScrolled)
  val bridge = remember(media, pdfPages) {
    DocumentPreviewBridge(
      bytes = media.bytes,
      pdfPages = pdfPages,
      onScrolled = { currentOnScrolled(it) },
    )
  }
  val themeJson = remember(theme) { theme.toJson().toString() }
  val documentJson = remember(media, format) {
    JSONObject()
      .put("format", format)
      .put("name", media.fileName)
      .put("mimeType", media.mimeType.orEmpty())
      .toString()
  }
  AndroidView(
    modifier = modifier,
    factory = { context ->
      val assetLoader =
        WebViewAssetLoader
          .Builder()
          .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
          .build()
      WebView(context).apply {
        layoutParams =
          android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
          )
        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = false
          allowFileAccess = false
          allowContentAccess = false
          setAllowFileAccessFromFileURLs(false)
          setAllowUniversalAccessFromFileURLs(false)
          setSupportZoom(true)
          builtInZoomControls = true
          displayZoomControls = false
          // Honor the device-width viewport meta and fit the page at 100% so a
          // horizontal drag cannot shift the document at rest. Pinch zoom still
          // works once the reader zooms in.
          loadWithOverviewMode = true
          useWideViewPort = true
          cacheMode = WebSettings.LOAD_NO_CACHE
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          javaScriptCanOpenWindowsAutomatically = false
          setSupportMultipleWindows(false)
        }
        addJavascriptInterface(bridge, DocumentPreviewBridge.NAME)
        setBackgroundColor(backgroundColor)
        isHorizontalScrollBarEnabled = false
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        var pageReady = false
        var opened = false
        webViewClient =
          object : WebViewClient() {
            override fun shouldInterceptRequest(
              view: WebView,
              request: WebResourceRequest,
            ): WebResourceResponse? {
              if (request.url.host == "appassets.androidplatform.net") {
                return assetLoader.shouldInterceptRequest(request.url)
              }
              // Preview documents are local-only; everything outside the bundled
              // assets is dropped instead of reaching the network.
              return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), null)
            }

            override fun onPageFinished(
              view: WebView,
              url: String,
            ) {
              pageReady = true
              if (opened) return
              opened = true
              val script =
                "window.OpenClawPreview && window.OpenClawPreview.open(" +
                  "$documentJson, $themeJson, ${pdfPages.size});"
              view.evaluateJavascript(script, null)
            }
          }
        viewTreeObserver.addOnScrollChangedListener {
          // Decouple the snapshot draw from the scroll callback itself.
          post { currentOnScrolled(scrollY > 12) }
        }
        loadUrl("https://appassets.androidplatform.net/assets/document-preview/viewer.html")
      }
    },
    onRelease = { webView ->
      webView.removeJavascriptInterface(DocumentPreviewBridge.NAME)
      webView.stopLoading()
      webView.loadUrl("about:blank")
      webView.destroy()
    },
  )
}

private class DocumentPreviewBridge(
  private val bytes: ByteArray,
  private val pdfPages: List<String>,
  private val onScrolled: (Boolean) -> Unit,
) {
  private val mainHandler = Handler(Looper.getMainLooper())

  @JavascriptInterface
  fun byteSize(): Int = bytes.size

  @JavascriptInterface
  fun readChunk(
    offset: Int,
    length: Int,
  ): String {
    if (offset < 0 || length <= 0 || offset >= bytes.size) return ""
    val end = (offset + length).coerceAtMost(bytes.size)
    return Base64.encodeToString(bytes, offset, end - offset, Base64.NO_WRAP)
  }

  @JavascriptInterface
  fun pageCount(): Int = pdfPages.size

  @JavascriptInterface
  fun page(index: Int): String = pdfPages.getOrNull(index).orEmpty()

  @JavascriptInterface
  fun scrolled(value: Boolean) {
    mainHandler.post { onScrolled(value) }
  }

  @JavascriptInterface
  fun log(message: String) {
    android.util.Log.i("DocPreview", message.take(4000))
  }


  companion object {
    const val NAME = "OpenClawAndroid"
  }
}
