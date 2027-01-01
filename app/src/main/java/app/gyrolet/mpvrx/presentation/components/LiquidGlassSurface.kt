/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package app.gyrolet.mpvrx.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.gyrolet.mpvrx.ui.liquidglass.outsideShadow

enum class LiquidGlassStyle {
  MiniPlayer,
  Navigation,
}

/**
 * Floating surface shared by mini players and floating action bars: a shadowed, clipped panel
 * filled with [fallbackColor], tinted toward the container colour as it docks ([connectionProgress]).
 */
@Composable
fun LiquidGlassSurface(
  shape: Shape,
  modifier: Modifier = Modifier,
  style: LiquidGlassStyle = LiquidGlassStyle.Navigation,
  glassColor: Color,
  fallbackColor: Color,
  contentColor: Color = MaterialTheme.colorScheme.onSurface,
  glowStrength: Float = 1f,
  cornerRadius: Dp? = null,
  connectionProgress: Float = 0f,
  content: @Composable BoxScope.() -> Unit,
) {
  val connection = connectionProgress.coerceIn(0f, 1f)
  val surfaceTint =
    lerp(glassColor, MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.34f), connection)
  val shadowElevation: Dp = if (style == LiquidGlassStyle.MiniPlayer) 10.dp else 8.dp
  val fill = if (connection > 0f) surfaceTint else fallbackColor
  val surfaceModifier =
    modifier
      .outsideShadow(shape, radius = shadowElevation, color = Color.Black.copy(alpha = 0.16f * glowStrength))
      .clip(shape)
      .background(fill)

  CompositionLocalProvider(LocalContentColor provides contentColor) {
    Box(modifier = surfaceModifier, content = content)
  }
}
