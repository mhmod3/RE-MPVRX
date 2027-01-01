package app.gyrolet.mpvrx.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.gyrolet.mpvrx.ui.liquidglass.outsideShadow

/** The selection action bar's surface: a shadowed capsule over the app background. */
@Composable
fun LiquidGlassEditingBarSurface(
  content: @Composable BoxScope.() -> Unit,
) {
  val shape = CircleShape
  val fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
  val surfaceModifier = Modifier.outsideShadow(shape, radius = 8.dp).clip(shape).background(fallbackColor)

  CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Box(modifier = surfaceModifier, content = content)
  }
}
