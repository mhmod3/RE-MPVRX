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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gyrolet.mpvrx.domain.thumbnail.calculateThumbnailSampleSize
import app.gyrolet.mpvrx.ui.player.FongMiMpv
import app.gyrolet.mpvrx.domain.thumbnail.EmbeddedArtworkResolver
import app.gyrolet.mpvrx.domain.thumbnail.getArtwork
import app.gyrolet.mpvrx.domain.thumbnail.isLocalArtworkSource
import app.gyrolet.mpvrx.preferences.BrowserPreferences
import app.gyrolet.mpvrx.preferences.preference.collectAsState
import app.gyrolet.mpvrx.ui.icons.Icon
import app.gyrolet.mpvrx.ui.icons.Icons
import app.gyrolet.mpvrx.ui.player.EmbeddedMotionArtwork
import app.gyrolet.mpvrx.ui.player.PlaybackItem
import app.gyrolet.mpvrx.ui.player.PlaybackPhase
import app.gyrolet.mpvrx.ui.player.PlaybackSession
import app.gyrolet.mpvrx.ui.player.resolveUri
import app.gyrolet.mpvrx.ui.player.PlayerViewModel
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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


internal data class AudioPresentationMetadata(
  val artwork: Bitmap?,
  val artist: String?,
  val motionArtwork: ByteArray? = null,
  val folderMotionArtworkUri: String? = null,
)

/**
 * One bounded native-metadata pipeline for the current song, swipe previews, and queue rows.
 *
 * Previously each consumer created its own MediaMetadataRetriever (and the current track created a
 * second retriever just for artist fallback), so entering Now Playing could parse the same file
 * several times and hold several native retrievers concurrently. The cache is byte-sized by
 * artwork memory, metadata-only/missing-art entries still consume a small fixed weight, and the
 * mutex intentionally serializes cache misses to cap native decoder/retriever pressure.
 */
private object AudioPresentationMetadataCache {
  private const val MAX_CACHE_KB = 16 * 1024
  private const val METADATA_ONLY_WEIGHT_KB = 64

  @Volatile private var loadMutex = Mutex()
  private var activeRevision = -1L

  fun invalidate(revision: Long) =
    synchronized(cache) {
      if (activeRevision != revision) {
        activeRevision = revision
        cache.evictAll()
        loadMutex = Mutex()
      }
    }

  private val cache =
    object : LruCache<String, AudioPresentationMetadata>(MAX_CACHE_KB) {
      override fun sizeOf(
        key: String,
        value: AudioPresentationMetadata,
      ): Int =
        maxOf(
          METADATA_ONLY_WEIGHT_KB,
          ((value.artwork?.byteCount ?: 0) + (value.motionArtwork?.size ?: 0)) / 1024,
        )
    }

  private fun cacheKey(
    pathOrUri: String,
    artworkUri: String?,
  ): String = "$pathOrUri\u0000${artworkUri.orEmpty()}"

  private fun fullKey(
    pathOrUri: String,
    artworkUri: String?,
    generator: app.gyrolet.mpvrx.preferences.ThumbnailGenerator,
    revision: Long,
  ): String = "${cacheKey(pathOrUri, artworkUri)}|$generator|$revision"

  fun fromMemory(
    pathOrUri: String?,
    artworkUri: String?,
    generator: app.gyrolet.mpvrx.preferences.ThumbnailGenerator,
    revision: Long,
  ): AudioPresentationMetadata? {
    if (pathOrUri.isNullOrBlank()) return null
    val key = fullKey(pathOrUri, artworkUri, generator, revision)
    return synchronized(cache) { cache.get(key) }
  }

