package com.vivi.browser.download

enum class DownloadListThumbnailBlurMode(val storageValue: String) {
    All("all"),
    Video("video"),
    Image("image"),
    None("none"),
    ;

    fun shouldBlur(fileName: String): Boolean = when (this) {
        None -> false
        All -> true
        Video -> VideoUrls.isVideoFileName(fileName)
        Image -> ImageUrls.isImageFileName(fileName)
    }

    companion object {
        fun fromStorage(raw: String?): DownloadListThumbnailBlurMode = when (raw?.trim()?.lowercase()) {
            "video" -> Video
            "image" -> Image
            "none", "off" -> None
            "all" -> All
            else -> All
        }
    }
}