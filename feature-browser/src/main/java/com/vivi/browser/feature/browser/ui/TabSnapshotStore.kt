package com.vivi.browser.feature.browser.ui

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object TabSnapshotStore {
    private val snapshots = mutableMapOf<String, ImageBitmap>()
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun get(tabId: String): ImageBitmap? = snapshots[tabId]

    fun put(tabId: String, image: ImageBitmap) {
        snapshots[tabId] = image
        _revision.update { it + 1 }
    }

    fun remove(tabId: String) {
        if (snapshots.remove(tabId) != null) {
            _revision.update { it + 1 }
        }
    }
}