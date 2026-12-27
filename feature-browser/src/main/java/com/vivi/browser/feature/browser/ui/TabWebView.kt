package com.vivi.browser.feature.browser.ui

import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.DownloadListener
import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.vivi.browser.adblock.AdblockEngine
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.download.DownloadHelper
import com.vivi.browser.feature.browser.BrowserViewModel
import com.vivi.browser.inject.InjectPipeline
import com.vivi.browser.reader.ArticleContent
import com.vivi.browser.reader.ArticleExtractor
import com.vivi.browser.reader.GalleryImage
import com.vivi.browser.reader.GalleryImageExtractor
import com.vivi.browser.rules.SiteRuleEngine
import com.vivi.browser.web.BrowserTab
import com.vivi.browser.web.ViviWebChromeClient
import com.vivi.browser.web.ViviWebViewClient
import com.vivi.browser.web.WebNavigationHolder
import com.vivi.browser.web.WebPageImageResolver
import com.vivi.browser.web.attachImageInteraction
import com.vivi.browser.web.attachVideoBridge
import com.vivi.browser.web.configureForBrowsing
import com.vivi.browser.web.isViviWelcomeUrl
import com.vivi.browser.web.loadBrowserUrl
import com.vivi.browser.web.normalizeTabPageUrl

@Composable
fun TabWebView(
    tab: BrowserTab,
    adblock: AdblockEngine,
    inject: InjectPipeline,
    rules: SiteRuleEngine,
    downloadHelper: DownloadHelper,
    adblockEnabled: Boolean,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    var loadError by remember(tab.id) { mutableStateOf<String?>(null) }
    var appliedLoadGeneration by remember(tab.id) { mutableStateOf(0L) }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    configureForBrowsing()
                    attachVideoBridge { url, poster -> viewModel.onVideoCandidate(tab.id, url, poster) }
                    attachImageInteraction { url -> viewModel.openWebImageFromPage(url) }
                    webChromeClient = ViviWebChromeClient(
                        onProgressChanged = { p ->
                            viewModel.updateTabLoadProgress(tab.id, p)
                        },
                        onTitle = { title ->
                            viewModel.updateTabDocumentTitle(tab.id, title)
                        },
                    )
                    val contentClient = ViviWebViewClient(
                        adblock = adblock,
                        inject = inject,
                        rules = rules,
                        adblockEnabled = { adblockEnabled },
                        onPageStarted = { startedUrl ->
                            loadError = null
                            val pageUrl = startedUrl.normalizeTabPageUrl()
                            viewModel.updateTab(tab.id) {
                                if (pageUrl.isBlank() && it.url.isViviWelcomeUrl()) {
                                    return@updateTab it.copy(
                                        isLoading = true,
                                        detectedVideos = emptyList(),
                                        currentVideoUrl = null,
                                        videoBarDismissed = false,
                                        videoSniffPinned = false,
                                    )
                                }
                                it.copy(
                                    url = pageUrl,
                                    isLoading = true,
                                    detectedVideos = emptyList(),
                                    currentVideoUrl = null,
                                    videoBarDismissed = false,
                                    videoSniffPinned = false,
                                )
                            }
                            viewModel.reflectOmniboxFromPage(tab.id, pageUrl)
                        },
                        onPageFinished = { url, title ->
                            val pageUrl = url.orEmpty().normalizeTabPageUrl()
                            viewModel.updateTab(tab.id) {
                                // 初始 about:blank 回调晚到时会盖掉已恢复的欢迎页 URL
                                if (pageUrl.isBlank() && it.url.isViviWelcomeUrl()) {
                                    return@updateTab it.copy(
                                        title = title.orEmpty(),
                                        isLoading = false,
                                        canGoBack = canGoBack(),
                                        canGoForward = canGoForward(),
                                    )
                                }
                                it.copy(
                                    url = pageUrl,
                                    title = title.orEmpty(),
                                    isLoading = false,
                                    canGoBack = canGoBack(),
                                    canGoForward = canGoForward(),
                                )
                            }
                            viewModel.reflectOmniboxFromPage(tab.id, pageUrl)
                            if (pageUrl.isNotBlank() && !pageUrl.isViviWelcomeUrl()) {
                                viewModel.recordHistoryVisit(pageUrl, title)
                            }
                            this@apply.postDelayed({ viewModel.captureTabSnapshot(tab.id) }, 400L)
                        },
                        onMainFrameError = { _, desc ->
                            loadError = desc
                        },
                        onVideoCandidate = { viewModel.onVideoCandidate(tab.id, it) },
                        onExternalUriRequest = viewModel::requestExternalUri,
                    )
                    webViewClient = contentClient
                    setDownloadListener(
                        DownloadListener { url, _, _, _, _ ->
                            downloadHelper.enqueue(url, settings.userAgentString, null)
                            viewModel.onDownloadEnqueued()
                        },
                    )
                    setOnScrollChangeListener { _, _, _, _, oldScrollY ->
                        val dy = scrollY - oldScrollY
                        if (dy != 0) {
                            viewModel.onWebContentScroll(dy)
                        }
                    }
                    ReaderWebViewHolder.register(tab.id, this)
                    WebNavigationHolder.register(tab.id, this)
                    loadBrowserUrl(tab.url)
                    appliedLoadGeneration = tab.webLoadGeneration
                }
            },
            update = { webView ->
                ReaderWebViewHolder.register(tab.id, webView)
                WebNavigationHolder.register(tab.id, webView)
                if (tab.webLoadGeneration != appliedLoadGeneration) {
                    appliedLoadGeneration = tab.webLoadGeneration
                    loadError = null
                    webView.loadBrowserUrl(tab.url)
                }
            },
            onRelease = { webView ->
                // 仅在选择其它标签（key 变化）或移除标签时触发；全屏设置/下载等叠层不会卸载 WebView。
                webView.apply {
                    stopLoading()
                    destroy()
                }
                ReaderWebViewHolder.unregister(tab.id)
                WebNavigationHolder.unregister(tab.id)
            },
        )

        loadError?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ViviSpacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("页面无法打开", style = MaterialTheme.typography.titleLarge)
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = ViviSpacing.md),
                    )
                    TextButton(onClick = {
                        loadError = null
                        viewModel.reloadActiveTab()
                    }) {
                        Text("重试")
                    }
                    TextButton(onClick = { viewModel.openWelcomeHome() }) {
                        Text("返回欢迎页")
                    }
                }
            }
        }
    }
}

