/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.ui.player

import android.content.Context
import android.net.Uri
import app.gyrolet.mpvrx.database.repository.PlaylistRepository
import app.gyrolet.mpvrx.utils.logging.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext

/**
 * The favorite of what is playing, shared by the music player's heart, the media notification and
 * the home-screen widget. They all read and change the same entry here, so a tap on one shows on
 * the others.
 *
 * Favorites live in the local playlist database: with the media-server browsing removed there is no
 * remote library left to mirror a star into.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal object PlaybackFavorites {
  private const val TAG = "PlaybackFavorites"

  private val playlists by lazy { GlobalContext.get().get<PlaylistRepository>() }
  private val scope =
    CoroutineScope(
      SupervisorJob() +
        Dispatchers.IO +
        CoroutineExceptionHandler { _, error -> Log.e(TAG, "Favorite update failed", error) },
    )
  private val toggleLock = Mutex()

  // The item the music player last showed. Its favorite stays a music one, whatever kind of media it
  // is, so the notification keeps the heart the player showed.
  private val musicPlayerItem = MutableStateFlow<String?>(null)

  /** The music player shows [item]: its favorite is a music one, in the notification too. */
  fun showInMusicPlayer(item: PlaybackItem) {
    musicPlayerItem.value = item.stableId
  }

  /** [playsAsAudio]: [item] plays as music, so its favorite belongs with the music ones. */
  fun observe(
    context: Context,
    item: PlaybackItem,
    playsAsAudio: Boolean,
  ): Flow<Boolean> {
    val appContext = context.applicationContext
    return musicPlayerItem
      .map { it == item.stableId }
      .distinctUntilChanged()
      .flatMapLatest { inMusicPlayer ->
        flow {
          val target = target(appContext, item, playsAsAudio || inMusicPlayer)
          emitAll(playlists.observeIsFavorite(target.paths, target.isAudio))
        }
      }.distinctUntilChanged()
      .flowOn(Dispatchers.IO)
  }

  /** The current state, as the home-screen widget shows it. */
  suspend fun isFavorite(
    context: Context,
    item: PlaybackItem,
    playsAsAudio: Boolean,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val target = target(context.applicationContext, item, playsAsAudio || musicPlayerItem.value == item.stableId)
      playlists.isFavorite(target.paths, target.isAudio)
    }

  /** Flips the favorite of [item]. Returns the new state, or null when there is nothing to save it under. */
  suspend fun toggle(
    context: Context,
    item: PlaybackItem,
    title: String,
    playsAsAudio: Boolean,
  ): Boolean? {
    val appContext = context.applicationContext
    // Finishes even when the screen that asked for it goes away.
    return scope
      .async {
        toggleLock.withLock {
          val target = target(appContext, item, playsAsAudio || musicPlayerItem.value == item.stableId)
          if (target.paths.isEmpty()) return@withLock null
          val favorite = !playlists.isFavorite(target.paths, target.isAudio)
          playlists.markFavorite(target.paths, title, target.isAudio, favorite)
          MediaPlayerWidget.requestPillUpdate(appContext)
          favorite
        }
      }.await()
  }

  private suspend fun target(
    context: Context,
    item: PlaybackItem,
    playsAsAudio: Boolean,
  ): Target {
    // A file descriptor is a one-off handle; the content URI it came from names the media.
    val sources =
      listOf(item.originalUri, item.playableUri)
        .filter { it.isNotBlank() && !it.startsWith("fd://") }
        .distinct()
    val localPath = sources.firstNotNullOfOrNull { localPath(context, it) }
    return Target(
      paths = (listOfNotNull(localPath) + sources).distinct(),
      isAudio = playsAsAudio || item.declaredMediaKind() == DeclaredPlaybackMediaKind.AUDIO,
    )
  }

  /** The file behind a local source, the path the music player used to save favorites under. */
  private fun localPath(
    context: Context,
    source: String,
  ): String? =
    if (source.startsWith("/")) {
      source
    } else {
      runCatching { Uri.parse(source).resolveLocalPath(context) }.getOrNull()
    }

  private class Target(
    /** Every path the item may be saved under; a new favorite uses the first. */
    val paths: List<String>,
    val isAudio: Boolean,
  )
}
