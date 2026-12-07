/* OpenClaw in-app document viewer. Runs entirely from bundled assets. */
(function () {
  "use strict";

  var bridge = window.OpenClawAndroid;
  var app = document.getElementById("app");
  var CHUNK = 48 * 1024;
  var NS_A = "http://schemas.openxmlformats.org/drawingml/2006/main";
  var NS_P = "http://schemas.openxmlformats.org/presentationml/2006/main";
  var NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
  var NS_REL = "http://schemas.openxmlformats.org/package/2006/relationships";

  // WebView's View.onScrollChanged does not fire for Chromium's internal
  // document scrolling, so the page reports scroll state itself.
  function reportScroll() {
    try {
      var y = window.scrollY || document.documentElement.scrollTop || 0;
      if (bridge && bridge.scrolled) bridge.scrolled(y > 12);
    } catch (err) {
      /* best-effort */
    }
  }
  window.addEventListener("scroll", reportScroll, { passive: true });

  function log(message) {
    try {
      if (bridge && bridge.log) bridge.log(String(message).slice(0, 4000));
    } catch (_) {
      /* logging is best-effort */
    }
  }

  window.onerror = function (message, source, line, column) {
    log("js error: " + message + " @" + line + ":" + column);
  };

  function escapeHtml(value) {
    return String(value == null ? "" : value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function status(message) {
    app.innerHTML = '<div id="status">' + escapeHtml(message) + "</div>";
  }

  function applyTheme(theme) {
    if (!theme) return;
    var root = document.documentElement;
    root.style.setProperty("--canvas", theme.canvas || "#ffffff");
    root.style.setProperty("--text", theme.text || "#1b1d21");
    root.style.setProperty("--muted", theme.muted || "#6a7280");
    root.style.setProperty("--subtle", theme.subtle || "#9aa2ad");
    root.style.setProperty("--surface", theme.surface || "#f4f5f7");
    root.style.setProperty("--border", theme.border || "#e3e5e9");
    root.style.setProperty("--accent", theme.accent || "#d33a2f");
    root.setAttribute("data-theme", theme.dark ? "dark" : "light");
  }

  function base64ToBytes(base64) {
    var binary = atob(base64);
    var out = new Uint8Array(binary.length);
    for (var i = 0; i < binary.length; i++) out[i] = binary.charCodeAt(i);
    return out;
  }

  function readBytes() {
    var total = bridge.byteSize();
    var out = new Uint8Array(total);
    var offset = 0;
    while (offset < total) {
      var chunk = bridge.readChunk(offset, CHUNK);
      if (!chunk) break;
      var bytes = base64ToBytes(chunk);
      out.set(bytes, offset);
      offset += bytes.length;
    }
    return offset === total ? out : out.subarray(0, offset);
  }

  function bytesArrayBuffer(bytes) {
    return bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength);
  }

  function decodeUtf8(bytes) {
    return new TextDecoder("utf-8").decode(bytes);
  }

  /* PDF pages arrive as rendered JPEGs; every page stacks in one scroll. */
  function renderPdf(pageCount) {
    if (!pageCount) {
      status("这个 PDF 没有可显示的页面。");
      return;
    }
    var html = '<div class="page">';
    for (var i = 0; i < pageCount; i++) {
      var data = bridge.page(i);
      if (!data) continue;
      html +=
        '<section class="slide pdf-slot"><img class="pdf-page" src="data:image/jpeg;base64,' +
        data +
        '" alt="第 ' +
        (i + 1) +
        ' 页"></section>';
    }
    html += "</div>";
    app.innerHTML = html;
  }

  function renderMarkdown(bytes) {
    var text = decodeUtf8(bytes);
    var html = marked.parse(text, { async: false });
    app.innerHTML = '<div class="page doc">' + html + "</div>";
  }

  function renderText(bytes) {
    var text = decodeUtf8(bytes);
    app.innerHTML = '<div class="page"><pre class="text">' + escapeHtml(text) + "</pre></div>";
  }

  function sheetTable(ws) {
    var rows = XLSX.utils.sheet_to_json(ws, { header: 1, raw: false, defval: "" });
    if (!rows.length) return '<div class="muted">（空工作表）</div>';
    var maxRows = 400;
    var maxCols = 30;
    var truncated = rows.length > maxRows;
    var html = '<div class="table-scroll"><table>';
    rows.slice(0, maxRows).forEach(function (row, rowIndex) {
      html += "<tr>";
      var cells = row.slice(0, maxCols);
      for (var i = 0; i < cells.length; i++) {
        var tag = rowIndex === 0 ? "th" : "td";
        html += "<" + tag + ">" + escapeHtml(cells[i]) + "</" + tag + ">";
      }
      html += "</tr>";
    });
    html += "</table></div>";
    if (truncated) html += '<div class="muted">只显示前 ' + maxRows + " 行。</div>";
    return html;
  }

  function renderWorkbook(bytes, isCsv) {
    var workbook = isCsv
      ? XLSX.read(decodeUtf8(bytes), { type: "string" })
      : XLSX.read(bytes, { type: "array" });
    log("xlsx sheets=" + workbook.SheetNames.join(",") + " size=" + bytes.length);
    var html = '<div class="page">';
    workbook.SheetNames.forEach(function (name) {
      html += '<div class="sheet-title">' + escapeHtml(name) + "</div>";
      html += sheetTable(workbook.Sheets[name]);
    });
    html += "</div>";
    app.innerHTML = html;
  }

  /* docx-preview keeps Word's own page boxes and breaks, so pages never reflow. */
  function fitDocxPages() {
    // Matches `.page` horizontal padding so a scaled page never overflows its slot.
    var available = window.innerWidth - 36;
    if (available <= 0) return;
    Array.prototype.forEach.call(document.querySelectorAll(".docx-slot"), function (slot) {
      var page = slot.querySelector("section.docx");
      if (!page) return;
      var naturalWidth = page.offsetWidth || 1;
      var naturalHeight = page.offsetHeight || 1;
      var scale = Math.min(1, available / naturalWidth);
      page.style.transform = "scale(" + scale + ")";
      slot.style.width = naturalWidth * scale + "px";
      slot.style.height = naturalHeight * scale + "px";
    });
  }

  /*
   * docxjs builds tables with rows directly on <table> (no <tbody>), while the
   * bundled paginator walks `table.tBodies`. Treat a body-less table as its own
   * body so Word tables still split at row boundaries across pages.
   */
  (function enableBodylessTableSplits() {
    var descriptor = Object.getOwnPropertyDescriptor(HTMLTableElement.prototype, "tBodies");
    if (!descriptor || !descriptor.get) return;
    Object.defineProperty(HTMLTableElement.prototype, "tBodies", {
      configurable: true,
      enumerable: descriptor.enumerable,
      get: function () {
        var bodies = descriptor.get.call(this);
        return bodies.length ? bodies : [this];
      },
    });
  })();

  /*
   * The bundled docx-preview build re-flows each section after render
   * (`paginate: true`): paragraphs split at line boundaries and tables at row
   * boundaries, measured against the page box docx-preview derived from
   * sectPr. Word-saved files already carry `lastRenderedPageBreak` markers;
   * generated files without markers still land on whole page boxes instead of
   * one long sheet.
   */
  function renderDocx(bytes) {
    var host = document.createElement("div");
    host.className = "page docx-host";
    app.innerHTML = "";
    app.appendChild(host);
    return docx
      .renderAsync(bytesArrayBuffer(bytes), host, null, {
        className: "docx",
        inWrapper: true,
        breakPages: true,
        // Word records where it broke pages in `lastRenderedPageBreak`; honoring
        // those markers is what makes the preview match Word's own pagination.
        ignoreLastRenderedPageBreak: false,
        paginate: true,
        useBase64URL: true,
      })
      .then(function () {
        var pages = Array.prototype.slice.call(host.querySelectorAll("section.docx"));
        if (!pages.length) {
          status("这个文档没有可显示的页面。");
          return;
        }
        pages.forEach(wrapDocxPage);
        fitDocxPages();
        log("docx pages=" + pages.length);
      });
  }

  function wrapDocxPage(page) {
    var slot = document.createElement("div");
    slot.className = "slide docx-slot";
    page.parentNode.insertBefore(slot, page);
    slot.appendChild(page);
  }

  window.addEventListener("resize", function () {
    if (document.querySelector(".docx-slot")) fitDocxPages();
  });

  function relsPathFor(partPath) {
    var slash = partPath.lastIndexOf("/");
    var dir = slash >= 0 ? partPath.slice(0, slash) : "";
    var file = slash >= 0 ? partPath.slice(slash + 1) : partPath;
    return dir + "/_rels/" + file + ".rels";
  }

  function resolvePartPath(basePart, target) {
    var baseDir = basePart.lastIndexOf("/") >= 0 ? basePart.slice(0, basePart.lastIndexOf("/")) : "";
    var segments = (baseDir + "/" + target).split("/");
    var resolved = [];
    segments.forEach(function (segment) {
      if (!segment || segment === ".") return;
      if (segment === "..") {
        resolved.pop();
      } else {
        resolved.push(segment);
      }
    });
    return resolved.join("/");
  }

  async function loadRels(zip, partPath) {
    var relsPath = relsPathFor(partPath);
    var entry = zip.file(relsPath);
    if (!entry) return {};
    var xml = await entry.async("string");
    var doc = new DOMParser().parseFromString(xml, "application/xml");
    var rels = doc.getElementsByTagNameNS(NS_REL, "Relationship");
    var map = {};
    for (var i = 0; i < rels.length; i++) {
      var id = rels[i].getAttribute("Id");
      var target = rels[i].getAttribute("Target");
      if (id && target) map[id] = target;
    }
    return map;
  }

  function mimeForName(name) {
    var ext = name.split(".").pop().toLowerCase();
    switch (ext) {
      case "png": return "image/png";
      case "jpg":
      case "jpeg": return "image/jpeg";
      case "gif": return "image/gif";
      case "svg": return "image/svg+xml";
      case "webp": return "image/webp";
      case "bmp": return "image/bmp";
      default: return "";
    }
  }

  async function orderedSlideParts(zip) {
    var presentation = zip.file("ppt/presentation.xml");
    if (presentation) {
      try {
        var xml = await presentation.async("string");
        var doc = new DOMParser().parseFromString(xml, "application/xml");
        var rels = await loadRels(zip, "ppt/presentation.xml");
        var ids = doc.getElementsByTagNameNS(NS_P, "sldId");
        var ordered = [];
        for (var i = 0; i < ids.length; i++) {
          var rid = ids[i].getAttributeNS(NS_R, "id");
          var target = rid ? rels[rid] : null;
          if (!target) continue;
          var part = resolvePartPath("ppt/presentation.xml", target);
          if (zip.file(part)) ordered.push(part);
        }
        if (ordered.length) return ordered;
      } catch (err) {
        log("pptx order fallback: " + err);
      }
    }
    return Object.keys(zip.files)
      .filter(function (name) {
        return /^ppt\/slides\/slide\d+\.xml$/.test(name);
      })
      .sort(function (a, b) {
        var na = parseInt((a.match(/slide(\d+)/) || [])[1] || "0", 10);
        var nb = parseInt((b.match(/slide(\d+)/) || [])[1] || "0", 10);
        return na - nb;
      });
  }

  async function renderPptx(bytes) {
    var zip = await JSZip.loadAsync(bytes);
    var parts = await orderedSlideParts(zip);
    if (!parts.length) {
      status("这个演示文稿没有可显示的幻灯片。");
      return;
    }
    var count = parts.length;
    var sections = [];
    for (var index = 0; index < parts.length; index++) {
      var part = parts[index];
      var xml = await zip.file(part).async("string");
      var doc = new DOMParser().parseFromString(xml, "application/xml");
      var paragraphs = [];
      var ps = doc.getElementsByTagNameNS(NS_A, "p");
      for (var p = 0; p < ps.length; p++) {
        var texts = ps[p].getElementsByTagNameNS(NS_A, "t");
        var line = "";
        for (var t = 0; t < texts.length; t++) line += texts[t].textContent || "";
        if (line.trim()) paragraphs.push(line);
      }
      var rels = await loadRels(zip, part);
      var images = [];
      var blips = doc.getElementsByTagNameNS(NS_A, "blip");
      for (var b = 0; b < blips.length; b++) {
        var rid = blips[b].getAttributeNS(NS_R, "embed");
        var target = rid ? rels[rid] : null;
        if (!target) continue;
        var mediaPath = resolvePartPath(part, target);
        var media = zip.file(mediaPath);
        if (!media) continue;
        var mime = mimeForName(mediaPath);
        if (!mime) continue;
        try {
          var base64 = await media.async("base64");
          images.push('<img src="data:' + mime + ";base64," + base64 + '" alt="">');
        } catch (err) {
          log("pptx image skipped: " + err);
        }
      }
      var html = '<section class="slide ppt-slide">';
      html += '<div class="slide-heading">第 ' + (index + 1) + " / " + count + " 页</div>";
      paragraphs.forEach(function (line) {
        html += "<p>" + escapeHtml(line) + "</p>";
      });
      if (images.length) html += '<div class="slide-images">' + images.join("") + "</div>";
      html += "</section>";
      sections.push(html);
    }
    app.innerHTML = '<div class="page">' + sections.join("") + "</div>";
  }

  async function open(doc, theme, pdfCount) {
    applyTheme(theme);
    status("正在渲染…");
    try {
      var bytes = null;
      if (doc.format !== "pdf") bytes = readBytes();
      switch (doc.format) {
        case "pdf":
          renderPdf(pdfCount);
          break;
        case "md":
          renderMarkdown(bytes);
          break;
        case "text":
          renderText(bytes);
          break;
        case "csv":
          renderWorkbook(bytes, true);
          break;
        case "xlsx":
          renderWorkbook(bytes, false);
          break;
        case "docx":
          await renderDocx(bytes);
          break;
        case "pptx":
          await renderPptx(bytes);
          break;
        default:
          status("暂不支持预览这种格式。");
      }
    } catch (err) {
      log("preview failed: " + (err && err.stack ? err.stack : err));
      status("预览失败：" + (err && err.message ? err.message : err));
    }
  }

  window.OpenClawPreview = {
    open: open,
  };
})();
