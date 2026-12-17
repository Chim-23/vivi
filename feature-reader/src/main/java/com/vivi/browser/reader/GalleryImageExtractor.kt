package com.vivi.browser.reader

import org.json.JSONArray
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI

data class GalleryImage(
    val url: String,
    val width: Int = 0,
    val height: Int = 0,
    val alt: String = "",
)

data class ImageGalleryState(
    val images: List<GalleryImage>,
    val sourceUrl: String,
    val initialIndex: Int = 0,
)

object GalleryImageExtractor {

    private val adHintRegex = Regex(
        """(ad[sx]?|banner|sponsor|promo|tracking|pixel|sprite|logo|icon|avatar|emoji|favicon|badge|qr|spinner|loading|btn|button|share|social)""",
        RegexOption.IGNORE_CASE,
    )

    fun fromJson(json: String): List<GalleryImage> {
        if (json.isBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    val url = o.optString("url").trim()
                    if (url.isBlank() || !url.startsWith("http", ignoreCase = true)) continue
                    add(
                        GalleryImage(
                            url = url,
                            width = o.optInt("w", 0),
                            height = o.optInt("h", 0),
                            alt = o.optString("alt", ""),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun fromArticleHtml(pageHtml: String, pageUrl: String): List<GalleryImage> {
        val doc = Jsoup.parse(pageHtml, pageUrl)
        val root: Element = doc.selectFirst("article") ?: doc.selectFirst("main") ?: doc.body()
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<GalleryImage>()
        root.select("img").forEach { img ->
            val src = resolveImgSrc(img, pageUrl) ?: return@forEach
            if (src in seen || !isLikelyContentImage(src, img)) return@forEach
            seen += src
            val w = img.attr("width").toIntOrNull() ?: 0
            val h = img.attr("height").toIntOrNull() ?: 0
            out += GalleryImage(url = src, width = w, height = h, alt = img.attr("alt"))
        }
        return out
    }

    private fun resolveImgSrc(img: Element, baseUrl: String): String? {
        val candidates = listOf(
            img.attr("abs:src"),
            img.attr("abs:data-src"),
            img.attr("abs:data-original"),
            img.attr("abs:data-lazy-src"),
        ) + srcFromSrcset(img.attr("srcset"), baseUrl)
        return candidates.firstOrNull { it.isNotBlank() && it.startsWith("http", ignoreCase = true) }
    }

    private fun srcFromSrcset(srcset: String, baseUrl: String): List<String> {
        if (srcset.isBlank()) return emptyList()
        val last = srcset.split(',').lastOrNull()?.trim()?.split(Regex("\\s+"))?.firstOrNull()
            ?: return emptyList()
        return listOfNotNull(
            runCatching { URI(baseUrl).resolve(last).toString() }.getOrNull(),
        )
    }

    private fun isLikelyContentImage(url: String, img: Element): Boolean {
        if (adHintRegex.containsMatchIn(url)) return false
        val blob = buildString {
            append(img.className()).append(' ')
            append(img.id()).append(' ')
            append(img.attr("alt")).append(' ')
            append(img.parent()?.className().orEmpty()).append(' ')
            append(img.parent()?.id().orEmpty())
        }
        if (adHintRegex.containsMatchIn(blob)) return false
        val w = img.attr("width").toIntOrNull() ?: 0
        val h = img.attr("height").toIntOrNull() ?: 0
        if (w in 1..79 || h in 1..79) return false
        return true
    }

    const val EXTRACT_JS = """
        (function(){
          var article = document.querySelector('article');
          var main = document.querySelector('main');
          var root = article || main || document.body;
          if (!root) return '[]';
          var adRe = /(ad[sx]?|banner|sponsor|promo|tracking|pixel|sprite|logo|icon|avatar|emoji|favicon|badge|qr|spinner|loading|btn|button|share|social)/i;
          var minSide = 80;
          var seen = {};
          var out = [];
          function absUrl(src) {
            try { return new URL(src, location.href).href; } catch (e) { return ''; }
          }
          function fromSrcset(ss) {
            if (!ss) return '';
            var parts = ss.split(',');
            var last = parts[parts.length - 1].trim().split(/\s+/)[0];
            return last || '';
          }
          function consider(img) {
            var src = img.currentSrc || img.src || img.getAttribute('data-src') || img.getAttribute('data-original') || img.getAttribute('data-lazy-src');
            if (!src) src = fromSrcset(img.getAttribute('srcset'));
            src = absUrl(src);
            if (!src || seen[src] || !/^https?:/i.test(src)) return;
            var w = img.naturalWidth || parseInt(img.getAttribute('width'), 10) || 0;
            var h = img.naturalHeight || parseInt(img.getAttribute('height'), 10) || 0;
            if (w > 0 && h > 0 && (w < minSide || h < minSide)) return;
            var blob = (img.className || '') + ' ' + (img.id || '') + ' ' + (img.alt || '');
            if (img.parentElement) {
              blob += ' ' + (img.parentElement.className || '') + ' ' + (img.parentElement.id || '');
            }
            if (adRe.test(src) || adRe.test(blob)) return;
            seen[src] = true;
            out.push({ url: src, w: w, h: h, alt: img.alt || '' });
          }
          root.querySelectorAll('img').forEach(consider);
          return JSON.stringify(out);
        })();
    """
}