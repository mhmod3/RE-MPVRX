/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package app.gyrolet.mpvrx.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * App slider: a Material 3 slider with the app's step/state handling.
 *
 * Non-finite or inverted ranges fall back to the same material, so a preference that has not
 * loaded yet can never produce an unmeasurable track.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  steps: Int = 0,
  onValueChangeFinished: (() -> Unit)? = null,
  colors: SliderColors = SliderDefaults.colors(),
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
  onInteractionChange: (Boolean) -> Unit = {},
) {
  val pressed by interactionSource.collectIsPressedAsState()
  val dragged by interactionSource.collectIsDraggedAsState()
  LaunchedEffect(pressed, dragged) { onInteractionChange(pressed || dragged) }
  val materialState = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
  materialState.value = value
  androidx.compose.material3.Slider(
    state = materialState,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    colors = colors,
    interactionSource = interactionSource,
  )
}

/** App range slider: Material 3 [androidx.compose.material3.RangeSlider] with the app's colours. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRangeSlider(
  value: ClosedFloatingPointRange<Float>,
  onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  steps: Int = 0,
  onValueChangeFinished: (() -> Unit)? = null,
  colors: SliderColors = SliderDefaults.colors(),
) {
  val state = remember(steps, valueRange) { RangeSliderState(value.start, value.endInclusive, steps) }
  state.startValue = value.start
  state.endValue = value.endInclusive
  androidx.compose.material3.RangeSlider(
    state = state,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    colors = colors,
  )
}
