package com.vivi.browser.web

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView

/**
 * 处理非 http(s) 链接：唤起 App、intent://、tel/mailto 等，避免 WebView 加载 `bilibili://` 一类地址报错。
 */
fun WebView.shouldConsumeNonHttpNavigation(request: WebResourceRequest): Boolean {
    if (!request.isForMainFrame) return false
  return tryOpenExternalUri(context, this, request.url.toString())
}

fun isAutoOpenExternalUri(url: String): Boolean {
    val scheme = Uri.parse(url).scheme?.lowercase() ?: return false
    return scheme in setOf("tel", "mailto", "sms", "smsto", "geo")
}

fun shouldPromptBeforeExternalUri(url: String): Boolean {
    val scheme = Uri.parse(url).scheme?.lowercase() ?: return false
    when (scheme) {
        "http", "https", "about", "javascript", "data", "blob" -> return false
        else -> return !isAutoOpenExternalUri(url)
    }
}

fun tryOpenExternalUri(context: Context, webView: WebView?, url: String): Boolean {
    val scheme = Uri.parse(url).scheme?.lowercase() ?: return true
    when (scheme) {
        "http", "https" -> return false
        "about", "javascript" -> return true
        "intent" -> return openIntentUrl(context, webView, url)
        else -> return openViewIntent(context, url)
    }
}

private fun openViewIntent(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun openIntentUrl(context: Context, webView: WebView?, raw: String): Boolean {
    return try {
        val intent = Intent.parseUri(raw, Intent.URI_INTENT_SCHEME)
        if (context.packageManager.resolveActivity(intent, 0) != null) {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        }
        val fallback = intent.getStringExtra("browser_fallback_url")
        if (!fallback.isNullOrBlank() && webView != null) {
            webView.loadBrowserUrl(fallback)
            return true
        }
        val pkg = intent.`package`
        if (!pkg.isNullOrBlank()) {
            val market = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$pkg"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(market)
                return true
            } catch (_: ActivityNotFoundException) {
                // fall through
            }
        }
        false
    } catch (_: Exception) {
        false
    }
}