  suspend fun resolve(
    context: android.content.Context,
    pathOrUri: String,
    artworkUri: String?,
    repository: app.gyrolet.mpvrx.domain.thumbnail.ThumbnailRepository,
    generator: app.gyrolet.mpvrx.preferences.ThumbnailGenerator,
    revision: Long,
  ): AudioPresentationMetadata =
    withContext(Dispatchers.IO) {
      val key = fullKey(pathOrUri, artworkUri, generator, revision)
      synchronized(cache) { cache.get(key) }?.let { return@withContext it }

      val networkSource =
        app.gyrolet.mpvrx.domain.network.NetworkPlaybackUri
          .parse(pathOrUri)
      if (networkSource != null) {
        val loaded =
          AudioPresentationMetadata(
            artwork =
              EmbeddedArtworkResolver.decodeArtworkUri(context, artworkUri)
                ?: repository.getNetworkAudioArtwork(networkSource.connectionId, networkSource.path.value, 960),
            artist = null,
          )
        synchronized(cache) { if (activeRevision == revision) cache.put(key, loaded) }
        return@withContext loaded
      }

      // An old native retriever may still be unwinding; Android artwork must not wait for it.
      val localFolderMotion =
        app.gyrolet.mpvrx.domain.thumbnail.EmbeddedArtworkCandidates
          .audioFolderMotionPath(pathOrUri)
      if (
        isLocalArtworkSource(pathOrUri) &&
        generator != app.gyrolet.mpvrx.preferences.ThumbnailGenerator.Native &&
        generator != app.gyrolet.mpvrx.preferences.ThumbnailGenerator.MediaStore &&
        !pathOrUri.startsWith("content://", ignoreCase = true) &&
        localFolderMotion == null
      ) {
        val loaded =
          AudioPresentationMetadata(
            artwork = repository.getArtwork(pathOrUri),
            artist = null,
          )
        synchronized(cache) { if (activeRevision == revision) cache.put(key, loaded) }
        return@withContext loaded
      }
      loadMutex.withLock {
        synchronized(cache) { cache.get(key) }?.let { return@withLock it }
        val cleanPath =
          when {
            pathOrUri.startsWith("file://") -> Uri.parse(pathOrUri).path ?: pathOrUri.removePrefix("file://")
            pathOrUri.startsWith("content://") -> {
              val uri = Uri.parse(pathOrUri)
              uri.resolveUri(context, allowFdFallback = false)
            }
            else -> pathOrUri
          }
        val nativeArtworkUri =
          artworkUri?.takeUnless {
            isLocalArtworkSource(pathOrUri) && Uri.parse(it).authority == android.provider.MediaStore.AUTHORITY
          }
        val explicitArtwork = EmbeddedArtworkResolver.decodeArtworkUri(context, nativeArtworkUri)
        val isNetworkStream =
          pathOrUri.startsWith("http://", ignoreCase = true) || pathOrUri.startsWith("https://", ignoreCase = true)
        val retriever = if (!isNetworkStream) MediaMetadataRetriever() else null
        val loaded =
          try {
            if (retriever != null) {
              if (cleanPath != null && java.io.File(cleanPath).canRead()) {
                retriever.setDataSource(cleanPath)
              } else if (pathOrUri.startsWith("content://")) {
                val uri = Uri.parse(pathOrUri)
                try {
                  context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    retriever.setDataSource(pfd.fileDescriptor)
                  }
                } catch (_: Exception) {
                  retriever.setDataSource(context, uri)
                }
              } else {
                retriever.setDataSource(context, Uri.parse(pathOrUri))
              }
            }

            // Priority: embedded artwork, folder cover.jpg, then animated folder cover.mp4.
            val pictureBytes = retriever?.embeddedPicture
            val embeddedArtwork =
              retriever?.let {
                EmbeddedArtworkResolver.decodeRetrieverArtwork(it, pictureBytes)
              }
                ?: if (isLocalArtworkSource(pathOrUri) &&
                  generator != app.gyrolet.mpvrx.preferences.ThumbnailGenerator.MediaStore
                ) {
                  repository.getArtwork(pathOrUri)
                } else {
                  null
                }
            val sidecarArtwork =
              if (embeddedArtwork == null) {
                EmbeddedArtworkResolver.decodeAudioSidecar(cleanPath ?: pathOrUri)
              } else {
                null
              }
            // Keep a still image underneath while a selected motion cover buffers.
            val folderMotion =
              if (embeddedArtwork == null && sidecarArtwork == null) {
                app.gyrolet.mpvrx.domain.thumbnail.EmbeddedArtworkCandidates
                  .audioFolderMotionPath(cleanPath ?: pathOrUri)
              } else {
                null
              }
            AudioPresentationMetadata(
              artwork = embeddedArtwork ?: sidecarArtwork ?: explicitArtwork,
              artist =
                retriever?.let {
                  it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?: it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_AUTHOR)
                    ?: it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
                } ?: null,
              motionArtwork = EmbeddedMotionArtwork.animatedBytes(pictureBytes),
              folderMotionArtworkUri = folderMotion,
            )
          } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
          } catch (error: Exception) {
            app.gyrolet.mpvrx.utils.logging.Log
              .w("AudioPresentation", "Could not read audio metadata", error)
            val fallbackArtwork =
              (
                if (isLocalArtworkSource(pathOrUri) &&
                  generator != app.gyrolet.mpvrx.preferences.ThumbnailGenerator.MediaStore
                ) {
                  repository.getArtwork(pathOrUri)
                } else {
                  null
                }
              ) ?: explicitArtwork ?: if (cleanPath != null && !isNetworkStream) {
                EmbeddedArtworkResolver.decodeSidecar(cleanPath)
              } else {
                null
              }
            AudioPresentationMetadata(
              artwork = fallbackArtwork,
              artist = null,
              folderMotionArtworkUri =
                if (fallbackArtwork == null) {
                  localFolderMotion
                    ?: app.gyrolet.mpvrx.domain.thumbnail.EmbeddedArtworkCandidates.audioFolderMotionPath(
                      cleanPath ?: pathOrUri,
                    )
                } else {
                  null
                },
            )
          } finally {
            val _ = runCatching { retriever?.release() }
          }

        synchronized(cache) { if (activeRevision == revision) cache.put(key, loaded) }
        loaded
      }
    }
}

