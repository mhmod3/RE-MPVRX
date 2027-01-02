/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.domain.archive

import app.gyrolet.mpvrx.rust.RustZipDirectoryParser
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZipDirectoryParserDifferentialTest {
  private fun withZip(
    name: String,
    block: (File) -> Unit,
  ) {
    val file = File.createTempFile(name, ".zip")
    try {
      ZipOutputStream(file.outputStream()).use { zip ->
        zip.putNextEntry(ZipEntry("folder/"))
        zip.closeEntry()
        val first = ZipEntry("folder/Episode 01.mkv")
        first.time = 1_700_000_000_000L
        zip.putNextEntry(first)
        zip.write("video-one".toByteArray())
        zip.closeEntry()
        val second = ZipEntry("folder/Episode 02.mkv")
        second.method = ZipEntry.STORED
        val payload = "video-two-payload".toByteArray()
        second.size = payload.size.toLong()
        second.compressedSize = payload.size.toLong()
        second.crc = CRC32().apply { update(payload) }.value
        second.time = 1_700_086_400_000L
        zip.putNextEntry(second)
        zip.write(payload)
        zip.closeEntry()
        zip.putNextEntry(ZipEntry("movie.2020.1080p.mkv"))
        zip.write("movie-bytes".toByteArray())
        zip.closeEntry()
      }
      block(file)
    } finally {
      file.delete()
    }
  }

  private fun read(parser: ZipDirectoryParser, file: File): List<ZipEntryInfo> =
    RandomAccessFile(file, "r").use { parser.read(it.channel) }

  @Test
  fun rustBackendIsAvailableInUnitTests() {
    assertTrue("librust_re host library was not loadable", RustZipDirectoryParser.isAvailable())
  }

  @Test
  fun zipParsersMatchOnGeneratedArchives() {
    withZip("differential") { file ->
      val kotlin = read(KotlinZipDirectoryParser, file)
      val rust = read(RustZipDirectoryParser, file)
      assertEquals(kotlin, rust)
      assertEquals(4, kotlin.size)
      assertTrue(kotlin.first { it.name == "folder/Episode 01.mkv" }.stored.not())
      assertTrue(kotlin.first { it.name == "folder/Episode 02.mkv" }.stored)
    }
  }

  @Test
  fun invalidArchivesFailTheSameWay() {
    val file = File.createTempFile("not-a-zip", ".zip")
    try {
      file.writeBytes(ByteArray(100) { it.toByte() })
      val kotlin = runCatching { read(KotlinZipDirectoryParser, file) }
      val rust = runCatching { read(RustZipDirectoryParser, file) }
      assertTrue(kotlin.isFailure)
      assertTrue(rust.isFailure)
      assertEquals("Not a ZIP archive", kotlin.exceptionOrNull()?.message)
      assertEquals("Not a ZIP archive", rust.exceptionOrNull()?.message)
    } finally {
      file.delete()
    }
  }
}
