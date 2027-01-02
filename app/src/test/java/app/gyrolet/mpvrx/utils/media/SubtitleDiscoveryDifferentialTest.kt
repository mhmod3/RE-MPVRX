/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import app.gyrolet.mpvrx.rust.RustSubtitleDiscoveryPure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleDiscoveryDifferentialTest {
  private class FakeSource(
    private val tree: Map<String, List<SubtitleEntryCandidate>>,
  ) : SubtitleDirectorySource {
    override fun shouldContinue(): Boolean = true

    override fun list(
      path: String,
      limit: Int,
    ): SubtitleDirectoryListing = SubtitleDirectoryListing(tree[path].orEmpty().take(limit))
  }

  private fun dir(
    prefix: String,
    name: String,
  ) = SubtitleEntryCandidate(name, "$prefix/$name", true)

  private fun file(
    prefix: String,
    name: String,
  ) = SubtitleEntryCandidate(name, "$prefix/$name", false, 100L)

  private fun request(
    directory: String,
    video: String,
  ) = SubtitleFindRequest(
    directoryPath = directory,
    videoFileName = video,
    videoPath = "$directory/$video",
    languageNames = listOf("english", "arabic", "eng", "ara", "full"),
    countryCodes = listOf("us", "gb"),
  )

  private val root = "/media/show"

  private val tree =
    mapOf(
      root to
        listOf(
          file(root, "Show.S01E02.mkv"),
          dir(root, "Subs"),
          dir(root, "Show.S01E02"),
          file(root, "Show.S01E02.srt"),
          file(root, "Show.S01E02.eng.srt"),
          file(root, "Show.S01E03.srt"),
          file(root, "Show.S01E02.idx"),
          file(root, "Show.S01E02.sub"),
          file(root, "notes.txt"),
        ),
      "$root/Subs" to
        listOf(
          file("$root/Subs", "English.srt"),
          file("$root/Subs", "Show.S01E02.srt"),
          file("$root/Subs", "random.srt"),
        ),
      "$root/Show.S01E02" to
        listOf(
          file("$root/Show.S01E02", "Arabic.ass"),
          file("$root/Show.S01E02", "Show.S01E02.vtt"),
          dir("$root/Show.S01E02", "deep"),
        ),
    )

  @Test
  fun rustBackendIsAvailableInUnitTests() {
    assertTrue("librust_re host library was not loadable", RustSubtitleDiscoveryPure.isAvailable())
  }

  @Test
  fun subtitleDiscoveryMatchesOnSharedTree() {
    val source = FakeSource(tree)
    val req = request(root, "Show.S01E02.mkv")
    val kotlin = KotlinSubtitleDiscoveryPure.find(req, source)
    val rust = RustSubtitleDiscoveryPure.find(req, source)
    assertEquals(kotlin, rust)
    assertTrue(kotlin.isNotEmpty())
  }

  @Test
  fun subtitleDiscoveryMatchesWhenVideoPathIsOpaque() {
    val source = FakeSource(tree)
    val req =
      SubtitleFindRequest(
        directoryPath = root,
        videoFileName = "Show.S01E02.mkv",
        videoPath = "opaque-id-1",
        languageNames = listOf("english", "arabic"),
        countryCodes = listOf("us"),
      )
    assertEquals(
      KotlinSubtitleDiscoveryPure.find(req, source),
      RustSubtitleDiscoveryPure.find(req, source),
    )
  }
}
