/* SPDX-License-Identifier: AGPL-3.0-or-later */
package app.gyrolet.mpvrx.rust

import org.junit.Assert.assertEquals
import org.junit.Test

class RustBridgeTest {
  @Test
  fun rustHelloRoundTripsThroughUniffi() {
    val reply = rustHello()
    println("rust_hello() -> $reply")
    assertEquals("hello from re-m3u", reply)
  }
}
