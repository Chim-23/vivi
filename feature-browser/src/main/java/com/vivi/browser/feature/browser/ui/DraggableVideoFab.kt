package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.material3.Surface
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivi.browser.design.ViviElevation

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun DraggableVideoFab(
    visible: Boolean,
    videoCount: Int,
    bottomInsetDp: Dp,
    offsetFromEndDp: Float,
    offsetFromBottomDp: Float,
    onOffsetChange: (fromEndDp: Float, fromBottomDp: Float) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val edgePad = 16.dp
    val fabSize = 52.dp
    val badgeText = when {
        videoCount <= 0 -> null
        videoCount > 99 -> "99+"
        else -> videoCount.toString()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInteropFilter { false },
    ) {
        val maxTravelBottomDp = (maxHeight - fabSize - edgePad * 2 - bottomInsetDp)
            .coerceAtLeast(0.dp)
            .value
            .coerceIn(0f, 480f)
        val centeredBottomDp = maxTravelBottomDp / 2f
        val resolvedBottomDp = if (offsetFromBottomDp < 0f) {
            centeredBottomDp
        } else {
            offsetFromBottomDp.coerceIn(0f, maxTravelBottomDp)
        }
        var dragEnd by remember(offsetFromEndDp) { mutableFloatStateOf(offsetFromEndDp) }
        var dragBottom by remember(offsetFromEndDp, offsetFromBottomDp, centeredBottomDp) {
            mutableFloatStateOf(resolvedBottomDp)
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = edgePad, bottom = bottomInsetDp + edgePad)
                .offset(x = (-dragEnd).dp, y = (-dragBottom).dp)
                .size(fabSize),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { onOffsetChange(dragEnd, dragBottom) },
                            onDragCancel = { onOffsetChange(dragEnd, dragBottom) },
                        ) { change, amount ->
                            change.consume()
                            val dxDp = amount.x / density.density
                            val dyDp = amount.y / density.density
                            dragEnd = (dragEnd - dxDp).coerceIn(0f, 280f)
                            dragBottom = (dragBottom - dyDp).coerceIn(0f, maxTravelBottomDp)
                        }
                    }
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    ),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = ViviElevation.omniBar,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "视频列表",
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            badgeText?.let { label ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-6).dp)
                        .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 12.sp,
                        ),
                        color = MaterialTheme.colorScheme.onError,
                    )
                }
            }
        }
    }
}