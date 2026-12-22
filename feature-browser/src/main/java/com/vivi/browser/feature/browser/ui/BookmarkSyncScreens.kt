package com.vivi.browser.feature.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.vivi.browser.data.bookmark.BookmarkSyncRecord
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.download.BookmarkDownloadFolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BookmarkFolderFileUi(
    val name: String,
    val sizeLabel: String,
    val modifiedAt: Long,
)

@Composable
fun BookmarkSyncRecordsScreen(
    records: List<BookmarkSyncRecord>,
    onBack: () -> Unit,
    onClearHistory: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空同步记录？") },
            text = { Text("仅删除应用内的记录列表，不会删除下载目录中的书签文件。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearHistory()
                }) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                "自动同步记录",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (records.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "清空记录")
                }
            }
        }
        Text(
            "仅记录自动同步到 bookmarks.html；手动导出见「管理下载目录书签」",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.xs),
        )
        if (records.isEmpty()) {
            Text(
                "暂无自动同步记录",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.md),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(records, key = { "${it.atMillis}_${it.fileName}_${it.trigger}" }) { record ->
                    BookmarkSyncRecordRow(record = record)
                }
            }
        }
    }
}

@Composable
private fun BookmarkSyncRecordRow(record: BookmarkSyncRecord) {
    val time = remember(record.atMillis) {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(record.atMillis))
    }
    val triggerLabel = when (record.trigger) {
        BookmarkSyncRecord.TRIGGER_AUTO -> "自动"
        else -> "手动"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.sm),
    ) {
        Text(
            record.fileName.ifBlank { "—" },
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "$time · $triggerLabel · ${record.bookmarkCount} 条 · " +
                if (record.success) "成功" else "失败",
            style = MaterialTheme.typography.bodySmall,
            color = if (record.success) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
        )
        if (record.detail.isNotBlank()) {
            Text(
                record.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = ViviSpacing.sm),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
    }
}

@Composable
fun BookmarkFolderFilesScreen(
    files: List<BookmarkFolderFileUi>,
    onBack: () -> Unit,
    onImportFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
) {
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = onBack)
    val pendingDelete = deleteTarget
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除文件？") },
            text = { Text("将删除下载目录中的 $pendingDelete，且无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    onDeleteFile(pendingDelete)
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                "下载目录书签",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
        }
        if (files.isEmpty()) {
            Text(
                "文件夹内暂无书签文件，可在书签页右上角导出",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.md),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(files, key = { it.name }) { file ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.xs),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onImportFile(file.name) }
                                .padding(ViviSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    file.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${formatFileTime(file.modifiedAt)} · ${file.sizeLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onImportFile(file.name) }) {
                                Icon(Icons.Filled.FileUpload, contentDescription = "导入此书签")
                            }
                            IconButton(onClick = { deleteTarget = file.name }) {
                                Icon(Icons.Filled.Delete, contentDescription = "删除")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatFileTime(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))