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
) {
    companion object {
        /** 新建标签默认：空白页，不发起网络请求 */
        const val BLANK_TAB = ""
        const val DEFAULT_HOME = "vivi://welcome"
        const val ONLINE_HOME = "https://example.com"
    }
}