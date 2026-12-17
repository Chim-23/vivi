package com.vivi.browser.player

import android.content.Context
import android.webkit.WebSettings
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.hls.offline.HlsDownloader
import androidx.media3.exoplayer.offline.ProgressiveDownloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 在线播放磁盘缓存：边播边写、后台尽量拉满整片，已缓存段落拖动可近乎秒开。
 */
@UnstableApi
object VideoPlaybackCache {

    private const val MAX_CACHE_BYTES = 2L * 1024 * 1024 * 1024
    private const val MAX_CONCURRENT_PREFETCH = 2

    private var cache: SimpleCache? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefetchJobs = ConcurrentHashMap<String, Job>()
    private val prefetchSemaphore = Semaphore(MAX_CONCURRENT_PREFETCH)

    @Synchronized
    fun simpleCache(context: Context): SimpleCache {
        cache?.let { return it }
        val app = context.applicationContext
        val dir = File(app.cacheDir, "vivi_playback_cache")
        val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
        val provider = StandaloneDatabaseProvider(app)
        return SimpleCache(dir, evictor, provider).also { cache = it }
    }

    fun playbackDataSourceFactory(
        context: Context,
        referer: String?,
        cookieHeader: String?,
        cacheEnabled: Boolean,
    ): DataSource.Factory {
        val app = context.applicationContext
        val headers = mutableMapOf<String, String>()
        referer?.let { headers["Referer"] = it }
        if (!cookieHeader.isNullOrBlank()) {
            headers["Cookie"] = cookieHeader
        }
        val httpFactory = DefaultHttpDataSource.Factory().apply {
            setUserAgent(WebSettings.getDefaultUserAgent(app))
            if (headers.isNotEmpty()) {
                setDefaultRequestProperties(headers)
            }
            setAllowCrossProtocolRedirects(true)
        }
        val upstream = DefaultDataSource.Factory(app, httpFactory)
        if (!cacheEnabled) return upstream
        return CacheDataSource.Factory()
            .setCache(simpleCache(app))
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /** 嗅探去重后或进入播放器时调用；同一 URL 不重复开任务，全局最多 [MAX_CONCURRENT_PREFETCH] 路并行。 */
    fun schedulePrefetch(
        context: Context,
        url: String,
        referer: String?,
        cookieHeader: String?,
        cacheEnabled: Boolean,
    ) {
        if (!cacheEnabled || !url.startsWith("http")) return
        val key = url.trim()
        if (prefetchJobs.containsKey(key)) return
        val job = scope.launch {
            prefetchSemaphore.withPermit {
                runPrefetch(context, key, referer, cookieHeader)
            }
        }
        prefetchJobs[key] = job
        job.invokeOnCompletion { prefetchJobs.remove(key, job) }
    }

    fun prefetchFull(
        context: Context,
        url: String,
        referer: String?,
        cookieHeader: String?,
        cacheEnabled: Boolean,
    ) = schedulePrefetch(context, url, referer, cookieHeader, cacheEnabled)

    private suspend fun runPrefetch(
        context: Context,
        url: String,
        referer: String?,
        cookieHeader: String?,
    ) {
        try {
            val factory = playbackDataSourceFactory(
                context = context,
                referer = referer,
                cookieHeader = cookieHeader,
                cacheEnabled = true,
            ) as CacheDataSource.Factory
            val item = MediaItem.fromUri(url)
            val downloader = if (isHls(url)) {
                HlsDownloader(item, factory)
            } else {
                ProgressiveDownloader(item, factory)
            }
            downloader.download { _, _, _ -> }
        } catch (_: Exception) {
        }
    }

    fun cancelPrefetch(url: String) {
        prefetchJobs.remove(url.trim())?.cancel()
    }

    fun clearCache(context: Context) {
        prefetchJobs.values.forEach { it.cancel() }
        prefetchJobs.clear()
        synchronized(this) {
            runCatching { cache?.release() }
            cache = null
            File(context.applicationContext.cacheDir, "vivi_playback_cache").deleteRecursively()
        }
    }

    private fun isHls(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains("format=m3u8")
    }
}