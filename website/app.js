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

  // Made-up nicknames, shown only while there's no public API, and always labelled as examples.
  var EXAMPLE_ENTRIES = [
    { rank: 1, displayName: "Example runner A", score: 2712 },
    { rank: 2, displayName: "Example runner B", score: 2245 },
    { rank: 3, displayName: "Example runner C", score: 1930 },
    { rank: 4, displayName: "Example runner D", score: 1504 },
    { rank: 5, displayName: "Example runner E", score: 1187 },
  ];

  /** Endless score = whole seconds survived, shown as h:mm:ss or m:ss. */
  function formatSurvived(seconds) {
    var s = Math.max(0, Math.floor(seconds));
    var h = Math.floor(s / 3600);
    var m = Math.floor((s % 3600) / 60);
    var sec = s % 60;
    var mm = h > 0 ? String(m).padStart(2, "0") : String(m);
    return (h > 0 ? h + ":" : "") + mm + ":" + String(sec).padStart(2, "0");
  }

  function showNotice(html) {
    notice.innerHTML = html; // only fixed strings from this file, never server data
    notice.hidden = false;
  }

  function renderRows(entries, example) {
    body.textContent = "";
    entries.forEach(function (entry) {
      var tr = document.createElement("tr");
      if (example) tr.className = "lb-example";
      [String(entry.rank), entry.displayName, formatSurvived(entry.score)].forEach(function (value, i) {
        var td = document.createElement("td");
        td.textContent = value; // textContent, so a nickname can never inject HTML
        if (i === 2) td.className = "num";
        tr.appendChild(td);
      });
      body.appendChild(tr);
    });
    // Fill the free places up to 10 with dashes, so the numbers 1 to 10 always show.
    for (var rank = entries.length + 1; rank <= 10; rank++) {
      var row = document.createElement("tr");
      [String(rank), "—", "—"].forEach(function (value, i) {
        var td = document.createElement("td");
        td.textContent = value;
        if (i === 2) td.className = "num";
        row.appendChild(td);
      });
      body.appendChild(row);
    }
    table.hidden = false;
  }

  /** No scores to show (no server or it could not be reached): show places 1 to 10 with empty names, and no notice. */
  function showComingSoon() {
    notice.hidden = true;
    badge.style.display = "none"; // .badge sets display, so the hidden attribute alone would not hide it
    body.textContent = "";
    for (var rank = 1; rank <= 10; rank++) {
      var tr = document.createElement("tr");
      [String(rank), "—", "—"].forEach(function (value, i) {
        var td = document.createElement("td");
        td.textContent = value;
        if (i === 2) td.className = "num";
        tr.appendChild(td);
      });
      body.appendChild(tr);
    }
    table.hidden = false;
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

  function loadLeaderboard() {
    var api = httpsUrl(config.leaderboardApiUrl);
    if (!api) {
      showComingSoon("The public leaderboard isn't online yet.");
      return;
    }
    api.searchParams.set("mode", "endless");
    api.searchParams.set("limit", "10");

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
        notice.hidden = true;
        badge.textContent = "Live";
        badge.classList.add("badge-live");
        caption.textContent = "Endless leaderboard, top " + entries.length;
        if (entries.length === 0) {
          showNotice("No scores yet. Be the first on the board!");
        }
        renderRows(entries, false);
      })
      .catch(function () {
        showComingSoon("We couldn't reach the leaderboard right now.");
      })
      .then(function () { clearTimeout(timer); });
  }

  if (badge && notice && table && body) loadLeaderboard();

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
