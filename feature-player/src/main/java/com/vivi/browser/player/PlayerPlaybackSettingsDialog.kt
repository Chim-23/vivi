package com.vivi.browser.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vivi.browser.design.ViviSpacing
import kotlin.math.abs
import kotlin.math.roundToInt

data class PlayerPlaybackSettings(
    val longPressSpeed: Float,
    val seekRangeFraction: Float,
)

private val PRESET_SPEEDS = listOf(1.2f, 1.3f, 1.5f, 2.0f)
private val PRESET_SEEK_FRACTIONS = listOf(0.05f, 0.10f, 0.15f, 0.20f)
private const val MIN_SEEK_RANGE_FRACTION = 0.03f
private const val MAX_SEEK_RANGE_FRACTION = 0.50f

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayerPlaybackSettingsDialog(
    settings: PlayerPlaybackSettings,
    onDismiss: () -> Unit,
    onConfirm: (PlayerPlaybackSettings) -> Unit,
) {
    var sliderSpeed by remember(settings.longPressSpeed) {
        mutableFloatStateOf(settings.longPressSpeed.coerceIn(1f, 3f))
    }
    var seekFraction by remember(settings.seekRangeFraction) {
        mutableFloatStateOf(
            settings.seekRangeFraction.coerceIn(MIN_SEEK_RANGE_FRACTION, MAX_SEEK_RANGE_FRACTION),
        )
    }
    var seekPercentInput by remember(settings.seekRangeFraction) {
        mutableStateOf(formatSeekPercentInput(settings.seekRangeFraction))
    }
    fun syncSeekFractionFromInput() {
        val parsed = seekPercentInput.replace(',', '.').toFloatOrNull()
        if (parsed != null) {
            val clamped = (parsed / 100f).coerceIn(MIN_SEEK_RANGE_FRACTION, MAX_SEEK_RANGE_FRACTION)
            seekFraction = clamped
            seekPercentInput = formatSeekPercentInput(clamped)
        } else {
            seekPercentInput = formatSeekPercentInput(seekFraction)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("播放设置") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ViviSpacing.md),
            ) {
                Text("长按倍速", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
                Text("按住画面时按该倍速播放，松开后恢复 1 倍速。")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
                ) {
                    PRESET_SPEEDS.forEach { preset ->
                        FilterChip(
                            selected = abs(sliderSpeed - preset) < 0.05f,
                            onClick = { sliderSpeed = preset },
                            label = { Text("${formatSpeedLabel(preset)}x") },
                        )
                    }
                }
                Text("自定义 ${formatSpeedLabel(sliderSpeed)}x")
                Slider(
                    value = sliderSpeed,
                    onValueChange = { sliderSpeed = (it * 10).toInt() / 10f },
                    valueRange = 1f..3f,
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider()

                Text("左右滑动 Seek", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
                Text("横向滑满一整屏时，约跳转视频总时长的比例（3%～50%，越大越快）。")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(ViviSpacing.xs),
                ) {
                    PRESET_SEEK_FRACTIONS.forEach { preset ->
                        FilterChip(
                            selected = abs(seekFraction - preset) < 0.008f,
                            onClick = {
                                seekFraction = preset
                                seekPercentInput = formatSeekPercentInput(preset)
                            },
                            label = { Text("${seekPercentLabel(preset)}%") },
                        )
                    }
                }
                Text("自定义（屏宽滑满约跳转总时长的百分比，支持小数）")
                OutlinedTextField(
                    value = seekPercentInput,
                    onValueChange = { seekPercentInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Seek 灵敏度 %") },
                    suffix = { Text("%") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Slider(
                    value = seekFraction,
                    onValueChange = { v ->
                        seekFraction = (v * 1000).roundToInt() / 1000f
                        seekPercentInput = formatSeekPercentInput(seekFraction)
                    },
                    valueRange = MIN_SEEK_RANGE_FRACTION..MAX_SEEK_RANGE_FRACTION,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("当前：${formatSeekPercentInput(seekFraction)}%")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    syncSeekFractionFromInput()
                    onConfirm(
                        PlayerPlaybackSettings(
                            longPressSpeed = sliderSpeed.coerceIn(1f, 3f),
                            seekRangeFraction = seekFraction.coerceIn(
                                MIN_SEEK_RANGE_FRACTION,
                                MAX_SEEK_RANGE_FRACTION,
                            ),
                        ),
                    )
                },
            ) {
                Text("确定")
            }
        },
    )
}

private fun formatSpeedLabel(speed: Float): String {
    val s = (speed * 10).toInt() / 10f
    return if (s == s.toLong().toFloat()) s.toLong().toString() else s.toString()
}

private fun seekPercentLabel(fraction: Float): String {
    return formatSeekPercentInput(fraction)
}

private fun formatSeekPercentInput(fraction: Float): String {
    val percent = fraction * 100f
    val rounded = (percent * 10).roundToInt() / 10f
    return if (rounded == rounded.toLong().toFloat()) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}