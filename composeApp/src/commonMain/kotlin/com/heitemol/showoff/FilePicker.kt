package com.heitemol.showoff

import androidx.compose.runtime.Composable

@Composable
expect fun rememberFilePicker(onPicked: (String?) -> Unit): () -> Unit
