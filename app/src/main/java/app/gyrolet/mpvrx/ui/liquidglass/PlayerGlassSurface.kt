/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package app.gyrolet.mpvrx.ui.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Surface treatment: translucent panel material, independent of the video renderer. */
internal val LocalPlayerGlassSurfaceActive = staticCompositionLocalOf { false }

@Composable
internal fun playerGlassContainerColor(
  color: Color,
  selected: Boolean = false,
  frosted: Boolean = LocalPlayerGlassSurfaceActive.current,
): Color = if (frosted) color.copy(alpha = color.alpha * (if (selected) 0.65f else 0.35f)) else color

/**
 * Shared material for player sheets and movable panels: a translucent gradient fill with a lit
 * top rim, so rows stacked inside one container still read against the video behind them.
 */
@Composable
internal fun Modifier.playerGlassSurface(
  shape: Shape,
  containerColor: Color,
  enabled: Boolean = true,
): Modifier {
  if (!enabled) return this
  val tint =
    remember(containerColor) {
      // Preserve the player's original 80% frosted backing. Rows inside it provide lighter
      // 35% / 65% resting / selected surfaces, rather than opaque cards hiding the video.
      Brush.verticalGradient(
        0f to containerColor.copy(alpha = containerColor.alpha.coerceAtMost(0.86f)),
        0.25f to containerColor.copy(alpha = containerColor.alpha.coerceAtMost(0.80f)),
        1f to containerColor.copy(alpha = containerColor.alpha.coerceAtMost(0.80f)),
      )
    }
  val rim =
    remember {
      Brush.verticalGradient(
        listOf(
          Color.White.copy(alpha = 0.18f),
          Color.White.copy(alpha = 0.04f),
        ),
      )
    }
  return this.then(Modifier.background(tint, shape).border(1.dp, rim, shape))
}
