package com.vivi.browser.feature.browser.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vivi.browser.data.entity.BookmarkEntity
import com.vivi.browser.design.ViviSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    bookmarkAutoSync: Boolean,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onRenameBookmark: (Long, String) -> Unit,
    onDeleteBookmarks: (Set<Long>) -> Unit,
    onImportHtml: (String) -> Unit,
    onExportToDownload: () -> Unit,
    onBookmarkAutoSyncChange: (Boolean) -> Unit,
    onOpenSyncRecords: () -> Unit,
    onManageDownloadFiles: () -> Unit,
) {
    var showSyncSettings by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var longPressBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var renameTarget by remember { mutableStateOf<BookmarkEntity?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val html = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().decodeToString()
                    }
                }.getOrNull()
            }
            if (!html.isNullOrBlank()) {
                onImportHtml(html)
            }
        }
    }

    fun clearSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    fun toggleSelect(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        if (selectedIds.isEmpty()) selectionMode = false
    }

    BackHandler {
        if (selectionMode) clearSelection() else onBack()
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
                if (selectionMode) "已选 ${selectedIds.size} 项" else "书签",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (selectionMode) {
                IconButton(
                    onClick = {
                        onDeleteBookmarks(selectedIds)
                        clearSelection()
                    },
                    enabled = selectedIds.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除")
                }
            } else {
                IconButton(onClick = onExportToDownload) {
                    Icon(Icons.Filled.FileDownload, contentDescription = "导出到下载目录")
                }
                IconButton(
                    onClick = {
                        importLauncher.launch(arrayOf("text/html", "text/plain", "application/octet-stream"))
                    },
                ) {
                    Icon(Icons.Filled.FileUpload, contentDescription = "导入书签")
                }
                IconButton(onClick = { showSyncSettings = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "书签同步设置")
                }
            }
        }

        if (showSyncSettings) {
            AlertDialog(
                onDismissRequest = { showSyncSettings = false },
                title = { Text("书签与下载目录") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(ViviSpacing.sm)) {
                        BookmarkSyncSettingRow(
                            label = "书签变动时自动同步",
                            subtitle = "写入 Download/vivi/书签/bookmarks.html",
                            checked = bookmarkAutoSync,
                            onChecked = onBookmarkAutoSyncChange,
                        )
                        BookmarkSyncNavButton(
                            label = "自动同步记录",
                            icon = Icons.Filled.History,
                            onClick = {
                                showSyncSettings = false
                                onOpenSyncRecords()
                            },
                        )
                        BookmarkSyncNavButton(
                            label = "管理下载目录书签",
                            icon = Icons.Filled.FolderOpen,
                            onClick = {
                                showSyncSettings = false
                                onManageDownloadFiles()
                            },
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSyncSettings = false }) {
                        Text("完成")
                    }
                },
            )
        }

        if (bookmarks.isEmpty()) {
            Text(
                "暂无书签，可通过右上角导入 HTML 书签文件",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.md),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(bookmarks, key = { it.id }) { bookmark ->
                    BookmarkListRow(
                        bookmark = bookmark,
                        selectionMode = selectionMode,
                        selected = bookmark.id in selectedIds,
                        onClick = {
                            if (selectionMode) {
                                toggleSelect(bookmark.id)
                            } else {
                                onOpenUrl(bookmark.url)
                            }
                        },
                        onLongClick = { longPressBookmark = bookmark },
                    )
                }
            }
        }
    }

    val menuBookmark = longPressBookmark
    if (menuBookmark != null) {
        val label = menuBookmark.title.ifBlank { menuBookmark.url }
        BookmarkItemActionDialog(
            displayTitle = label,
            onDismiss = { longPressBookmark = null },
            onRename = {
                longPressBookmark = null
                renameTarget = menuBookmark
            },
            onDelete = {
                longPressBookmark = null
                onDeleteBookmarks(setOf(menuBookmark.id))
            },
            onMultiSelect = {
                longPressBookmark = null
                selectionMode = true
                selectedIds = selectedIds + menuBookmark.id
            },
        )
    }

    val renameBookmark = renameTarget
    if (renameBookmark != null) {
        DownloadFileNameDialog(
            title = "重命名",
            initialName = renameBookmark.title.ifBlank { renameBookmark.url },
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                onRenameBookmark(renameBookmark.id, name)
                renameTarget = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkListRow(
    bookmark: BookmarkEntity,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val displayTitle = bookmark.title.ifBlank { bookmark.url }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.xs)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ViviSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ViviSpacing.sm),
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    displayTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    bookmark.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BookmarkSyncSettingRow(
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

@Composable
private fun BookmarkSyncNavButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null)
            Text(label, modifier = Modifier.padding(start = ViviSpacing.sm))
        }
    }
}