@Composable
internal fun rememberAudioPresentationMetadata(
  pathOrUri: String?,
  artworkUri: String? = null,
): AudioPresentationMetadata? {
  val context = LocalContext.current
  val repository = koinInject<app.gyrolet.mpvrx.domain.thumbnail.ThumbnailRepository>()
  val revision by repository.cacheRevision.collectAsState()
  val generator by koinInject<BrowserPreferences>().thumbnailGenerator.collectAsState()
  AudioPresentationMetadataCache.invalidate(revision)
  var metadata by remember(pathOrUri, artworkUri, generator, revision) {
    mutableStateOf(AudioPresentationMetadataCache.fromMemory(pathOrUri, artworkUri, generator, revision))
  }
  LaunchedEffect(pathOrUri, artworkUri, generator, revision) {
    if (pathOrUri.isNullOrBlank()) {
      metadata = null
    } else if (metadata == null) {
      metadata =
        AudioPresentationMetadataCache.resolve(context, pathOrUri, artworkUri, repository, generator, revision)
    }
  }
  return metadata
}

/** FongMi build: decodes the cover mpv parsed from the playing file, once per [key]. */
@Composable
internal fun rememberMpvAlbumArt(
  enabled: Boolean,
  key: Any?,
): Bitmap? {
  val active = enabled && FongMiMpv.isBuildSupported
  val artwork by produceState<Bitmap?>(null, active, key) {
    value =
      if (!active) {
        null
      } else {
        withContext(Dispatchers.IO) {
          PlaybackSession.albumArtBytes()?.let { bytes ->
            runCatching {
              // mpv album art can be a multi-megapixel embedded cover; sample it down instead of
              // allocating the full decode (same bounds-first pattern as decodeRetrieverArtwork).
              val bounds =
                android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
              android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
              if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                null
              } else {
                android.graphics.BitmapFactory.decodeByteArray(
                  bytes,
                  0,
                  bytes.size,
                  android.graphics.BitmapFactory.Options().apply {
                    inSampleSize =
                      calculateThumbnailSampleSize(bounds.outWidth, bounds.outHeight, 1024)
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                  },
                )
              }
            }.getOrNull()
          }
        }
      }
  }
  return artwork
}
