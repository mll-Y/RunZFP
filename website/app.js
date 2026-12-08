(function () {
  "use strict";

  var config = window.RUNZ_CONFIG || {};

  /** Accepts an absolute https:// URL, or a same-origin path like "/api/board" resolved against this page (always https on Pages). Never plain http. */
  function httpsUrl(value) {
    if (typeof value !== "string" || value.trim() === "") return null;
    try {
      var url = new URL(value.trim(), window.location.origin);
      return url.protocol === "https:" ? url : null;
    } catch (e) {
      return null;
    }
  }

  /* ---------- Mobile menu ---------- */
  var toggle = document.querySelector(".nav-toggle");
  var links = document.getElementById("nav-links");
  if (toggle && links) {
    toggle.addEventListener("click", function () {
      var open = toggle.getAttribute("aria-expanded") === "true";
      toggle.setAttribute("aria-expanded", String(!open));
      links.classList.toggle("open", !open);
    });
    links.addEventListener("click", function (event) {
      if (event.target.closest("a")) {
        toggle.setAttribute("aria-expanded", "false");
        links.classList.remove("open");
      }
    });
    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape" && links.classList.contains("open")) {
        toggle.setAttribute("aria-expanded", "false");
        links.classList.remove("open");
        toggle.focus();
      }
    });
  }

  /* ---------- Download links ---------- */
  var downloadUrl = httpsUrl(config.downloadUrl);
  var buttons = document.querySelectorAll("[data-download]");
  var notes = document.querySelectorAll("[data-download-note]");
  var faqDownload = document.querySelector("[data-faq-download]");

  buttons.forEach(function (btn) {
    if (downloadUrl) {
      btn.href = downloadUrl.href;
      btn.rel = "noopener noreferrer";
    } else if (btn.closest(".nav-links")) {
      // The header button just jumps to the download section, which explains it's coming soon.
      btn.href = "#download";
    } else {
      btn.textContent = "Android download coming soon";
      btn.removeAttribute("href");
      btn.setAttribute("role", "link");
      btn.setAttribute("aria-disabled", "true");
    }
  });
  notes.forEach(function (note) {
    if (!downloadUrl) {
      note.textContent = "RunZ isn't publicly available yet. The download link will appear here once it is.";
      note.hidden = false;
    }
  });
  if (faqDownload && downloadUrl) {
    faqDownload.textContent = "Tap any “Download RunZ” button on this page to get the Android app.";
  }

  /* ---------- Leaderboard ---------- */
  var badge = document.querySelector("[data-lb-badge]");
  var notice = document.querySelector("[data-lb-notice]");
  var table = document.querySelector("[data-lb-table]");
  var body = document.querySelector("[data-lb-body]");
  var caption = document.querySelector("[data-lb-caption]");
  var title = document.querySelector("[data-lb-title]");
  var scoreHead = document.querySelector("[data-lb-score-head]");
  var tabs = Array.prototype.slice.call(document.querySelectorAll("[data-lb-mode]"));

  /** Endless score = whole seconds survived, shown as h:mm:ss or m:ss. */
  function formatSurvived(seconds) {
    var s = Math.max(0, Math.floor(seconds));
    var h = Math.floor(s / 3600);
    var m = Math.floor((s % 3600) / 60);
    var sec = s % 60;
    var mm = h > 0 ? String(m).padStart(2, "0") : String(m);
    return (h > 0 ? h + ":" : "") + mm + ":" + String(sec).padStart(2, "0");
  }

  /** Supply Run and Safehouse score = metres run, shown as "850 m" or "2.35 km". */
  function formatDistance(metres) {
    var m = Math.max(0, Math.floor(metres));
    return m < 1000 ? m + " m" : (m / 1000).toFixed(2) + " km";
  }

  // One board per game mode. The ids are the ones the app sends to the server.
  var MODES = {
    endless: { name: "Endless", scoreName: "Time survived", format: formatSurvived },
    supply_run: { name: "Supply Run", scoreName: "Distance", format: formatDistance },
    safehouse: { name: "Safehouse", scoreName: "Distance", format: formatDistance },
  };
  var current = "endless";
  var cache = {}; // mode -> entries, so switching back doesn't load the board again
  var latestLoad = 0; // only the newest load may fill the table

  function showNotice(html) {
    notice.innerHTML = html; // only fixed strings from this file, never server data
    notice.hidden = false;
  }

  function addRow(values) {
    var tr = document.createElement("tr");
    values.forEach(function (value, i) {
      var td = document.createElement("td");
      td.textContent = value; // textContent, so a nickname can never inject HTML
      if (i === 2) td.className = "num";
      tr.appendChild(td);
    });
    body.appendChild(tr);
  }

  function renderRows(entries) {
    var format = MODES[current].format;
    body.textContent = "";
    entries.forEach(function (entry) {
      addRow([String(entry.rank), entry.displayName, format(entry.score)]);
    });
    // Fill the free places up to 10 with dashes, so the numbers 1 to 10 always show.
    for (var rank = entries.length + 1; rank <= 10; rank++) addRow([String(rank), "—", "—"]);
    table.hidden = false;
  }

  /** No scores to show (no server or it could not be reached): show places 1 to 10 with empty names, and no notice. */
  function showComingSoon() {
    notice.hidden = true;
    badge.style.display = "none"; // .badge sets display, so the hidden attribute alone would not hide it
    body.textContent = "";
    for (var rank = 1; rank <= 10; rank++) addRow([String(rank), "—", "—"]);
    table.hidden = false;
  }

  function showEntries(entries) {
    notice.hidden = true;
    badge.style.display = "";
    badge.textContent = "Live";
    badge.classList.add("badge-live");
    caption.textContent = MODES[current].name + " leaderboard, top " + entries.length;
    if (entries.length === 0) showNotice("No scores yet. Be the first on the board!");
    renderRows(entries);
  }

  /** Keeps only public fields: rank, nickname (max 20 characters, as in the app) and score. */
  function cleanEntries(data) {
    if (!data || !Array.isArray(data.entries)) throw new Error("No entries");
    return data.entries.slice(0, 10).map(function (e, i) {
      var score = Number(e && e.score);
      var name = e && typeof e.displayName === "string" ? e.displayName.slice(0, 20) : "";
      if (!name || !isFinite(score)) throw new Error("Bad entry");
      var rank = Number(e.rank);
      return { rank: isFinite(rank) && rank > 0 ? Math.floor(rank) : i + 1, displayName: name, score: score };
    });
  }

  function loadLeaderboard(mode) {
    current = mode;
    var load = ++latestLoad;
    title.textContent = MODES[mode].name;
    scoreHead.textContent = MODES[mode].scoreName;
    caption.textContent = MODES[mode].name + " leaderboard";
    tabs.forEach(function (tab) {
      var on = tab.getAttribute("data-lb-mode") === mode;
      tab.setAttribute("aria-selected", String(on));
      tab.tabIndex = on ? 0 : -1;
    });

    if (cache[mode]) {
      showEntries(cache[mode]);
      return;
    }

    var api = httpsUrl(config.leaderboardApiUrl);
    if (!api) {
      showComingSoon();
      return;
    }
    api.searchParams.set("mode", mode);
    api.searchParams.set("limit", "10");

    badge.style.display = "";
    badge.textContent = "Loading…";
    badge.classList.remove("badge-live");

    var controller = "AbortController" in window ? new AbortController() : null;
    var timer = setTimeout(function () { if (controller) controller.abort(); }, 8000);

    fetch(api.href, {
      method: "GET",
      mode: "cors",
      credentials: "omit",
      referrerPolicy: "no-referrer",
      headers: { Accept: "application/json" },
      signal: controller ? controller.signal : undefined,
    })
      .then(function (res) {
        if (!res.ok) throw new Error("HTTP " + res.status);
        return res.json();
      })
      .then(function (data) {
        var entries = cleanEntries(data);
        cache[mode] = entries;
        if (load === latestLoad) showEntries(entries);
      })
      .catch(function () {
        if (load === latestLoad) showComingSoon();
      })
      .then(function () { clearTimeout(timer); });
  }

  tabs.forEach(function (tab, i) {
    tab.addEventListener("click", function () {
      var mode = tab.getAttribute("data-lb-mode");
      if (MODES[mode] && mode !== current) loadLeaderboard(mode);
    });
    // Left and right arrows move between the tabs.
    tab.addEventListener("keydown", function (event) {
      if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") return;
      var next = tabs[(i + (event.key === "ArrowRight" ? 1 : tabs.length - 1)) % tabs.length];
      next.focus();
      next.click();
    });
  });

  if (badge && notice && table && body && title && scoreHead) loadLeaderboard("endless");

  /* ---------- Footer year ---------- */
  var year = document.querySelector("[data-year]");
  if (year) year.textContent = String(new Date().getFullYear());
})();

