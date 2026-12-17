package com.vivi.browser.web

import android.webkit.WebView

/** WebView 已在展示 [tabUrl] 时，不要再 loadUrl，避免后退/前进时整页重载。 */
fun WebView.isDisplayingTabUrl(tabUrl: String): Boolean {
    val current = url.orEmpty()
    return webViewUrlMatchesTabUrl(current, tabUrl)
}

internal fun webViewUrlMatchesTabUrl(webViewUrl: String, tabUrl: String): Boolean {
    when {
        tabUrl.isBlankTabUrl() ->
            return webViewUrl == "about:blank" ||
                webViewUrl.isBlank() ||
                webViewUrl.isViviWelcomeUrl()
        tabUrl.isViviWelcomeUrl() -> return webViewUrl.isViviWelcomeUrl()
        else -> {
            if (webViewUrl == tabUrl) return true
            val a = webViewUrl.trimEnd('/')
            val b = tabUrl.trimEnd('/')
            return a.isNotEmpty() && a == b
        }
    }
}