package com.vivi.browser.download

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object ImageJpegTranscoder {

    fun transcodeUrlToJpeg(
        url: String,
        referer: String?,
        userAgent: String,
        outputPath: String,
    ): Result<Unit> = runCatching {
        val temp = File.createTempFile("vivi_img", ".bin")
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 30_000
                readTimeout = 120_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                referer?.let { setRequestProperty("Referer", it) }
            }
            conn.connect()
            check(conn.responseCode in 200..299) { "HTTP ${conn.responseCode}" }
            conn.inputStream.use { input ->
                temp.outputStream().use { out -> input.copyTo(out) }
            }
            transcodeFileToJpeg(temp, outputPath).getOrThrow()
        } finally {
            temp.delete()
        }
    }

    fun transcodeFileToJpeg(input: File, outputPath: String): Result<Unit> = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(input.absolutePath, bounds)
        val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 4096, 4096)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeFile(input.absolutePath, opts)
            ?: error("无法解码图片")
        try {
            val out = File(outputPath)
            out.parentFile?.mkdirs()
            out.outputStream().use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) {
                    error("JPEG 写入失败")
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        if (width <= 0 || height <= 0) return 1
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            var halfHeight = height / 2
            var halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}