package com.heitemol.showoff

import java.util.concurrent.atomic.AtomicBoolean

private val registrationStarted = AtomicBoolean(false)
private const val PROTOCOL_KEY = """HKCU\Software\Classes\showoff"""

/**
 * Self-applies the same `showoff://` handler registration as
 * browserExtension/firefox/install/register-protocol.ps1, so a packaged
 * Windows build wires up the protocol on its own instead of the user running
 * the script by hand.
 *
 * No-op unless this is a jpackage-packaged run on Windows: `jpackage.app-path`
 * is only set for the native launcher, which is also the exact exe we want the
 * OS to invoke for `showoff://` links. Under `gradle run` there is no exe, so
 * the dev workflow keeps using register-protocol-dev.ps1.
 */
fun ensureWindowsProtocolRegistered() {
    if (!registrationStarted.compareAndSet(false, true)) return
    if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) return
    val exe = System.getProperty("jpackage.app-path")?.takeIf(String::isNotBlank) ?: return

    Thread({ registerShowoffProtocol(exe) }, "showoff-protocol-registration")
        .apply { isDaemon = true }
        .start()
}

private fun registerShowoffProtocol(exe: String) {
    val command = "\"$exe\" \"%1\""
    if (currentOpenCommand() == command) return
    runCatching {
        reg("add", PROTOCOL_KEY, "/ve", "/d", "URL:ShowOff Protocol", "/f")
        reg("add", PROTOCOL_KEY, "/v", "URL Protocol", "/t", "REG_SZ", "/d", "", "/f")
        reg("add", "$PROTOCOL_KEY\\DefaultIcon", "/ve", "/d", "\"$exe\",1", "/f")
        reg("add", "$PROTOCOL_KEY\\shell\\open\\command", "/ve", "/d", command, "/f")
    }
}

private fun currentOpenCommand(): String? = runCatching {
    val process = ProcessBuilder("reg", "query", "$PROTOCOL_KEY\\shell\\open\\command", "/ve")
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    process.waitFor()
    output.lineSequence()
        .firstOrNull { "REG_SZ" in it }
        ?.substringAfter("REG_SZ")
        ?.trim()
        ?.ifEmpty { null }
}.getOrNull()

private fun reg(vararg args: String) {
    ProcessBuilder(listOf("reg", *args))
        .redirectErrorStream(true)
        .start()
        .waitFor()
}
