package com.vivi.browser.reader

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlin.math.max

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
    val allowDownload: Boolean = true,
    /** 与网页 WebView 一致的 Cookie，避免 CDN 防盗链导致黑屏 */
    val cookieHeader: String? = null,
    val userAgent: String? = null,
)

object GalleryImageExtractor {

    /**
     * 整词匹配广告/装饰图关键词；仍检测完整图片地址。
     * 用非字母数字作边界，避免 uploads/header/shared 等误杀。
     */
    private val adHintRegex = Regex(
        """(?:^|[^a-z0-9])(?:ads?|banners?|sponsor|promo|tracking|pixel|sprite|logos?|icons?|avatars?|emoji|favicon|badge|qr(?:code)?|spinner|loading|btns?|buttons?|share|social)(?:[^a-z0-9]|$)""",
        RegexOption.IGNORE_CASE,
    )

    private val placeholderUrlRegex = Regex(
        """(?:^data:)|(?:1x1|spacer|blank|transparent|placeholder|loading\.gif|ajax-loader)""",
        RegexOption.IGNORE_CASE,
    )

    /** @2x / _3x 等多倍图，多为图标、表情包，不进入看图列表 */
    private val retinaDensityUrlRegex = Regex(
        """(?:@|[_.-])[23]x(?:[.@/?&#]|$)|/[23]x/""",
        RegexOption.IGNORE_CASE,
    )

    fun isRetinaDensityAssetUrl(url: String): Boolean =
        retinaDensityUrlRegex.containsMatchIn(url)

    private val lazyAttrNames = listOf(
        "data-src",
        "data-original",
        "data-lazy-src",
        "data-lazy",
        "data-url",
        "data-echo",
        "data-actualsrc",
        "data-actual-src",
        "data-big",
        "data-large",
        "data-src-retina",
        "zoomfile",
        "file",
        "data-zoom-image",
    )

