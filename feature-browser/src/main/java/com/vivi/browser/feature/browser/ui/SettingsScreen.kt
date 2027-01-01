package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviRadius
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.download.DownloadStorageLocation
import com.vivi.browser.feature.browser.BrowserUiState
import com.vivi.browser.feature.browser.BrowserViewModel
import com.vivi.browser.web.ExternalUriBlockRules
import com.vivi.browser.web.HomePageModes
import com.vivi.browser.web.SearchEngines
import com.vivi.browser.web.SearchTemplateValidation

@Composable
fun SettingsScreen(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    customSearchTest: SearchTemplateValidation?,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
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
            Text("设置", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ViviSpacing.lg),
        ) {
            item {
                SettingSwitch(
                    label = "广告拦截",
                    checked = state.adblockEnabled,
                    onChecked = viewModel::toggleAdblock,
                )
            }
            item {
                SettingSwitch(
                    label = "视频预检",
                    subtitle = "开启后仅展示预检通过的可播放视频",
                    checked = state.videoPrecheckEnabled,
                    onChecked = viewModel::setVideoPrecheckEnabled,
                )
            }
            item {
                SettingSwitch(
                    label = "显示视频悬浮按钮",
                    subtitle = "检测到视频时显示可拖拽的播放按钮（仍可 sniff）",
                    checked = !state.hideVideoResourceBar,
                    onChecked = { enabled -> viewModel.setHideVideoResourceBar(!enabled) },
                )
            }
            item {
                SettingSwitch(
                    label = "在线播放磁盘缓存",
                    subtitle = "嗅探到新视频后后台预拉，边播边缓存；拖动已缓存段落更流畅",
                    checked = state.videoPlaybackCacheEnabled,
                    onChecked = viewModel::setVideoPlaybackCacheEnabled,
                )
            }
            item {
                SettingSwitch(
                    label = "下载前自定义文件名",
                    subtitle = "关闭后使用自动生成的文件名，不再弹出命名框",
                    checked = state.videoDownloadCustomNameEnabled,
                    onChecked = viewModel::setVideoDownloadCustomNameEnabled,
                )
            }
            item {
                SettingSwitch(
                    label = "隐藏欢迎页全部快捷方式",
                    subtitle = "不在欢迎页显示书签网格；书签菜单中仍保留",
                    checked = state.hideWelcomeBookmarkTiles,
                    onChecked = viewModel::setHideWelcomeBookmarkTiles,
                )
            }
            item {
                TextButton(
                    onClick = viewModel::clearVideoPlaybackCache,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("清除在线播放缓存")
                }
            }
            item {
                Spacer(modifier = Modifier.height(ViviSpacing.md))
                val storageLabel = DownloadStorageLocation.displayLabel(state.downloadStorageLocation)
                SettingPopupSelect(
                    label = "默认下载目录",
                    subtitle = DownloadStorageLocation.subtitle(state.downloadStorageLocation),
                    selectedLabel = storageLabel,
                ) { onDismiss ->
                    DownloadStorageLocation.all.forEach { (id, title) ->
                        SettingSelectMenuItem(
                            title = title,
                            selected = id == state.downloadStorageLocation,
                            onClick = {
                                viewModel.setDownloadStorageLocation(id)
                                onDismiss()
                            },
                        )
                    }
                }
                TextButton(
                    onClick = viewModel::migrateDownloadsToSelectedStorage,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("将已有下载文件迁移到当前所选目录")
                }
            }
            item {
                Spacer(modifier = Modifier.height(ViviSpacing.md))
                Text("看图过滤规则", style = MaterialTheme.typography.titleMedium)
                Text(
                    "在看图模式中「忽略」时添加的关键词；识别图片时会跳过地址或说明中包含这些词的图片。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = ViviSpacing.xs),
                )
            }
            if (state.galleryImageBlockRules.isEmpty()) {
                item {
                    Text(
                        "暂无过滤规则",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                state.galleryImageBlockRules.sorted().forEach { rule ->
                    item(key = "gallery_$rule") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = ViviSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                rule,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.removeGalleryImageBlockRule(rule) }) {
                                Text("删除")
                            }
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(ViviSpacing.md))
                Text("App 调起拦截名单", style = MaterialTheme.typography.titleMedium)
                Text(
                    "在调起确认对话框中可按调起方式或当前网站加入名单；下方可删除。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = ViviSpacing.xs),
                )
            }
            if (state.externalUriBlockRules.isEmpty()) {
                item {
                    Text(
                        "暂无拦截规则",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                state.externalUriBlockRules.sorted().forEach { rule ->
                    item(key = rule) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = ViviSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                ExternalUriBlockRules.displayLabel(rule),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.removeExternalUriBlockRule(rule) }) {
                                Text("删除")
                            }
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(ViviSpacing.md))
                val homeOptions = remember {
                    listOf(
                        HomePageModes.BLANK to "空白页",
                        HomePageModes.WELCOME to "欢迎页",
                        HomePageModes.CUSTOM to "自定义网址",
                    )
                }
                val homeLabel = homeOptions.firstOrNull { it.first == state.homePageMode }?.second ?: "欢迎页"
                SettingPopupSelect(
                    label = "首页",
                    subtitle = "重启应用后，仅有一个占位首页标签时会打开此处配置的首页",
                    selectedLabel = homeLabel,
                ) { onDismiss ->
                    homeOptions.forEach { (mode, title) ->
                        SettingSelectMenuItem(
                            title = title,
                            selected = mode == state.homePageMode,
                            onClick = {
                                viewModel.setHomePageMode(mode)
                                onDismiss()
                            },
                        )
                    }
                }
                if (state.homePageMode == HomePageModes.CUSTOM) {
                    SettingsDraftField(
                        value = state.customHomeUrl,
                        placeholder = "https:// 开头；留空等同空白页",
                        onCommit = viewModel::commitCustomHomeUrl,
                    )
                }
            }
            item {
                Spacer(modifier = Modifier.height(ViviSpacing.md))
                val searchOptions = remember {
                    SearchEngines.presets.map { it.id to it.name } +
                        (SearchEngines.CUSTOM_ID to "自定义搜索引擎")
                }
                val searchLabel = searchOptions.firstOrNull { it.first == state.searchEngineId }?.second
                    ?: SearchEngines.byId(state.searchEngineId)?.name
                    ?: "百度"
                SettingPopupSelect(
                    label = "搜索引擎",
                    selectedLabel = searchLabel,
                ) { onDismiss ->
                    searchOptions.forEach { (id, title) ->
                        SettingSelectMenuItem(
                            title = title,
                            selected = id == state.searchEngineId,
                            onClick = {
                                viewModel.setSearchEngineId(id)
                                onDismiss()
                            },
                        )
                    }
                }
                if (state.searchEngineId == SearchEngines.CUSTOM_ID) {
                    CustomSearchTemplateSection(
                        template = state.customSearchTemplate,
                        validation = customSearchTest,
                        onCommit = viewModel::commitCustomSearchTemplate,
                        onTest = viewModel::testCustomSearchTemplate,
                        onClearTest = viewModel::clearCustomSearchTest,
                    )
                }
                Spacer(modifier = Modifier.height(ViviSpacing.xl))
            }
        }
    }
}

