package com.heitemol.showoff.network

import android.content.Context
import java.io.File

/**
 * Stores the JWT in the app's private `filesDir`. That directory is isolated per-app
 * by the Android sandbox — only our UID can read it.
 */
actual class TokenStorage(context: Context) {
    private val file: File = File(context.filesDir, "showoff.token")

    actual fun load(): String? = runCatching {
        if (file.exists()) file.readText().trim().takeIf { it.isNotEmpty() } else null
    }.getOrNull()

    actual fun save(token: String) {
        file.writeText(token)
    }

    actual fun clear() {
        if (file.exists()) file.delete()
    }
}
