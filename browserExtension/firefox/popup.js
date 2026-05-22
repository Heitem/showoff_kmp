(function () {
  const $ = (sel) => document.querySelector(sel);

  function fmtRelative(ts) {
    if (!ts) return "never";
    const diff = Date.now() - ts;
    if (diff < 60_000) return "just now";
    const m = Math.floor(diff / 60_000);
    if (m < 60) return `${m} min ago`;
    const h = Math.floor(m / 60);
    if (h < 24) return `${h} h ago`;
    return `${Math.floor(h / 24)} d ago`;
  }

  async function getActiveImdbId() {
    const [tab] = await browser.tabs.query({ active: true, currentWindow: true });
    if (!tab || !tab.url) return null;
    const m = tab.url.match(/\/title\/(tt\d+)/);
    return m ? m[1] : null;
  }

  async function refresh() {
    const imdbId = await getActiveImdbId();
    const status = await browser.runtime.sendMessage({ type: "GET_STATUS", imdbId });

    if (!status.signedIn) {
      $("#signed-out").hidden = false;
      $("#signed-in").hidden = true;
      return;
    }
    $("#signed-out").hidden = true;
    $("#signed-in").hidden = false;
    $("#library-count").textContent = status.libraryCount;

    const meta = $("#sync-meta");
    if (status.lastSyncError) {
      meta.textContent = `Last sync: ${status.lastSyncError}`;
      meta.style.color = "var(--error)";
    } else {
      meta.textContent = `Synced ${fmtRelative(status.lastSyncAt)} from ${status.serverUrl}`;
      meta.style.color = "";
    }

    const pageStatus = $("#page-status");
    if (!imdbId) {
      pageStatus.hidden = true;
      return;
    }
    pageStatus.hidden = false;
    pageStatus.innerHTML = "";
    if (status.entry) {
      pageStatus.dataset.state = "in-library";
      const title = document.createElement("div");
      title.textContent = `✓ ${status.entry.title}`;
      const sub = document.createElement("div");
      sub.className = "imdb-id";
      sub.textContent = `${imdbId} — ${status.entry.status || ""}`;
      pageStatus.appendChild(title);
      pageStatus.appendChild(sub);
      const btn = document.createElement("button");
      btn.className = "action in-library";
      btn.textContent = "Open in ShowOff";
      btn.addEventListener("click", () => triggerAdd(imdbId));
      pageStatus.appendChild(btn);
    } else {
      pageStatus.dataset.state = "add";
      const title = document.createElement("div");
      title.textContent = "Not in your library yet";
      const sub = document.createElement("div");
      sub.className = "imdb-id";
      sub.textContent = imdbId;
      pageStatus.appendChild(title);
      pageStatus.appendChild(sub);
      const btn = document.createElement("button");
      btn.className = "action add";
      btn.textContent = "Add to ShowOff";
      btn.addEventListener("click", () => triggerAdd(imdbId));
      pageStatus.appendChild(btn);
    }
  }

  /** Hand the add off to the content script so its app-vs-web fallback runs in a
   *  real page context. If the active tab has no content script (shouldn't
   *  happen on an IMDb page), fall back to the background's direct open. */
  async function triggerAdd(imdbId) {
    const [tab] = await browser.tabs.query({ active: true, currentWindow: true });
    let delivered = false;
    if (tab) {
      try {
        await browser.tabs.sendMessage(tab.id, { type: "DO_ADD", imdbId });
        delivered = true;
      } catch (_) {
        delivered = false;
      }
    }
    if (!delivered) {
      await browser.runtime.sendMessage({ type: "OPEN_IN_APP", imdbId });
    }
    window.close();
  }

  /** Ask Firefox for host permission to the configured server. Must run inside
   *  the click handler — permissions.request() only works from a user gesture.
   *  Pattern is port-less (Firefox match patterns don't accept ports). */
  async function ensureServerPermission() {
    const status = await browser.runtime.sendMessage({ type: "GET_STATUS" });
    if (status.hasPermission) return true;
    const origin = (() => {
      try {
        const u = new URL(status.serverUrl);
        return `${u.protocol}//${u.hostname}/*`;
      } catch (_) {
        return null;
      }
    })();
    if (!origin) return false;
    return browser.permissions.request({ origins: [origin] });
  }

  $("#login-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const err = $("#login-error");
    err.hidden = true;
    try {
      const granted = await ensureServerPermission();
      if (!granted) {
        err.textContent = "Permission for the server URL was denied. Approve it to continue.";
        err.hidden = false;
        return;
      }
      await browser.runtime.sendMessage({
        type: "LOGIN",
        email: fd.get("email"),
        password: fd.get("password"),
      });
      await refresh();
    } catch (e) {
      err.textContent = e.message || "Login failed";
      err.hidden = false;
    }
  });

  $("#test-connection")?.addEventListener("click", async () => {
    const out = $("#test-result");
    out.hidden = false;
    out.textContent = "Testing…";
    out.style.color = "";
    const r = await browser.runtime.sendMessage({ type: "PING" });
    const lines = [
      r.ok ? `OK — ${r.serverUrl} responded.` : `FAILED — ${r.serverUrl}`,
      `<all_urls> granted: ${r.containsAllUrls}`,
      ...r.probes.map((p) =>
        p.ok || p.type === "opaque"
          ? `[${p.label}] ok status=${p.status} type=${p.type}`
          : `[${p.label}] ${p.errorName}: ${p.errorMessage}`
      ),
    ];
    out.textContent = lines.join("\n");
    out.style.whiteSpace = "pre-wrap";
    out.style.color = r.ok ? "var(--green)" : "var(--error)";
  });

  $("#sync-btn").addEventListener("click", async () => {
    $("#sync-btn").disabled = true;
    await ensureServerPermission();
    await browser.runtime.sendMessage({ type: "SYNC" });
    $("#sync-btn").disabled = false;
    await refresh();
  });

  $("#logout").addEventListener("click", async () => {
    await browser.runtime.sendMessage({ type: "LOGOUT" });
    await refresh();
  });

  $("#open-options").addEventListener("click", () => {
    browser.runtime.openOptionsPage();
  });

  $("#open-options-from-login-btn").addEventListener("click", () => {
    browser.runtime.openOptionsPage();
  });

  refresh();
})();
