/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.rust

import app.gyrolet.mpvrx.utils.media.SubtitleDirectoryListing as PlatformListing
import app.gyrolet.mpvrx.utils.media.SubtitleDirectorySource as PlatformSource
import app.gyrolet.mpvrx.utils.media.SubtitleDiscoveryPure
import app.gyrolet.mpvrx.utils.media.SubtitleEntryCandidate
import app.gyrolet.mpvrx.utils.media.SubtitleFindRequest as PlatformRequest

/** Rust implementation of [SubtitleDiscoveryPure] through the UniFFI foreign listing callback. */
object RustSubtitleDiscoveryPure : SubtitleDiscoveryPure {
  private val available: Boolean by lazy { runCatching { rustHello() }.isSuccess }

  fun isAvailable(): Boolean = available

  override fun find(
    request: PlatformRequest,
    source: PlatformSource,
  ): List<SubtitleEntryCandidate> {
    val rustRequest =
      SubtitleFindRequest(
        directoryPath = request.directoryPath,
        videoFileName = request.videoFileName,
        videoPath = request.videoPath,
        languageNames = request.languageNames,
        countryCodes = request.countryCodes,
      )
    val rustSource =
      object : SubtitleDirectorySource {
        override fun shouldContinue(): Boolean = source.shouldContinue()

        override fun list(
          path: String,
          limit: UInt,
        ): SubtitleListingInfo {
          val listing: PlatformListing = source.list(path, limit.toInt())
          return SubtitleListingInfo(
            entries =
              listing.entries.map { entry ->
                SubtitleEntryInfo(
                  name = entry.name,
                  path = entry.path,
                  isDirectory = entry.isDirectory,
                  size = entry.size,
                )
              },
            complete = listing.complete,
          )
        }
      }
    return findSubtitles(rustRequest, rustSource).map { entry ->
      SubtitleEntryCandidate(
        name = entry.name,
        path = entry.path,
        isDirectory = entry.isDirectory,
        size = entry.size,
      )
    }
  }
}
