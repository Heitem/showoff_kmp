// Injects a floating ShowOff button on IMDb title pages.
// Green pill when the title is already in the user's library; purple "Add" pill otherwise.

(function () {
  const TITLE_PATH = /\/title\/(tt\d+)/;
  const BUTTON_ID = "showoff-imdb-fab";

  function extractImdbId() {
    const m = location.pathname.match(TITLE_PATH);
    return m ? m[1] : null;
  }

  function readMeta() {
    // Title from <h1> or document title fallback.
    const h1 = document.querySelector('h1[data-testid="hero__pageTitle"], h1');
    const rawTitle = h1?.textContent?.trim() || document.title.replace(/\s*-\s*IMDb.*$/i, "").trim();
    // IMDb shows TV-series subpages under /title/tt.../episodes etc.  When we
    // hit the root title page, the JSON-LD usually contains @type=Movie or TVSeries.
    let type = null;
    const ldNodes = document.querySelectorAll('script[type="application/ld+json"]');
    for (const node of ldNodes) {
      try {
        const data = JSON.parse(node.textContent || "{}");
        const candidates = Array.isArray(data) ? data : [data];
        for (const c of candidates) {
          if (c && c["@type"]) {
            const t = String(c["@type"]).toLowerCase();
            if (t.includes("tvseries")) { type = "tv"; break; }
            if (t === "movie") { type = "movie"; break; }
          }
        }
        if (type) break;
      } catch (_) { /* ignore malformed */ }
    }
    return { title: rawTitle, type };
  }

  function buildButton(state, imdbId, meta) {
    const root = document.createElement("div");
    root.id = BUTTON_ID;
    root.dataset.state = state.entry ? "in-library" : (state.signedIn ? "add" : "signed-out");

    const pill = document.createElement("button");
    pill.className = "showoff-pill";
    pill.type = "button";

    const dot = document.createElement("span");
    dot.className = "showoff-dot";
    pill.appendChild(dot);

    const label = document.createElement("span");
    label.className = "showoff-label";
    pill.appendChild(label);

    if (state.entry) {
      label.textContent = `In library · ${state.entry.status || ""}`.replace(/·\s*$/, "").trim();
      pill.title = `${state.entry.title} — already saved in ShowOff`;
      pill.addEventListener("click", () => addTitle(imdbId, meta));
    } else if (state.signedIn) {
      label.textContent = "Add to ShowOff";
      pill.title = "Open ShowOff and prefill this title";
      pill.addEventListener("click", () => addTitle(imdbId, meta));
    } else {
      label.textContent = "Sign in to ShowOff";
      pill.title = "Click the extension icon to sign in";
      pill.addEventListener("click", () => {
        // Best we can do — opening a popup programmatically is not allowed.
        browser.runtime.sendMessage({ type: "GET_STATUS" });
      });
    }

    root.appendChild(pill);
    return root;
  }

  // Open the desktop/Android app via showoff://, and if nothing handles it
  // (apps not installed / protocol not registered), fall back to the web app.
  //
  // We can't ask the OS "is this scheme registered?", so we use the standard
  // heuristic: if launching the app succeeds, the OS foregrounds it and our tab
  // is hidden/blurred. If the tab is still visible after a short grace period,
  // assume nothing handled the link and navigate to the web app instead.
  async function addTitle(imdbId, meta) {
    const plan = await browser.runtime.sendMessage({
      type: "GET_ADD_PLAN",
      imdbId,
      meta,
    });
    if (!plan || plan.error) return;

    if (plan.addTarget === "web") {
      window.location.href = plan.webUrl;
      return;
    }
    if (plan.addTarget === "app") {
      window.location.href = plan.deepLink;
      return;
    }

    // "auto": try the app, fall back to the web app.
    let appTookOver = false;
    const markTookOver = () => { appTookOver = true; };
    const onVisibility = () => { if (document.hidden) markTookOver(); };
    window.addEventListener("blur", markTookOver, { once: true });
    document.addEventListener("visibilitychange", onVisibility);

    // Trigger the protocol handler. If unregistered, Firefox shows a small
    // "no app" notice but keeps us on the page (and visible), so we recover.
    window.location.href = plan.deepLink;

    window.setTimeout(() => {
      window.removeEventListener("blur", markTookOver);
      document.removeEventListener("visibilitychange", onVisibility);
      if (!appTookOver && document.visibilityState === "visible") {
        window.location.href = plan.webUrl;
      }
    }, 1500);
  }

  // The popup delegates its "Add" click here so the fallback detection runs in
  // a real page context (the popup can't observe app-launch focus changes).
  browser.runtime.onMessage.addListener((msg) => {
    if (msg?.type === "DO_ADD" && msg.imdbId) {
      addTitle(msg.imdbId, msg.meta || {});
      return Promise.resolve({ ok: true });
    }
    return undefined;
  });

  async function render() {
    const imdbId = extractImdbId();
    if (!imdbId) return;

    const meta = readMeta();
    const state = await browser.runtime.sendMessage({ type: "GET_STATUS", imdbId });

    // Replace any existing button so SPA navigations refresh state.
    document.getElementById(BUTTON_ID)?.remove();
    const el = buildButton(state, imdbId, meta);
    document.body.appendChild(el);
  }

  // IMDb is a soft-navigation SPA; observe URL changes.
  let lastUrl = location.href;
  const observer = new MutationObserver(() => {
    if (location.href !== lastUrl) {
      lastUrl = location.href;
      render();
    }
  });
  observer.observe(document.documentElement, { childList: true, subtree: true });

  // Re-render when the background reports a sync that changed the library.
  browser.storage.onChanged.addListener((changes, area) => {
    if (area === "local" && (changes.library || changes.token)) {
      render();
    }
  });

  render();
})();
