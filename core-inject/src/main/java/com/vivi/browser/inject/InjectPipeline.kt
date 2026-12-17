package com.vivi.browser.inject

import android.content.Context
import android.webkit.WebView
import com.vivi.browser.rules.SiteRule
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InjectPipeline @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val baseJs = context.assets.open("inject/base.js").bufferedReader().readText()

    /** 仅挂载视频嗅探，不修改网页字体/样式 */
    fun attachVideoSniffer(view: WebView) {
        view.evaluateJavascript(baseJs, null)
    }

    fun onPageStarted(view: WebView, url: String, rule: SiteRule?) = Unit

    fun onPageCommitVisible(view: WebView, url: String, rule: SiteRule?) = Unit

    fun onPageFinished(view: WebView, url: String, rule: SiteRule?) {
        if (url.isWelcomePage()) return
        attachVideoSniffer(view)
    }

    fun applyUserPrefs(view: WebView, rule: SiteRule?, fontScale: Float, darkInject: Boolean, pageUrl: String?) {
        if (pageUrl?.isWelcomePage() == true) return
        attachVideoSniffer(view)
    }
}

private fun String.isWelcomePage(): Boolean =
    startsWith("vivi://welcome") || contains("vivi.local")