package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviElevation
import com.vivi.browser.design.ViviRadius
import com.vivi.browser.design.ViviSpacing

/** 与 Material 图标外轮廓对齐的可见高度 */
private val OmniChromeVisualHeight = 22.dp
private val OmniChromeIconSize = 22.dp
private val OmniChromeTabShape = RoundedCornerShape(4.dp)
private val OmniChromeTabBoxSize = 19.dp
private val OmniChromeHomeIconSize = 21.dp
private val OmniChromeTabBorder = 1.5.dp
/** 无边框图标的外侧点击区域（视觉仍按 [OmniChromeVisualHeight]） */
private val OmniChromeIconTouchWidth = 32.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OmniBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onMenu: () -> Unit,
    tabCount: Int,
    onTabSwitcher: () -> Unit,
    onHome: () -> Unit,
    dismissFocusNonce: Long = 0L,
    onFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    var value by remember { mutableStateOf(TextFieldValue(text)) }
    var suppressExternalSync by remember { mutableStateOf(false) }

    LaunchedEffect(text, focused) {
        if (suppressExternalSync) return@LaunchedEffect
        if (text != value.text) {
            value = TextFieldValue(text, omniboxSelectionForDisplay(text, focused))
        } else if (!focused && value.selection.start != 0) {
            value = value.copy(selection = TextRange(0, 0))
        }
    }

    fun submit() {
        onSubmit()
        suppressExternalSync = false
        value = value.copy(selection = TextRange(0, 0))
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ViviRadius.md),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = ViviElevation.omniBar,
        tonalElevation = 0.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(ViviSpacing.omniHeight)
                .padding(start = ViviSpacing.xs, end = ViviSpacing.xs),
        ) {
            OmniChromeHomeAction(
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboard?.hide()
                    onHome()
                },
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = ViviSpacing.xs),
            ) {
                if (value.text.isEmpty() && !focused) {
                    Text(
                        text = "搜索或输入网址",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = {
                        suppressExternalSync = true
                        value = if (!it.selection.collapsed) {
                            it
                        } else {
                            it.copy(selection = TextRange(it.selection.end))
                        }
                        onTextChange(it.text)
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Start,
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .pointerInput(value.text) {
                            detectTapGestures(
                                onDoubleTap = {
                                    suppressExternalSync = true
                                    val len = value.text.length
                                    if (len > 0) {
                                        value = value.copy(selection = TextRange(0, len))
                                    }
                                    focusRequester.requestFocus()
                                    keyboard?.show()
                                },
                            )
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyUp && event.key == Key.Enter) {
                                true
                            } else {
                                false
                            }
                        },
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = ViviSpacing.xs),
            ) {
                if (focused) {
                    if (value.text.isNotEmpty()) {
                        OmniChromeIconAction(
                            onClick = {
                                suppressExternalSync = true
                                value = TextFieldValue("")
                                onTextChange("")
                                focusRequester.requestFocus()
                            },
                            icon = Icons.Default.Close,
                            description = "清除",
                        )
                    }
                    OmniChromeIconAction(
                        onClick = { submit() },
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        description = "前往",
                        iconTint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    OmniChromeTabAction(
                        tabCount = tabCount,
                        onClick = onTabSwitcher,
                    )
                    OmniChromeIconAction(
                        onClick = onMenu,
                        icon = Icons.Default.MoreVert,
                        description = "更多",
                    )
                }
            }
        }
    }

    LaunchedEffect(focused) {
        onFocusChanged(focused)
        if (!focused) {
            suppressExternalSync = false
            value = value.copy(selection = TextRange(0, 0))
        }
    }

    LaunchedEffect(dismissFocusNonce) {
        if (dismissFocusNonce == 0L) return@LaunchedEffect
        suppressExternalSync = false
        value = value.copy(selection = TextRange(0, 0))
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }
}

@Composable
private fun OmniChromeHomeAction(onClick: () -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .height(maxOf(OmniChromeVisualHeight, OmniChromeHomeIconSize))
            .widthIn(min = OmniChromeIconTouchWidth)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = "返回主页" },
        contentAlignment = Alignment.Center,
    ) {
        OmniChromeHomeIcon(
            modifier = Modifier.size(OmniChromeHomeIconSize),
            color = tint,
        )
    }
}

/** 线宽与 [OmniChromeTabBorder] 一致的首页图标 */
@Composable
private fun OmniChromeHomeIcon(
    modifier: Modifier = Modifier,
    color: Color,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = OmniChromeTabBorder.toPx()
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val w = size.width
        val h = size.height
        val side = minOf(w, h)
        val pad = side * 0.14f
        val apexY = pad
        val shoulderY = h * 0.40f
        val bottomY = h - pad
        val leftX = pad
        val rightX = w - pad
        val midX = w * 0.5f

        val shell = Path().apply {
            moveTo(midX, apexY)
            lineTo(rightX, shoulderY)
            lineTo(rightX, bottomY)
            lineTo(leftX, bottomY)
            lineTo(leftX, shoulderY)
            close()
        }
        drawPath(shell, color, style = stroke)

        val doorW = side * 0.26f
        val doorH = side * 0.30f
        val doorLeft = midX - doorW / 2f
        val doorTop = bottomY - doorH
        val door = Path().apply {
            moveTo(doorLeft, bottomY)
            lineTo(doorLeft, doorTop)
            lineTo(doorLeft + doorW, doorTop)
            lineTo(doorLeft + doorW, bottomY)
        }
        drawPath(door, color, style = stroke)
    }
}

@Composable
private fun OmniChromeIconAction(
    onClick: () -> Unit,
    icon: ImageVector,
    description: String,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    iconSize: Dp = OmniChromeIconSize,
) {
    Box(
        modifier = Modifier
            .height(maxOf(OmniChromeVisualHeight, iconSize))
            .widthIn(min = OmniChromeIconTouchWidth)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = iconTint,
        )
    }
}

@Composable
private fun OmniChromeTabAction(
    tabCount: Int,
    onClick: () -> Unit,
) {
    val borderColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .height(OmniChromeTabBoxSize)
            .defaultMinSize(minWidth = OmniChromeTabBoxSize)
            .clip(OmniChromeTabShape)
            .border(OmniChromeTabBorder, borderColor, OmniChromeTabShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (tabCount > 99) "99+" else tabCount.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 未聚焦时把光标放在开头，单行输入会滚到最左侧，长网址优先露出域名。 */
private fun omniboxSelectionForDisplay(text: String, focused: Boolean): TextRange {
    if (focused) {
        val end = text.length
        return TextRange(end, end)
    }
    return TextRange(0, 0)
}