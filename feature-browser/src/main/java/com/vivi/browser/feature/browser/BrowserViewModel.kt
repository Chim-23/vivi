package com.vivi.browser.feature.browser

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vivi.browser.data.bookmark.BookmarkHtmlExport
import com.vivi.browser.data.bookmark.BookmarkHtmlImport
import com.vivi.browser.data.bookmark.BookmarkSyncRecord
import com.vivi.browser.download.BookmarkDownloadFolder
import com.vivi.browser.feature.browser.ui.BookmarkFolderFileUi
import com.vivi.browser.data.dao.BookmarkDao
import com.vivi.browser.data.dao.HistoryDao
import com.vivi.browser.data.dao.TabDao
import com.vivi.browser.data.entity.BookmarkEntity
import com.vivi.browser.data.entity.HistoryEntity
import com.vivi.browser.data.entity.TabEntity
import com.vivi.browser.data.prefs.DownloadListPasswordLock
import com.vivi.browser.data.prefs.UserPreferences
import com.vivi.browser.feature.browser.ui.DownloadListLockDialog
import com.vivi.browser.download.DownloadFileActions
import com.vivi.browser.download.DownloadStorageLocation
import com.vivi.browser.download.DownloadHelper
import com.vivi.browser.download.DownloadListItem
import com.vivi.browser.download.DownloadListThumbnailBlurMode
import com.vivi.browser.download.ImageUrls
import com.vivi.browser.download.VideoUrls
import com.vivi.browser.inject.InjectPipeline
import com.vivi.browser.reader.ArticleContent
import com.vivi.browser.reader.GalleryImage
import com.vivi.browser.reader.GalleryImageExtractor
import com.vivi.browser.reader.GalleryImageFilter
import com.vivi.browser.reader.ImageGalleryState
import com.vivi.browser.web.BrowserTab
import com.vivi.browser.web.HomePageModes
import com.vivi.browser.web.isPlaceholderHome
import com.vivi.browser.web.isViviWelcomeUrl
import com.vivi.browser.web.normalizeTabPageUrl
import com.vivi.browser.web.omniboxDisplayUrl
import com.vivi.browser.web.DetectedVideo
import com.vivi.browser.web.SearchEngines
import com.vivi.browser.web.SearchTemplateValidation
import com.vivi.browser.web.SearchTemplateValidator
import android.webkit.WebSettings
import com.vivi.browser.player.VideoPlaybackCache
import com.vivi.browser.web.VideoPrecheckStatus
import com.vivi.browser.web.VideoPrechecker
import com.vivi.browser.web.VideoUrlKeys
import com.vivi.browser.feature.browser.ui.ReaderWebViewHolder
import com.vivi.browser.feature.browser.ui.TabSnapshotCapture
import com.vivi.browser.feature.browser.ui.TabSnapshotStore
import com.vivi.browser.web.WebNavigationHolder
import com.vivi.browser.web.WebPageImageResolver
import com.vivi.browser.web.WebViewCookies
import com.vivi.browser.web.ExternalUriBlockRules
import com.vivi.browser.web.externalSchemeHint
import com.vivi.browser.web.isAutoOpenExternalUri
import com.vivi.browser.web.tryOpenExternalUri
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = "",
    val omniboxText: String = "",
    val chromeVisible: Boolean = true,
    val showTabOverview: Boolean = false,
    val showBookmarks: Boolean = false,
    val showHistory: Boolean = false,
    val showSettings: Boolean = false,
    val showBrowserMenu: Boolean = false,
    val showDownloads: Boolean = false,
    /** 进入下载页时短暂高亮对应视频来源的条目（约 1s） */
    val downloadsHighlightVideoUrl: String? = null,
    val showVideoPicker: Boolean = false,
    val readerArticle: ArticleContent? = null,
    val readerSourceUrl: String = "",
    val imageGallery: ImageGalleryState? = null,
    val videoUrl: String? = null,
    val videoReferer: String? = null,
    val videoPlaylist: List<DetectedVideo> = emptyList(),
    val adblockEnabled: Boolean = true,
    val readerFontSp: Float = 18f,
    val darkInject: Boolean = false,
    val searchEngineId: String = "baidu",
    val customSearchTemplate: String = "https://www.baidu.com/s?wd=%s",
    val videoPrecheckEnabled: Boolean = true,
    val videoPlaybackCacheEnabled: Boolean = true,
    val videoDownloadCustomNameEnabled: Boolean = true,
    val hideWelcomeBookmarkTiles: Boolean = false,
    val homePageMode: String = HomePageModes.WELCOME,
    val customHomeUrl: String = "",
    val externalUriBlockRules: Set<String> = emptySet(),
    val galleryImageBlockRules: Set<String> = emptySet(),
    val externalUriPrompt: ExternalUriPrompt? = null,
    val omniboxDismissFocusNonce: Long = 0L,
    val hideVideoResourceBar: Boolean = false,
    val videoFabOffsetEndDp: Float = 0f,
    val videoFabOffsetBottomDp: Float = UserPreferences.VIDEO_FAB_OFFSET_BOTTOM_UNSET,
    val playerLongPressSpeed: Float = UserPreferences.DEFAULT_PLAYER_LONG_PRESS_SPEED,
    val playerSeekRangeFraction: Float = UserPreferences.DEFAULT_PLAYER_SEEK_RANGE_FRACTION,
    val showVideoBarDismissDialog: Boolean = false,
    val videoDownloadPrompt: VideoDownloadPrompt? = null,
    val videoDownloadNamePrompt: VideoDownloadNamePrompt? = null,
    val imageDownloadPrompt: ImageDownloadPrompt? = null,
    val imageDownloadNamePrompt: ImageDownloadNamePrompt? = null,
    /** 从书签/历史打开网页后，手势/系统返回应先回到对应列表 */
    val returnOverlayOnWebBack: ReturnOverlayOnWebBack? = null,
    /** 下载页叠在看图/播放器/阅读模式之上打开，返回时回到它们 */
    val downloadsAboveViewer: Boolean = false,
    val downloadListShowThumbnails: Boolean = true,
    val downloadListTapToOpen: Boolean = true,
    val downloadListThumbnailBlurMode: DownloadListThumbnailBlurMode = DownloadListThumbnailBlurMode.All,
    val downloadStorageLocation: String = DownloadStorageLocation.PUBLIC_DOWNLOAD,
    val bookmarkAutoSyncToDownload: Boolean = false,
    val bookmarkSubpage: BookmarkSubpage = BookmarkSubpage.None,
    val downloadListPasswordLockEnabled: Boolean = false,
    val downloadListPasswordTrust10Min: Boolean = false,
    val downloadListLockDialog: DownloadListLockDialog = DownloadListLockDialog.None,
    val downloadListSecurityQuestionLabel: String = "",
) {
    val activeTab: BrowserTab?
        get() = tabs.find { it.id == activeTabId } ?: tabs.firstOrNull()
}

enum class ReturnOverlayOnWebBack {
    Bookmarks,
    History,
}

fun BrowserTab.playableVideos(): List<DetectedVideo> =
    detectedVideos.filter { it.isListedForPlayback }

fun BrowserTab.videosCheckingCount(): Int =
    detectedVideos.count { it.precheckStatus == VideoPrecheckStatus.CHECKING }

data class ExternalUriPrompt(
    val url: String,
    val pageUrl: String,
    val message: String,
)

data class VideoDownloadPrompt(
    val url: String,
    val referer: String?,
)

data class VideoDownloadNamePrompt(
    val url: String,
    val referer: String?,
    val convertToMp4: Boolean,
    val suggestedName: String,
)

data class ImageDownloadPrompt(
    val url: String,
    val referer: String?,
)

