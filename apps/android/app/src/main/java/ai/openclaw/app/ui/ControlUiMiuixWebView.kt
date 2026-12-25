package ai.openclaw.app.ui

import ai.openclaw.app.NodeRuntime
import ai.openclaw.app.R
import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Control UI WebView wearing the app's Miuix skin: theme tokens + skin CSS are
 * injected at document start (before Control UI paints), MiSans is served from
 * bundled font resources, and the bundled gateway index page can ask native to
 * open a gateway settings detail page.
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
internal fun ControlUiMiuixWebView(
  page: NodeRuntime.GatewayControlPage,
  url: String,
  css: String,
  gatewayIndex: Boolean,
  backgroundArgb: Int,
  onScrollY: (Int) -> Unit,
  onOpenGatewayPage: (String, String) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val darkAppearance = LocalResolvedAppearanceIsDark.current
  var rendererGeneration by remember { mutableIntStateOf(0) }
  val currentOnScrollY by rememberUpdatedState(onScrollY)
  val currentOnOpenGatewayPage by rememberUpdatedState(onOpenGatewayPage)

  // A WebView reads prefers-color-scheme from the Context it was built with;
  // rebuilding on appearance, renderer loss, or a theme-token change keeps the
  // page and its injected CSS in lockstep with the app theme.
  key(darkAppearance, rendererGeneration, css) {
    AndroidView(
      modifier = modifier,
      factory = {
        val webView = WebView(controlUiWebViewContext(context, darkAppearance))
        configureControlUiWebView(webView)
        // The native tab capsule provides the scroll affordance; a WebView
        // scrollbar would fly across the screen during tab slide transitions.
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.setBackgroundColor(backgroundArgb)
        val assetLoader =
          WebViewAssetLoader
            .Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .addPathHandler("/fonts/", MiuixFontPathHandler(context))
            .build()
        val localResourceResolver: (android.net.Uri) -> WebResourceResponse? = { uri ->
          val path = uri.path
          if (path != null && path.startsWith(CONTROL_UI_MIUIX_FONT_PATH_PREFIX)) {
            val name = path.removePrefix(CONTROL_UI_MIUIX_FONT_PATH_PREFIX)
            controlUiMiuixFontResource(name)?.let { resId ->
              WebResourceResponse("font/ttf", null, context.resources.openRawResource(resId))
            }
          } else {
            null
          }
        }
        webView.webViewClient =
          ControlUiWebViewClient(
            page,
            assetLoader,
            localResourceResolver,
            onRendererGone = { rendererGeneration += 1 },
          )
        if (!gatewayIndex) {
          installGatewayAuthOrTokenSeed(webView, page, url, context)
          installLegacyWebViewCompatScript(webView, url)
        }
        installMiuixStyleScript(webView, url, css)
        if (gatewayIndex) {
          val mainHandler = Handler(Looper.getMainLooper())
          webView.addJavascriptInterface(
            object {
              @JavascriptInterface
              fun open(
                path: String,
                title: String,
              ) {
                mainHandler.post { currentOnOpenGatewayPage(path, title) }
              }
            },
            CONTROL_UI_GATEWAY_BRIDGE_NAME,
          )
        }
        // The listener outlives the view; report scroll so native chrome can
        // fade its centered title and materialize the glass button disc.
        webView.viewTreeObserver.addOnScrollChangedListener {
          val scrollY = webView.scrollY
          webView.post { currentOnScrollY(scrollY) }
        }
        webView.loadUrl(url)
        webView.post { currentOnScrollY(0) }
        webView
      },
      onRelease = { webView ->
        if (gatewayIndex) {
          webView.removeJavascriptInterface(CONTROL_UI_GATEWAY_BRIDGE_NAME)
        }
        (webView.webViewClient as? ControlUiWebViewClient)?.release(webView)
      },
    )
  }
}

private fun installMiuixStyleScript(
  webView: WebView,
  url: String,
  css: String,
) {
  if (css.isBlank()) return
  if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
  val originRule = controlUiOriginRule(url) ?: return
  WebViewCompat.addDocumentStartJavaScript(webView, controlUiMiuixStyleScript(css), setOf(originRule))
}

private fun installLegacyWebViewCompatScript(
  webView: WebView,
  url: String,
) {
  if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
  val originRule = controlUiOriginRule(url) ?: return
  WebViewCompat.addDocumentStartJavaScript(
    webView,
    controlUiLegacyWebViewCompatScript(),
    setOf(originRule),
  )
}

/**
 * Gateway Control UI pages connect through the app's normal browser flow
 * (client-generated device identity + shared token). Pages without a token
 * (password-only gateways) keep the legacy native auth payload.
 */
private fun installGatewayAuthOrTokenSeed(
  webView: WebView,
  page: NodeRuntime.GatewayControlPage,
  url: String,
  context: android.content.Context,
) {
  val seed = controlUiSessionTokenSeedScript(page)
  if (seed.isEmpty()) {
    installControlUiAuthScript(webView, page)
    return
  }
  if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
  val originRule = controlUiOriginRule(url) ?: return
  val identityCleanup = controlUiDetachAppDeviceIdentityScript(context)
  val script = if (identityCleanup.isEmpty()) seed else "$seed\n$identityCleanup"
  WebViewCompat.addDocumentStartJavaScript(webView, script, setOf(originRule))
}

/** Serves the bundled MiSans faces to WebView documents from font resources. */
private class MiuixFontPathHandler(
  private val context: Context,
) : WebViewAssetLoader.PathHandler {
  override fun handle(path: String): WebResourceResponse? {
    val resId =
      when (path.trimStart('/')) {
        "misans-regular.ttf" -> R.font.misans_regular
        "misans-medium.ttf" -> R.font.misans_medium
        "misans-semibold.ttf" -> R.font.misans_semibold
        "misans-bold.ttf" -> R.font.misans_bold
        else -> return null
      }
    return WebResourceResponse("font/ttf", null, context.resources.openRawResource(resId))
  }
}
