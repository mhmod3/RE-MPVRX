/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.domain.archive

import java.nio.channels.FileChannel

/** One entry from a ZIP central directory, as parsed by [ZipDirectoryParser]. */
data class ZipEntryInfo(
  val name: String,
  val isDirectory: Boolean,
  val size: Long,
  val time: Long,
  val stored: Boolean,
  val localHeaderOffset: Long,
)

/** Pure ZIP central-directory parsing stage (no Android APIs; positional channel reads only). */
interface ZipDirectoryParser {
  fun read(channel: FileChannel): List<ZipEntryInfo>
}
