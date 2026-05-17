package com.heitemol.showoff.update

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.heitemol.showoff.shared.dto.LatestVersion
import com.heitemol.showoff.shared.dto.PlatformDownloads
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import java.awt.Desktop
import java.net.URI

suspend fun fetchLatestVersion(client: HttpClient, baseUrl: String): LatestVersion? {
    val resp = runCatching { client.get("$baseUrl/api/version/latest") }.getOrNull() ?: return null
    if (resp.status == HttpStatusCode.NotFound) return null
    if (!resp.status.isSuccess()) return null
    return runCatching { resp.body<LatestVersion>() }.getOrNull()
}

fun isNewer(remote: String, current: String): Boolean {
    val r = remote.split(".").mapNotNull { it.toIntOrNull() }
    val c = current.split(".").mapNotNull { it.toIntOrNull() }
    if (r.isEmpty() || c.isEmpty()) return false
    val len = maxOf(r.size, c.size)
    for (i in 0 until len) {
        val ri = r.getOrElse(i) { 0 }
        val ci = c.getOrElse(i) { 0 }
        if (ri != ci) return ri > ci
    }
    return false
}

fun PlatformDownloads.forCurrentOs(): String? {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        "win" in os -> windows
        "mac" in os || "darwin" in os -> macos
        else -> linux
    }
}

@Composable
fun UpdateCheckHost(
    client: HttpClient,
    baseUrl: String,
    currentVersion: String,
) {
    var pending by remember { mutableStateOf<LatestVersion?>(null) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val latest = fetchLatestVersion(client, baseUrl) ?: return@LaunchedEffect
        if (isNewer(latest.version, currentVersion)) pending = latest
    }

    val update = pending
    if (update != null && !dismissed) {
        val downloadUrl = update.downloads.forCurrentOs()
        AlertDialog(
            onDismissRequest = { if (!update.mandatory) dismissed = true },
            title = { Text("Update available") },
            text = {
                Text(
                    "ShowOff $currentVersion is installed; ${update.version} is available." +
                        if (downloadUrl == null) "\n\nNo download is published for your platform yet." else ""
                )
            },
            confirmButton = {
                if (downloadUrl != null) {
                    TextButton(onClick = {
                        runCatching { Desktop.getDesktop().browse(URI(downloadUrl)) }
                        if (!update.mandatory) dismissed = true
                    }) { Text("Download") }
                } else {
                    TextButton(onClick = { dismissed = true }) { Text("OK") }
                }
            },
            dismissButton = if (update.mandatory) null else {
                { TextButton(onClick = { dismissed = true }) { Text("Later") } }
            },
        )
    }
}
