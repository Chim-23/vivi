package com.vivi.browser.player

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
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
    findViewById<View>(Media3UiR.id.exo_overflow_show)?.visibility = View.GONE
    findViewById<View>(Media3UiR.id.exo_overflow_hide)?.visibility = View.GONE
}

/** 底栏最右侧可见按钮右缘到 PlayerView 右缘（px），与 Compose 叠层右对齐。 */
@UnstableApi
internal fun PlayerView.measureBottomChromeEndInsetPx(): Int? {
    val basic = findViewById<ViewGroup>(Media3UiR.id.exo_basic_controls) ?: return null
    if (width == 0) return null
    val playerOffset = IntArray(2)
    getLocationInWindow(playerOffset)
    var rightmostInPlayer = -1
    for (i in 0 until basic.childCount) {
        val child = basic.getChildAt(i)
        if (child.visibility != View.VISIBLE) continue
        val loc = IntArray(2)
        child.getLocationInWindow(loc)
        val right = loc[0] + child.width - playerOffset[0]
        if (right > rightmostInPlayer) rightmostInPlayer = right
    }
    if (rightmostInPlayer < 0) return null
    return (width - rightmostInPlayer).coerceAtLeast(0)
}

@UnstableApi
internal fun PlayerView.applyPlayerViewChromeTweaks() {
    hideCenterPlaybackControls()
    hideControllerBackgroundScrim()
    hideBottomControlsBackground()
    hideDuplicateFullscreenButtons()
}