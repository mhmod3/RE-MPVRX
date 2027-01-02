/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package app.gyrolet.mpvrx.utils.media

import kotlinx.coroutines.runBlocking
import java.util.Locale

/** Name-only discovery: never open media, probe metadata, or leave the video's directory tree. */
internal object SubtitleDiscovery {
  const val MAX_DEPTH = 2
  const val MAX_DIRECTORIES = 32
  const val MAX_ENTRIES = 4096
  private const val MAX_SCAN_NANOS = 2_000_000_000L

  data class Entry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long = -1L,
  )

  data class Listing(
    val entries: List<Entry>,
    val complete: Boolean = true,
  )

  private val languageNames by lazy {
    buildSet {
      for (code in Locale.getISOLanguages()) {
        val locale = Locale.forLanguageTag(code)
        add(normalize(code))
        runCatching { locale.isO3Language }.getOrNull()?.let { add(normalize(it)) }
        add(normalize(locale.getDisplayLanguage(Locale.ENGLISH)))
        add(normalize(locale.getDisplayLanguage(locale)))
      }
    }
  }
  private val countryCodes by lazy { Locale.getISOCountries().mapTo(hashSetOf()) { it.lowercase(Locale.ROOT) } }

  fun isSubtitle(name: String): Boolean = KotlinSubtitleDiscoveryPure.isSubtitle(name)

  /** [listDirectory] must return at most limit entries, marking truncated listings incomplete. */
  suspend fun find(
    directoryPath: String,
    videoFileName: String,
    videoPath: String? = null,
    isCurrent: () -> Boolean,
    listDirectory: suspend (path: String, limit: Int, shouldContinue: () -> Boolean) -> Listing,
  ): List<Entry> {
    val started = System.nanoTime()
    val request =
      SubtitleFindRequest(
        directoryPath = directoryPath,
        videoFileName = videoFileName,
        videoPath = videoPath,
        languageNames = languageNames.toList(),
        countryCodes = countryCodes.toList(),
      )
    val source =
      object : SubtitleDirectorySource {
        override fun shouldContinue(): Boolean = isCurrent()

        override fun list(
          path: String,
          limit: Int,
        ): SubtitleDirectoryListing =
          runBlocking {
            val listing =
              listDirectory(path, limit) {
                isCurrent() && System.nanoTime() - started < MAX_SCAN_NANOS
              }
            SubtitleDirectoryListing(
              entries =
                listing.entries.map { entry ->
                  SubtitleEntryCandidate(entry.name, entry.path, entry.isDirectory, entry.size)
                },
              complete = listing.complete,
            )
          }
      }
    return SubtitleDiscoverySelector
      .select()
      .find(request, source)
      .map { Entry(it.name, it.path, it.isDirectory, it.size) }
  }

  private fun normalize(name: String): String =
    Regex("[^\p{L}\p{N}]+").replace(name.lowercase(Locale.ROOT), " ").trim()
}

/** Small, short-lived listing cache shared by playlist episodes. No subtitle contents are cached. */
internal class SubtitleDirectoryCache {
  private data class Cached(
    val listing: SubtitleDiscovery.Listing,
    val stamp: Long?,
    val time: Long,
  )

  private val listings = LinkedHashMap<String, Cached>(16, 0.75f, true)
  private var entries = 0

  @Synchronized
  fun get(
    key: String,
    stamp: Long?,
    limit: Int,
  ): SubtitleDiscovery.Listing? {
    val cached = listings[key] ?: return null
    if (cached.stamp != stamp || System.nanoTime() - cached.time > 10_000_000_000L) {
      entries -= cached.listing.entries.size
      listings.remove(key)
      return null
    }
    return cached.listing.copy(
      entries = cached.listing.entries.take(limit),
      complete = cached.listing.entries.size <= limit,
    )
  }

  @Synchronized
  fun put(
    key: String,
    stamp: Long?,
    listing: SubtitleDiscovery.Listing,
  ) {
    if (!listing.complete || listing.entries.size > SubtitleDiscovery.MAX_ENTRIES) return
    listings.remove(key)?.let { entries -= it.listing.entries.size }
    listings[key] = Cached(listing, stamp, System.nanoTime())
    entries += listing.entries.size
    while (listings.size > SubtitleDiscovery.MAX_DIRECTORIES || entries > SubtitleDiscovery.MAX_ENTRIES) {
      val oldest = listings.entries.iterator().next()
      entries -= oldest.value.listing.entries.size
      listings.remove(oldest.key)
    }
  }
}
