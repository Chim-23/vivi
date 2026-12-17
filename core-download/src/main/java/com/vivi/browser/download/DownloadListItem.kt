package com.vivi.browser.download

data class DownloadListItem(
    val id: Long,
    val url: String,
    val fileName: String,
    val filePath: String,
    val createdAt: Long,
    val systemDownloadId: Long = 0,
    val status: String,
    /** 0f..1f；转码等未知总量时为 null */
    val progress: Float?,
    val statusLabel: String,
    val sizeLabel: String?,
    val canOpenFile: Boolean,
    val canOpenFolder: Boolean,
)