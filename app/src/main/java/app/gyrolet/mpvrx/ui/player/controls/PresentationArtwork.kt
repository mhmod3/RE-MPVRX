/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package app.gyrolet.mpvrx.ui.player.controls

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gyrolet.mpvrx.preferences.AudioPreferences
import app.gyrolet.mpvrx.preferences.preference.collectAsState
import app.gyrolet.mpvrx.ui.icons.Icon
import app.gyrolet.mpvrx.ui.icons.Icons
import app.gyrolet.mpvrx.ui.player.PlaybackItem
import app.gyrolet.mpvrx.ui.player.PlaybackPhase
import app.gyrolet.mpvrx.ui.player.PlaybackSession
import app.gyrolet.mpvrx.ui.player.PlayerViewModel
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.koin.compose.koinInject

/**
 * Album art for audio switched to the video layout. PlayerActivity keeps it as a window layer
 * below mpv's OSD layer, so statistics and subtitles draw on top of it.
 * [onBackdrop] receives its recording: the video layout's Liquid Glass samples that instead of
 * mpv's empty video output.
 */
@Composable
@Suppress("ViewModelForwarding")
internal fun PresentationArtwork(
  viewModel: PlayerViewModel,
  onBackdrop: (LayerBackdrop?) -> Unit,
) {
  val isAudioOnly by viewModel.isAudioOnly.collectAsStateWithLifecycle()
  val defaultAudioLayout by viewModel.defaultAudioLayout.collectAsStateWithLifecycle()
  // Artwork is the player backdrop only when the media plays without a video track.
  if (!isAudioOnly && defaultAudioLayout != true) return

  val session by PlaybackSession.state.collectAsStateWithLifecycle()
  val queue by PlaybackSession.queue.collectAsStateWithLifecycle()
  val scene = rememberLayerBackdrop()
  DisposableEffect(scene) {
    onBackdrop(scene)
    onDispose { onBackdrop(null) }
  }
  key(session.generation) {
    AudioArtworkVideoBackground(
      viewModel = viewModel,
      item = session.currentItem ?: queue.currentItem,
      modifier = Modifier.layerBackdrop(scene),
    )
  }
}

@Composable
private fun AudioArtworkVideoBackground(
  viewModel: PlayerViewModel,
  item: PlaybackItem?,
  modifier: Modifier = Modifier,
) {
  val session by PlaybackSession.state.collectAsStateWithLifecycle()
  val path by PlaybackSession.propString["path"].collectAsStateWithLifecycle()
  val streamPath by PlaybackSession.propString["stream-open-filename"].collectAsStateWithLifecycle()
  val source =
    item?.originalUri?.takeIf { it.isNotBlank() }
      ?: item?.playableUri?.takeIf { it.isNotBlank() }
      ?: path?.takeIf { it.isNotBlank() }
      ?: streamPath
  val artworkUri = item?.artworkUri?.takeIf { it.isNotBlank() }
  val metadata = rememberAudioPresentationMetadata(source, artworkUri)
  val artwork = metadata?.artwork
  val mediaTitle by PlaybackSession.propString["media-title"].collectAsStateWithLifecycle()
  val hasMpvAlbumArt by viewModel.hasAlbumArt.collectAsStateWithLifecycle()
  val mpvArtwork =
    rememberMpvAlbumArt(
      enabled = artwork == null && hasMpvAlbumArt && session.phase == PlaybackPhase.READY,
      key = session.generation,
    )
  val bitmap = artwork ?: mpvArtwork
  val statisticsPage by PlaybackSession.visibleStatisticsPage.collectAsStateWithLifecycle()
  val osdLayer by PlaybackSession.osdOverlayAttached.collectAsStateWithLifecycle()
  // Without FongMi's OSD layer, mpv draws statistics only into the video Surface underneath.
  if (statisticsPage != 0 && !osdLayer) return

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surfaceContainer),
    contentAlignment = Alignment.Center,
  ) {
    if (bitmap != null) {
      val image = remember(bitmap) { bitmap.asImageBitmap() }
      Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = Icons.RoundedFilled.Audiotrack,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(96.dp),
      )
    }
  }
}
