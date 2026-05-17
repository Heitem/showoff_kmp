// Background script for ShowOff IMDb extension.
//
// Responsibilities:
//  - Hold the JWT and server URL in browser.storage.local.
//  - Periodically sync the user's library (GET /media) into a local cache
//    keyed by IMDb id so that content scripts can answer "is this in the
//    library?" without a round trip.
//  - Respond to messages from content scripts and the popup.
//  - Toggle the toolbar icon to its green variant when the active tab's
//    IMDb id is in the cached library.

const DEFAULT_SERVER_URL = "http://192.168.11.111:8080";
const SYNC_ALARM = "showoff-library-sync";
const SYNC_INTERVAL_MINUTES = 5;
const APP_SCHEME_BASE = "showoff://add";

const ICON_DEFAULT = {
  48: "icons/icon-48.svg",
  96: "icons/icon-96.svg",
};

const ICON_GREEN = {
  48: "icons/icon-green-48.svg",
  96: "icons/icon-green-96.svg",
};

const TITLE_PATH = /\/title\/(tt\d+)/;

async function getSettings() {
  const stored = await browser.storage.local.get([
    "serverUrl",
    "token",
    "library",
    "lastSyncAt",
    "lastSyncError",
  ]);
  return {
    serverUrl: stored.serverUrl || DEFAULT_SERVER_URL,
    token: stored.token || null,
    library: stored.library || {}, // { [imdbId]: { id, title, status } }
    lastSyncAt: stored.lastSyncAt || 0,
    lastSyncError: stored.lastSyncError || null,
  };
}

async function setSettings(patch) {
  await browser.storage.local.set(patch);
}

async function clearAuth() {
  await browser.storage.local.set({ token: null, library: {}, lastSyncAt: 0 });
}

/** Returns the wildcard origin pattern Firefox wants in permissions.request.
 *  IMPORTANT: WebExtension match patterns don't support port numbers in Firefox
 *  — including a port silently breaks the grant. Use the bare hostname; a
 *  port-less pattern matches all ports for that host. */
function originPatternFor(serverUrl) {
  try {
    const u = new URL(serverUrl);
    return `${u.protocol}//${u.hostname}/*`;
  } catch (_) {
    return null;
  }
}

/** Whether the user has already granted host permission for the server URL. */
async function hasServerPermission(serverUrl) {
  const origin = originPatternFor(serverUrl);
  if (!origin) return false;
  return browser.permissions.contains({ origins: [origin] });
}

/** Translate fetch() failure messages into something a human can act on. */
function describeFetchError(err, serverUrl) {
  const msg = err?.message || String(err);
  if (/NetworkError|Failed to fetch/i.test(msg)) {
    return (
      `Couldn't reach ${serverUrl}.\n` +
      "Check: server is running, the URL in Settings matches, " +
      "and the extension has permission for that host " +
      "(about:addons → ShowOff for IMDb → Permissions)."
    );
  }
  return msg;
}

/** Log in against the ShowOff backend; persist token + first library snapshot.
 *  Assumes the caller (popup) has already requested host permission inside the
 *  click handler — see popup.js. We re-check here and bail with a clear error
 *  if it's still missing instead of silently failing with NetworkError. */
