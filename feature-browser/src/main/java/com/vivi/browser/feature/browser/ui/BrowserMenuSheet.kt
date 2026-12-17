package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviRadius
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.feature.browser.BrowserUiState
import com.vivi.browser.web.isViviWelcomeUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    state: BrowserUiState,
    onDismiss: () -> Unit,
    onSettings: () -> Unit,
    onBookmarks: () -> Unit,
    onHistory: () -> Unit,
    onDownloads: () -> Unit,
    onNewTab: () -> Unit,
    onAddBookmark: () -> Unit,
    onRefresh: () -> Unit,
    onOpenReader: () -> Unit,
    onOpenHome: () -> Unit,
    onOpenVideoSniff: () -> Unit,
    onOpenImageGallery: () -> Unit,
) {
    val tab = state.activeTab
    val readerEnabled = tab != null &&
        !tab.url.isBlank() &&
        !tab.url.isViviWelcomeUrl()
    val addBookmarkEnabled = readerEnabled

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ViviSpacing.md)
                .padding(bottom = ViviSpacing.lg),
        ) {
            MenuSheetHeader(onSettings = onSettings)
            Spacer(modifier = Modifier.height(ViviSpacing.sm))
            MenuNavRow(
                items = listOf(
                    MenuNavItem("书签", Icons.Filled.Bookmark, onBookmarks),
                    MenuNavItem("历史", Icons.Filled.History, onHistory),
                    MenuNavItem("下载", Icons.Filled.Download, onDownloads),
                    MenuNavItem("新建", Icons.Filled.Add, onNewTab),
                    MenuNavItem("刷新", Icons.Filled.Refresh, onRefresh, enabled = readerEnabled),
                ),
            )
            Spacer(modifier = Modifier.height(ViviSpacing.lg))
            MenuActionRow(
                items = listOf(
                    MenuActionItem("加书签", Icons.Filled.Bookmark, onAddBookmark, enabled = addBookmarkEnabled),
                    MenuActionItem(
                        label = "阅读",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        onClick = onOpenReader,
                        enabled = readerEnabled,
                    ),
                    MenuActionItem(
                        label = "嗅探",
                        icon = Icons.Filled.Videocam,
                        onClick = onOpenVideoSniff,
                        enabled = readerEnabled,
                    ),
                    MenuActionItem(
                        label = "看图",
                        icon = Icons.Filled.Image,
                        onClick = onOpenImageGallery,
                        enabled = readerEnabled,
                    ),
                    MenuActionItem("主页", Icons.Filled.Home, onOpenHome),
                ),
            )
        }
    }
}

@Composable
private fun MenuSheetHeader(onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ViviSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "vivi",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onSettings,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                Icons.Filled.Settings,
                contentDescription = "设置",
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private data class MenuNavItem(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

@Composable
private fun MenuNavRow(items: List<MenuNavItem>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { item ->
            val tint = if (item.enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(ViviRadius.chip)
                    .then(
                        if (item.enabled) {
                            Modifier.clickable(
                                interactionSource = MutableInteractionSource(),
                                indication = null,
                                onClick = item.onClick,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = ViviSpacing.sm),
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    modifier = Modifier.size(28.dp),
                    tint = tint,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private data class MenuActionItem(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

@Composable
private fun MenuActionRow(items: List<MenuActionItem>) {
    val columns = 5
    val rows = items.chunked(columns)
    Column(verticalArrangement = Arrangement.spacedBy(ViviSpacing.md)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                row.forEach { item ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        MenuActionCell(item)
                    }
                }
                repeat(columns - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MenuActionCell(item: MenuActionItem) {
    val tint = if (item.enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .then(
                if (item.enabled) {
                    Modifier.clickable(
                        interactionSource = MutableInteractionSource(),
                        indication = null,
                        onClick = item.onClick,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                modifier = Modifier.size(24.dp),
                tint = tint,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}