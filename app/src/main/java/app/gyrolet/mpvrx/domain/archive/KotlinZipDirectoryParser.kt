/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.domain.archive

import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipException

/** Pure ZIP central-directory reader; the Kotlin half of Phase 2.2 (kept beside Rust). */
object KotlinZipDirectoryParser : ZipDirectoryParser {
  private const val MAX_ENTRIES = 100_000
  private const val MAX_CENTRAL_DIRECTORY_BYTES = 64L * 1024L * 1024L
  private const val EOCD_SIGNATURE = 0x06054b50
  private const val EOCD_LENGTH = 22
  private const val ZIP64_LOCATOR_SIGNATURE = 0x07064b50
  private const val ZIP64_LOCATOR_LENGTH = 20
  private const val ZIP64_EOCD_SIGNATURE = 0x06064b50
  private const val ZIP64_EOCD_LENGTH = 56
  private const val CENTRAL_HEADER_SIGNATURE = 0x02014b50
  private const val CENTRAL_HEADER_LENGTH = 46

  private fun readFully(
    channel: FileChannel,
    position: Long,
    length: Int,
  ): ByteBuffer {
    val buffer = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN)
    var offset = position
    while (buffer.hasRemaining()) {
      val read = channel.read(buffer, offset)
      if (read < 0) throw EOFException("Truncated ZIP archive")
      offset += read
    }
    buffer.flip()
    return buffer
  }

  private fun ByteBuffer.u16(index: Int): Int = getShort(index).toInt() and 0xFFFF

  private fun ByteBuffer.u32(index: Int): Long = getInt(index).toLong() and 0xFFFFFFFFL

  /** Lists entries from the central directory using positional reads only (no path re-open). */
  override fun read(channel: FileChannel): List<ZipEntryInfo> {
    val fileSize = channel.size()
    if (fileSize < EOCD_LENGTH) throw ZipException("Not a ZIP archive")
    val tailLength = minOf(fileSize, EOCD_LENGTH + 0xFFFFL).toInt()
    val tailStart = fileSize - tailLength
    val tail = readFully(channel, tailStart, tailLength)
    val eocd =
      (tailLength - EOCD_LENGTH downTo 0).firstOrNull { index ->
        tail.getInt(index) == EOCD_SIGNATURE && index + EOCD_LENGTH + tail.u16(index + 20) <= tailLength
      } ?: throw ZipException("Not a ZIP archive")

    var entryCount = tail.u16(eocd + 10).toLong()
    var directorySize = tail.u32(eocd + 12)
    var directoryOffset = tail.u32(eocd + 16)
    var directoryEnd = tailStart + eocd
    if (entryCount == 0xFFFFL || directorySize == 0xFFFFFFFFL || directoryOffset == 0xFFFFFFFFL) {
      val locatorPosition = directoryEnd - ZIP64_LOCATOR_LENGTH
      if (locatorPosition >= 0L) {
        val locator = readFully(channel, locatorPosition, ZIP64_LOCATOR_LENGTH)
        if (locator.getInt(0) == ZIP64_LOCATOR_SIGNATURE) {
          val zip64Position = locator.getLong(8)
          if (zip64Position !in 0L..(locatorPosition - ZIP64_EOCD_LENGTH)) throw ZipException("Invalid ZIP64 directory")
          val zip64 = readFully(channel, zip64Position, ZIP64_EOCD_LENGTH)
          if (zip64.getInt(0) != ZIP64_EOCD_SIGNATURE) throw ZipException("Invalid ZIP64 directory")
          entryCount = zip64.getLong(32)
          directorySize = zip64.getLong(40)
          directoryOffset = zip64.getLong(48)
          directoryEnd = zip64Position
        }
      }
    }
    if (entryCount !in 0L..MAX_ENTRIES.toLong()) throw IOException("ZIP archive has too many entries")
    if (directorySize !in 0L..minOf(directoryEnd, MAX_CENTRAL_DIRECTORY_BYTES)) {
      throw ZipException("Invalid ZIP central directory")
    }

    // The directory immediately precedes its end record; this also tolerates prefixed archives.
    val directory = readFully(channel, directoryEnd - directorySize, directorySize.toInt())
    // A prefixed archive records offsets from the start of the original ZIP.
    val offsetShift = directoryEnd - directorySize - directoryOffset
    val bytes = directory.array()
    val entries = ArrayList<ZipEntryInfo>(entryCount.toInt())
    var position = 0
    while (position + CENTRAL_HEADER_LENGTH <= directory.limit() &&
      directory.getInt(position) == CENTRAL_HEADER_SIGNATURE
    ) {
      if (entries.size >= MAX_ENTRIES) throw IOException("ZIP archive has too many entries")
      val nameLength = directory.u16(position + 28)
      val extraLength = directory.u16(position + 30)
      val commentLength = directory.u16(position + 32)
      val nameStart = position + CENTRAL_HEADER_LENGTH
      val next = nameStart + nameLength + extraLength + commentLength
      if (next > directory.limit()) throw ZipException("Truncated ZIP central directory")

      val name = String(bytes, nameStart, nameLength, Charsets.UTF_8)
      var size = directory.u32(position + 24)
      var compressedSize = directory.u32(position + 20)
      var localHeaderOffset = directory.u32(position + 42)
      if (size == 0xFFFFFFFFL || compressedSize == 0xFFFFFFFFL || localHeaderOffset == 0xFFFFFFFFL) {
        var extra = nameStart + nameLength
        val extraEnd = extra + extraLength
        while (extra + 4 <= extraEnd) {
          val id = directory.u16(extra)
          val length = directory.u16(extra + 2)
          if (id == 0x0001) {
            // ZIP64 lists only the overflowed fields, in this order.
            var field = extra + 4
            val fieldEnd = minOf(field + length, extraEnd)
            if (size == 0xFFFFFFFFL && field + 8 <= fieldEnd) {
              size = directory.getLong(field)
              field += 8
            }
            if (compressedSize == 0xFFFFFFFFL && field + 8 <= fieldEnd) {
              compressedSize = directory.getLong(field)
              field += 8
            }
            if (localHeaderOffset == 0xFFFFFFFFL && field + 8 <= fieldEnd) localHeaderOffset = directory.getLong(field)
            break
          }
          extra += 4 + length
        }
      }
      val encrypted = (directory.u16(position + 8) and 1) != 0
      entries +=
        ZipEntryInfo(
          name = name,
          isDirectory = name.endsWith('/') || name.endsWith('\\'),
          size = size,
          time = dosToJavaTime(directory.u16(position + 14), directory.u16(position + 12)),
          stored = directory.u16(position + 10) == 0 && !encrypted && compressedSize == size,
          localHeaderOffset = localHeaderOffset + offsetShift,
        )
      position = next
    }
    if (entries.size < entryCount) throw ZipException("Invalid ZIP central directory")
    return entries
  }

  private fun dosToJavaTime(
    date: Int,
    time: Int,
  ): Long {
    if (date == 0) return -1L
    val calendar =
      GregorianCalendar(
        TimeZone.getTimeZone("UTC"),
        Locale.ROOT,
      )
    calendar.set(
      ((date shr 9) and 0x7F) + 1980,
      ((date shr 5) and 0x0F) - 1,
      date and 0x1F,
      (time shr 11) and 0x1F,
      (time shr 5) and 0x3F,
      (time and 0x1F) * 2,
    )
    calendar.set(java.util.Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
  }
}
