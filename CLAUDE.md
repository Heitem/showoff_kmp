# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

ShowOff is a media tracker (movies, TV, anime, games) built as a Kotlin Multiplatform
client plus a Ktor backend. A single Compose UI runs on Android, Desktop (JVM), and Web
(Wasm); the server is the source of truth and is reached over HTTP. There is also a
Firefox extension that deep-links titles into the app.

## Modules

Four Gradle modules (see `settings.gradle.kts`); type-safe project accessors are enabled,
so depend on them as `projects.shared` etc.

- **`:shared`** — the client/server contract. KMP module with `shared.dto.*` (serializable
  request/response DTOs) and `shared.model.MediaItem`. Both `:server` and `:composeApp`
  depend on it; change a DTO here and both sides must agree.
- **`:composeApp`** — the KMP client (a *library*, via the Android KMP library plugin).
  Targets `android()`, `jvm()` (desktop), and `wasmJs()` (web). All UI lives here.
- **`:androidApp`** — the Android application (`com.android.application`) that wraps
  `:composeApp`. Holds `MainActivity`, the manifest, and release signing.
- **`:server`** — the Ktor/Netty backend (`backend.*`). Packaged as a fat JAR named
  `imdb-scraper.jar`.

iOS is **not** a configured target despite the template README and any `iosApp/` scaffolding —
`:composeApp` declares no Apple targets and there is no `iosMain`.

## Architecture (the parts that span files)

**Client ↔ server.** The client never persists data of record locally; every entry point
builds the same object graph by hand:

```
createHttpClient { token } → AuthApi / MediaApi / TmdbService → AuthRepository / RemoteMediaRepository → ShowOffApp
```

- `ShowOffApp` (`composeApp/.../App.kt`) is the one shared root composable. The three entry
  points wire it up identically: desktop `jvmMain/Main.kt`, Android `androidApp/.../MainActivity.kt`,
  web `wasmJsMain/main.kt`.
- **All HTTP targets `SERVER_BASE_URL`** — a single hardcoded constant in
  `composeApp/.../network/ServerConfig.kt` (currently `http://192.168.11.111:8080`). Change it
  to point at `http://localhost:8080` for local dev.
- **Token wiring has a deliberate cycle-break:** the `HttpClient` needs a token provider, but
  the token comes from `AuthRepository`, which needs the client. The entry points declare a
  reassignable `var tokenSource` captured by the client lambda, then point it at the repo once
  built. Preserve this pattern when editing entry points.
- `RemoteMediaRepository` is an in-memory `StateFlow` cache with optimistic updates after each
  server success. There is a second, **dormant** `MediaRepository(ShowOffDatabase)` backed by
  SQLDelight (`ShowOffDatabase`, drivers in `data/Database.*.kt`) that no entry point currently
  uses — don't assume offline persistence is active.

**expect/actual shims** (one `commonMain` declaration + per-platform `*.android.kt`/`*.jvm.kt`/`*.wasmJs.kt`):
`HttpClientFactory` (OkHttp on Android, CIO on JVM, JS on Wasm), `TokenStorage`, `FilePicker`,
`Platform`, `DateUtils`, `Scrollbar`, `PointerEvents`, `Database`.

**Server.** `backend/Application.kt`'s `module()` installs plugins (CORS before auth so OPTIONS
preflight succeeds, ContentNegotiation, JWT, StatusPages) and mounts all routes in
`backend/routes/`:
- `imdbRoutes` — TMDB-backed search/detail (`/search`, `/title/{id}`, `/movies`, `/tv`, `/anime`);
  `rawg-`-prefixed ids route to `RawgClient` for games.
- `authRoutes` (`/auth/register`, `/auth/login`, `/me`), `mediaRoutes` (`/media` CRUD, JWT-protected).
- `extensionRoutes` (`/extension/*` serves the built `.xpi`), `versionRoutes`
  (`/api/version/latest`), `downloadRoutes` (`/downloads/{name}`).

Persistence is Exposed + SQLite (`DatabaseFactory.init`); auth is JWT (HS256) + bcrypt; TMDB/RAWG
responses are cached with Caffeine. The server also bundles the Firefox extension into its
resources at build time (`packExtensionXpi` task in `server/build.gradle.kts`) so a deployed jar
serves it without the source tree.

