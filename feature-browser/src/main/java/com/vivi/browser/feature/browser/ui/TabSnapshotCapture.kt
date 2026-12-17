package com.vivi.browser.feature.browser.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.WebView
import androidx.compose.ui.graphics.asImageBitmap
import com.vivi.browser.web.isViviWelcomeUrl

object TabSnapshotCapture {
    private const val MAX_WIDTH_PX = 480

    fun captureFromWebView(webView: WebView?, tabId: String): Boolean {
        val wv = webView ?: return false
        if (wv.width <= 0 || wv.height <= 0) return false
        val pageUrl = wv.url.orEmpty()
        if (pageUrl == "about:blank" || pageUrl.isBlank() || pageUrl.isViviWelcomeUrl()) {
            TabSnapshotStore.remove(tabId)
            return false
        }
        val bitmap = try {
            renderWebViewPreview(wv)
        } catch (_: Exception) {
            return false
        } ?: return false
        TabSnapshotStore.put(tabId, bitmap.asImageBitmap())
        return true
    }

    private fun renderWebViewPreview(webView: WebView): Bitmap? {
        val width = webView.width
        val height = webView.height
        if (width <= 0 || height <= 0) return null
        val scale = (MAX_WIDTH_PX.toFloat() / width).coerceAtMost(1f)
        val outW = (width * scale).toInt().coerceAtLeast(1)
        val outH = (height * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        webView.draw(canvas)
        return bitmap
    }
}