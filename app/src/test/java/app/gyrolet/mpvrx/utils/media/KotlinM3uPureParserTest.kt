/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import org.junit.Assert.assertEquals
import org.junit.Test

class KotlinM3uPureParserTest {
  private val maxLines = 1_000_000

  private fun entries(content: String): List<M3uRawEntry> =
    when (val result = KotlinM3uPureParser.parse(content, maxLines)) {
      is M3uPureResult.Success -> result.entries
      is M3uPureResult.Error -> error("expected success, got error: ${result.message}")
    }

  private fun errorMessage(content: String): String =
    when (val result = KotlinM3uPureParser.parse(content, maxLines)) {
      is M3uPureResult.Error -> result.message
      is M3uPureResult.Success -> error("expected error, got ${result.entries}")
    }

  @Test
  fun missingExtM3uHeaderStillParsesUrls() {
    val parsed = entries("http://example.com/stream.m3u8\n")
    assertEquals(1, parsed.size)
    assertEquals("http://example.com/stream.m3u8", parsed[0].resource)
    assertEquals(-1, parsed[0].duration)
  }

  @Test
  fun extInfWithoutUrlIsNoValidMediaUrls() {
    assertEquals(
      "No valid media URLs found in playlist",
      errorMessage("#EXTM3U\n#EXTINF:-1,Only a title\n"),
    )
  }

  @Test
  fun tvgAttributesAreParsed() {
    val content =
      "#EXTM3U\n" +
        "#EXTINF:-1 tvg-id=\"chan.id\" tvg-name='Channel Name' tvg-logo=\"http://logo.png\" " +
        "group-title=\"News\",Title Here\n" +
        "http://example.com/live.m3u8\n"
    val parsed = entries(content)
    assertEquals(1, parsed.size)
    assertEquals("Title Here", parsed[0].title)
    assertEquals("chan.id", parsed[0].tvgId)
    assertEquals("Channel Name", parsed[0].tvgName)
    assertEquals("http://logo.png", parsed[0].tvgLogo)
    assertEquals("News", parsed[0].groupTitle)
    assertEquals(-1, parsed[0].duration)
  }

  @Test
  fun bomIsStrippedFromFirstLine() {
    val parsed = entries("\uFEFF#EXTM3U\n#EXTINF:-1,BOM title\nhttp://example.com/a.m3u8\n")
    assertEquals(1, parsed.size)
    assertEquals("BOM title", parsed[0].title)
  }

  @Test
  fun utf8TitlesSurvive() {
    val parsed = entries("#EXTM3U\n#EXTINF:-1,قناة الأخبار 日本語\nhttp://example.com/a.m3u8\n")
    assertEquals("قناة الأخبار 日本語", parsed[0].title)
  }

  @Test
  fun hlsManifestIsRejected() {
    assertEquals(
      "HLS media manifest must be played directly",
      errorMessage("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nhttp://example.com/a.m3u8\n"),
    )
  }

  @Test
  fun nonPlaylistPayloadIsRejected() {
    assertEquals("URL did not return an M3U playlist", errorMessage("<html>404</html>\n"))
  }

  @Test
  fun emptyPlaylistIsRejected() {
    assertEquals("Playlist is empty", errorMessage("   \n\t\n"))
  }

  @Test
  fun lineLimitIsEnforced() {
    val result = KotlinM3uPureParser.parse("#EXTM3U\n#EXTINF:-1,One\nhttp://example.com/a.m3u8\n", 1)
    assertEquals(M3uPureResult.Error("Playlist exceeds 1 lines"), result)
  }
}
