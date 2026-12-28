package com.vivi.browser.reader

import android.content.Context
import coil.request.ImageRequest
import com.vivi.browser.web.GalleryInlineImageStorage
import com.vivi.browser.web.WebPageImageResolver
import java.io.File

fun ImageRequest.Builder.applyGalleryHeaders(
    imageUrl: String,
    gallery: ImageGalleryState,
): ImageRequest.Builder {
    if (imageUrl.startsWith("data:", ignoreCase = true) ||
        imageUrl.startsWith("blob:", ignoreCase = true) ||
        galleryLocalFile(imageUrl) != null
    ) {
        return this
    }
    if (gallery.sourceUrl.isNotBlank()) {
        addHeader("Referer", gallery.sourceUrl)
    }
    gallery.cookieHeader?.takeIf { it.isNotBlank() }?.let { addHeader("Cookie", it) }
    gallery.userAgent?.takeIf { it.isNotBlank() }?.let { addHeader("User-Agent", it) }
    addHeader("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
    return this
}

private fun galleryLocalFile(imageUrl: String): File? {
    val path = GalleryInlineImageStorage.localPath(imageUrl) ?: return null
    return File(path).takeIf { it.isFile }
}

fun buildGalleryImageRequest(
    context: Context,
    imageUrl: String,
    gallery: ImageGalleryState,
): ImageRequest {
    val data: Any = galleryLocalFile(imageUrl)
        ?: imageUrl.takeIf { WebPageImageResolver.isGalleryLoadable(imageUrl) }
        ?: imageUrl
    return ImageRequest.Builder(context)
        .data(data)
        .applyGalleryHeaders(imageUrl, gallery)
        .crossfade(true)
        .build()
}