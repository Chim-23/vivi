package com.vivi.browser.download

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Base64
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.UUID

/** 网页内联图（blob / data / 看图缓存文件）落盘到 Download/vivi。 */
object InlineImageSave {

    const val STORED_URL_MARKER: String = "inline:local"

    fun isInlineSource(url: String): Boolean {
        val t = url.trim()
        return t.startsWith("data:image/", ignoreCase = true) ||
            t.startsWith("blob:", ignoreCase = true) ||
            isGalleryCacheFileUrl(t)
    }

    fun isGalleryCacheFileUrl(url: String): Boolean {
        val path = localPath(url) ?: return false
        return path.contains("/gallery-inline/") && File(path).isFile
    }

    fun localPath(url: String): String? = when {
        url.startsWith("file://", ignoreCase = true) -> Uri.parse(url).path
        url.startsWith("/") -> url
        else -> null
    }

    fun saveToDownloads(
        context: Context,
        sourceUrl: String,
        fileName: String,
        convertToJpeg: Boolean,
    ): Result<File> = runCatching {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "vivi",
        ).apply { mkdirs() }
        val safeName = ImageUrls.sanitizeFileName(fileName, fallback = defaultName(convertToJpeg))
        val output = File(dir, safeName)
        val t = sourceUrl.trim()
        when {
            isGalleryCacheFileUrl(t) || localPath(t)?.let { File(it).isFile } == true -> {
                val src = File(localPath(t)!!)
                src.copyTo(output, overwrite = true)
            }
            t.startsWith("data:image/", ignoreCase = true) -> {
                writeDataUrlBytes(t, output)
            }
            else -> error("不支持的图片地址")
        }
        if (convertToJpeg && !safeName.lowercase().endsWith(".jpg") && !safeName.lowercase().endsWith(".jpeg")) {
            val jpeg = File(dir, safeName.substringBeforeLast('.') + ".jpg")
            ImageJpegTranscoder.transcodeFileToJpeg(output, jpeg.absolutePath).getOrThrow()
            if (jpeg.absolutePath != output.absolutePath) output.delete()
            return@runCatching jpeg
        }
        output
    }

    private fun defaultName(jpeg: Boolean): String =
        "vivi_${UUID.randomUUID().toString().take(8)}.${if (jpeg) "jpg" else "png"}"

    private fun writeDataUrlBytes(dataUrl: String, output: File) {
        val comma = dataUrl.indexOf(',')
        if (comma < 0) error("data URL 无效")
        val meta = dataUrl.substring(0, comma)
        val payload = dataUrl.substring(comma + 1)
        val bytes = if (meta.contains(";base64", ignoreCase = true)) {
            val normalized = payload.replace("\\s".toRegex(), "")
            Base64.decode(normalized, Base64.DEFAULT)
        } else {
            URLDecoder.decode(payload, StandardCharsets.UTF_8).toByteArray(StandardCharsets.UTF_8)
        }
        if (bytes.isEmpty()) error("data URL 为空")
        output.parentFile?.mkdirs()
        output.writeBytes(bytes)
    }
}