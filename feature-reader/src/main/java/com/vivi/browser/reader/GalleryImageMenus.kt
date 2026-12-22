package com.vivi.browser.reader

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviSpacing

internal fun copyGalleryText(
    context: android.content.Context,
    clipboard: androidx.compose.ui.platform.ClipboardManager,
    text: String,
) {
    if (text.isBlank()) return
    clipboard.setText(AnnotatedString(text))
    Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
}

@Composable
fun GalleryImageContextMenu(
    expanded: Boolean,
    allowDownload: Boolean,
    imageUrl: String,
    onDismiss: () -> Unit,
    onSaveImage: () -> Unit,
    onShowInfo: () -> Unit,
    onIgnore: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (allowDownload) {
            DropdownMenuItem(
                text = { Text("保存图片") },
                onClick = {
                    onDismiss()
                    onSaveImage()
                },
            )
        }
        DropdownMenuItem(
            text = { Text("复制图片地址") },
            onClick = {
                onDismiss()
                copyGalleryText(context, clipboard, imageUrl)
            },
        )
        DropdownMenuItem(
            text = { Text("查看图片信息") },
            onClick = {
                onDismiss()
                onShowInfo()
            },
        )
        DropdownMenuItem(
            text = { Text("忽略此图") },
            onClick = {
                onDismiss()
                onIgnore()
            },
        )
    }
}

@Composable
fun GalleryImageInfoDialog(
    image: GalleryImage,
    gallery: ImageGalleryState? = null,
    loadError: String? = null,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("图片信息") },
        text = {
            GalleryImageInfoColumn(
                image = image,
                gallery = gallery,
                loadError = loadError,
                onCopyValue = { copyGalleryText(context, clipboard, it) },
            )
        },
        dismissButton = {
            TextButton(onClick = { copyGalleryText(context, clipboard, image.url) }) {
                Text("复制地址")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
fun GalleryImageInfoColumn(
    image: GalleryImage,
    gallery: ImageGalleryState? = null,
    loadError: String? = null,
    onCopyValue: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ViviSpacing.sm),
    ) {
        GalleryImageInfo.fields(image, gallery, loadError).forEach { field ->
            InfoRow(
                label = field.label,
                value = field.value,
                onCopy = onCopyValue,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GalleryImageIgnoreDialog(
    image: GalleryImage,
    suggestions: List<GalleryFilterSuggestion>,
    onDismiss: () -> Unit,
    onIgnoreWithRules: (Set<String>) -> Unit,
) {
    val defaultSelected = remember(image.url, suggestions) {
        suggestions
            .filter { it.reason != "完整地址（仅屏蔽此图）" }
            .take(3)
            .map { it.rule }
            .toSet()
    }
    var selected by remember(image.url, suggestions) { mutableStateOf(defaultSelected) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("忽略此图片") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ViviSpacing.md),
            ) {
                Text("将从当前看图列表移除，并可把关键词写入过滤规则，之后识别时自动跳过相似图片。", style = MaterialTheme.typography.bodySmall)
                GalleryImageInfo.fields(image, gallery = null).take(4).forEach { field ->
                    InfoRow(field.label, field.value)
                }
                if (suggestions.isNotEmpty()) {
                    Text("推荐过滤规则（可多选）", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
                    ) {
                        suggestions.forEach { item ->
                            FilterChip(
                                selected = item.rule in selected,
                                onClick = {
                                    selected = if (item.rule in selected) {
                                        selected - item.rule
                                    } else {
                                        selected + item.rule
                                    }
                                },
                                label = { Text("${item.rule} (${item.reason})", maxLines = 2) },
                            )
                        }
                    }
                } else {
                    Text("未能从地址推断关键词，可仅移除此图。", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        confirmButton = {
            TextButton(onClick = { onIgnoreWithRules(selected) }) {
                Text(if (selected.isEmpty()) "仅移除此图" else "忽略并应用规则")
            }
        },
    )
}

@Composable
fun GalleryImageLoadErrorPanel(
    image: GalleryImage,
    gallery: ImageGalleryState,
    loadError: String?,
    onShowInfo: () -> Unit,
    onCopyUrl: (() -> Unit)? = null,
    onBackgroundTap: (() -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val copyUrl = onCopyUrl ?: { copyGalleryText(context, clipboard, image.url) }
    val format = GalleryImageInfo.formatLabel(image.url) ?: "未知"
    val host = GalleryImageInfo.fields(image, gallery, loadError)
        .firstOrNull { it.label == "主机" }
        ?.value
    Box(
        modifier = modifier
            .then(
                if (onBackgroundTap != null && !compact) {
                    Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onBackgroundTap,
                    )
                } else {
                    Modifier
                },
            )
            .padding(if (compact) 6.dp else ViviSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.wrapContentSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else ViviSpacing.xs),
        ) {
            Text(
                if (compact) "失败" else "图片加载失败",
                color = Color.White.copy(alpha = 0.85f),
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            if (!compact) {
                Text(
                    "请检查网络或防盗链",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "格式：$format${host?.let { " · $it" }.orEmpty()}",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    GalleryImageInfo.truncateMiddle(image.url, 96),
                    color = Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
                loadError?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(
                        GalleryImageInfo.truncateMiddle(err, 80),
                        color = Color.White.copy(alpha = 0.5f),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                    )
                }
                RowActionLink("复制地址", onClick = copyUrl)
                RowActionLink("查看完整信息", onClick = onShowInfo)
            }
        }
    }
}

@Composable
private fun RowActionLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.95f),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(top = ViviSpacing.xs),
    )
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    onCopy: ((String) -> Unit)? = null,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            modifier = if (onCopy != null) Modifier.clickable { onCopy(value) } else Modifier,
        )
        if (onCopy != null && label == "地址") {
            Text(
                "点击地址可复制",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}