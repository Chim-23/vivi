package com.vivi.browser.feature.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.download.DownloadListItem
import com.vivi.browser.download.ImageUrls
import com.vivi.browser.web.VideoUrlKeys
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DownloadListHorizontalInset = ViviSpacing.lg

private data class DownloadDayGroup(
    val header: String,
    val dayStartMillis: Long,
    val items: List<DownloadListItem>,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    items: List<DownloadListItem>,
    highlightVideoUrl: String? = null,
    systemBackEnabled: Boolean = true,
    onBack: () -> Unit,
    onOpenFile: (DownloadListItem) -> Unit,
    onOpenFolder: (DownloadListItem) -> Unit,
    onDeleteItems: (Set<Long>) -> Unit,
    onOpenViviFolder: () -> Unit,
    onRenameItem: (DownloadListItem, String) -> Unit,
) {
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var longPressItem by remember { mutableStateOf<DownloadListItem?>(null) }
    var renameTarget by remember { mutableStateOf<DownloadListItem?>(null) }

    fun clearSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    fun toggleSelect(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        if (selectedIds.isEmpty()) selectionMode = false
    }

    BackHandler(enabled = systemBackEnabled) {
        if (selectionMode) clearSelection() else onBack()
    }

    val groups = remember(items) { groupByDay(items) }
    val highlightKey = remember(highlightVideoUrl) {
        highlightVideoUrl?.takeIf { it.isNotBlank() }?.let { VideoUrlKeys.dedupeKey(it) }
    }
    val highlightItemId = remember(items, highlightKey) {
        highlightKey?.let { key ->
            items
                .filter { VideoUrlKeys.dedupeKey(it.url) == key }
                .maxByOrNull { it.createdAt }
                ?.id
        }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(highlightItemId, groups) {
        val id = highlightItemId ?: return@LaunchedEffect
        val index = lazyIndexForDownloadId(groups, id)
        if (index >= 0) {
            runCatching { listState.animateScrollToItem(index) }
        }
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
            IconButton(
                onClick = {
                    if (selectionMode) clearSelection() else onBack()
                },
            ) {
                Icon(
                    if (selectionMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (selectionMode) "取消选择" else "返回",
                )
            }
            Text(
                if (selectionMode) "已选 ${selectedIds.size} 项" else "下载",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (selectionMode) {
                IconButton(
                    onClick = onOpenViviFolder,
                    enabled = selectedIds.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "在文件管理打开")
                }
                IconButton(
                    onClick = {
                        onDeleteItems(selectedIds)
                        clearSelection()
                    },
                    enabled = selectedIds.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除")
                }
            }
        }
        if (items.isEmpty()) {
            Text(
                "暂无下载记录",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.md),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                groups.forEach { group ->
                    item(key = "hdr_${group.dayStartMillis}") {
                        Text(
                            group.header,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(horizontal = DownloadListHorizontalInset)
                                .padding(top = ViviSpacing.md, bottom = ViviSpacing.xs),
                        )
                    }
                    items(group.items, key = { it.id }) { item ->
                        DownloadRow(
                            item = item,
                            flashHighlight = highlightItemId != null && item.id == highlightItemId && highlightKey != null,
                            selectionMode = selectionMode,
                            selected = item.id in selectedIds,
                            onClick = {
                                if (selectionMode) {
                                    toggleSelect(item.id)
                                }
                            },
                            onLongClick = { longPressItem = item },
                            onOpenFile = { onOpenFile(item) },
                            onOpenFolder = { onOpenFolder(item) },
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(ViviSpacing.lg)) }
            }
        }
    }

    val menuItem = longPressItem
    if (menuItem != null) {
        DownloadItemActionDialog(
            item = menuItem,
            onDismiss = { longPressItem = null },
            onRename = {
                longPressItem = null
                renameTarget = menuItem
            },
            onDelete = {
                longPressItem = null
                onDeleteItems(setOf(menuItem.id))
            },
            onMultiSelect = {
                longPressItem = null
                selectionMode = true
                selectedIds = selectedIds + menuItem.id
            },
        )
    }

    val renameItem = renameTarget
    if (renameItem != null) {
        DownloadFileNameDialog(
            title = "重命名",
            initialName = renameItem.fileName,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                onRenameItem(renameItem, name)
                renameTarget = null
            },
        )
    }
}

