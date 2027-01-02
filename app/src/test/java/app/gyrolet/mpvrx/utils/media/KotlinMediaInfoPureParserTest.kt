/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KotlinMediaInfoPureParserTest {
  @Test
  fun regularEpisode() {
    val info = KotlinMediaInfoPureParser.parse("Dexter.S01E02.1080p.BluRay.mkv", 2027)
    assertEquals("Dexter", info.title)
    assertEquals(1, info.season)
    assertEquals(2, info.episode)
    assertEquals("tv", info.type)
    assertNull(info.year)
  }

  @Test
  fun regularMovie() {
    val info = KotlinMediaInfoPureParser.parse("The.Dark.Knight.2008.1080p.BluRay.mkv", 2027)
    assertEquals("The Dark Knight", info.title)
    assertEquals("2008", info.year)
    assertEquals("movie", info.type)
    assertNull(info.season)
    assertNull(info.episode)
  }

  @Test
  fun episodeWithTitle() {
    val info = KotlinMediaInfoPureParser.parse("Breaking.Bad.S05E16.Felina.720p.mkv", 2027)
    assertEquals("Breaking Bad", info.title)
    assertEquals(5, info.season)
    assertEquals(16, info.episode)
    assertEquals("Felina", info.episodeTitle)
  }
}
