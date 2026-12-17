package com.vivi.browser.web

object HomePageModes {
    const val BLANK = "blank"
    const val WELCOME = "welcome"
    const val CUSTOM = "custom"

    fun resolveUrl(mode: String, customUrl: String): String = when (mode) {
        WELCOME -> BrowserTab.DEFAULT_HOME
        CUSTOM -> customUrl.trim()
        else -> BrowserTab.BLANK_TAB
    }
}

/** 尚未打开过具体站点时的占位首页（重启后按设置替换为配置首页） */
fun String.isPlaceholderHome(): Boolean =
    isBlank() || isViviWelcomeUrl() || this == "about:blank"