async function login(email, password) {
  const { serverUrl } = await getSettings();
  if (!(await hasServerPermission(serverUrl))) {
    throw new Error(
      `Permission for ${serverUrl} not granted. Click "Sign in" again ` +
      "and approve the prompt, or grant it in about:addons."
    );
  }
  let resp;
  try {
    resp = await fetch(`${serverUrl}/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password }),
    });
  } catch (e) {
    throw new Error(describeFetchError(e, serverUrl));
  }
  const text = await resp.text();
  if (!resp.ok) {
    let msg = `Login failed (${resp.status})`;
    try {
      const j = JSON.parse(text);
      if (j.error) msg = j.error;
    } catch (_) {
      if (text) msg = text.slice(0, 200);
    }
    throw new Error(msg);
  }
  const body = JSON.parse(text);
  await setSettings({ token: body.token });
  await syncLibrary();
  return body;
}

async function logout() {
  await clearAuth();
  await refreshActiveTabIcon();
}

/** Fetch the user's library from the backend and rebuild the lookup cache. */
async function syncLibrary() {
  const { serverUrl, token } = await getSettings();
  if (!token) {
    await setSettings({ lastSyncError: "Not signed in" });
    return { count: 0, signedIn: false };
  }
  if (!(await hasServerPermission(serverUrl))) {
    await setSettings({
      lastSyncError: `Permission for ${serverUrl} not granted — open the popup and click Sync.`,
    });
    return { count: 0, signedIn: true };
  }
  try {
    const resp = await fetch(`${serverUrl}/media`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (resp.status === 401) {
      await clearAuth();
      await setSettings({ lastSyncError: "Session expired — please sign in again" });
      return { count: 0, signedIn: false };
    }
    if (!resp.ok) {
      await setSettings({ lastSyncError: `Sync failed (HTTP ${resp.status})` });
      return { count: 0, signedIn: true };
    }
    const items = await resp.json();
    const library = {};
    for (const item of items) {
      const id = (item.tmdbId || "").trim();
      if (id.startsWith("tt")) {
        library[id] = { id: item.id, title: item.title, status: item.status, type: item.type };
      }
    }
    await setSettings({
      library,
      lastSyncAt: Date.now(),
      lastSyncError: null,
    });
    await refreshActiveTabIcon();
    return { count: Object.keys(library).length, signedIn: true };
  } catch (e) {
    const msg = describeFetchError(e, serverUrl);
    await setSettings({ lastSyncError: msg });
    return { count: 0, signedIn: true, error: msg };
  }
}

async function libraryEntry(imdbId) {
  const { library } = await getSettings();
  return library[imdbId] || null;
}

function buildDeepLink(imdbId, opts = {}) {
  const params = new URLSearchParams();
  params.set("imdb", imdbId);
  if (opts.title) params.set("title", opts.title);
  if (opts.type) params.set("type", opts.type);
  return `${APP_SCHEME_BASE}?${params.toString()}`;
}

/** Open the showoff:// deep link in the active tab. The OS hands it to the registered
 *  protocol handler (the Android app via intent-filter, the desktop app via .reg). */
async function openInApp(imdbId, meta) {
  const url = buildDeepLink(imdbId, meta);
  const [tab] = await browser.tabs.query({ active: true, currentWindow: true });
  if (tab) {
    await browser.tabs.update(tab.id, { url });
  } else {
    await browser.tabs.create({ url });
  }
  return url;
}

async function refreshActiveTabIcon(tabId) {
  let target = tabId;
  if (target == null) {
    const [tab] = await browser.tabs.query({ active: true, currentWindow: true });
    if (!tab) return;
    target = tab.id;
  }
  let url;
  try {
    url = (await browser.tabs.get(target)).url || "";
  } catch (_) {
    return;
  }
  const match = url.match(TITLE_PATH);
  if (!match) {
    await browser.action.setIcon({ path: ICON_DEFAULT, tabId: target });
    await browser.action.setBadgeText({ text: "", tabId: target });
    return;
  }
  const imdbId = match[1];
  const entry = await libraryEntry(imdbId);
  if (entry) {
    await browser.action.setIcon({ path: ICON_GREEN, tabId: target });
    await browser.action.setBadgeText({ text: "OK", tabId: target });
    await browser.action.setBadgeBackgroundColor({ color: "#10B981", tabId: target });
  } else {
    await browser.action.setIcon({ path: ICON_DEFAULT, tabId: target });
    await browser.action.setBadgeText({ text: "+", tabId: target });
    await browser.action.setBadgeBackgroundColor({ color: "#7C3AED", tabId: target });
  }
}

async function tryFetch(url, init, label) {
  try {
    const resp = await fetch(url, init);
    return { label, ok: resp.ok, status: resp.status, type: resp.type };
  } catch (e) {
    return {
      label,
      ok: false,
      errorName: e?.name || "Error",
      errorMessage: e?.message || String(e),
    };
  }
}

/** Probe /health several ways so we can tell apart "blocked before request",
 *  "blocked by CORS", and "actually unreachable". */
async function pingServer() {
  const { serverUrl } = await getSettings();
  const url = `${serverUrl}/health`;
  const allUrls = await browser.permissions.contains({ origins: ["<all_urls>"] });

  const probes = [
    await tryFetch(url, { method: "GET" }, "default-cors"),
    await tryFetch(url, { method: "GET", mode: "no-cors" }, "no-cors"),
    await tryFetch(url, { method: "GET", credentials: "omit" }, "creds-omit"),
  ];
  const ok = probes.some((p) => p.ok || p.type === "opaque");
  return { ok, serverUrl, containsAllUrls: allUrls, probes };
}

browser.runtime.onMessage.addListener(async (msg) => {
  switch (msg?.type) {
    case "GET_STATUS": {
      const settings = await getSettings();
      const entry = msg.imdbId ? settings.library[msg.imdbId] || null : null;
      const origin = originPatternFor(settings.serverUrl);
      const hasPermission = origin
        ? await browser.permissions.contains({ origins: [origin] })
        : false;
      return {
        signedIn: !!settings.token,
        serverUrl: settings.serverUrl,
        lastSyncAt: settings.lastSyncAt,
        lastSyncError: settings.lastSyncError,
        libraryCount: Object.keys(settings.library).length,
        hasPermission,
        entry,
      };
    }
    case "LOGIN":
      return login(msg.email, msg.password);
    case "LOGOUT":
      await logout();
      return { ok: true };
    case "SYNC":
      return syncLibrary();
    case "OPEN_IN_APP":
      return { url: await openInApp(msg.imdbId, msg.meta || {}) };
    case "SET_SERVER_URL":
      await setSettings({ serverUrl: msg.serverUrl });
      return { ok: true };
    case "PING":
      return pingServer();
    default:
      return { error: `Unknown message type: ${msg?.type}` };
  }
});

browser.tabs.onActivated.addListener(({ tabId }) => {
  refreshActiveTabIcon(tabId);
});

browser.tabs.onUpdated.addListener((tabId, changeInfo) => {
  if (changeInfo.url || changeInfo.status === "complete") {
    refreshActiveTabIcon(tabId);
  }
});

browser.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === SYNC_ALARM) {
    syncLibrary();
  }
});

browser.runtime.onInstalled.addListener(async () => {
  const { serverUrl } = await getSettings();
  if (!serverUrl) await setSettings({ serverUrl: DEFAULT_SERVER_URL });
  await browser.alarms.create(SYNC_ALARM, { periodInMinutes: SYNC_INTERVAL_MINUTES });
  syncLibrary();
});

browser.runtime.onStartup.addListener(() => {
  browser.alarms.create(SYNC_ALARM, { periodInMinutes: SYNC_INTERVAL_MINUTES });
  syncLibrary();
});
