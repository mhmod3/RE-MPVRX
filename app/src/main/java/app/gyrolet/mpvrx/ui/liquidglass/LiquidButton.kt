/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package app.gyrolet.mpvrx.ui.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.dp
import app.gyrolet.mpvrx.ui.player.controls.PlayerButtonAlpha
import app.gyrolet.mpvrx.ui.player.controls.components.LocalPlayerButtonsOpacity

/** The button's optical surface without any size, focus, or pointer behavior. */
@Composable
internal fun Modifier.liquidControlBackground(
  shape: Shape,
  surfaceColor: Color,
  tint: Color = Color.Unspecified,
  transform: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier {
  // Resting surface: a soft gradient fill with a lit rim, matching the frosted player panels,
  // so the control keeps its shape without sampling what sits behind it.
  val baseColor =
    when {
      surfaceColor.isSpecified -> surfaceColor
      tint.isSpecified -> tint
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
  val level = LocalPlayerButtonsOpacity.current
  val fill =
    Brush.verticalGradient(
      0f to baseColor.copy(alpha = PlayerButtonAlpha.glassTint(0.68f, level)),
      0.45f to baseColor.copy(alpha = PlayerButtonAlpha.glassTint(0.42f, level)),
      1f to baseColor.copy(alpha = PlayerButtonAlpha.glassTint(0.58f, level)),
    )
  val rim =
    Brush.linearGradient(
      listOf(
        Color.White.copy(alpha = 0.43f),
        Color.White.copy(alpha = 0.10f),
        baseColor.copy(alpha = 0.30f),
      ),
    )
  return (if (transform == null) this else graphicsLayer(transform))
    .outsideShadow(shape, radius = 6.dp)
    .clip(shape)
    .background(fill, shape)
    .border(1.dp, rim, shape)
}
