package com.vivi.browser.player

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.ViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

internal enum class PlayerHudKind {
    Speed,
    Brightness,
    Volume,
    Seek,
}

internal data class PlayerGestureHud(
    val kind: PlayerHudKind,
    val label: String,
    val valueText: String,
)

private const val SPEED_HUD_MS = 1_500L
private const val SEEK_FALLBACK_MS_PER_WIDTH = 45_000L

@Composable
internal fun PlayerGestureOverlay(
    player: ExoPlayer,
    playerView: PlayerView?,
    orientationLocked: Boolean,
    longPressSpeed: Float,
    seekRangeFraction: Float,
    excludeBottomControls: Dp,
    onTapWhenUnlocked: () -> Unit,
    onTapWhenLocked: () -> Unit,
    onDoubleTap: () -> Unit,
    onHudChange: (PlayerGestureHud?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val viewConfiguration = remember { ViewConfiguration.get(context) }
    val doubleTapTimeout = ViewConfiguration.getDoubleTapTimeout().toLong()
    val doubleTapSlop = viewConfiguration.scaledDoubleTapSlop.toFloat()
    var speedBoostActive by remember { mutableStateOf(false) }
    var speedHudHideJob by remember { mutableStateOf<Job?>(null) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
    var lastTapUptimeMs by remember { mutableLongStateOf(0L) }
    var lastTapX by remember { mutableFloatStateOf(0f) }
    var lastTapY by remember { mutableFloatStateOf(0f) }

    fun cancelPendingSingleTap() {
        pendingSingleTapJob?.cancel()
        pendingSingleTapJob = null
    }

    fun dispatchSingleTap() {
        cancelPendingSingleTap()
        lastTapUptimeMs = 0L
        if (orientationLocked) {
            onTapWhenLocked()
        } else {
            onTapWhenUnlocked()
        }
    }

    fun onTapReleased(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val isSecondTap = lastTapUptimeMs > 0L &&
            now - lastTapUptimeMs <= doubleTapTimeout &&
            hypot(x - lastTapX, y - lastTapY) <= doubleTapSlop
        if (isSecondTap) {
            cancelPendingSingleTap()
            lastTapUptimeMs = 0L
            onDoubleTap()
            return
        }
        lastTapUptimeMs = now
        lastTapX = x
        lastTapY = y
        cancelPendingSingleTap()
        pendingSingleTapJob = scope.launch {
            delay(doubleTapTimeout)
            dispatchSingleTap()
        }
    }

    fun scheduleSpeedHudHide() {
        speedHudHideJob?.cancel()
        speedHudHideJob = scope.launch {
            delay(SPEED_HUD_MS)
            onHudChange(null)
        }
    }

    fun showHud(hud: PlayerGestureHud) {
        onHudChange(hud)
        if (hud.kind == PlayerHudKind.Speed) {
            scheduleSpeedHudHide()
        } else {
            speedHudHideJob?.cancel()
        }
    }

    fun clearTransientHud(clearSpeedScheduled: Boolean) {
        if (clearSpeedScheduled) {
            speedHudHideJob?.cancel()
        }
        onHudChange(null)
    }

    Box(
        modifier = modifier
            .padding(bottom = excludeBottomControls)
            .pointerInput(orientationLocked, longPressSpeed, seekRangeFraction, playerView) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val height = size.height.toFloat().coerceAtLeast(1f)
                    val leftHalf = down.position.x < width * 0.5f
                    var pointerId = down.id
                    var longPressJob: Job? = null
                    var draggingVertical = false
                    var draggingHorizontal = false
                    var totalX = 0f
                    var totalY = 0f
                    var startBrightness = currentWindowBrightness(context)
                    var startVolumeFraction = currentVolumeFraction(context)
                    var seekStartMs = player.currentPosition
                    val seekSpanMs = seekSpanForGesture(player, width, seekRangeFraction)
                    var longPressTriggered = false

                    fun cancelBoost() {
                        if (speedBoostActive) {
                            speedBoostActive = false
                            player.setPlaybackSpeed(1f)
                        }
                    }

                    longPressJob = scope.launch {
                        delay(ViewConfiguration.getLongPressTimeout().toLong())
                        if (!draggingVertical && !draggingHorizontal &&
                            abs(totalX) < touchSlop && abs(totalY) < touchSlop
                        ) {
                            cancelPendingSingleTap()
                            lastTapUptimeMs = 0L
                            longPressTriggered = true
                            speedBoostActive = true
                            player.setPlaybackSpeed(longPressSpeed)
                            showHud(
                                PlayerGestureHud(
                                    kind = PlayerHudKind.Speed,
                                    label = "倍速播放",
                                    valueText = "${formatSpeed(longPressSpeed)}x",
                                ),
                            )
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            break
                        }
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y

                        if (!orientationLocked &&
                            !draggingVertical &&
                            !draggingHorizontal &&
                            abs(totalX) > touchSlop &&
                            abs(totalX) > abs(totalY)
                        ) {
                            draggingHorizontal = true
                            longPressJob?.cancel()
                            cancelPendingSingleTap()
                            lastTapUptimeMs = 0L
                            cancelBoost()
                            seekStartMs = player.currentPosition
                        }

                        if (!orientationLocked &&
                            !draggingVertical &&
                            !draggingHorizontal &&
                            abs(totalY) > touchSlop &&
                            abs(totalY) > abs(totalX)
                        ) {
                            draggingVertical = true
                            longPressJob?.cancel()
                            cancelPendingSingleTap()
                            lastTapUptimeMs = 0L
                            cancelBoost()
                            startBrightness = currentWindowBrightness(context)
                            startVolumeFraction = currentVolumeFraction(context)
                        }

                        if (draggingHorizontal && !orientationLocked) {
                            change.consume()
                            val fraction = totalX / width
                            val targetMs = (seekStartMs + (fraction * seekSpanMs).toLong())
                                .coerceIn(0L, player.duration.coerceAtLeast(0L))
                            player.seekTo(targetMs)
                            val duration = player.duration
                            val valueText = if (duration > 0L && duration != androidx.media3.common.C.TIME_UNSET) {
                                "${formatTime(targetMs)} / ${formatTime(duration)}"
                            } else {
                                formatTime(targetMs)
                            }
                            showHud(
                                PlayerGestureHud(
                                    kind = PlayerHudKind.Seek,
                                    label = "",
                                    valueText = valueText,
                                ),
                            )
                        }

                        if (draggingVertical && !orientationLocked) {
                            change.consume()
                            val deltaFraction = -totalY / height
                            if (leftHalf) {
                                val b = (startBrightness + deltaFraction).coerceIn(0.01f, 1f)
                                setWindowBrightness(context, b)
                                showHud(
                                    PlayerGestureHud(
                                        kind = PlayerHudKind.Brightness,
                                        label = "亮度",
                                        valueText = "${(b * 100).roundToInt()}%",
                                    ),
                                )
                            } else {
                                val v = (startVolumeFraction + deltaFraction).coerceIn(0f, 1f)
                                setVolumeFraction(context, v)
                                showHud(
                                    PlayerGestureHud(
                                        kind = PlayerHudKind.Volume,
                                        label = "音量",
                                        valueText = "${(v * 100).roundToInt()}%",
                                    ),
                                )
                            }
                        }
                    }

                    longPressJob?.cancel()
                    cancelBoost()

                    if (!longPressTriggered &&
                        !draggingVertical &&
                        !draggingHorizontal &&
                        abs(totalX) < touchSlop &&
                        abs(totalY) < touchSlop
                    ) {
                        onTapReleased(down.position.x, down.position.y)
                    }

                    if (draggingVertical || draggingHorizontal) {
                        clearTransientHud(clearSpeedScheduled = false)
                    }
                }
            },
    )
}

