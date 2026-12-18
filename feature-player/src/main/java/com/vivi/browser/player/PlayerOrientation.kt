package com.vivi.browser.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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

/** 播放时随传感器旋转；锁定时固定当前方向；关闭后回到竖屏浏览。 */
@Composable
fun VideoPlaybackOrientationEffect(orientationLocked: Boolean) {
    val context = LocalContext.current
  val activity = remember(context) { context.findActivity() }
  DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    LaunchedEffect(activity, orientationLocked) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = if (orientationLocked) {
            ActivityInfo.SCREEN_ORIENTATION_LOCKED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
    }
}

/** 播放时视频铺满屏幕（含状态栏区域）；横屏同时隐藏导航栏。 */
@Composable
fun VideoPlaybackImmersiveEffect() {
    val context = LocalContext.current
    val activity = context.findActivity() as? ComponentActivity ?: return
    val orientation = LocalConfiguration.current.orientation
    DisposableEffect(orientation) {
        val window = activity.window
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
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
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