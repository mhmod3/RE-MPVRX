/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import java.util.Locale
import java.util.PriorityQueue

/** Kotlin implementation of the pure subtitle discovery; kept beside the Rust one (plan §0). */
object KotlinSubtitleDiscoveryPure : SubtitleDiscoveryPure {
  private const val MAX_DEPTH = 2
  private const val MAX_DIRECTORIES = 32
  private const val MAX_ENTRIES = 4096
  private const val MAX_TRACKS = 64
  private const val MAX_SCAN_NANOS = 2_000_000_000L

  private val extensions =
    setOf(
      "srt", "vtt", "ass", "ssa", "sub", "idx", "sup", "xml", "ttml", "dfxp", "itt", "ebu", "imsc",
      "usf", "sbv", "srv1", "srv2", "srv3", "json", "sami", "smi", "mpl", "pjs", "stl", "rt", "psb",
      "cap", "scc", "vttx", "lrc", "krc", "txt", "pgs",
    )
  private val genericExtensions = extensions - setOf("txt", "json", "xml")
  private val separators = Regex("[^\\p{L}\\p{N}]+")
  private val episodePattern =
    Regex(
      "(?:^|[^a-z0-9])(?:s(\\d{1,3})[ ._-]*e(\\d{1,4})|(\\d{1,3})x(\\d{1,4}))(?=$|[^0-9])",
      RegexOption.IGNORE_CASE,
    )
  private val seasonPattern = Regex("^(?:season|s)[ ._-]*(\\d+)$", RegexOption.IGNORE_CASE)
  private val subtitleFolderNames = setOf("sub", "subs", "subtitle", "subtitles", "caption", "captions")
  private val trackLabels =
    setOf(
      "sub", "subs", "subtitle", "subtitles", "full", "forced", "sdh", "cc", "default", "simplified",
      "traditional", "hans", "hant", "brazilian", "latin", "american",
    )
  private val videoExtensions =
    setOf(
      "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "3gp", "3g2", "mpg", "mpeg", "m2v",
      "ogv", "ts", "mts", "m2ts", "vob", "iso", "divx", "xvid", "f4v", "rm", "rmvb", "asf",
    )

  private class Directory(
    val path: String,
    val depth: Int = 0,
    val mediaMatched: Boolean = false,
    val subtitleFolder: Boolean = false,
  )

