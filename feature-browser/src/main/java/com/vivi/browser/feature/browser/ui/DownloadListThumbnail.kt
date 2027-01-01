package com.vivi.browser.feature.browser.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.CroppedThumbnailImage
import com.vivi.browser.download.DownloadFileActions
import com.vivi.browser.download.DownloadListItem
import com.vivi.browser.download.ImageUrls
import com.vivi.browser.player.PlayerVideoThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DownloadListThumbnail(
    item: DownloadListItem,
    modifier: Modifier = Modifier,
    blurThumbnail: Boolean = true,
) {
    val context = LocalContext.current
    val localPath = remember(item.id, item.filePath, item.fileName, item.canOpenFile) {
        if (!item.canOpenFile) return@remember null
        if (DownloadFileActions.isContentPath(item.filePath)) return@remember null
        val file = DownloadFileActions.resolveFile(context, item.filePath, item.fileName)
        file.takeIf { it.isFile }?.absolutePath
    }
    val localUri = remember(item.id, item.filePath, item.fileName, item.canOpenFile) {
        if (!item.canOpenFile) return@remember null
        DownloadFileActions.localPlaybackUri(context, item.filePath, item.fileName)
    }
    val isImage = ImageUrls.isImageFileName(item.fileName)
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isImage && localPath != null -> DownloadLocalImageThumb(path = localPath, blurThumbnail = blurThumbnail)
            isImage && localUri != null && DownloadFileActions.isContentPath(item.filePath) ->
                DownloadLocalImageThumb(path = localUri, blurThumbnail = blurThumbnail)
            !isImage && localUri != null -> {
                PlayerVideoThumbnail(
                    videoUrl = localUri,
                    posterUrl = null,
                    localFilePath = localPath,
                    modifier = Modifier.fillMaxSize(),
                    blurThumbnail = blurThumbnail,
                )
            }
            isImage -> Icon(Icons.Default.Image, contentDescription = null)
            else -> Icon(Icons.Default.PlayArrow, contentDescription = null)
        }
    }
}

@Composable
private fun DownloadLocalImageThumb(path: String, blurThumbnail: Boolean) {
    val context = LocalContext.current
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                if (path.startsWith("content://")) {
                    val stream = context.contentResolver.openInputStream(Uri.parse(path))
                        ?: return@runCatching null
                    stream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
                } else {
                    BitmapFactory.decodeFile(path)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val frame = bitmap
    if (frame != null) {
        CroppedThumbnailImage(
            bitmap = frame,
            modifier = Modifier.fillMaxSize(),
            blurred = blurThumbnail,
        )
    } else {
        Icon(Icons.Default.Image, contentDescription = null)
    }
}