private fun lazyIndexForDownloadId(groups: List<DownloadDayGroup>, itemId: Long): Int {
    var index = 0
    for (group in groups) {
        val headerIndex = index
        index += 1 + group.items.size
        val offset = group.items.indexOfFirst { it.id == itemId }
        if (offset >= 0) return headerIndex + 1 + offset
    }
    return -1
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadRow(
    item: DownloadListItem,
    flashHighlight: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    val inProgress = item.status in listOf("queued", "running", "paused", "transcoding")
    val (nameStem, nameExt) = remember(item.fileName) { splitFileName(item.fileName) }
    val flashAlpha = if (flashHighlight) {
        val transition = rememberInfiniteTransition(label = "downloadFlash")
        transition.animateFloat(
            initialValue = 0.38f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(
                animation = tween(550, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "downloadFlashAlpha",
        ).value
    } else {
        0f
    }
    val flashColor = MaterialTheme.colorScheme.primary
    val rowSurfaceModifier = if (flashHighlight) {
        Modifier.drawBehind {
            drawRect(flashColor.copy(alpha = flashAlpha))
        }
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(rowSurfaceModifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DownloadListHorizontalInset)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .padding(vertical = ViviSpacing.sm),
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    modifier = Modifier.size(24.dp),
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    nameStem,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (nameExt.isNotEmpty()) {
                    Text(
                        nameExt,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                    )
                }
            }
            if (!selectionMode) {
                if (item.canOpenFolder) {
                    IconButton(
                        onClick = onOpenFolder,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Filled.FolderOpen,
                            contentDescription = "在文件管理打开",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (item.canOpenFile) {
                    val isImage = ImageUrls.isImageFileName(item.fileName)
                    IconButton(
                        onClick = onOpenFile,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            if (isImage) Icons.Filled.Image else Icons.Filled.PlayArrow,
                            contentDescription = if (isImage) "查看图片" else "播放视频",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (selectionMode) 32.dp else 0.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                item.statusLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (item.status == "deleted") {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            item.sizeLabel?.let { size ->
                Text(
                    " · $size",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (inProgress) {
            Spacer(modifier = Modifier.height(ViviSpacing.xs))
            val fraction = item.progress
            if (fraction != null) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (selectionMode) 32.dp else 0.dp),
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (selectionMode) 32.dp else 0.dp),
                )
            }
        }
        }
        HorizontalDivider(
            modifier = Modifier.padding(
                top = ViviSpacing.sm,
                start = DownloadListHorizontalInset,
                end = DownloadListHorizontalInset,
            ),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
    }
}

private fun splitFileName(fileName: String): Pair<String, String> {
    val dot = fileName.lastIndexOf('.')
    if (dot <= 0 || dot >= fileName.length - 1) return fileName to ""
    return fileName.take(dot) to fileName.substring(dot)
}

private fun groupByDay(items: List<DownloadListItem>): List<DownloadDayGroup> {
    if (items.isEmpty()) return emptyList()
    val cal = Calendar.getInstance()
    val todayStart = cal.run {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        timeInMillis
    }
    val yesterdayStart = todayStart - 24 * 60 * 60 * 1000
    return items
        .groupBy { dayStartMillis(it.createdAt) }
        .toList()
        .sortedByDescending { it.first }
        .map { (dayStart, dayItems) ->
            val header = formatDayHeader(dayStart, todayStart, yesterdayStart)
            DownloadDayGroup(header, dayStart, dayItems)
        }
}

private fun dayStartMillis(createdAt: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = createdAt
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun formatDayHeader(dayStart: Long, todayStart: Long, yesterdayStart: Long): String {
    return when (dayStart) {
        todayStart -> "今天"
        yesterdayStart -> "昨天"
        else -> SimpleDateFormat("yyyy年M月d日", Locale.getDefault()).format(Date(dayStart))
    }
}