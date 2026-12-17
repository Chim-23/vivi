package com.vivi.browser.web

import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = BLANK_TAB,
    val title: String = "",
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isLoading: Boolean = false,
    val loadProgress: Int = 0,
    val detectedVideos: List<DetectedVideo> = emptyList(),
    /** 当前选中/播放的视频地址 */
    val currentVideoUrl: String? = null,
    /** 用户右滑关闭检测条（离开页面前不再显示） */
    val videoBarDismissed: Boolean = false,
    /** 菜单「打开嗅探」后显示悬浮按钮，直至离开页面或手动关闭 */
    val videoSniffPinned: Boolean = false,
    /**
     * 仅地址栏/书签/刷新等「显式换址」时递增；页内点击与 WebView 后退不由 Compose 触发 loadUrl。
     */
    val webLoadGeneration: Long = 0L,
) {
    companion object {
        /** 新建标签默认：空白页，不发起网络请求 */
        const val BLANK_TAB = ""
        const val DEFAULT_HOME = "vivi://welcome"
        const val ONLINE_HOME = "https://example.com"
    }
}