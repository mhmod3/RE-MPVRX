/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.domain.archive

import app.gyrolet.mpvrx.rust.RustZipDirectoryParser

/**
 * Picks the ZIP directory parser implementation. Flipping [useRust] back to `false` is the
 * Phase 2 rollback switch; an ABI without `librust_re.so` falls back to Kotlin automatically.
 */
internal object ZipDirectoryParserSelector {
  @Volatile var useRust: Boolean = true

  private val rustAvailable: Boolean by lazy { RustZipDirectoryParser.isAvailable() }

  fun select(): ZipDirectoryParser =
    if (useRust && rustAvailable) RustZipDirectoryParser else KotlinZipDirectoryParser
}
