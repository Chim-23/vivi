package com.vivi.browser.feature.browser

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView

/** 勿在首屏创建/销毁 WebView，部分 ROM（荣耀等）会导致后续 WebView 永不绘制。 */
fun isWebViewAvailable(context: Context): Boolean {
    return try {
        WebView.getCurrentWebViewPackage() != null
    } catch (_: Exception) {
        false
    }
}

fun openWebViewInstallHelp(context: Context) {
    val pkg = WebView.getCurrentWebViewPackage()?.packageName
    val marketId = pkg ?: "com.google.android.webview"
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("market://details?id=$marketId")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}