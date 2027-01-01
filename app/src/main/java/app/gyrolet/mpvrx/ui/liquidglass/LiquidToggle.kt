package app.gyrolet.mpvrx.ui.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import app.gyrolet.mpvrx.ui.theme.AppMotion
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LiquidToggle(
  selected: () -> Boolean,
  onSelect: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  enabled: Boolean = true,
  isInteractive: Boolean = true,
) {
  val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
  // The off thumb must remain distinct from the translucent track in both palettes.
  val unselectedFilm = MaterialTheme.colorScheme.onSurfaceVariant
  val selectedFilm = lerp(MaterialTheme.colorScheme.primaryContainer, accentColor, 0.35f)
  val currentSelected = rememberUpdatedState(selected)
  val currentOnSelect = rememberUpdatedState(onSelect)
  val reduceMotion = AppMotion.shouldReduceMotion()

  val density = LocalDensity.current
  val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
  val dragWidth = with(density) { 20f.dp.toPx() }
  val animationScope = rememberCoroutineScope()
  var didDrag by remember { mutableStateOf(false) }
  var fraction by remember { mutableFloatStateOf(if (selected()) 1f else 0f) }
  val dampedDragAnimation =
    remember(animationScope, enabled, isLtr, dragWidth, reduceMotion) {
      DampedDragAnimation(
        animationScope = animationScope,
        initialValue = fraction,
        valueRange = 0f..1f,
        visibilityThreshold = 0.001f,
        initialScale = 1f,
        pressedScale = if (reduceMotion) 1f else 1.5f,
        onDragStarted = {},
        onDragStopped = {
          if (!enabled) return@DampedDragAnimation
          if (didDrag) {
            val target = if (fraction >= 0.5f) 1f else 0f
            fraction = target
            currentOnSelect.value(target == 1f)
            animateToValue(target)
            didDrag = false
          } else {
            val target = if (currentSelected.value()) 0f else 1f
            fraction = target
            currentOnSelect.value(target == 1f)
            animateToValue(target)
          }
        },
        onDrag = { _, dragAmount ->
          if (!enabled) return@DampedDragAnimation
          if (!didDrag) {
            didDrag = dragAmount.x != 0f
          }
          val delta = dragAmount.x / dragWidth
          val newFraction =
            if (isLtr) {
              (fraction + delta).fastCoerceIn(0f, 1f)
            } else {
              (fraction - delta).fastCoerceIn(0f, 1f)
            }
          fraction = newFraction
          snapToValue(newFraction)
        },
      )
    }
  LaunchedEffect(Unit) {
    snapshotFlow { currentSelected.value() }
      .collectLatest { isSelected ->
        val target = if (isSelected) 1f else 0f
        if (target != fraction) {
          fraction = target
          dampedDragAnimation.animateToValue(target)
        }
      }
  }

  Box(
    modifier.alpha(if (enabled) 1f else 0.38f),
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      Modifier
        .clip(Capsule())
        .drawBehind {
          val frac = dampedDragAnimation.value
          drawRect(lerp(trackColor, accentColor, frac))
        }.size(64f.dp, 28f.dp),
    )

    Box(
      Modifier
        .graphicsLayer {
          val frac = dampedDragAnimation.value
          val padding = 2f.dp.toPx()
          translationX =
            if (isLtr) {
              lerp(padding, padding + dragWidth, frac)
            } else {
              lerp(-padding, -(padding + dragWidth), frac)
            }
        }.semantics {
          role = Role.Switch
          toggleableState = ToggleableState(selected())
        }.then(if (isInteractive && enabled) dampedDragAnimation.modifier else Modifier)
        .outsideShadow(Capsule(), radius = 4f.dp, color = Color.Black.copy(alpha = 0.05f))
        .drawWithCache {
          val outline = Capsule().createOutline(size, layoutDirection, this)
          onDrawBehind {
            val progress = dampedDragAnimation.pressProgress.coerceIn(0f, 1f)
            val selection = dampedDragAnimation.value.coerceIn(0f, 1f)
            val film =
              if (currentSelected.value()) {
                lerp(unselectedFilm, selectedFilm, selection)
                  .copy(alpha = 0.58f - 0.16f * progress)
              } else {
                unselectedFilm
              }
            drawOutline(outline, film)
            if (progress > 0f) {
              drawOutline(
                outline,
                Color.White.copy(alpha = 0.35f * progress),
                style = Stroke(1.dp.toPx()),
              )
            }
          }
        }.size(40f.dp, 24f.dp),
    )
  }
}
