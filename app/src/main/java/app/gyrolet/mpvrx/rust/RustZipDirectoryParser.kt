/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.rust

import app.gyrolet.mpvrx.domain.archive.ZipDirectoryParser
import app.gyrolet.mpvrx.domain.archive.ZipEntryInfo as DomainZipEntryInfo
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Rust implementation of [ZipDirectoryParser] through the UniFFI foreign `ZipSource` callback. */
object RustZipDirectoryParser : ZipDirectoryParser {
  private val available: Boolean by lazy { runCatching { rustHello() }.isSuccess }

  fun isAvailable(): Boolean = available

  override fun read(channel: FileChannel): List<DomainZipEntryInfo> {
    val source =
      object : ZipSource {
        override fun size(): Long = channel.size()

        override fun readAt(
          offset: Long,
          length: Int,
        ): ByteArray? {
          val buffer = ByteBuffer.allocate(length)
          var position = offset
          while (buffer.hasRemaining()) {
            val read = channel.read(buffer, position)
            if (read < 0) return null
            position += read
          }
          return buffer.array()
        }
      }
    return try {
      readZipCentralDirectory(source).map { entry ->
        DomainZipEntryInfo(
          name = entry.name,
          isDirectory = entry.isDirectory,
          size = entry.size,
          time = entry.time,
          stored = entry.stored,
          localHeaderOffset = entry.localHeaderOffset,
        )
      }
    } catch (error: Exception) {
      throw IOException(error.message ?: "Invalid ZIP central directory", error)
    }
  }
}
