package com.vivi.browser.reader

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

data class ArticleContent(
    val title: String,
    val contentHtml: String,
    val excerpt: String,
)

object ArticleExtractor {

    fun fromJson(json: String): ArticleContent? {
        return try {
            val t = """"title"\s*:\s*"([^"]*)"""".toRegex().find(json)?.groupValues?.get(1) ?: ""
            val html = """"contentHtml"\s*:\s*"((?:\\.|[^"\\])*)"""".toRegex().find(json)
            val rawHtml = html?.groupValues?.get(1)?.replace("\\\"", "\"")?.replace("\\n", "\n") ?: ""
            val excerpt = """"excerpt"\s*:\s*"([^"]*)"""".toRegex().find(json)?.groupValues?.get(1) ?: ""
            if (rawHtml.isBlank()) null else ArticleContent(t, rawHtml, excerpt)
        } catch (_: Exception) {
            null
        }
    }

    fun fromHtml(pageHtml: String, fallbackTitle: String): ArticleContent? {
        val doc = Jsoup.parse(pageHtml)
        val node: Element? = doc.selectFirst("article") ?: doc.selectFirst("main")
        val body = node ?: doc.body()
        val text = body.text()
        if (text.length < 80) return null
        return ArticleContent(
            title = doc.title().ifBlank { fallbackTitle },
            contentHtml = body.html(),
            excerpt = text.take(160),
        )
    }

    const val EXTRACT_JS = """
        (function(){
          var article = document.querySelector('article');
          var main = document.querySelector('main');
          var node = article || main || document.body;
          return JSON.stringify({
            title: document.title || '',
            contentHtml: node ? node.innerHTML : '',
            excerpt: (node && node.innerText) ? node.innerText.substring(0, 160) : ''
          });
        })();
    """
}