package com.vivi.browser.player

import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.media3.ui.R as Media3UiR

import com.vivi.browser.download.DownloadUrlButtonUi

typealias PlayerDownloadButtonUi = DownloadUrlButtonUi

/** 右侧列表等与 Exo 底栏视觉接近的叠层图标尺寸 */
private val PlayerSideChromeIconSize = 26.dp

private val PlayerFullscreenIconSize = 30.dp

@OptIn(ExperimentalFoundationApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun NativePlayerScreen(
    videoUrl: String,
    playlist: List<PlayerVideoItem>,
    referer: String?,
    cookieHeader: String?,
    playbackCacheEnabled: Boolean = true,
    /** 被下载页等全屏页覆盖：暂停播放并让出横屏/沉浸状态 */
    suspended: Boolean = false,
    onDismiss: () -> Unit,
    onSelectVideo: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onPrevious: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onNext: () -> Unit,
    onDownloadVideo: (String) -> Unit,
    onOpenDownloads: (String) -> Unit = {},
    downloadButtonUi: (String) -> PlayerDownloadButtonUi = { PlayerDownloadButtonUi() },
    playbackSettings: PlayerPlaybackSettings = PlayerPlaybackSettings(
        longPressSpeed = 2f,
        seekRangeFraction = 0.10f,
    ),
    onPlaybackSettingsChange: (PlayerPlaybackSettings) -> Unit = {},
) {
    val context = LocalContext.current
    val items = playlist.ifEmpty { listOf(PlayerVideoItem(videoUrl)) }
    val currentIndex = playlistIndex(items, videoUrl)
    val hasMultiple = items.size > 1
    var showPlaylist by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(false) }
    var landscapePlayback by rememberSaveable { mutableStateOf(false) }
    var orientationLocked by remember { mutableStateOf(false) }
    var lockChromeVisible by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var gestureHud by remember { mutableStateOf<PlayerGestureHud?>(null) }
    var playlistInfoItem by remember { mutableStateOf<PlayerVideoItem?>(null) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val clipboard = LocalClipboardManager.current
    val layoutDirection = LocalLayoutDirection.current
    val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
    val landscapeSymmetricHorizontalPadding = if (isLandscape) {
        maxOf(
            cutoutPadding.calculateLeftPadding(layoutDirection),
            cutoutPadding.calculateRightPadding(layoutDirection),
        )
    } else {
        0.dp
    }
    LaunchedEffect(controlsVisible, orientationLocked) {
        if (!controlsVisible || orientationLocked) showPlaylist = false
    }
    LaunchedEffect(orientationLocked, lockChromeVisible) {
        if (orientationLocked && lockChromeVisible) {
            delay(2_000)
            lockChromeVisible = false
        }
    }
    LaunchedEffect(showSpeedMenu, showPlaylist) {
        if (!orientationLocked && (showSpeedMenu || showPlaylist)) {
            playerViewRef?.showController()
        }
    }

    val onDismissUpdated = rememberUpdatedState(onDismiss)
    val exitLandscapeOrDismiss: () -> Unit = {
        if (landscapePlayback || isLandscape) {
            landscapePlayback = false
        } else {
            onDismissUpdated.value()
        }
    }

    BackHandler(onBack = exitLandscapeOrDismiss)

    if (!suspended) {
        VideoPlaybackOrientationEffect(landscapePlayback, orientationLocked)
        VideoPlaybackImmersiveEffect()
    }

    val isRemoteMedia = videoUrl.startsWith("http://") || videoUrl.startsWith("https://")
    val effectivePlaybackCache = playbackCacheEnabled && isRemoteMedia

    // 重组时 cookieHeader 可能随网页 Cookie 变化；若据此重建播放器，新实例不会装载媒体而黑屏
    val player = remember {
        val dataSourceFactory = VideoPlaybackCache.playbackDataSourceFactory(
            context = context,
            referer = referer,
            cookieHeader = cookieHeader,
            cacheEnabled = effectivePlaybackCache,
        )
        val sourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(dataSourceFactory)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                20_000,
                120_000,
                2_000,
                4_000,
            )
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(sourceFactory)
            .setLoadControl(loadControl)
            .build()
    }

    LaunchedEffect(videoUrl, referer, cookieHeader, effectivePlaybackCache) {
        if (videoUrl.startsWith("http")) {
            VideoPlaybackCache.prefetchFull(
                context,
                videoUrl,
                referer,
                cookieHeader,
                effectivePlaybackCache,
            )
        }
    }
    LaunchedEffect(items, referer, cookieHeader, effectivePlaybackCache) {
        items.forEach { entry ->
            if (entry.url.startsWith("http") && entry.url != videoUrl) {
                VideoPlaybackCache.prefetchFull(
                    context,
                    entry.url,
                    referer,
                    cookieHeader,
                    effectivePlaybackCache,
                )
            }
        }
    }

    DisposableEffect(player, items, onSelectVideo) {
        fun publishCurrentItemSelection() {
            if (items.size <= 1) return
            val index = player.currentMediaItemIndex
            if (index !in items.indices) return
            onSelectVideo(items[index].url)
        }

        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                publishCurrentItemSelection()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(items) {
        if (items.size > 1) {
            val mediaItems = items.map { entry ->
                MediaItem.Builder()
                    .setUri(entry.url)
                    .setMimeType(guessMime(entry.url) ?: MimeTypes.VIDEO_MP4)
                    .build()
            }
            val start = playlistIndex(items, videoUrl)
            player.setMediaItems(mediaItems, start, 0L)
            player.prepare()
            player.playWhenReady = true
        }
    }

    LaunchedEffect(videoUrl) {
        if (items.size <= 1) {
            val item = MediaItem.Builder()
                .setUri(videoUrl)
                .setMimeType(guessMime(videoUrl) ?: MimeTypes.VIDEO_MP4)
                .build()
            player.setMediaItem(item)
            player.prepare()
            player.playWhenReady = true
            return@LaunchedEffect
        }
        val index = playlistIndex(items, videoUrl)
        if (player.mediaItemCount == items.size && player.currentMediaItemIndex != index) {
            player.seekTo(index, 0L)
            player.playWhenReady = true
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    var resumeAfterSuspend by remember { mutableStateOf(false) }
    LaunchedEffect(suspended) {
        if (suspended) {
            resumeAfterSuspend = player.playWhenReady
            player.pause()
        } else if (resumeAfterSuspend) {
            resumeAfterSuspend = false
            player.play()
        }
    }

    val composeChromeVisible = !orientationLocked && controlsVisible
    val lockButtonVisible = (!orientationLocked && composeChromeVisible) ||
        (orientationLocked && lockChromeVisible)
    val fullscreenButtonVisible = composeChromeVisible && !isLandscape
    val density = LocalDensity.current
    val defaultChromeHorizontalInset =
        dimensionResource(Media3UiR.dimen.exo_small_icon_horizontal_margin)
    var chromeHorizontalInset by remember { mutableStateOf(defaultChromeHorizontalInset) }
    val cutoutChromePadding = if (isLandscape) {
        Modifier
    } else {
        Modifier.windowInsetsPadding(WindowInsets.displayCutout)
    }
    fun syncChromeHorizontalInset(playerView: PlayerView) {
        // 控制条未完成布局时量到的是「设置」等非最右按钮，inset 偏大，叠层会先靠左再跳到右侧
        playerView.post {
            playerView.post {
                val insetPx = playerView.measureBottomChromeEndInsetPx() ?: return@post
                val measured = with(density) { insetPx.toDp() }
                if (measured != chromeHorizontalInset) {
                    chromeHorizontalInset = measured
                }
            }
        }
    }
    fun keepPlayerChromeVisible() {
        if (!orientationLocked) {
            playerViewRef?.showController()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = landscapeSymmetricHorizontalPadding),
    ) {
        AndroidView(
            factory = { ctx ->
                (
                    LayoutInflater.from(ctx).inflate(
                        R.layout.vivi_player_view,
                        null,
                    ) as PlayerView
                    ).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    this.player = player
                    useController = true
                    controllerAutoShow = false
                    controllerHideOnTouch = false
                    controllerShowTimeoutMs = 0
                    setShowFastForwardButton(true)
                    setShowRewindButton(true)
                    applyPlayerViewChromeTweaks()
                    hideController()
                }
            },
            update = { playerView ->
                playerViewRef = playerView
                playerView.player = player
                playerView.applyPlayerViewChromeTweaks()
                syncChromeHorizontalInset(playerView)
                if (orientationLocked) {
                    playerView.hideController()
                }
                playerView.setControllerVisibilityListener(
                    PlayerView.ControllerVisibilityListener { visibility ->
                        if (visibility == View.VISIBLE) {
                            playerView.applyPlayerViewChromeTweaks()
                            syncChromeHorizontalInset(playerView)
                        }
                        controlsVisible = !orientationLocked && visibility == View.VISIBLE
                    },
                )
            },
            modifier = Modifier.fillMaxSize(),
        )

        val currentPlayUrl = items[currentIndex.coerceIn(0, items.lastIndex)].url

        PlayerGestureOverlay(
            player = player,
            playerView = playerViewRef,
            orientationLocked = orientationLocked,
            longPressSpeed = playbackSettings.longPressSpeed,
            seekRangeFraction = playbackSettings.seekRangeFraction,
            excludeBottomControls = 96.dp,
            onTapWhenUnlocked = {
                val pv = playerViewRef ?: return@PlayerGestureOverlay
                if (controlsVisible) {
                    pv.hideController()
                } else {
                    pv.showController()
                }
            },
            onTapWhenLocked = { lockChromeVisible = !lockChromeVisible },
            onDoubleTap = {
                if (player.isPlaying) {
                    player.pause()
                } else {
                    player.play()
                }
            },
            onHudChange = { gestureHud = it },
            modifier = Modifier.fillMaxSize(),
        )

        PlayerPausedCenterIndicator(
            player = player,
            visible = !suspended,
            onPlay = { player.play() },
            modifier = Modifier.align(Alignment.Center),
        )

        PlayerGestureHudBanner(
            hud = gestureHud,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 52.dp),
        )

        AnimatedVisibility(
            visible = lockButtonVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = chromeHorizontalInset),
        ) {
            IconButton(
                onClick = {
                    if (orientationLocked) {
                        orientationLocked = false
                        lockChromeVisible = false
                    } else {
                        orientationLocked = true
                        lockChromeVisible = false
                        showSpeedMenu = false
                        playerViewRef?.hideController()
                        controlsVisible = false
                    }
                },
            ) {
                Icon(
                    imageVector = if (orientationLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = if (orientationLocked) "解锁方向" else "锁定方向",
                    tint = Color.White,
                )
            }
        }

        AnimatedVisibility(
            visible = composeChromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Row(
                modifier = cutoutChromePadding
                    .padding(start = chromeHorizontalInset, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = exitLandscapeOrDismiss) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White,
                    )
                }
                if (hasMultiple) {
                    Text(
                        text = "${currentIndex + 1}/${items.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = composeChromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .then(cutoutChromePadding)
                .padding(end = chromeHorizontalInset, top = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerDownloadIconButton(
                    ui = downloadButtonUi(items[currentIndex.coerceIn(0, items.lastIndex)].url),
                    videoUrl = items[currentIndex.coerceIn(0, items.lastIndex)].url,
                    onDownload = {
                        keepPlayerChromeVisible()
                        val index = currentIndex.coerceIn(0, items.lastIndex)
                        onDownloadVideo(items[index].url)
                    },
                    onOpenDownloads = onOpenDownloads,
                    tint = Color.White,
                )
                IconButton(onClick = {
                    keepPlayerChromeVisible()
                    shareVideoLinkToWeChat(context, currentPlayUrl)
                }) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = "分享到微信",
                        tint = Color.White,
                    )
                }
                IconButton(onClick = {
                    keepPlayerChromeVisible()
                    showSpeedMenu = true
                }) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "长按倍速设置",
                        tint = Color.White,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = composeChromeVisible && hasMultiple,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = chromeHorizontalInset),
        ) {
            IconButton(onClick = {
                keepPlayerChromeVisible()
                showPlaylist = !showPlaylist
            }) {
                Icon(
                    Icons.Default.Menu,
                    contentDescription = "视频列表",
                    modifier = Modifier.size(PlayerSideChromeIconSize),
                    tint = if (showPlaylist) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = fullscreenButtonVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = chromeHorizontalInset, bottom = 72.dp),
        ) {
            IconButton(
                onClick = {
                    landscapePlayback = true
                    keepPlayerChromeVisible()
                },
            ) {
                Icon(
                    Icons.Default.Fullscreen,
                    contentDescription = "横屏全屏",
                    modifier = Modifier.size(PlayerFullscreenIconSize),
                    tint = Color.White,
                )
            }
        }

        AnimatedVisibility(
            visible = showPlaylist && composeChromeVisible && hasMultiple,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.Black.copy(alpha = 0.92f),
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "选择视频",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp),
                        )
                        TextButton(onClick = { showPlaylist = false }) {
                            Text("收起", color = Color.White)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                    ) {
                        itemsIndexed(items) { index, item ->
                            val selected = index == currentIndex
                            val selectAndPlay = {
                                onSelectVideo(item.url)
                                showPlaylist = false
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = selectAndPlay,
                                        onLongClick = { playlistInfoItem = item },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = selectAndPlay,
                                )
                                PlayerVideoThumbnail(
                                    videoUrl = item.url,
                                    posterUrl = item.posterUrl,
                                    localFilePath = item.localFilePath,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                )
                                Text(
                                    playerVideoLabel(item.url),
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                PlayerDownloadIconButton(
                                    ui = downloadButtonUi(item.url),
                                    videoUrl = item.url,
                                    onDownload = { onDownloadVideo(item.url) },
                                    onOpenDownloads = onOpenDownloads,
                                    tint = Color.White,
                                    buttonSize = 36.dp,
                                    iconSize = 20.dp,
                                )
                                IconButton(
                                    onClick = selectAndPlay,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "播放",
                                        modifier = Modifier.size(22.dp),
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showSpeedMenu) {
            PlayerPlaybackSettingsDialog(
                settings = playbackSettings,
                onDismiss = {
                    showSpeedMenu = false
                    keepPlayerChromeVisible()
                },
                onConfirm = { settings ->
                    onPlaybackSettingsChange(settings)
                    showSpeedMenu = false
                    keepPlayerChromeVisible()
                },
            )
        }

        playlistInfoItem?.let { info ->
            VideoInfoDialog(
                videoUrl = info.url,
                posterUrl = info.posterUrl,
                referer = referer,
                onDismiss = { playlistInfoItem = null },
                onCopyUrl = {
                    clipboard.setText(AnnotatedString(info.url))
                    playlistInfoItem = null
                },
            )
        }
    }
}

@Composable
private fun PlayerDownloadIconButton(
    ui: PlayerDownloadButtonUi,
    videoUrl: String,
    onDownload: () -> Unit,
    onOpenDownloads: (String) -> Unit,
    tint: Color,
    buttonSize: androidx.compose.ui.unit.Dp = 48.dp,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
) {
    val openDownloads = ui.completed || ui.progressLabel != null
    IconButton(
        onClick = if (openDownloads) {
            { onOpenDownloads(videoUrl) }
        } else {
            onDownload
        },
        modifier = Modifier.size(buttonSize),
    ) {
        when {
            ui.completed -> {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "查看下载",
                    modifier = Modifier.size(iconSize),
                    tint = tint,
                )
            }
            else -> {
                val label = ui.progressLabel
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                    )
                } else {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = "下载",
                        modifier = Modifier.size(iconSize),
                        tint = tint,
                    )
                }
            }
        }
    }
}

private fun guessMime(url: String): String? = guessVideoMimeLabel(url)