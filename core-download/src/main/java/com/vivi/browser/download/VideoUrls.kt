package com.vivi.browser.download

object VideoUrls {
    fun isLikelyDirectMp4(url: String): Boolean {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return path.endsWith(".mp4") || Regex("""\.mp4(\.|$)""").containsMatchIn(path)
    }

    fun isVideoFileName(fileName: String): Boolean {
        if (ImageUrls.isImageFileName(fileName)) return false
        val lower = fileName.lowercase()
        return lower.endsWith(".mp4") ||
            lower.endsWith(".mkv") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".mov") ||
            lower.endsWith(".m4v") ||
            lower.endsWith(".avi") ||
            lower.endsWith(".3gp") ||
            lower.endsWith(".m3u8") ||
            lower.endsWith(".mpd") ||
            lower.endsWith(".ts")
    }

    fun isStreamManifest(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains(".mpd") || lower.contains("format=m3u8")
    }

    fun needsMp4ConversionPrompt(url: String): Boolean = !isLikelyDirectMp4(url)

    fun sanitizeFileName(raw: String, fallback: String = "video.bin"): String {
        val trimmed = raw.trim().ifBlank { fallback }
        val cleaned = trimmed
            .replace(Regex("""[\\/:*?"<>|\n\r\t]"""), "_")
            .trim('.')
            .take(160)
        return cleaned.ifBlank { fallback }
    }

    fun suggestFileName(url: String, forceMp4: Boolean): String =
        MediaDownloadNames.randomViviName(inferVideoExt(url, forceMp4))

    private fun inferVideoExt(url: String, forceMp4: Boolean): String {
        if (forceMp4) return "mp4"
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return when {
            path.endsWith(".mp4") -> "mp4"
            path.endsWith(".mkv") -> "mkv"
            path.endsWith(".webm") -> "webm"
            path.endsWith(".mov") -> "mov"
            path.endsWith(".m4v") -> "m4v"
            path.endsWith(".avi") -> "avi"
            path.endsWith(".3gp") -> "3gp"
            path.endsWith(".ts") -> "ts"
            url.contains(".m3u8", true) -> "m3u8"
            url.contains(".mpd", true) -> "mpd"
            else -> "mp4"
        }
    }
}