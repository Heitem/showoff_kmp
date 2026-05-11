package com.heitemol.showoff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import coil3.compose.AsyncImage

@Preview
@Composable
fun AsyncPoster(
    modifier: Modifier = Modifier,
    url: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    previewable: Boolean = false,
) {
    val cleaned = url?.trim().takeUnless { it.isNullOrBlank() }
    var showPreview by remember { mutableStateOf(false) }
    val canPreview = previewable && cleaned != null
    val previewableModifier = if (canPreview) {
        Modifier.clickable { showPreview = true }
    } else {
        Modifier
    }
    Box(
        modifier = modifier.background(DarkSurfaceVariant).then(previewableModifier),
        contentAlignment = Alignment.Center
    ) {
        if (cleaned != null) {
            AsyncImage(
                modifier = Modifier.matchParentSize(),
                model = cleaned,
                contentDescription = null,
                contentScale = contentScale,
            )
        } else {
            Text(
                text = "🎬",
                color = TextTertiary
            )
        }
    }
    if (showPreview && cleaned != null) {
        PosterPreviewDialog(
            url = cleaned,
            onDismiss = { showPreview = false },
        )
    }
}
