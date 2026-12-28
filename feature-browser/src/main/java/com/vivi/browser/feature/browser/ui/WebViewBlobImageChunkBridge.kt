package com.vivi.browser.feature.browser.ui

import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.vivi.browser.web.GalleryInlineImageStorage
import com.vivi.browser.web.WebPageImageResolver
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 大图 data URL 无法经 evaluateJavascript 一次带回，分片写入缓存文件后供 Coil 加载。
 */
internal class WebViewBlobImageChunkBridge(
    private val webView: WebView,
    private val bridgeName: String,
    private val onFinished: (String?) -> Unit,
) {
    private val delivered = AtomicBoolean(false)
    private val chunks = ArrayList<String>()
    private var mimeHint: String = "image/jpeg"

    fun install() {
        webView.addJavascriptInterface(this, bridgeName)
    }

    fun dispose() {
        runCatching { webView.removeJavascriptInterface(bridgeName) }
    }

    fun deliverOnce(displayUrl: String?) {
        if (!delivered.compareAndSet(false, true)) return
        Handler(Looper.getMainLooper()).post {
            dispose()
            onFinished(displayUrl)
        }
    }

    @JavascriptInterface
    fun begin(totalChunks: Int, mimeType: String?) {
        chunks.clear()
        val n = totalChunks.coerceAtLeast(1)
        repeat(n) { chunks.add("") }
        mimeHint = mimeType?.trim().orEmpty().ifBlank { "image/jpeg" }
    }

    @JavascriptInterface
    fun chunk(index: Int, data: String?) {
        if (index < 0 || index >= chunks.size) return
        chunks[index] = data.orEmpty()
    }

    @JavascriptInterface
    fun complete() {
        val base64 = chunks.joinToString("")
        if (base64.isBlank()) {
            deliverOnce(null)
            return
        }
        val bytes = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()
        if (bytes == null || bytes.isEmpty()) {
            deliverOnce(null)
            return
        }
        val ext = when {
            mimeHint.contains("png", ignoreCase = true) -> "png"
            mimeHint.contains("webp", ignoreCase = true) -> "webp"
            mimeHint.contains("gif", ignoreCase = true) -> "gif"
            else -> "jpg"
        }
        val dir = File(webView.context.cacheDir, "gallery-inline").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.$ext")
        val fileUrl = runCatching {
            file.writeBytes(bytes)
            "file://${file.absolutePath}"
        }.getOrNull()
        deliverOnce(fileUrl?.takeIf { WebPageImageResolver.isGalleryLoadable(it) })
    }

    @JavascriptInterface
    fun onResolved(dataUrl: String?) {
        val raw = dataUrl?.trim().orEmpty()
        if (!WebPageImageResolver.isInlineDisplayable(raw)) {
            deliverOnce(null)
            return
        }
        deliverOnce(GalleryInlineImageStorage.storeDataUrl(webView.context, raw))
    }
}