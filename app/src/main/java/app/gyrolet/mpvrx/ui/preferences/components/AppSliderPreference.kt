package app.gyrolet.mpvrx.ui.preferences.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.gyrolet.mpvrx.ui.preferences.ExpressivePreferenceItem
import app.gyrolet.mpvrx.ui.preferences.playerSettingAvailability
import app.gyrolet.mpvrx.ui.preferences.playerSettingSummary

@Composable
fun AppSliderPreference(
  value: Float,
  onValueChange: (Float) -> Unit,
  sliderValue: Float,
  onSliderValueChange: (Float) -> Unit,
  title: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  valueSteps: Int = 0,
  enabled: Boolean = true,
  icon: (@Composable () -> Unit)? = null,
  summary: (@Composable () -> Unit)? = null,
  valueText: (@Composable () -> Unit)? = null,
) {
  val availability = playerSettingAvailability(modifier)
  if (!availability.visible) return
  val canChange = enabled && availability.enabled
  ExpressivePreferenceItem(modifier = modifier) {
    me.zhanghai.compose.preference.SliderPreference(
      value = value,
      onValueChange = { if (canChange) onValueChange(it) },
      sliderValue = sliderValue,
      onSliderValueChange = { if (canChange) onSliderValueChange(it) },
      title = title,
      valueRange = valueRange,
      valueSteps = valueSteps,
      enabled = canChange,
      icon = icon,
      summary = playerSettingSummary(availability, enabled, summary),
      valueText = valueText,
    )
  }
}
