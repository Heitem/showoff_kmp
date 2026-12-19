package com.heitemol.showoff.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.heitemol.showoff.ShowOffTheme
import com.heitemol.showoff.shared.dto.LatestVersion
import com.heitemol.showoff.shared.dto.PlatformDownloads
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Platform side of in-app updates. */
interface UpdateInstaller {
    /** This platform's download in [downloads], or null if none is published. */
    fun downloadUrl(downloads: PlatformDownloads): String?

    /**
     * Downloads [url] and starts the system installer, or opens the URL where that isn't
     * supported. [onProgress] gets 0..1, or null while the size is unknown. Throws on failure.
     */
    suspend fun install(url: String, onProgress: (Float?) -> Unit)
}

/** The published release, or null if the server has none or is unreachable. */
suspend fun fetchLatestVersion(client: HttpClient, baseUrl: String): LatestVersion? = runCatching {
    val resp = client.get("$baseUrl/api/version/latest")
    if (resp.status.isSuccess()) resp.body<LatestVersion>() else null
}.getOrElse { if (it is CancellationException) throw it else null }

/** True if dotted version [remote] is higher than [current] ("1.10.0" > "1.9.2"). */
fun isNewer(remote: String, current: String): Boolean {
    val r = remote.split(".").mapNotNull { it.toIntOrNull() }
    val c = current.split(".").mapNotNull { it.toIntOrNull() }
    if (r.isEmpty() || c.isEmpty()) return false
    for (i in 0 until maxOf(r.size, c.size)) {
        val ri = r.getOrElse(i) { 0 }
        val ci = c.getOrElse(i) { 0 }
        if (ri != ci) return ri > ci
    }
    return false
}

private sealed interface UpdateStep {
    data object Offer : UpdateStep
    data class Downloading(val progress: Float?) : UpdateStep
    data class Failed(val message: String) : UpdateStep
}

/** Checks for a newer release once, then offers to download and install it. */
@Composable
fun UpdateCheckHost(
    client: HttpClient,
    baseUrl: String,
    currentVersion: String,
    installer: UpdateInstaller,
) {
    var update by remember { mutableStateOf<LatestVersion?>(null) }
    var step by remember { mutableStateOf<UpdateStep>(UpdateStep.Offer) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val latest = fetchLatestVersion(client, baseUrl) ?: return@LaunchedEffect
        if (isNewer(latest.version, currentVersion) && installer.downloadUrl(latest.downloads) != null) {
            update = latest
        }
    }

    val latest = update ?: return
    val url = installer.downloadUrl(latest.downloads) ?: return
    val close = { if (!latest.mandatory) update = null }
    val start = {
        step = UpdateStep.Downloading(null)
        scope.launch {
            try {
                installer.install(url) { step = UpdateStep.Downloading(it) }
                // The system installer has taken over (the desktop app exits before this).
                update = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                step = UpdateStep.Failed(e.message ?: "Download failed")
            }
        }
        Unit
    }

    ShowOffTheme {
        when (val s = step) {
            UpdateStep.Offer -> AlertDialog(
                onDismissRequest = close,
                title = { Text("Update available") },
                text = { Text("ShowOff ${latest.version} is available. You have $currentVersion.") },
                confirmButton = { TextButton(onClick = start) { Text("Update") } },
                dismissButton = if (latest.mandatory) null else {
                    { TextButton(onClick = close) { Text("Later") } }
                },
            )
            is UpdateStep.Downloading -> AlertDialog(
                onDismissRequest = {},
                title = { Text("Updating ShowOff") },
                text = {
                    Column {
                        Text("Downloading ${latest.version}…")
                        Spacer(Modifier.height(12.dp))
                        val progress = s.progress
                        if (progress == null) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                },
                confirmButton = {},
            )
            is UpdateStep.Failed -> AlertDialog(
                onDismissRequest = close,
                title = { Text("Update failed") },
                text = { Text(s.message) },
                confirmButton = { TextButton(onClick = start) { Text("Retry") } },
                dismissButton = if (latest.mandatory) null else {
                    { TextButton(onClick = close) { Text("Close") } }
                },
            )
        }
    }
}