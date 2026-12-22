package com.vivi.browser.web

enum class VideoPrecheckStatus {
    /** 未开启预检，视为可播放 */
    SKIPPED,
    CHECKING,
    PLAYABLE,
    REJECTED,
}

data class DetectedVideo(
    val url: String,
    val posterUrl: String? = null,
    /** 本机已完成下载的绝对路径，用于播放列表缩略图 */
    val localFilePath: String? = null,
    val precheckStatus: VideoPrecheckStatus = VideoPrecheckStatus.SKIPPED,
) {
    val isListedForPlayback: Boolean
        get() = precheckStatus == VideoPrecheckStatus.SKIPPED ||
            precheckStatus == VideoPrecheckStatus.PLAYABLE
}

object VideoUrlKeys {
    /** 用于列表去重，避免同一资源因片段、尾斜杠等重复出现 */
    fun dedupeKey(url: String): String {
        val trimmed = url.trim().substringBefore("#")
        return trimmed.removeSuffix("/")
    }
}