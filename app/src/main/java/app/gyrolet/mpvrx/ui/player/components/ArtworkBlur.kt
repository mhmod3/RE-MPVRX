package app.gyrolet.mpvrx.ui.player.components

/**
 * Separable box blur over interleaved RGB float channels. The home-screen widget uses it to build
 * its artwork backdrop.
 */
internal fun artworkBoxBlur(
  buffer: FloatArray,
  scratch: FloatArray,
  width: Int,
  height: Int,
  radius: Int,
  passes: Int,
) {
  if (radius <= 0 || width <= 0 || height <= 0) return
  repeat(passes) {
    blurArtworkAxis(buffer, scratch, width, height, radius, horizontal = true)
    blurArtworkAxis(scratch, buffer, width, height, radius, horizontal = false)
  }
}

private fun blurArtworkAxis(
  source: FloatArray,
  destination: FloatArray,
  width: Int,
  height: Int,
  radius: Int,
  horizontal: Boolean,
) {
  val lineCount = if (horizontal) height else width
  val lineLength = if (horizontal) width else height
  for (line in 0 until lineCount) {
    for (position in 0 until lineLength) {
      var red = 0f
      var green = 0f
      var blue = 0f
      var count = 0
      for (offset in -radius..radius) {
        val samplePosition = (position + offset).coerceIn(0, lineLength - 1)
        val outputPosition = if (horizontal) line * width + samplePosition else samplePosition * width + line
        val index = outputPosition * 3
        red += source[index]
        green += source[index + 1]
        blue += source[index + 2]
        count++
      }
      val outputPosition = if (horizontal) line * width + position else position * width + line
      val index = outputPosition * 3
      destination[index] = red / count
      destination[index + 1] = green / count
      destination[index + 2] = blue / count
    }
  }
}
