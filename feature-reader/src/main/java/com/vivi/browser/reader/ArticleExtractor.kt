package com.vivi.browser.reader

import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

data class ArticleContent(
    val title: String,
    val contentHtml: String,
    val excerpt: String,
)

object ArticleExtractor {

    private val CONTENT_SELECTORS = listOf(
        "article",
        "main",
        "[role=main]",
        "#lemma-content",
        ".J-lemma-content",
        ".lemmaWgt-lemmaSummary",
        ".lemma-summary",
        ".main-content",
        "#content",
        ".post-content",
        ".entry-content",
    )

    /** 解开 [WebView.evaluateJavascript] 返回的外层 JSON 字符串。 */
    fun unwrapJsEvaluateJson(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val sb = StringBuilder()
        val s = raw.trim().removeSurrounding("\"")
        var i = 0
        while (i < s.length) {
            when {
                s.startsWith("\\u", i) && i + 6 <= s.length -> {
                    sb.append(s.substring(i + 2, i + 6).toInt(16).toChar())
                    i += 6
                }
                s.startsWith("\\n", i) -> {
                    sb.append('\n')
                    i += 2
                }
                s.startsWith("\\r", i) -> {
                    sb.append('\r')
                    i += 2
                }
                s.startsWith("\\t", i) -> {
                    sb.append('\t')
                    i += 2
                }
                s.startsWith("\\\"", i) -> {
                    sb.append('"')
                    i += 2
                }
                s.startsWith("\\\\", i) -> {
                    sb.append('\\')
                    i += 2
                }
                else -> {
                    sb.append(s[i])
                    i++
                }
            }
        }
        return sb.toString()
    }

    fun fromJson(json: String): ArticleContent? {
        return try {
            val obj = JSONObject(json)
            val html = obj.optString("contentHtml", "")
            if (html.isBlank()) return null
            ArticleContent(
                title = obj.optString("title", ""),
                contentHtml = html,
                excerpt = obj.optString("excerpt", ""),
            )
        } catch (_: Exception) {
            null
        }
    }

    fun readerPlainText(contentHtml: String): String {
        val doc = Jsoup.parse(contentHtml)
        doc.select("script, style, link, nav, header, footer, noscript, iframe").remove()
        val blocks = doc.select("p, h1, h2, h3, h4, h5, h6, li, blockquote, pre, td")
            .map { it.text().trim() }
            .filter { it.length > 1 }
        if (blocks.isNotEmpty()) {
            return blocks.joinToString("\n\n")
        }
        return doc.body().text().trim()
    }

    fun fromHtml(pageHtml: String, fallbackTitle: String): ArticleContent? {
        val doc = Jsoup.parse(pageHtml)
        val node = pickContentNode(doc) ?: doc.body()
        val text = node.text()
        if (text.length < 80) return null
        return ArticleContent(
            title = doc.title().ifBlank { fallbackTitle },
            contentHtml = node.html(),
            excerpt = text.take(160),
        )
    }

    private fun pickContentNode(doc: org.jsoup.nodes.Document): Element? {
        for (selector in CONTENT_SELECTORS) {
            val el = doc.selectFirst(selector) ?: continue
            if (el.text().trim().length >= 60) return el
        }
        var best: Element? = null
        var bestLen = 0
        for (el in doc.select("div, section, article")) {
            val len = el.text().trim().length
            if (len in (bestLen + 1)..50_000) {
                bestLen = len
                best = el
            }
        }
        return best
    }

    const val EXTRACT_JS = """
        (function(){
          var selectors = [
            'article','main','[role="main"]',
            '#lemma-content','.J-lemma-content',
            '.lemmaWgt-lemmaSummary','.lemma-summary',
            '.main-content','#content','.post-content','.entry-content'
          ];
          function pickNode() {
            for (var i = 0; i < selectors.length; i++) {
              var el = document.querySelector(selectors[i]);
              if (el && (el.innerText || '').trim().length > 60) return el;
            }
            var best = null, bestLen = 0;
            var nodes = document.body ? document.body.querySelectorAll('div, section, article') : [];
            for (var j = 0; j < nodes.length; j++) {
              var n = nodes[j];
              var len = (n.innerText || '').trim().length;
              if (len > bestLen && len < 50000) { bestLen = len; best = n; }
            }
            return best || document.body;
          }
          var node = pickNode();
          return JSON.stringify({
            title: document.title || '',
            contentHtml: node ? node.innerHTML : '',
            excerpt: (node && node.innerText) ? node.innerText.substring(0, 160) : ''
          });
        })();
    """
}