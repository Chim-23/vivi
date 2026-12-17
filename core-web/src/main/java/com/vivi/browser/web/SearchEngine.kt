package com.vivi.browser.web

import java.net.URLEncoder

data class SearchEngine(
    val id: String,
    val name: String,
    val template: String,
) {
    fun searchUrlFor(query: String): String {
        require("%s" in template) { "template must contain %s" }
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        return template.replace("%s", encoded)
    }
}

object SearchEngines {
    const val CUSTOM_ID = "custom"

    val presets: List<SearchEngine> = listOf(
        SearchEngine("baidu", "百度", "https://www.baidu.com/s?wd=%s"),
        SearchEngine("bing", "必应", "https://www.bing.com/search?q=%s"),
        SearchEngine("google", "Google", "https://www.google.com/search?q=%s"),
        SearchEngine("sogou", "搜狗", "https://www.sogou.com/web?query=%s"),
    )

    fun byId(id: String): SearchEngine? = presets.find { it.id == id }

    fun resolve(engineId: String, customTemplate: String): SearchEngine {
        if (engineId == CUSTOM_ID && customTemplate.contains("%s")) {
            return SearchEngine(CUSTOM_ID, "自定义", customTemplate)
        }
        return byId(engineId) ?: presets.first()
    }
}