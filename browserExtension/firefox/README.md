# ShowOff for IMDb — Firefox extension

Adds a floating button to every IMDb title page:

- **Green pill (✓ In library)** — the title is already saved in your ShowOff library. The toolbar icon also turns green for that tab.
- **Purple pill (+ Add to ShowOff)** — clicking opens the ShowOff app (desktop or Android) with the `AddMediaDialog` prefilled from TMDB.

The extension talks to the same Ktor backend the app uses, so the library state is whatever your ShowOff server has — no separate sync.

## Install

The Ktor server bundles the extension as a downloadable `.xpi` so users can install from the web app — no manual file-fetching. Three routes:

| Route | What it serves |
|---|---|
| `GET /extension/install` | HTML page with an "Add to Firefox" button + signing/side-load instructions |
| `GET /extension/showoff-imdb.xpi` | The zipped extension as `application/x-xpinstall` |
| `GET /extension/manifest.json` | The raw manifest (for version display) |

The web app's **Profile → Browser extension** section links to both `/extension/install` (recommended) and the raw `.xpi`.

### Where you can install from

| Firefox flavour | What happens when you click "Add to Firefox" |
|---|---|
| Developer Edition / Nightly with `xpinstall.signatures.required = false` in `about:config` | Installs directly. |
| Stable Firefox, **signed XPI** (after AMO unlisted signing) | Installs directly. |
| Stable Firefox, **unsigned XPI** | Refused with "addon is corrupt or invalid". Side-load instead — see below. |

### Side-loading (works in any Firefox, until next restart)

1. Open `about:debugging#/runtime/this-firefox`.
2. Click **Load Temporary Add-on…** and pick the downloaded `showoff-imdb.xpi` (or `manifest.json` from a checked-out repo).
3. Click the toolbar icon, sign in with the same email + password you use in the app.
4. Open any IMDb title page. The floating pill appears bottom-right.

### Signing for permanent install

Submit the XPI to [addons.mozilla.org → Submit a New Add-on](https://addons.mozilla.org/developers/addon/submit/) as **"On your own"** (unlisted). Mozilla signs it without making it public; replace the `.xpi` in `browserExtension/firefox/` (or wherever `EXTENSION_PATH` points) with the signed file and restart the server.

### Server location for the extension folder

By default the server looks for `./browserExtension/firefox/` relative to its working directory (the project root if you run `./gradlew :server:run`). Override with the `EXTENSION_PATH` env var if you deploy the server separately from the repo.

## Server URL

Default is the LAN address baked into the app (`http://192.168.11.111:8080`). To change it: extension toolbar → **Settings** (or `about:addons` → ShowOff for IMDb → Preferences).

## How the "Add to ShowOff" button opens the app

Clicking the button navigates the current tab to `showoff://add?imdb=tt1375666`. Each platform handles that URI differently.

### Android

Already wired. The manifest declares an intent-filter on `MainActivity`:

```xml
<intent-filter>
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="showoff" android:host="add" />
</intent-filter>
```

Install the app, click the button on a phone with Firefox, and Android offers ShowOff as the handler. Once chosen, the `AddMediaDialog` opens prefilled — TMDB metadata fetched in the background.

### Desktop (Windows)

Already wired for packaged builds. On first launch the app self-registers the
`showoff://` handler — it writes `HKCU:\Software\Classes\showoff` pointing at its
own exe (no admin needed), so an end user just installs ShowOff and runs it once.
See `ensureWindowsProtocolRegistered()` in `composeApp/.../Main.kt`.

The scripts in `install/` remain for cases the app can't cover itself:

| Script | Use when |
|---|---|
| `register-protocol-dev.ps1 -ProjectRoot "D:\Projets\ai\ShowOff_All"` | Dev workflow with no packaged exe. Drops a `.cmd` launcher that shells out to `gradlew :composeApp:run --args="<uri>"`. Cold-launch is slow (10–30s). |
| `register-protocol.ps1 -ExePath "C:\path\to\ShowOff.exe"` | Manual fallback to point the handler at a specific packaged exe by hand. |

Both write under `HKCU:\Software\Classes\showoff`, no admin needed. Remove with `unregister-protocol.ps1`.

Test:

```powershell
start showoff://add?imdb=tt1375666
```

**Known limitation:** if ShowOff is already running, the OS launches a *second* instance with the URI. The new instance picks up the prefill correctly, but you'll end up with two windows. Real single-instance routing requires `jpackage` + JNI / IPC; left out of scope.

### macOS / Linux

Not wired yet. The Compose `Main.kt` already accepts the URI as a CLI arg, so the pieces are there — you just need to register the scheme with `Info.plist` / `~/.local/share/applications/showoff.desktop` respectively.

## Why the manifest overrides Content-Security-Policy

Firefox MV3 silently adds `upgrade-insecure-requests` to the default CSP of extension pages. With that directive in force, a `fetch("http://192.168.11.111:8080/...")` from the popup or background script gets rewritten to `https://…` before it leaves the browser — and since the Ktor server only speaks HTTP, the fetch fails with a generic `NetworkError`. The `content_security_policy.extension_pages` block in `manifest.json` replaces the default with one that omits the upgrade directive so plain-HTTP LAN traffic is allowed.

If you ever move the server to HTTPS, you can drop that override.

## Files

```
browserExtension/firefox/
├── manifest.json            MV3 manifest
├── background.js            auth, /media sync, message routing, icon updates
├── content.js               injects the floating pill on IMDb title pages
├── content.css              pill styling
├── popup.html/.js/.css      toolbar popup: login + library count + per-page actions
├── options.html/.js         settings (server URL)
├── icons/                   purple (default) + green (in-library) SVG icons
└── install/                 Windows protocol-handler scripts
```

Compose-side plumbing lives at:
- `composeApp/src/commonMain/.../DeepLink.kt` — URI parser
- `composeApp/src/commonMain/.../App.kt` — new `prefillImdbId` parameter on `ShowOffApp`
- `composeApp/src/androidMain/.../MainActivity.kt` — intent + `onNewIntent` handling
- `composeApp/src/jvmMain/.../Main.kt` — CLI arg parsing
- `composeApp/src/androidMain/AndroidManifest.xml` — intent-filter
