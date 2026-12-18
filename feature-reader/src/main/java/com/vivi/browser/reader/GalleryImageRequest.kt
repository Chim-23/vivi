package com.vivi.browser.reader

import android.content.Context
import coil.request.ImageRequest

fun ImageRequest.Builder.applyGalleryHeaders(
    imageUrl: String,
    gallery: ImageGalleryState,
): ImageRequest.Builder {
    if (gallery.sourceUrl.isNotBlank()) {
        addHeader("Referer", gallery.sourceUrl)
    }
    gallery.cookieHeader?.takeIf { it.isNotBlank() }?.let { addHeader("Cookie", it) }
    gallery.userAgent?.takeIf { it.isNotBlank() }?.let { addHeader("User-Agent", it) }
    addHeader("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
    return this
}

fun buildGalleryImageRequest(
    context: Context,
    imageUrl: String,
    gallery: ImageGalleryState,
): ImageRequest =
    ImageRequest.Builder(context)
        .data(imageUrl)
        .applyGalleryHeaders(imageUrl, gallery)
        .crossfade(true)
        .build()