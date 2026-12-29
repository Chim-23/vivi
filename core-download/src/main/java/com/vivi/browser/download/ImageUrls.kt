package com.vivi.browser.download


object ImageUrls {
    fun isCommonRaster(url: String, fileName: String = ""): Boolean {
        val path = (fileName.ifBlank { url }).substringBefore('#').substringBefore('?').lowercase()
        return path.endsWith(".jpg") ||
            path.endsWith(".jpeg") ||
            path.endsWith(".png") ||
            path.endsWith(".bmp")
    }

    fun needsJpegConversionPrompt(url: String): Boolean = !isCommonRaster(url)

    fun sanitizeFileName(raw: String, fallback: String = "image.jpg"): String {
        val trimmed = raw.trim().ifBlank { fallback }
        val cleaned = trimmed
            .replace(Regex("""[\\/:*?"<>|\n\r\t]"""), "_")
            .trim('.')
            .take(160)
        return cleaned.ifBlank { fallback }
    }

    fun suggestFileName(url: String, forceJpeg: Boolean): String =
        MediaDownloadNames.randomViviName(inferImageExt(url, forceJpeg))

    internal fun inferImageExt(url: String, forceJpeg: Boolean): String {
        if (forceJpeg) return "jpg"
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return when {
            path.endsWith(".png") -> "png"
            path.endsWith(".webp") -> "webp"
            path.endsWith(".gif") -> "gif"
            path.endsWith(".avif") -> "avif"
            path.endsWith(".bmp") -> "bmp"
            path.endsWith(".jpeg") || path.endsWith(".jpg") -> "jpg"
            else -> "jpg"
        }
    }

    fun isImageFileName(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return lower.endsWith(".jpg") ||
            lower.endsWith(".jpeg") ||
            lower.endsWith(".png") ||
            lower.endsWith(".webp") ||
            lower.endsWith(".gif") ||
            lower.endsWith(".bmp") ||
            lower.endsWith(".avif") ||
            lower.endsWith(".heic")
    }
}