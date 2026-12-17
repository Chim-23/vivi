package com.vivi.browser.feature.browser.ui

import android.graphics.PathMeasure
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val PRECHECK_MARQUEE_OFF_DEBOUNCE_MS = 400L
private const val MARQUEE_LAP_MS = 1_400

@Composable
fun PrecheckMarqueeBorder(
    precheckActive: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    strokeWidth: Dp = 2.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    var marqueeLatched by remember { mutableStateOf(false) }

    LaunchedEffect(precheckActive) {
        if (precheckActive) {
            marqueeLatched = true
        } else {
            delay(PRECHECK_MARQUEE_OFF_DEBOUNCE_MS)
            if (!precheckActive) {
                marqueeLatched = false
            }
        }
    }

    val transition = rememberInfiniteTransition(label = "videoBarMarquee")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(MARQUEE_LAP_MS, easing = LinearEasing),
        ),
        label = "marqueeProgress",
    )

    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .clip(shape)
            .drawWithContent {
                drawContent()
                if (marqueeLatched) {
                    drawClockwiseMarqueeBorder(
                        size = size,
                        cornerRadius = cornerRadius.toPx(),
                        strokeWidth = strokeWidth.toPx(),
                        progress = progress,
                        dimBorderColor = primary.copy(alpha = 0.22f),
                        headColor = accent,
                        trailColor = primary,
                    )
                }
            },
    ) {
        content()
    }
}

private fun DrawScope.drawClockwiseMarqueeBorder(
    size: Size,
    cornerRadius: Float,
    strokeWidth: Float,
    progress: Float,
    dimBorderColor: Color,
    headColor: Color,
    trailColor: Color,
) {
    val inset = strokeWidth / 2f
    val w = size.width
    val h = size.height
    if (w <= inset * 2f || h <= inset * 2f) return

    val outline = Path().apply {
        addRoundRect(
            RoundRect(
                left = inset,
                top = inset,
                right = w - inset,
                bottom = h - inset,
                cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            ),
        )
    }

    drawPath(
        path = outline,
        color = dimBorderColor,
        style = Stroke(width = strokeWidth),
    )

    val measure = PathMeasure(outline.asAndroidPath(), false)
    val perimeter = measure.length
    if (perimeter <= 0f) return

    val headLength = perimeter * 0.18f
    val start = (progress % 1f) * perimeter

    drawMarqueeHead(
        measure = measure,
        perimeter = perimeter,
        start = start,
        segmentLength = headLength,
        strokeWidth = strokeWidth,
        headColor = headColor,
        trailColor = trailColor,
    )
}

private fun DrawScope.drawMarqueeHead(
    measure: PathMeasure,
    perimeter: Float,
    start: Float,
    segmentLength: Float,
    strokeWidth: Float,
    headColor: Color,
    trailColor: Color,
) {
    val steps = 10
    val stepLen = segmentLength / steps
    for (i in 0 until steps) {
        val segStart = (start + i * stepLen) % perimeter
        val segEnd = segStart + stepLen
        val t = i.toFloat() / (steps - 1).coerceAtLeast(1)
        val color = lerp(trailColor.copy(alpha = 0.15f), headColor, t)
        val segment = extractPathSegment(measure, perimeter, segStart, segEnd)
        drawPath(
            path = segment,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

private fun extractPathSegment(
    measure: PathMeasure,
    perimeter: Float,
    start: Float,
    end: Float,
): Path {
    val androidPath = android.graphics.Path()
    val s = ((start % perimeter) + perimeter) % perimeter
    var e = end
    if (e - s > perimeter) {
        e = s + perimeter
    }
    if (e <= perimeter) {
        measure.getSegment(s, e, androidPath, true)
    } else {
        measure.getSegment(s, perimeter, androidPath, true)
        measure.getSegment(0f, e - perimeter, androidPath, false)
    }
    return androidPath.asComposePath()
}