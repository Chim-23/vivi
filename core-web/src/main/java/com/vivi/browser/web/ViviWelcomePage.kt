package com.vivi.browser.web

import android.webkit.WebView

private const val WELCOME_SCHEME = "vivi://welcome"

fun String.isViviWelcomeUrl(): Boolean =
    this == WELCOME_SCHEME ||
        this.startsWith("$WELCOME_SCHEME/") ||
        this.contains("vivi.local")

fun String.isBlankTabUrl(): Boolean = isBlank()

/** 地址栏展示用：欢迎页不显示内部占位 URL */
fun String.omniboxDisplayUrl(): String = if (isViviWelcomeUrl()) "" else this

/** 将 WebView 上报的 URL 规范为标签页存储用的逻辑 URL */
fun String.normalizeTabPageUrl(): String = when {
    isBlank() || this == "about:blank" -> ""
    isViviWelcomeUrl() -> BrowserTab.DEFAULT_HOME
    else -> this
}

fun WebView.loadViviWelcome() {
    loadDataWithBaseURL(
        BrowserTab.DEFAULT_HOME,
        """
        <!DOCTYPE html><html><head><meta charset="utf-8"/>
        <meta name="viewport" content="width=device-width,initial-scale=1"/>
        <title>Vivi</title>
        <style>html,body{margin:0;height:100%;background:#f5f6f8}</style>
        </head><body></body></html>
        """.trimIndent(),
        "text/html",
        "UTF-8",
        null,
    )
}

fun WebView.loadBlankPage() {
    loadUrl("about:blank")
}

fun WebView.loadBrowserUrl(url: String) {
    when {
        url.isBlankTabUrl() -> loadBlankPage()
        url.isViviWelcomeUrl() -> loadViviWelcome()
        else -> loadUrl(url)
    }
}