@Composable
private fun CustomSearchTemplateSection(
    template: String,
    validation: SearchTemplateValidation?,
    onCommit: (String) -> Unit,
    onTest: (String) -> Unit,
    onClearTest: () -> Unit,
) {
    var draft by remember(template) { mutableStateOf(template) }
    DisposableEffect(Unit) {
        onDispose { onCommit(draft) }
    }
    var hadFocus by remember { mutableStateOf(false) }
    BasicTextField(
        value = draft,
        onValueChange = {
            draft = it
            onClearTest()
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ViviSpacing.sm)
            .onFocusChanged { focus ->
                if (hadFocus && !focus.isFocused) {
                    onCommit(draft)
                }
                hadFocus = focus.isFocused
            },
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            if (draft.isEmpty()) {
                Text(
                    "搜索 URL 模板，用 %s 表示关键词",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            inner()
        },
    )
    TextButton(
        onClick = {
            onCommit(draft)
            onTest(draft)
        },
        modifier = Modifier.padding(top = ViviSpacing.xs),
    ) {
        Text("测试可用性")
    }
    validation?.let { result ->
        val color = when {
            result.ok -> MaterialTheme.colorScheme.primary
            result.summary == "正在测试…" ||
                result.summary.startsWith("格式正确") ->
                MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.error
        }
        Text(
            result.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = Modifier.padding(top = ViviSpacing.xs),
        )
        result.hints.forEach { hint ->
            Text(
                "· $hint",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun SettingsDraftField(
    value: String,
    placeholder: String,
    onCommit: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(value) }
    DisposableEffect(Unit) {
        onDispose { onCommit(draft) }
    }
    var hadFocus by remember { mutableStateOf(false) }
    BasicTextField(
        value = draft,
        onValueChange = { draft = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ViviSpacing.sm)
            .onFocusChanged { focus ->
                if (hadFocus && !focus.isFocused) {
                    onCommit(draft)
                }
                hadFocus = focus.isFocused
            },
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            if (draft.isEmpty()) {
                Text(
                    placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            inner()
        },
    )
}

@Composable
private fun SettingPopupSelect(
    label: String,
    selectedLabel: String,
    subtitle: String? = null,
    menuItems: @Composable (onDismiss: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ViviSpacing.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = ViviSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Box {
                Row(
                    modifier = Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { expanded = !expanded },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        if (expanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    menuItems { expanded = false }
                }
            }
        }
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = ViviSpacing.xs),
            )
        }
    }
}

@Composable
private fun SettingSelectMenuItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
            .then(
                if (selected) {
                    Modifier
                        .clip(ViviRadius.chip)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = ViviSpacing.md, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ViviSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}