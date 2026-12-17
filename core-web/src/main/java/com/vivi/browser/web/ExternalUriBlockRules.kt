package com.vivi.browser.web

import android.net.Uri

object ExternalUriBlockRules {
    private const val SCHEME_PREFIX = "scheme:"
    private const val HOST_PREFIX = "host:"

    fun ruleForScheme(scheme: String): String {
        val s = scheme.trim().lowercase().removeSuffix(":")
        return "$SCHEME_PREFIX$s"
    }

    fun ruleForPageHost(host: String): String {
        val h = host.trim().lowercase().removePrefix("www.")
        return "$HOST_PREFIX$h"
    }

    fun displayLabel(rule: String): String = when {
        rule.startsWith(SCHEME_PREFIX) -> {
            val scheme = rule.removePrefix(SCHEME_PREFIX)
            "调起方式：$scheme://"
        }
        rule.startsWith(HOST_PREFIX) -> {
            val host = rule.removePrefix(HOST_PREFIX)
            "网站：$host（该站点上的外链调起）"
        }
        else -> rule
    }

    fun isBlocked(externalUrl: String, pageUrl: String, rules: Set<String>): Boolean {
        if (rules.isEmpty()) return false
        val scheme = Uri.parse(externalUrl).scheme?.lowercase()
        if (scheme != null && ruleForScheme(scheme) in rules) return true
        val pageHost = Uri.parse(pageUrl).host?.lowercase()?.removePrefix("www.")
        if (!pageHost.isNullOrBlank()) {
            if (ruleForPageHost(pageHost) in rules) return true
            // 父域匹配：规则 host:a.com 也拦截 www.a.com 已在 normalize；子域不自动匹配
        }
        return false
    }

    fun parseSchemeFromUrl(url: String): String? =
        Uri.parse(url).scheme?.lowercase()

    fun parsePageHost(pageUrl: String): String? =
        Uri.parse(pageUrl).host?.lowercase()?.removePrefix("www.")
}