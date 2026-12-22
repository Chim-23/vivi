package com.vivi.browser.data.bookmark

import com.vivi.browser.data.entity.BookmarkEntity

object BookmarkHtmlExport {

    fun toNetscapeHtml(bookmarks: List<BookmarkEntity>): String {
        val now = System.currentTimeMillis() / 1000
        val body = buildString {
            appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
            appendLine("""<META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">""")
            appendLine("<TITLE>Bookmarks</TITLE>")
            appendLine("<H1>Bookmarks</H1>")
            appendLine("<DL><p>")
            for (bm in bookmarks) {
                val title = escapeXml(bm.title.ifBlank { bm.url })
                val url = escapeXml(bm.url)
                appendLine("""    <DT><A HREF="$url" ADD_DATE="$now">$title</A>""")
            }
            appendLine("</DL><p>")
        }
        return body
    }

    private fun escapeXml(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                else -> append(ch)
            }
        }
    }
}