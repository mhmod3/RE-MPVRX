/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

/** One directory entry handed to the pure subtitle discovery (name-only, no file access). */
data class SubtitleEntryCandidate(
  val name: String,
  val path: String,
  val isDirectory: Boolean,
  val size: Long = -1L,
)

data class SubtitleDirectoryListing(
  val entries: List<SubtitleEntryCandidate>,
  val complete: Boolean = true,
)

data class SubtitleFindRequest(
  val directoryPath: String,
  val videoFileName: String,
  val videoPath: String?,
  val languageNames: List<String>,
  val countryCodes: List<String>,
)

/** Directory listing and cancellation callbacks, supplied by the platform shell. */
interface SubtitleDirectorySource {
  fun shouldContinue(): Boolean

  fun list(
    path: String,
    limit: Int,
  ): SubtitleDirectoryListing
}

/** Pure name-matching and traversal stage of [SubtitleDiscovery] (no Android APIs). */
interface SubtitleDiscoveryPure {
  fun find(
    request: SubtitleFindRequest,
    source: SubtitleDirectorySource,
  ): List<SubtitleEntryCandidate>
}
