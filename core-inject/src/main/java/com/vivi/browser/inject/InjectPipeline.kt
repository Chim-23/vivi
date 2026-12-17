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

    private val resniffJs = """
        (function () {
          function notifyVideo(el) {
            var src = el.currentSrc || el.src;
            if (!src) return;
            var poster = el.poster || "";
            if (window.ViviVideo) window.ViviVideo.onVideoUrl(src, poster);
          }
          document.querySelectorAll("video").forEach(notifyVideo);
        })();
    """.trimIndent()

    /** 仅挂载视频嗅探，不修改网页字体/样式 */
    fun attachVideoSniffer(view: WebView) {
        view.evaluateJavascript(baseJs, null)
    }

    /** 重新扫描页面内 video 元素；流媒体 m3u8 仍依赖播放时的网络嗅探 */
    fun resniffVideos(view: WebView) {
        attachVideoSniffer(view)
        view.evaluateJavascript(resniffJs, null)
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