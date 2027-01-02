/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.utils.media

import app.gyrolet.mpvrx.rust.RustM3uParser

/**
 * Picks the pure M3U parser implementation. Flipping [useRust] back to `false` is the Phase 1
 * rollback switch; an ABI without `librust_re.so` falls back to Kotlin automatically.
 */
internal object M3uParserSelector {
  @Volatile var useRust: Boolean = true

  private val rustAvailable: Boolean by lazy { RustM3uParser.isAvailable() }

  fun select(): M3uPureParser = if (useRust && rustAvailable) RustM3uParser else KotlinM3uPureParser
}
