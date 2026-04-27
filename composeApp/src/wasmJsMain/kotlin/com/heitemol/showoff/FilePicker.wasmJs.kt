@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.heitemol.showoff

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.browser.document
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.events.Event
import org.w3c.files.FileReader

/**
 * Browser file picker: lazily creates a hidden `<input type="file" accept=".txt">`
 * and clicks it on demand. Each click resets `value` so picking the same file twice
 * still fires `onchange`. Reads the file as text via FileReader, then forwards to
 * `onPicked` on the next event-loop tick (FileReader is async).
 */
@Composable
actual fun rememberFilePicker(onPicked: (String?) -> Unit): () -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    val input = remember {
        (document.createElement("input") as HTMLInputElement).apply {
            type = "file"
            accept = ".txt,text/plain"
            // Keep it in the DOM but invisible — some browsers ignore .click() on detached nodes.
            style.display = "none"
            document.body?.appendChild(this)
        }
    }
    return remember(input) {
        {
            input.onchange = { _: Event ->
                val file = input.files?.item(0)
                if (file == null) {
                    currentOnPicked(null)
                } else {
                    val reader = FileReader()
                    reader.onload = { _: Event ->
                        currentOnPicked(reader.result?.toString())
                    }
                    reader.onerror = { _: Event -> currentOnPicked(null) }
                    reader.readAsText(file)
                }
            }
            input.value = ""
            input.click()
        }
    }
}
