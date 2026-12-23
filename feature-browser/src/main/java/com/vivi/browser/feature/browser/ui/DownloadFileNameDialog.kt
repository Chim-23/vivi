package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vivi.browser.download.DownloadListItem

@Composable
fun DownloadItemActionDialog(
    item: DownloadListItem,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDeleteRecordOnly: () -> Unit,
    onDeleteWithFiles: () -> Unit,
    onMultiSelect: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("操作", style = MaterialTheme.typography.titleLarge)
                Text(
                    item.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.canOpenFile) {
                    TextButton(
                        onClick = onRename,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("重命名", modifier = Modifier.fillMaxWidth())
                    }
                }
                TextButton(
                    onClick = onMultiSelect,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("多选", modifier = Modifier.fillMaxWidth())
                }
                TextButton(
                    onClick = onDeleteRecordOnly,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("仅删除记录", modifier = Modifier.fillMaxWidth())
                }
                if (item.canOpenFile || item.status in listOf("running", "queued", "paused", "transcoding", "failed")) {
                    TextButton(
                        onClick = onDeleteWithFiles,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("删除记录与本地文件", modifier = Modifier.fillMaxWidth())
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消")
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadDeleteChoiceDialog(
    itemCount: Int,
    onDismiss: () -> Unit,
    onDeleteRecordOnly: () -> Unit,
    onDeleteWithFiles: () -> Unit,
) {
    val label = if (itemCount > 1) "这 $itemCount 项" else "此项"
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("删除下载", style = MaterialTheme.typography.titleLarge)
                Text(
                    "可选择只从列表移除 $label，或同时删除本地文件。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onDeleteRecordOnly, modifier = Modifier.fillMaxWidth()) {
                    Text("仅删除记录", modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = onDeleteWithFiles, modifier = Modifier.fillMaxWidth()) {
                    Text("删除记录与本地文件", modifier = Modifier.fillMaxWidth())
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消")
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadFileNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消")
                    }
                    TextButton(
                        onClick = { onConfirm(text) },
                        enabled = text.isNotBlank(),
                    ) {
                        Text("确定")
                    }
                }
            }
        }
    }
}