package com.vivi.browser.player

import android.view.View
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.media3.ui.R as Media3UiR

/** 保留底部进度条与底栏，仅隐藏屏幕正中那一组 ExoPlayer 控件。 */
@UnstableApi
internal fun PlayerView.hideCenterPlaybackControls() {
    findViewById<View>(Media3UiR.id.exo_center_controls)?.visibility = View.GONE
}