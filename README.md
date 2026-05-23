ShowOff is a media tracker (movies, TV, anime, games): a Kotlin Multiplatform Compose client
that runs on Android, Desktop (JVM), and Web (Wasm), backed by a Ktor server. A companion
Firefox extension deep-links titles into the app.

> For architecture and a full command reference, see [CLAUDE.md](./CLAUDE.md).

Modules:

* [/composeApp](./composeApp/src) — the shared Compose UI client (Android, Desktop/JVM, Web/Wasm).
  `commonMain` holds cross-platform code; `jvmMain`, `androidMain`, and `wasmJsMain` hold the
  platform-specific bits (entry points and expect/actual implementations).
* [/androidApp](./androidApp/src) — the Android application that wraps `composeApp`.
* [/server](./server/src/main/kotlin) — the Ktor backend (the source of truth, reached over HTTP).
* [/shared](./shared/src) — DTOs and models shared between the client and server.

iOS is not currently configured — there is no Apple target in `composeApp` yet.

### Build and Run Android Application

To build and run the development version of the Android app, use the run configuration from the run widget
in your IDE’s toolbar or build it directly from the terminal:
- on macOS/Linux
  ```shell
  ./gradlew :androidApp:assembleDebug
  ```
- on Windows
  ```shell
  .\gradlew.bat :androidApp:assembleDebug
  ```

### Build and Run Desktop (JVM) Application

To build and run the development version of the desktop app, use the run configuration from the run widget
in your IDE’s toolbar or run it directly from the terminal:
- on macOS/Linux
  ```shell
  ./gradlew :composeApp:run
  ```
- on Windows
  ```shell
  .\gradlew.bat :composeApp:run
  ```

### Build and Run Server

The server requires a TMDB API key — set `TMDB_API_KEY` in the environment (and `JWT_SECRET`
before exposing it). See [server/src/main/resources/application.conf](./server/src/main/resources/application.conf)
for all options.

To build and run the development version of the server, use the run configuration from the run widget
in your IDE’s toolbar or run it directly from the terminal:
- on macOS/Linux
  ```shell
  ./gradlew :server:run
  ```
- on Windows
  ```shell
  .\gradlew.bat :server:run
  ```

### Build and Run Web Application

The web client targets Wasm (there is no JS target). Run the dev server:
- on macOS/Linux
  ```shell
  ./gradlew :composeApp:wasmJsBrowserDevelopmentRun
  ```
- on Windows
  ```shell
  .\gradlew.bat :composeApp:wasmJsBrowserDevelopmentRun
  ```

For a production build, use `:composeApp:wasmJsBrowserDistribution` (output in
`composeApp/build/dist/wasmJs/productionExecutable`).

### iOS

iOS is not yet wired up — `composeApp` declares no Apple target. The shared Compose UI is
written to be portable, so adding iOS later is mostly a matter of declaring the targets and
an entry point.

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html),
[Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform/#compose-multiplatform),
[Kotlin/Wasm](https://kotl.in/wasm/), [Ktor](https://ktor.io/docs/).