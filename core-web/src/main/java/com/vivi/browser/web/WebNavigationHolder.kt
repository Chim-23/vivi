package com.vivi.browser.web

import android.webkit.WebView

object WebNavigationHolder {
    private val map = mutableMapOf<String, WebView>()

    fun register(tabId: String, webView: WebView) {
        map[tabId] = webView
    }

    fun unregister(tabId: String) {
        map.remove(tabId)
    }

    fun getWebView(tabId: String): WebView? = map[tabId]

    fun goBack(tabId: String): Boolean {
        val wv = map[tabId] ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(tabId: String): Boolean {
        val wv = map[tabId] ?: return false
        return if (wv.canGoForward()) {
            wv.goForward()
            true
        } else {
            false
        }
    }
}