@Composable
internal fun PlayerGestureHudBanner(
    hud: PlayerGestureHud?,
    modifier: Modifier = Modifier,
) {
    if (hud == null) return
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (hud.label.isBlank()) hud.valueText else "${hud.label} ${hud.valueText}",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

private fun seekSpanForGesture(player: ExoPlayer, widthPx: Float, rangeFraction: Float): Long {
    val duration = player.duration
    val fraction = rangeFraction.coerceIn(0.03f, 0.50f)
    if (duration > 0L && duration != androidx.media3.common.C.TIME_UNSET) {
        return (duration * fraction).toLong().coerceAtLeast(3_000L)
    }
    return (SEEK_FALLBACK_MS_PER_WIDTH * (fraction / 0.10f)).toLong().coerceAtLeast(10_000L)
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        String.format("%d:%02d:%02d", h, m, s)
    } else {
        String.format("%d:%02d", m, s)
    }
}

private fun formatSpeed(speed: Float): String {
    val rounded = (speed * 10).roundToInt() / 10f
    return if (rounded == rounded.toLong().toFloat()) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}

private fun currentWindowBrightness(context: Context): Float {
    val window = context.findActivity()?.window ?: return 0.5f
    val b = window.attributes.screenBrightness
    return when {
        b < 0f -> 0.5f
        else -> b.coerceIn(0.01f, 1f)
    }
}

private fun setWindowBrightness(context: Context, value: Float) {
    val window = context.findActivity()?.window ?: return
    val attrs = window.attributes
    attrs.screenBrightness = value.coerceIn(0.01f, 1f)
    window.attributes = attrs
}

private fun currentVolumeFraction(context: Context): Float {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
}

private fun setVolumeFraction(context: Context, fraction: Float) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val vol = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
    am.setStreamVolume(AudioManager.STREAM_MUSIC, vol, 0)
}

private fun PointerInputChange.positionChange() = this.position - this.previousPosition