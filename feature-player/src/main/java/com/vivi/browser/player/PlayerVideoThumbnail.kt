package com.vivi.browser.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.vivi.browser.design.CroppedThumbnailImage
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
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

internal object PlayerThumbnailCache {
    private val bitmaps = ConcurrentHashMap<String, ImageBitmap>()

    fun key(videoUrl: String, posterUrl: String?, localFilePath: String?): String {
        localFilePath?.trim()?.takeIf { it.isNotBlank() }?.let { return "local:$it" }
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
fun PlayerVideoThumbnail(
    videoUrl: String,
    posterUrl: String?,
    localFilePath: String? = null,
    modifier: Modifier = Modifier,
    blurThumbnail: Boolean = false,
) {
    val context = LocalContext.current.applicationContext
    val cacheKey = remember(videoUrl, posterUrl, localFilePath) {
        PlayerThumbnailCache.key(videoUrl, posterUrl, localFilePath)
    }
    var frame by remember(cacheKey) { mutableStateOf(PlayerThumbnailCache.get(cacheKey)) }
    LaunchedEffect(cacheKey, context) {
        PlayerThumbnailCache.get(cacheKey)?.let {
            frame = it
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            loadThumbnailBitmap(context, videoUrl, posterUrl, localFilePath)
        }
        if (loaded != null) {
            PlayerThumbnailCache.put(cacheKey, loaded)
            frame = loaded
        }
    }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        frame?.let { bitmap ->
            CroppedThumbnailImage(
                bitmap = bitmap,
                modifier = Modifier.fillMaxSize(),
                blurred = blurThumbnail,
            )
        } ?: Icon(
            Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun loadThumbnailBitmap(
    context: Context,
    videoUrl: String,
    posterUrl: String?,
    localFilePath: String?,
): ImageBitmap? {
    localFilePath?.trim()?.takeIf { it.isNotBlank() }?.let { path ->
        loadVideoFrameFromPath(path)?.let { return it }
    }
    posterUrl?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { poster ->
        loadHttpBitmap(poster)?.let { return it }
    }
    return loadVideoFrame(context, videoUrl)
}

private fun loadHttpBitmap(url: String): ImageBitmap? = try {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 6_000
        readTimeout = 6_000
        instanceFollowRedirects = true
    }
    conn.inputStream.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
} catch (_: Exception) {
    null
}

private fun loadVideoFrameFromPath(absolutePath: String): ImageBitmap? {
    val file = File(absolutePath)
    if (!file.isFile) return null
    return try {
        MediaMetadataRetriever().use { retriever ->
            retriever.setDataSource(file.absolutePath)
            extractRepresentativeFrame(retriever)
        }
    } catch (_: Exception) {
        null
    }
}

private fun loadVideoFrame(context: Context, videoUrl: String): ImageBitmap? {
    val lower = videoUrl.lowercase()
    if (lower.contains(".m3u8") || lower.contains(".mpd")) return null
    if (videoUrl.startsWith("content://")) {
        val uri = Uri.parse(videoUrl)
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                MediaMetadataRetriever().use { retriever ->
                    retriever.setDataSource(pfd.fileDescriptor)
                    extractRepresentativeFrame(retriever)
                }
            }
        } catch (_: Exception) {
            null
        } ?: try {
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(context, uri)
                extractRepresentativeFrame(retriever)
            }
        } catch (_: Exception) {
            null
        }
    }
    return try {
        MediaMetadataRetriever().use { retriever ->
            when {
                videoUrl.startsWith("file://") -> retriever.setDataSource(context, Uri.parse(videoUrl))
                videoUrl.startsWith("http://") || videoUrl.startsWith("https://") -> {
                    retriever.setDataSource(videoUrl, emptyMap())
                }
                else -> retriever.setDataSource(videoUrl)
            }
            extractRepresentativeFrame(retriever)
        }
    } catch (_: Exception) {
        null
    }
}

/** 多时间点、多策略取帧，避免部分 MP4 在 0s 无关键帧或 content URI 读不出首帧。 */
private fun extractRepresentativeFrame(retriever: MediaMetadataRetriever): ImageBitmap? {
    val sampleUs = longArrayOf(
        1_000_000L,
        0L,
        2_000_000L,
        5_000_000L,
    )
    val options = intArrayOf(
        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
        MediaMetadataRetriever.OPTION_CLOSEST,
    )
    var fallback: Bitmap? = null
    for (timeUs in sampleUs) {
        for (option in options) {
            val bmp = retriever.getFrameAtTime(timeUs, option) ?: continue
            if (fallback == null) fallback = bmp
            if (!isMostlyBlankFrame(bmp)) {
                return bmp.asImageBitmap()
            }
        }
    }
    return fallback?.asImageBitmap()
}

private fun isMostlyBlankFrame(bitmap: Bitmap): Boolean {
    if (bitmap.width < 2 || bitmap.height < 2) return false
    val w = bitmap.width
    val h = bitmap.height
    val points = arrayOf(
        w / 4 to h / 4,
        w / 2 to h / 2,
        3 * w / 4 to 3 * h / 4,
    )
    var dark = 0
    for ((x, y) in points) {
        val c = bitmap.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1))
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        if (r < 20 && g < 20 && b < 20) dark++
    }
    return dark == points.size
}