data class ImageDownloadNamePrompt(
    val url: String,
    val referer: String?,
    val convertToJpeg: Boolean,
    val suggestedName: String,
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val tabDao: TabDao,
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao,
    private val userPreferences: UserPreferences,
    private val downloadHelper: DownloadHelper,
    private val injectPipeline: InjectPipeline,
) : ViewModel() {

    private val bootTab = BrowserTab(url = BrowserTab.DEFAULT_HOME)
    private val tabsFlow = MutableStateFlow(listOf(bootTab))
    private val activeId = MutableStateFlow(bootTab.id)
    private val omnibox = MutableStateFlow(bootTab.url.omniboxDisplayUrl())
    private val chromeVisible = MutableStateFlow(true)
    private val overlay = MutableStateFlow(Overlay.None)
    private val returnOverlayOnWebBack = MutableStateFlow<ReturnOverlayOnWebBack?>(null)
    private val reader = MutableStateFlow<Pair<ArticleContent, String>?>(null)
    private val imageGallery = MutableStateFlow<ImageGalleryState?>(null)
    private val video = MutableStateFlow<VideoPlaybackState?>(null)
    private val downloadsAboveViewer = MutableStateFlow(false)
    /** 从下载页打开本地查看器后，关闭查看器时回到下载页 */
    private val returnToDownloadsAfterViewer = MutableStateFlow(false)
    private val bookmarkSubpage = MutableStateFlow(BookmarkSubpage.None)
    private val bookmarkFolderFiles = MutableStateFlow<List<BookmarkFolderFileUi>>(emptyList())
    private val bookmarkSyncMutex = Mutex()
    private var lastAutoSyncFingerprint: String? = null

    init {
        viewModelScope.launch {
            bookmarkDao.observeAll()
                .distinctUntilChangedBy { list ->
                    list.map { Triple(it.id, it.url, it.title) }
                }
                .debounce(800)
                .collect { bookmarks ->
                    if (!userPreferences.bookmarkAutoSyncToDownload.first()) return@collect
                    syncBookmarksToDownloadDir(BookmarkSyncRecord.TRIGGER_AUTO, bookmarks)
                }
        }
    }

    data class BriefMessage(
        val text: String,
        val actionOpenDownloads: Boolean = false,
        /** 拦截调起类 Toast 上显示「本次不再提示」 */
        val offerSuppressInterceptToast: Boolean = false,
    )

    private var suppressInterceptBlockToast = false

    private val _briefMessage = MutableSharedFlow<BriefMessage>(extraBufferCapacity = 8)
    val briefMessage: SharedFlow<BriefMessage> = _briefMessage.asSharedFlow()

    private val _customSearchTest = MutableStateFlow<SearchTemplateValidation?>(null)
    val customSearchTest: StateFlow<SearchTemplateValidation?> = _customSearchTest.asStateFlow()

    private val externalUriPrompt = MutableStateFlow<ExternalUriPrompt?>(null)
    private val omniboxDismissFocusNonce = MutableStateFlow(0L)
    private val videoBarDismissDialog = MutableStateFlow(false)
    private val videoDownloadPrompt = MutableStateFlow<VideoDownloadPrompt?>(null)
    private val videoDownloadNamePrompt = MutableStateFlow<VideoDownloadNamePrompt?>(null)
    private val imageDownloadPrompt = MutableStateFlow<ImageDownloadPrompt?>(null)
    private val imageDownloadNamePrompt = MutableStateFlow<ImageDownloadNamePrompt?>(null)

    fun notifyBrief(
        message: String,
        openDownloads: Boolean = false,
        offerSuppressInterceptToast: Boolean = false,
    ) {
        if (message.isNotBlank()) {
            _briefMessage.tryEmit(
                BriefMessage(
                    text = message,
                    actionOpenDownloads = openDownloads,
                    offerSuppressInterceptToast = offerSuppressInterceptToast,
                ),
            )
        }
    }

    fun suppressInterceptBlockToastsForSession() {
        suppressInterceptBlockToast = true
    }

    fun onDownloadEnqueued(message: String = "已加入下载") {
        notifyBrief(message, openDownloads = true)
    }

    fun clearCustomSearchTest() {
        _customSearchTest.value = null
    }

    fun testCustomSearchTemplate(template: String) {
        val trimmed = template.trim()
        val local = SearchTemplateValidator.validateLocal(trimmed)
        if (!local.ok) {
            _customSearchTest.value = local
            return
        }
        _customSearchTest.value = SearchTemplateValidation(
            ok = false,
            summary = "正在测试…",
        )
        viewModelScope.launch(Dispatchers.IO) {
            val ua = WebSettings.getDefaultUserAgent(appContext)
            val result = SearchTemplateValidator.probeNetwork(trimmed, ua)
            withContext(Dispatchers.Main) {
                _customSearchTest.value = result
            }
        }
    }

    fun requestExternalUri(url: String) {
        if (url.isBlank()) return
        if (isAutoOpenExternalUri(url)) {
            val wv = WebNavigationHolder.getWebView(activeId.value)
            tryOpenExternalUri(appContext, wv, url)
            return
        }
        val pageUrl = uiState.value.activeTab?.url.orEmpty()
        val rules = uiState.value.externalUriBlockRules
        if (ExternalUriBlockRules.isBlocked(url, pageUrl, rules)) {
            if (!suppressInterceptBlockToast) {
                notifyBrief(
                    "已拦截 App 调起链接",
                    offerSuppressInterceptToast = true,
                )
            }
            return
        }
        externalUriPrompt.value = ExternalUriPrompt(
            url = url,
            pageUrl = pageUrl,
            message = externalSchemeHint(url),
        )
    }

    fun acceptExternalUriPrompt() {
        val prompt = externalUriPrompt.value ?: return
        externalUriPrompt.value = null
        val wv = WebNavigationHolder.getWebView(activeId.value)
        if (!tryOpenExternalUri(appContext, wv, prompt.url)) {
            notifyBrief(externalSchemeHint(prompt.url))
        }
    }

    fun dismissExternalUriPrompt() {
        externalUriPrompt.value = null
    }

    fun blockExternalUriBySchemeFromPrompt() {
        val prompt = externalUriPrompt.value ?: return
        val scheme = ExternalUriBlockRules.parseSchemeFromUrl(prompt.url) ?: return
        externalUriPrompt.value = null
        val rule = ExternalUriBlockRules.ruleForScheme(scheme)
        viewModelScope.launch {
            userPreferences.addExternalUriBlockRule(rule)
            notifyBrief("已拦截 ${scheme}:// 调起，可在设置中删除")
        }
    }

    fun blockExternalUriByHostFromPrompt() {
        val prompt = externalUriPrompt.value ?: return
        val host = ExternalUriBlockRules.parsePageHost(prompt.pageUrl) ?: run {
            notifyBrief("当前页面无有效网址，无法按网站拦截")
            return
        }
        externalUriPrompt.value = null
        val rule = ExternalUriBlockRules.ruleForPageHost(host)
        viewModelScope.launch {
            userPreferences.addExternalUriBlockRule(rule)
            notifyBrief("已拦截来自 $host 的 App 调起，可在设置中删除")
        }
    }

    fun removeExternalUriBlockRule(rule: String) {
        viewModelScope.launch {
            userPreferences.removeExternalUriBlockRule(rule)
        }
    }

    fun setVideoFabOffset(endDp: Float, bottomDp: Float) {
        viewModelScope.launch {
            userPreferences.setVideoFabOffset(endDp, bottomDp)
        }
    }

    fun setPlayerPlaybackSettings(longPressSpeed: Float, seekRangeFraction: Float) {
        viewModelScope.launch {
            userPreferences.setPlayerPlaybackSettings(longPressSpeed, seekRangeFraction)
        }
    }

    private val coreState = combine(
        combine(tabsFlow, activeId, omnibox, chromeVisible, overlay, returnOverlayOnWebBack) { arr ->
            @Suppress("UNCHECKED_CAST")
            val tabs = arr[0] as List<BrowserTab>
            val aid = arr[1] as String
            val ob = arr[2] as String
            val chrome = arr[3] as Boolean
            val ov = arr[4] as Overlay
            val returnOv = arr[5] as ReturnOverlayOnWebBack?
            Sext(tabs, aid, ob, chrome, ov, returnOv)
        },
        combine(reader, video, imageGallery, downloadsAboveViewer) { art, vid, gallery, dlAbove ->
            Quad(art, vid, gallery, dlAbove)
        },
    ) { q, avg ->
        CoreSnapshot(
            tabs = q.tabs,
            activeId = q.aid,
            omnibox = q.ob,
            chromeVisible = q.chrome,
            overlay = q.ov,
            returnOverlayOnWebBack = q.returnOv,
            reader = avg.first,
            video = avg.second,
            imageGallery = avg.third,
            downloadsAboveViewer = avg.fourth,
        )
    }

    private data class Sext<A, B, C, D, E, F>(
        val tabs: A,
        val aid: B,
        val ob: C,
        val chrome: D,
        val ov: E,
        val returnOv: F,
    )

    private val prefsFlow = combine(
        combine(
            userPreferences.adblockEnabled,
            userPreferences.readerFontSp,
            userPreferences.darkInject,
        ) { adblock, readerSp, dark -> Triple(adblock, readerSp, dark) },
        combine(
            combine(
                userPreferences.searchEngineId,
                userPreferences.customSearchTemplate,
                userPreferences.videoPrecheckEnabled,
                userPreferences.videoPlaybackCacheEnabled,
                userPreferences.videoDownloadCustomNameEnabled,
            ) { engineId, customTpl, videoPrecheck, playbackCache, downloadCustomName ->
                SearchAndVideoPrefsPartial(engineId, customTpl, videoPrecheck, playbackCache, downloadCustomName)
            },
            combine(
                userPreferences.playerLongPressSpeed,
                userPreferences.playerSeekRangeFraction,
            ) { longPressSpeed, seekRangeFraction ->
                Pair(longPressSpeed, seekRangeFraction)
            },
        ) { partial, playback ->
            SearchAndVideoPrefs(
                partial.searchEngineId,
                partial.customSearchTemplate,
                partial.videoPrecheck,
                partial.videoPlaybackCacheEnabled,
                partial.videoDownloadCustomName,
                playback.first,
                playback.second,
            )
        },
        combine(
            userPreferences.homePageMode,
            userPreferences.customHomeUrl,
            userPreferences.hideWelcomeBookmarkTiles,
        ) { homeMode, homeUrl, hideWelcomeTiles ->
            Triple(homeMode, homeUrl, hideWelcomeTiles)
        },
        combine(
            combine(
                userPreferences.hideVideoResourceBar,
                userPreferences.externalUriBlockRules,
                userPreferences.galleryImageBlockRules,
                userPreferences.videoFabOffsetEnd,
                userPreferences.videoFabOffsetBottom,
            ) { hideVideoBar, uriRules, galleryRules, fabEnd, fabBottom ->
                PrefsChromeSnapshot(hideVideoBar, uriRules, galleryRules, fabEnd, fabBottom)
            },
            combine(
                combine(
                    userPreferences.downloadListShowThumbnails,
                    userPreferences.downloadListTapToOpen,
                    userPreferences.downloadListThumbnailBlurMode,
                ) { showThumbs, tapOpen, blurMode ->
                    Triple(showThumbs, tapOpen, blurMode)
                },
                combine(
                    userPreferences.downloadStorageLocation,
                    userPreferences.bookmarkAutoSyncToDownload,
                    userPreferences.downloadListPasswordLockEnabled,
                ) { storageLoc, bookmarkAutoSync, downloadLock ->
                    Triple(storageLoc, bookmarkAutoSync, downloadLock)
                },
                userPreferences.downloadListPasswordTrust10Min,
            ) { (showThumbs, tapOpen, blurMode), (storageLoc, bookmarkAutoSync, downloadLock), trust10Min ->
                PrefsDownloadListSnapshot(
                    showThumbnails = showThumbs,
                    tapToOpen = tapOpen,
                    thumbnailBlurMode = DownloadListThumbnailBlurMode.fromStorage(blurMode),
                    downloadStorageLocation = DownloadStorageLocation.normalize(storageLoc),
                    bookmarkAutoSyncToDownload = bookmarkAutoSync,
                    passwordLockEnabled = downloadLock,
                    passwordTrust10Min = trust10Min,
                )
            },
        ) { chrome, downloadPrefs ->
            chrome.copy(
                downloadListShowThumbnails = downloadPrefs.showThumbnails,
                downloadListTapToOpen = downloadPrefs.tapToOpen,
                downloadListThumbnailBlurMode = downloadPrefs.thumbnailBlurMode,
                downloadStorageLocation = downloadPrefs.downloadStorageLocation,
                bookmarkAutoSyncToDownload = downloadPrefs.bookmarkAutoSyncToDownload,
                downloadListPasswordLockEnabled = downloadPrefs.passwordLockEnabled,
                downloadListPasswordTrust10Min = downloadPrefs.passwordTrust10Min,
            )
        },
    ) { (adblock, readerSp, dark), searchPrefs, (homeMode, homeUrl, hideWelcomeTiles), chrome ->
        UserPrefsSnapshot(
            adblock = adblock,
            readerSp = readerSp,
            dark = dark,
            searchEngineId = searchPrefs.searchEngineId,
            customSearchTemplate = searchPrefs.customSearchTemplate,
            videoPrecheck = searchPrefs.videoPrecheck,
            videoPlaybackCacheEnabled = searchPrefs.videoPlaybackCacheEnabled,
            videoDownloadCustomName = searchPrefs.videoDownloadCustomName,
            homePageMode = homeMode,
            customHomeUrl = homeUrl,
            hideWelcomeBookmarkTiles = hideWelcomeTiles,
            hideVideoResourceBar = chrome.hideVideoBar,
            externalUriBlockRules = chrome.uriRules,
            galleryImageBlockRules = chrome.galleryRules,
            videoFabOffsetEndDp = chrome.fabEnd,
            videoFabOffsetBottomDp = chrome.fabBottom,
            playerLongPressSpeed = searchPrefs.playerLongPressSpeed,
            playerSeekRangeFraction = searchPrefs.playerSeekRangeFraction,
            downloadListShowThumbnails = chrome.downloadListShowThumbnails,
            downloadListTapToOpen = chrome.downloadListTapToOpen,
            downloadListThumbnailBlurMode = chrome.downloadListThumbnailBlurMode,
            bookmarkAutoSyncToDownload = chrome.bookmarkAutoSyncToDownload,
            downloadStorageLocation = chrome.downloadStorageLocation,
            downloadListPasswordLockEnabled = chrome.downloadListPasswordLockEnabled,
            downloadListPasswordTrust10Min = chrome.downloadListPasswordTrust10Min,
        )
    }

    private data class PrefsChromeSnapshot(
        val hideVideoBar: Boolean,
        val uriRules: Set<String>,
        val galleryRules: Set<String>,
        val fabEnd: Float,
        val fabBottom: Float,
        val downloadListShowThumbnails: Boolean = true,
        val downloadListTapToOpen: Boolean = true,
        val downloadListThumbnailBlurMode: DownloadListThumbnailBlurMode = DownloadListThumbnailBlurMode.All,
        val downloadStorageLocation: String = DownloadStorageLocation.PUBLIC_DOWNLOAD,
        val bookmarkAutoSyncToDownload: Boolean = false,
        val downloadListPasswordLockEnabled: Boolean = false,
        val downloadListPasswordTrust10Min: Boolean = false,
    )

    private data class PrefsDownloadListSnapshot(
        val showThumbnails: Boolean,
        val tapToOpen: Boolean,
        val thumbnailBlurMode: DownloadListThumbnailBlurMode,
        val downloadStorageLocation: String,
        val bookmarkAutoSyncToDownload: Boolean,
        val passwordLockEnabled: Boolean,
        val passwordTrust10Min: Boolean = false,
    )

    private val downloadsHighlightVideoUrl = MutableStateFlow<String?>(null)
    /** 0 = 未解锁；[Long.MAX_VALUE] = 已解锁至关闭下载页；否则为 10 分钟免密截止时间戳 */
    private var downloadListUnlockExpiresAt: Long = 0L
    private val downloadListLockDialog = MutableStateFlow(DownloadListLockDialog.None)
    private val downloadListSecurityQuestionLabel = MutableStateFlow("")
    private var pendingDownloadsHighlightUrl: String? = null
    private var downloadsHighlightClearJob: Job? = null

    private val overlayUiFlow = combine(
        combine(
            externalUriPrompt,
            omniboxDismissFocusNonce,
            videoBarDismissDialog,
            videoDownloadPrompt,
            videoDownloadNamePrompt,
        ) { uriPrompt, dismissNonce, videoBarDismiss, videoDlPrompt, videoNamePrompt ->
            OverlayUiSnapshot(
                externalUriPrompt = uriPrompt,
                omniboxDismissNonce = dismissNonce,
                showVideoBarDismissDialog = videoBarDismiss,
                videoDownloadPrompt = videoDlPrompt,
                videoDownloadNamePrompt = videoNamePrompt,
                imageDownloadPrompt = null,
                imageDownloadNamePrompt = null,
                downloadsHighlightVideoUrl = null,
            )
        },
        imageDownloadPrompt,
        imageDownloadNamePrompt,
        downloadsHighlightVideoUrl,
    ) { overlay, imageDlPrompt, imageNamePrompt, highlightUrl ->
        overlay.copy(
            imageDownloadPrompt = imageDlPrompt,
            imageDownloadNamePrompt = imageNamePrompt,
            downloadsHighlightVideoUrl = highlightUrl,
        )
    }

    val bookmarkSyncRecords: StateFlow<List<BookmarkSyncRecord>> =
        userPreferences.bookmarkSyncHistory.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList(),
        )

    val bookmarkFolderFilesState = bookmarkFolderFiles.asStateFlow()

    private val downloadListLockUiFlow = combine(
        downloadListLockDialog,
        downloadListSecurityQuestionLabel,
    ) { dialog, questionLabel ->
        dialog to questionLabel
    }

    val uiState: StateFlow<BrowserUiState> = combine(
        coreState,
        prefsFlow,
        overlayUiFlow,
        bookmarkSubpage,
        downloadListLockUiFlow,
    ) { core, prefs, overlayUi, bookmarkPage, lockUi ->
        val (lockDialog, lockQuestionLabel) = lockUi
        BrowserUiState(
            tabs = core.tabs,
            activeTabId = core.activeId.ifBlank { core.tabs.firstOrNull()?.id.orEmpty() },
            omniboxText = core.omnibox.omniboxDisplayUrl(),
            chromeVisible = core.chromeVisible,
            showTabOverview = core.overlay == Overlay.Tabs,
            showBookmarks = core.overlay == Overlay.Bookmarks,
            showHistory = core.overlay == Overlay.History,
            showSettings = core.overlay == Overlay.Settings,
            showBrowserMenu = core.overlay == Overlay.Menu,
            showDownloads = core.overlay == Overlay.Downloads,
            showVideoPicker = core.overlay == Overlay.Videos,
            readerArticle = core.reader?.first,
            readerSourceUrl = core.reader?.second.orEmpty(),
            imageGallery = core.imageGallery,
            videoUrl = core.video?.currentUrl,
            videoReferer = core.video?.referer,
            videoPlaylist = core.video?.playlist.orEmpty(),
            adblockEnabled = prefs.adblock,
            readerFontSp = prefs.readerSp,
            darkInject = prefs.dark,
            searchEngineId = prefs.searchEngineId,
            customSearchTemplate = prefs.customSearchTemplate,
            videoPrecheckEnabled = prefs.videoPrecheck,
            videoPlaybackCacheEnabled = prefs.videoPlaybackCacheEnabled,
            videoDownloadCustomNameEnabled = prefs.videoDownloadCustomName,
            hideWelcomeBookmarkTiles = prefs.hideWelcomeBookmarkTiles,
            homePageMode = prefs.homePageMode,
            customHomeUrl = prefs.customHomeUrl,
            externalUriBlockRules = prefs.externalUriBlockRules,
            galleryImageBlockRules = prefs.galleryImageBlockRules,
            externalUriPrompt = overlayUi.externalUriPrompt,
            omniboxDismissFocusNonce = overlayUi.omniboxDismissNonce,
            hideVideoResourceBar = prefs.hideVideoResourceBar,
            videoFabOffsetEndDp = prefs.videoFabOffsetEndDp,
            videoFabOffsetBottomDp = prefs.videoFabOffsetBottomDp,
            playerLongPressSpeed = prefs.playerLongPressSpeed,
            playerSeekRangeFraction = prefs.playerSeekRangeFraction,
            downloadListShowThumbnails = prefs.downloadListShowThumbnails,
            downloadListTapToOpen = prefs.downloadListTapToOpen,
            downloadListThumbnailBlurMode = prefs.downloadListThumbnailBlurMode,
            downloadStorageLocation = prefs.downloadStorageLocation,
            showVideoBarDismissDialog = overlayUi.showVideoBarDismissDialog,
            videoDownloadPrompt = overlayUi.videoDownloadPrompt,
            videoDownloadNamePrompt = overlayUi.videoDownloadNamePrompt,
            imageDownloadPrompt = overlayUi.imageDownloadPrompt,
            imageDownloadNamePrompt = overlayUi.imageDownloadNamePrompt,
            downloadsHighlightVideoUrl = overlayUi.downloadsHighlightVideoUrl,
            returnOverlayOnWebBack = core.returnOverlayOnWebBack,
            downloadsAboveViewer = core.downloadsAboveViewer,
            bookmarkAutoSyncToDownload = prefs.bookmarkAutoSyncToDownload,
            bookmarkSubpage = bookmarkPage,
            downloadListPasswordLockEnabled = prefs.downloadListPasswordLockEnabled,
            downloadListPasswordTrust10Min = prefs.downloadListPasswordTrust10Min,
            downloadListLockDialog = lockDialog,
            downloadListSecurityQuestionLabel = lockQuestionLabel,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BrowserUiState())

    private data class OverlayUiSnapshot(
        val externalUriPrompt: ExternalUriPrompt?,
        val omniboxDismissNonce: Long,
        val showVideoBarDismissDialog: Boolean,
        val videoDownloadPrompt: VideoDownloadPrompt?,
        val videoDownloadNamePrompt: VideoDownloadNamePrompt?,
        val imageDownloadPrompt: ImageDownloadPrompt?,
        val imageDownloadNamePrompt: ImageDownloadNamePrompt?,
        val downloadsHighlightVideoUrl: String?,
    )

    private data class SearchAndVideoPrefsPartial(
        val searchEngineId: String,
        val customSearchTemplate: String,
        val videoPrecheck: Boolean,
        val videoPlaybackCacheEnabled: Boolean,
        val videoDownloadCustomName: Boolean,
    )

    private data class SearchAndVideoPrefs(
        val searchEngineId: String,
        val customSearchTemplate: String,
        val videoPrecheck: Boolean,
        val videoPlaybackCacheEnabled: Boolean,
        val videoDownloadCustomName: Boolean,
        val playerLongPressSpeed: Float,
        val playerSeekRangeFraction: Float,
    )

    private data class UserPrefsSnapshot(
        val adblock: Boolean,
        val readerSp: Float,
        val dark: Boolean,
        val searchEngineId: String,
        val customSearchTemplate: String,
        val videoPrecheck: Boolean,
        val videoPlaybackCacheEnabled: Boolean,
        val videoDownloadCustomName: Boolean,
        val homePageMode: String,
        val customHomeUrl: String,
        val hideWelcomeBookmarkTiles: Boolean,
        val hideVideoResourceBar: Boolean,
        val externalUriBlockRules: Set<String>,
        val galleryImageBlockRules: Set<String>,
        val videoFabOffsetEndDp: Float,
        val videoFabOffsetBottomDp: Float,
        val playerLongPressSpeed: Float,
        val playerSeekRangeFraction: Float,
        val downloadListShowThumbnails: Boolean,
        val downloadListTapToOpen: Boolean,
        val downloadListThumbnailBlurMode: DownloadListThumbnailBlurMode,
        val downloadStorageLocation: String,
        val bookmarkAutoSyncToDownload: Boolean,
        val downloadListPasswordLockEnabled: Boolean,
        val downloadListPasswordTrust10Min: Boolean,
    )

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )

    private enum class Overlay { None, Tabs, Bookmarks, History, Menu, Settings, Downloads, Videos }

    private data class VideoPlaybackState(
        val currentUrl: String,
        val referer: String?,
        val playlist: List<DetectedVideo>,
    )

    private data class CoreSnapshot(
        val tabs: List<BrowserTab>,
        val activeId: String,
        val omnibox: String,
        val chromeVisible: Boolean,
        val overlay: Overlay,
        val returnOverlayOnWebBack: ReturnOverlayOnWebBack?,
        val reader: Pair<ArticleContent, String>?,
        val video: VideoPlaybackState?,
        val imageGallery: ImageGalleryState?,
        val downloadsAboveViewer: Boolean,
    )

    init {
        viewModelScope.launch {
            val saved = tabDao.getAll()
            val mode = userPreferences.migrateLegacyBlankHomeIfNeeded(saved.map { it.url })
            val custom = userPreferences.customHomeUrl.first()
            val homeUrl = HomePageModes.resolveUrl(mode, custom)
            if (saved.isNotEmpty()) {
                val restored = saved.map { row ->
                    BrowserTab(id = row.id, url = row.url, title = row.title)
                }
                val tabs = if (restored.size == 1) {
                    val only = restored.first()
                    if (only.url.isPlaceholderHome()) {
                        listOf(only.copy(url = homeUrl, title = ""))
                    } else {
                        restored
                    }
                } else {
                    restored
                }
                tabsFlow.value = tabs
                activeId.value = tabs.first().id
                omnibox.value = tabs.first().url
                if (tabs != restored) persistTabs()
            } else {
                val first = BrowserTab(url = homeUrl)
                tabsFlow.value = listOf(first)
                activeId.value = first.id
                omnibox.value = first.url
                persistTabs()
            }
        }
    }

    fun onOmniboxChange(text: String) {
        omnibox.value = text
    }

    fun dismissOmniboxFocus() {
        omniboxDismissFocusNonce.update { it + 1L }
    }

    private fun requestOmniboxDismissFocus() {
        dismissOmniboxFocus()
    }

    fun navigateFromOmnibox(clearReturnOverlay: Boolean = true) {
        if (clearReturnOverlay) {
            returnOverlayOnWebBack.value = null
        }
        val raw = omnibox.value.trim()
        if (raw.isEmpty()) return
        requestOmniboxDismissFocus()
        val prefs = uiState.value
        val url = normalizeUrl(raw, prefs.searchEngineId, prefs.customSearchTemplate)
        omnibox.value = url
        requestWebViewLoad(url) {
            it.copy(
                videoBarDismissed = false,
                videoSniffPinned = false,
            )
        }
        persistTabs()
    }

    fun recordHistoryVisit(rawUrl: String, documentTitle: String?) {
        val pageUrl = rawUrl.normalizeTabPageUrl()
        if (pageUrl.isBlank() || pageUrl.isViviWelcomeUrl()) return
        val title = documentTitle.orEmpty().trim().ifBlank { pageUrl }
        viewModelScope.launch {
            historyDao.insert(
                HistoryEntity(url = pageUrl, title = title, visitedAt = System.currentTimeMillis()),
            )
        }
    }

    fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        tabsFlow.update { list -> list.map { if (it.id == tabId) transform(it) else it } }
        persistTabs()
    }

    /**
     * 加载进度高频回调：不写库，并略去细小步进，减轻富媒体页重组压力。
     */
    fun updateTabLoadProgress(tabId: String, progress: Int) {
        val p = progress.coerceIn(0, 100)
        val loading = p < 100
        tabsFlow.update { list ->
            list.map { tab ->
                if (tab.id != tabId) return@map tab
                if (tab.loadProgress == p && tab.isLoading == loading) return@map tab
                if (p != 0 && p != 100 && loading && tab.isLoading) {
                    if (kotlin.math.abs(p - tab.loadProgress) < 4) return@map tab
                }
                tab.copy(loadProgress = p, isLoading = loading)
            }
        }
    }

    /** 文档标题在加载过程中会变，此处只更新内存状态，落盘交给 [updateTab]。 */
    fun updateTabDocumentTitle(tabId: String, title: String?) {
        val t = title.orEmpty()
        tabsFlow.update { list ->
            list.map { if (it.id == tabId && it.title != t) it.copy(title = t) else it }
        }
    }

    fun reflectOmniboxFromPage(tabId: String, url: String) {
        if (tabId != activeId.value) return
        omnibox.value = url.normalizeTabPageUrl().omniboxDisplayUrl()
    }

    private fun updateActiveTab(transform: (BrowserTab) -> BrowserTab) {
        updateTab(activeId.value, transform)
    }

    /** 要求 WebView 加载 [url]（递增 generation，避免与页内导航/后退抢 loadUrl）。 */
    private fun requestWebViewLoad(url: String, transform: (BrowserTab) -> BrowserTab = { it }) {
        updateActiveTab {
            transform(it).copy(
                url = url,
                webLoadGeneration = it.webLoadGeneration + 1,
                isLoading = true,
                detectedVideos = emptyList(),
                currentVideoUrl = null,
            )
        }
    }

    fun setActiveTab(id: String) {
        captureActiveTabSnapshot()
        activeId.value = id
        tabsFlow.value.find { it.id == id }?.let { omnibox.value = it.url.omniboxDisplayUrl() }
        overlay.value = Overlay.None
    }

    fun newTab() {
        val homeUrl = configuredHomeUrl()
        val tab = BrowserTab(url = homeUrl)
        tabsFlow.update { it + tab }
        activeId.value = tab.id
        omnibox.value = homeUrl.omniboxDisplayUrl()
        overlay.value = Overlay.None
        persistTabs()
    }

    private fun configuredHomeUrl(): String {
        val prefs = uiState.value
        return HomePageModes.resolveUrl(prefs.homePageMode, prefs.customHomeUrl)
    }

    fun closeTab(id: String) {
        if (tabsFlow.value.size <= 1) return
        if (activeId.value == id) {
            captureActiveTabSnapshot()
        }
        TabSnapshotStore.remove(id)
        val idx = tabsFlow.value.indexOfFirst { it.id == id }
        tabsFlow.update { it.filter { t -> t.id != id } }
        if (activeId.value == id) {
            val next = tabsFlow.value.getOrNull(idx.coerceAtMost(tabsFlow.value.lastIndex))
                ?: tabsFlow.value.first()
            activeId.value = next.id
            omnibox.value = next.url
        }
        viewModelScope.launch { tabDao.delete(id) }
        persistTabs()
    }

    fun showTabSwitcher() {
        captureActiveTabSnapshot()
        overlay.value = Overlay.Tabs
    }

    fun toggleTabOverview() {
        if (overlay.value != Overlay.Tabs) {
            captureActiveTabSnapshot()
        }
        overlay.value = if (overlay.value == Overlay.Tabs) Overlay.None else Overlay.Tabs
    }

    fun captureActiveTabSnapshot() {
        val tabId = activeId.value
        if (tabId.isBlank()) return
        val webView = WebNavigationHolder.getWebView(tabId)
        TabSnapshotCapture.captureFromWebView(webView, tabId)
    }

    fun captureTabSnapshot(tabId: String) {
        TabSnapshotCapture.captureFromWebView(WebNavigationHolder.getWebView(tabId), tabId)
    }

    fun closeAllTabs() {
        tabsFlow.value.forEach { TabSnapshotStore.remove(it.id) }
        val homeUrl = configuredHomeUrl()
        val tab = BrowserTab(url = homeUrl)
        tabsFlow.value = listOf(tab)
        activeId.value = tab.id
        omnibox.value = homeUrl.omniboxDisplayUrl()
        overlay.value = Overlay.None
        viewModelScope.launch {
            tabDao.deleteAll()
        }
        persistTabs()
    }

    fun showBookmarks() { overlay.value = Overlay.Bookmarks }
    fun showHistory() { overlay.value = Overlay.History }
    fun showBrowserMenu() {
        requestOmniboxDismissFocus()
        overlay.value = Overlay.Menu
    }

    fun showSettings() {
        requestOmniboxDismissFocus()
        overlay.value = Overlay.Settings
    }
    private fun downloadListAccessGranted(): Boolean {
        if (!uiState.value.downloadListPasswordLockEnabled) return true
        val expiresAt = downloadListUnlockExpiresAt
        if (expiresAt == 0L) return false
        if (!uiState.value.downloadListPasswordTrust10Min) {
            return expiresAt == Long.MAX_VALUE
        }
        return System.currentTimeMillis() < expiresAt
    }

    private fun markDownloadListUnlocked() {
        downloadListUnlockExpiresAt = if (uiState.value.downloadListPasswordTrust10Min) {
            System.currentTimeMillis() + DownloadListPasswordLock.TRUST_WINDOW_MS
        } else {
            Long.MAX_VALUE
        }
    }

    fun showDownloads(highlightVideoUrl: String? = null) {
        val url = highlightVideoUrl?.takeIf { it.isNotBlank() }
        if (uiState.value.downloadListPasswordLockEnabled && !downloadListAccessGranted()) {
            pendingDownloadsHighlightUrl = url
            downloadListLockDialog.value = DownloadListLockDialog.Unlock
            requestOmniboxDismissFocus()
            viewModelScope.launch {
                val qid = userPreferences.downloadListSecurityQuestionId()
                downloadListSecurityQuestionLabel.value =
                    DownloadListPasswordLock.questionLabel(qid)
            }
            return
        }
        openDownloadsOverlay(url)
    }

    private fun openDownloadsOverlay(highlightVideoUrl: String?) {
        downloadsHighlightClearJob?.cancel()
        val url = highlightVideoUrl?.takeIf { it.isNotBlank() }
        if (url == null) {
            downloadsHighlightVideoUrl.value = null
        } else {
            downloadsHighlightVideoUrl.value = url
            downloadsHighlightClearJob = viewModelScope.launch {
                delay(1_000)
                if (downloadsHighlightVideoUrl.value == url) {
                    downloadsHighlightVideoUrl.value = null
                }
            }
        }
        downloadsAboveViewer.value =
            imageGallery.value != null || video.value != null || reader.value != null
        overlay.value = Overlay.Downloads
        requestOmniboxDismissFocus()
    }

    fun dismissDownloadListLockDialog() {
        downloadListLockDialog.value = DownloadListLockDialog.None
        pendingDownloadsHighlightUrl = null
    }

    fun submitDownloadListUnlock(password: String) {
        viewModelScope.launch {
            if (!userPreferences.verifyDownloadListPassword(password)) {
                notifyBrief("密码错误")
                return@launch
            }
            markDownloadListUnlocked()
            downloadListLockDialog.value = DownloadListLockDialog.None
            val pending = pendingDownloadsHighlightUrl
            pendingDownloadsHighlightUrl = null
            openDownloadsOverlay(pending)
        }
    }

    fun openDownloadListLockReset() {
        viewModelScope.launch {
            val qid = userPreferences.downloadListSecurityQuestionId()
            downloadListSecurityQuestionLabel.value = DownloadListPasswordLock.questionLabel(qid)
            downloadListLockDialog.value = DownloadListLockDialog.Reset
        }
    }

    fun submitDownloadListLockReset(answer: String, newPassword: String, confirmPassword: String) {
        viewModelScope.launch {
            when {
                newPassword != confirmPassword -> notifyBrief("两次密码不一致")
                newPassword.length < DownloadListPasswordLock.MIN_PASSWORD_LENGTH ->
                    notifyBrief("密码至少 ${DownloadListPasswordLock.MIN_PASSWORD_LENGTH} 位")
                answer.isBlank() -> notifyBrief("请填写密保答案")
                else -> {
                    if (!userPreferences.resetDownloadListPasswordViaSecurityAnswer(answer, newPassword)) {
                        notifyBrief("密保答案错误")
                        return@launch
                    }
                    markDownloadListUnlocked()
                    downloadListLockDialog.value = DownloadListLockDialog.None
                    notifyBrief("密码已重置")
                    val pending = pendingDownloadsHighlightUrl
                    pendingDownloadsHighlightUrl = null
                    openDownloadsOverlay(pending)
                }
            }
        }
    }

    fun onDownloadListPasswordLockToggle(requestEnabled: Boolean) {
        if (requestEnabled) {
            downloadListLockDialog.value = DownloadListLockDialog.Setup
        } else if (uiState.value.downloadListPasswordLockEnabled) {
            downloadListLockDialog.value = DownloadListLockDialog.Disable
        }
    }

    fun submitDownloadListLockSetup(
        password: String,
        confirmPassword: String,
        questionId: String,
        securityAnswer: String,
    ) {
        viewModelScope.launch {
            when {
                password != confirmPassword -> notifyBrief("两次密码不一致")
                password.length < DownloadListPasswordLock.MIN_PASSWORD_LENGTH ->
                    notifyBrief("密码至少 ${DownloadListPasswordLock.MIN_PASSWORD_LENGTH} 位")
                securityAnswer.isBlank() -> notifyBrief("请填写密保答案")
                DownloadListPasswordLock.securityQuestions.none { it.first == questionId } ->
                    notifyBrief("请选择密保问题")
                else -> {
                    userPreferences.setDownloadListPasswordLock(password, questionId, securityAnswer)
                    downloadListLockDialog.value = DownloadListLockDialog.None
                    notifyBrief("已开启下载列表密码")
                }
            }
        }
    }

    fun submitDisableDownloadListLock(password: String) {
        viewModelScope.launch {
            if (!userPreferences.disableDownloadListPasswordLock(password)) {
                notifyBrief("密码错误")
                return@launch
            }
            downloadListUnlockExpiresAt = 0L
            downloadListLockDialog.value = DownloadListLockDialog.None
            notifyBrief("已关闭下载列表密码")
        }
    }

    fun setDownloadListPasswordTrust10Min(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setDownloadListPasswordTrust10Min(enabled)
            if (!enabled) {
                downloadListUnlockExpiresAt = 0L
            }
        }
    }

    fun showVideoPicker() { overlay.value = Overlay.Videos }

    /** 菜单「打开嗅探」：显示悬浮按钮并扫描当前页 */
    fun openVideoSniffFromMenu() {
        val tab = uiState.value.activeTab ?: return
        if (tab.url.isBlank() || tab.url.isViviWelcomeUrl()) {
            notifyBrief("请先在网页中打开视频页面")
            return
        }
        overlay.value = Overlay.None
        updateActiveTab {
            it.copy(videoBarDismissed = false, videoSniffPinned = true)
        }
        resniffActiveTabVideos(clearExisting = false)
        notifyBrief("已打开视频嗅探")
    }

    fun resniffActiveTabVideos(clearExisting: Boolean = false) {
        val tabId = activeId.value
        if (clearExisting) {
            updateActiveTab { it.copy(detectedVideos = emptyList(), currentVideoUrl = null) }
        }
        val webView = WebNavigationHolder.getWebView(tabId)
        if (webView == null) {
            notifyBrief("当前页面无法嗅探")
            return
        }
        injectPipeline.resniffVideos(webView)
        if (clearExisting) {
            notifyBrief("正在重新嗅探")
        }
    }
    fun dismissOverlay(clearDownloadHighlight: Boolean = true) {
        overlay.value = Overlay.None
        downloadsAboveViewer.value = false
        returnToDownloadsAfterViewer.value = false
        if (!uiState.value.downloadListPasswordTrust10Min) {
            downloadListUnlockExpiresAt = 0L
        }
        if (clearDownloadHighlight) {
            downloadsHighlightClearJob?.cancel()
            downloadsHighlightVideoUrl.value = null
        }
    }

    val downloadItems = downloadHelper.observeDownloadItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 下载列表：内置看图/播放器；列表为全部已完成的同类型下载项。 */
    fun playLocalDownload(item: DownloadListItem) {
        if (!item.canOpenFile) {
            notifyBrief("文件尚未就绪")
            return
        }
        val allItems = downloadItems.value
        if (overlay.value == Overlay.Downloads) {
            downloadsAboveViewer.value = false
            returnToDownloadsAfterViewer.value = true
        }
        if (ImageUrls.isImageFileName(item.fileName)) {
            val images = buildLocalDownloadImages(allItems)
            if (images.isEmpty()) {
                notifyBrief("本地文件不存在")
                return
            }
            val focusUri = DownloadFileActions.localPlaybackUri(appContext, item.filePath, item.fileName)
            val initialIndex = focusUri?.let { uri ->
                images.indexOfFirst { it.url == uri }.takeIf { it >= 0 }
            } ?: 0
            imageGallery.value = ImageGalleryState(
                images = images,
                sourceUrl = "",
                initialIndex = initialIndex.coerceIn(0, images.lastIndex),
                allowDownload = false,
                cookieHeader = null,
                userAgent = null,
            )
            return
        }
        val playlist = buildLocalDownloadVideos(allItems)
        val focusUri = DownloadFileActions.localPlaybackUri(appContext, item.filePath, item.fileName)
        if (focusUri == null || playlist.isEmpty()) {
            notifyBrief("本地文件不存在")
            return
        }
        val current = playlist.firstOrNull {
            VideoUrlKeys.dedupeKey(it.url) == VideoUrlKeys.dedupeKey(focusUri)
        }?.url ?: focusUri
        video.value = VideoPlaybackState(
            currentUrl = current,
            referer = null,
            playlist = playlist,
        )
    }

    private fun buildLocalDownloadImages(items: List<DownloadListItem>): List<GalleryImage> =
        items
            .filter { it.canOpenFile && ImageUrls.isImageFileName(it.fileName) }
            .mapNotNull { entry ->
                val uri = DownloadFileActions.localPlaybackUri(appContext, entry.filePath, entry.fileName)
                    ?: return@mapNotNull null
                GalleryImage(url = uri, alt = entry.fileName)
            }

    private fun buildLocalDownloadVideos(items: List<DownloadListItem>): List<DetectedVideo> =
        items
            .filter { it.canOpenFile && !ImageUrls.isImageFileName(it.fileName) }
            .mapNotNull { entry ->
                val file = DownloadFileActions.resolveFile(appContext, entry.filePath, entry.fileName)
                if (!file.isFile) return@mapNotNull null
                val uri = DownloadFileActions.localPlaybackUri(appContext, entry.filePath, entry.fileName)
                    ?: return@mapNotNull null
                DetectedVideo(url = uri, posterUrl = null, localFilePath = file.absolutePath)
            }

    fun openDownloadFolder(item: DownloadListItem) {
        if (!downloadHelper.openDownloadFolder(item)) {
            notifyBrief("无法打开所在文件夹")
        }
    }

    fun openViviDownloadFolder() {
        viewModelScope.launch {
            if (!downloadHelper.openViviDownloadFolder()) {
                val label = DownloadStorageLocation.displayLabel(
                    userPreferences.downloadStorageLocation.first(),
                )
                notifyBrief("无法打开文件管理，请查看「$label」目录")
            }
        }
    }

    fun deleteDownloads(ids: Set<Long>, removeLocalFiles: Boolean = true) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val count = downloadHelper.deleteDownloads(ids.toList(), removeLocalFiles)
            when {
                count <= 0 -> notifyBrief("删除失败")
                removeLocalFiles -> notifyBrief("已删除 $count 项（含本地文件）")
                else -> notifyBrief("已移除 $count 条记录，本地文件已保留")
            }
        }
    }

    fun importLocalMediaFromDownloadFolder() {
        viewModelScope.launch {
            notifyLocalMediaImportResult(downloadHelper.importLocalMediaFromDownloadDir())
        }
    }

    fun importLocalMediaFromFolderTree(treeUri: android.net.Uri) {
        viewModelScope.launch {
            notifyLocalMediaImportResult(downloadHelper.importLocalMediaFromFolderTree(treeUri))
        }
    }

    private fun notifyLocalMediaImportResult(result: com.vivi.browser.download.LocalDownloadMediaImportResult) {
        when {
            result.imported == 0 && result.skippedDuplicate == 0 && result.skippedOther == 0 ->
                notifyBrief("所选目录中未发现可导入的视频或图片")
            else -> {
                val parts = buildList {
                    if (result.imported > 0) add("新增 ${result.imported} 条")
                    if (result.skippedDuplicate > 0) add("重复跳过 ${result.skippedDuplicate}")
                }
                notifyBrief(parts.joinToString("，").ifBlank { "没有新文件可导入" })
            }
        }
    }

    fun setChromeVisible(visible: Boolean) {
        chromeVisible.value = visible
    }

    /** 网页纵向滚动：手指上滑（内容下移）隐藏底栏；下滑显示底栏。 */
    fun onWebContentScroll(deltaY: Int) {
        when {
            deltaY > 12 -> chromeVisible.value = false
            deltaY < -12 -> chromeVisible.value = true
        }
    }

    fun toggleChrome() {
        chromeVisible.update { !it }
    }

    fun navigateBack() {
        val returnTo = returnOverlayOnWebBack.value
        if (returnTo != null) {
            returnOverlayOnWebBack.value = null
            overlay.value = when (returnTo) {
                ReturnOverlayOnWebBack.Bookmarks -> Overlay.Bookmarks
                ReturnOverlayOnWebBack.History -> Overlay.History
            }
            return
        }
        if (WebNavigationHolder.goBack(activeId.value)) return
        openConfiguredHome()
    }

    fun navigateForward() {
        WebNavigationHolder.goForward(activeId.value)
    }

    fun openReader(article: ArticleContent, sourceUrl: String) {
        reader.value = article to sourceUrl
    }

    fun closeReader() {
        reader.value = null
    }

    fun resolveBlobImageForGallery(blobUrl: String, onResult: (String?) -> Unit) {
        val tabId = activeId.value
        ReaderWebViewHolder.resolveImageUrlForGallery(tabId, blobUrl.trim(), onResult)
    }

    fun openWebImageFromPage(imageUrl: String) {
        val tabId = activeId.value
        val tab = tabsFlow.value.find { it.id == tabId } ?: return
        if (tab.url.isBlank() || tab.url.isViviWelcomeUrl()) return
        val rules = uiState.value.galleryImageBlockRules
        val sourceUrl = tab.url
        val target = imageUrl.trim()
        if (!WebPageImageResolver.isHttpOrHttpsUrl(target)) {
            notifyBrief("当前图片不支持看图模式")
            return
        }
        ReaderWebViewHolder.extractGalleryImages(tabId, rules) { images ->
            val scanIndex = GalleryImageExtractor.indexOfImageUrl(images, target)
            val list = when {
                images.isEmpty() -> GalleryImageExtractor.mergeGalleryImages(target, images)
                scanIndex >= 0 -> images
                else -> GalleryImageExtractor.mergeGalleryImages(target, images)
            }
            if (list.isEmpty()) {
                notifyBrief("未找到正文图片")
                return@extractGalleryImages
            }
            val index = scanIndex.takeIf { it >= 0 }
                ?: GalleryImageExtractor.indexOfImageUrl(list, target).coerceAtLeast(0)
            openImageGallery(
                ImageGalleryState(
                    images = list,
                    sourceUrl = sourceUrl,
                    initialIndex = index,
                    cookieHeader = galleryCookieHeader(sourceUrl, target),
                    userAgent = galleryUserAgent(),
                ),
            )
        }
    }

    private fun galleryUserAgent(): String? =
        WebNavigationHolder.getWebView(activeId.value)?.settings?.userAgentString

    private fun galleryCookieHeader(sourceUrl: String, imageUrl: String): String? =
        WebViewCookies.playbackCookieHeader(sourceUrl, imageUrl)

    fun openImageGallery(gallery: ImageGalleryState) {
        val rules = uiState.value.galleryImageBlockRules
        val images = GalleryImageFilter.filter(gallery.images, rules)
        if (images.isEmpty()) {
            notifyBrief("未找到可显示的图片")
            return
        }
        val maxIndex = (images.size - 1).coerceAtLeast(0)
        val focusUrl = gallery.images
            .getOrNull(gallery.initialIndex.coerceIn(0, (gallery.images.size - 1).coerceAtLeast(0)))
            ?.url
            .orEmpty()
        val initialIndex = if (focusUrl.isNotEmpty()) {
            GalleryImageExtractor.indexOfImageUrl(images, focusUrl).takeIf { it >= 0 } ?: 0
        } else {
            0
        }
        val sampleUrl = images.getOrNull(initialIndex)?.url ?: images.firstOrNull()?.url.orEmpty()
        val withHeaders = if (gallery.cookieHeader == null && gallery.userAgent == null) {
            gallery.copy(
                cookieHeader = galleryCookieHeader(gallery.sourceUrl, sampleUrl),
                userAgent = galleryUserAgent(),
            )
        } else {
            gallery
        }
        imageGallery.value = withHeaders.copy(
            images = images,
            initialIndex = initialIndex.coerceIn(0, maxIndex),
        )
    }

    fun closeImageGallery() {
        imageGallery.value = null
        restoreDownloadsAfterViewerClosed()
    }

    fun ignoreGalleryImage(image: GalleryImage, pageIndex: Int, rulesToAdd: Set<String>) {
        val current = imageGallery.value ?: return
        viewModelScope.launch {
            rulesToAdd.forEach { userPreferences.addGalleryImageBlockRule(it) }
            val allRules = userPreferences.galleryImageBlockRules.first()
            var remaining = current.images.filter { it.url != image.url }
            if (rulesToAdd.isNotEmpty()) {
                remaining = GalleryImageFilter.filter(remaining, allRules)
            }
            when {
                remaining.isEmpty() -> {
                    imageGallery.value = null
                    notifyBrief(
                        if (rulesToAdd.isEmpty()) "已移除此图" else "已忽略并更新过滤规则",
                    )
                }
                else -> {
                    val newIndex = pageIndex.coerceIn(0, remaining.lastIndex)
                    imageGallery.value = current.copy(images = remaining, initialIndex = newIndex)
                    notifyBrief(
                        when {
                            rulesToAdd.isEmpty() -> "已移除此图"
                            rulesToAdd.size == 1 -> "已忽略并添加 1 条规则"
                            else -> "已忽略并添加 ${rulesToAdd.size} 条规则"
                        },
                    )
                }
            }
        }
    }

    fun removeGalleryImageBlockRule(rule: String) {
        viewModelScope.launch { userPreferences.removeGalleryImageBlockRule(rule) }
    }

    fun onVideoCandidate(tabId: String, url: String, posterUrl: String? = null) {
        if (url.isBlank()) return
        val precheckEnabled = uiState.value.videoPrecheckEnabled
        val key = VideoUrlKeys.dedupeKey(url)
        val referer = tabsFlow.value.find { it.id == tabId }?.url
        tabsFlow.update { tabs ->
            tabs.map { tab ->
                if (tab.id != tabId) return@map tab
                val existingIdx = tab.detectedVideos.indexOfFirst { VideoUrlKeys.dedupeKey(it.url) == key }
                if (existingIdx >= 0) {
                    val existing = tab.detectedVideos[existingIdx]
                    if (!posterUrl.isNullOrBlank() && existing.posterUrl.isNullOrBlank()) {
                        val updated = tab.detectedVideos.toMutableList()
                        updated[existingIdx] = existing.copy(posterUrl = posterUrl)
                        return@map tab.copy(detectedVideos = updated)
                    }
                    return@map tab
                }
                val status = if (precheckEnabled) VideoPrecheckStatus.CHECKING else VideoPrecheckStatus.SKIPPED
                val entry = DetectedVideo(url = url, posterUrl = posterUrl, precheckStatus = status)
                val list = tab.detectedVideos + entry
                val selected = tab.currentVideoUrl
                    ?: if (status == VideoPrecheckStatus.SKIPPED) url else tab.currentVideoUrl
                tab.copy(
                    detectedVideos = list,
                    currentVideoUrl = selected ?: if (status == VideoPrecheckStatus.SKIPPED) url else null,
                )
            }
        }
        if (!precheckEnabled) {
            schedulePlaybackPrefetch(referer, url)
        }
        if (precheckEnabled) {
            viewModelScope.launch {
                val playable = withContext(Dispatchers.IO) {
                    VideoPrechecker.isPlayable(url, referer)
                }
                finishVideoPrecheck(tabId, url, playable)
            }
        }
    }

    private fun schedulePlaybackPrefetch(referer: String?, videoUrl: String) {
        if (!uiState.value.videoPlaybackCacheEnabled) return
        val cookie = WebViewCookies.playbackCookieHeader(referer, videoUrl)
        VideoPlaybackCache.schedulePrefetch(
            context = appContext,
            url = videoUrl,
            referer = referer,
            cookieHeader = cookie,
            cacheEnabled = true,
        )
    }

    private fun finishVideoPrecheck(tabId: String, url: String, playable: Boolean) {
        tabsFlow.update { tabs ->
            tabs.map { tab ->
                if (tab.id != tabId) return@map tab
                val urlKey = VideoUrlKeys.dedupeKey(url)
                val updated = tab.detectedVideos.map { video ->
                    if (VideoUrlKeys.dedupeKey(video.url) != urlKey) return@map video
                    video.copy(
                        precheckStatus = if (playable) {
                            VideoPrecheckStatus.PLAYABLE
                        } else {
                            VideoPrecheckStatus.REJECTED
                        },
                    )
                }.filter { it.precheckStatus != VideoPrecheckStatus.REJECTED }
                val playableList = updated.filter { it.isListedForPlayback }
                val current = when {
                    VideoUrlKeys.dedupeKey(tab.currentVideoUrl.orEmpty()) == urlKey && !playable ->
                        playableList.lastOrNull()?.url
                    tab.currentVideoUrl != null -> tab.currentVideoUrl
                    playable -> url
                    else -> playableList.lastOrNull()?.url
                }
                tab.copy(detectedVideos = updated, currentVideoUrl = current)
            }
        }
        if (playable) {
            val referer = tabsFlow.value.find { it.id == tabId }?.url
            schedulePlaybackPrefetch(referer, url)
        }
    }

    fun selectVideo(url: String) {
        updateActiveTab { it.copy(currentVideoUrl = url) }
    }

    fun playCurrentVideo() {
        val tab = uiState.value.activeTab ?: return
        val url = tab.currentVideoUrl ?: tab.playableVideos().lastOrNull()?.url ?: return
        openVideoPlayback(url, tab.url)
    }

    fun playNativeVideo(url: String, pageUrl: String) {
        openVideoPlayback(url, pageUrl)
    }

    private fun openVideoPlayback(url: String, referer: String?) {
        val tab = tabsFlow.value.find { it.id == activeId.value } ?: return
        val playlist = tab.playableVideos().ifEmpty { listOf(DetectedVideo(url)) }
        updateActiveTab { it.copy(currentVideoUrl = url) }
        video.value = VideoPlaybackState(currentUrl = url, referer = referer, playlist = playlist)
        overlay.value = Overlay.None
    }

    fun selectVideoInPlayer(url: String) {
        if (url.isBlank()) return
        val key = VideoUrlKeys.dedupeKey(url)
        video.update { state ->
            if (state == null) return@update null
            if (VideoUrlKeys.dedupeKey(state.currentUrl) == key) {
                if (state.currentUrl == url) state else state.copy(currentUrl = url)
            } else {
                state.copy(currentUrl = url)
            }
        }
        updateActiveTab { tab ->
            val current = tab.currentVideoUrl
            if (current != null && VideoUrlKeys.dedupeKey(current) == key && current == url) {
                tab
            } else {
                tab.copy(currentVideoUrl = url)
            }
        }
    }

    fun playPreviousVideo() {
        playAdjacentVideo(-1)
    }

    fun playNextVideo() {
        playAdjacentVideo(1)
    }

    private fun playAdjacentVideo(delta: Int) {
        val state = video.value ?: return
        val idx = state.playlist.indexOfFirst { it.url == state.currentUrl }
            .takeIf { it >= 0 }
            ?: state.playlist.indexOfFirst {
                VideoUrlKeys.dedupeKey(it.url) == VideoUrlKeys.dedupeKey(state.currentUrl)
            }
        if (idx < 0) return
        val next = idx + delta
        if (next !in state.playlist.indices) return
        selectVideoInPlayer(state.playlist[next].url)
    }

    fun dismissVideo() {
        video.value = null
        restoreDownloadsAfterViewerClosed()
    }

    private fun restoreDownloadsAfterViewerClosed() {
        if (!returnToDownloadsAfterViewer.value) return
        returnToDownloadsAfterViewer.value = false
        overlay.value = Overlay.Downloads
        downloadsAboveViewer.value = false
    }

    fun addBookmark() {
        val tab = uiState.value.activeTab ?: return
        if (tab.url.isBlank() || tab.url.isViviWelcomeUrl()) {
            notifyBrief("当前页面无法添加书签")
            return
        }
        viewModelScope.launch {
            bookmarkDao.insert(BookmarkEntity(url = tab.url, title = tab.title.ifBlank { tab.url }))
            notifyBrief("已添加书签")
        }
    }

    fun toggleAdblock(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setAdblockEnabled(enabled) }
    }

    fun setDarkInject(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setDarkInject(enabled) }
    }

    fun setReaderFontSp(sp: Float) {
        viewModelScope.launch { userPreferences.setReaderFontSp(sp) }
    }

    fun setSearchEngineId(id: String) {
        viewModelScope.launch { userPreferences.setSearchEngineId(id) }
    }

    fun setCustomSearchTemplate(template: String) {
        viewModelScope.launch { userPreferences.setCustomSearchTemplate(template) }
    }

    fun setVideoPrecheckEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setVideoPrecheckEnabled(enabled) }
    }

    fun setVideoPlaybackCacheEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setVideoPlaybackCacheEnabled(enabled) }
    }

    fun setVideoDownloadCustomNameEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setVideoDownloadCustomNameEnabled(enabled) }
    }


    fun clearVideoPlaybackCache() {
        viewModelScope.launch(Dispatchers.IO) {
            com.vivi.browser.player.VideoPlaybackCache.clearCache(appContext)
            notifyBrief("已清除在线播放缓存")
        }
    }

    fun onVideoFabLongPress() {
        videoBarDismissDialog.value = true
    }

    fun dismissVideoBarDismissDialog() {
        videoBarDismissDialog.value = false
    }

    fun dismissVideoResourceBarForPage() {
        videoBarDismissDialog.value = false
        updateActiveTab { it.copy(videoBarDismissed = true, videoSniffPinned = false) }
    }

    fun permanentlyHideVideoResourceBar() {
        videoBarDismissDialog.value = false
        updateActiveTab { it.copy(videoBarDismissed = true, videoSniffPinned = false) }
        viewModelScope.launch {
            userPreferences.setHideVideoResourceBar(true)
            notifyBrief("已永久关闭视频悬浮按钮，可在设置中重新开启")
        }
    }

    fun setDownloadListShowThumbnails(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setDownloadListShowThumbnails(enabled) }
    }

    fun setDownloadListTapToOpen(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setDownloadListTapToOpen(enabled) }
    }

    fun setDownloadListThumbnailBlurMode(mode: DownloadListThumbnailBlurMode) {
        viewModelScope.launch {
            userPreferences.setDownloadListThumbnailBlurMode(mode.storageValue)
        }
    }

    fun setDownloadStorageLocation(location: String) {
        viewModelScope.launch {
            userPreferences.setDownloadStorageLocation(location)
        }
    }

    fun migrateDownloadsToSelectedStorage() {
        viewModelScope.launch {
            val result = downloadHelper.migrateAllToPreferredStorage()
            val summary = when {
                result.filesFailed > 0 ->
                    "已迁移 ${result.filesMoved} 个文件，${result.filesFailed} 个失败；" +
                        "已更新 ${result.recordsUpdated} 条记录"
                result.filesMoved == 0 && result.recordsUpdated == 0 ->
                    "没有需要迁移的文件"
                else ->
                    "已迁移 ${result.filesMoved} 个文件，更新 ${result.recordsUpdated} 条记录"
            }
            notifyBrief(summary)
        }
    }

    fun setHideVideoResourceBar(hide: Boolean) {
        viewModelScope.launch {
            userPreferences.setHideVideoResourceBar(hide)
            if (!hide) {
                updateActiveTab { it.copy(videoBarDismissed = false) }
            }
        }
    }

    fun requestVideoDownload(url: String, referer: String? = uiState.value.videoReferer) {
        if (url.isBlank()) return
        if (VideoUrls.needsMp4ConversionPrompt(url)) {
            videoDownloadPrompt.value = VideoDownloadPrompt(url, referer)
        } else {
            openVideoDownloadNamePrompt(url, referer, convertToMp4 = false)
        }
    }

    fun dismissVideoDownloadPrompt() {
        videoDownloadPrompt.value = null
    }

    fun confirmVideoDownloadAsMp4() {
        val prompt = videoDownloadPrompt.value ?: return
        videoDownloadPrompt.value = null
        openVideoDownloadNamePrompt(prompt.url, prompt.referer, convertToMp4 = true)
    }

    fun declineVideoDownloadMp4Conversion() {
        val prompt = videoDownloadPrompt.value ?: return
        videoDownloadPrompt.value = null
        openVideoDownloadNamePrompt(prompt.url, prompt.referer, convertToMp4 = false)
    }

    fun dismissVideoDownloadNamePrompt() {
        videoDownloadNamePrompt.value = null
    }

    fun confirmVideoDownloadName(fileName: String) {
        val prompt = videoDownloadNamePrompt.value ?: return
        videoDownloadNamePrompt.value = null
        startVideoDownload(
            url = prompt.url,
            referer = prompt.referer,
            convertToMp4 = prompt.convertToMp4,
            fileName = fileName,
        )
    }

    private fun openVideoDownloadNamePrompt(url: String, referer: String?, convertToMp4: Boolean) {
        val suggested = VideoUrls.suggestFileName(url, forceMp4 = convertToMp4)
        if (!uiState.value.videoDownloadCustomNameEnabled) {
            startVideoDownload(url, referer, convertToMp4, suggested)
            return
        }
        videoDownloadNamePrompt.value = VideoDownloadNamePrompt(
            url = url,
            referer = referer,
            convertToMp4 = convertToMp4,
            suggestedName = suggested,
        )
    }

    private fun startVideoDownload(
        url: String,
        referer: String?,
        convertToMp4: Boolean,
        fileName: String,
    ) {
        downloadHelper.downloadVideo(
            url = url,
            referer = referer,
            userAgent = null,
            convertToMp4 = convertToMp4,
            fileName = fileName,
        ) { success, message ->
            if (success) {
                onDownloadEnqueued(message)
            } else {
                notifyBrief(message)
            }
        }
    }

    fun requestImageDownload(url: String, referer: String?) {
        if (url.isBlank()) return
        if (WebPageImageResolver.needsInWebViewResolve(url)) {
            resolveBlobImageForGallery(url) { resolved ->
                if (resolved.isNullOrBlank()) {
                    notifyBrief("无法保存此图片")
                } else {
                    requestImageDownload(resolved, referer)
                }
            }
            return
        }
        val inline = com.vivi.browser.download.InlineImageSave.isInlineSource(url)
        if (!inline && ImageUrls.needsJpegConversionPrompt(url)) {
            imageDownloadPrompt.value = ImageDownloadPrompt(url, referer)
        } else {
            openImageDownloadNamePrompt(url, referer, convertToJpeg = false)
        }
    }

    fun dismissImageDownloadPrompt() {
        imageDownloadPrompt.value = null
    }

    fun confirmImageDownloadAsJpeg() {
        val prompt = imageDownloadPrompt.value ?: return
        imageDownloadPrompt.value = null
        openImageDownloadNamePrompt(prompt.url, prompt.referer, convertToJpeg = true)
    }

    fun declineImageDownloadJpegConversion() {
        val prompt = imageDownloadPrompt.value ?: return
        imageDownloadPrompt.value = null
        openImageDownloadNamePrompt(prompt.url, prompt.referer, convertToJpeg = false)
    }

    fun dismissImageDownloadNamePrompt() {
        imageDownloadNamePrompt.value = null
    }

    fun confirmImageDownloadName(fileName: String) {
        val prompt = imageDownloadNamePrompt.value ?: return
        imageDownloadNamePrompt.value = null
        startImageDownload(
            url = prompt.url,
            referer = prompt.referer,
            convertToJpeg = prompt.convertToJpeg,
            fileName = fileName,
        )
    }

    private fun openImageDownloadNamePrompt(url: String, referer: String?, convertToJpeg: Boolean) {
        val suggested = ImageUrls.suggestFileName(url, forceJpeg = convertToJpeg)
        if (!uiState.value.videoDownloadCustomNameEnabled) {
            startImageDownload(url, referer, convertToJpeg, suggested)
            return
        }
        imageDownloadNamePrompt.value = ImageDownloadNamePrompt(
            url = url,
            referer = referer,
            convertToJpeg = convertToJpeg,
            suggestedName = suggested,
        )
    }

    private fun startImageDownload(
        url: String,
        referer: String?,
        convertToJpeg: Boolean,
        fileName: String,
    ) {
        downloadHelper.downloadImage(
            url = url,
            referer = referer,
            userAgent = null,
            convertToJpeg = convertToJpeg,
            fileName = fileName,
        ) { success, message ->
            if (success) {
                onDownloadEnqueued(message)
            } else {
                notifyBrief(message)
            }
        }
    }

    fun renameDownload(item: DownloadListItem, newFileName: String) {
        viewModelScope.launch {
            val error = downloadHelper.renameCompletedDownload(item.id, newFileName)
            if (error != null) {
                notifyBrief(error)
            } else {
                notifyBrief("已重命名")
            }
        }
    }

    fun setHomePageMode(mode: String) {
        viewModelScope.launch {
            userPreferences.setHomePageMode(mode)
            applyHomeToSinglePlaceholderTab()
        }
    }

    private suspend fun applyHomeToSinglePlaceholderTab() {
        val mode = userPreferences.homePageMode.first()
        val custom = userPreferences.customHomeUrl.first()
        val homeUrl = HomePageModes.resolveUrl(mode, custom)
        if (tabsFlow.value.size != 1) return
        val tab = tabsFlow.value.first()
        if (!tab.url.isPlaceholderHome()) return
        tabsFlow.value = listOf(tab.copy(url = homeUrl, title = ""))
        if (tab.id == activeId.value) omnibox.value = homeUrl.omniboxDisplayUrl()
        persistTabs()
    }

    fun setCustomHomeUrl(url: String) {
        viewModelScope.launch { userPreferences.setCustomHomeUrl(url) }
    }

    fun commitCustomHomeUrl(url: String) {
        viewModelScope.launch {
            userPreferences.setCustomHomeUrl(url.trim())
            applyHomeToSinglePlaceholderTab()
        }
    }

    fun commitCustomSearchTemplate(template: String) {
        viewModelScope.launch { userPreferences.setCustomSearchTemplate(template.trim()) }
    }

    fun openConfiguredHome() {
        requestOmniboxDismissFocus()
        val prefs = uiState.value
        val url = HomePageModes.resolveUrl(prefs.homePageMode, prefs.customHomeUrl)
        requestWebViewLoad(url) {
            it.copy(
                title = "",
                videoBarDismissed = false,
            )
        }
        omnibox.value = url.omniboxDisplayUrl()
        persistTabs()
    }

    val bookmarks = bookmarkDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val welcomeBookmarks = combine(
        bookmarkDao.observeAll(),
        userPreferences.hideWelcomeBookmarkTiles,
        userPreferences.welcomeHiddenBookmarkIds,
    ) { all, hideAll, hiddenIds ->
        if (hideAll) {
            emptyList()
        } else {
            all.filter { bookmark -> bookmark.id.toString() !in hiddenIds }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history = historyDao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun openUrl(url: String) {
        openUrl(url, returnOverlayOnWebBack = null)
    }

    fun openUrlFromBookmarks(url: String) {
        openUrl(url, returnOverlayOnWebBack = ReturnOverlayOnWebBack.Bookmarks)
    }

    fun openUrlFromHistory(url: String) {
        openUrl(url, returnOverlayOnWebBack = ReturnOverlayOnWebBack.History)
    }

    private fun openUrl(url: String, returnOverlayOnWebBack: ReturnOverlayOnWebBack?) {
        this.returnOverlayOnWebBack.value = returnOverlayOnWebBack
        omnibox.value = url
        navigateFromOmnibox(clearReturnOverlay = false)
        overlay.value = Overlay.None
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyDao.clearAll()
            notifyBrief("已清空浏览历史")
        }
    }

    fun renameBookmark(id: Long, title: String) {
        val trimmed = title.trim()
        if (trimmed.isBlank()) {
            notifyBrief("名称不能为空")
            return
        }
        viewModelScope.launch {
            val existing = bookmarkDao.getById(id) ?: return@launch
            bookmarkDao.insert(existing.copy(title = trimmed))
            notifyBrief("已重命名")
        }
    }

    fun deleteBookmark(id: Long) {
        deleteBookmarks(setOf(id))
    }

    fun deleteBookmarks(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            bookmarkDao.deleteByIds(ids.toList())
            ids.forEach { userPreferences.removeWelcomeHiddenBookmark(it) }
            notifyBrief("已删除 ${ids.size} 条书签")
        }
    }

    fun importBookmarksFromHtml(html: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val parsed = BookmarkHtmlImport.parse(html)
            if (parsed.isEmpty()) {
                notifyBrief("未识别到可导入的书签")
                return@launch
            }
            val existingUrls = bookmarkDao.observeAll().first().map { it.url }.toSet()
            val toInsert = parsed
                .filter { it.url !in existingUrls }
                .map { BookmarkEntity(url = it.url, title = it.title) }
            if (toInsert.isEmpty()) {
                notifyBrief("书签均已存在，未新增")
                return@launch
            }
            bookmarkDao.insertAll(toInsert)
            val skipped = parsed.size - toInsert.size
            val suffix = if (skipped > 0) "（跳过重复 $skipped 条）" else ""
            notifyBrief("已导入 ${toInsert.size} 条书签$suffix")
        }
    }

    fun exportBookmarksToDownloadDir() {
        viewModelScope.launch {
            val bookmarks = bookmarkDao.observeAll().first()
            if (bookmarks.isEmpty()) {
                notifyBrief("暂无书签可导出")
                return@launch
            }
            syncBookmarksToDownloadDir(BookmarkSyncRecord.TRIGGER_MANUAL, bookmarks)
        }
    }

    fun setBookmarkAutoSyncToDownload(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setBookmarkAutoSyncToDownload(enabled)
            if (enabled) {
                val bookmarks = bookmarkDao.observeAll().first()
                if (bookmarks.isNotEmpty()) {
                    syncBookmarksToDownloadDir(BookmarkSyncRecord.TRIGGER_AUTO, bookmarks)
                }
            }
            notifyBrief(if (enabled) "已开启书签自动同步" else "已关闭书签自动同步")
        }
    }

    fun showBookmarkSyncRecords() {
        bookmarkSubpage.value = BookmarkSubpage.SyncRecords
    }

    fun showBookmarkFolderFiles() {
        refreshBookmarkFolderFiles()
        bookmarkSubpage.value = BookmarkSubpage.FolderFiles
    }

    fun dismissBookmarkSubpage() {
        bookmarkSubpage.value = BookmarkSubpage.None
    }

    fun refreshBookmarkFolderFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val location = userPreferences.downloadStorageLocation.first()
            bookmarkFolderFiles.value = BookmarkDownloadFolder.listFiles(appContext, location).map { file ->
                BookmarkFolderFileUi(
                    name = file.name,
                    sizeLabel = formatBookmarkFileSize(file.length()),
                    modifiedAt = file.lastModified(),
                )
            }
        }
    }

    fun deleteBookmarkFolderFile(fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val location = userPreferences.downloadStorageLocation.first()
            val ok = BookmarkDownloadFolder.deleteFile(appContext, location, fileName)
            refreshBookmarkFolderFiles()
            notifyBrief(if (ok) "已删除 $fileName" else "删除失败")
        }
    }

    fun importBookmarkFromDownloadFile(fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val location = userPreferences.downloadStorageLocation.first()
            val html = BookmarkDownloadFolder.readText(appContext, location, fileName)
            if (html.isNullOrBlank()) {
                notifyBrief("无法读取文件")
                return@launch
            }
            withContext(Dispatchers.Main) {
                importBookmarksFromHtml(html)
            }
        }
    }

    fun clearBookmarkSyncHistory() {
        viewModelScope.launch {
            userPreferences.clearBookmarkSyncHistory()
            notifyBrief("已清空同步记录")
        }
    }

    private fun bookmarkSyncFingerprint(bookmarks: List<BookmarkEntity>): String =
        bookmarks.joinToString("\n") { "${it.id}|${it.url}|${it.title}" }

    private suspend fun syncBookmarksToDownloadDir(trigger: String, bookmarks: List<BookmarkEntity>) {
        bookmarkSyncMutex.withLock {
            if (trigger == BookmarkSyncRecord.TRIGGER_AUTO) {
                val fp = bookmarkSyncFingerprint(bookmarks)
                if (fp == lastAutoSyncFingerprint) return@withLock
            }
            withContext(Dispatchers.IO) {
                val location = userPreferences.downloadStorageLocation.first()
                val html = BookmarkHtmlExport.toNetscapeHtml(bookmarks)
                val written = runCatching {
                    if (trigger == BookmarkSyncRecord.TRIGGER_AUTO) {
                        BookmarkDownloadFolder.writeAutoSyncFile(appContext, location, html)
                    } else {
                        BookmarkDownloadFolder.writeManualExport(appContext, location, html)
                    }
                }
                val now = System.currentTimeMillis()
                written.fold(
                    onSuccess = { file ->
                        if (trigger == BookmarkSyncRecord.TRIGGER_AUTO) {
                            lastAutoSyncFingerprint = bookmarkSyncFingerprint(bookmarks)
                            userPreferences.appendBookmarkSyncRecord(
                                BookmarkSyncRecord(
                                    atMillis = now,
                                    trigger = trigger,
                                    fileName = file.name,
                                    bookmarkCount = bookmarks.size,
                                    success = true,
                                    detail = "",
                                ),
                            )
                        } else {
                            notifyBrief(
                                "已导出到「${DownloadStorageLocation.displayLabel(location)}」/" +
                                    "${BookmarkDownloadFolder.FOLDER_NAME}/${file.name}",
                            )
                        }
                    },
                    onFailure = { err ->
                        if (trigger == BookmarkSyncRecord.TRIGGER_AUTO) {
                            userPreferences.appendBookmarkSyncRecord(
                                BookmarkSyncRecord(
                                    atMillis = now,
                                    trigger = trigger,
                                    fileName = "",
                                    bookmarkCount = bookmarks.size,
                                    success = false,
                                    detail = err.message ?: "写入失败",
                                ),
                            )
                        } else {
                            notifyBrief("导出失败")
                        }
                    },
                )
            }
        }
    }

    private fun formatBookmarkFileSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun hideWelcomeBookmark(id: Long) {
        viewModelScope.launch {
            userPreferences.hideWelcomeBookmark(id)
            notifyBrief("已从欢迎页隐藏")
        }
    }

    fun setHideWelcomeBookmarkTiles(hide: Boolean) {
        viewModelScope.launch { userPreferences.setHideWelcomeBookmarkTiles(hide) }
    }

    fun openWelcomeHome() {
        openConfiguredHome()
    }

    fun reloadActiveTab() {
        val url = uiState.value.activeTab?.url ?: BrowserTab.BLANK_TAB
        requestWebViewLoad(url)
        persistTabs()
    }

    private fun persistTabs() {
        viewModelScope.launch {
            val entities = tabsFlow.value.mapIndexed { index, tab ->
                TabEntity(id = tab.id, position = index, url = tab.url, title = tab.title)
            }
            tabDao.upsertAll(entities)
        }
    }

    private fun normalizeUrl(input: String, engineId: String, customTemplate: String): String {
        val trimmed = input.trim()
        if (trimmed.startsWith("vivi://")) return trimmed
        if (trimmed.contains(".") && !trimmed.contains(" ")) {
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
            return "https://$trimmed"
        }
        return SearchEngines.resolve(engineId, customTemplate).searchUrlFor(trimmed)
    }
}