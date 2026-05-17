package com.heitemol.showoff.backend.routes

import com.heitemol.showoff.shared.dto.ErrorResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Serves the Firefox extension bundle so it can be installed straight from the
 * web app — no manual `about:debugging` dance.
 *
 * Routes:
 *   GET /extension/showoff-imdb.xpi   — zipped extension, application/x-xpinstall
 *   GET /extension/manifest.json      — raw manifest (lets the web app show version)
 *   GET /extension/install            — pretty HTML page with the install button
 *                                       and signing caveats for stable Firefox.
 *
 * The .xpi is zipped on first request from [extensionFolder] and cached in
 * memory. Restart the server to pick up extension changes.
 */
class ExtensionBundle(private val extensionFolder: File) {
    private val cache = AtomicReference<ByteArray>()

    fun exists(): Boolean = extensionFolder.isDirectory &&
        File(extensionFolder, "manifest.json").isFile

    fun manifestJson(): String =
        File(extensionFolder, "manifest.json").readText()

    fun iconBytes(): ByteArray? =
        File(extensionFolder, "icons/icon-96.svg").takeIf { it.isFile }?.readBytes()

    fun xpiBytes(): ByteArray = cache.get() ?: run {
        val bytes = zipDirectory(extensionFolder)
        // Last writer wins — multiple racing first-request callers all produce
        // identical bytes anyway, so we don't bother synchronising.
        cache.set(bytes)
        bytes
    }

    private fun zipDirectory(dir: File): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            dir.walkTopDown()
                .filter { it.isFile }
                .sortedBy { it.relativeTo(dir).path.replace('\\', '/') }
                .forEach { file ->
                    val entryName = file.relativeTo(dir).path.replace('\\', '/')
                    zip.putNextEntry(ZipEntry(entryName))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
        }
        return baos.toByteArray()
    }
}

fun Route.extensionRoutes(bundle: ExtensionBundle) {
    get("/extension/showoff-imdb.xpi") {
        if (!bundle.exists()) {
            call.respond(
                HttpStatusCode.NotFound,
                ErrorResponse("Extension folder not found on server")
            )
            return@get
        }
        call.response.header(
            HttpHeaders.ContentDisposition,
            "attachment; filename=\"showoff-imdb.xpi\""
        )
        call.respondBytes(
            bytes = bundle.xpiBytes(),
            contentType = ContentType("application", "x-xpinstall"),
        )
    }

    get("/extension/manifest.json") {
        if (!bundle.exists()) {
            call.respond(
                HttpStatusCode.NotFound,
                ErrorResponse("Extension folder not found on server")
            )
            return@get
        }
        call.respondText(bundle.manifestJson(), ContentType.Application.Json)
    }

    get("/extension/install") {
        if (!bundle.exists()) {
            call.respondText(
                missingExtensionHtml(),
                ContentType.Text.Html,
                HttpStatusCode.NotFound,
            )
            return@get
        }
        call.respondText(installHtml(), ContentType.Text.Html)
    }

    // Lets the install page show the brand mark without bundling it separately.
    get("/extension/icon.svg") {
        val icon = bundle.iconBytes()
        if (icon == null) {
            call.respond(HttpStatusCode.NotFound)
            return@get
        }
        call.respondBytes(icon, ContentType("image", "svg+xml"))
    }
}

