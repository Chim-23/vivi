package com.vivi.browser.feature.browser

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarData
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.feature.browser.ui.BrowserChrome
import com.vivi.browser.feature.browser.ui.ReaderWebViewHolder
import com.vivi.browser.feature.browser.ui.DownloadFileNameDialog
import com.vivi.browser.feature.browser.ui.DownloadListDisableLockDialog
import com.vivi.browser.feature.browser.ui.DownloadListLockDialog
import com.vivi.browser.feature.browser.ui.DownloadListLockResetDialog
import com.vivi.browser.feature.browser.ui.DownloadListLockSetupDialog
import com.vivi.browser.feature.browser.ui.DownloadListUnlockDialog
import com.vivi.browser.feature.browser.ui.DownloadsScreen
import com.vivi.browser.feature.browser.BookmarkSubpage
import com.vivi.browser.feature.browser.ui.BookmarkFolderFilesScreen
import com.vivi.browser.feature.browser.ui.BookmarkSyncRecordsScreen
import com.vivi.browser.feature.browser.ui.BookmarksScreen
import com.vivi.browser.feature.browser.ui.UrlListEntry
import com.vivi.browser.feature.browser.ui.UrlListScreen
import com.vivi.browser.feature.browser.ui.SettingsScreen
import com.vivi.browser.feature.browser.ui.TabSwitcherScreen
import com.vivi.browser.feature.browser.ui.DraggableVideoFab
import com.vivi.browser.download.downloadButtonUiForUrl
import com.vivi.browser.feature.browser.ui.VideoDownloadButtonUi
import com.vivi.browser.feature.browser.ui.BrowserMenuSheet
import com.vivi.browser.feature.browser.ui.WelcomeHomeOverlay
import com.vivi.browser.web.ExternalUriBlockRules
import com.vivi.browser.web.HomePageModes
import com.vivi.browser.web.isPlaceholderHome
import com.vivi.browser.web.isViviWelcomeUrl
import com.vivi.browser.web.usesWhiteBrowserCanvas
import com.vivi.browser.web.normalizeTabPageUrl
import com.vivi.browser.feature.browser.ui.TabWebView
import com.vivi.browser.feature.browser.ui.VideoThumbnail
import com.vivi.browser.web.DetectedVideo
import com.vivi.browser.web.SearchEngines
import com.vivi.browser.web.VideoPrecheckStatus
import com.vivi.browser.web.WebViewCookies
import com.vivi.browser.web.WebNavigationHolder
import androidx.compose.material3.Surface
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import com.vivi.browser.player.NativePlayerScreen
import com.vivi.browser.player.PlayerPlaybackSettings
import com.vivi.browser.player.PlayerVideoItem
import com.vivi.browser.player.VideoInfoDialog
import com.vivi.browser.reader.ImageGalleryScreen
import com.vivi.browser.reader.ImageGalleryState
import com.vivi.browser.reader.ReaderScreen
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val deps = remember {
        EntryPointAccessors.fromActivity(
            context as androidx.activity.ComponentActivity,
            BrowserDependencies::class.java,
        )
    }
    val adblock = remember { deps.adblockEngine() }
    val inject = remember { deps.injectPipeline() }
    val rules = remember { deps.siteRuleEngine() }
    val downloads = remember { deps.downloadHelper() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val bookmarkSyncRecords by viewModel.bookmarkSyncRecords.collectAsStateWithLifecycle()
    val bookmarkFolderFiles by viewModel.bookmarkFolderFilesState.collectAsStateWithLifecycle()
    val welcomeBookmarks by viewModel.welcomeBookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val downloadItems by viewModel.downloadItems.collectAsStateWithLifecycle()
    val customSearchTest by viewModel.customSearchTest.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var briefToastExtras by remember { mutableStateOf<BrowserViewModel.BriefMessage?>(null) }
    val scope = rememberCoroutineScope()
    val webViewOk = remember { isWebViewAvailable(context) }

    LaunchedEffect(viewModel) {
        viewModel.briefMessage.collect { msg ->
            briefToastExtras = msg
            val result = snackbar.showSnackbar(
                message = msg.text,
                actionLabel = if (msg.actionOpenDownloads) "查看下载" else null,
                duration = SnackbarDuration.Short,
            )
            briefToastExtras = null
            if (msg.actionOpenDownloads && result == SnackbarResult.ActionPerformed) {
                viewModel.showDownloads()
            }
        }
    }

    if (!webViewOk) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(ViviSpacing.lg),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("WebView 不可用", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(ViviSpacing.md))
                Text(
                    "请在系统设置中启用「Android System WebView」，或从应用市场安装/更新 WebView 组件后重试。",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { openWebViewInstallHelp(context) }) {
                    Text("去更新 WebView")
                }
            }
        }
        return
    }

    val readerArticle = state.readerArticle
    val imageGallery = state.imageGallery
    val fullscreenCover = readerArticle != null || imageGallery != null || state.showTabOverview ||
        state.showDownloads || state.showSettings ||
        state.showBookmarks || state.showHistory
    val sheetOverlayOpen = state.showVideoPicker || state.showBrowserMenu
    val pendingReturnOverlay = state.returnOverlayOnWebBack != null
    val configuredHomeUrl = HomePageModes.resolveUrl(state.homePageMode, state.customHomeUrl)
    val atConfiguredHome = remember(state.activeTab?.url, configuredHomeUrl) {
        val tabUrl = state.activeTab?.url.orEmpty().normalizeTabPageUrl()
        tabUrl.isPlaceholderHome() || tabUrl == configuredHomeUrl.normalizeTabPageUrl()
    }
    val canWebBack =
        state.activeTab?.canGoBack == true || pendingReturnOverlay || !atConfiguredHome

    LaunchedEffect(fullscreenCover, state.activeTabId) {
        val webView = WebNavigationHolder.getWebView(state.activeTabId) ?: return@LaunchedEffect
        if (fullscreenCover) {
            webView.onPause()
            webView.pauseTimers()
        } else {
            webView.onResume()
            webView.resumeTimers()
        }
    }

    BackHandler(enabled = readerArticle != null) {
        viewModel.closeReader()
    }
    BackHandler(enabled = imageGallery != null) {
        viewModel.closeImageGallery()
    }
    BackHandler(enabled = state.showTabOverview) {
        viewModel.dismissOverlay()
    }
    BackHandler(enabled = state.showSettings) {
        viewModel.dismissOverlay()
    }
    BackHandler(enabled = state.bookmarkSubpage != BookmarkSubpage.None) {
        viewModel.dismissBookmarkSubpage()
    }
    BackHandler(enabled = state.showBookmarks && state.bookmarkSubpage == BookmarkSubpage.None) {
        viewModel.dismissOverlay()
    }
    BackHandler(enabled = state.showHistory) {
        viewModel.dismissOverlay()
    }
    BackHandler(enabled = sheetOverlayOpen) {
        viewModel.dismissOverlay()
    }
    BackHandler(enabled = !fullscreenCover && state.videoUrl == null && !sheetOverlayOpen && canWebBack) {
        viewModel.navigateBack()
    }

    var exitAppBackDeadlineMs by remember { mutableStateOf(0L) }
    BackHandler(
        enabled = !fullscreenCover && state.videoUrl == null && !sheetOverlayOpen && !canWebBack,
    ) {
        val now = System.currentTimeMillis()
        val activity = context as? ComponentActivity
        if (activity != null && now < exitAppBackDeadlineMs) {
            activity.finish()
        } else {
            exitAppBackDeadlineMs = now + 2_000
            scope.launch {
                snackbar.showSnackbar("再按一次退出应用")
            }
        }
    }

    val density = LocalDensity.current
    var chromeHeight by remember { mutableStateOf(72.dp) }
    val bottomChromeInset by animateDpAsState(
        targetValue = if (state.chromeVisible) chromeHeight else 0.dp,
        label = "bottomChromeInset",
    )
    var omniboxImeLift by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val chromeImeBottom = if (omniboxImeLift) imeBottom else 0.dp
    val activeTabUrl = state.activeTab?.url.orEmpty()
    val whiteBrowserCanvas =
        activeTabUrl.usesWhiteBrowserCanvas() &&
            !fullscreenCover &&
            state.videoUrl == null

    Box(modifier = Modifier.fillMaxSize()) {
        if (whiteBrowserCanvas) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White),
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
        Box(modifier = Modifier.fillMaxSize()) {
            state.activeTab?.let { tab ->
                key(tab.id) {
                    TabWebView(
                        tab = tab,
                        adblock = adblock,
                        inject = inject,
                        rules = rules,
                        downloadHelper = downloads,
                        adblockEnabled = state.adblockEnabled,
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (tab.url.isViviWelcomeUrl()) {
                    WelcomeHomeOverlay(
                        bookmarks = welcomeBookmarks,
                        onOpenBookmark = viewModel::openUrl,
                        onRenameBookmark = viewModel::renameBookmark,
                        onDeleteBookmark = viewModel::deleteBookmark,
                        onHideBookmark = viewModel::hideWelcomeBookmark,
                        onDismissOmniboxFocus = viewModel::dismissOmniboxFocus,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        if (!fullscreenCover) {
        val loadingTab = state.activeTab
        if (loadingTab != null && loadingTab.isLoading && !loadingTab.url.isViviWelcomeUrl()) {
            LinearProgressIndicator(
                progress = { loadingTab.loadProgress / 100f },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.dp),
            )
        }

        AnimatedVisibility(
            visible = state.chromeVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = chromeImeBottom)
                .onSizeChanged { size ->
                    chromeHeight = with(density) { size.height.toDp() }
                },
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
        ) {
            BrowserChrome(
                tabs = state.tabs,
                omniboxText = state.omniboxText,
                onOmniboxChange = viewModel::onOmniboxChange,
                onNavigateFromOmnibox = viewModel::navigateFromOmnibox,
                onMenu = viewModel::showBrowserMenu,
                onTabSwitcher = viewModel::showTabSwitcher,
                onHome = viewModel::openConfiguredHome,
                omniboxDismissFocusNonce = state.omniboxDismissFocusNonce,
                onOmniboxFocusChanged = { omniboxImeLift = it },
            )
        }

        state.activeTab?.let { videoTab ->
            val sniffPinned = videoTab.videoSniffPinned
            val onRealPage = !videoTab.url.isBlank() && !videoTab.url.isViviWelcomeUrl()
            val showVideoFab = onRealPage &&
                !videoTab.videoBarDismissed &&
                (sniffPinned || !state.hideVideoResourceBar) &&
                (videoTab.detectedVideos.isNotEmpty() || sniffPinned)
            DraggableVideoFab(
                visible = showVideoFab,
                videoCount = videoTab.detectedVideos.size,
                layoutMaxHeight = maxHeight,
                bottomInsetDp = bottomChromeInset + chromeImeBottom,
                offsetFromEndDp = state.videoFabOffsetEndDp,
                offsetFromBottomDp = state.videoFabOffsetBottomDp,
                onOffsetChange = viewModel::setVideoFabOffset,
                onClick = viewModel::showVideoPicker,
                onLongClick = viewModel::onVideoFabLongPress,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
        }

        if (state.showTabOverview) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                TabSwitcherScreen(
                    tabs = state.tabs,
                    activeTabId = state.activeTabId,
                    viewModel = viewModel,
                )
            }
        }

        val downloadsLayer: @Composable () -> Unit = {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                DownloadsScreen(
                    items = downloadItems,
                    highlightVideoUrl = state.downloadsHighlightVideoUrl,
                    systemBackEnabled = state.downloadsAboveViewer || state.videoUrl == null,
                    showThumbnails = state.downloadListShowThumbnails,
                    tapToOpen = state.downloadListTapToOpen,
                    thumbnailBlurMode = state.downloadListThumbnailBlurMode,
                    onShowThumbnailsChange = viewModel::setDownloadListShowThumbnails,
                    onTapToOpenChange = viewModel::setDownloadListTapToOpen,
                    onThumbnailBlurModeChange = viewModel::setDownloadListThumbnailBlurMode,
                    onBack = viewModel::dismissOverlay,
                    onOpenFile = viewModel::playLocalDownload,
                    onOpenFolder = viewModel::openDownloadFolder,
                    onDeleteItems = viewModel::deleteDownloads,
                    onOpenViviFolder = viewModel::openViviDownloadFolder,
                    onRenameItem = viewModel::renameDownload,
                    onImportLocalMedia = viewModel::importLocalMediaFromDownloadFolder,
                    onImportLocalMediaFromFolder = viewModel::importLocalMediaFromFolderTree,
                    downloadListPasswordLockEnabled = state.downloadListPasswordLockEnabled,
                    downloadListPasswordTrust10Min = state.downloadListPasswordTrust10Min,
                    onDownloadListPasswordLockToggle = viewModel::onDownloadListPasswordLockToggle,
                    onDownloadListPasswordTrust10MinChange = viewModel::setDownloadListPasswordTrust10Min,
                )
            }
        }

        if (state.showDownloads && !state.downloadsAboveViewer) {
            downloadsLayer()
        }

        if (state.showBookmarks) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                BookmarksScreen(
                    bookmarks = bookmarks,
                    bookmarkAutoSync = state.bookmarkAutoSyncToDownload,
                    onBack = viewModel::dismissOverlay,
                    onOpenUrl = viewModel::openUrlFromBookmarks,
                    onRenameBookmark = viewModel::renameBookmark,
                    onDeleteBookmarks = viewModel::deleteBookmarks,
                    onImportHtml = viewModel::importBookmarksFromHtml,
                    onExportToDownload = viewModel::exportBookmarksToDownloadDir,
                    onBookmarkAutoSyncChange = viewModel::setBookmarkAutoSyncToDownload,
                    onOpenSyncRecords = viewModel::showBookmarkSyncRecords,
                    onManageDownloadFiles = viewModel::showBookmarkFolderFiles,
                )
            }
        }

        if (state.bookmarkSubpage != BookmarkSubpage.None) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                when (state.bookmarkSubpage) {
                    BookmarkSubpage.SyncRecords -> BookmarkSyncRecordsScreen(
                        records = bookmarkSyncRecords,
                        onBack = viewModel::dismissBookmarkSubpage,
                        onClearHistory = viewModel::clearBookmarkSyncHistory,
                    )
                    BookmarkSubpage.FolderFiles -> BookmarkFolderFilesScreen(
                        files = bookmarkFolderFiles,
                        onBack = viewModel::dismissBookmarkSubpage,
                        onImportFile = viewModel::importBookmarkFromDownloadFile,
                        onDeleteFile = viewModel::deleteBookmarkFolderFile,
                    )
                    BookmarkSubpage.None -> Unit
                }
            }
        }

        if (state.showHistory) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                UrlListScreen(
                    title = "历史",
                    entries = history.map { h ->
                        UrlListEntry(title = h.title, url = h.url, key = h.id)
                    },
                    onBack = viewModel::dismissOverlay,
                    onOpenUrl = viewModel::openUrlFromHistory,
                    onClearAll = viewModel::clearAllHistory,
                )
            }
        }

        if (state.showSettings) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    customSearchTest = customSearchTest,
                    onBack = viewModel::dismissOverlay,
                )
            }
        }

        readerArticle?.let { article ->
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                ReaderScreen(
                    article = article,
                    sourceUrl = state.readerSourceUrl,
                    bodySizeSp = state.readerFontSp,
                    onBack = viewModel::closeReader,
                    onFontSmaller = { viewModel.setReaderFontSp(state.readerFontSp - 1f) },
                    onFontLarger = { viewModel.setReaderFontSp(state.readerFontSp + 1f) },
                )
            }
        }

        imageGallery?.let { gallery ->
            ImageGalleryScreen(
                gallery = gallery,
                onBack = viewModel::closeImageGallery,
                onDownloadImage = { url ->
                    viewModel.requestImageDownload(url, gallery.sourceUrl)
                },
                onOpenDownloads = { url -> viewModel.showDownloads(url) },
                downloadButtonUi = { url -> downloadItems.downloadButtonUiForUrl(url) },
                onIgnoreImage = viewModel::ignoreGalleryImage,
                resolveBlobToLocalFile = { url ->
                    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                        viewModel.resolveBlobImageForGallery(url) { result ->
                            if (cont.isActive) cont.resumeWith(Result.success(result))
                        }
                    }
                },
            )
        }

        state.videoUrl?.let { url ->
            val playbackCookies = WebViewCookies.playbackCookieHeader(state.videoReferer, url)
            NativePlayerScreen(
                videoUrl = url,
                playlist = state.videoPlaylist.map {
                    PlayerVideoItem(it.url, it.posterUrl, it.localFilePath)
                },
                referer = state.videoReferer,
                cookieHeader = playbackCookies,
                playbackCacheEnabled = state.videoPlaybackCacheEnabled,
                suspended = state.showDownloads && state.downloadsAboveViewer,
                onDismiss = viewModel::dismissVideo,
                onSelectVideo = viewModel::selectVideoInPlayer,
                onPrevious = viewModel::playPreviousVideo,
                onNext = viewModel::playNextVideo,
                onDownloadVideo = { viewModel.requestVideoDownload(it, state.videoReferer) },
                onOpenDownloads = { videoUrl ->
                    viewModel.showDownloads(videoUrl)
                },
                downloadButtonUi = { url -> downloadItems.downloadButtonUiForUrl(url) },
                playbackSettings = PlayerPlaybackSettings(
                    longPressSpeed = state.playerLongPressSpeed,
                    seekRangeFraction = state.playerSeekRangeFraction,
                ),
                onPlaybackSettingsChange = { settings ->
                    viewModel.setPlayerPlaybackSettings(
                        settings.longPressSpeed,
                        settings.seekRangeFraction,
                    )
                },
            )
        }

        if (state.showDownloads && state.downloadsAboveViewer) {
            downloadsLayer()
        }

        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val toastBottomPadding = when {
            state.videoUrl != null -> navBottom + 80.dp
            state.showDownloads && state.downloadsAboveViewer -> navBottom + 16.dp
            !fullscreenCover -> bottomChromeInset + chromeImeBottom + navBottom + 28.dp
            else -> navBottom + 24.dp
        }
        BriefToastHost(
            snackbar = snackbar,
            extras = briefToastExtras,
            onSuppressInterceptToast = viewModel::suppressInterceptBlockToastsForSession,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = toastBottomPadding)
                .wrapContentSize(),
        )
        }
    }

    if (state.showBrowserMenu) {
        BrowserMenuSheet(
            state = state,
            onDismiss = viewModel::dismissOverlay,
            onSettings = viewModel::showSettings,
            onBookmarks = viewModel::showBookmarks,
            onHistory = viewModel::showHistory,
            onDownloads = viewModel::showDownloads,
            onNewTab = {
                viewModel.newTab()
                viewModel.dismissOverlay()
            },
            onAddBookmark = {
                viewModel.addBookmark()
                viewModel.dismissOverlay()
            },
            onRefresh = {
                viewModel.reloadActiveTab()
                viewModel.dismissOverlay()
            },
            onOpenHome = {
                viewModel.openConfiguredHome()
                viewModel.dismissOverlay()
            },
            onOpenVideoSniff = viewModel::openVideoSniffFromMenu,
            onOpenImageGallery = {
                viewModel.dismissOverlay()
                val tabId = state.activeTabId
                val sourceUrl = state.activeTab?.url.orEmpty()
                ReaderWebViewHolder.extractGalleryImages(tabId, state.galleryImageBlockRules) { images ->
                    if (images.isEmpty()) {
                        scope.launch { snackbar.showSnackbar("未找到正文图片") }
                    } else {
                        viewModel.openImageGallery(
                            ImageGalleryState(
                                images = images,
                                sourceUrl = sourceUrl,
                            ),
                        )
                    }
                }
            },
            onOpenReader = {
                viewModel.dismissOverlay()
                val tabId = state.activeTabId
                ReaderWebViewHolder.extract(tabId) { art ->
                    if (art != null) {
                        viewModel.openReader(art, state.activeTab?.url.orEmpty())
                    } else {
                        scope.launch { snackbar.showSnackbar("无法提取正文") }
                    }
                }
            },
        )
    }

    if (state.showVideoPicker) {
        val tab = state.activeTab
        if (tab != null) {
            var pickerInfoVideo by remember(tab.id) { mutableStateOf<DetectedVideo?>(null) }
            val pickerClipboard = LocalClipboardManager.current
            val sheetListMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.58f
            ModalBottomSheet(onDismissRequest = viewModel::dismissOverlay) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ViviSpacing.lg)
                        .padding(bottom = ViviSpacing.lg),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "选择视频资源",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.resniffActiveTabVideos(clearExisting = true) }) {
                            Text("重新嗅探")
                        }
                    }
                    if (tab.detectedVideos.isEmpty()) {
                        Text(
                            "暂未检测到视频。请先在页面中尝试播放，再点「重新嗅探」。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = ViviSpacing.sm),
                        )
                    } else {
                        Spacer(modifier = Modifier.height(ViviSpacing.sm))
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = sheetListMaxHeight),
                    ) {
                        items(tab.detectedVideos, key = { it.url }) { video ->
                            VideoPickerRow(
                                video = video,
                                downloadUi = downloadItems.downloadButtonUiForUrl(video.url),
                                onPlay = {
                                    if (!video.isListedForPlayback) return@VideoPickerRow
                                    viewModel.selectVideo(video.url)
                                    viewModel.playNativeVideo(video.url, tab.url)
                                },
                                onDownload = {
                                    viewModel.requestVideoDownload(video.url, tab.url)
                                },
                                onOpenDownloads = {
                                    viewModel.dismissOverlay(clearDownloadHighlight = false)
                                    viewModel.showDownloads(video.url)
                                },
                                onLongPressInfo = { pickerInfoVideo = video },
                            )
                        }
                    }
                }
            }
            pickerInfoVideo?.let { infoVideo ->
                VideoInfoDialog(
                    videoUrl = infoVideo.url,
                    posterUrl = infoVideo.posterUrl,
                    referer = tab.url,
                    onDismiss = { pickerInfoVideo = null },
                    onCopyUrl = {
                        pickerClipboard.setText(AnnotatedString(infoVideo.url))
                        pickerInfoVideo = null
                    },
                )
            }
        }
    }

    when (state.downloadListLockDialog) {
        DownloadListLockDialog.Unlock -> {
            DownloadListUnlockDialog(
                onDismiss = viewModel::dismissDownloadListLockDialog,
                onConfirm = viewModel::submitDownloadListUnlock,
                onForgotPassword = viewModel::openDownloadListLockReset,
            )
        }
        DownloadListLockDialog.Setup -> {
            DownloadListLockSetupDialog(
                onDismiss = viewModel::dismissDownloadListLockDialog,
                onConfirm = viewModel::submitDownloadListLockSetup,
            )
        }
        DownloadListLockDialog.Reset -> {
            DownloadListLockResetDialog(
                questionLabel = state.downloadListSecurityQuestionLabel,
                onDismiss = viewModel::dismissDownloadListLockDialog,
                onConfirm = viewModel::submitDownloadListLockReset,
            )
        }
        DownloadListLockDialog.Disable -> {
            DownloadListDisableLockDialog(
                onDismiss = viewModel::dismissDownloadListLockDialog,
                onConfirm = viewModel::submitDisableDownloadListLock,
            )
        }
        DownloadListLockDialog.None -> Unit
    }

    state.videoDownloadNamePrompt?.let { namePrompt ->
        DownloadFileNameDialog(
            title = "下载文件名",
            initialName = namePrompt.suggestedName,
            onDismiss = viewModel::dismissVideoDownloadNamePrompt,
            onConfirm = viewModel::confirmVideoDownloadName,
        )
    }

    state.imageDownloadNamePrompt?.let { namePrompt ->
        DownloadFileNameDialog(
            title = "下载文件名",
            initialName = namePrompt.suggestedName,
            onDismiss = viewModel::dismissImageDownloadNamePrompt,
            onConfirm = viewModel::confirmImageDownloadName,
        )
    }

    state.imageDownloadPrompt?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissImageDownloadPrompt,
            title = { Text("转成 JPG 下载？") },
            text = {
                Text(
                    "该图片不是常见 JPG/PNG 格式，" +
                        "转成 JPG 便于相册查看，处理时间与图片大小有关。",
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmImageDownloadAsJpeg) {
                    Text("转成 JPG")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::declineImageDownloadJpegConversion) {
                    Text("原格式")
                }
            },
        )
    }

    state.videoDownloadPrompt?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissVideoDownloadPrompt,
            title = { Text("转成 MP4 下载？") },
            text = {
                Text(
                    "该视频不是 MP4 格式，" +
                        "转成 MP4 耗时与视频大小有关。",
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmVideoDownloadAsMp4) {
                    Text("转成 MP4")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::declineVideoDownloadMp4Conversion) {
                    Text("原格式")
                }
            },
        )
    }

    if (state.showVideoBarDismissDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissVideoBarDismissDialog,
            title = { Text("关闭视频悬浮按钮？") },
            text = {
                Text("长按可关闭按钮。本次关闭仅对当前页面生效；永久关闭后可在设置中重新开启。")
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissVideoResourceBarForPage) {
                    Text("本次关闭")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::permanentlyHideVideoResourceBar) {
                    Text("永久关闭")
                }
            },
        )
    }

    state.externalUriPrompt?.let { prompt ->
        val scheme = ExternalUriBlockRules.parseSchemeFromUrl(prompt.url)
        val pageHost = ExternalUriBlockRules.parsePageHost(prompt.pageUrl)
        AlertDialog(
            onDismissRequest = viewModel::dismissExternalUriPrompt,
            title = { Text("打开外部应用？") },
            text = {
                Column {
                    Text(prompt.message)
                    if (scheme != null) {
                        Spacer(modifier = Modifier.height(ViviSpacing.sm))
                        TextButton(
                            onClick = viewModel::blockExternalUriBySchemeFromPrompt,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("拦截此调起方式（$scheme://）")
                        }
                    }
                    if (pageHost != null) {
                        TextButton(
                            onClick = viewModel::blockExternalUriByHostFromPrompt,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("拦截本站（$pageHost）上的调起")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::acceptExternalUriPrompt) {
                    Text("同意打开")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissExternalUriPrompt) {
                    Text("拒绝")
                }
            },
        )
    }

}

@Composable
private fun SearchEngineRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = ViviSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoPickerRow(
    video: DetectedVideo,
    downloadUi: VideoDownloadButtonUi,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onOpenDownloads: () -> Unit,
    onLongPressInfo: () -> Unit,
) {
    val enabled = video.isListedForPlayback
    val statusLabel = when (video.precheckStatus) {
        VideoPrecheckStatus.CHECKING -> "预检中…"
        VideoPrecheckStatus.REJECTED -> "不可播放"
        else -> null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (enabled) onPlay() },
                onLongClick = onLongPressInfo,
            )
            .padding(vertical = ViviSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(
            videoUrl = video.url,
            posterUrl = video.posterUrl,
            modifier = Modifier
                .padding(end = ViviSpacing.sm)
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 4.dp),
        ) {
            Text(
                videoDisplayLabel(video.url),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            statusLabel?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VideoRowDownloadButton(
                ui = downloadUi,
                enabled = enabled,
                compact = true,
                onDownload = onDownload,
                onOpenDownloads = onOpenDownloads,
            )
            IconButton(
                onClick = onPlay,
                enabled = enabled,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "播放",
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun videoDisplayLabel(url: String): String {
    val path = runCatching { java.net.URI(url).path }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: url.substringAfter("://").substringAfter('/')
    val segment = path.substringAfterLast('/').takeIf { it.isNotBlank() } ?: url
    return java.net.URLDecoder.decode(segment, Charsets.UTF_8.name())
}

@Composable
private fun VideoRowDownloadButton(
    ui: VideoDownloadButtonUi,
    enabled: Boolean,
    onDownload: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val openDownloads = ui.completed || ui.progressLabel != null
    val btnSize = if (compact) 36.dp else 48.dp
    val iconSize = if (compact) 20.dp else 24.dp
    IconButton(
        onClick = if (openDownloads) onOpenDownloads else onDownload,
        enabled = enabled || openDownloads,
        modifier = modifier.size(btnSize),
    ) {
        when {
            ui.completed -> {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "查看下载",
                    modifier = Modifier.size(iconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            else -> {
                val label = ui.progressLabel
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = "下载",
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingRow(
    label: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ViviSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

/** 在主窗口内绘制，仅占 Toast 本体大小，不遮挡其它区域的触控。 */
@Composable
private fun BriefToastHost(
    snackbar: SnackbarHostState,
    extras: BrowserViewModel.BriefMessage?,
    onSuppressInterceptToast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val data = snackbar.currentSnackbarData ?: return
    LaunchedEffect(data) {
        val millis = snackbarDurationMillis(data.visuals.duration)
        if (millis < Long.MAX_VALUE) {
            delay(millis)
            data.dismiss()
        }
    }
    BriefToast(
        data = data,
        extras = extras,
        onSuppressInterceptToast = {
            onSuppressInterceptToast()
            data.dismiss()
        },
        modifier = modifier,
    )
}

private fun snackbarDurationMillis(duration: SnackbarDuration): Long = when (duration) {
    SnackbarDuration.Short -> 4_000L
    SnackbarDuration.Long -> 10_000L
    SnackbarDuration.Indefinite -> Long.MAX_VALUE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BriefToast(
    data: SnackbarData,
    extras: BrowserViewModel.BriefMessage?,
    onSuppressInterceptToast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
    val actionStyle = textStyle.copy(color = MaterialTheme.colorScheme.inversePrimary)
    FlowRow(
        modifier = modifier
            .padding(horizontal = 32.dp)
            .widthIn(max = 320.dp)
            .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = data.visuals.message,
            style = textStyle,
            textAlign = TextAlign.Center,
        )
        data.visuals.actionLabel?.let { label ->
            Text(
                text = label,
                style = actionStyle,
                modifier = Modifier.clickable { data.performAction() },
            )
        }
        if (extras?.offerSuppressInterceptToast == true) {
            Text(
                text = "本次不再提示",
                style = actionStyle,
                modifier = Modifier.clickable(onClick = onSuppressInterceptToast),
            )
        }
    }
}