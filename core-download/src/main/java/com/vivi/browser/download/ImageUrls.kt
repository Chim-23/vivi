package com.vivi.browser.download

import android.net.Uri
import java.net.URLDecoder
import java.util.UUID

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

    fun suggestFileName(url: String, forceJpeg: Boolean): String {
        if (forceJpeg) return "vivi_${UUID.randomUUID().toString().take(8)}.jpg"
        val trimmed = url.trim()
        if (trimmed.length > 512 ||
            trimmed.startsWith("data:", ignoreCase = true) ||
            trimmed.startsWith("blob:", ignoreCase = true)
        ) {
            return "vivi_${UUID.randomUUID().toString().take(8)}.png"
        }
        val decoded = runCatching {
            URLDecoder.decode(Uri.parse(url).lastPathSegment.orEmpty(), "UTF-8")
        }.getOrDefault("image")
        val base = decoded.ifBlank { "image" }
            .substringBefore('#')
            .substringBefore('?')
            .replace(Regex("""[^\w.\-]"""), "_")
            .take(80)
        if (base.contains('.')) return base
        return "$base.jpg"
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