private fun installHtml(): String = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Install ShowOff for IMDb</title>
  <style>
    :root {
      --bg: #0D1117; --surface: #161B22; --surface-high: #2D333B;
      --text: #F0F6FC; --text-2: #8B949E; --text-3: #6E7681;
      --primary: #7C3AED; --pink: #EC4899; --green: #10B981;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100vh;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: var(--bg);
      color: var(--text);
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
    }
    .card {
      max-width: 560px;
      width: 100%;
      background: var(--surface);
      border-radius: 18px;
      padding: 32px;
      box-shadow: 0 24px 60px rgba(0, 0, 0, 0.4);
    }
    h1 {
      font-size: 22px;
      margin: 0 0 4px;
      display: flex;
      align-items: center;
      gap: 12px;
    }
    h1 img { width: 32px; height: 32px; }
    .lede { color: var(--text-2); font-size: 14px; margin: 0 0 24px; }
    .install {
      display: inline-flex;
      align-items: center;
      gap: 10px;
      padding: 12px 20px;
      border-radius: 999px;
      background: linear-gradient(135deg, var(--primary), var(--pink));
      color: #ffffff;
      font-weight: 600;
      font-size: 15px;
      text-decoration: none;
      transition: filter 120ms;
    }
    .install:hover { filter: brightness(1.08); }
    .browser-warn {
      margin-top: 12px;
      padding: 12px 14px;
      border-radius: 10px;
      background: rgba(245, 158, 11, 0.12);
      color: #FCD34D;
      font-size: 13px;
      display: none;
    }
    .section {
      margin-top: 28px;
      padding-top: 20px;
      border-top: 1px solid var(--surface-high);
    }
    h2 {
      font-size: 14px;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: var(--text-3);
      margin: 0 0 12px;
    }
    ol { padding-left: 22px; margin: 0; }
    li { margin-bottom: 10px; font-size: 14px; line-height: 1.5; }
    code {
      background: var(--bg);
      border: 1px solid var(--surface-high);
      padding: 2px 6px;
      border-radius: 5px;
      font-size: 12.5px;
    }
    a { color: #9F67FF; }
  </style>
</head>
<body>
  <div class="card">
    <h1>
      <img src="/extension/icon.svg" alt="" onerror="this.style.display='none'" />
      Install ShowOff for IMDb
    </h1>
    <p class="lede">
      Marks IMDb titles green when they're already in your library and adds new ones with one click.
    </p>

    <a class="install" href="/extension/showoff-imdb.xpi" download>
      Add to Firefox
    </a>

    <div id="browser-warn" class="browser-warn">
      Looks like you're not in Firefox — this extension is Firefox-only for now.
    </div>

    <div class="section">
      <h2>Stable Firefox</h2>
      <p style="margin:0 0 12px; font-size:13.5px; color:var(--text-2);">
        Stable Firefox refuses to install unsigned extensions. Two options:
      </p>
      <ol>
        <li>Submit the XPI to <a href="https://addons.mozilla.org/developers/addon/submit/" target="_blank" rel="noopener">addons.mozilla.org</a> as <em>unlisted</em> — Mozilla signs it without making it public. Replace the .xpi above with the signed file.</li>
        <li>Use <strong>Firefox Developer Edition</strong> or <strong>Nightly</strong>, set <code>xpinstall.signatures.required</code> to <code>false</code> in <code>about:config</code>, then click the button above.</li>
      </ol>
    </div>

    <div class="section">
      <h2>Or: side-load as a temporary add-on</h2>
      <ol>
        <li>Click <strong>Add to Firefox</strong> above to download <code>showoff-imdb.xpi</code>.</li>
        <li>Open <a href="about:debugging#/runtime/this-firefox" target="_blank">about:debugging</a> → <strong>Load Temporary Add-on…</strong></li>
        <li>Pick the downloaded <code>.xpi</code> file. Works until you restart Firefox.</li>
      </ol>
    </div>
  </div>

  <script>
    if (!/Firefox\//.test(navigator.userAgent)) {
      document.getElementById('browser-warn').style.display = 'block';
    }
  </script>
</body>
</html>
""".trimIndent()

private fun missingExtensionHtml(): String = """
<!DOCTYPE html>
<html><head><meta charset="utf-8" /><title>Extension not deployed</title></head>
<body style="font-family: sans-serif; padding: 32px;">
  <h1>Extension folder missing</h1>
  <p>The server can't find <code>browserExtension/firefox/manifest.json</code> relative to its working directory.</p>
  <p>Run the server from the project root (so it can see the extension folder), or set the <code>EXTENSION_PATH</code> env var.</p>
</body></html>
""".trimIndent()
