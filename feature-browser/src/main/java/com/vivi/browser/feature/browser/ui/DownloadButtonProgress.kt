package com.vivi.browser.feature.browser.ui

import com.vivi.browser.download.DownloadListItem
import kotlin.math.roundToInt

private val ACTIVE_DOWNLOAD_STATUSES = setOf("queued", "running", "paused", "transcoding")

data class VideoDownloadButtonUi(
    val progressLabel: String? = null,
    val completed: Boolean = false,
)

fun List<DownloadListItem>.downloadButtonUiForUrl(url: String): VideoDownloadButtonUi {
    val item = filter { it.url == url }.maxByOrNull { it.createdAt } ?: return VideoDownloadButtonUi()
    if (item.status == "completed") {
        return VideoDownloadButtonUi(completed = true)
    }
    if (item.status !in ACTIVE_DOWNLOAD_STATUSES) {
        return VideoDownloadButtonUi()
    }
    val label = item.progress?.let { progress ->
        "${(progress * 100f).roundToInt()}%"
    } ?: when (item.status) {
        "transcoding" -> "转码"
        "queued" -> "0%"
        else -> "…"
    }
    return VideoDownloadButtonUi(progressLabel = label)
}
