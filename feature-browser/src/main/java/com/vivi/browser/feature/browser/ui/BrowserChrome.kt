package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.web.BrowserTab

@Composable
fun BrowserChrome(
    tabs: List<BrowserTab>,
    omniboxText: String,
    onOmniboxChange: (String) -> Unit,
    onNavigateFromOmnibox: () -> Unit,
    onMenu: () -> Unit,
    onTabSwitcher: () -> Unit,
    onHome: () -> Unit,
    omniboxDismissFocusNonce: Long = 0L,
    onOmniboxFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    OmniBar(
        text = omniboxText,
        onTextChange = onOmniboxChange,
        onSubmit = onNavigateFromOmnibox,
        onMenu = onMenu,
        tabCount = tabs.size,
        onTabSwitcher = onTabSwitcher,
        onHome = onHome,
        dismissFocusNonce = omniboxDismissFocusNonce,
        onFocusChanged = onOmniboxFocusChanged,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ViviSpacing.md)
            .padding(top = 8.dp, bottom = 12.dp),
    )
}