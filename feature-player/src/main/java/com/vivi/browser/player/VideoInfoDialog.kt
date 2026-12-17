package com.vivi.browser.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.MimeTypes

@Composable
fun VideoInfoDialog(
    videoUrl: String,
    posterUrl: String?,
    referer: String?,
    onDismiss: () -> Unit,
    onCopyUrl: () -> Unit,
) {
    val scroll = rememberScrollState()
    val mime = guessVideoMimeLabel(videoUrl)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("视频信息") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VideoInfoField(label = "文件名", value = playerVideoLabel(videoUrl))
                VideoInfoField(label = "播放地址", value = videoUrl, selectable = true)
                posterUrl?.takeIf { it.isNotBlank() }?.let { poster ->
                    VideoInfoField(label = "封面地址", value = poster, selectable = true)
                }
                VideoInfoField(label = "媒体类型", value = mime ?: "未知")
                referer?.takeIf { it.isNotBlank() }?.let { page ->
                    VideoInfoField(label = "来源页", value = page, selectable = true)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCopyUrl) {
                Text("复制播放地址")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        },
    )
}

@Composable
private fun VideoInfoField(
    label: String,
    value: String,
    selectable: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (selectable) {
            SelectionContainer {
                Text(text = value, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Text(text = value, style = MaterialTheme.typography.bodySmall)
        }
    }
}

fun playerVideoLabel(url: String): String {
    if (url.startsWith("content:")) {
        val seg = android.net.Uri.parse(url).lastPathSegment
        if (!seg.isNullOrBlank()) {
            return java.net.URLDecoder.decode(seg, Charsets.UTF_8.name())
        }
    }
    if (url.startsWith("file:")) {
        return runCatching { java.io.File(java.net.URI(url)).name }.getOrElse { url }
    }
    val path = runCatching { java.net.URI(url).path }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: url.substringAfter("://").substringAfter('/')
    val segment = path.substringAfterLast('/').takeIf { it.isNotBlank() } ?: url
    return java.net.URLDecoder.decode(segment, Charsets.UTF_8.name())
}

fun guessVideoMimeLabel(url: String): String? {
    val label = playerVideoLabel(url).lowercase()
    return when {
        url.contains(".m3u8", ignoreCase = true) || label.endsWith(".m3u8") ->
            MimeTypes.APPLICATION_M3U8
        url.contains(".mpd", ignoreCase = true) || label.endsWith(".mpd") ->
            MimeTypes.APPLICATION_MPD
        url.contains(".mp4", ignoreCase = true) || label.endsWith(".mp4") ->
            MimeTypes.VIDEO_MP4
        url.contains(".webm", ignoreCase = true) || label.endsWith(".webm") ->
            MimeTypes.VIDEO_WEBM
        url.contains(".mkv", ignoreCase = true) || label.endsWith(".mkv") ->
            "video/x-matroska"
        url.startsWith("content:") || url.startsWith("file:") ->
            mimeFromFileName(label)
        else -> null
    }
}

private fun mimeFromFileName(lowerName: String): String = when {
    lowerName.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
    lowerName.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
    lowerName.endsWith(".mkv") -> "video/x-matroska"
    else -> MimeTypes.VIDEO_MP4
}