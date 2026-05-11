package com.heitemol.showoff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    contentScale: ContentScale = ContentScale.Crop
) {
    val cleaned = url?.trim().takeUnless { it.isNullOrBlank() }
    Box(
        modifier = modifier.background(DarkSurfaceVariant),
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
}
