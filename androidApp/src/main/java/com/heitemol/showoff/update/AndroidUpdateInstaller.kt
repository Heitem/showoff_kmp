package com.heitemol.showoff.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.heitemol.showoff.shared.dto.PlatformDownloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI

/** Downloads the new APK and hands it to the system package installer. */
class AndroidUpdateInstaller(private val context: Context) : UpdateInstaller {
    override fun downloadUrl(downloads: PlatformDownloads): String? = downloads.android

    override suspend fun install(url: String, onProgress: (Float?) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            error("Allow ShowOff to install apps, then tap Retry.")
        }
        val apk = File(context.cacheDir, "updates/ShowOff.apk").apply { parentFile?.mkdirs() }
        downloadFile(url, apk, onProgress)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** Streams [url] into [target], reporting progress; replaces [target] only once complete. */
private suspend fun downloadFile(url: String, target: File, onProgress: (Float?) -> Unit) =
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