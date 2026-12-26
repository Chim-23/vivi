package com.vivi.browser.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import com.vivi.browser.web.GalleryInlineImageStorage
import com.vivi.browser.web.WebPageImageResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun isBlobImageUrl(url: String): Boolean =
    url.startsWith("blob:", ignoreCase = true)

private fun isDataImageUrl(url: String): Boolean =
    WebPageImageResolver.isInlineDisplayable(url)

internal fun needsGalleryLocalPrepare(url: String): Boolean =
    WebPageImageResolver.needsGalleryLocalPrepare(url)

/**
 * `blob:` / `data:image` 不能交给 Coil 字符串加载；先落本地文件再显示。
 */
@Composable
fun GalleryBlobOrNetworkImage(
    image: GalleryImage,
    gallery: ImageGalleryState,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    resolveBlobToLocalFile: suspend (String) -> String? = { null },
    onLoadError: (String) -> Unit = {},
    loading: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurface)
        }
    },
    errorPanel: @Composable (String?) -> Unit,
) {
    val url = image.url
    val context = LocalContext.current

    if (!needsGalleryLocalPrepare(url)) {
        SubcomposeAsyncImage(
            model = buildGalleryImageRequest(context, url, gallery),
            imageLoader = GalleryImageLoader.get(context),
            contentDescription = image.alt,
            contentScale = contentScale,
            modifier = modifier,
            loading = { loading() },
            error = {
                val err = (painter.state as? AsyncImagePainter.State.Error)
                    ?.result?.throwable?.let { it.message ?: it::class.java.simpleName }
                errorPanel(err)
            },
        )
        return
    }

    var displayUrl by remember(url) { mutableStateOf<String?>(null) }
    var failed by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        val localFile = when {
            isBlobImageUrl(url) -> resolveBlobToLocalFile(url)
            isDataImageUrl(url) -> withContext(Dispatchers.IO) {
                GalleryInlineImageStorage.storeDataUrl(context.applicationContext, url)
            }
            else -> null
        }
        if (localFile.isNullOrBlank() || !WebPageImageResolver.isGalleryLoadable(localFile)) {
            failed = true
            onLoadError("无法解析网页内图片")
        } else {
            displayUrl = localFile
        }
    }

    when {
        displayUrl != null -> {
            SubcomposeAsyncImage(
                model = buildGalleryImageRequest(context, displayUrl!!, gallery),
                imageLoader = GalleryImageLoader.get(context),
                contentDescription = image.alt,
                contentScale = contentScale,
                modifier = modifier,
                loading = { loading() },
                error = {
                    val err = (painter.state as? AsyncImagePainter.State.Error)
                        ?.result?.throwable?.let { it.message ?: it::class.java.simpleName }
                    failed = true
                    errorPanel(err)
                },
            )
        }
        failed -> errorPanel("网页内图片加载失败")
        else -> loading()
    }
}