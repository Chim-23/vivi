package com.vivi.browser.feature.browser.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.download.DownloadListItem
import com.vivi.browser.download.DownloadListThumbnailBlurMode
import com.vivi.browser.download.ImageUrls
import com.vivi.browser.download.MediaStorageAccess
import com.vivi.browser.download.VideoUrls
import com.vivi.browser.web.VideoUrlKeys
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DownloadListHorizontalInset = ViviSpacing.lg

private enum class DownloadListTab(val label: String, val emptyHint: String) {
    All("全部", "暂无下载记录"),
    Video("视频", "暂无视频下载"),
    Image("图片", "暂无图片下载"),
}

private fun DownloadListItem.matchesTab(tab: DownloadListTab): Boolean = when (tab) {
    DownloadListTab.All -> true
    DownloadListTab.Video -> VideoUrls.isVideoFileName(fileName)
    DownloadListTab.Image -> ImageUrls.isImageFileName(fileName)
}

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
    showThumbnails: Boolean = true,
    tapToOpen: Boolean = true,
    thumbnailBlurMode: DownloadListThumbnailBlurMode = DownloadListThumbnailBlurMode.All,
    downloadListPasswordLockEnabled: Boolean = false,
    downloadListPasswordTrust10Min: Boolean = false,
    onShowThumbnailsChange: (Boolean) -> Unit = {},
    onTapToOpenChange: (Boolean) -> Unit = {},
    onThumbnailBlurModeChange: (DownloadListThumbnailBlurMode) -> Unit = {},
    onDownloadListPasswordLockToggle: (Boolean) -> Unit = {},
    onDownloadListPasswordTrust10MinChange: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onOpenFile: (DownloadListItem) -> Unit,
    onOpenFolder: (DownloadListItem) -> Unit,
    onDeleteItems: (Set<Long>, removeLocalFiles: Boolean) -> Unit,
    onOpenViviFolder: () -> Unit,
    onRenameItem: (DownloadListItem, String) -> Unit,
    onImportLocalMedia: () -> Unit,
    onImportLocalMediaFromFolder: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val readPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.all { it }) onImportLocalMedia()
    }
    val folderTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        onImportLocalMediaFromFolder(uri)
    }
    fun importFromViviFolder() {
        val perms = MediaStorageAccess.requiredReadPermissions()
        when {
            perms.isEmpty() || MediaStorageAccess.hasReadAccess(context) -> onImportLocalMedia()
            else -> readPermissionLauncher.launch(perms)
        }
    }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var longPressItem by remember { mutableStateOf<DownloadListItem?>(null) }
    var renameTarget by remember { mutableStateOf<DownloadListItem?>(null) }
    var showDownloadSettings by remember { mutableStateOf(false) }
    var pendingDeleteIds by remember { mutableStateOf<Set<Long>?>(null) }
    val downloadTabs = DownloadListTab.entries
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { downloadTabs.size },
    )
    val scope = rememberCoroutineScope()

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

    LaunchedEffect(highlightItemId, items) {
        val id = highlightItemId ?: return@LaunchedEffect
        val item = items.find { it.id == id } ?: return@LaunchedEffect
        val page = downloadTabs.indexOfFirst { item.matchesTab(it) }
        if (page >= 0) {
            pagerState.scrollToPage(page)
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
            if (!selectionMode) {
                IconButton(onClick = { showDownloadSettings = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "下载列表设置")
                }
            }
            if (selectionMode) {
                IconButton(
                    onClick = onOpenViviFolder,
                    enabled = selectedIds.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "在文件管理打开")
                }
                IconButton(
                    onClick = {
                        if (selectedIds.isNotEmpty()) pendingDeleteIds = selectedIds
                    },
                    enabled = selectedIds.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除")
                }
            }
        }
        if (!selectionMode) {
            val pageBackground = MaterialTheme.colorScheme.background
            TabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = pageBackground,
            ) {
                downloadTabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        },
                        text = { Text(tab.label) },
                    )
                }
            }
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !selectionMode,
        ) { page ->
            val tab = downloadTabs[page]
            val filteredItems = remember(items, tab) {
                items.filter { it.matchesTab(tab) }
            }
            val groups = remember(filteredItems) { groupByDay(filteredItems) }
            val listState = rememberLazyListState()
            LaunchedEffect(highlightItemId, groups, page) {
                val id = highlightItemId ?: return@LaunchedEffect
                if (groups.none { group -> group.items.any { it.id == id } }) return@LaunchedEffect
                val index = lazyIndexForDownloadId(groups, id)
                if (index >= 0) {
                    runCatching { listState.animateScrollToItem(index) }
                }
            }
            if (filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tab.emptyHint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = ViviSpacing.lg),
                    )
                }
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
                                showThumbnail = showThumbnails,
                                thumbnailBlurMode = thumbnailBlurMode,
                                flashHighlight = highlightItemId != null && item.id == highlightItemId && highlightKey != null,
                                selectionMode = selectionMode,
                                selected = item.id in selectedIds,
                                onClick = {
                                    if (selectionMode) {
                                        toggleSelect(item.id)
                                    } else if (tapToOpen && item.canOpenFile) {
                                        onOpenFile(item)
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
            onDeleteRecordOnly = {
                longPressItem = null
                onDeleteItems(setOf(menuItem.id), false)
            },
            onDeleteWithFiles = {
                longPressItem = null
                onDeleteItems(setOf(menuItem.id), true)
            },
            onMultiSelect = {
                longPressItem = null
                selectionMode = true
                selectedIds = selectedIds + menuItem.id
            },
        )
    }

    if (showDownloadSettings) {
        AlertDialog(
            onDismissRequest = { showDownloadSettings = false },
            title = { Text("下载列表") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(ViviSpacing.sm)) {
                    DownloadListSettingRow(
                        label = "显示缩略图",
                        subtitle = "为已完成图片与视频显示预览图",
                        checked = showThumbnails,
                        onChecked = onShowThumbnailsChange,
                    )
                    DownloadListSettingRow(
                        label = "单击条目打开",
                        subtitle = "关闭后仅能用右侧播放/查看按钮打开",
                        checked = tapToOpen,
                        onChecked = onTapToOpenChange,
                    )
                    DownloadListBlurModeSetting(
                        mode = thumbnailBlurMode,
                        onModeChange = onThumbnailBlurModeChange,
                    )
                    DownloadListSettingRow(
                        label = "访问需要密码",
                        subtitle = "打开下载列表前验证密码；忘记密码可通过密保重置",
                        checked = downloadListPasswordLockEnabled,
                        onChecked = onDownloadListPasswordLockToggle,
                    )
                    if (downloadListPasswordLockEnabled) {
                        DownloadListSettingRow(
                            label = "解锁后 10 分钟内免密",
                            subtitle = "输入正确密码后的 10 分钟内再次打开下载列表无需密码",
                            checked = downloadListPasswordTrust10Min,
                            onChecked = onDownloadListPasswordTrust10MinChange,
                        )
                    }
                    TextButton(
                        onClick = {
                            showDownloadSettings = false
                            importFromViviFolder()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("导入 Download/vivi 文件夹（含子目录）")
                    }
                    TextButton(
                        onClick = {
                            showDownloadSettings = false
                            folderTreeLauncher.launch(null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("选择文件夹导入全部视频与图片")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDownloadSettings = false }) {
                    Text("完成")
                }
            },
        )
    }

    val deleteIds = pendingDeleteIds
    if (deleteIds != null) {
        DownloadDeleteChoiceDialog(
            itemCount = deleteIds.size,
            onDismiss = { pendingDeleteIds = null },
            onDeleteRecordOnly = {
                onDeleteItems(deleteIds, false)
                pendingDeleteIds = null
                clearSelection()
            },
            onDeleteWithFiles = {
                onDeleteItems(deleteIds, true)
                pendingDeleteIds = null
                clearSelection()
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadListBlurModeSetting(
    mode: DownloadListThumbnailBlurMode,
    onModeChange: (DownloadListThumbnailBlurMode) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("缩略图模糊", style = MaterialTheme.typography.bodyLarge)
        Text(
            "仅对选中类型显示模糊预览",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(ViviSpacing.xs))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
        ) {
            DownloadListBlurModeChip(
                label = "全部",
                selected = mode == DownloadListThumbnailBlurMode.All,
                onClick = { onModeChange(DownloadListThumbnailBlurMode.All) },
            )
            DownloadListBlurModeChip(
                label = "视频",
                selected = mode == DownloadListThumbnailBlurMode.Video,
                onClick = { onModeChange(DownloadListThumbnailBlurMode.Video) },
            )
            DownloadListBlurModeChip(
                label = "图片",
                selected = mode == DownloadListThumbnailBlurMode.Image,
                onClick = { onModeChange(DownloadListThumbnailBlurMode.Image) },
            )
            DownloadListBlurModeChip(
                label = "关闭",
                selected = mode == DownloadListThumbnailBlurMode.None,
                onClick = { onModeChange(DownloadListThumbnailBlurMode.None) },
            )
        }
    }
}

@Composable
private fun DownloadListBlurModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

@Composable
private fun DownloadListSettingRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadRow(
    item: DownloadListItem,
    showThumbnail: Boolean,
    thumbnailBlurMode: DownloadListThumbnailBlurMode,
    flashHighlight: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    val inProgress = item.status in listOf("queued", "running", "paused", "transcoding")
    val blurThumbnail = remember(item.fileName, thumbnailBlurMode) {
        thumbnailBlurMode.shouldBlur(item.fileName)
    }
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
        val trailingActionWidth = remember(item.canOpenFolder, item.canOpenFile, selectionMode) {
            if (selectionMode) 0.dp
            else {
                var w = 0.dp
                if (item.canOpenFolder) w += 36.dp
                if (item.canOpenFile) w += 36.dp
                w
            }
        }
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
            if (showThumbnail) {
                DownloadListThumbnail(
                    item = item,
                    modifier = Modifier.size(52.dp),
                    blurThumbnail = blurThumbnail,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
            }
            if (!selectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
        }
        if (inProgress) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ViviSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
            ) {
                if (selectionMode) {
                    Spacer(modifier = Modifier.size(24.dp))
                }
                if (showThumbnail) {
                    Spacer(modifier = Modifier.size(52.dp))
                }
                val fraction = item.progress
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.weight(1f))
                }
                if (trailingActionWidth > 0.dp) {
                    Spacer(modifier = Modifier.width(trailingActionWidth))
                }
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