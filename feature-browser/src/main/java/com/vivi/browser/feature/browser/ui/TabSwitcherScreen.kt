package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vivi.browser.design.ViviHomeWordmark
import com.vivi.browser.design.ViviRadius
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.feature.browser.BrowserViewModel
import com.vivi.browser.web.BrowserTab
import com.vivi.browser.web.isViviWelcomeUrl

/** 竖屏预览：高宽比 16:9 → Compose 的 width/height = 9:16 */
private const val TAB_PREVIEW_ASPECT = 9f / 16f

private fun BrowserTab.isBlankTabPage(): Boolean =
    url.isBlank() || url == "about:blank"

private fun BrowserTab.switcherCardTitle(): String = when {
    url.isViviWelcomeUrl() -> "欢迎页"
    isBlankTabPage() -> "空白页"
    title.isNotBlank() && title != "about:blank" -> title
    else -> url
}

@Composable
fun TabSwitcherScreen(
    tabs: List<BrowserTab>,
    activeTabId: String,
    viewModel: BrowserViewModel,
) {
    val snapshotRevision by TabSnapshotStore.revision.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        tabs.forEach { tab ->
            if (tab.url.isViviWelcomeUrl() || tab.isBlankTabPage()) {
                TabSnapshotStore.remove(tab.id)
            }
        }
        viewModel.captureActiveTabSnapshot()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ViviSpacing.xs, vertical = ViviSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { viewModel.closeAllTabs() }) {
                Text("关闭全部")
            }
            Box(modifier = Modifier.weight(1f))
            IconButton(onClick = { viewModel.newTab() }) {
                Icon(Icons.Default.Add, contentDescription = "新建标签页")
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(ViviSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(ViviSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(ViviSpacing.sm),
        ) {
            items(tabs, key = { it.id }) { tab ->
                TabSwitcherCard(
                    tab = tab,
                    selected = tab.id == activeTabId,
                    canClose = tabs.size > 1,
                    snapshotRevision = snapshotRevision,
                    onSelect = { viewModel.setActiveTab(tab.id) },
                    onClose = { viewModel.closeTab(tab.id) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabSwitcherCard(
    tab: BrowserTab,
    selected: Boolean,
    canClose: Boolean,
    snapshotRevision: Int,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val title = tab.switcherCardTitle()
    val whiteTabCard = tab.url.isViviWelcomeUrl() || tab.isBlankTabPage()
    val snapshot = remember(tab.id, snapshotRevision) {
        TabSnapshotStore.get(tab.id)
    }
    val showSnapshot = snapshot != null && !whiteTabCard

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = ViviRadius.card,
        colors = CardDefaults.cardColors(
            containerColor = when {
                whiteTabCard -> Color.White
                selected -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
        ),
        border = if (selected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(TAB_PREVIEW_ASPECT)
                    .clip(RoundedCornerShape(topStart = ViviRadius.md, topEnd = ViviRadius.md)),
            ) {
                when {
                    tab.url.isViviWelcomeUrl() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            ViviHomeWordmark(modifier = Modifier.scale(0.36f))
                        }
                    }
                    showSnapshot -> {
                        Image(
                            bitmap = snapshot!!,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    tab.isBlankTabPage() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White),
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = title.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (canClose) {
                    Surface(
                        onClick = onClose,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(28.dp),
                        shape = ViviRadius.chip,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "关闭标签",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    horizontal = ViviSpacing.sm,
                    vertical = ViviSpacing.xs,
                ),
            )
        }
    }
}