package com.vivi.browser.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

internal fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/** 锁定时固定当前方向；未锁时竖屏，或按全屏进入横屏；关闭播放器后回到竖屏浏览（不随传感器自动旋转）。 */
@Composable
fun VideoPlaybackOrientationEffect(
    landscapePlayback: Boolean,
    orientationLocked: Boolean,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    LaunchedEffect(activity, landscapePlayback, orientationLocked) {
        val act = activity ?: return@LaunchedEffect
        act.prepareSmoothOrientationChange()
        act.requestedOrientation = when {
            orientationLocked -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            landscapePlayback -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
}

/** 使用系统旋转过渡，减轻横竖屏切换时的跳变、割裂感。 */
private fun Activity.prepareSmoothOrientationChange() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val window = window ?: return
    val attrs = window.attributes
    if (attrs.rotationAnimation == WindowManager.LayoutParams.ROTATION_ANIMATION_CROSSFADE) return
    attrs.rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_CROSSFADE
    window.attributes = attrs
}

/** 播放时视频铺满屏幕（含状态栏区域）；横屏同时隐藏导航栏。 */
@Composable
fun VideoPlaybackImmersiveEffect() {
    val context = LocalContext.current
    val activity = context.findActivity() as? ComponentActivity ?: return
    val orientation = LocalConfiguration.current.orientation
    DisposableEffect(activity) {
        val window = activity.window
        val previousCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            null
        }
        onDispose {
            WindowCompat.setDecorFitsSystemWindows(window, true)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.show(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && previousCutoutMode != null) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = previousCutoutMode
                }
            }
        }
    }
    SideEffect {
        val window = activity.window
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.statusBars())
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}

internal fun playlistIndex(items: List<PlayerVideoItem>, videoUrl: String): Int {
    if (items.isEmpty()) return 0
    val direct = items.indexOfFirst { it.url == videoUrl }
    if (direct >= 0) return direct
    val key = normalizePlaylistKey(videoUrl)
    val byKey = items.indexOfFirst { normalizePlaylistKey(it.url) == key }
    return if (byKey >= 0) byKey else 0
}

private fun normalizePlaylistKey(url: String): String =
    url.trim().substringBefore("#").removeSuffix("/")