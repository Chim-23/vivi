package com.vivi.browser.player

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

data class PlayerDownloadButtonUi(
    val progressLabel: String? = null,
    val completed: Boolean = false,
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun NativePlayerScreen(
    videoUrl: String,
    playlist: List<PlayerVideoItem>,
    referer: String?,
    cookieHeader: String?,
    playbackCacheEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onSelectVideo: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onPrevious: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onNext: () -> Unit,
    onDownloadVideo: (String) -> Unit,
    onOpenDownloads: (String) -> Unit = {},
    downloadButtonUi: (String) -> PlayerDownloadButtonUi = { PlayerDownloadButtonUi() },
) {
    val context = LocalContext.current
    val items = playlist.ifEmpty { listOf(PlayerVideoItem(videoUrl)) }
    val currentIndex = playlistIndex(items, videoUrl)
    val hasMultiple = items.size > 1
    var showPlaylist by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) showPlaylist = false
    }

    VideoPlaybackOrientationEffect()
    VideoPlaybackImmersiveEffect()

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

    val chromeVisible = controlsVisible

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    this.player = player
                    useController = true
                    controllerAutoShow = false
                    controllerHideOnTouch = true
                    controllerShowTimeoutMs = 5_000
                    setShowFastForwardButton(true)
                    setShowRewindButton(true)
                    hideController()
                }
            },
            update = { playerView ->
                playerView.player = player
                playerView.setControllerVisibilityListener(
                    PlayerView.ControllerVisibilityListener { visibility ->
                        controlsVisible = visibility == View.VISIBLE
                    },
                )
            },
            modifier = Modifier.fillMaxSize(),
        )

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Row(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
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
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(end = if (hasMultiple) 52.dp else 8.dp, top = 8.dp),
        ) {
            PlayerDownloadIconButton(
                ui = downloadButtonUi(items[currentIndex.coerceIn(0, items.lastIndex)].url),
                videoUrl = items[currentIndex.coerceIn(0, items.lastIndex)].url,
                onDownload = {
                    val index = currentIndex.coerceIn(0, items.lastIndex)
                    onDownloadVideo(items[index].url)
                },
                onOpenDownloads = onOpenDownloads,
                tint = Color.White,
            )
        }

        AnimatedVisibility(
            visible = chromeVisible && hasMultiple,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(8.dp),
        ) {
            IconButton(onClick = { showPlaylist = !showPlaylist }) {
                Icon(
                    Icons.Default.PlaylistPlay,
                    contentDescription = "视频列表",
                    tint = if (showPlaylist) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = showPlaylist && chromeVisible && hasMultiple,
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
                                    .clickable(onClick = selectAndPlay)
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
            ui.progressLabel != null -> {
                Text(
                    text = ui.progressLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                )
            }
            else -> {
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

private fun guessMime(url: String): String? {
    val label = playerVideoLabel(url).lowercase()
    return when {
        url.contains(".m3u8", ignoreCase = true) || label.endsWith(".m3u8") ->
            MimeTypes.APPLICATION_M3U8
        url.contains(".mpd", ignoreCase = true) || label.endsWith(".mpd") ->
            MimeTypes.APPLICATION_MPD
        url.contains(".mp4", ignoreCase = true) || label.endsWith(".mp4") ->
            MimeTypes.VIDEO_MP4
        url.contains(".webm", ignoreCase = true) || label.endsWith(".webm") ->
            MimeTypes.VIDEO_WEBM
        url.contains(".mkv", ignoreCase = true) || label.endsWith(".mkv") ->
            "video/x-matroska"
        url.startsWith("content:") || url.startsWith("file:") ->
            mimeFromFileName(label)
        else -> null
    }
}

private fun mimeFromFileName(lowerName: String): String = when {
    lowerName.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
    lowerName.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
    lowerName.endsWith(".mkv") -> "video/x-matroska"
    else -> MimeTypes.VIDEO_MP4
}

private fun playerVideoLabel(url: String): String {
    if (url.startsWith("content:")) {
        val seg = android.net.Uri.parse(url).lastPathSegment
        if (!seg.isNullOrBlank()) {
            return java.net.URLDecoder.decode(seg, Charsets.UTF_8.name())
        }
    }
    if (url.startsWith("file:")) {
        return runCatching { java.io.File(java.net.URI(url)).name }.getOrElse { url }
    }
    val path = runCatching { java.net.URI(url).path }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: url.substringAfter("://").substringAfter('/')
    val segment = path.substringAfterLast('/').takeIf { it.isNotBlank() } ?: url
    return java.net.URLDecoder.decode(segment, Charsets.UTF_8.name())
}