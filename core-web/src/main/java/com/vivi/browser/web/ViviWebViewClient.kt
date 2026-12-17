package com.vivi.browser.web

import android.graphics.Bitmap
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.vivi.browser.adblock.AdblockEngine
import com.vivi.browser.inject.InjectPipeline
import com.vivi.browser.rules.SiteRuleEngine

class ViviWebViewClient(
    private val adblock: AdblockEngine,
    private val inject: InjectPipeline,
    private val rules: SiteRuleEngine,
    private val adblockEnabled: () -> Boolean,
    private val onPageStarted: (url: String) -> Unit,
    private val onPageFinished: (url: String, title: String?) -> Unit,
    private val onMainFrameError: (url: String, description: String) -> Unit,
    private val onVideoCandidate: (String) -> Unit,
    private val onExternalUriRequest: (url: String) -> Unit = {},
) : WebViewClient() {

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        if (url != null) onPageStarted(url)
        if (url != null) {
            inject.onPageStarted(view, url, rules.match(url))
        }
    }

    override fun onPageCommitVisible(view: WebView, url: String?) {
        if (url != null) inject.onPageCommitVisible(view, url, rules.match(url))
    }

    override fun onPageFinished(view: WebView, url: String?) {
        val t = view.title
        if (url != null) {
            inject.onPageFinished(view, url, rules.match(url))
            onPageFinished(url, t)
        }
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError,
    ) {
        if (!request.isForMainFrame) return
        val url = request.url.toString()
        val description = error.description?.toString().orEmpty()
        if (shouldRevertAfterWebError(error.errorCode, url)) {
            if (view.canGoBack()) {
                view.goBack()
            }
            if (shouldPromptBeforeExternalUri(url)) {
                onExternalUriRequest(url)
            }
            return
        }
        onMainFrameError(url, humanizeWebLoadError(url, description))
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (!request.isForMainFrame) return false
        val url = request.url.toString()
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return false
        }
        if (shouldPromptBeforeExternalUri(url)) {
            onExternalUriRequest(url)
        } else {
            tryOpenExternalUri(view.context, view, url)
        }
        return true
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): android.webkit.WebResourceResponse? {
        val url = request.url.toString()
        if (adblockEnabled() && !request.isForMainFrame && adblock.shouldBlock(url)) {
            return android.webkit.WebResourceResponse("text/plain", "utf-8", "".byteInputStream())
        }
        if (!request.isForMainFrame) {
            adblock.sniffVideoUrl(url)?.let(onVideoCandidate)
        }
        return super.shouldInterceptRequest(view, request)
    }
}