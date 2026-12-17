package com.vivi.browser.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.vivi.browser.design.ViviSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ImageGalleryScreen(
    gallery: ImageGalleryState,
    onBack: () -> Unit,
    onDownloadImage: (String) -> Unit,
) {
    val images = gallery.images
    val pagerState = rememberPagerState(
        initialPage = gallery.initialIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0)),
        pageCount = { images.size },
    )
    var showGridSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pageScales = remember { mutableStateMapOf<Int, Float>() }

    val currentScale = pageScales[pagerState.currentPage] ?: 1f
    val pagerScrollEnabled = currentScale <= 1.02f

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = pagerScrollEnabled,
        ) { page ->
            GalleryZoomPage(
                image = images[page],
                referer = gallery.sourceUrl,
                pageKey = page,
                currentPage = pagerState.currentPage,
                onScaleChanged = { scale ->
                    pageScales[page] = scale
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
            IconButton(onClick = {
                images.getOrNull(pagerState.currentPage)?.url?.let(onDownloadImage)
            }) {
                Icon(
                    Icons.Filled.Download,
                    contentDescription = "下载图片",
                    tint = Color.White,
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

        val alt = images.getOrNull(pagerState.currentPage)?.alt
        if (!alt.isNullOrBlank()) {
            Text(
                text = alt,
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.md),
            )
        }
    }

    if (showGridSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGridSheet = false },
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
                itemsIndexed(images, key = { idx, img -> "${idx}_${img.url}" }) { index, image ->
                    val selected = index == pagerState.currentPage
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
                                scope.launch {
                                    pagerState.animateScrollToPage(index)
                                    showGridSheet = false
                                }
                            },
                    ) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(image.url)
                                .apply {
                                    if (gallery.sourceUrl.isNotBlank()) {
                                        addHeader("Referer", gallery.sourceUrl)
                                    }
                                }
                                .crossfade(true)
                                .build(),
                            contentDescription = image.alt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.padding(12.dp))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryZoomPage(
    image: GalleryImage,
    referer: String,
    pageKey: Int,
    currentPage: Int,
    onScaleChanged: (Float) -> Unit,
) {
    var scale by remember(pageKey) { mutableFloatStateOf(1f) }
    var offset by remember(pageKey) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(scale) {
        onScaleChanged(scale)
    }

    LaunchedEffect(currentPage) {
        if (currentPage != pageKey) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(image.url)
                .apply {
                    if (referer.isNotBlank()) {
                        addHeader("Referer", referer)
                    }
                }
                .crossfade(true)
                .build(),
            contentDescription = image.alt,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pageKey) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        if (newScale > 1f) {
                            offset += pan
                        } else {
                            offset = Offset.Zero
                        }
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            },
        )
    }
}