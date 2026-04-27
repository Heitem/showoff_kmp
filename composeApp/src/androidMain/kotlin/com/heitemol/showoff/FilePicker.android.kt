package com.heitemol.showoff

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberFilePicker(onPicked: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnPicked by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val content = uri?.let {
            runCatching {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    stream.bufferedReader().readText()
                }
            }.getOrNull()
        }
        currentOnPicked(content)
    }
    return { launcher.launch(arrayOf("text/plain", "text/*", "*/*")) }
}
