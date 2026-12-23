package com.vivi.browser.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Stable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridView
import com.vivi.browser.download.DownloadUrlButtonUi
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.vivi.browser.design.ViviSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun ImageGalleryScreen(
    gallery: ImageGalleryState,
    onBack: () -> Unit,
    onDownloadImage: (String) -> Unit,
    onOpenDownloads: (String) -> Unit = {},
    downloadButtonUi: (String) -> DownloadUrlButtonUi = { DownloadUrlButtonUi() },
    onIgnoreImage: (GalleryImage, pageIndex: Int, rulesToAdd: Set<String>) -> Unit,
) {
    val images = gallery.images
    val pagerState = rememberPagerState(
        initialPage = gallery.initialIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0)),
        pageCount = { images.size },
    )
    var showGridSheet by remember { mutableStateOf(false) }
    val gridSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val zoomStates = remember(images) { List(images.size) { GalleryZoomState() } }
    val currentZoom = zoomStates.getOrNull(pagerState.currentPage)
    val zoomed = (currentZoom?.scale ?: 1f) > 1.01f

    val currentImage = images.getOrElse(pagerState.currentPage) { images.first() }
    var contextMenuExpanded by remember { mutableStateOf(false) }
    var infoImage by remember { mutableStateOf<GalleryImage?>(null) }
    var ignoreImage by remember { mutableStateOf<GalleryImage?>(null) }
    var loadErrorsByUrl by remember(images) { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(gallery.initialIndex, gallery.images.size) {
        val target = gallery.initialIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0))
        if (pagerState.currentPage != target || pagerState.currentPage >= images.size) {
            pagerState.scrollToPage(target)
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .wrapContentSize(),
        ) {
            GalleryImageContextMenu(
                expanded = contextMenuExpanded,
                allowDownload = gallery.allowDownload,
                imageUrl = currentImage.url,
                onDismiss = { contextMenuExpanded = false },
                onSaveImage = { onDownloadImage(currentImage.url) },
                onShowInfo = { infoImage = currentImage },
                onIgnore = { ignoreImage = currentImage },
            )
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !zoomed,
            beyondBoundsPageCount = 1,
        ) { page ->
            GalleryZoomPage(
                image = images[page],
                gallery = gallery,
                zoom = zoomStates[page],
                onTapClose = onBack,
                onLoadError = { message ->
                    loadErrorsByUrl = loadErrorsByUrl + (images[page].url to message)
                },
                onShowInfo = { infoImage = images[page] },
                onLongPress = {
                    if (page == pagerState.currentPage) {
                        contextMenuExpanded = true
                    }
                },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = ViviSpacing.xs, vertical = ViviSpacing.sm)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = Color.White,
                )
            }
            Text(
                text = "${pagerState.currentPage + 1} / ${images.size}",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = ViviSpacing.sm),
            )
            if (gallery.allowDownload) {
                GalleryDownloadIconButton(
                    ui = downloadButtonUi(currentImage.url),
                    imageUrl = currentImage.url,
                    onDownload = { onDownloadImage(currentImage.url) },
                    onOpenDownloads = onOpenDownloads,
                )
            }
            IconButton(onClick = { showGridSheet = true }) {
                Icon(
                    Icons.Filled.GridView,
                    contentDescription = "图片列表",
                    tint = Color.White,
                )
            }
        }

        if (currentImage.alt.isNotBlank()) {
            Text(
                text = currentImage.alt,
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.md),
            )
        }
    }

    infoImage?.let { image ->
        GalleryImageInfoDialog(
            image = image,
            gallery = gallery,
            loadError = loadErrorsByUrl[image.url],
            onDismiss = { infoImage = null },
        )
    }
    ignoreImage?.let { image ->
        val suggestions = remember(image) { GalleryImageFilter.suggestRules(image) }
        GalleryImageIgnoreDialog(
            image = image,
            suggestions = suggestions,
            onDismiss = { ignoreImage = null },
            onIgnoreWithRules = { rules ->
                ignoreImage = null
                onIgnoreImage(image, pagerState.currentPage, rules)
            },
        )
    }

    LaunchedEffect(pagerState.settledPage) {
        zoomStates.forEachIndexed { index, z ->
            if (index != pagerState.settledPage) z.reset()
        }
    }

    if (showGridSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGridSheet = false },
            sheetState = gridSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Text(
                "全部图片 (${images.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.sm),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = ViviSpacing.md, vertical = ViviSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(ViviSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(ViviSpacing.sm),
            ) {
                itemsIndexed(
                    images,
                    key = { _, img -> GalleryImageExtractor.galleryUrlDedupeKey(img.url) },
                ) { index, image ->
                    val selected = index == pagerState.currentPage
                    val downloaded = downloadButtonUi(image.url).completed
                    val borderMod = if (selected) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                    } else {
                        Modifier
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .then(borderMod)
                            .clickable {
                                // 直接跳页：animateScrollToPage 会逐页滑过并加载中间所有大图，导致卡顿
                                scope.launch {
                                    pagerState.scrollToPage(index)
                                    gridSheetState.hide()
                                }.invokeOnCompletion {
                                    if (!gridSheetState.isVisible) showGridSheet = false
                                }
                            },
                    ) {
                        SubcomposeAsyncImage(
                            imageLoader = GalleryImageLoader.get(LocalContext.current),
                            model = buildGalleryImageRequest(LocalContext.current, image.url, gallery),
                            contentDescription = image.alt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.padding(12.dp))
                                }
                            },
                            error = {
                                val err = (painter.state as? AsyncImagePainter.State.Error)
                                    ?.result?.throwable?.let { it.message ?: it::class.java.simpleName }
                                GalleryImageLoadErrorPanel(
                                    image = image,
                                    gallery = gallery,
                                    loadError = err,
                                    onShowInfo = { infoImage = image },
                                    compact = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            },
                        )
                        if (downloaded) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .padding(2.dp),
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "已下载",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val MIN_PINCH_SCALE = 0.5f
private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