/* ---------- Crosshair cursor (mouse/pen only; touch keeps the normal behaviour; never reads location) ---------- */
(function () {
  "use strict";
  var root = document.documentElement;
  var finePointer = window.matchMedia && window.matchMedia("(hover: hover) and (pointer: fine)").matches;
  if (!finePointer) return;
  var reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  function pad(n, len) { return String(n).padStart(len, "0"); }

  // Build the crosshair here so index.html stays unchanged.
  var xhair = document.createElement("div");
  xhair.className = "xhair";
  xhair.setAttribute("aria-hidden", "true");
  xhair.innerHTML =
    '<div class="xh-line xh-h"></div><div class="xh-line xh-v"></div>' +
    '<div class="reticle"><div class="ret"><i></i><i></i><i></i><i></i></div><b></b></div>' +
    '<div class="xh-label"><span>X <em data-x>0000</em> Y <em data-y>0000</em></span>' +
    '<span>BRG <em data-brg>000</em>° RNG <em data-rng>000</em></span><span class="xh-lock"></span></div>';
  document.body.appendChild(xhair);
  root.classList.add("has-xhair");

  var lineH = xhair.querySelector(".xh-h");
  var lineV = xhair.querySelector(".xh-v");
  var reticle = xhair.querySelector(".reticle");
  var label = xhair.querySelector(".xh-label");
  var lx = xhair.querySelector("[data-x]");
  var ly = xhair.querySelector("[data-y]");
  var lbrg = xhair.querySelector("[data-brg]");
  var lrng = xhair.querySelector("[data-rng]");
  var llock = xhair.querySelector(".xh-lock");
  var mx = -100, my = -100, rx = -100, ry = -100, running = false;

  function targetName(el) {
    var t = el.closest("a, button, summary, .step, .mode, .p-card, tr");
    if (!t) return "";
    if (t.matches(".step, .mode, .p-card")) {
      var h = t.querySelector("h3");
      return h ? "SCAN ▸ " + h.textContent.trim().toUpperCase().slice(0, 26) : "";
    }
    if (t.matches("tr")) return t.closest("tbody") ? "SCAN ▸ RUNNER" : "";
    var txt = (t.getAttribute("aria-label") || t.textContent || "").replace(/\s+/g, " ").trim();
    return "LOCK ▸ " + txt.toUpperCase().slice(0, 26);
  }

  function frame() {
    var ease = reduceMotion ? 1 : 0.28;
    rx += (mx - rx) * ease;
    ry += (my - ry) * ease;
    lineH.style.transform = "translate3d(0," + my + "px,0)";
    lineV.style.transform = "translate3d(" + mx + "px,0,0)";
    reticle.style.transform = "translate3d(" + rx + "px," + ry + "px,0)";
    var w = window.innerWidth, h = window.innerHeight;
    var ox = rx > w - 200 ? -label.offsetWidth - 22 : 22;
    var oy = ry > h - 80 ? -label.offsetHeight - 18 : 18;
    label.style.transform = "translate3d(" + (rx + ox) + "px," + (ry + oy) + "px,0)";
    if (Math.abs(mx - rx) > 0.3 || Math.abs(my - ry) > 0.3) requestAnimationFrame(frame);
    else running = false;
  }

  window.addEventListener("pointermove", function (e) {
    if (e.pointerType === "touch") return;
    mx = e.clientX; my = e.clientY;
    if (!xhair.classList.contains("on")) { rx = mx; ry = my; xhair.classList.add("on"); }
    var dx = mx - window.innerWidth / 2, dy = my - window.innerHeight / 2;
    lx.textContent = pad(Math.round(mx), 4);
    ly.textContent = pad(Math.round(my), 4);
    lbrg.textContent = pad((Math.round(Math.atan2(dx, -dy) * 180 / Math.PI) + 360) % 360, 3);
    lrng.textContent = pad(Math.round(Math.sqrt(dx * dx + dy * dy)), 3);
    var name = e.target instanceof Element ? targetName(e.target) : "";
    llock.textContent = name;
    xhair.classList.toggle("lock", name.indexOf("LOCK") === 0);
    if (!running) { running = true; requestAnimationFrame(frame); }
  }, { passive: true });

  root.addEventListener("mouseleave", function () { xhair.classList.remove("on"); });
  window.addEventListener("blur", function () { xhair.classList.remove("on"); });
  window.addEventListener("pointerdown", function () { xhair.classList.add("down"); });
  window.addEventListener("pointerup", function () { xhair.classList.remove("down"); });
})();