object ReaderWebViewHolder {
    private val map = mutableMapOf<String, WebView>()

    fun register(tabId: String, webView: WebView) {
        map[tabId] = webView
    }

    fun unregister(tabId: String) {
        map.remove(tabId)
    }

    fun extract(tabId: String, onResult: (ArticleContent?) -> Unit) {
        val wv = map[tabId] ?: return onResult(null)
        if (wv.url?.isViviWelcomeUrl() == true) return onResult(null)
        val pageUrl = wv.url.orEmpty()
        wv.evaluateJavascript(ArticleExtractor.EXTRACT_JS) { json ->
            val cleaned = ArticleExtractor.unwrapJsEvaluateJson(json).orEmpty()
            val fromJson = ArticleExtractor.fromJson(cleaned)
            if (fromJson != null) {
                onResult(fromJson)
            } else {
                wv.evaluateJavascript("document.documentElement.outerHTML") { html ->
                    val h = html?.decodeJsString() ?: ""
                    onResult(ArticleExtractor.fromHtml(h, wv.title ?: pageUrl))
                }
            }
        }
    }

    fun extractGalleryImages(
        tabId: String,
        userBlockRules: Set<String>,
        onResult: (List<GalleryImage>) -> Unit,
    ) {
        val wv = map[tabId] ?: return onResult(emptyList())
        if (wv.url?.isViviWelcomeUrl() == true) return onResult(emptyList())
        val pageUrl = wv.url.orEmpty()
        val script = GalleryImageExtractor.buildExtractScript(userBlockRules)
        wv.evaluateJavascript(script) { json ->
            val cleaned = json?.trim()?.decodeJsString().orEmpty()
            var images = GalleryImageExtractor.fromJson(cleaned, userBlockRules)
            if (images.isEmpty()) {
                wv.evaluateJavascript("document.documentElement.outerHTML") { html ->
                    val h = html?.decodeJsString().orEmpty()
                    images = GalleryImageExtractor.fromArticleHtml(h, pageUrl, userBlockRules)
                    onResult(images)
                }
            } else {
                onResult(images)
            }
        }
    }

    /**
     * 下载等场景：将 `blob:` 落成可加载的本地文件 URL（看图模式本身仅用 http(s)）。
     */
    fun resolveImageUrlForGallery(
        tabId: String,
        imageUrl: String,
        onResult: (String?) -> Unit,
    ) {
        val target = imageUrl.trim()
        val runResolve = Runnable {
            val wv = map[tabId]
            if (wv == null || target.isBlank()) {
                onResult(null)
                return@Runnable
            }
            if (WebPageImageResolver.isGalleryLoadable(target)) {
                onResult(target)
                return@Runnable
            }
            if (!WebPageImageResolver.needsInWebViewResolve(target)) {
                onResult(target)
                return@Runnable
            }
            startBlobResolveInWebView(wv, target, onResult)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runResolve.run()
        } else {
            Handler(Looper.getMainLooper()).post(runResolve)
        }
    }

