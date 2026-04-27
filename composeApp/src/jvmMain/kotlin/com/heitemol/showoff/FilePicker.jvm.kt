package com.heitemol.showoff

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.FileDialog
import java.awt.Frame

@Composable
actual fun rememberFilePicker(onPicked: (String?) -> Unit): () -> Unit {
    return remember(onPicked) {
        {
            val dialog = FileDialog(null as Frame?, "Select text file", FileDialog.LOAD)
            dialog.setFilenameFilter { _, name -> name.endsWith(".txt", ignoreCase = true) }
            dialog.isVisible = true
            val file = dialog.files.firstOrNull()
            val content = file?.let { runCatching { it.readText() }.getOrNull() }
            onPicked(content)
        }
    }
}
