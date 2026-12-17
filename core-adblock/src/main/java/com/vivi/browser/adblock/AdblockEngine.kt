package com.vivi.browser.adblock

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdblockEngine @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val hostSuffixes: List<String> = context.assets.open("filters/basic.txt")
        .bufferedReader()
        .readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { line ->
            when {
                line.startsWith("||") && line.endsWith("^") ->
                    line.removePrefix("||").removeSuffix("^")
                else -> line
            }
        }

    private val videoPatterns = listOf(
        ".m3u8", ".mpd", ".mp4", "/video/", "mime=video",
    )

    @Volatile
    var blockCount: Int = 0
        private set

    fun shouldBlock(url: String): Boolean {
        val blocked = hostSuffixes.any { suffix -> url.contains(suffix, ignoreCase = true) }
        if (blocked) blockCount++
        return blocked
    }

    fun sniffVideoUrl(url: String): String? {
        val lower = url.lowercase()
        if (videoPatterns.any { lower.contains(it) } && !shouldBlock(url)) return url
        return null
    }
}