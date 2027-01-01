/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.ui.player.controls.components

import android.content.res.Configuration.ORIENTATION_PORTRAIT
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import app.gyrolet.mpvrx.preferences.preference.collectAsState
import app.gyrolet.mpvrx.ui.liquidglass.outsideShadow
import app.gyrolet.mpvrx.ui.player.PlayerActivity
import app.gyrolet.mpvrx.ui.player.PlayerViewModel
import com.kyant.shapes.Capsule
import `is`.xyz.mpv.Utils
import kotlinx.coroutines.flow.StateFlow

private val compactSpeedIndicatorWidth = 32.dp

/** Equal-width digits where the font supports them. */
fun TextStyle.withTabularDigits(): TextStyle = copy(fontFeatureSettings = "tnum")

// Signs and separators that locale-formatted numbers may use: ASCII/Unicode minus, plus, Arabic separators.
private const val NUMERIC_PUNCTUATION = "+-\u2212.,\u066B\u066C"

/** Wording without numbers: "Zoom: 95%" and "Zoom: −100%" share a key, a different message does not. */
private fun numericWidthKey(text: String): String =
  text.filterNot {
    it.isDigit() || it in NUMERIC_PUNCTUATION || Character.getType(it) == Character.FORMAT.toInt()
  }

/**
 * Shared anti-jitter sizing for every live-number indicator on the player. While the wording of [text]
 * stays the same the element can grow but never shrink, so digits with different glyph widths cannot
 * make it jitter; new wording lets it fit its content again.
 */
@Composable
fun Modifier.stableNumericWidth(text: String): Modifier {
  // Layout-only memory: not snapshot state, so widening never triggers recomposition.
  val widestPx = remember(numericWidthKey(text)) { intArrayOf(0) }
  return layout { measurable, constraints ->
    val minWidth = maxOf(constraints.minWidth, widestPx[0]).coerceAtMost(constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = minWidth))
    widestPx[0] = maxOf(widestPx[0], placeable.width)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
  }
}

@Composable
private fun rememberPlayerUpdateOffset(): State<androidx.compose.ui.unit.Dp> {
  val activity = LocalActivity.current as? PlayerActivity
  val playerViewModel =
    remember(activity) {
      activity?.let { ViewModelProvider(it)[PlayerViewModel::class.java] }
    }

  val controlsShown = playerViewModel?.controlsShown?.collectAsState()?.value ?: false
  val controlsLocked = playerViewModel?.areControlsLocked?.collectAsState()?.value ?: false
  val brightnessSliderShown = playerViewModel?.isBrightnessSliderShown?.collectAsState()?.value ?: false
  val volumeSliderShown = playerViewModel?.isVolumeSliderShown?.collectAsState()?.value ?: false
  val areButtonsVisible = controlsShown && !controlsLocked && !brightnessSliderShown && !volumeSliderShown
  val isPortrait = LocalConfiguration.current.orientation == ORIENTATION_PORTRAIT

  // Keep mpvRx's current visible-control placement intact (104dp portrait / 64dp landscape).
  // mpvRex moves its OSD toward the top when controls disappear. Applying that movement as an
  // internal offset avoids touching the carefully tuned PlayerControls constraints and padding.
  val targetOffset =
    if (areButtonsVisible) {
      0.dp
    } else if (isPortrait) {
      (-40).dp
    } else {
      (-32).dp
    }

  return animateDpAsState(
    targetValue = targetOffset,
    animationSpec = spring(),
    label = "player_update_controls_offset",
  )
}

/** Shared container for every player pill; [stableWidthText] keeps it from jittering as numbers change. */
@Composable
fun PlayerUpdate(
  modifier: Modifier = Modifier,
  stableWidthText: String = "",
  content: @Composable () -> Unit = {},
) {
  val controlsOffset = rememberPlayerUpdateOffset()
  // Capture composable-context colors before entering DrawScope lambdas
  val pillColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
  val contentColor = MaterialTheme.colorScheme.onSurface

  val pillModifier =
    Modifier
      .outsideShadow(Capsule(), radius = 8.dp)
      .clip(Capsule())
      .background(pillColor)
}

@Composable
fun SeekPlayerUpdate(
  currentTime: String,
  seekDelta: String,
  modifier: Modifier = Modifier,
) {
  val stableTextStyle = MaterialTheme.typography.bodyMedium.withTabularDigits()
  PlayerUpdate(modifier, stableWidthText = "$currentTime $seekDelta") {
    Row(
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = currentTime,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
        style = stableTextStyle,
      )

      Text(
        text = " $seekDelta",
        fontWeight = FontWeight.Normal,
        textAlign = TextAlign.Center,
        style = stableTextStyle,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
      )
    }
  }
}

/**
 * The swipe-seek chip. It reads the swipe's live target itself and recomposes only when a shown
 * second changes, so a fast swipe never re-runs the player controls around it.
 */
@Composable
fun HorizontalSeekPlayerUpdate(
  startPosition: Float,
  position: StateFlow<Float>,
  modifier: Modifier = Modifier,
) {
  val positionState = position.collectAsState()
  val seconds by remember { derivedStateOf { positionState.value.toInt() } }
  val deltaSeconds by remember(startPosition) { derivedStateOf { (positionState.value - startPosition).toInt() } }
  val currentTime = remember(seconds) { formatSeekTime(seconds) }
  val seekDelta =
    remember(deltaSeconds) {
      if (deltaSeconds >= 0) "+${formatSeekTime(deltaSeconds)}" else "-${formatSeekTime(-deltaSeconds)}"
    }
  SeekPlayerUpdate(currentTime = currentTime, seekDelta = "[$seekDelta]", modifier = modifier)
}

private fun formatSeekTime(seconds: Int): String {
  val absSeconds = kotlin.math.abs(seconds)
  val hours = absSeconds / 3600
  val minutes = (absSeconds % 3600) / 60
  val secs = absSeconds % 60
  return if (hours > 0) {
    String.format("%d:%02d:%02d", hours, minutes, secs)
  } else {
    String.format("%02d:%02d", minutes, secs)
  }
}
