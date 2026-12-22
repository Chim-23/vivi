package com.vivi.browser.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun CroppedThumbnailImage(
    bitmap: ImageBitmap,
    modifier: Modifier = Modifier,
    blurred: Boolean = false,
    blurRadius: Dp = 28.dp,
) {
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = modifier
            .fillMaxSize()
            .then(if (blurred) Modifier.blur(blurRadius) else Modifier),
        contentScale = ContentScale.Crop,
    )
}