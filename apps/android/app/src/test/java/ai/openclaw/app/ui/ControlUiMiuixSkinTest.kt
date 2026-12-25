package ai.openclaw.app.ui

import ai.openclaw.app.ui.design.clawColorsForTheme
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ControlUiMiuixSkinTest {
  @Test
  fun gatewayPageUrlJoinsBasePathAndSettingsRoute() {
    assertEquals(
      "https://gateway.example.com:8443/settings/appearance",
      controlUiGatewayPageUrl("https://gateway.example.com:8443/", "settings/appearance"),
    )
    assertEquals(
      "https://gateway.example.com:8443/openclaw/settings/security",
      controlUiGatewayPageUrl("https://gateway.example.com:8443/openclaw/", "/settings/security"),
    )
    assertEquals(
      "https://gateway.example.com/openclaw/settings/advanced",
      controlUiGatewayPageUrl("https://gateway.example.com/openclaw", "settings/advanced"),
    )
  }

  @Test
  fun gatewayIndexAssetIsServedFromTheBundledOrigin() {
    assertEquals("https://appassets.androidplatform.net", controlUiOriginRule(CONTROL_UI_GATEWAY_INDEX_URL))
  }

  @Test
  fun tokensCssCarriesPaletteInsetsAndBundledFonts() {
    val colors = clawColorsForTheme(dark = true, family = ai.openclaw.app.AppearanceThemeFamily.Claw, accentArgb = null)
    val css = controlUiMiuixTokensCss(colors, topInsetPx = 124, bottomInsetPx = 24)
    assertTrue(css.contains("--mx-canvas: #0e1015 !important;"))
    assertTrue(css.contains("--mx-surface: #161920 !important;"))
    assertTrue(css.contains("--mx-text: #f4f4f5 !important;"))
    assertTrue(css.contains("--mx-top-inset: 124px !important;"))
    assertTrue(css.contains("--mx-bottom-inset: 24px !important;"))
    assertTrue(css.contains("https://appassets.androidplatform.net/fonts/misans-regular.ttf"))
    assertTrue(css.contains("font-weight: 600"))
  }

  @Test
  fun styleScriptEmbedsCssAsAQuotedStringLiteral() {
    val css = "body::after{content:\"x\"}\n.t{color:red}"
    val script = controlUiMiuixStyleScript(css)
    assertTrue(script.contains("openclaw-miuix-css"))
    assertTrue(script.contains(JSONObject.quote(css)))
    assertFalse(script.contains("\nbody::after"))
  }

  @Test
  fun gatewayIndexAssetLinksToGatewayRoutesThroughTheNativeBridge() {
    val asset = File("src/main/assets/control-ui/gateway-index.html")
    assertTrue(asset.exists())
    val html = asset.readText()
    assertTrue(html.contains("OpenClawSettings"))
    assertTrue(html.contains("/settings/appearance"))
    assertTrue(html.contains("--mx-top-inset"))
    assertFalse(html.contains("__preview"))
    assertFalse(html.contains("preview-vt"))
  }
}
