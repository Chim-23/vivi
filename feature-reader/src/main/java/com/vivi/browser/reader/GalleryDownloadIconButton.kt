package com.vivi.browser.reader

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vivi.browser.download.DownloadUrlButtonUi

@Composable
fun GalleryDownloadIconButton(
    ui: DownloadUrlButtonUi,
    imageUrl: String,
    onDownload: () -> Unit,
    onOpenDownloads: (String) -> Unit,
    tint: Color = Color.White,
    buttonSize: Dp = 48.dp,
    iconSize: Dp = 24.dp,
) {
    val openDownloads = ui.completed || ui.progressLabel != null
    IconButton(
        onClick = if (openDownloads) {
            { onOpenDownloads(imageUrl) }
        } else {
            onDownload
        },
        modifier = Modifier.size(buttonSize),
    ) {
        when {
            ui.completed -> {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "查看下载",
                    modifier = Modifier.size(iconSize),
                    tint = tint,
                )
            }
            else -> {
                val label = ui.progressLabel
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                    )
                } else {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = "下载图片",
                        modifier = Modifier.size(iconSize),
                        tint = tint,
                    )
                }
            }
        }
    }
}