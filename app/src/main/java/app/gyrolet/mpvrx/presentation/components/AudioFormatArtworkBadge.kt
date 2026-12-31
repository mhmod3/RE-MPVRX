package app.gyrolet.mpvrx.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.gyrolet.mpvrx.preferences.AppearancePreferences
import app.gyrolet.mpvrx.preferences.preference.collectAsState
import app.gyrolet.mpvrx.ui.player.AudioFormatInfo
import app.gyrolet.mpvrx.ui.player.controls.components.tvFocusHighlight
import org.koin.compose.koinInject

private val audioLogoGold = Color(0xFFFFD166)

@Composable
internal fun AudioFormatArtworkBadge(
  format: AudioFormatInfo?,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  onClickLabel: String? = null,
  isLoading: Boolean = false,
) {
  val logo = format?.artworkLogo ?: return
  val colorize by koinInject<AppearancePreferences>().colorizeMediaFormatBadges.collectAsState()
  val logoPainter = rememberAssetLogoPainter("audio_format_logos/${logo.asset}") ?: return
  val aspectRatio = logoPainter.intrinsicSize.width / logoPainter.intrinsicSize.height
  val ink = if (colorize) audioLogoGold else MaterialTheme.colorScheme.onSurface
  val inkFilter = remember(ink) { ColorFilter.tint(ink) }
  val actionModifier =
    if (onClick != null) {
      Modifier
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .tvFocusHighlight(MaterialTheme.shapes.small, enabled = !isLoading)
        .clickable(enabled = !isLoading, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    } else {
      Modifier
    }
  Box(modifier.then(actionModifier), contentAlignment = Alignment.BottomEnd) {
    Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
      Image(
        painter = logoPainter,
        contentDescription = format.details(stringResource(format.quality.labelRes)),
        contentScale = ContentScale.Fit,
        alpha = if (isLoading) 0.35f else 1f,
        colorFilter =
          when {
            logo.isMonochrome -> inkFilter
            !colorize -> GrayscaleLogoFilter
            else -> null
          },
        modifier = Modifier.size(MediaBadgeLogoHeight * aspectRatio, MediaBadgeLogoHeight),
      )
      if (isLoading) {
        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = ink, strokeWidth = 2.dp)
      }
    }
  }
}
