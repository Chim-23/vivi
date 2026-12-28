package com.vivi.browser.player

import android.graphics.Color
import android.view.View
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.media3.ui.R as Media3UiR

/** 保留底部进度条与底栏，仅隐藏屏幕正中那一组 ExoPlayer 控件。 */
@UnstableApi
internal fun PlayerView.hideCenterPlaybackControls() {
    findViewById<View>(Media3UiR.id.exo_center_controls)?.visibility = View.GONE
}

/** 去掉显示系统控制条时盖住画面的半透明黑层。 */
@UnstableApi
internal fun PlayerView.hideControllerBackgroundScrim() {
    findViewById<View>(Media3UiR.id.exo_controls_background)?.visibility = View.GONE
}

/** 去掉底部时间/按钮条与进度条区域的灰黑底，只保留进度线与图标。 */
@UnstableApi
internal fun PlayerView.hideBottomControlsBackground() {
    findViewById<View>(Media3UiR.id.exo_bottom_bar)?.setBackgroundColor(Color.TRANSPARENT)
    findViewById<View>(Media3UiR.id.exo_progress_placeholder)?.setBackgroundColor(Color.TRANSPARENT)
    findViewById<View>(Media3UiR.id.exo_progress)?.setBackgroundColor(Color.TRANSPARENT)
}

@UnstableApi
internal fun PlayerView.hideDuplicateFullscreenButtons() {
    findViewById<View>(Media3UiR.id.exo_fullscreen)?.visibility = View.GONE
    findViewById<View>(Media3UiR.id.exo_minimal_fullscreen)?.visibility = View.GONE
}

/** 与 [exo_settings] 右边缘到 PlayerView 右边缘的距离（px），用于对齐 Compose 叠层按钮。 */
@UnstableApi
internal fun PlayerView.measureSettingsButtonEndInsetPx(): Int? {
    val settings = findViewById<View>(Media3UiR.id.exo_settings) ?: return null
    if (settings.visibility != View.VISIBLE || width == 0) return null
    val settingsOffset = IntArray(2)
    settings.getLocationInWindow(settingsOffset)
    val playerOffset = IntArray(2)
    getLocationInWindow(playerOffset)
    val settingsRightInPlayer = settingsOffset[0] + settings.width - playerOffset[0]
    return (width - settingsRightInPlayer).coerceAtLeast(0)
}

@UnstableApi
internal fun PlayerView.applyPlayerViewChromeTweaks() {
    hideCenterPlaybackControls()
    hideControllerBackgroundScrim()
    hideBottomControlsBackground()
    hideDuplicateFullscreenButtons()
}