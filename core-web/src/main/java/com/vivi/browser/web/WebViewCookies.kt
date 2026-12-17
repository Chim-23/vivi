package com.vivi.browser.web

import android.webkit.CookieManager

object WebViewCookies {

    /** 原生播放时携带与 WebView 一致的 Cookie（Referer 页 + 视频地址域） */
    fun playbackCookieHeader(referer: String?, videoUrl: String): String? {
        val manager = CookieManager.getInstance()
        val chunks = buildList {
            referer?.takeIf { it.startsWith("http") }?.let { add(manager.getCookie(it)) }
            if (videoUrl.startsWith("http")) {
                add(manager.getCookie(videoUrl))
            }
        }
            .mapNotNull { it?.takeIf { c -> c.isNotBlank() } }
            .flatMap { it.split(";").map { p -> p.trim() } }
            .filter { it.isNotEmpty() }
            .distinct()
        return chunks.joinToString("; ").takeIf { it.isNotBlank() }
    }
}