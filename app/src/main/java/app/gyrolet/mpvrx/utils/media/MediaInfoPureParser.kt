/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

/** Pure release-filename metadata parsing stage of [MediaInfoParser] (no Android APIs). */
interface MediaInfoPureParser {
  fun parse(
    fileName: String,
    maximumYear: Int,
  ): ParsedMediaInfo
}
