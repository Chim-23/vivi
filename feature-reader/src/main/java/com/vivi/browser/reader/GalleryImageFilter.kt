package com.vivi.browser.reader

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class GalleryFilterSuggestion(
    val rule: String,
    val reason: String,
)

object GalleryImageFilter {

    private val genericPathSegments = setOf(
        "www", "http", "https", "img", "image", "images", "thumb", "thumbs", "thumbnail",
        "upload", "uploads", "static", "assets", "media", "file", "files", "content",
        "wp-content", "attachment", "data", "pic", "photo", "photos", "news", "article",
    )

    private val adSegmentHint = Regex(
        """(?:^|[^a-z0-9])(?:ads?|banners?|sponsor|promo|tracking|pixel|sprite|logos?|icons?|avatars?|emoji|favicon|badge|qr(?:code)?|spinner|loading|btns?|buttons?|share|social|gg|guanggao)(?:[^a-z0-9]|$)""",
        RegexOption.IGNORE_CASE,
    )

    fun matches(image: GalleryImage, rules: Set<String>): Boolean =
        matchesUrl(image.url, image.alt, rules)

    fun matchesUrl(url: String, hint: String, rules: Set<String>): Boolean {
        if (rules.isEmpty()) return false
        val haystack = "$url $hint".lowercase()
        return rules.any { rule ->
            val r = rule.trim().lowercase()
            r.isNotEmpty() && haystack.contains(r)
        }
    }

    fun filter(images: List<GalleryImage>, rules: Set<String>): List<GalleryImage> =
        if (rules.isEmpty()) images else images.filter { !matches(it, rules) }

    fun suggestRules(image: GalleryImage): List<GalleryFilterSuggestion> {
        val ordered = LinkedHashMap<String, String>()
        runCatching {
            val uri = URI(image.url)
            uri.path.split('/').forEach { rawSeg ->
                val seg = URLDecoder.decode(rawSeg, StandardCharsets.UTF_8).trim()
                if (seg.isEmpty()) return@forEach
                if (!isSuggestibleSegment(seg)) return@forEach
                val reason = when {
                    adSegmentHint.containsMatchIn(seg) -> "路径含广告特征"
                    else -> "URL 路径段"
                }
                ordered.putIfAbsent(seg, reason)
            }
            val file = uri.path.substringAfterLast('/', "")
            if (file.isNotBlank()) {
                val base = file.substringBeforeLast('.')
                if (base.length in 4..40 && isSuggestibleSegment(base) && adSegmentHint.containsMatchIn(base)) {
                    ordered.putIfAbsent(base, "文件名关键词")
                }
            }
            val host = uri.host.orEmpty()
            host.split('.').forEach { label ->
                if (label.length in 4..32 && adSegmentHint.containsMatchIn(label)) {
                    ordered.putIfAbsent(label, "域名段")
                }
            }
        }
        image.alt.split(Regex("\\s+")).map { it.trim() }.filter { token ->
            token.length in 3..24 && adSegmentHint.containsMatchIn(token)
        }.take(3).forEach { token ->
            ordered.putIfAbsent(token, "图片说明")
        }
        if (image.url.length <= 160) {
            ordered.putIfAbsent(image.url, "完整地址（仅屏蔽此图）")
        }
        return ordered.map { (rule, reason) -> GalleryFilterSuggestion(rule, reason) }.take(10)
    }

    private fun isSuggestibleSegment(seg: String): Boolean {
        if (seg.length !in 3..48) return false
        val lower = seg.lowercase()
        if (lower in genericPathSegments) return false
        if (lower.all { it.isDigit() }) return false
        if (lower.matches(Regex("""\d{4}[-/]?\d{2}[-/]?\d{2}"""))) return false
        return true
    }
}