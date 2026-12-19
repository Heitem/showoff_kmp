package com.heitemol.showoff.update

import com.heitemol.showoff.shared.dto.PlatformDownloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import kotlin.system.exitProcess

/**
 * Installs updates in place on Windows (download the MSI, run it, relaunch); elsewhere,
 * and when not running from an installed build, opens the download in the browser.
 */
class DesktopUpdateInstaller : UpdateInstaller {
    private val os = System.getProperty("os.name").orEmpty().lowercase()
    private val isWindows = "win" in os

    // Set by the jpackage launcher; absent when run from Gradle.
    private val appExe: String? = System.getProperty("jpackage.app-path")

    override fun downloadUrl(downloads: PlatformDownloads): String? = when {
        isWindows -> downloads.windows
        "mac" in os || "darwin" in os -> downloads.macos
        else -> downloads.linux
    }

    override suspend fun install(url: String, onProgress: (Float?) -> Unit) {
        if (!isWindows || appExe == null || !url.endsWith(".msi", ignoreCase = true)) {
            Desktop.getDesktop().browse(URI(url))
            return
        }
        val dir = File(System.getProperty("java.io.tmpdir"), "ShowOff-update").apply { mkdirs() }
        val msi = File(dir, "ShowOff.msi")
        downloadFile(url, msi, onProgress)

        // msiexec replaces the app's files, so the app quits first; the script relaunches it.
        val script = File(dir, "install.cmd")
        script.writeText(
            "@echo off\r\n" +
                "msiexec /i \"${msi.absolutePath}\" /passive /norestart\r\n" +
                "start \"\" \"$appExe\"\r\n"
        )
        ProcessBuilder("cmd", "/c", script.absolutePath).start()
        exitProcess(0)
    }
}

/** Streams [url] into [target], reporting progress; replaces [target] only once complete. */
internal suspend fun downloadFile(url: String, target: File, onProgress: (Float?) -> Unit) =
    withContext(Dispatchers.IO) {
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        try {
            if (conn.responseCode !in 200..299) error("Download failed: HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong
            val part = File(target.path + ".part")
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastReported = -1
                    while (true) {
                        ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastReported) {
                                lastReported = pct
                                withContext(Dispatchers.Main) { onProgress(done.toFloat() / total) }
                            }
                        }
                    }
                }
            }
            if (total > 0 && part.length() != total) error("Download incomplete")
            target.delete()
            if (!part.renameTo(target)) error("Couldn't save the download")
        } finally {
            conn.disconnect()
        }
    }