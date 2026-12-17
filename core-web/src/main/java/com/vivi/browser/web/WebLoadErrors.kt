package com.vivi.browser.web

import android.net.Uri
/** @see android.webkit.WebViewClient.ERROR_UNKNOWN_URL_SCHEME */
private const val ERROR_UNKNOWN_URL_SCHEME = -10

fun humanizeWebLoadError(url: String, description: String): String {
    val desc = description.trim()
    val lower = desc.lowercase()
    return when {
        lower.contains("unknown_url_scheme") || lower.contains("err_unknown_url_scheme") ->
            externalSchemeHint(url)
        lower.contains("cleartext_not_permitted") || lower.contains("err_cleartext") ->
            "该页面使用 http 连接。若仍无法打开，请检查网络或稍后重试。"
        lower.contains("err_connection") || lower.contains("failed to connect") ->
            "无法连接到服务器，请检查网络。"
        lower.contains("err_name_not_resolved") ->
            "无法解析网址，请检查地址是否正确。"
        lower.contains("err_ssl") || lower.contains("ssl") ->
            "安全连接失败，站点证书可能无效或已过期。"
        desc.isNotBlank() -> desc
        else -> "请检查网络连接，或在系统设置中允许 Vivi 使用网络。"
    }
}

fun externalSchemeHint(url: String): String {
    val scheme = runCatching { Uri.parse(url).scheme }.getOrNull()
    val app = when (scheme?.lowercase()) {
        "bilibili" -> "哔哩哔哩"
        "baiduboxapp", "baiduboxlite" -> "百度 App"
        "weixin", "wechat" -> "微信"
        "alipays", "alipay" -> "支付宝"
        "tbopen", "taobao" -> "淘宝"
        else -> null
    }
    return if (app != null) {
        "该链接需在「$app」中打开。若未安装，请安装对应 App 后重试。"
    } else {
        "该链接要在其它 App 中打开，浏览器无法直接显示此地址。"
    }
}

fun shouldRevertAfterWebError(errorCode: Int, url: String): Boolean {
    if (errorCode == ERROR_UNKNOWN_URL_SCHEME) return true
    val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()
    return scheme != null && scheme !in setOf("http", "https", "about", "data", "blob")
}