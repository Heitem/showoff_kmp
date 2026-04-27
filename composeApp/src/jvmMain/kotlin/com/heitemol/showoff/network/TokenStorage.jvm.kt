package com.heitemol.showoff.network

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

/**
 * Stores the JWT at ~/.showoff/token, 0600 on POSIX (user r/w only).
 * On Windows we rely on the user profile's default ACL.
 */
actual class TokenStorage {
    private val dir = File(System.getProperty("user.home"), ".showoff").apply { mkdirs() }
    private val file = File(dir, "token")

    actual fun load(): String? = runCatching {
        if (file.exists()) file.readText().trim().takeIf { it.isNotEmpty() } else null
    }.getOrNull()

    actual fun save(token: String) {
        file.writeText(token)
        runCatching {
            val perms = PosixFilePermissions.fromString("rw-------")
            Files.setPosixFilePermissions(file.toPath(), perms)
        } // silently ignored on Windows
    }

    actual fun clear() {
        if (file.exists()) file.delete()
    }
}
