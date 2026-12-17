package com.vivi.browser.web

import java.net.HttpURLConnection
import java.net.URL

object VideoPrechecker {

    fun isPlayable(videoUrl: String, referer: String?): Boolean {
        if (!videoUrl.startsWith("http")) return false
        return try {
            probe(videoUrl, referer, "HEAD") || probe(videoUrl, referer, "GET")
        } catch (_: Exception) {
            false
        }
    }

    private fun probe(videoUrl: String, referer: String?, method: String): Boolean {
        val conn = (URL(videoUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("Range", "bytes=0-4095")
            referer?.let { setRequestProperty("Referer", it) }
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36",
            )
        }
        return try {
            conn.connect()
            val code = conn.responseCode
            if (code !in 200..299 && code != 206) return false
            val type = conn.contentType?.lowercase().orEmpty()
            if (type.startsWith("video/") || type.contains("application/vnd.apple.mpegurl")) {
                return true
            }
            if (method == "GET" || conn.responseCode == 206) {
                val snippet = conn.inputStream.bufferedReader().readText().take(4096)
                return looksLikeVideoPayload(videoUrl, snippet)
            }
            false
        } finally {
            conn.disconnect()
        }
    }

    private fun looksLikeVideoPayload(url: String, body: String): Boolean {
        if (url.contains(".m3u8", ignoreCase = true) || body.contains("#EXTM3U")) return true
        if (url.contains(".mpd", ignoreCase = true)) return body.contains("<MPD")
        if (body.contains("ftyp", ignoreCase = true)) return true
        return false
    }
}