@Stable
private class GalleryZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var bounds: IntSize = IntSize.Zero

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    private fun clampOffset(s: Float, o: Offset): Offset {
        val maxX = max(0f, bounds.width * (s - 1f) / 2f)
        val maxY = max(0f, bounds.height * (s - 1f) / 2f)
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    /** 以双指中心为锚点缩放，保证手指下的像素不漂移。 */
    fun transform(centroid: Offset, pan: Offset, zoomChange: Float) {
        val newScale = (scale * zoomChange).coerceIn(MIN_PINCH_SCALE, MAX_SCALE)
        val actualZoom = newScale / scale
        val c = centroid - Offset(bounds.width / 2f, bounds.height / 2f)
        val newOffset = c - (c - offset) * actualZoom + pan
        scale = newScale
        offset = clampOffset(newScale, newOffset)
    }

    fun pan(delta: Offset) {
        offset = clampOffset(scale, offset + delta)
    }

    fun doubleTapTarget(tap: Offset): Pair<Float, Offset> {
        if (scale > 1.01f) return 1f to Offset.Zero
        val c = tap - Offset(bounds.width / 2f, bounds.height / 2f)
        return DOUBLE_TAP_SCALE to clampOffset(DOUBLE_TAP_SCALE, c * (1f - DOUBLE_TAP_SCALE))
    }

    suspend fun animateTo(targetScale: Float, targetOffset: Offset) {
        val startScale = scale
        val startOffset = offset
        val endOffset = clampOffset(targetScale, targetOffset)
        animate(0f, 1f, animationSpec = tween(220)) { f, _ ->
            scale = startScale + (targetScale - startScale) * f
            offset = startOffset + (endOffset - startOffset) * f
        }
    }
}

@Composable
private fun GalleryZoomPage(
    image: GalleryImage,
    gallery: ImageGalleryState,
    zoom: GalleryZoomState,
    onTapClose: () -> Unit,
    onLoadError: (String) -> Unit,
    onShowInfo: () -> Unit,
    onLongPress: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val imageRequest = buildGalleryImageRequest(LocalContext.current, image.url, gallery)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { zoom.bounds = it }
            .pointerInput(zoom) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var multiTouch = false
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) {
                            multiTouch = true
                            zoom.transform(
                                centroid = event.calculateCentroid(useCurrent = true),
                                pan = event.calculatePan(),
                                zoomChange = event.calculateZoom(),
                            )
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (zoom.scale > 1.01f || multiTouch) {
                            if (zoom.scale > 1.01f) zoom.pan(event.calculatePan())
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (zoom.scale < 1f) {
                        scope.launch { zoom.animateTo(1f, Offset.Zero) }
                    }
                }
            }
            .pointerInput(zoom) {
                detectTapGestures(
                    onTap = { onTapClose() },
                    onLongPress = { onLongPress() },
                    onDoubleTap = { pos ->
                        val (s, o) = zoom.doubleTapTarget(pos)
                        scope.launch { zoom.animateTo(s, o) }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        SubcomposeAsyncImage(
            model = imageRequest,
            imageLoader = GalleryImageLoader.get(LocalContext.current),
            contentDescription = image.alt,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            },
            error = {
                val err = (painter.state as? AsyncImagePainter.State.Error)
                    ?.result?.throwable?.let { it.message ?: it::class.java.simpleName }
                if (err != null) {
                    LaunchedEffect(err) { onLoadError(err) }
                }
                GalleryImageLoadErrorPanel(
                    image = image,
                    gallery = gallery,
                    loadError = err,
                    onShowInfo = onShowInfo,
                    onBackgroundTap = onTapClose,
                    modifier = Modifier.fillMaxSize(),
                )
            },
        )
    }
}