    fun fromJson(json: String, userBlockRules: Set<String> = emptySet()): List<GalleryImage> {
        if (json.isBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    val url = o.optString("url").trim()
                    val alt = o.optString("alt", "")
                    if (url.isBlank() || !url.startsWith("http", ignoreCase = true)) continue
                    if (placeholderUrlRegex.containsMatchIn(url)) continue
                    if (isRetinaDensityAssetUrl(url)) continue
                    if (GalleryImageFilter.matchesUrl(url, alt, userBlockRules)) continue
                    add(
                        GalleryImage(
                            url = url,
                            width = o.optInt("w", 0),
                            height = o.optInt("h", 0),
                            alt = alt,
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun buildExtractScript(userBlockRules: Set<String>): String =
        injectUserBlockRules(EXTRACT_JS, userBlockRules)

    private fun injectUserBlockRules(script: String, userBlockRules: Set<String>): String {
        if (userBlockRules.isEmpty()) return script
        val arr = JSONArray()
        userBlockRules.forEach { arr.put(it) }
        return script.replace("/*USER_BLOCK_RULES*/[]", arr.toString())
    }

    /** 扫描列表与长按焦点图合并（去重保序）。 */
    fun mergeGalleryImages(seedUrl: String, vararg parts: List<GalleryImage>): List<GalleryImage> {
        val merged = LinkedHashMap<String, GalleryImage>()
        fun absorb(img: GalleryImage) {
            val key = galleryUrlDedupeKey(img.url)
            if (key.isEmpty()) return
            val prev = merged[key]
            merged[key] = if (prev == null) img else preferRicherGalleryImage(prev, img)
        }
        parts.forEach { list -> list.forEach { absorb(it) } }
        val target = seedUrl.trim()
        if (target.isNotEmpty()) {
            val alreadyListed = merged.values.any { galleryImageMatchesUrl(it.url, target) }
            if (!alreadyListed) {
                absorb(GalleryImage(url = target))
            }
        }
        return merged.values.toList()
    }

    /** 长按 URL 与扫描 URL 可能只有 query/写法不同，或与同图懒加载地址路径不同。 */
    fun galleryImageMatchesUrl(imageUrl: String, targetUrl: String): Boolean {
        val a = imageUrl.trim()
        val b = targetUrl.trim()
        if (a.isEmpty() || b.isEmpty()) return false
        if (a.equals(b, ignoreCase = true)) return true
        return galleryUrlDedupeKey(a) == galleryUrlDedupeKey(b)
    }

    /**
     * 同一张图在 DOM / 长按 / srcset 里常见多种 URL 写法；按「主机 + 路径」归一化去重。
     */
    fun galleryUrlDedupeKey(url: String): String {
        var raw = url.trim()
        if (raw.isEmpty()) return ""
        raw = raw.substringBefore('#').substringBefore('?')
        if (raw.startsWith("//")) raw = "https:$raw"
        return runCatching {
            val uri = URI(raw)
            val host = uri.host?.lowercase()?.removePrefix("www.") ?: return@runCatching raw.lowercase()
            var path = uri.path.orEmpty()
            path = URLDecoder.decode(path, StandardCharsets.UTF_8)
            path = path.replace(Regex("/{2,}"), "/").trimEnd('/')
            host + path
        }.getOrDefault(raw.lowercase())
    }

    private fun preferRicherGalleryImage(a: GalleryImage, b: GalleryImage): GalleryImage {
        val url = when {
            b.url.length > a.url.length -> b.url
            a.url.length > b.url.length -> a.url
            else -> b.url
        }
        return GalleryImage(
            url = url,
            width = max(a.width, b.width),
            height = max(a.height, b.height),
            alt = a.alt.ifBlank { b.alt },
        )
    }

    fun indexOfImageUrl(images: List<GalleryImage>, url: String): Int {
        if (url.isBlank()) return -1
        return images.indexOfFirst { galleryImageMatchesUrl(it.url, url) }
    }

    fun fromArticleHtml(pageHtml: String, pageUrl: String, userBlockRules: Set<String> = emptySet()): List<GalleryImage> {
        val doc = Jsoup.parse(pageHtml, pageUrl)
        val root = pickBestRoot(doc.body() ?: return emptyList(), pageUrl)
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<GalleryImage>()

        fun addImage(url: String, width: Int = 0, height: Int = 0, alt: String = "", hintBlob: String = "") {
            if (url in seen) return
            if (GalleryImageFilter.matchesUrl(url, "$alt $hintBlob", userBlockRules)) return
            if (!isLikelyContentImage(url, hintBlob, width, height)) return
            seen += url
            out += GalleryImage(url = url, width = width, height = height, alt = alt)
        }

        root.select("img").forEach { img ->
            val src = resolveImgSrc(img, pageUrl) ?: return@forEach
            val w = img.attr("width").toIntOrNull() ?: 0
            val h = img.attr("height").toIntOrNull() ?: 0
            addImage(src, w, h, img.attr("alt"), elementHintBlob(img))
        }

        root.select("picture source[srcset], source[srcset]").forEach { source ->
            srcFromSrcset(source.attr("srcset"), pageUrl).forEach { url ->
                addImage(url, hintBlob = elementHintBlob(source))
            }
        }

        root.select("[style*=background]").forEach { el ->
            extractBackgroundUrls(el.attr("style"), pageUrl).forEach { url ->
                addImage(url, hintBlob = elementHintBlob(el))
            }
        }

        return out
    }

    private fun pickBestRoot(body: Element, pageUrl: String): Element {
        val selectors = listOf(
            "article",
            "main",
            "[role=main]",
            ".article",
            ".post",
            ".content",
            ".entry-content",
            ".post-content",
            ".article-content",
            "#content",
            "#article",
            "#main",
        )
        var best: Element? = null
        var bestCount = 0
        for (sel in selectors) {
            body.select(sel).forEach { el ->
                val count = el.select("img").count { resolveImgSrc(it, pageUrl) != null }
                if (count > bestCount) {
                    bestCount = count
                    best = el
                }
            }
        }
        return if (bestCount >= 2) best!! else body
    }

    private fun resolveImgSrc(img: Element, baseUrl: String): String? {
        val candidates = buildList {
            add(img.attr("abs:src").ifBlank { absUrl(img.attr("src"), baseUrl) })
            addAll(srcFromSrcset(img.attr("srcset"), baseUrl))
            addAll(srcFromSrcset(img.attr("data-srcset"), baseUrl))
            for (name in lazyAttrNames) {
                val raw = img.attr(name).ifBlank { null } ?: continue
                add(absUrl(raw, baseUrl))
                if (raw.contains(',')) {
                    addAll(srcFromSrcset(raw, baseUrl))
                }
            }
        }
        return candidates.firstOrNull { url ->
            url.isNotBlank() &&
                url.startsWith("http", ignoreCase = true) &&
                !placeholderUrlRegex.containsMatchIn(url) &&
                !isRetinaDensityAssetUrl(url)
        }
    }

    private fun absUrl(raw: String, baseUrl: String): String {
        val src = raw.trim()
        if (src.isBlank()) return ""
        if (src.startsWith("http", ignoreCase = true)) return src
        if (baseUrl.isBlank()) return ""
        return runCatching { URI(baseUrl).resolve(src).toString() }.getOrDefault("")
    }

    private fun srcFromSrcset(srcset: String, baseUrl: String): List<String> {
        if (srcset.isBlank()) return emptyList()
        val last = srcset.split(',')
            .map { it.trim().split(Regex("\\s+")).firstOrNull().orEmpty() }
            .lastOrNull { it.isNotBlank() }
            ?: return emptyList()
        val resolved = absUrl(last, baseUrl)
        return if (resolved.isBlank()) emptyList() else listOf(resolved)
    }

    private fun extractBackgroundUrls(style: String, baseUrl: String): List<String> {
        if (style.isBlank()) return emptyList()
        val re = Regex("""url\(\s*['"]?([^'")]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
        return re.findAll(style).mapNotNull { match ->
            absUrl(match.groupValues[1], baseUrl).takeIf {
                it.startsWith("http", ignoreCase = true) &&
                    !placeholderUrlRegex.containsMatchIn(it) &&
                    !isRetinaDensityAssetUrl(it)
            }
        }.toList()
    }

    private fun elementHintBlob(el: Element): String = buildString {
        append(el.className()).append(' ')
        append(el.id()).append(' ')
        append(el.attr("alt")).append(' ')
        append(el.parent()?.className().orEmpty()).append(' ')
        append(el.parent()?.id().orEmpty())
    }

    private fun isLikelyContentImage(url: String, hintBlob: String, width: Int, height: Int): Boolean {
        if (isRetinaDensityAssetUrl(url)) return false
        if (adHintRegex.containsMatchIn(url)) return false
        if (hintBlob.isNotBlank() && adHintRegex.containsMatchIn(hintBlob)) return false
        if (width in 1..79 || height in 1..79) return false
        return true
    }

    const val EXTRACT_JS = """
        (function(){
          var adRe = /(?:^|[^a-z0-9])(?:ads?|banners?|sponsor|promo|tracking|pixel|sprite|logos?|icons?|avatars?|emoji|favicon|badge|qr(?:code)?|spinner|loading|btns?|buttons?|share|social)(?:[^a-z0-9]|$)/i;
          var placeholderRe = /(?:^data:)|(?:1x1|spacer|blank|transparent|placeholder|loading\.gif|ajax-loader)/i;
          var retinaRe = /(?:@|[_.-])[23]x(?:[.@/?&#]|$)|\/[23]x\//i;
          function isRetinaAsset(url) {
            return !!url && retinaRe.test(url);
          }
          var lazyAttrs = [
            'data-src','data-original','data-lazy-src','data-lazy','data-url','data-echo',
            'data-actualsrc','data-actual-src','data-big','data-large','data-src-retina',
            'zoomfile','file','data-zoom-image'
          ];
          var minSide = 80;
          var seen = {};
          var out = [];
          var userBlockRules = /*USER_BLOCK_RULES*/[];
          function blockedByUser(url, blob) {
            var hay = (url + ' ' + (blob || '')).toLowerCase();
            for (var i = 0; i < userBlockRules.length; i++) {
              var r = String(userBlockRules[i] || '').toLowerCase();
              if (r && hay.indexOf(r) >= 0) return true;
            }
            return false;
          }

          function absUrl(src) {
            if (!src) return '';
            try { return new URL(src, location.href).href; } catch (e) { return ''; }
          }
          function fromSrcset(ss) {
            if (!ss) return '';
            var parts = ss.split(',');
            var last = '';
            for (var i = 0; i < parts.length; i++) {
              var u = parts[i].trim().split(/\s+/)[0];
              if (u) last = u;
            }
            return last || '';
          }
          function usable(url) {
            return !!url && /^https?:/i.test(url) && !placeholderRe.test(url) && !isRetinaAsset(url);
          }
          function dedupeKey(url) {
            if (!url) return '';
            try {
              var u = new URL(url, location.href);
              var host = (u.hostname || '').toLowerCase().replace(/^www\./, '');
              var path = decodeURIComponent(u.pathname || '');
              path = path.replace(/\/+/g, '/').replace(/\/$/, '');
              return host + path;
            } catch (e) {
              return url.split('#')[0].split('?')[0].toLowerCase();
            }
          }
          function pickRoot() {
            var selectors = [
              'article','main','[role="main"]','.article','.post','.content',
              '.entry-content','.post-content','.article-content','#content','#article','#main'
            ];
            var best = null;
            var bestCount = 0;
            for (var s = 0; s < selectors.length; s++) {
              var nodes = document.querySelectorAll(selectors[s]);
              for (var n = 0; n < nodes.length; n++) {
                var imgs = nodes[n].querySelectorAll('img');
                var count = 0;
                for (var i = 0; i < imgs.length; i++) {
                  if (resolveImg(imgs[i])) count++;
                }
                if (count > bestCount) {
                  bestCount = count;
                  best = nodes[n];
                }
              }
            }
            return bestCount >= 2 ? best : document.body;
          }
          function resolveImg(img) {
            var candidates = [];
            if (img.currentSrc) candidates.push(absUrl(img.currentSrc));
            if (img.src) candidates.push(absUrl(img.src));
            var srcset = fromSrcset(img.getAttribute('srcset') || img.getAttribute('data-srcset'));
            if (srcset) candidates.push(absUrl(srcset));
            for (var i = 0; i < lazyAttrs.length; i++) {
              var v = img.getAttribute(lazyAttrs[i]);
              if (v) {
                candidates.push(absUrl(v));
                if (v.indexOf(',') >= 0) candidates.push(absUrl(fromSrcset(v)));
              }
            }
            for (var c = 0; c < candidates.length; c++) {
              if (usable(candidates[c])) return candidates[c];
            }
            return '';
          }
          function hintBlob(el) {
            var blob = (el.className || '') + ' ' + (el.id || '') + ' ' + (el.getAttribute('alt') || '');
            if (el.parentElement) {
              blob += ' ' + (el.parentElement.className || '') + ' ' + (el.parentElement.id || '');
            }
            return blob;
          }
          function considerUrl(url, w, h, alt, blob) {
            if (!usable(url)) return;
            var dk = dedupeKey(url);
            if (!dk || seen[dk]) return;
            w = w || 0;
            h = h || 0;
            if (w > 0 && h > 0 && (w < minSide || h < minSide)) return;
            if (blockedByUser(url, blob) || adRe.test(url) || adRe.test(blob || '')) return;
            seen[dk] = true;
            out.push({ url: url, w: w, h: h, alt: alt || '' });
          }
          function considerImg(img) {
            var src = resolveImg(img);
            if (!src) return;
            var w = img.naturalWidth || parseInt(img.getAttribute('width'), 10) || 0;
            var h = img.naturalHeight || parseInt(img.getAttribute('height'), 10) || 0;
            considerUrl(src, w, h, img.alt || '', hintBlob(img));
          }
          function considerBackground(el) {
            var style = el.getAttribute('style') || '';
            if (!/background/i.test(style)) return;
            var re = /url\(\s*['"]?([^'")]+)['"]?\s*\)/ig;
            var m;
            while ((m = re.exec(style))) {
              considerUrl(absUrl(m[1]), 0, 0, '', hintBlob(el));
            }
          }
          function considerSource(source) {
            var ss = fromSrcset(source.getAttribute('srcset') || '');
            if (!ss) return;
            considerUrl(absUrl(ss), 0, 0, '', hintBlob(source));
          }

          var root = pickRoot();
          if (!root) return '[]';
          root.querySelectorAll('img').forEach(considerImg);
          root.querySelectorAll('picture source[srcset], source[srcset]').forEach(considerSource);
          root.querySelectorAll('[style*="background"]').forEach(considerBackground);
          return JSON.stringify(out);
        })();
    """
}
