package com.vivi.browser.download

import kotlin.math.roundToInt

private val ACTIVE_DOWNLOAD_STATUSES = setOf("queued", "running", "paused", "transcoding")

data class DownloadUrlButtonUi(
    val progressLabel: String? = null,
    val completed: Boolean = false,
)

fun List<DownloadListItem>.downloadButtonUiForUrl(url: String): DownloadUrlButtonUi {
    val item = filter { it.url == url }.maxByOrNull { it.createdAt } ?: return DownloadUrlButtonUi()
    if (item.status == "completed") {
        return DownloadUrlButtonUi(completed = true)
    }
    if (item.status !in ACTIVE_DOWNLOAD_STATUSES) {
        return DownloadUrlButtonUi()
    }
    val label = item.progress?.let { progress ->
        "${(progress * 100f).roundToInt()}%"
    } ?: when (item.status) {
        "transcoding" -> "转码"
        "queued" -> "0%"
        else -> "…"
    }
    return DownloadUrlButtonUi(progressLabel = label)
}