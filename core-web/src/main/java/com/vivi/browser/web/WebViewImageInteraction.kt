package com.vivi.browser.web

import android.webkit.WebView

/**
 * 网页内图片点击/长按：系统 WebView 默认不会打开看图器，需自行处理 HitTestResult。
 */
fun WebView.attachImageInteraction(onImageUrl: (String) -> Unit) {
    isLongClickable = true
    setOnLongClickListener {
        val hit = hitTestResult ?: return@setOnLongClickListener false
        val url = hit.imageUrl() ?: return@setOnLongClickListener false
        onImageUrl(url)
        true
    }
}

private fun android.webkit.WebView.HitTestResult.imageUrl(): String? {
    val raw = extra?.trim().orEmpty()
    if (raw.isBlank()) return null
    return when (type) {
        android.webkit.WebView.HitTestResult.IMAGE_TYPE,
        android.webkit.WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
        -> raw
        else -> null
    }
}