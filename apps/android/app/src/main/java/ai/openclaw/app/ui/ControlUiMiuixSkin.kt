package ai.openclaw.app.ui

import ai.openclaw.app.NodeRuntime
import ai.openclaw.app.ui.design.ClawColors
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import java.util.Locale
import org.json.JSONObject

/** Virtual host served by WebViewAssetLoader inside the gateway settings WebViews. */
internal const val CONTROL_UI_GATEWAY_ASSET_HOST = "appassets.androidplatform.net"

/** Local level-1 gateway settings menu bundled with the app. */
internal const val CONTROL_UI_GATEWAY_INDEX_URL =
  "https://$CONTROL_UI_GATEWAY_ASSET_HOST/assets/control-ui/gateway-index.html"

/** JS bridge exposed only to the bundled index page; opens a gateway settings detail. */
internal const val CONTROL_UI_GATEWAY_BRIDGE_NAME = "OpenClawSettings"

/** Bundled MiSans faces served to the asset-hosted index page. */
internal const val CONTROL_UI_MIUIX_FONT_ASSET_BASE_URL =
  "https://$CONTROL_UI_GATEWAY_ASSET_HOST/fonts"

/**
 * Gateway-origin path prefix intercepted locally for font requests: the gateway
 * Control UI's CSP only allows `font-src 'self' …`, so detail pages must load
 * MiSans through the gateway origin rather than the asset host.
 */
internal const val CONTROL_UI_MIUIX_FONT_PATH_PREFIX = "/assets/__openclaw_miuix_fonts/"

internal fun controlUiMiuixFontResource(name: String): Int? =
  when (name) {
    "misans-regular.ttf" -> ai.openclaw.app.R.font.misans_regular
    "misans-medium.ttf" -> ai.openclaw.app.R.font.misans_medium
    "misans-semibold.ttf" -> ai.openclaw.app.R.font.misans_semibold
    "misans-bold.ttf" -> ai.openclaw.app.R.font.misans_bold
    else -> null
  }

internal fun controlUiGatewayFontBaseUrl(baseUrl: String): String =
  "${controlUiOriginRule(baseUrl).orEmpty()}$CONTROL_UI_MIUIX_FONT_PATH_PREFIX".trimEnd('/')

/**
 * Mirrors Control UI's `gatewayOriginScope(gatewayUrl)` for the ws(s) gateway
 * URL derived from [baseUrl], so the seeded session token lands under the key
 * the app looks up when it loads settings.
 */
internal fun controlUiGatewayOriginScope(baseUrl: String): String {
  val wsUrl = baseUrl.replaceFirst("http", "ws")
  val uri = wsUrl.toUri()
  val scheme = uri.scheme ?: return wsUrl
  val authority = uri.authority ?: return wsUrl
  val path = uri.path?.takeIf { it.isNotEmpty() && it != "/" }?.trimEnd('/') ?: ""
  return "$scheme://$authority$path"
}

/**
 * Detaches the settings WebView from this app's paired device identity.
 *
 * Earlier builds copied the app's Ed25519 identity into the WebView's
 * localStorage. Control UI then connects under that same deviceId with
 * browser metadata (platform Linux), which makes the gateway demand a
 * metadata-upgrade re-approval for the app's device and rotate its device
 * tokens — wedging the native connection. Remove the copied identity once so
 * Control UI generates and persists its own separate browser device identity.
 */
internal fun controlUiDetachAppDeviceIdentityScript(context: Context): String {
  val identity =
    runCatching { ai.openclaw.app.gateway.DeviceIdentityStore(context).loadOrCreate() }.getOrNull()
      ?: return ""
  return """
    (() => {
      try {
        var raw = localStorage.getItem("openclaw-device-identity-v1");
        if (!raw) return;
        var parsed = JSON.parse(raw);
        if (parsed && parsed.deviceId === ${JSONObject.quote(identity.deviceId)}) {
          localStorage.removeItem("openclaw-device-identity-v1");
        }
      } catch (e) {}
    })();
  """.trimIndent()
}

/**
 * Seeds the gateway token into the sessionStorage slot Control UI reads its
 * credentials from, so the full app connects through its regular browser
 * device-identity flow (the native-auth shortcut skips device identity, which
 * the gateway rejects for Control UI clients).
 */
