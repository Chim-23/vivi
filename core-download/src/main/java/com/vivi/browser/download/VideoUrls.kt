package com.vivi.browser.download

import android.net.Uri
import java.net.URLDecoder
import java.util.UUID

object VideoUrls {
    fun isLikelyDirectMp4(url: String): Boolean {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return path.endsWith(".mp4") || Regex("""\.mp4(\.|$)""").containsMatchIn(path)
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

    fun suggestFileName(url: String, forceMp4: Boolean): String {
        if (forceMp4) return "vivi_${UUID.randomUUID().toString().take(8)}.mp4"
        val decoded = runCatching {
            URLDecoder.decode(Uri.parse(url).lastPathSegment.orEmpty(), "UTF-8")
        }.getOrDefault("video")
        val base = decoded.ifBlank { "video" }
            .substringBefore('#')
            .substringBefore('?')
            .replace(Regex("""[^\w.\-]"""), "_")
            .take(80)
        if (base.contains('.')) return base
        return when {
            url.contains(".m3u8", true) -> "$base.m3u8"
            url.contains(".webm", true) -> "$base.webm"
            else -> "$base.bin"
        }
    }
}