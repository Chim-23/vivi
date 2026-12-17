package com.vivi.browser.web

import android.webkit.WebChromeClient
import android.webkit.WebView

class ViviWebChromeClient(
    private val onProgressChanged: (Int) -> Unit,
    private val onTitle: (String?) -> Unit,
) : WebChromeClient() {
    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        onProgressChanged(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        onTitle(title)
    }
}