/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.ui.player.ytdlp

import app.gyrolet.mpvrx.preferences.SubtitlesPreferences
import app.gyrolet.mpvrx.preferences.YtdlPreferences
import app.gyrolet.mpvrx.utils.media.normalizePlaybackLanguageTag

enum class YtdlPlaylistMode(
  val title: String,
) {
  DEFAULT("yt-dlp default"),
  SINGLE_VIDEO("Single video only"),
  WHOLE_PLAYLIST("Whole playlist"),
}

data class YtdlpOptionSettings(
  val writeSubs: Boolean = true,
  val writeAutoSubs: Boolean = false,
  val subtitleLanguages: String = "",
  val userAgent: String = "",
  val referer: String = "",
  val cookiesFile: String = "",
  val javascriptRuntime: String = "",
  val proxy: String = "",
  val extractorArgs: String = "",
  val geoBypass: Boolean = false,
  val playlistMode: YtdlPlaylistMode = YtdlPlaylistMode.DEFAULT,
  val liveFromStart: Boolean = false,
  val sponsorBlockMark: String = "",
  val sponsorBlockRemove: String = "",
  val rawOptions: String = "",
) {
  companion object {
    fun fromPreferences(
      ytdlPreferences: YtdlPreferences,
      subtitlesPreferences: SubtitlesPreferences,
    ): YtdlpOptionSettings {
      val explicitSubtitleLanguages = ytdlPreferences.subtitleLanguages.get()
      val preferredSubtitleLanguages =
        subtitlesPreferences.preferredLanguages
          .get()
          .split(",")
          .mapNotNull(::normalizePlaybackLanguageTag)
          .map { it.substringBefore('-') }
          .distinct()
          // yt-dlp uses full-match regexes; include en-US and the ASR source tag en-orig.
          .map { "$it(?:-.*)?" }
          .joinToString(",")
      return YtdlpOptionSettings(
        writeSubs = ytdlPreferences.writeSubs.get(),
        writeAutoSubs = ytdlPreferences.writeAutoSubs.get(),
        subtitleLanguages = explicitSubtitleLanguages.ifBlank { preferredSubtitleLanguages.ifBlank { "all" } },
        userAgent = ytdlPreferences.customUserAgent.get(),
        referer = ytdlPreferences.referer.get(),
        cookiesFile = ytdlPreferences.cookiesFile.get(),
        proxy = ytdlPreferences.proxy.get(),
        extractorArgs = ytdlPreferences.extractorArgs.get(),
        geoBypass = ytdlPreferences.geoBypass.get(),
        playlistMode = ytdlPreferences.playlistMode.get(),
        liveFromStart = ytdlPreferences.liveFromStart.get(),
        sponsorBlockMark = ytdlPreferences.sponsorBlockMark.get(),
        sponsorBlockRemove = ytdlPreferences.sponsorBlockRemove.get(),
        rawOptions = ytdlPreferences.customRawOptions.get(),
      )
    }
  }
}