    private fun startBlobResolveInWebView(
        wv: WebView,
        target: String,
        onResult: (String?) -> Unit,
    ) {
        fun finishDataUrl(dataUrl: String?) {
            val raw = dataUrl?.trim().orEmpty()
            if (!WebPageImageResolver.isInlineDisplayable(raw)) {
                onResult(null)
                return
            }
            onResult(WebPageImageResolver.finalizeDataUrlForGallery(wv.context, raw))
        }
        wv.evaluateJavascript(WebPageImageResolver.buildSyncCanvasDataUrlScript(target)) { json ->
            val sync = json?.trim()?.decodeJsString().orEmpty()
            if (WebPageImageResolver.isInlineDisplayable(sync)) {
                finishDataUrl(sync)
                return@evaluateJavascript
            }
            val bridgeName = "ViviBlobImg${System.nanoTime()}"
            val timeoutHandler = Handler(Looper.getMainLooper())
            lateinit var timeoutRunnable: Runnable
            val bridge = WebViewBlobImageChunkBridge(wv, bridgeName) { displayUrl ->
                timeoutHandler.removeCallbacks(timeoutRunnable)
                if (displayUrl != null && WebPageImageResolver.isGalleryLoadable(displayUrl)) {
                    onResult(displayUrl)
                } else {
                    onResult(null)
                }
            }
            timeoutRunnable = Runnable { bridge.deliverOnce(null) }
            bridge.install()
            timeoutHandler.postDelayed(timeoutRunnable, 30_000L)
            wv.evaluateJavascript(WebPageImageResolver.buildChunkedFetchScript(target, bridgeName)) {
                // 结果由 JavascriptInterface 异步回传
            }
        }
    }

    /** 点击网页图片：在正文扫描结果上合并全页相似图补扫。 */
    fun extractGalleryImagesForSeed(
        tabId: String,
        seedUrl: String,
        userBlockRules: Set<String>,
        onResult: (List<GalleryImage>) -> Unit,
    ) {
        extractGalleryImagesInternal(tabId, userBlockRules, seedUrl = seedUrl.trim(), onResult)
    }

    private fun extractGalleryImagesInternal(
        tabId: String,
        userBlockRules: Set<String>,
        seedUrl: String?,
        onResult: (List<GalleryImage>) -> Unit,
    ) {
        val wv = map[tabId] ?: return onResult(emptyList())
        if (wv.url?.isViviWelcomeUrl() == true) return onResult(emptyList())
        val pageUrl = wv.url.orEmpty()
        val script = GalleryImageExtractor.buildExtractScript(userBlockRules)
        wv.evaluateJavascript(script) { json ->
            val cleaned = json?.trim()?.decodeJsString().orEmpty()
            var images = GalleryImageExtractor.fromJson(cleaned, userBlockRules)
            if (images.isEmpty()) {
                wv.evaluateJavascript("document.documentElement.outerHTML") { html ->
                    val h = html?.decodeJsString().orEmpty()
                    images = GalleryImageExtractor.fromArticleHtml(h, pageUrl, userBlockRules)
                    finishGalleryExtract(wv, images, seedUrl, userBlockRules, onResult)
                }
            } else {
                finishGalleryExtract(wv, images, seedUrl, userBlockRules, onResult)
            }
        }
    }

    private fun finishGalleryExtract(
        wv: WebView,
        scanned: List<GalleryImage>,
        seedUrl: String?,
        userBlockRules: Set<String>,
        onResult: (List<GalleryImage>) -> Unit,
    ) {
        val seed = seedUrl?.takeIf { it.isNotBlank() }
        if (seed == null) {
            onResult(scanned)
            return
        }
        val fullPageScript = GalleryImageExtractor.buildFullPageExtractScript(userBlockRules)
        wv.evaluateJavascript(fullPageScript) { fullJson ->
            val fullPage = GalleryImageExtractor.fromJson(
                fullJson?.trim()?.decodeJsString().orEmpty(),
                userBlockRules,
            )
            val supplementScript = GalleryImageExtractor.buildSeedSupplementScript(seed, userBlockRules)
            wv.evaluateJavascript(supplementScript) { supplementJson ->
                val supplement = GalleryImageExtractor.fromJson(
                    supplementJson?.trim()?.decodeJsString().orEmpty(),
                    userBlockRules,
                )
                val orderScript = GalleryImageExtractor.buildSeedOrderIndexScript(seed, userBlockRules)
                wv.evaluateJavascript(orderScript) { orderRaw ->
                    val seedOrderIndex = orderRaw?.trim()?.decodeJsString()?.toIntOrNull()
                        ?: orderRaw?.trim()?.toIntOrNull()
                        ?: -1
                    onResult(
                        GalleryImageExtractor.mergeGalleryImages(
                            seed,
                            seedOrderIndex,
                            fullPage,
                            scanned,
                            supplement,
                        ),
                    )
                }
            }
        }
    }
}

private fun String.decodeJsString(): String =
    ArticleExtractor.unwrapJsEvaluateJson(this).orEmpty()