/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import app.gyrolet.mpvrx.rust.RustMediaInfoParser

/**
 * Picks the pure media-info parser implementation. Flipping [useRust] back to `false` is the
 * Phase 2 rollback switch; an ABI without `librust_re.so` falls back to Kotlin automatically.
 */
internal object MediaInfoParserSelector {
  @Volatile var useRust: Boolean = true

  private val rustAvailable: Boolean by lazy { RustMediaInfoParser.isAvailable() }

  fun select(): MediaInfoPureParser =
    if (useRust && rustAvailable) RustMediaInfoParser else KotlinMediaInfoPureParser
}