**Deep links / extension.** `showoff://add?imdb=tt...` is parsed by `DeepLink` (commonMain), with
a web fallback of `?add=tt...`. Desktop registers the scheme via
`ProtocolRegistration.ensureWindowsProtocolRegistered()` (self-registers on first launch of a
packaged build) or the scripts in `browserExtension/firefox/install/`; Android declares it in the
manifest intent-filter.

**Desktop packaging specifics** (`composeApp/build.gradle.kts`):
- The macOS-style custom title bar uses **JetBrains Runtime (JBR)** window decorations, and
  `jpackage` needs a full JDK. The build auto-downloads a matching JBR *SDK* (override with
  `-Pjbrsdk.home=<path>` / `JBRSDK_HOME`), falling back to an Adoptium 21 toolchain.
- `jpackage` **cannot cross-build**: an MSI can only be built on Windows, `.dmg` on macOS, `.deb`
  on Linux. The deploy scripts work around this by uploading only the host's artifacts.
- `BuildConfig.VERSION` is code-generated (`generateDesktopBuildConfig`) and passed to
  `UpdateCheckHost` (see Updates below).

## Common commands

Use `./gradlew` on macOS/Linux or `.\gradlew.bat` on Windows (this repo is developed primarily on
Windows — see the PowerShell scripts in `scripts/` and `browserExtension/`).

```bash
# Desktop (JVM)
./gradlew :composeApp:run                       # run the desktop app
./gradlew :composeApp:packageMsi                # Windows installer (packageDmg / packageDeb on those hosts)

# Android (app module is :androidApp, NOT :composeApp)
./gradlew :androidApp:assembleDebug
./gradlew :androidApp:assembleRelease           # signed if keystore.properties exists, else unsigned

# Web (Wasm)
./gradlew :composeApp:wasmJsBrowserDevelopmentRun                 # dev server
./gradlew :composeApp:wasmJsBrowserDistribution                  # prod build → composeApp/build/dist/wasmJs/productionExecutable

# Server (requires TMDB_API_KEY; see Configuration)
TMDB_API_KEY=... ./gradlew :server:run
./gradlew :server:buildFatJar                   # → server/build/libs/imdb-scraper.jar

# Verify / tests
./gradlew check                                 # compile + verification (there is no lint tooling configured)
./gradlew test                                  # NOTE: no tests exist yet, though test deps are wired
./gradlew :server:test --tests "com.heitemol.showoff.backend.SomeTest"   # single test, once tests exist
```

## Updates

`UpdateCheckHost` (`composeApp/.../update/UpdateCheck.kt`) runs at startup on desktop and Android:
it reads `/api/version/latest` (the server's `release.json`) and offers newer versions. Platform
installers implement `UpdateInstaller`: `DesktopUpdateInstaller` (jvmMain) downloads the MSI, runs
`msiexec` and relaunches the app on an installed Windows build, and opens the browser elsewhere;
`AndroidUpdateInstaller` (androidApp) downloads the APK and opens the system installer through a
`FileProvider`. `scripts/deploy-downloads.ps1` uploads the builds and then publishes `release.json`.

## Server configuration

`server/src/main/resources/application.conf`, each key overridable by an env var:

- **`TMDB_API_KEY`** — required; the server refuses to start without it.
- `RAWG_API_KEY` — optional; game search/detail is disabled if unset.
- `JWT_SECRET` — required in production (default is an insecure dev value).
- `DB_PATH`, `EXTENSION_PATH`, `RELEASE_MANIFEST_PATH`, `DOWNLOADS_PATH`, `PORT`, `TMDB_LANGUAGE`.

The server is self-hosted at `192.168.11.111:8080`. `scripts/deploy-*.ps1` build and `scp` the
respective artifacts there (`deploy-downloads.ps1` = MSI+APK, `deploy-server.ps1` = fat jar,
`deploy-web.ps1` = Wasm dist); the server reads downloads live, so no restart is needed.

## Gotchas

- The app version lives in one place, `showoff.version` in `gradle.properties`; desktop, Android
  (`versionName`, plus a `versionCode` derived from it) and the server all read it. Bump it for every
  release: installed apps only offer an update when `release.json`'s version is higher than theirs.
- Android release signing reads `keystore.properties` at the repo root (git-ignored); without it,
  the release build still succeeds but the APK is unsigned.
- `androidResources.enable = true` is set deliberately in the KMP Android target — without it,
  Compose resources are not packaged and fail at runtime.
- Toolchains differ by module: `:server` uses JVM 17, `:composeApp`/`:androidApp` compile to JVM 17,
  but desktop packaging runs on a JBR/Adoptium 21 runtime.
