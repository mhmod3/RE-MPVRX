/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import java.io.BufferedReader
import java.io.StringReader

/** Kotlin implementation of the pure M3U parser; kept beside the Rust one (plan §0). */
object KotlinM3uPureParser : M3uPureParser {
  private const val EXTINF_PREFIX = "#EXTINF:"
  private const val KODIPROP_PREFIX = "#KODIPROP:"
  private const val EXTVLCOPT_PREFIX = "#EXTVLCOPT:"
  private const val KODI_LICENSE_TYPE = "inputstream.adaptive.license_type"
  private const val KODI_LICENSE_KEY = "inputstream.adaptive.license_key"
  private const val HLS_ERROR = "HLS media manifest must be played directly"
  private const val BOM = '\uFEFF'

  private val extinfAttributeRegex =
    Regex("""([A-Za-z0-9_.-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s]+))""")

  override fun parse(
    content: String,
    maxLines: Int,
  ): M3uPureResult {
    val entries = ArrayList<M3uRawEntry>()
    val pending = PendingEntry()
    var lineCount = 0
    var foundContent = false

    BufferedReader(StringReader(content)).use { reader ->
      while (true) {
        val rawLine = reader.readLine() ?: break
        lineCount++
        if (lineCount > maxLines) return M3uPureResult.Error("Playlist exceeds $maxLines lines")

        val line = normalizeLine(rawLine)
        if (line.isEmpty()) continue
        val firstCharacter = line.first()
        if (entries.isEmpty() && (firstCharacter == '<' || firstCharacter == '{' || firstCharacter == '[')) {
          return M3uPureResult.Error("URL did not return an M3U playlist")
        }
        foundContent = true

        when {
          line.startsWith("#EXT-X-", ignoreCase = true) -> return M3uPureResult.Error(HLS_ERROR)
          line.startsWith("#EXTM3U", ignoreCase = true) -> Unit
          line.startsWith(EXTINF_PREFIX, ignoreCase = true) -> {
            pending.clearExtInf()
            parseExtInf(line.substring(EXTINF_PREFIX.length).trim(), pending)
          }
          line.startsWith(KODIPROP_PREFIX, ignoreCase = true) -> {
            parseKodiProperty(line.substring(KODIPROP_PREFIX.length).trim(), pending)
          }
          line.startsWith(EXTVLCOPT_PREFIX, ignoreCase = true) -> {
            parseVlcOption(line.substring(EXTVLCOPT_PREFIX.length).trim(), pending)
          }
          line.startsWith('#') -> Unit
          else -> {
            entries +=
              M3uRawEntry(
                resource = line,
                title = pending.title,
                duration = pending.duration,
                tvgId = pending.tvgId,
                tvgName = pending.tvgName,
                tvgLogo = pending.tvgLogo,
                groupTitle = pending.groupTitle,
                licenseType = pending.licenseType,
                licenseKey = pending.licenseKey,
                userAgent = pending.userAgent,
              )
            pending.clear()
          }
        }
      }
    }

    if (!foundContent) return M3uPureResult.Error("Playlist is empty")
    if (entries.isEmpty()) return M3uPureResult.Error("No valid media URLs found in playlist")
    return M3uPureResult.Success(entries)
  }

  private fun parseExtInf(
    info: String,
    pending: PendingEntry,
  ) {
    val commaIndex = firstUnquotedComma(info)
    val descriptor = if (commaIndex >= 0) info.substring(0, commaIndex).trim() else info.trim()
    pending.title =
      if (commaIndex >= 0) info.substring(commaIndex + 1).trim().ifBlank { null } else null

    val durationEnd = descriptor.indexOfFirst(Char::isWhitespace).let { if (it < 0) descriptor.length else it }
    val duration = descriptor.substring(0, durationEnd).toDoubleOrNull()
    pending.duration = duration?.toInt() ?: -1
    val metadata = if (duration == null) descriptor else descriptor.substring(durationEnd).trim()
    extinfAttributeRegex.findAll(metadata).forEach { match ->
      val key = match.groupValues[1].lowercase()
      val value = match.groupValues.drop(2).firstOrNull(String::isNotEmpty) ?: return@forEach
      when (key) {
        "tvg-id" -> pending.tvgId = value
        "tvg-name" -> pending.tvgName = value
        "tvg-logo" -> pending.tvgLogo = value
        "group-title" -> pending.groupTitle = value
      }
    }
  }

  private fun parseKodiProperty(
    property: String,
    pending: PendingEntry,
  ) {
    val separator = property.indexOf('=')
    if (separator <= 0) return
    val key = property.substring(0, separator).trim().lowercase()
    val value = property.substring(separator + 1).trim().ifBlank { null } ?: return
    when (key) {
      KODI_LICENSE_TYPE -> pending.licenseType = value
      KODI_LICENSE_KEY -> pending.licenseKey = value
    }
  }

  private fun parseVlcOption(
    option: String,
    pending: PendingEntry,
  ) {
    val separator = option.indexOf('=')
    if (separator <= 0) return
    val key = option.substring(0, separator).trim().lowercase()
    val value = option.substring(separator + 1).trim().ifBlank { null } ?: return
    if (key == "http-user-agent") pending.userAgent = value
  }

  private fun normalizeLine(line: String): String = line.trim().removePrefix(BOM.toString()).trimStart()

  private fun firstUnquotedComma(value: String): Int {
    var quote: Char? = null
    value.forEachIndexed { index, char ->
      when {
        quote == null && (char == '"' || char == '\'') -> quote = char
        quote == char -> quote = null
        quote == null && char == ',' -> return index
      }
    }
    return -1
  }

  private class PendingEntry {
    var title: String? = null
    var duration: Int = -1
    var tvgId: String? = null
    var tvgName: String? = null
    var tvgLogo: String? = null
    var groupTitle: String? = null
    var licenseType: String? = null
    var licenseKey: String? = null
    var userAgent: String? = null

    fun clearExtInf() {
      title = null
      duration = -1
      tvgId = null
      tvgName = null
      tvgLogo = null
      groupTitle = null
    }

    fun clear() {
      clearExtInf()
      licenseType = null
      licenseKey = null
      userAgent = null
    }
  }
}