  override fun find(
    request: SubtitleFindRequest,
    source: SubtitleDirectorySource,
  ): List<SubtitleEntryCandidate> {
    val languageNames = request.languageNames.toHashSet()
    val countryCodes = request.countryCodes.toHashSet()
    var currentVideoName = request.videoFileName
    var videoBase = currentVideoName.substringBeforeLast('.')
    if (videoBase.isBlank()) return emptyList()
    val started = System.nanoTime()
    val shouldContinue = { source.shouldContinue() && System.nanoTime() - started < MAX_SCAN_NANOS }
    val pending =
      PriorityQueue(
        compareBy<Directory> {
          when {
            it.mediaMatched -> 0
            it.subtitleFolder -> 1
            else -> 2
          }
        }.thenBy { it.depth }.thenBy { it.path },
      ).apply { add(Directory(request.directoryPath)) }
    val visited = hashSetOf<String>()
    val matched = mutableListOf<SubtitleEntryCandidate>()
    val generic = mutableListOf<SubtitleEntryCandidate>()
    var remainingEntries = MAX_ENTRIES
    var singleVideo = false
    var videoEpisode = episode(videoBase)

    while (pending.isNotEmpty() && visited.size < MAX_DIRECTORIES && remainingEntries > 0 && shouldContinue()) {
      val directory = pending.remove()
      if (!visited.add(directory.path)) continue
      val listing = source.list(directory.path, remainingEntries)
      if (!source.shouldContinue()) return emptyList()
      val entries = listing.entries.take(remainingEntries)
      remainingEntries -= entries.size
      val videos = entries.filter { !it.isDirectory && extension(it.name) in videoExtensions }
      if (directory.depth == 0) {
        entries.firstOrNull { !it.isDirectory && it.path == request.videoPath }?.let {
          currentVideoName = it.name
          videoBase = it.name.substringBeforeLast('.')
          videoEpisode = episode(videoBase)
        }
        singleVideo =
          listing.complete &&
            videos.size == 1 &&
            videos.single().name.equals(currentVideoName, ignoreCase = true)
      }
      val containsOtherVideo = videos.any { !matchesMedia(it.name.substringBeforeLast('.'), videoBase) }
      val allowGeneric =
        directory.depth > 0 &&
          !containsOtherVideo &&
          (directory.mediaMatched || singleVideo)
      val indexes =
        entries
          .filter { !it.isDirectory && extension(it.name) == "idx" }
          .mapTo(hashSetOf()) { it.name.substringBeforeLast('.').lowercase(Locale.ROOT) }

      for (entry in entries) {
        if (!source.shouldContinue()) return emptyList()
        if (entry.isDirectory || !isSubtitle(entry.name)) continue
        val base = entry.name.substringBeforeLast('.')
        if (hasConflictingEpisode(base, videoEpisode)) continue
        if (extension(entry.name) == "sub" && base.lowercase(Locale.ROOT) in indexes) continue
        if (matchesMedia(base, videoBase)) {
          matched.add(entry)
        } else if (allowGeneric && extension(entry.name) in genericExtensions && isLanguageLabel(base, languageNames, countryCodes)) {
          generic.add(entry)
        }
        if (matched.size + generic.size >= MAX_TRACKS) break
      }
      if (matched.size + generic.size >= MAX_TRACKS) break
      if (directory.depth >= MAX_DEPTH || (directory.depth > 0 && containsOtherVideo)) continue

      val children =
        entries
          .filter { entry ->
            entry.isDirectory &&
              !entry.name.startsWith('.') &&
              !hasConflictingEpisode(entry.name, videoEpisode) &&
              !hasConflictingSeason(entry.name, videoEpisode)
          }.sortedWith(
            compareBy<SubtitleEntryCandidate> {
              when {
                matchesMedia(it.name, videoBase) -> 0
                normalize(it.name) in subtitleFolderNames -> 1
                else -> 2
              }
            }.thenBy { it.name.lowercase(Locale.ROOT) },
          )
      for (child in children) {
        pending.add(
          Directory(
            path = child.path,
            depth = directory.depth + 1,
            mediaMatched = directory.mediaMatched || matchesMedia(child.name, videoBase),
            subtitleFolder = directory.subtitleFolder || normalize(child.name) in subtitleFolderNames,
          ),
        )
      }
    }
    if (!shouldContinue()) return emptyList()
    val order = compareBy<SubtitleEntryCandidate> { it.name.lowercase(Locale.ROOT) }.thenBy { it.path }
    return (matched.sortedWith(order) + generic.sortedWith(order)).distinctBy { it.path }.take(MAX_TRACKS)
  }

  private fun matchesMedia(
    candidate: String,
    videoBase: String,
  ): Boolean {
    val name = normalize(candidate)
    val video = normalize(videoBase)
    if (name == video) return true
    if (name.startsWith("$video ") && name.removePrefix("$video ").firstOrNull()?.isDigit() == false) return true
    val videoEpisode = episode(videoBase) ?: return false
    if (episode(candidate) != videoEpisode) return false
    val candidateTitle = normalize(candidate.substringBeforeEpisode())
    val videoTitle = normalize(videoBase.substringBeforeEpisode())
    return candidateTitle.isEmpty() || candidateTitle == videoTitle
  }

  private fun isLanguageLabel(
    name: String,
    languageNames: Set<String>,
    countryCodes: Set<String>,
  ): Boolean {
    val label =
      normalize(name)
        .split(' ')
        .filter {
          it.isNotBlank() && it !in trackLabels && it.toIntOrNull() == null
        }.filterIndexed { index, token -> index == 0 || token !in countryCodes }
    return label.isNotEmpty() && (label.joinToString(" ") in languageNames || label.all { it in languageNames })
  }

  private fun episode(name: String): Pair<Int, Int>? {
    val match = episodePattern.find(name) ?: return null
    return (match.groups[1]?.value ?: match.groupValues[3]).toInt() to
      (match.groups[2]?.value ?: match.groupValues[4]).toInt()
  }

  private fun String.substringBeforeEpisode(): String =
    episodePattern.find(this)?.let { take(it.range.first) }.orEmpty()

  private fun hasConflictingEpisode(
    name: String,
    videoEpisode: Pair<Int, Int>?,
  ): Boolean = episode(name)?.let { it != videoEpisode } ?: false

  private fun hasConflictingSeason(
    name: String,
    videoEpisode: Pair<Int, Int>?,
  ): Boolean =
    seasonPattern
      .matchEntire(name)
      ?.groupValues
      ?.get(1)
      ?.toIntOrNull()
      ?.let { it != videoEpisode?.first } ?: false

  private fun normalize(name: String): String = separators.replace(name.lowercase(Locale.ROOT), " ").trim()

  private fun extension(name: String): String = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

  fun isSubtitle(name: String): Boolean = extension(name) in extensions
}
