/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.rust

import app.gyrolet.mpvrx.utils.media.M3uPureParser
import app.gyrolet.mpvrx.utils.media.M3uPureResult
import app.gyrolet.mpvrx.utils.media.M3uRawEntry

/** Rust implementation of [M3uPureParser], backed by the UniFFI-generated bindings. */
object RustM3uParser : M3uPureParser {
  private val available: Boolean by lazy { runCatching { rustHello() }.isSuccess }

  /** False when this device/build cannot load `librust_re.so` (the selector falls back to Kotlin). */
  fun isAvailable(): Boolean = available

  override fun parse(
    content: String,
    maxLines: Int,
  ): M3uPureResult =
    when (val outcome = parseM3u(content, maxLines.coerceAtLeast(0).toUInt())) {
      is M3uOutcome.Success ->
        M3uPureResult.Success(
          outcome.entries.map {
            M3uRawEntry(
              resource = it.resource,
              title = it.title,
              duration = it.duration,
              tvgId = it.tvgId,
              tvgName = it.tvgName,
              tvgLogo = it.tvgLogo,
              groupTitle = it.groupTitle,
              licenseType = it.licenseType,
              licenseKey = it.licenseKey,
              userAgent = it.userAgent,
            )
          },
        )
      is M3uOutcome.Error -> M3uPureResult.Error(outcome.message)
    }
}
