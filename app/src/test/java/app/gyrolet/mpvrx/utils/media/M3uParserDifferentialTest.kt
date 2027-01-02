/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import app.gyrolet.mpvrx.rust.RustM3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Differential corpus: the Kotlin and Rust pure parsers must produce identical results. */
class M3uParserDifferentialTest {
  private data class Case(
    val name: String,
    val content: String,
    val maxLines: Int = 1_000_000,
  )

  private val corpus =
    listOf(
      Case("basic", "#EXTM3U\n#EXTINF:-1,One\nhttp://example.com/1.m3u8\n"),
      Case(
        "missing-header",
        "#EXTINF:-1,No header\nhttp://example.com/a.m3u8\nhttp://example.com/b.m3u8\n",
      ),
      Case("extinf-without-url", "#EXTM3U\n#EXTINF:-1,Only a title\n"),
      Case(
        "tvg-attributes",
        "#EXTM3U\n" +
          "#EXTINF:-1 tvg-id=\"chan.id\" tvg-name='Channel Name' tvg-logo=\"http://logo.png\" " +
          "group-title=\"News\",Title Here\n" +
          "http://example.com/live.m3u8\n",
      ),
      Case(
        "unquoted-attributes",
        "#EXTINF:12.5 tvg-id=abc group-title=Sports,Match\nhttp://example.com/a.m3u8\n",
      ),
      Case(
        "quoted-comma",
        "#EXTINF:-1 tvg-name=\"a,b\",Real Title, with comma\nhttp://example.com/a.m3u8\n",
      ),
      Case("empty-title", "#EXTINF:-1 tvg-name=\"Fallback\",\nhttp://example.com/a.m3u8\n"),
      Case("bom", "\uFEFF#EXTM3U\n#EXTINF:-1,BOM title\nhttp://example.com/a.m3u8\n"),
      Case("utf8", "#EXTM3U\n#EXTINF:-1,قناة الأخبار 日本語\nhttp://example.com/a.m3u8\n"),
      Case("hls", "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nhttp://example.com/a.m3u8\n"),
      Case("hls-lowercase", "#EXTM3U\n#ext-x-targetduration:10\n"),
      Case(
        "kodi-vlc",
        "#EXTM3U\n" +
          "#KODIPROP:inputstream.adaptive.license_type=com.widevine\n" +
          "#KODIPROP:inputstream.adaptive.license_key=http://license.example.com/key\n" +
          "#EXTVLCOPT:http-user-agent=VLC/3.0\n" +
          "#EXTINF:-1,Protected\n" +
          "http://example.com/protected.mpd\n",
      ),
      Case(
        "comments-blank-crlf",
        "#EXTM3U\r\n\r\n# a comment\r\n#EXTINF:-1,One\r\nhttp://example.com/1.m3u8\r\n\r\n" +
          "#EXTINF:-1,Two\r\nhttp://example.com/2.m3u8\r\n",
      ),
      Case(
        "pending-resets",
        "#EXTM3U\n#KODIPROP:inputstream.adaptive.license_type=com.widevine\n" +
          "#EXTINF:5 group-title=First,One\nhttp://example.com/1.m3u8\nhttp://example.com/2.m3u8\n",
      ),
      Case("url-option-suffix", "http://example.com/a.m3u8|User-Agent=VLC\n"),
      Case("relative-url", "#EXTM3U\n#EXTINF:-1,Rel\nstreams/a.m3u8\n"),
      Case("html-error", "<html><body>404</body></html>\n"),
      Case("json-error", "{\"error\":\"not found\"}\n"),
      Case("array-error", "[1, 2, 3]\n"),
      Case("empty", "   \n\t\n"),
      Case("empty-string", ""),
      Case("line-limit", "#EXTM3U\n#EXTINF:-1,One\nhttp://example.com/a.m3u8\n", maxLines = 1),
      Case("non-numeric-duration", "#EXTINF:abc,Title\nhttp://example.com/a.m3u8\n"),
      Case(
        "multiple-entries",
        "#EXTM3U\n#EXTINF:-1 group-title=Group A,First\nhttp://example.com/1.m3u8\n" +
          "#EXTINF:30 group-title=Group B,Second\nhttp://example.com/2.m3u8\n" +
          "#EXTINF:0,Third\nhttp://example.com/3.m3u8\n",
      ),
    )

  @Test
  fun rustBackendIsAvailableInUnitTests() {
    assertTrue("librust_re host library was not loadable", RustM3uParser.isAvailable())
  }

  @Test
  fun pureParsersMatchOnTheCorpus() {
    for (case in corpus) {
      val kotlin = KotlinM3uPureParser.parse(case.content, case.maxLines)
      val rust = RustM3uParser.parse(case.content, case.maxLines)
      assertEquals("pure parser mismatch for ${case.name}", kotlin, rust)
    }
  }

  @Test
  fun fullParserMatchesOnAbsoluteUrlCases() {
    val fullParserCases = corpus.filter { it.maxLines == 1_000_000 && !it.name.startsWith("relative") }
    val previous = M3uParserSelector.useRust
    try {
      for (case in fullParserCases) {
        M3uParserSelector.useRust = false
        val kotlin = M3UParser.parseContent(case.content)
        M3uParserSelector.useRust = true
        val rust = M3UParser.parseContent(case.content)
        assertEquals("M3UParser mismatch for ${case.name}", kotlin, rust)
      }
    } finally {
      M3uParserSelector.useRust = previous
    }
  }
}
