package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.web.BrowserTab

@Composable
fun TabStrip(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    Row(
        modifier = modifier
            .horizontalScroll(scroll)
            .padding(horizontal = ViviSpacing.md, vertical = ViviSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onNewTab) {
            Icon(Icons.Default.Add, contentDescription = "新建标签")
        }
        tabs.forEach { tab ->
            val selected = tab.id == activeTabId
            val label = when {
                tab.url.isBlank() && tab.title.isBlank() -> "空白"
                tab.title.isNotBlank() -> tab.title
                tab.url.isBlank() -> "空白"
                else -> tab.url
            }.take(24)
            AssistChip(
                onClick = { onSelect(tab.id) },
                label = {
                    Text(
                        label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                trailingIcon = if (tabs.size > 1) {
                    {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "关闭标签",
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onClose(tab.id) },
                        )
                    }
                } else {
                    null
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
            )
        }
    }
}