internal fun controlUiSessionTokenSeedScript(page: NodeRuntime.GatewayControlPage): String {
  val token = page.token?.takeIf { it.isNotBlank() } ?: return ""
  val key = "openclaw.control.token.v1:${controlUiGatewayOriginScope(page.baseUrl)}"
  return """
    (() => {
      try {
        sessionStorage.setItem(${JSONObject.quote(key)}, ${JSONObject.quote(token)});
      } catch (e) {}
    })();
  """.trimIndent()
}

/** Builds the gateway-served Control UI URL for a settings path relative to the gateway base. */
internal fun controlUiGatewayPageUrl(baseUrl: String, path: String): String {
  val builder = baseUrl.trimEnd('/').toUri().buildUpon().clearQuery().fragment(null)
  path.trim('/').split('/').filter { it.isNotBlank() }.forEach(builder::appendPath)
  return builder.build().toString()
}

internal fun loadControlUiMiuixSkinCss(context: Context): String =
  context.assets.open("control-ui/miuix.css").bufferedReader().use { it.readText() }

/**
 * App-theme bridge for the injected Miuix skin: MiSans faces come from bundled
 * font resources served through the asset loader, and every colour follows the
 * active ClawTheme so theme families and accent picks carry into the WebView.
 * `topInset`/`bottomInset` carry the native chrome heights in CSS pixels.
 */
internal fun controlUiMiuixTokensCss(
  colors: ClawColors,
  topInsetPx: Int,
  bottomInsetPx: Int,
  fontBaseUrl: String = CONTROL_UI_MIUIX_FONT_ASSET_BASE_URL,
  blurHeightPx: Int = topInsetPx,
): String =
  buildString {
    fun face(name: String, weight: Int) {
      appendLine(
        "@font-face { font-family: \"MiSans\"; src: url(\"$fontBaseUrl/$name.ttf\") format(\"truetype\"); font-weight: $weight; font-display: swap; }",
      )
    }
    face("misans-regular", 400)
    face("misans-medium", 500)
    face("misans-semibold", 600)
    face("misans-bold", 700)
    appendLine(":root {")
    fun token(name: String, value: Color) {
      appendLine("  --mx-$name: ${value.cssHex()} !important;")
    }
    token("canvas", colors.canvas)
    token("surface", colors.surface)
    token("surface-raised", colors.surfaceRaised)
    token("surface-pressed", colors.surfacePressed)
    token("accent", colors.accent)
    token("accent-soft", colors.accentSoft)
    token("accent-border", colors.accentBorder)
    token("border", colors.border)
    token("border-strong", colors.borderStrong)
    token("text", colors.text)
    token("text-muted", colors.textMuted)
    token("text-subtle", colors.textSubtle)
    token("primary", colors.primary)
    token("primary-text", colors.primaryText)
    token("secondary", colors.secondary)
    token("success", colors.success)
    token("warning", colors.warning)
    token("danger", colors.danger)
    token("danger-soft", colors.dangerSoft)
    token("code-bg", colors.codeBg)
    token("code-border", colors.codeBorder)
    appendLine("  --mx-top-inset: ${topInsetPx}px !important;")
    appendLine("  --mx-top-blur-height: ${blurHeightPx}px !important;")
    appendLine("  --mx-bottom-inset: ${bottomInsetPx}px !important;")
    appendLine("}")
  }

/**
 * Compatibility shims for older Android System WebViews that lack CSS anchor
 * positioning and the Popover API. Control UI gates its boot on both; its
 * settings surfaces still work without them, so shim just enough to get booted
 * on devices like MuMu (Chromium 110). Modern WebViews skip this entirely.
 */
