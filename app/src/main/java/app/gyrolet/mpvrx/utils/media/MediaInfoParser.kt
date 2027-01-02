/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.utils.media

import android.content.Context
import android.net.Uri
import app.gyrolet.mpvrx.utils.sort.SortUtils
import java.text.Normalizer
import java.time.Year
import java.util.Locale

/**
 * Shared native Kotlin media filename parser.
 *
 * Extracts structured metadata from messy release filenames:
 * - Title (cleaned and normalized)
 * - Season number
 * - Episode number
 * - Episode title
 * - Year
 * - Media type (tv / movie)
 *
 * Handles:
 * - Regular TV series:     Dexter.S01E02.1080p.BluRay.mkv → "Dexter" S01E02
 * - Regular movies:        The.Dark.Knight.2008.1080p.BluRay.mkv → "The Dark Knight" (2008)
 * - Scene release formats: Jujutsu.Kaisen.S02E05.1080p.WEBRip.x265-PSA.mkv → "Jujutsu Kaisen" S02E05
 * - Anime naming: [SubsPlease] Frieren - 01 (1080p) [ABCD1234].mkv → "Frieren" E01
 * - Japanese seasons:      San no Shou → Season 3
 * - Multi-episode:         S01E01E02 or S01E01-E03 → S01E01
 * - Episode with title:    Breaking.Bad.S05E16.Felina.720p.mkv → "Breaking Bad" S05E16 "Felina"
 * - Cross-format episode:  1x02, EP05, Episode 5, #05 patterns
 */

data class ParsedMediaInfo(
  val title: String,
  val year: String? = null,
  val season: Int? = null,
  val episode: Int? = null,
  val episodeTitle: String? = null,
  val type: String, // "movie" or "tv"
  val episodeEnd: Int? = null,
  val isEpisodeAmbiguous: Boolean = false,
)

object MediaInfoParser {
  // ── Result cache — avoids re-parsing the same filename (e.g. playlist repeat) ──
  private data class CacheEntry(
    val fast: ParsedMediaInfo,
  )

  private val parseCache = android.util.LruCache<String, CacheEntry>(300)

  private val EXTENSION_REGEX by lazy {
    Regex(
      """\.(?:mkv|mp4|avi|mov|wmv|flv|webm|m4v|mpg|mpeg|m2ts|vob|ogm|rmvb|srt|ass|ssa|vtt|sub|ts|mts|m2v|mp3|m4a|m4b|flac|ogg|opus|wav|zip|rar|7z)$""",
      RegexOption.IGNORE_CASE,
    )
  }

  // ── Main parse function ──────────────────────────────────────────────────────

  fun parse(fileName: String): ParsedMediaInfo {
    val normalizedName = normalizeFileName(fileName)
    return synchronized(parseCache) {
      parseCache.get(normalizedName)?.fast ?: MediaInfoParserSelector
        .select()
        .parse(normalizedName, Year.now().value + 1)
        .also { result -> parseCache.put(normalizedName, CacheEntry(result)) }
    }
  }

  @Suppress("UNUSED_PARAMETER")
  suspend fun parseForLookup(
    context: Context,
    fileName: String,
  ): ParsedMediaInfo = parse(fileName)

  private fun normalizeFileName(source: String): String {
    var name = source.trim()
    var isPath = false
    if (name.startsWith("archive://", ignoreCase = true)) {
      name = name.substringAfter('|', name)
      isPath = true
    } else if (Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*://""").containsMatchIn(name)) {
      val _ =
        runCatching {
          val uri = Uri.parse(name)
          val queryName =
            sequenceOf("filename", "file", "title", "name", "path")
              .mapNotNull { key -> uri.getQueryParameter(key)?.takeIf(String::isNotBlank)?.let { key to it } }
              .firstOrNull()
          name = queryName?.second ?: uri.path.orEmpty()
          isPath = queryName == null || queryName.first in setOf("filename", "file", "path")
        }
    }
    if (isPath ||
      name.startsWith('/') ||
      name.startsWith('\\') ||
      Regex("""^[a-zA-Z]:[\\/]""").containsMatchIn(name) ||
      (EXTENSION_REGEX.containsMatchIn(name) && ('/' in name || '\\' in name))
    ) {
      name = name.replace('\\', '/').substringAfterLast('/')
    }
    return Normalizer
      .normalize(name, Normalizer.Form.NFKC)
      .map { character ->
        if (character.isDigit()) {
          ('0'.code + Character.digit(character, 10)).toChar()
        } else {
          character
        }
      }.joinToString("")
      .replace('\u2013', '-')
      .replace('\u2014', '-')
      .replace('\u2212', '-')
      .replace('\u200B', ' ')
      .replace('\uFEFF', ' ')
      .replace('\u0000', ' ')
      .take(4096)
      .trim()
  }

  /**
   * Intelligently compares two media file names using parsed season/episode numbers,
   * natural alphanumeric ordering, and file index fallback.
   */
  fun compareMediaFiles(
    name1: String,
    index1: Int?,
    name2: String,
    index2: Int?,
  ): Int {
    val p1 = parse(name1)
    val p2 = parse(name2)

    val s1 = p1.season
    val s2 = p2.season
    if (s1 != null && s2 != null && s1 != s2) {
      return s1.compareTo(s2)
    }

    val e1 = p1.episode
    val e2 = p2.episode
    if (e1 != null && e2 != null && e1 != e2) {
      return e1.compareTo(e2)
    }

    val natural = SortUtils.NaturalOrderComparator.DEFAULT.compare(name1, name2)
    if (natural != 0) return natural

    return (index1 ?: Int.MAX_VALUE).compareTo(index2 ?: Int.MAX_VALUE)
  }

