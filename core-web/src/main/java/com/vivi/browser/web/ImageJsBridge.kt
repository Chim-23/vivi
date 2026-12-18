package com.vivi.browser.web

import android.webkit.JavascriptInterface
import android.webkit.WebView

class ImageJsBridge(
    private val webView: WebView,
    private val onImageUrl: (String) -> Unit,
) {
    @JavascriptInterface
    fun onImageTap(url: String) {
        val normalized = normalizeHttpImageUrl(url) ?: return
        webView.post { onImageUrl(normalized) }
    }

    companion object {
        const val NAME = "ViviImage"

        internal fun normalizeHttpImageUrl(raw: String): String? {
            var u = raw.trim()
            if (u.isEmpty()) return null
            if (u.startsWith("//")) u = "https:$u"
            return u.takeIf {
                it.startsWith("http://", ignoreCase = true) ||
                    it.startsWith("https://", ignoreCase = true)
            }
        }
    }
}

fun WebView.attachImageBridge(onImageUrl: (String) -> Unit) {
    addJavascriptInterface(ImageJsBridge(this, onImageUrl), ImageJsBridge.NAME)
}