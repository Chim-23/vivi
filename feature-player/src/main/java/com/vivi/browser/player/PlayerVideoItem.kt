package com.vivi.browser.player

data class PlayerVideoItem(
    val url: String,
    val posterUrl: String? = null,
    val localFilePath: String? = null,
)