  /**
   * Extracts and formats a clean, human-readable media title from a streaming URL or fallback filename.
   */
  fun parseStreamTitle(
    source: String,
    fallbackFileName: String? = null,
  ): String {
    val genericWords =
      setOf(
        "raw",
        "api",
        "stream",
        "video",
        "play",
        "watch",
        "download",
        "get",
        "media",
        "v1",
        "v2",
        "v3",
        "index.m3u8",
        "master.m3u8",
        "playlist.m3u8",
        "manifest.mpd",
        "video.mp4",
        "audio.mp3",
        "file",
        "embed",
        "player",
        "link",
      )

    val trimmedFallback = fallbackFileName?.trim()
    if (!trimmedFallback.isNullOrBlank()) {
      val isUrlLike =
        trimmedFallback.startsWith("http://", ignoreCase = true) ||
          trimmedFallback.startsWith("https://", ignoreCase = true)
      if (!isUrlLike && !genericWords.contains(trimmedFallback.lowercase())) {
        val parsed = parse(trimmedFallback)
        if (parsed.title.isNotBlank() && !genericWords.contains(parsed.title.lowercase())) {
          return formatDisplayTitle(parsed)
        }
        return trimmedFallback
      }
    }

    if (source.isBlank()) return fallbackFileName.orEmpty()

    val parsedCandidate =
      runCatching {
        val uri = Uri.parse(source)
        if (HttpUtils.isYouTubeUrl(uri)) {
          val videoId = HttpUtils.extractYouTubeVideoId(uri)
          if (!videoId.isNullOrBlank()) {
            return@runCatching "YouTube Video ($videoId)"
          }
        }
        val queryParams =
          listOf(
            "path",
            "file",
            "filename",
            "title",
            "name",
            "url",
            "src",
            "stream",
            "video",
            "target",
            "source",
            "query",
            "q",
          )
        var candidate: String? = null

        for (param in queryParams) {
          val value = uri.getQueryParameter(param)
          if (!value.isNullOrBlank()) {
            val decoded = value.trim()
            val extracted =
              if (param in setOf("title", "name", "query", "q")) {
                decoded
              } else {
                decoded.substringAfterLast('/').substringAfterLast('\\').trim()
              }
            if (extracted.isNotEmpty() && !genericWords.contains(extracted.lowercase())) {
              candidate = extracted
              break
            }
          }
        }

        if (candidate == null) {
          val segments = uri.pathSegments.orEmpty()
          for (i in segments.indices.reversed()) {
            val seg = segments[i].trim()
            val segClean = seg.substringAfterLast('/').substringAfterLast('\\').trim()
            if (segClean.isNotEmpty() && !genericWords.contains(segClean.lowercase())) {
              candidate = segClean
              break
            }
          }
        }

        candidate ?: uri.host?.takeIf(String::isNotBlank) ?: source
      }.getOrDefault(source)

    val parsed = parse(parsedCandidate)
    if (parsed.title.isNotBlank() && !genericWords.contains(parsed.title.lowercase())) {
      return formatDisplayTitle(parsed)
    }

    return parsedCandidate
      .replace(
        Regex("""\.(?:mkv|mp4|m4v|webm|avi|mov|ts|m2ts|mp3|m4a|flac|ogg|m3u8|mpd)$""", RegexOption.IGNORE_CASE),
        "",
      ).replace(Regex("""[._\-]"""), " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .ifBlank { source }
  }

  /**
   * Human-friendly per-file label for episode/file lists (e.g. torrent season packs), showing
   * "S01E02 - Felina" instead of the raw scene-release filename with codec/resolution noise.
   */
  fun episodeLabel(fileName: String): String {
    val info = parse(fileName)
    return when {
      info.season != null && info.episode != null -> {
        val base = "S${info.season.toString().padStart(2, '0')}E${info.episode.toString().padStart(2, '0')}"
        if (!info.episodeTitle.isNullOrBlank()) "$base - ${info.episodeTitle}" else base
      }
      info.episode != null -> {
        val base = "E${info.episode.toString().padStart(2, '0')}"
        if (!info.episodeTitle.isNullOrBlank()) "$base - ${info.episodeTitle}" else base
      }
      info.title.isNotBlank() -> info.title
      else -> fileName
    }
  }

  private fun formatDisplayTitle(info: ParsedMediaInfo): String {
    val builder = StringBuilder(info.title)
    if (info.season != null && info.episode != null) {
      builder.append(" S").append(info.season.toString().padStart(2, '0'))
      builder.append("E").append(info.episode.toString().padStart(2, '0'))
      if (!info.episodeTitle.isNullOrBlank()) {
        builder.append(" - ").append(info.episodeTitle)
      }
    } else if (info.episode != null) {
      builder.append(" E").append(info.episode.toString().padStart(2, '0'))
      if (!info.episodeTitle.isNullOrBlank()) {
        builder.append(" - ").append(info.episodeTitle)
      }
    } else if (info.year != null) {
      builder.append(" (").append(info.year).append(")")
    }
    return builder.toString()
  }
}
