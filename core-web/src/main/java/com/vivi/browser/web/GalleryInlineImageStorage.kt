package com.vivi.browser.web

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.UUID

/** 将页面内解析出的 `data:image/...` 落成缓存文件，供 Coil 等库稳定加载。 */
object GalleryInlineImageStorage {

    fun isCachedGalleryFile(url: String): Boolean {
        val path = localPath(url)
        return path != null && File(path).isFile
    }

    fun localPath(url: String): String? = when {
        url.startsWith("file://", ignoreCase = true) -> Uri.parse(url).path
        url.startsWith("/") -> url
        else -> null
    }

    /**
     * @return `file://` 绝对路径；失败返回 null
     */
    fun storeDataUrl(context: Context, dataUrl: String): String? {
        if (!WebPageImageResolver.isInlineDisplayable(dataUrl)) return null
        val comma = dataUrl.indexOf(',')
        if (comma < 0) return null
        val meta = dataUrl.substring(0, comma)
        val payload = dataUrl.substring(comma + 1)
        val ext = when {
            meta.contains("png", ignoreCase = true) -> "png"
            meta.contains("webp", ignoreCase = true) -> "webp"
            meta.contains("gif", ignoreCase = true) -> "gif"
            else -> "jpg"
        }
        val bytes = runCatching {
            if (meta.contains(";base64", ignoreCase = true)) {
                val normalized = payload.replace("\\s".toRegex(), "")
                Base64.decode(normalized, Base64.DEFAULT)
            } else {
                URLDecoder.decode(payload, StandardCharsets.UTF_8).toByteArray(StandardCharsets.UTF_8)
            }
        }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        val dir = File(context.cacheDir, "gallery-inline").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.$ext")
        return runCatching {
            file.writeBytes(bytes)
            "file://${file.absolutePath}"
        }.getOrNull()
    }
}