package com.vivi.browser.data.bookmark

import java.util.regex.Pattern

data class ImportedBookmark(
    val url: String,
    val title: String,
)

/**
 * 解析浏览器导出的 Netscape 书签 HTML（Chrome / Edge 等）。
 */
object BookmarkHtmlImport {
    private val anchorPattern = Pattern.compile(
        """<a\s+[^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""",
        Pattern.CASE_INSENSITIVE or Pattern.DOTALL,
    )

    fun parse(html: String): List<ImportedBookmark> {
        if (html.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<ImportedBookmark>()
        val matcher = anchorPattern.matcher(html)
        while (matcher.find()) {
            val url = decodeEntities(matcher.group(1)?.trim().orEmpty())
            if (url.isBlank() || !isImportableUrl(url)) continue
            val rawTitle = matcher.group(2)?.trim().orEmpty()
            val title = stripTags(decodeEntities(rawTitle)).ifBlank { url }
            if (seen.add(url)) {
                out += ImportedBookmark(url = url, title = title)
            }
        }
        return out
    }

    private fun isImportableUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    private fun stripTags(text: String): String =
        text.replace(Regex("<[^>]+>"), "").trim()

    private fun decodeEntities(text: String): String =
        text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
}