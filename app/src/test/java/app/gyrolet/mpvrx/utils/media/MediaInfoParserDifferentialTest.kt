/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import app.gyrolet.mpvrx.rust.RustMediaInfoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Differential corpus: the Kotlin and Rust filename metadata parsers must agree. */
class MediaInfoParserDifferentialTest {
  private val corpus =
    listOf(
      "Dexter.S01E02.1080p.BluRay.mkv",
      "The.Dark.Knight.2008.1080p.BluRay.mkv",
      "Jujutsu.Kaisen.S02E05.1080p.WEBRip.x265-PSA.mkv",
      "[SubsPlease] Frieren - 01 (1080p) [ABCD1234].mkv",
      "Breaking.Bad.S05E16.Felina.720p.mkv",
      "Attack.on.Titan.Season.3.Episode.12.1080p.mkv",
      "Show.Name.1x02.HDTV.mkv",
      "something random.mp4",
      "NoExtension",
      "Movie.2020.2160p.HDR.WEB-DL.DDP5.1.H265-GROUP.mkv",
      "Anime - 08 - Episode Name [1080p].mkv",
      "Title.S01E01E02.mkv",
      "Title.S01E01-E03.mkv",
      "EP05.mkv",
      "Episode 5.mkv",
      "Show.#05.mkv",
      "Show.S01.1080p.mkv",
      "Release.2024.1080p.WEB-DL.x264.mkv",
      "some_movie_name_2021_720p.mp4",
      "Show.Name.S01.E02.mkv",
      "Show Name S01 - E01.mkv",
      "Pilot.1x1.mkv",
      "Movie.1999.DVDRip.AVI",
      "Movie (2008) [1080p] - GROUP.mkv",
      "Tag.Movie.2020.mp4",
      "One Piece - 1080 (1080p).mkv",
      "Show.S02.Season.2.Pack.mkv",
      "باسم الكربلائي - 2024 - 1080p.mkv",
      "Film.Arabe.2024.1080p.x264.mkv",
      "The.Show.S01E05.720p.WEBRip.x264-GalaxyRG.mkv",
    )

  @Test
  fun rustBackendIsAvailableInUnitTests() {
    assertTrue("librust_re host library was not loadable", RustMediaInfoParser.isAvailable())
  }

  @Test
  fun pureParsersMatchOnTheCorpus() {
    for (name in corpus) {
      val kotlin = KotlinMediaInfoPureParser.parse(name, 2027)
      val rust = RustMediaInfoParser.parse(name, 2027)
      assertEquals("media parser mismatch for '$name'", kotlin, rust)
    }
  }
}
