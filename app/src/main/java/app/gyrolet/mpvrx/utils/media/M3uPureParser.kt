/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

/**
 * One raw playlist entry, exactly as it appeared in the playlist text. URL resolution, the
 * title fallback from the resolved URL and playlist naming stay in [M3UParser].
 */
data class M3uRawEntry(
  val resource: String,
  val title: String? = null,
  val duration: Int = -1,
  val tvgId: String? = null,
  val tvgName: String? = null,
  val tvgLogo: String? = null,
  val groupTitle: String? = null,
  val licenseType: String? = null,
  val licenseKey: String? = null,
  val userAgent: String? = null,
)

sealed class M3uPureResult {
  data class Success(
    val entries: List<M3uRawEntry>,
  ) : M3uPureResult()

  data class Error(
    val message: String,
  ) : M3uPureResult()
}

/** Pure text parsing stage of [M3UParser]: playlist text to raw entries, no Android APIs. */
interface M3uPureParser {
  fun parse(
    content: String,
    maxLines: Int,
  ): M3uPureResult
}
