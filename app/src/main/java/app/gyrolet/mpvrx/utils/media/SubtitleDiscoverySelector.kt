/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import app.gyrolet.mpvrx.rust.RustSubtitleDiscoveryPure

/**
 * Picks the pure subtitle discovery implementation. Flipping [useRust] back to `false` is the
 * Phase 2 rollback switch; an ABI without `librust_re.so` falls back to Kotlin automatically.
 */
internal object SubtitleDiscoverySelector {
  @Volatile var useRust: Boolean = true

  private val rustAvailable: Boolean by lazy { RustSubtitleDiscoveryPure.isAvailable() }

  fun select(): SubtitleDiscoveryPure =
    if (useRust && rustAvailable) RustSubtitleDiscoveryPure else KotlinSubtitleDiscoveryPure
}
