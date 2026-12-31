// SPDX-License-Identifier: AGPL-3.0-or-later
package app.gyrolet.mpvrx.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleFitLayoutTest {
  @Test
  fun independentOptionsRespectOrientationAndPip() {
    assertEquals(SubtitleFitLayout.Request(true, true), SubtitleFitLayout.request(true, false, true, true))
    assertEquals(SubtitleFitLayout.Request(false, true), SubtitleFitLayout.request(false, false, true, true))
    assertEquals(SubtitleFitLayout.Request(false, false), SubtitleFitLayout.request(true, true, true, true))
    assertEquals(SubtitleFitLayout.Request(true, false), SubtitleFitLayout.request(true, false, true, false))
    assertEquals(SubtitleFitLayout.Request(false, false), SubtitleFitLayout.request(true, false, false, false))
  }

  @Test
  fun disablingRestoresOriginalValueAndNeverWritesConfigOwnedOptions() {
    val fit = SubtitleFitLayout()
    var value = "yes"
    var writes = 0
    fun apply(enabled: Boolean, owned: Boolean = false) =
      fit.apply("sub-use-margins", enabled, owned, { value }, { value = it; writes++ })
    apply(true, true)
    assertEquals(0, writes)
    apply(true)
    apply(true)
    assertEquals("no", value)
    assertEquals(1, writes)
    apply(false)
    assertEquals("yes", value)
    assertEquals(2, writes)
    apply(false)
    assertEquals(2, writes)
  }

  @Test
  fun coreResetDoesNotRestoreStaleNativeValues() {
    val fit = SubtitleFitLayout()
    var value = "yes"
    fun apply(enabled: Boolean) = fit.apply("sub-use-margins", enabled, false, { value }, { value = it })
    apply(true)
    fit.reset()
    value = "no"
    apply(false)
    assertEquals("no", value)
  }
}
