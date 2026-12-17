package com.vivi.browser.feature.browser.ui

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

private object VideoThumbnailCache {
    private val bitmaps = ConcurrentHashMap<String, ImageBitmap>()

    fun key(videoUrl: String, posterUrl: String?): String {
        val poster = posterUrl?.trim()?.takeIf { it.isNotBlank() }
        if (poster != null) return "poster:$poster"
        return "video:${videoUrl.trim().substringBefore("#").removeSuffix("/")}"
    }

    fun get(key: String): ImageBitmap? = bitmaps[key]

    fun put(key: String, bitmap: ImageBitmap) {
        bitmaps[key] = bitmap
    }
}

@Composable
fun VideoThumbnail(
    videoUrl: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
) {
    val cacheKey = remember(videoUrl, posterUrl) { VideoThumbnailCache.key(videoUrl, posterUrl) }
    var frame by remember(cacheKey) { mutableStateOf(VideoThumbnailCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        VideoThumbnailCache.get(cacheKey)?.let {
            frame = it
            return@LaunchedEffect
        }
        val loaded = loadVideoThumbnail(posterUrl, videoUrl)
        if (loaded != null) {
            VideoThumbnailCache.put(cacheKey, loaded)
            frame = loaded
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        frame?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } ?: Icon(
            Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private suspend fun loadVideoThumbnail(posterUrl: String?, videoUrl: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        posterUrl?.let { loadHttpBitmap(it) }
            ?: loadVideoFrame(videoUrl)
    }

private fun loadHttpBitmap(url: String): ImageBitmap? = try {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 6_000
        readTimeout = 6_000
        instanceFollowRedirects = true
    }
    conn.inputStream.use { stream ->
        BitmapFactory.decodeStream(stream)?.asImageBitmap()
    }
} catch (_: Exception) {
    null
}

private fun loadVideoFrame(videoUrl: String): ImageBitmap? {
    if (videoUrl.contains(".m3u8") || videoUrl.contains(".mpd")) return null
    return try {
        MediaMetadataRetriever().use { retriever ->
            retriever.setDataSource(videoUrl, emptyMap())
            retriever.getFrameAtTime(0)?.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }
}