internal fun controlUiLegacyWebViewCompatScript(): String =
  """
  (() => {
    try {
      if (typeof CSS === "undefined" || typeof CSS.supports !== "function") return;
      var nativeSupports = CSS.supports.bind(CSS);
      var hasAnchor = false;
      try { hasAnchor = nativeSupports("anchor-name: --a"); } catch (e) {}
      if (hasAnchor) return;
      if (typeof Uint8Array.prototype.toHex !== "function") {
        Uint8Array.prototype.toHex = function () {
          var out = "";
          for (var i = 0; i < this.length; i++) out += (this[i] < 16 ? "0" : "") + this[i].toString(16);
          return out;
        };
        Uint8Array.fromHex = function (hex) {
          if (hex.length % 2 !== 0) throw new SyntaxError("Invalid hex string");
          var out = new Uint8Array(hex.length / 2);
          for (var i = 0; i < out.length; i++) {
            var byte = parseInt(hex.slice(i * 2, i * 2 + 2), 16);
            if (Number.isNaN(byte)) throw new SyntaxError("Invalid hex string");
            out[i] = byte;
          }
          return out;
        };
      }
      if (typeof Uint8Array.prototype.toBase64 !== "function") {
        Uint8Array.prototype.toBase64 = function (options) {
          var opts = options || {};
          var base = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
          var table = (opts.alphabet === "base64url" ? base + "-_" : base + "+/").split("");
          var omitPadding = opts.omitPadding === true;
          var out = "";
          var len = this.length;
          for (var i = 0; i < len; i += 3) {
            var b0 = this[i];
            var b1 = i + 1 < len ? this[i + 1] : 0;
            var b2 = i + 2 < len ? this[i + 2] : 0;
            out += table[b0 >> 2] + table[((b0 & 3) << 4) | (b1 >> 4)];
            if (i + 1 < len) out += table[((b1 & 15) << 2) | (b2 >> 6)]; else if (!omitPadding) out += "=";
            if (i + 2 < len) out += table[b2 & 63]; else if (!omitPadding) out += "=";
          }
          return out;
        };
        Uint8Array.fromBase64 = function (input, options) {
          var opts = options || {};
          var base = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
          var symbols = opts.alphabet === "base64url" ? base + "-_" : base + "+/";
          var clean = String(input).replace(/=+$/, "");
          var bits = 0;
          var value = 0;
          var out = [];
          for (var i = 0; i < clean.length; i++) {
            var idx = symbols.indexOf(clean[i]);
            if (idx < 0) throw new SyntaxError("Invalid base64 string");
            value = (value << 6) | idx;
            bits += 6;
            if (bits >= 8) {
              bits -= 8;
              out.push((value >> bits) & 255);
            }
          }
          return new Uint8Array(out);
        };
        Uint8Array.prototype.setFromBase64 = function (input, options) {
          var bytes = Uint8Array.fromBase64(input, options);
          var count = Math.min(bytes.length, this.length);
          this.set(bytes.subarray(0, count));
          return { read: String(input).length, written: count };
        };
      }
      if (typeof URL.parse !== "function") {
        URL.parse = function (value, base) {
          try { return base === undefined ? new URL(value) : new URL(value, base); } catch (e) { return null; }
        };
      }
      if (typeof URL.canParse !== "function") {
        URL.canParse = function (value, base) {
          try { base === undefined ? new URL(value) : new URL(value, base); return true; } catch (e) { return false; }
        };
      }
      if (typeof Promise.withResolvers !== "function") {
        Promise.withResolvers = function () {
          var resolvePromise, rejectPromise;
          var promise = new Promise(function (resolve, reject) { resolvePromise = resolve; rejectPromise = reject; });
          return { promise: promise, resolve: resolvePromise, reject: rejectPromise };
        };
      }
      if (typeof Promise.try !== "function") {
        Promise.try = function (fn) {
          var args = Array.prototype.slice.call(arguments, 1);
          return new Promise(function (resolve) { resolve(fn.apply(null, args)); });
        };
      }
      if (typeof Object.groupBy !== "function") {
        Object.groupBy = function (items, callback) {
          var result = Object.create(null);
          var index = 0;
          for (var item of items) {
            var key = callback(item, index++);
            (result[key] = result[key] || []).push(item);
          }
          return result;
        };
      }
      if (typeof Map.groupBy !== "function") {
        Map.groupBy = function (items, callback) {
          var result = new Map();
          var index = 0;
          for (var item of items) {
            var key = callback(item, index++);
            if (!result.has(key)) result.set(key, []);
            result.get(key).push(item);
          }
          return result;
        };
      }
      if (typeof Array.fromAsync !== "function") {
        Array.fromAsync = async function (items) {
          var out = [];
          for await (var item of items) out.push(item);
          return out;
        };
      }
      if (typeof Set.prototype.union !== "function") {
        Set.prototype.union = function (other) { var out = new Set(this); for (var v of other) out.add(v); return out; };
        Set.prototype.intersection = function (other) { var out = new Set(); for (var v of other) if (this.has(v)) out.add(v); return out; };
        Set.prototype.difference = function (other) { var out = new Set(this); for (var v of other) out.delete(v); return out; };
        Set.prototype.isSubsetOf = function (other) { for (var v of this) if (!other.has(v)) return false; return true; };
        Set.prototype.isSupersetOf = function (other) { for (var v of other) if (!this.has(v)) return false; return true; };
        Set.prototype.isDisjointFrom = function (other) { for (var v of this) if (other.has(v)) return false; return true; };
      }
      if (typeof String.prototype.isWellFormed !== "function") {
        String.prototype.isWellFormed = function () { try { encodeURIComponent(this); return true; } catch (e) { return false; } };
        String.prototype.toWellFormed = function () { return String(this); };
      }
      if (typeof AbortSignal.any !== "function") {
        AbortSignal.any = function (signals) {
          var controller = new AbortController();
          for (var signal of signals) {
            if (signal.aborted) { controller.abort(signal.reason); return controller.signal; }
            signal.addEventListener("abort", function () { controller.abort(signal.reason); }, { once: true });
          }
          return controller.signal;
        };
      }
      CSS.supports = function () {
        var query = Array.prototype.map.call(arguments, String).join(" ");
        if (/anchor-name|position-anchor|position-area/.test(query)) return true;
        return nativeSupports.apply(null, arguments);
      };
      var popoverCss = "[popover]:not([popover-open]){display:none !important;}";
      var rewritePopover = function (selector) {
        return typeof selector === "string" ? selector.split(":popover-open").join("[popover-open]") : selector;
      };
      try {
        var elProto = Element.prototype;
        var elMatches = elProto.matches;
        elProto.matches = function (selector) { return elMatches.call(this, rewritePopover(selector)); };
        var elClosest = elProto.closest;
        elProto.closest = function (selector) { return elClosest.call(this, rewritePopover(selector)); };
        var elQuery = elProto.querySelector;
        elProto.querySelector = function (selector) { return elQuery.call(this, rewritePopover(selector)); };
        var elQueryAll = elProto.querySelectorAll;
        elProto.querySelectorAll = function (selector) { return elQueryAll.call(this, rewritePopover(selector)); };
        var docQuery = Document.prototype.querySelector;
        Document.prototype.querySelector = function (selector) { return docQuery.call(this, rewritePopover(selector)); };
        var docQueryAll = Document.prototype.querySelectorAll;
        Document.prototype.querySelectorAll = function (selector) { return docQueryAll.call(this, rewritePopover(selector)); };
        var fragQuery = DocumentFragment.prototype.querySelector;
        DocumentFragment.prototype.querySelector = function (selector) { return fragQuery.call(this, rewritePopover(selector)); };
        var fragQueryAll = DocumentFragment.prototype.querySelectorAll;
        DocumentFragment.prototype.querySelectorAll = function (selector) { return fragQueryAll.call(this, rewritePopover(selector)); };
      } catch (e) {}
      var proto = HTMLElement.prototype;
      if (typeof proto.showPopover !== "function") {
        var setOpen = function (el, open) {
          if (open) el.setAttribute("popover-open", ""); else el.removeAttribute("popover-open");
          el.dispatchEvent(new Event("toggle"));
        };
        proto.showPopover = function () { if (!this.hasAttribute("popover-open")) setOpen(this, true); };
        proto.hidePopover = function () { if (this.hasAttribute("popover-open")) setOpen(this, false); };
        proto.togglePopover = function (force) {
          var open = force === undefined ? !this.hasAttribute("popover-open") : Boolean(force);
          if (open) this.showPopover(); else this.hidePopover();
          return open;
        };
      }
      var inject = function (root) {
        try {
          var style = document.createElement("style");
          style.setAttribute("data-openclaw-legacy-popover", "");
          style.textContent = popoverCss;
          root.appendChild(style);
        } catch (e) {}
      };
      var attachShadow = Element.prototype.attachShadow;
      if (typeof attachShadow === "function") {
        Element.prototype.attachShadow = function (init) {
          var root = attachShadow.call(this, init);
          inject(root);
          return root;
        };
      }
      var addDocumentStyle = function () {
        if (document.head && !document.querySelector("style[data-openclaw-legacy-popover]")) {
          inject(document.head);
        }
      };
      if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", addDocumentStyle, { once: true });
      } else {
        addDocumentStyle();
      }
      // Legacy native <select> fallback: Android 15 with old WebViews cannot
      // open the platform select popup (WindowManager rejects the detached
      // window), so render a small listbox menu in the page instead.
      var ocLegacySelectMenu = null;
      var ocCloseLegacySelect = function () {
        if (ocLegacySelectMenu) {
          ocLegacySelectMenu.remove();
          ocLegacySelectMenu = null;
        }
        document.removeEventListener("pointerdown", ocLegacySelectOutside, true);
        window.removeEventListener("resize", ocCloseLegacySelect);
        window.removeEventListener("scroll", ocLegacySelectScroll, true);
      };
      var ocLegacySelectScroll = function (ev) {
        if (
          ocLegacySelectMenu &&
          ev.target !== ocLegacySelectMenu &&
          !ocLegacySelectMenu.contains(ev.target)
        ) {
          ocCloseLegacySelect();
        }
      };
      var ocLegacySelectOutside = function (ev) {
        if (ocLegacySelectMenu && !ocLegacySelectMenu.contains(ev.target)) ocCloseLegacySelect();
      };
      var ocOpenLegacySelect = function (sel) {
        ocCloseLegacySelect();
        var vw = window.innerWidth || document.documentElement.clientWidth;
        var vh = window.innerHeight || document.documentElement.clientHeight;
        var r = sel.getBoundingClientRect();
        var menu = document.createElement("div");
        menu.className = "oc-legacy-select-menu";
        menu.setAttribute("role", "listbox");
        for (var i = 0; i < sel.options.length; i++) {
          var row = document.createElement("div");
          row.className = "oc-legacy-select-menu__option";
          row.setAttribute("role", "option");
          row.setAttribute("aria-selected", i === sel.selectedIndex ? "true" : "false");
          row.textContent = (sel.options[i].textContent || "").trim();
          row.addEventListener(
            "click",
            (function (option, index) {
              return function (ev) {
                ev.preventDefault();
                ev.stopPropagation();
                ocCloseLegacySelect();
                if (sel.selectedIndex !== index) {
                  sel.selectedIndex = index;
                  sel.dispatchEvent(new Event("input", { bubbles: true }));
                  sel.dispatchEvent(new Event("change", { bubbles: true }));
                }
              };
            })(sel.options[i], i),
          );
          menu.appendChild(row);
        }
        document.body.appendChild(menu);
        var margin = 8;
        var width = Math.max(Math.max(r.width, 190), 190);
        menu.style.width = Math.min(width, vw - margin * 2) + "px";
        var menuH = menu.offsetHeight;
        var spaceBelow = vh - margin - (r.bottom + 4);
        var spaceAbove = r.top - 4 - margin;
        var placeBelow = spaceBelow >= menuH || spaceBelow >= spaceAbove;
        var avail = Math.max(96, Math.min(360, placeBelow ? spaceBelow : spaceAbove));
        menu.style.maxHeight = avail + "px";
        menuH = menu.offsetHeight;
        var top = placeBelow ? r.bottom + 4 : r.top - 4 - menuH;
        var left = Math.max(margin, Math.min(r.left, Math.max(margin, vw - margin - menu.offsetWidth)));
        menu.style.left = Math.round(left) + "px";
        menu.style.top = Math.round(Math.max(margin, top)) + "px";
        ocLegacySelectMenu = menu;
        window.addEventListener("resize", ocCloseLegacySelect);
        window.addEventListener("scroll", ocLegacySelectScroll, true);
        setTimeout(function () {
          if (ocLegacySelectMenu === menu) {
            document.addEventListener("pointerdown", ocLegacySelectOutside, true);
          }
        }, 0);
      };
      document.addEventListener(
        "click",
        function (ev) {
          var t = ev.target;
          var sel = t && t.closest ? t.closest("select") : null;
          if (!sel || sel.multiple || sel.disabled || (sel.size && sel.size > 1)) return;
          ev.preventDefault();
          ev.stopPropagation();
          ocOpenLegacySelect(sel);
        },
        true,
      );
      // Legacy overlay placement: Control UI's popovers and pickers rely on
      // CSS anchor positioning (Chromium 120+). On older WebViews, place open
      // overlays next to their trigger by hand so they are not left at their
      // static position, overflowing the viewport.
      var ocOverlayPosition = function () {
        try {
          var vw = window.innerWidth || document.documentElement.clientWidth;
          var vh = window.innerHeight || document.documentElement.clientHeight;
          var list = document.querySelectorAll(".oc-overlay[popover-open]");
          for (var i = 0; i < list.length; i++) {
            var el = list[i];
            if (!el.getClientRects().length) continue;
            var contentId = el.getAttribute("data-menu-content") || "";
            var trigger = contentId
              ? document.querySelector('[data-menu-trigger="' + contentId + '"]')
              : null;
            if (!trigger && contentId) trigger = document.getElementById(contentId + "-trigger");
            if (!trigger && el.id) {
              trigger = document.querySelector('[aria-controls="' + el.id + '"]');
            }
            if (!trigger || trigger === el || trigger.contains(el)) continue;
            var r = trigger.getBoundingClientRect();
            var margin = 8;
            var gap = 4;
            var placement = el.getAttribute("data-placement") || "bottom-start";
            var picker = el.classList.contains("picker-select__menu");
            var maxOuterWidth = Math.max(120, vw - margin * 2);
            if (picker) {
              if (el.closest(".agent-overview")) {
                var anchorWidth = Math.max(
                  120,
                  Math.min(Math.max(r.width, 232), maxOuterWidth),
                );
                el.style.width = anchorWidth + "px";
                el.style.maxWidth = anchorWidth + "px";
              } else {
                el.style.maxWidth = maxOuterWidth + "px";
              }
            }
            var wantTop = placement.indexOf("top") === 0;
            var spaceBelow = vh - margin - (r.bottom + gap);
            var spaceAbove = r.top - gap - margin;
            var maxHeight = picker ? 400 : 420;
            var placeTop = wantTop
              ? (spaceAbove >= 120 || spaceAbove >= spaceBelow)
              : (spaceBelow < 160 && spaceAbove > spaceBelow);
            var avail = Math.max(96, Math.min(maxHeight, placeTop ? spaceAbove : spaceBelow));
            el.style.maxHeight = avail + "px";
            el.style.margin = "0";
            var menuW = el.offsetWidth;
            var menuH = el.offsetHeight;
            var left;
            if (placement.indexOf("end") >= 0) left = r.right - menuW;
            else if (placement.indexOf("center") >= 0) left = r.left + (r.width - menuW) / 2;
            else left = r.left;
            left = Math.max(margin, Math.min(left, Math.max(margin, vw - margin - menuW)));
            var top = placeTop ? r.top - gap - menuH : r.bottom + gap;
            top = Math.max(margin, Math.min(top, Math.max(margin, vh - margin - menuH)));
            el.style.left = Math.round(left) + "px";
            el.style.top = Math.round(top) + "px";
          }
        } catch (e) {}
      };
      var ocScheduleOverlayPosition = function () {
        if (ocScheduleOverlayPosition.queued) return;
        ocScheduleOverlayPosition.queued = true;
        var run = function () {
          ocScheduleOverlayPosition.queued = false;
          ocOverlayPosition();
        };
        if (typeof requestAnimationFrame === "function") requestAnimationFrame(run);
        else setTimeout(run, 16);
      };
      document.addEventListener("toggle", ocScheduleOverlayPosition, true);
      window.addEventListener("resize", ocScheduleOverlayPosition);
      window.addEventListener("scroll", ocScheduleOverlayPosition, true);
      try {
        new MutationObserver(ocScheduleOverlayPosition).observe(document.documentElement, {
          subtree: true,
          childList: true,
          attributes: true,
          attributeFilter: ["popover-open", "data-placement", "data-phase", "hidden"],
        });
      } catch (e) {}
      ocScheduleOverlayPosition();
    } catch (e) {}
  })();
  """.trimIndent()

/** Document-start script that appends the skin stylesheet before first paint. */
internal fun controlUiMiuixStyleScript(css: String): String {
  val quoted = JSONObject.quote(css)
  return """
    (() => {
      try {
        const apply = () => {
          if (document.getElementById("openclaw-miuix-css")) return;
          const style = document.createElement("style");
          style.id = "openclaw-miuix-css";
          style.textContent = $quoted;
          (document.head || document.documentElement).appendChild(style);
        };
        if (document.documentElement) apply();
        document.addEventListener("DOMContentLoaded", apply, { once: true });
      } catch (e) {}
    })();
  """.trimIndent()
}

private fun Color.cssHex(): String {
  val argb = toArgb()
  val red = (argb shr 16) and 0xFF
  val green = (argb shr 8) and 0xFF
  val blue = argb and 0xFF
  val alpha = (argb ushr 24) and 0xFF
  return if (alpha == 0xFF) {
    String.format(Locale.US, "#%02x%02x%02x", red, green, blue)
  } else {
    String.format(Locale.US, "rgba(%d, %d, %d, %.3f)", red, green, blue, alpha / 255f)
  }
}
