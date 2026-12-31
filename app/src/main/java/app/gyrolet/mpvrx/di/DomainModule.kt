/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.di

import app.gyrolet.mpvrx.domain.fonts.GoogleFontsRepository
import app.gyrolet.mpvrx.domain.hdr.HdrToysManager
import app.gyrolet.mpvrx.domain.hdr.MpvShaderRuntime
import app.gyrolet.mpvrx.domain.torrent.TorrentStreamingEngine
import app.gyrolet.mpvrx.network.AndroidCookieJar
import app.gyrolet.mpvrx.network.SharedHttpClient
import app.gyrolet.mpvrx.repository.GitHubContributorsRepository
import app.gyrolet.mpvrx.repository.IntroDbRepository
import app.gyrolet.mpvrx.repository.subtitle.OnlineSubtitleFileStore
import app.gyrolet.mpvrx.repository.subtitle.OnlineSubtitleOrchestrator
import app.gyrolet.mpvrx.repository.subtitlehub.MpvRxSubtitleHubRepository
import app.gyrolet.mpvrx.repository.wyzie.WyzieSearchRepository
import app.gyrolet.mpvrx.ui.player.MpvConfigCache
import app.gyrolet.mpvrx.ui.player.PlaybackSessionShaderRuntime
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.util.concurrent.TimeUnit

val domainModule =
  module {
    single { AndroidCookieJar() }
    single<OkHttpClient> {
      SharedHttpClient.derive {
        connectTimeout(30, TimeUnit.SECONDS)
        cookieJar(get<AndroidCookieJar>())
      }
    }
    single<MpvShaderRuntime> { PlaybackSessionShaderRuntime }
    single { MpvConfigCache(androidContext(), get()) }
    single { HdrToysManager(androidContext(), get()) }
    single { GoogleFontsRepository(androidContext(), get()) }
    single { OnlineSubtitleFileStore(androidContext(), get()) }
    single { WyzieSearchRepository(androidContext(), get(), get(), get(), get()) }
    single { MpvRxSubtitleHubRepository(get(), get(), get(), get()) }
    single { OnlineSubtitleOrchestrator(get<WyzieSearchRepository>(), get<MpvRxSubtitleHubRepository>()) }
    single { IntroDbRepository(get(), get(), androidContext()) }
    single { GitHubContributorsRepository(get(), get(), androidContext()) }
    single {
      app.gyrolet.mpvrx.data.lyrics
        .LrcLibApiService(get())
    }
    single {
      app.gyrolet.mpvrx.data.artwork
        .AppleMusicArtworkRepository(get())
    }
    single {
      app.gyrolet.mpvrx.data.artwork
        .TidalArtworkRepository(get())
    }
    single {
      app.gyrolet.mpvrx.data.artwork
        .SpotifyToken(androidContext(), get(), get())
    }
    single {
      app.gyrolet.mpvrx.data.artwork
        .SpotifyArtworkRepository(get(), get())
    }
    single {
      app.gyrolet.mpvrx.data.artwork
        .MotionArtworkResolver(get(), get(), get())
    }
    single {
      app.gyrolet.mpvrx.data.artwork
        .HighQualityArtworkRepository(androidContext(), get(), get())
    }
    single {
      app.gyrolet.mpvrx.data.lyrics
        .LyricsTranslationService(get())
    }
    single {
      app.gyrolet.mpvrx.repository.lyrics
        .LyricsRepository(androidContext(), get(), get())
    }
    single { TorrentStreamingEngine(androidContext()) }
    single {
      app.gyrolet.mpvrx.repository
        .SeerrRepository(get(), get(), get())
    }
  }
