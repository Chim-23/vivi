package com.vivi.browser.reader

import java.net.URI
import java.util.Locale

data class GalleryImageInfoField(
    val label: String,
    val value: String,
)

object GalleryImageInfo {

    fun fields(
        image: GalleryImage,
        gallery: ImageGalleryState?,
        loadError: String? = null,
    ): List<GalleryImageInfoField> = buildList {
        add(GalleryImageInfoField("地址", image.url))
        formatLabel(image.url)?.let { add(GalleryImageInfoField("格式", it)) }
        mimeGuess(image.url)?.let { add(GalleryImageInfoField("MIME（推测）", it)) }
        fileName(image.url)?.let { add(GalleryImageInfoField("文件名", it)) }
        hostLabel(image.url)?.let { add(GalleryImageInfoField("主机", it)) }
        schemeLabel(image.url)?.let { add(GalleryImageInfoField("协议", it)) }
        if (image.alt.isNotBlank()) add(GalleryImageInfoField("说明", image.alt))
        if (image.width > 0 || image.height > 0) {
            add(GalleryImageInfoField("页面标注尺寸", "${image.width} × ${image.height}"))
        }
        gallery?.sourceUrl?.takeIf { it.isNotBlank() }?.let {
            add(GalleryImageInfoField("来源网页", it))
        }
        if (gallery != null && gallery.sourceUrl.isNotBlank()) {
            add(GalleryImageInfoField("Referer", "已附带"))
        } else if (gallery != null) {
            add(GalleryImageInfoField("Referer", "未附带"))
        }
        gallery?.cookieHeader?.takeIf { it.isNotBlank() }?.let {
            add(GalleryImageInfoField("Cookie", "已附带（${cookieSummary(it)}）"))
        } ?: gallery?.let {
            add(GalleryImageInfoField("Cookie", "未附带"))
        }
        gallery?.userAgent?.takeIf { it.isNotBlank() }?.let {
            add(GalleryImageInfoField("User-Agent", truncateMiddle(it, 72)))
        } ?: gallery?.let {
            add(GalleryImageInfoField("User-Agent", "未附带"))
        }
        loadError?.takeIf { it.isNotBlank() }?.let {
            add(GalleryImageInfoField("加载错误", it))
        }
    }

    fun formatLabel(url: String): String? {
        val ext = extensionFromUrl(url) ?: return when {
            url.startsWith("data:image/", ignoreCase = true) ->
                url.substringAfter("data:image/").substringBefore(';').ifBlank { null }?.uppercase()
            url.startsWith("content://", ignoreCase = true) -> "本地 content"
            url.startsWith("file://", ignoreCase = true) -> "本地 file"
            else -> "未知"
        }
        return when (ext.lowercase(Locale.ROOT)) {
            "jpg", "jpeg" -> "JPEG"
            "png" -> "PNG"
            "webp" -> "WebP"
            "gif" -> "GIF"
            "avif" -> "AVIF"
            "svg", "svgz" -> "SVG"
            "bmp" -> "BMP"
            "ico" -> "ICO"
            "heic", "heif" -> "HEIC/HEIF"
            else -> ext.uppercase(Locale.ROOT)
        }
    }

    fun mimeGuess(url: String): String? {
        if (url.startsWith("data:image/", ignoreCase = true)) {
            val raw = url.substringAfter("data:image/").substringBefore(';')
            return raw.ifBlank { null }?.let { "image/$it" }
        }
        return when (extensionFromUrl(url)?.lowercase(Locale.ROOT)) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "avif" -> "image/avif"
            "svg", "svgz" -> "image/svg+xml"
            "bmp" -> "image/bmp"
            "ico" -> "image/x-icon"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            else -> null
        }
    }

    fun truncateMiddle(text: String, maxLen: Int): String {
        if (text.length <= maxLen) return text
        if (maxLen < 8) return text.take(maxLen)
        val head = maxLen / 2 - 1
        val tail = maxLen - head - 1
        return text.take(head) + "…" + text.takeLast(tail)
    }

    private fun extensionFromUrl(url: String): String? {
        if (url.isBlank()) return null
        return runCatching {
            val path = when {
                url.startsWith("http://", ignoreCase = true) ||
                    url.startsWith("https://", ignoreCase = true) ||
                    url.startsWith("content://", ignoreCase = true) ||
                    url.startsWith("file://", ignoreCase = true) -> URI(url).path
                else -> url.substringBefore('?').substringBefore('#')
            }
            val file = path.substringAfterLast('/', "")
            val ext = file.substringAfterLast('.', "")
            ext.takeIf { it.isNotBlank() && it != file }
        }.getOrNull()
    }

    private fun fileName(url: String): String? = runCatching {
        when {
            url.startsWith("http://", ignoreCase = true) ||
                url.startsWith("https://", ignoreCase = true) -> {
                val name = URI(url).path.substringAfterLast('/')
                name.takeIf { it.isNotBlank() }
            }
            url.startsWith("content://", ignoreCase = true) ||
                url.startsWith("file://", ignoreCase = true) -> url.substringAfterLast('/').takeIf { it.isNotBlank() }
            else -> null
        }
    }.getOrNull()

    private fun hostLabel(url: String): String? = runCatching {
        when {
            url.startsWith("http://", ignoreCase = true) ||
                url.startsWith("https://", ignoreCase = true) -> URI(url).host
            url.startsWith("content://", ignoreCase = true) -> "content"
            url.startsWith("file://", ignoreCase = true) -> "file"
            else -> null
        }
    }.getOrNull()

    private fun schemeLabel(url: String): String? = runCatching {
        when {
            url.startsWith("http://", ignoreCase = true) -> "http"
            url.startsWith("https://", ignoreCase = true) -> "https"
            url.startsWith("content://", ignoreCase = true) -> "content"
            url.startsWith("file://", ignoreCase = true) -> "file"
            url.startsWith("data:", ignoreCase = true) -> "data"
            else -> null
        }
    }.getOrNull()

    private fun cookieSummary(header: String): String {
        val parts = header.count { it == ';' } + 1
        return "${parts.coerceAtLeast(1)} 项"
    }
}