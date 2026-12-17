package com.vivi.browser.web

import android.webkit.JavascriptInterface
import android.webkit.WebView

class VideoJsBridge(
    private val onUrl: (String, String?) -> Unit,
) {
    @JavascriptInterface
    fun onVideoUrl(url: String, poster: String?) {
        if (!url.startsWith("http")) return
        val posterUrl = poster?.trim()?.takeIf { it.startsWith("http") }
        onUrl(url, posterUrl)
    }

    @JavascriptInterface
    fun onVideoUrl(url: String) {
        onVideoUrl(url, null)
    }

    companion object {
        const val NAME = "ViviVideo"
    }
}

fun WebView.attachVideoBridge(onUrl: (String, String?) -> Unit) {
    addJavascriptInterface(VideoJsBridge(onUrl), VideoJsBridge.NAME)
}