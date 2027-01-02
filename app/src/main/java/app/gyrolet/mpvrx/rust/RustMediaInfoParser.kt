/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.rust

import app.gyrolet.mpvrx.utils.media.MediaInfoPureParser
import app.gyrolet.mpvrx.utils.media.ParsedMediaInfo

/** Rust implementation of [MediaInfoPureParser], backed by the UniFFI-generated bindings. */
object RustMediaInfoParser : MediaInfoPureParser {
  private val available: Boolean by lazy { runCatching { rustHello() }.isSuccess }

  /** False when this device/build cannot load `librust_re.so` (the selector falls back to Kotlin). */
  fun isAvailable(): Boolean = available

  override fun parse(
    fileName: String,
    maximumYear: Int,
  ): ParsedMediaInfo {
    val result = parseMediaInfo(fileName, maximumYear.coerceAtLeast(0).toUInt())
    return ParsedMediaInfo(
      title = result.title,
      year = result.year,
      season = result.season?.toInt(),
      episode = result.episode?.toInt(),
      episodeTitle = result.episodeTitle,
      type = result.mediaType,
      episodeEnd = result.episodeEnd?.toInt(),
      isEpisodeAmbiguous = result.isEpisodeAmbiguous,
    )
  }
}
